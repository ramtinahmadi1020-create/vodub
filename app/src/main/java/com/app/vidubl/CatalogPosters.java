package com.app.vidubl;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.*;

/** Bounded thumbnail fetches; never sends account credentials to a cover host. */
final class CatalogPosters {
    private static final ThreadPoolExecutor WORK = new ThreadPoolExecutor(2,2,0,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(24));
    private static final LruCache<String,Bitmap> CACHE = new LruCache<String,Bitmap>(12*1024*1024) {
        @Override protected int sizeOf(String key,Bitmap image) { return image.getByteCount(); }
    };
    private static final class Binding { Future<?> task; }
    static void clear(ImageView view) {
        Object previous=view.getTag();
        if(previous instanceof Binding && ((Binding)previous).task!=null) {
            Future<?> task=((Binding)previous).task;
            task.cancel(true);
            if(task instanceof Runnable) WORK.remove((Runnable)task);
        }
        view.setTag(null);
    }
    static void load(ImageView view,String source) {
        clear(view);
        view.setImageResource(android.R.drawable.ic_menu_gallery);
        Bitmap cached=CACHE.get(source);
        if(cached!=null){view.setImageBitmap(cached);return;}
        Binding binding=new Binding();view.setTag(binding);
        try {
            binding.task=WORK.submit(()->{
                Bitmap image=fetch(source);
                if(image!=null && !Thread.currentThread().isInterrupted()) {
                    CACHE.put(source,image);
                    view.post(()->{if(view.getTag()==binding && view.isAttachedToWindow())view.setImageBitmap(image);});
                }
            });
        } catch(RejectedExecutionException ignored) { /* Keep placeholder under scroll pressure. */ }
    }
    private static Bitmap fetch(String source) {
        HttpURLConnection connection=null;
        try {
            URL url=new URL(source);
            if(!"https".equals(url.getProtocol()) || url.getUserInfo()!=null) return null;
            connection=(HttpURLConnection)url.openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(5000);connection.setReadTimeout(5000);
            if(connection.getResponseCode()!=200) return null;
            try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] chunk=new byte[8192];
                for(int n;(n=in.read(chunk))!=-1;){
                    if(Thread.currentThread().isInterrupted() || out.size()+n>3*1024*1024)return null;
                    out.write(chunk,0,n);
                }
                byte[] bytes=out.toByteArray();
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
                if(opts.outWidth<=0 || opts.outHeight<=0 || opts.outWidth>16384 || opts.outHeight>16384)return null;
                opts.inSampleSize=1;
                while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>640)opts.inSampleSize*=2;
                opts.inJustDecodeBounds=false;
                return BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
            }
        } catch(Exception e){return null;}
        finally{if(connection!=null)connection.disconnect();}
    }
    private CatalogPosters() {}
}
