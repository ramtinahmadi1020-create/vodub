package com.app.vidubl;

import android.content.Context;
import org.apache.commons.compress.archivers.tar.*;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import java.io.*;
import java.security.MessageDigest;

final class Models {
    static final long LIMIT = 1_000_000_000L;
    private static final String RELEASE = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/";
    static File root(Context c, VoiceModel voice) { return new File(c.getFilesDir(), "downloaded-voices/" + voice.name()); }
    static File model(File dir) {
        File[] files=dir.listFiles(f -> f.isFile() && f.getName().endsWith(".onnx"));
        return files != null && files.length == 1 ? files[0] : null;
    }
    static boolean ready(Context c, VoiceModel voice) {
        File dir = root(c, voice);
        return valid(dir) && new File(dir, ".verified-" + voice.hash).isFile();
    }
    static boolean valid(File dir) { return model(dir)!=null && new File(dir,"tokens.txt").isFile() && new File(dir,"espeak-ng-data/phontab").isFile(); }
    // Sherpa initializes eSpeak once per process and retains this path for
    // lazy language/dictionary reads. Never point it at a removable voice.
    static synchronized File phonemizer(Context context, File voiceDir) throws IOException {
        File shared = new File(context.getFilesDir(), "phonemizer-v1");
        if (!shared.isDirectory()) {
            File stage = new File(context.getFilesDir(), ".phonemizer-v1");
            delete(stage);
            try {
                copyTree(new File(voiceDir, "espeak-ng-data"), new File(stage, "espeak-ng-data"));
                if (!stage.renameTo(shared)) throw new IOException("Cannot publish phonemizer data");
            } finally { delete(stage); }
        }
        return new File(shared, "espeak-ng-data");
    }

    private static void copyTree(File source, File target) throws IOException {
        if (source.isDirectory()) {
            File[] children = source.listFiles();
            if (children == null || !target.mkdirs()) throw new IOException("Cannot copy phonemizer data");
            for (File child : children) copyTree(child, new File(target, child.getName()));
        } else {
            java.nio.file.Files.copy(source.toPath(), target.toPath());
        }
    }

    static long size(File f) { if (!f.isDirectory()) return f.length(); File[] files=f.listFiles(); long n=0; if(files!=null) for(File x:files)n+=size(x); return n; }
    static void delete(File f) { File[] files=f.listFiles(); if(files!=null)for(File x:files)delete(x); f.delete(); }
    interface Progress { void update(int percent, int attempt); }
    static synchronized void install(Context c, VoiceModel voice, boolean allowed, Progress progress) throws IOException {
        if (!voice.isFree() && !allowed) throw new IOException("Model download is not authorized");
        for (int attempt = 1; ; attempt++) {
            try { installOnce(c, voice, progress, attempt); return; }
            catch (IOException e) { if (attempt == 2 || Thread.currentThread().isInterrupted()) throw e; }
        }
    }

    private static void installOnce(Context c, VoiceModel voice, Progress progress, int attempt) throws IOException {
        File target=root(c, voice), parent=target.getParentFile();
        if (ready(c, voice)) return;
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Storage unavailable");
        File stage=new File(parent,".installing"); delete(stage); if(!stage.mkdir())throw new IOException("Staging unavailable");
        File archive=new File(stage,"model.tar.bz2"), unpack=new File(stage,"unpacked");
        try {
            MessageDigest digest;
            try { digest = MessageDigest.getInstance("SHA-256"); }
            catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
            byte[] buf = new byte[32768];
            progress.update(0, attempt);
            java.net.HttpURLConnection connection = (java.net.HttpURLConnection) new java.net.URL(RELEASE + voice.archive).openConnection();
            connection.setConnectTimeout(20_000);
            connection.setReadTimeout(30_000);
            try (InputStream in = connection.getInputStream(); OutputStream out = new FileOutputStream(archive)) {
                long n = 0;
                int r, previous = 0;
                while ((r = in.read(buf)) != -1) {
                    if ((n += r) > voice.bytes) throw new IOException("Unexpected voice archive size");
                    digest.update(buf, 0, r);
                    if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                    out.write(buf, 0, r);
                    int percent = (int)(n * 100L / voice.bytes);
                    if (percent != previous) { progress.update(percent, attempt); previous = percent; }
                }
                if (n != voice.bytes) throw new IOException("Incomplete voice archive");
            } finally { connection.disconnect(); }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
            if (!voice.hash.contentEquals(hex)) throw new IOException("Voice archive SHA-256 mismatch");
            long budget=LIMIT-size(parent);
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
            File[] folders=unpack.listFiles(); File payload=valid(unpack)?unpack:folders!=null&&folders.length==1?folders[0]:new File(unpack, voice.archive.replace(".tar.bz2", ""));
            if(!valid(payload))throw new IOException("Unsupported model layout");
            Speech.verifySynthesis(c, payload);
            if (!new File(payload, ".verified-" + voice.hash).createNewFile()) throw new IOException("Cannot mark model verified");
            delete(target);
            if (!payload.renameTo(target)) throw new IOException("Cannot install voice archive");
        } finally {delete(stage);}
    }
}
