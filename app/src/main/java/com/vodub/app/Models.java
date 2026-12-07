package com.vodub.app;

import android.content.Context;
import org.apache.commons.compress.archivers.tar.*;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import java.io.*;
import java.security.MessageDigest;

final class Models {
    static final long LIMIT = 1_000_000_000L;
    private static final String NAME = "vits-piper-fa_IR-ganji-medium";
    static final int DOWNLOAD_BYTES = 67_186_157;
    private static final String HASH = "6eae2acccd1b4460159fa5acdad4bb5d2df6d64d8da3e4029dbdff4db14e7a7a";
    private static final String ASSET = "ganji-persian.tar.bz2";
    static File root(Context c) { return new File(c.getFilesDir(), "bundled-voices/"+NAME); }
    static File model(File dir) {
        File[] files=dir.listFiles(f -> f.isFile() && f.getName().endsWith(".onnx"));
        return files != null && files.length == 1 ? files[0] : null;
    }
    static boolean ready(Context c) { return valid(root(c)) && new File(root(c), ".verified-" + HASH).isFile(); }
    static boolean valid(File dir) { return model(dir)!=null && new File(dir,"tokens.txt").isFile() && new File(dir,"espeak-ng-data/phontab").isFile(); }
    static long size(File f) { if (!f.isDirectory()) return f.length(); File[] files=f.listFiles(); long n=0; if(files!=null) for(File x:files)n+=size(x); return n; }
    static void delete(File f) { File[] files=f.listFiles(); if(files!=null)for(File x:files)delete(x); f.delete(); }
    static synchronized void install(Context c) throws IOException {
        File target=root(c), parent=target.getParentFile();
        if (ready(c)) return;
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Storage unavailable");
        File stage=new File(parent,".installing"); delete(stage); if(!stage.mkdir())throw new IOException("Staging unavailable");
        File archive=new File(stage,"model.tar.bz2"), unpack=new File(stage,"unpacked");
        try {
            MessageDigest digest;
            try { digest = MessageDigest.getInstance("SHA-256"); }
            catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
            byte[] buf = new byte[32768];
            try (InputStream in = c.getAssets().open(ASSET); OutputStream out = new FileOutputStream(archive)) {
                long n = 0;
                int r;
                while ((r = in.read(buf)) != -1) {
                    if ((n += r) > DOWNLOAD_BYTES) throw new IOException("Unexpected bundled voice size");
                    digest.update(buf, 0, r);
                    out.write(buf, 0, r);
                }
                if (n != DOWNLOAD_BYTES) throw new IOException("Incomplete bundled voice");
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
            if (!HASH.contentEquals(hex)) throw new IOException("Bundled voice SHA-256 mismatch");
            long budget=LIMIT-(size(parent)-size(stage));
            if(!unpack.mkdir())throw new IOException("Storage unavailable");
            try(TarArchiveInputStream tar=new TarArchiveInputStream(new BZip2CompressorInputStream(new BufferedInputStream(new FileInputStream(archive))))) {
                TarArchiveEntry e; while((e=tar.getNextEntry())!=null){
                    File f=new File(unpack,e.getName());
                    if (e.isDirectory() && (e.getName().equals(".") || e.getName().equals("./"))) continue;
                    if(!f.getCanonicalPath().startsWith(unpack.getCanonicalPath()+File.separator) || e.isSymbolicLink() || e.isLink())throw new IOException("Unsafe archive entry");
                    if(e.isDirectory()){if(!f.isDirectory()&&!f.mkdirs())throw new IOException("Cannot make directory");continue;}
                    if(!e.isFile() || e.getSize()<0 || (budget-=e.getSize())<0)throw new IOException("Model storage limit exceeded");
                    f.getParentFile().mkdirs();
                    try(OutputStream out=new FileOutputStream(f)){int r;while((r=tar.read(buf))!=-1)out.write(buf,0,r);}
                }
            }
            File[] folders=unpack.listFiles(); File payload=valid(unpack)?unpack:folders!=null&&folders.length==1?folders[0]:new File(unpack,NAME);
            if(!valid(payload))throw new IOException("Unsupported model layout");
            if (!new File(payload, ".verified-" + HASH).createNewFile()) throw new IOException("Cannot mark model verified");
            delete(target);
            if (!payload.renameTo(target)) throw new IOException("Cannot install bundled voice");
        } finally {delete(stage);}
    }
}
