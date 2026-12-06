package com.oooing.cinematv;

import android.graphics.*;
import android.widget.ImageView;
import android.util.LruCache;
import java.util.concurrent.*;
import okhttp3.*;

final class Posters {
    private static final ExecutorService pool=Executors.newFixedThreadPool(3);
    private static final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(12*1024*1024){protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
    static void load(ImageView view,String url,SiteClient site){
        view.setTag(url);Bitmap existing=cache.get(url);if(existing!=null){view.setImageBitmap(existing);return;}
        pool.execute(()->{try(Response r=site.http.newCall(site.request(url).build()).execute()){
            if(!r.isSuccessful()){android.util.Log.w("CinemaTV","POSTER_HTTP "+r.code());return;}BitmapFactory.Options options=new BitmapFactory.Options();options.inPreferredConfig=Bitmap.Config.RGB_565;
            Bitmap bitmap=BitmapFactory.decodeStream(r.body().byteStream(),null,options);if(bitmap==null){android.util.Log.w("CinemaTV","POSTER_DECODE_FAILED");return;}cache.put(url,bitmap);
            view.post(()->{if(url.equals(view.getTag()))view.setImageBitmap(bitmap);});
        }catch(Exception e){android.util.Log.w("CinemaTV","POSTER_FAILED "+e.getClass().getSimpleName()+" "+(e.getCause()==null?"":e.getCause().getClass().getSimpleName()));}});
    }
}
