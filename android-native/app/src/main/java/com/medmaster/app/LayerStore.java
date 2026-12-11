package com.medmaster.app;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * The layered 3D atlas: the /layers page, its script and the seven layer files it names in
 * /cand/layers/manifest.json. Around four megabytes in total, kept on the phone so the viewer
 * opens with no connection. The page is served from the app's own asset domain, so its relative
 * "./layers.js" and "cand/layers/..." lookups land on the copies stored here.
 */
final class LayerStore {

    private static final String BASE = "https://mye-med.pages.dev";
    static final String PAGE = BASE + "/layers";
    static final String SCRIPT = BASE + "/layers.js";
    static final String MANIFEST = BASE + "/cand/layers/manifest.json";

    interface Progress {
        void onProgress(long done, long total, String file);
        void onDone(boolean ok, String error);
    }

    private LayerStore() { }

    static File dir(Context c) {
        return new File(c.getFilesDir(), "layers");
    }

    static boolean ready(Context c) {
        return new File(dir(c), ".complete").isFile() && new File(dir(c), "index.html").isFile();
    }

    static long sizeOnDisk(Context c) {
        return size(dir(c));
    }

    static long total(Context c) {
        File f = new File(dir(c), ".total");
        if (!f.isFile()) return 0;
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f));
            String line = r.readLine();
            r.close();
            return Long.parseLong(line.trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    private static void saveTotal(Context c, long bytes) {
        try {
            File d = dir(c);
            d.mkdirs();
            java.io.FileWriter w = new java.io.FileWriter(new File(d, ".total"));
            w.write(Long.toString(bytes));
            w.close();
        } catch (Throwable ignored) { }
    }

    static void clear(Context c) {
        wipe(dir(c));
    }

    private static void wipe(File f) {
        if (f == null || !f.exists()) return;
        if (f.isFile()) { f.delete(); return; }
        File[] kids = f.listFiles();
        if (kids != null) for (int i = 0; i < kids.length; i++) wipe(kids[i]);
        f.delete();
    }

    private static long size(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long n = 0;
        File[] kids = f.listFiles();
        if (kids != null) for (int i = 0; i < kids.length; i++) n += size(kids[i]);
        return n;
    }

    /** read the manifest once so the screen can show a real size before anything is downloaded */
    static void fetchTotal(final Context c, final Runnable then) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    long total = scriptBytes() + 4096; // page + script are small; the manifest is exact
                    JSONObject root = new JSONObject(text(MANIFEST));
                    java.util.Iterator<String> keys = root.keys();
                    while (keys.hasNext()) {
                        JSONObject layer = root.optJSONObject(keys.next());
                        if (layer != null) total += layer.optLong("bytes", 0);
                    }
                    saveTotal(c, total);
                } catch (Throwable ignored) { }
                if (then != null) then.run();
            }
        }, "mye-layers-total").start();
    }

    private static long scriptBytes() {
        try { return text(SCRIPT).length(); } catch (Throwable t) { return 0; }
    }

    /** downloads the page, the script and every layer; safe to call again after an interruption */
    static synchronized void download(Context ctx, Progress p) {
        try {
            File root = dir(ctx);
            root.mkdirs();
            new File(root, ".complete").delete();

            byte[] page = bytes(PAGE);
            write(new File(root, "index.html"), page);
            byte[] js = bytes(SCRIPT);
            write(new File(root, "layers.js"), js);
            String manifest = text(MANIFEST);
            File mf = new File(root, "cand/layers/manifest.json");
            mf.getParentFile().mkdirs();
            write(mf, manifest.getBytes("UTF-8"));

            JSONObject rootJson = new JSONObject(manifest);
            java.util.List<String> paths = new java.util.ArrayList<String>();
            java.util.List<Long> sizes = new java.util.ArrayList<Long>();
            java.util.Iterator<String> keys = rootJson.keys();
            while (keys.hasNext()) {
                JSONObject layer = rootJson.optJSONObject(keys.next());
                if (layer == null) continue;
                String file = layer.optString("file", "");
                if (file.length() == 0) continue;
                paths.add(file);
                sizes.add(layer.optLong("bytes", 0));
            }
            // parts.json is not published yet; take it when it is there
            paths.add("cand/layers/parts.json");
            sizes.add(0L);

            long total = page.length + js.length + manifest.getBytes("UTF-8").length;
            for (int i = 0; i < sizes.size(); i++) total += sizes.get(i);
            saveTotal(ctx, total);

            long done = page.length + js.length + manifest.getBytes("UTF-8").length;
            for (int i = 0; i < paths.size(); i++) {
                String path = paths.get(i);
                File out = new File(root, path);
                out.getParentFile().mkdirs();
                long want = sizes.get(i);
                if (out.isFile() && (want <= 0 || out.length() == want)) {
                    done += out.length();
                    if (p != null) p.onProgress(done, total, path);
                    continue;
                }
                byte[] data;
                try {
                    data = bytes(BASE + "/" + path);
                } catch (Throwable missing) {
                    if (path.endsWith("parts.json")) continue; // not published yet
                    throw missing;
                }
                if (want > 0 && data.length != want) throw new java.io.IOException("size mismatch: " + path);
                File part = new File(out.getPath() + ".part");
                write(part, data);
                if (!part.renameTo(out)) throw new java.io.IOException("cannot store " + path);
                done += data.length;
                if (p != null) p.onProgress(done, total, path);
            }
            write(new File(root, ".complete"), "ok".getBytes("UTF-8"));
            if (p != null) p.onDone(true, "");
        } catch (Throwable t) {
            if (p != null) p.onDone(false, plain(t));
        }
    }

    private static String plain(Throwable t) {
        String m = String.valueOf(t.getMessage());
        if (m.contains("ENOSPC") || m.contains("No space")) return "الذاكرة على الجهاز خلصت.";
        if (m.toLowerCase().contains("host") || m.contains("Unable to resolve")) return "مفيش نت.";
        if (m.contains("size mismatch")) return "ملف من الأطلس نزل ناقص. جرّب تاني.";
        return "حصلت مشكلة في التنزيل. جرّب تاني.";
    }

    private static byte[] bytes(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(20000);
        con.setReadTimeout(60000);
        con.setRequestProperty("User-Agent", "MYE_N");
        int code = con.getResponseCode();
        if (code != 200) {
            con.disconnect();
            throw new java.io.IOException("http " + code + " for " + url);
        }
        InputStream in = con.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[32768];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        con.disconnect();
        return bo.toByteArray();
    }

    private static String text(String url) throws Exception {
        return new String(bytes(url), "UTF-8");
    }

    private static void write(File f, byte[] data) throws Exception {
        FileOutputStream o = new FileOutputStream(f);
        o.write(data);
        o.close();
    }
}
