package com.medmaster.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Card images: memory cache -> disk cache (app cache dir) -> download once.
 * A part that has been seen once keeps its pictures with no connection.
 */
final class Images {

    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(20 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static File dir;

    private Images() {}

    static void load(final Context ctx, final ImageView iv, final String url) {
        if (url == null || url.length() == 0) {
            iv.setTag(null);
            iv.setImageDrawable(null);
            return;
        }
        Bitmap b = CACHE.get(url);
        if (b != null) {
            iv.setTag(url);
            iv.setImageBitmap(b);
            return;
        }
        iv.setTag(url);
        iv.setImageDrawable(null);
        final Context app = ctx.getApplicationContext();
        POOL.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bm = fetch(app, url);
                if (bm == null) return;
                CACHE.put(url, bm);
                UI.post(new Runnable() {
                    @Override public void run() {
                        if (url.equals(iv.getTag())) iv.setImageBitmap(bm);
                    }
                });
            }
        });
    }

    private static File cacheFile(Context c, String url) {
        if (dir == null) dir = new File(c.getCacheDir(), "img");
        if (!dir.exists()) dir.mkdirs();
        String name = url.substring(url.lastIndexOf('/') + 1);
        return new File(dir, name);
    }

    static boolean cached(Context c, String url) {
        if (url == null || url.length() == 0) return false;
        File f = cacheFile(c.getApplicationContext(), url);
        return f.exists() && f.length() > 0;
    }

    private static Bitmap fetch(Context c, String url) {
        try {
            File f = cacheFile(c, url);
            if (!f.exists() || f.length() == 0) {
                HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
                con.setConnectTimeout(15000);
                con.setReadTimeout(30000);
                con.setRequestProperty("User-Agent", "MYE_N");
                InputStream in = con.getInputStream();
                FileOutputStream out = new FileOutputStream(f);
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.close();
                in.close();
                con.disconnect();
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int scale = 1;
            while (o.outWidth / scale > 1600) scale *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = scale;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (Throwable t) {
            Log.w("MYE_IMG", "image failed " + pathOnly(url) + ": " + t);
            return null;
        }
    }

    /** log the path only: a query string can carry a token */
    private static String pathOnly(String url) {
        if (url == null) return "";
        int q = url.indexOf('?');
        String p = q >= 0 ? url.substring(0, q) : url;
        return p.length() > 120 ? p.substring(0, 120) : p;
    }
}
