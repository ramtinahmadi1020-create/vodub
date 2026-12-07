package com.vodub.app;

import android.content.Context;
import android.media.*;
import android.os.Handler;
import com.k2fsa.sherpa.onnx.*;
import java.io.File;
import java.util.concurrent.*;

final class Speech {
    interface Host { void duck(boolean on); void error(String message); }
    private final Context context;
    private final Handler main;
    private final Host host;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private OfflineTts engine;
    private Models.Voice loaded;
    private AudioTrack audio;
    private Future<?> job;
    private long serial;
    private boolean closed;
    Speech(Context context, Handler main, Host host){this.context=context.getApplicationContext();this.main=main;this.host=host;}
    void stop(){
        serial++;
        if(job!=null){job.cancel(false);job=null;}
        if(audio!=null){audio.release();audio=null;host.duck(false);}
    }
    void warm(Models.Voice voice){if(!closed&&voice!=null)worker.execute(()->{try{load(voice);}catch(RuntimeException|LinkageError ignored){}});}
    private void load(Models.Voice voice){
        if(loaded==voice&&engine!=null)return;
        if(engine!=null){engine.free();engine=null;}
        File dir=Models.root(context,voice), model=Models.model(dir);
        if(model==null)throw new IllegalStateException("No model");
        OfflineTtsVitsModelConfig v=new OfflineTtsVitsModelConfig();
        v.setModel(model.getAbsolutePath());v.setTokens(new File(dir,"tokens.txt").getAbsolutePath());v.setDataDir(new File(dir,"espeak-ng-data").getAbsolutePath());
        OfflineTtsModelConfig m=new OfflineTtsModelConfig();m.setVits(v);m.setNumThreads(2);
        OfflineTtsConfig config=new OfflineTtsConfig();config.setModel(m);
        engine=new OfflineTts(null,config);loaded=voice;
    }
    void say(Models.Voice voice,String text,float speed,float volume){
        stop(); if(closed||voice==null||text.isEmpty()||volume<=0)return;
        long request=serial;
        job=worker.submit(()->{
            try{
                load(voice);
                GeneratedAudio generated=engine.generate(text,0,speed);
                if(generated.getSamples().length==0 || generated.getSampleRate()<=0) return;
                main.post(()->{if(!closed&&serial==request)play(generated,volume,request);});
            }catch(RuntimeException|LinkageError e){main.post(()->{if(!closed&&serial==request)host.error("ساخت صدای فارسی ناموفق بود.");});}
        });
    }
    private void play(GeneratedAudio a,float volume,long request){
        float[] samples=a.getSamples();
        try{
            short[] pcm=new short[samples.length];for(int i=0;i<pcm.length;i++)pcm[i]=(short)(Math.max(-1f,Math.min(1f,samples[i]))*32767);
            audio=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(a.getSampleRate()).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.length*2).build();
            if(audio.write(pcm,0,pcm.length)!=pcm.length)throw new IllegalStateException("PCM write failed");
            audio.setVolume(volume);audio.setNotificationMarkerPosition(pcm.length);
            audio.setPlaybackPositionUpdateListener(new AudioTrack.OnPlaybackPositionUpdateListener(){
                public void onMarkerReached(AudioTrack track){if(serial==request)stop();}
                public void onPeriodicNotification(AudioTrack track){}
            },main);
            host.duck(true);audio.play();
            main.postDelayed(()->{if(serial==request)stop();},pcm.length*1000L/a.getSampleRate()+300);
        }catch(RuntimeException e){stop();host.error("پخش صدای زیرنویس ناموفق بود.");}
    }
    void close(){closed=true;stop();worker.execute(()->{if(engine!=null)engine.free();});worker.shutdown();}
}
