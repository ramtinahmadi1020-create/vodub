package com.vodub.app;

import android.content.Context;
import org.apache.commons.compress.archivers.tar.*;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;

final class Models {
    static final long LIMIT = 1_000_000_000L;
    private static final String NAME = "vits-piper-fa_IR-reza_ibrahim-medium";
    static final int DOWNLOAD_BYTES = 67_187_249;
    private static final String HASH = "c5a6c1da647f93e284c7956013dd2262210365b80a4870bc28f1ba7bc1f00bfe";
    private static final String URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/" + NAME + ".tar.bz2";
    interface Progress { void update(int percent); }
    static File root(Context c) { return new File(c.getFilesDir(), "voices/"+NAME); }
    static File model(File dir) {
        File[] files=dir.listFiles(f -> f.isFile() && f.getName().endsWith(".onnx"));
        return files != null && files.length == 1 ? files[0] : null;
    }
    static boolean ready(Context c) { return valid(root(c)); }
    static boolean valid(File dir) { return model(dir)!=null && new File(dir,"tokens.txt").isFile() && new File(dir,"espeak-ng-data/phontab").isFile(); }
    static long size(File f) { if (!f.isDirectory()) return f.length(); File[] files=f.listFiles(); long n=0; if(files!=null) for(File x:files)n+=size(x); return n; }
    static void delete(File f) { File[] files=f.listFiles(); if(files!=null)for(File x:files)delete(x); f.delete(); }
    static void install(Context c, Progress progress) throws Exception {
        File target=root(c), parent=target.getParentFile();
        if (ready(c)) return;
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Storage unavailable");
        File stage=new File(parent,".installing"); delete(stage); if(!stage.mkdir())throw new IOException("Staging unavailable");
        File archive=new File(stage,"model.tar.bz2"), unpack=new File(stage,"unpacked");
        try {
            HttpURLConnection conn=(HttpURLConnection)new URL(URL).openConnection();
            conn.setConnectTimeout(20000); conn.setReadTimeout(30000);
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] buf=new byte[32768];
            try (InputStream in=conn.getInputStream(); OutputStream out=new FileOutputStream(archive)) {
                long n=0; int r, last=-1;
                while((r=in.read(buf))!=-1){ if((n+=r)>DOWNLOAD_BYTES)throw new IOException("Unexpected package size"); digest.update(buf,0,r); out.write(buf,0,r); int p=(int)(n*100/DOWNLOAD_BYTES); if(p!=last){progress.update(p);last=p;} }
                if(n!=DOWNLOAD_BYTES) throw new IOException("Incomplete download");
            } finally {conn.disconnect();}
            StringBuilder hex=new StringBuilder(); for(byte b:digest.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            if(!HASH.contentEquals(hex))throw new IOException("SHA-256 mismatch");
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
            File[] folders=unpack.listFiles(); File payload=valid(unpack)?unpack:folders!=null&&folders.length==1?folders[0]:new File(unpack,NAME);
            if(!valid(payload))throw new IOException("Unsupported model layout");
            delete(target);
            if(!payload.renameTo(target))throw new IOException("Cannot install model");
            File[] legacy = parent.listFiles(f -> !f.equals(target) && f.getName().startsWith("vits-piper-fa_IR-"));
            if (legacy != null) for (File old : legacy) delete(old);
        } finally {delete(stage);}
    }
}
