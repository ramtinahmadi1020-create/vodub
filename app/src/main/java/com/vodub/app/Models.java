package com.vodub.app;

import android.content.Context;
import org.apache.commons.compress.archivers.tar.*;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;

final class Models {
    static final long LIMIT = 500_000_000L;
    enum Voice {
        LOW("Low", "ganji-medium-int8", 20645796, "2ae4658c3a69ef4f92e09d0014f4af31ca6c95e9ae417de3c34544b5e3a98120"),
        MEDIUM("Medium", "reza_ibrahim-medium-fp16", 35912283, "e673f42eabbb5d632d252aaa8505720e56ba2dac54447354ff67f1ccad8a6685"),
        HIGH("High", "ganji-medium", 67186157, "6eae2acccd1b4460159fa5acdad4bb5d2df6d64d8da3e4029dbdff4db14e7a7a"),
        VERY_HIGH("Very High", "ganji_adabi-medium", 67221431, "c2c64b5b6e6f2a68b5e5e566ba7d0c87932b5b110ae98ad8c865774263a1155c"),
        ULTRA("Ultra", "amir-medium", 67180373, "46af65c1cdd86ec300db3998f2bf31a68d9e38da930c0655c1ff6f610e84f864");
        final String title, name, hash;
        final int bytes;
        Voice(String title, String name, int bytes, String hash) { this.title=title; this.name="vits-piper-fa_IR-"+name; this.bytes=bytes; this.hash=hash; }
        String url() { return "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/"+name+".tar.bz2"; }
    }
    interface Progress { void update(int percent); }
    static File root(Context c, Voice v) { return new File(c.getFilesDir(), "voices/"+v.name); }
    static File model(File dir) {
        File[] files=dir.listFiles(f -> f.isFile() && f.getName().endsWith(".onnx"));
        return files != null && files.length == 1 ? files[0] : null;
    }
    static boolean ready(Context c, Voice v) { return valid(root(c,v)); }
    static boolean valid(File dir) { return model(dir)!=null && new File(dir,"tokens.txt").isFile() && new File(dir,"espeak-ng-data/phontab").isFile(); }
    static long size(File f) { if (!f.isDirectory()) return f.length(); File[] files=f.listFiles(); long n=0; if(files!=null) for(File x:files)n+=size(x); return n; }
    static void delete(File f) { File[] files=f.listFiles(); if(files!=null)for(File x:files)delete(x); f.delete(); }
    static void install(Context c, Voice v, Progress progress) throws Exception {
        File target=root(c,v), parent=target.getParentFile();
        if (ready(c,v)) return;
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Storage unavailable");
        File stage=new File(parent,".installing"); delete(stage); if(!stage.mkdir())throw new IOException("Staging unavailable");
        File archive=new File(stage,"model.tar.bz2"), unpack=new File(stage,"unpacked");
        try {
            HttpURLConnection conn=(HttpURLConnection)new URL(v.url()).openConnection();
            conn.setConnectTimeout(20000); conn.setReadTimeout(30000);
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] buf=new byte[32768];
            try (InputStream in=conn.getInputStream(); OutputStream out=new FileOutputStream(archive)) {
                long n=0; int r, last=-1;
                while((r=in.read(buf))!=-1){ if((n+=r)>v.bytes)throw new IOException("Unexpected package size"); digest.update(buf,0,r); out.write(buf,0,r); int p=(int)(n*100/v.bytes); if(p!=last){progress.update(p);last=p;} }
                if(n!=v.bytes) throw new IOException("Incomplete download");
            } finally {conn.disconnect();}
            StringBuilder hex=new StringBuilder(); for(byte b:digest.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            if(!v.hash.contentEquals(hex))throw new IOException("SHA-256 mismatch");
            long budget=LIMIT-(size(parent)-size(stage));
            if(!unpack.mkdir())throw new IOException("Storage unavailable");
            try(TarArchiveInputStream tar=new TarArchiveInputStream(new BZip2CompressorInputStream(new BufferedInputStream(new FileInputStream(archive))))) {
                TarArchiveEntry e; while((e=tar.getNextEntry())!=null){
                    File f=new File(unpack,e.getName());
                    if(!f.getCanonicalPath().startsWith(unpack.getCanonicalPath()+File.separator) || e.isSymbolicLink() || e.isLink())throw new IOException("Unsafe archive entry");
                    if(e.isDirectory()){if(!f.isDirectory()&&!f.mkdirs())throw new IOException("Cannot make directory");continue;}
                    if(!e.isFile() || e.getSize()<0 || (budget-=e.getSize())<0)throw new IOException("Model storage limit exceeded");
                    f.getParentFile().mkdirs();
                    try(OutputStream out=new FileOutputStream(f)){int r;while((r=tar.read(buf))!=-1)out.write(buf,0,r);}
                }
            }
            File[] folders=unpack.listFiles(); File payload=valid(unpack)?unpack:folders!=null&&folders.length==1?folders[0]:new File(unpack,v.name);
            if(!valid(payload))throw new IOException("Unsupported model layout");
            delete(target);
            if(!payload.renameTo(target))throw new IOException("Cannot install model");
        } finally {delete(stage);}
    }
}
