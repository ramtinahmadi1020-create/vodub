package com.app.vidubl;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class VoiceSynthesisTest {
    @Test public void ganjiDownloadsAndSynthesizesPersianPcm() throws Exception {
        assumeTrue("Network-enabled TTS smoke run only", "true".equals(
            InstrumentationRegistry.getArguments().getString("voiceNetwork")));
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        VoiceModel voice = VoiceModel.GANJI;
        Models.delete(Models.root(context, voice));
        try {
            int[] downloaded = {0};
            Models.install(context, voice, false, (percent, attempt) -> downloaded[0] = percent);
            assertEquals(100, downloaded[0]);
            assertTrue(Models.ready(context, voice));
            assertFalse(new java.io.File(Models.root(context, voice).getParentFile(), ".installing").exists());
            Speech.verifySynthesis(context, Models.root(context, voice));
            java.util.concurrent.CountDownLatch playback = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.atomic.AtomicReference<String> failure = new java.util.concurrent.atomic.AtomicReference<>();
            Speech speech = new Speech(context, new android.os.Handler(android.os.Looper.getMainLooper()), new Speech.Host() {
                @Override public void duck(boolean enabled) {}
                @Override public void error(String message) { failure.set(message); playback.countDown(); }
                @Override public void sampleCompleted() { playback.countDown(); }
            });
            try {
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                    speech.preview(voice, "سلام، این یک آزمون صدا است.", 1f, 1f));
                assertTrue("AudioTrack must finish playback", playback.await(60, java.util.concurrent.TimeUnit.SECONDS));
                assertNull(failure.get());
            } finally { InstrumentationRegistry.getInstrumentation().runOnMainSync(speech::close); }
        } finally { Models.delete(Models.root(context, voice)); }
    }
}
