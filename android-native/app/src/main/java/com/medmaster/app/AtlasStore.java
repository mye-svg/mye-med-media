package com.medmaster.app;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Downloads the light copy of a 3D atlas once, file by file, and keeps it in the app's own folder.
 * Only the groups the site marks as light are fetched: everything else stays on the server.
 */
final class AtlasStore {

    private static final String TAG = "MYE_ATLAS";

    static final class Entry {
        String path;
        long size;
    }

    interface Progress {
        void onProgress(long done, long total, String file);
        void onDone(boolean ok, String error);
    }

    static final class Atlas {
        final String id, title, url, root;
        final int liteMb;
        final String[] prefixes;

        Atlas(String id, String title, String url, String root, int liteMb, String[] prefixes) {
            this.id = id;
            this.title = title;
            this.url = url;
            this.root = root;
            this.liteMb = liteMb;
            this.prefixes = prefixes;
        }
    }

    static final Atlas ATLAS = new Atlas("atlas", "الأطلس ثلاثي الأبعاد — الجديد",
            "https://mye-med.pages.dev/atlas/manifest-offline.json", "/atlas/", 36,
            new String[]{"/atlas/data-lite/", "/atlas/data-f-lite/", "/atlas/path/"});

    static final Atlas ATLAS3D = new Atlas("atlas3d", "الأطلس ثلاثي الأبعاد — المتقدم",
            "https://mye-med.pages.dev/atlas3d/manifest-offline.json", "/atlas3d/", 32,
            new String[]{"/atlas3d/layers/", "/atlas3d/jsm/", "/atlas3d/utils/"});

    static Atlas[] all() { return new Atlas[]{ATLAS, ATLAS3D}; }

    private AtlasStore() { }

    static File dir(Context c, Atlas a) {
        return new File(c.getFilesDir(), "atlas/" + a.id);
    }

    static boolean ready(Context c, Atlas a) {
        return new File(dir(c, a), ".complete").isFile() && new File(dir(c, a), "index.html").isFile();
    }

    /** the size the manifest promised, remembered from the last time it was read */
    static long total(Context c, Atlas a) {
        File f = new File(dir(c, a), ".total");
        if (!f.isFile()) return 0;
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f));
            String line = r.readLine();
            r.close();
            return Long.parseLong(line.trim());
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "AtlasStore.java:80: " + t);
            return 0;
        }
    }

    static void saveTotal(Context c, Atlas a, long bytes) {
        try {
            File d = dir(c, a);
            d.mkdirs();
            java.io.FileWriter w = new java.io.FileWriter(new File(d, ".total"));
            w.write(Long.toString(bytes));
            w.close();
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "AtlasStore.java:92: " + swallowed); }
    }

    /** read the manifest once so the screen can say "0.8 of 36 MB" without hard-coded numbers */
    static void fetchTotal(final Context c, final Atlas a, final Runnable then) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    List<Entry> files = plan(a);
                    long total = 0;
                    for (int i = 0; i < files.size(); i++) total += files.get(i).size;
                    if (total > 0) saveTotal(c, a, total);
                } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "AtlasStore.java:104: " + swallowed); }
                if (then != null) then.run();
            }
        }, "mye-atlas-total").start();
    }

    static long sizeOnDisk(Context c, Atlas a) {
        return dirSize(dir(c, a));
    }

    private static long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        // a half-written ".part" is not a downloaded file: counting it would make the size on the
        // phone disagree with the size the download promised
        if (f.isFile()) return (f.getName().startsWith(".") || f.getName().endsWith(".part")) ? 0 : f.length();
        File[] kids = f.listFiles();
        long n = 0;
        if (kids != null) for (int i = 0; i < kids.length; i++) n += dirSize(kids[i]);
        return n;
    }

    static void clear(Context c, Atlas a) {
        wipe(dir(c, a));
    }

    private static void wipe(File f) {
        if (f == null || !f.exists()) return;
        if (f.isFile()) { f.delete(); return; }
        File[] kids = f.listFiles();
        if (kids != null) for (int i = 0; i < kids.length; i++) wipe(kids[i]);
        f.delete();
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        c.connect();
        if (c.getResponseCode() / 100 != 2) throw new Exception("HTTP " + c.getResponseCode());
        InputStream in = c.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int r;
        while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
        in.close();
        c.disconnect();
        return out.toString("UTF-8");
    }

    /** the light file list of one atlas, worked out from the manifest */
    static List<Entry> plan(Atlas a) throws Exception {
        JSONObject root = new JSONObject(get(a.url));
        JSONArray files = root.getJSONArray("files");
        List<Entry> out = new ArrayList<Entry>();
        for (int i = 0; i < files.length(); i++) {
            JSONObject f = files.getJSONObject(i);
            String path = f.optString("path");
            if (path.length() == 0) continue;
            boolean keep = false;
            // the entry files that start the atlas
            if (!path.startsWith(a.root)) continue;
            String rest = path.substring(a.root.length());
            if (!rest.matches("[A-Za-z0-9_.-]+(/[A-Za-z0-9_.-]+)*") ||
                    rest.matches("(^|.*/)[.]{1,2}(/.*|$)")) continue;
            if (!rest.contains("/")) keep = true;
            for (int p = 0; p < a.prefixes.length && !keep; p++) {
                if (path.startsWith(a.prefixes[p])) keep = true;
            }
            if (!keep) continue;
            Entry e = new Entry();
            e.path = path;
            e.size = f.optLong("size", 0);
            if (e.size > 0) out.add(e);
        }
        return out;
    }

    /** a plain sentence for the reader instead of a raw exception */
    static String reason(Context ctx, Throwable t) {
        String m = String.valueOf(t);
        if (m.contains("ENOSPC") || m.toLowerCase(java.util.Locale.US).contains("no space left"))
            return S.t(ctx, "المساحة على الموبايل مش كفاية. امسح حاجات وجرب تاني.",
                    "The phone is out of space. Free some room and try again.");
        if (t instanceof java.net.UnknownHostException || t instanceof java.net.SocketTimeoutException
                || t instanceof java.net.ConnectException)
            return S.t(ctx, "مفيش نت أو الاتصال اتقطع. جرب تاني والنت شغال.",
                    "No connection, or it dropped. Try again when you are online.");
        if (m.contains("did not match manifest") || m.contains("larger than manifest"))
            return S.t(ctx, "ملف من الأطلس نزل ناقص. جرب التنزيل تاني.",
                    "One atlas file came down incomplete. Start the download again.");
        return S.t(ctx, "حصلت مشكلة في التنزيل. جرب تاني.",
                "Something went wrong during the download. Try again.");
    }

    /** downloads the light copy; call from a background thread */
    static synchronized void download(Context ctx, Atlas a, Progress p) {
        try {
            List<Entry> files = plan(a);
            if (files.isEmpty()) throw new java.io.IOException("No atlas files in manifest");
            File marker = new File(dir(ctx, a), ".complete");
            if (marker.exists() && !marker.delete()) throw new java.io.IOException("Cannot reset download status");
            long total = 0;
            for (int i = 0; i < files.size(); i++) total += files.get(i).size;
            if (total > 0) saveTotal(ctx, a, total);
            long done = 0;
            for (int i = 0; i < files.size(); i++) {
                Entry e = files.get(i);
                File out = new File(dir(ctx, a), e.path.substring(a.root.length()));
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                if (!(out.exists() && out.length() == e.size)) {
                    HttpURLConnection c = (HttpURLConnection) new URL("https://mye-med.pages.dev" + e.path).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(45000);
                    File temp = new File(out.getPath() + ".part");
                    try {
                        if (c.getResponseCode() != 200 || !"mye-med.pages.dev".equals(c.getURL().getHost()))
                            throw new java.io.IOException("Atlas file unavailable");
                        try (InputStream in = c.getInputStream(); FileOutputStream fo = new FileOutputStream(temp)) {
                            byte[] buf = new byte[32768];
                            int r;
                            long bytes = 0;
                            while ((r = in.read(buf)) != -1) {
                                bytes += r;
                                if (bytes > e.size) throw new java.io.IOException("Atlas file larger than manifest");
                                fo.write(buf, 0, r);
                            }
                        }
                        if (temp.length() != e.size || !temp.renameTo(out))
                            throw new java.io.IOException("Atlas file did not match manifest");
                    } finally {
                        c.disconnect();
                        if (temp.exists()) temp.delete();
                    }
                }
                done += e.size;
                if (p != null) p.onProgress(done, total, e.path);
            }
            if (!new File(dir(ctx, a), "index.html").isFile() || !marker.createNewFile())
                throw new java.io.IOException("Atlas entry point unavailable");
            if (p != null) p.onDone(true, null);
        } catch (Throwable t) {
            Log.w(TAG, "download " + a.id + ": " + t);
            if (p != null) p.onDone(false, reason(ctx, t));
        }
    }
}
