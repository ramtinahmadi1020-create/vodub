package com.app.vidubl;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Main-thread playback, serial native inference, and one replaceable pending cue. */
final class Speech {
    interface Host { void duck(boolean on); void error(String message); default void sampleCompleted() {} }

    private static final long MAX_CUE_WAIT_MS = 3_000;
    private final Context context;
    private final Handler main;
    private final Host host;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private VoiceModel selected = VoiceModel.GANJI;
    private VoiceModel loaded;
    private OfflineTts engine; // Only the worker may access the native handle.
    private AudioTrack audio;
    private Future<?> job;
    private Request pending;
    private long serial;
    private boolean active;
    private boolean closed;
    private boolean samplePlaying;

    private static final class Request {
        final String text;
        final float speed, volume;
        final long expires;

        Request(String text, float speed, float volume, long expires) {
            this.text = text;
            this.speed = speed;
            this.volume = volume;
            this.expires = expires;
        }
    }

    Speech(Context context, Handler main, Host host) {
        this.context = context.getApplicationContext();
        this.main = main;
        this.host = host;
    }

    void stop() {
        samplePlaying = false;
        serial++;
        pending = null;
        active = false;
        if (job != null) { job.cancel(true); job = null; }
        releaseAudio();
    }

    void select(VoiceModel voice) {
        if (selected == voice) return;
        stop();
        selected = voice;
    }

    void warm() {
        VoiceModel voice = selected;
        if (closed || !Models.ready(context, voice)) return;
        worker.execute(() -> {
            try { load(voice); }
            catch (java.io.IOException | RuntimeException | LinkageError e) { Log.w("VidublSpeech", "Model warm-up failed", e); }
        });
    }

    void clearPending() { pending = null; }

    void narrate(String text, float speed, float volume) {
        if (closed || !Models.ready(context, selected) || text.isEmpty() || volume <= 0) return;
        Request cue = new Request(text, speed, volume, SystemClock.elapsedRealtime() + MAX_CUE_WAIT_MS);
        if (active) pending = cue;
        else start(cue);
    }

    void preview(VoiceModel voice, String text, float speed, float volume) {
        stop();
        if (!closed) {
            samplePlaying = true;
            start(new Request(text, speed, volume, Long.MAX_VALUE), voice);
        }
    }

    void unload() {
        stop();
        worker.execute(this::freeEngine);
    }

    private void load(VoiceModel voice) throws java.io.IOException {
        if (!Models.ready(context, voice)) throw new IllegalStateException("Voice is not installed");
        if (engine != null && loaded == voice) return;
        freeEngine();
        engine = openEngine(context, Models.root(context, voice));
        loaded = voice;
    }

    private static OfflineTts openEngine(Context context, File dir) throws java.io.IOException {
        File model = Models.model(dir);
        if (model == null) throw new IllegalStateException("Persian model is missing");
        OfflineTtsVitsModelConfig vits = new OfflineTtsVitsModelConfig();
        vits.setModel(model.getAbsolutePath());
        vits.setTokens(new File(dir, "tokens.txt").getAbsolutePath());
        vits.setDataDir(Models.phonemizer(context, dir).getAbsolutePath());
        OfflineTtsModelConfig modelConfig = new OfflineTtsModelConfig();
        modelConfig.setVits(vits);
        modelConfig.setNumThreads(2);
        OfflineTtsConfig config = new OfflineTtsConfig();
        config.setModel(modelConfig);
        config.setSilenceScale(0.7f);
        return new OfflineTts(null, config);
    }

    static void verifySynthesis(Context context, File dir) throws java.io.IOException {
        OfflineTts probe = null;
        try {
            probe = openEngine(context, dir);
            String phrase = SubtitleFiles.speech("سلام، این یک آزمون برای خواندن جملهٔ فارسی است.");
            GeneratedAudio audio = probe.generate(phrase, 0, 1.0f);
            if (audio.getSampleRate() == probe.sampleRate()
                    && VoiceSignal.usable(audio.getSamples(), audio.getSampleRate(), phrase)) return;
            throw new java.io.IOException("Voice did not synthesize audible PCM: " + audio.getSamples().length
                + " frames at " + audio.getSampleRate() + " Hz (engine " + probe.sampleRate() + " Hz)");
        } catch (RuntimeException | LinkageError failure) {
            throw new java.io.IOException("Voice engine could not load the model", failure);
        } finally { if (probe != null) probe.free(); }
    }

    private void start(Request request) { start(request, selected); }

    private void start(Request request, VoiceModel voice) {
        long token = ++serial;
        active = true;
        job = worker.submit(() -> {
            try {
                load(voice);
                byte[] pcm = synthesize(request);
                int rate = engine.sampleRate();
                main.post(() -> {
                    if (closed || token != serial) return;
                    if (rate <= 0 || pcm.length == 0) fail(token, "The model did not generate any audio.");
                    else play(pcm, rate, token);
                });
            } catch (java.io.IOException | RuntimeException | LinkageError e) {
                Log.e("VidublSpeech", "Persian synthesis failed", e);
                main.post(() -> fail(token, "Couldn't generate Persian audio. Check your free storage and retry."));
            }
        });
    }

    private byte[] synthesize(Request request) {
        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        int rate = engine.sampleRate();
        String[] parts = request.text.split("…", -1);
        for (int i = 0; i < parts.length; i++) {
            if (Thread.currentThread().isInterrupted()) return new byte[0];
            if (!parts[i].trim().isEmpty()) {
                String phrase = parts[i].trim();
                GeneratedAudio generated = engine.generate(phrase, 0, request.speed);
                if (!usable(generated, rate, phrase) && Math.abs(request.speed - 1f) > .001f) {
                    generated = engine.generate(phrase, 0, 1f);
                }
                if (!usable(generated, rate, phrase)) throw new IllegalStateException("Incomplete Persian synthesis");
                for (float f : generated.getSamples()) {
                    short sample = NarrationGain.toPcm(f, request.volume);
                    pcm.write(sample & 255);
                    pcm.write((sample >>> 8) & 255);
                }
            }
            if (i + 1 < parts.length && pcm.size() > 0) {
                int pauseBytes = rate * 2 * 420 / 1000;
                for (int n = 0; n < pauseBytes / 2; n++) { pcm.write(0); pcm.write(0); }
            }
        }
        return pcm.toByteArray();
    }

    private static boolean usable(GeneratedAudio audio, int rate, String phrase) {
        return audio != null && audio.getSampleRate() == rate && VoiceSignal.usable(audio.getSamples(), rate, phrase);
    }

    private void play(byte[] pcm, int rate, long token) {
        try {
            audio = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.length).build();
            short[] samples = new short[pcm.length / 2];
            java.nio.ByteBuffer.wrap(pcm).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
            if (audio.getState() == AudioTrack.STATE_UNINITIALIZED) throw new IllegalStateException("Audio output unavailable");
            boolean audible = false;
            for (short sample : samples) if (sample != 0) { audible = true; break; }
            if (!audible) throw new IllegalStateException("TTS produced silent PCM");
            if (audio.write(samples, 0, samples.length) != samples.length) throw new IllegalStateException("PCM write failed");
            if (audio.getState() != AudioTrack.STATE_INITIALIZED) throw new IllegalStateException("PCM did not initialize audio output");
            int frames = pcm.length / 2;
            audio.setNotificationMarkerPosition(frames);
            audio.setPlaybackPositionUpdateListener(new AudioTrack.OnPlaybackPositionUpdateListener() {
                @Override public void onMarkerReached(AudioTrack track) { completePlayback(token); }
                @Override public void onPeriodicNotification(AudioTrack track) {}
            }, main);
            host.duck(true);
            audio.play();
            long duration = frames * 1000L / rate;
            main.postDelayed(() -> checkDrain(token, frames, SystemClock.elapsedRealtime() + 3_000), duration);
        } catch (RuntimeException e) {
            Log.e("VidublSpeech", "Speech playback failed", e);
            fail(token, "Couldn't play narration audio.");
        }
    }

    private void checkDrain(long token, int frames, long deadline) {
        if (token != serial || audio == null) return;
        if (audio.getPlaybackHeadPosition() >= frames) completePlayback(token);
        else if (SystemClock.elapsedRealtime() >= deadline) fail(token, "Couldn't play narration audio.");
        else main.postDelayed(() -> checkDrain(token, frames, deadline), 100);
    }

    private void completePlayback(long token) {
        if (closed || token != serial || !active) return;
        boolean sample = samplePlaying;
        samplePlaying = false;
        finish(token);
        if (sample) host.sampleCompleted();
    }

    private void fail(long token, String message) {
        if (closed || token != serial) return;
        samplePlaying = false;
        finish(token);
        host.error(message);
    }

    private void finish(long token) {
        if (token != serial || !active) return;
        active = false;
        job = null;
        releaseAudio();
        Request next = pending;
        pending = null;
        if (next != null && next.expires >= SystemClock.elapsedRealtime()) start(next);
    }

    private void releaseAudio() {
        if (audio == null) return;
        audio.release();
        audio = null;
        host.duck(false);
    }

    private void freeEngine() {
        if (engine != null) { engine.free(); engine = null; }
    }

    void close() {
        closed = true;
        stop();
        worker.execute(this::freeEngine);
        worker.shutdown();
    }
}
