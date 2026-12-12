package com.medmaster.app;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * The layered 3D atlas, driven entirely by the manifest the site publishes.
 *
 * Nothing about the file list is written in this class: it reads /cand/layers/manifest.json, keeps
 * a stamp of the manifest generation, and on every sync downloads only the entries that are new or
 * changed and drops the ones that disappeared. A new layer, parts.json or cards.json added to the
 * manifest reaches the phone without a new APK.
 *
 * The page and its script are the shell that renders those files; they are stamped the same way.
 */
final class LayerStore {

    private static final String BASE = "https://mye-med.pages.dev";
    static final String PAGE = BASE + "/layers";
    static final String SCRIPT = BASE + "/layers.js";
    static final String MANIFEST = BASE + "/cand/layers/manifest.json";
    static final String MANIFEST_SIG = MANIFEST + ".sig";

    interface Progress {
        void onProgress(long done, long total, String file);
        void onDone(boolean ok, String error, boolean changed);
    }

    interface UpdateCb {
        /** changed=true when the published manifest is not the one on the phone */
        void onResult(boolean changed, long deltaBytes);
    }

    private static final class Entry {
        String path;
        long bytes;
        String hash;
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
        return readLong(new File(dir(c), ".total"));
    }

    private static String localGeneration(Context c) {
        return readText(new File(dir(c), ".gen"));
    }

    /**
     * Data files the viewer page reads beside the layer files. The manifest does not list them yet,
     * so they are fetched by name and kept in step by length; a name that the site does not serve is
     * skipped. Once the manifest carries them, that path takes over and this list stops mattering.
     */
    static final String[] COMPANIONS = {"cards.json", "sysmap.json", "parts.json"};

    private static String companionUrl(String name) {
        return BASE + "/cand/layers/" + name;
    }

    /** the bytes of a companion file, or null when the site does not serve it */
    private static byte[] maybe(String url) {
        try {
            return bytes(url);
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "LayerStore.maybe: " + t);
            return null;
        }
    }

    /**
     * The manifest carries the hash of every layer file, so it is the thing an attacker would
     * rewrite. It is only believed when the site's detached signature over its exact bytes checks
     * out against the key built into the app.
     */
    static byte[] signedManifest(Context ctx) throws Exception {
        byte[] raw = bytes(MANIFEST);
        byte[] sig;
        try {
            sig = bytes(MANIFEST_SIG);
        } catch (Throwable t) {
            // a manifest published without its .sig is the same thing as an unsigned manifest
            android.util.Log.w("MYE_ERR", "LayerStore.signedManifest: " + t);
            throw new java.io.IOException("unsigned manifest");
        }
        String bad = UpdateTrust.manifestProblem(ctx, raw, sig);
        if (bad != null) throw new java.io.IOException("manifest not trusted: " + bad);
        return raw;
    }

    // ------------------------------------------------------------------ bundled copy

    private static final String BUNDLE = "atlas-bundle";
    private static boolean seeded;

    /**
     * The layered atlas ships inside the APK: the old WebView app had its atlas on the phone, so a
     * reader on a weak connection must not open the app and find the atlas missing. The bundle is
     * copied into the same folder the downloader writes, with the same bookkeeping, so the viewer
     * opens immediately and a later published generation still updates over it.
     *
     * Returns true when this call did the copy.
     */
    static synchronized boolean seedFromAssets(Context ctx) {
        if (seeded || ready(ctx)) { seeded = true; return false; }
        long started = android.os.SystemClock.elapsedRealtime();
        File root = dir(ctx);
        if (!root.exists() && !root.mkdirs()) {
            android.util.Log.w("MYE_ERR", "LayerStore.seed: cannot create " + root);
            return false;
        }
        long total = 0;
        int copied = 0;
        try {
            java.util.List<String> names = new java.util.ArrayList<String>();
            collect(ctx, BUNDLE, names);
            for (int i = 0; i < names.size(); i++) {
                String rel = names.get(i);
                InputStream in = ctx.getAssets().open(BUNDLE + "/" + rel);
                File out = new File(root, rel);
                out.getParentFile().mkdirs();
                File part = new File(out.getPath() + ".part");
                FileOutputStream o = new FileOutputStream(part);
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
                in.close();
                o.close();
                if (!part.renameTo(out)) throw new java.io.IOException("cannot store " + rel);
                total += out.length();
                copied++;
            }
            File mf = new File(root, "cand/layers/manifest.json");
            if (!mf.isFile()) throw new java.io.IOException("bundled manifest missing");
            String text = readText(mf);
            write(new File(root, ".total"), Long.toString(total).getBytes("UTF-8"));
            write(new File(root, ".gen"), generation(text).getBytes("UTF-8"));
            write(new File(root, ".complete"), "ok".getBytes("UTF-8"));
            seeded = true;
            android.util.Log.i("MYE_ATLAS", "seeded " + copied + " files, " + total + " bytes in "
                    + (android.os.SystemClock.elapsedRealtime() - started) + " ms");
            return true;
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "LayerStore.seed: " + t);
            return false;
        }
    }

    /** every file under the bundle, as paths relative to it */
    private static void collect(Context ctx, String dir, java.util.List<String> out) throws java.io.IOException {
        String[] names = ctx.getAssets().list(dir);
        if (names == null || names.length == 0) return;
        for (int i = 0; i < names.length; i++) {
            String child = dir + "/" + names[i];
            String[] deeper = ctx.getAssets().list(child);
            if (deeper != null && deeper.length > 0) collect(ctx, child, out);
            else out.add(child.substring(BUNDLE.length() + 1));
        }
    }

    // ------------------------------------------------------------------ manifest

    private static List<Entry> entries(JSONObject manifest) {
        List<Entry> out = new ArrayList<Entry>();
        Iterator<String> keys = manifest.keys();
        while (keys.hasNext()) {
            JSONObject row = manifest.optJSONObject(keys.next());
            if (row == null) continue;
            String file = row.optString("file", "");
            if (file.length() == 0) continue;
            Entry e = new Entry();
            e.path = file.startsWith("/") ? file.substring(1) : file;
            e.bytes = row.optLong("bytes", 0);
            String h = row.optString("md5", "");
            if (h.length() == 0) h = row.optString("sha256", "");
            if (h.length() == 0) h = row.optString("hash", "");
            e.hash = h;
            out.add(e);
        }
        return out;
    }

    /** the manifest text is the generation: any published change gives a new stamp */
    private static String generation(String manifestText) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(manifestText.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) sb.append(String.format(Locale.US, "%02x", d[i] & 0xff));
            return sb.toString();
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "LayerStore.java:104: " + t);
            return Integer.toHexString(manifestText.hashCode());
        }
    }

    /** does the phone already hold exactly what this manifest lists? */
    private static long missingBytes(Context c, JSONObject manifest) {
        long missing = 0;
        List<Entry> list = entries(manifest);
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            File f = new File(dir(c), e.path);
            if (!matches(f, e)) missing += e.bytes > 0 ? e.bytes : 0;
        }
        return missing;
    }

    private static boolean matches(File f, Entry e) {
        if (!f.isFile()) return false;
        if (e.bytes > 0 && f.length() != e.bytes) return false;
        if (e.hash != null && e.hash.length() > 0) return e.hash.equalsIgnoreCase(hashOf(f));
        return true;
    }

    private static boolean matches(byte[] data, Entry e) {
        if (e.bytes > 0 && data.length != e.bytes) return false;
        if (e.hash != null && e.hash.length() > 0) return e.hash.equalsIgnoreCase(hashOf(data));
        return true;
    }

    /** ask the site whether the manifest on the phone is still the published one */
    static void checkUpdate(final Context c, final UpdateCb cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String text = new String(signedManifest(c), "UTF-8");
                    JSONObject m = new JSONObject(text);
                    boolean changed = !generation(text).equals(localGeneration(c));
                    cb.onResult(changed, missingBytes(c, m));
                } catch (Throwable t) {
                    cb.onResult(false, 0);
                }
            }
        }, "mye-layers-check").start();
    }

    /**
     * The size the download will actually cost: the viewer page, its script, the manifest and every
     * layer file. It must match what download() adds up, or the card promises 3.6 and the phone
     * shows 4.4 once it is done. The page and the script are measured from Content-Length, so the
     * estimate costs a header, not 800 KB of data.
     */
    static void fetchTotal(final Context c, final Runnable then) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String manifest = new String(signedManifest(c), "UTF-8");
                    JSONObject m = new JSONObject(manifest);
                    long pageLen = remoteLength(PAGE);
                    if (pageLen <= 0) pageLen = bytes(PAGE).length;
                    long scriptLen = remoteLength(SCRIPT);
                    if (scriptLen <= 0) scriptLen = bytes(SCRIPT).length;
                    long total = pageLen + scriptLen + manifest.getBytes("UTF-8").length;
                    List<Entry> list = entries(m);
                    for (int i = 0; i < list.size(); i++) total += list.get(i).bytes;
                    for (int i = 0; i < COMPANIONS.length; i++) {
                        long len = remoteLength(companionUrl(COMPANIONS[i]));
                        if (len > 0) total += len;
                    }
                    File d = dir(c);
                    d.mkdirs();
                    write(new File(d, ".total"), Long.toString(total).getBytes("UTF-8"));
                } catch (Throwable t) {
                    android.util.Log.w("MYE_ERR", "LayerStore.fetchTotal: " + t);
                }
                if (then != null) then.run();
            }
        }, "mye-layers-total").start();
    }

    /** how many bytes a URL will cost, read from Content-Length without downloading the body */
    private static long remoteLength(String url) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(20000);
            con.setReadTimeout(20000);
            con.setRequestProperty("User-Agent", "MYE_N");
            con.setRequestProperty("Accept-Encoding", "identity");
            con.connect();
            long len = con.getContentLength();
            return len;
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "LayerStore.remoteLength: " + t);
            return -1;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    // ------------------------------------------------------------------ sync

    /** brings the phone in line with the published manifest; safe to call again after an interruption */
    static synchronized void download(Context ctx, Progress p) {
        try {
            File root = dir(ctx);
            root.mkdirs();
            new File(root, ".complete").delete();

            byte[] page = bytes(PAGE);
            byte[] js = bytes(SCRIPT);
            String manifest = new String(signedManifest(ctx), "UTF-8");
            JSONObject m = new JSONObject(manifest);
            List<Entry> list = entries(m);

            long total = page.length + js.length + manifest.getBytes("UTF-8").length;
            for (int i = 0; i < list.size(); i++) total += list.get(i).bytes;
            byte[][] extra = new byte[COMPANIONS.length][];
            for (int i = 0; i < COMPANIONS.length; i++) {
                extra[i] = maybe(companionUrl(COMPANIONS[i]));
                if (extra[i] != null) total += extra[i].length;
            }
            write(new File(root, ".total"), Long.toString(total).getBytes("UTF-8"));

            long done = 0;
            write(new File(root, "index.html"), page);
            done += page.length;
            write(new File(root, "layers.js"), js);
            done += js.length;
            File mf = new File(root, "cand/layers/manifest.json");
            mf.getParentFile().mkdirs();
            write(mf, manifest.getBytes("UTF-8"));
            done += manifest.getBytes("UTF-8").length;
            if (p != null) p.onProgress(done, total, "manifest");

            boolean changed = false;
            for (int i = 0; i < list.size(); i++) {
                Entry e = list.get(i);
                File out = new File(root, e.path);
                out.getParentFile().mkdirs();
                if (matches(out, e)) {
                    done += out.length();
                    if (p != null) p.onProgress(done, total, e.path);
                    continue;
                }
                byte[] data = bytes(BASE + "/" + e.path);
                if (!matches(data, e)) throw new java.io.IOException("size mismatch: " + e.path);
                File part = new File(out.getPath() + ".part");
                write(part, data);
                if (!part.renameTo(out)) throw new java.io.IOException("cannot store " + e.path);
                done += data.length;
                changed = true;
                if (p != null) p.onProgress(done, total, e.path);
            }

            for (int i = 0; i < COMPANIONS.length; i++) {
                if (extra[i] == null) continue;
                File out = new File(root, "cand/layers/" + COMPANIONS[i]);
                out.getParentFile().mkdirs();
                if (out.isFile() && out.length() == extra[i].length) {
                    done += extra[i].length;
                    if (p != null) p.onProgress(done, total, COMPANIONS[i]);
                    continue;
                }
                File part = new File(out.getPath() + ".part");
                write(part, extra[i]);
                if (!part.renameTo(out)) throw new java.io.IOException("cannot store " + COMPANIONS[i]);
                done += extra[i].length;
                changed = true;
                if (p != null) p.onProgress(done, total, COMPANIONS[i]);
            }

            changed |= prune(new File(root, "cand/layers"), list);

            write(new File(root, ".gen"), generation(manifest).getBytes("UTF-8"));
            write(new File(root, ".complete"), "ok".getBytes("UTF-8"));
            if (p != null) p.onDone(true, "", changed);
        } catch (Throwable t) {
            if (p != null) p.onDone(false, plain(t), false);
        }
    }

    /** files that left the manifest are removed, so the phone never keeps stale layers */
    private static boolean prune(File dir, List<Entry> keep) {
        if (dir == null || !dir.isDirectory()) return false;
        List<String> names = new ArrayList<String>();
        for (int i = 0; i < keep.size(); i++) {
            String p = keep.get(i).path;
            int slash = p.lastIndexOf('/');
            if (slash >= 0) names.add(p.substring(slash + 1));
        }
        // the copy of the manifest the viewer itself reads, plus the data files beside the layers:
        // prune must not delete them right after the download wrote them
        names.add("manifest.json");
        for (int i = 0; i < COMPANIONS.length; i++) names.add(COMPANIONS[i]);
        boolean removed = false;
        File[] kids = dir.listFiles();
        if (kids == null) return false;
        for (int i = 0; i < kids.length; i++) {
            File k = kids[i];
            if (k.isDirectory()) { removed |= prune(k, keep); continue; }
            if (names.contains(k.getName())) continue;
            if (k.getName().endsWith(".part")) { k.delete(); continue; }
            removed |= k.delete();
        }
        return removed;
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

    /** bytes actually downloaded: bookkeeping files (.total, .gen, .complete) do not count */
    private static long size(File f) {
        if (f == null || !f.exists()) return 0;
        // a half-written ".part" is not a downloaded file: counting it would make the size on the
        // phone disagree with the size the download promised
        if (f.isFile()) return (f.getName().startsWith(".") || f.getName().endsWith(".part")) ? 0 : f.length();
        long n = 0;
        File[] kids = f.listFiles();
        if (kids != null) for (int i = 0; i < kids.length; i++) n += size(kids[i]);
        return n;
    }

    // ------------------------------------------------------------------ plumbing

    private static String plain(Throwable t) {
        String m = String.valueOf(t.getMessage());
        if (m.contains("ENOSPC") || m.contains("No space")) return "الذاكرة على الجهاز خلصت.";
        if (m.toLowerCase(Locale.ROOT).contains("host") || m.contains("Unable to resolve")) return "مفيش نت.";
        if (m.contains("size mismatch")) return "ملف من الأطلس نزل ناقص. جرّب تاني.";
        if (m.contains("unsigned manifest")) return "ملف الأطلس اللي جاي من الموقع مش موقّع. التنزيل اتوقف.";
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

    private static String readText(File f) {
        // a file that is not there yet is the normal first run, not a failure worth logging
        if (f == null || !f.isFile()) return "";
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f));
            String line = r.readLine();
            r.close();
            return line == null ? "" : line.trim();
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "LayerStore.java:320: " + t);
            return "";
        }
    }

    private static long readLong(File f) {
        String text = readText(f);
        if (text.length() == 0) return 0;   // nothing stored yet
        try {
            return Long.parseLong(text);
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "LayerStore.java:328: " + t);
            return 0;
        }
    }

    private static String hashOf(File f) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            InputStream in = new java.io.FileInputStream(f);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            in.close();
            return hex(md.digest());
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "LayerStore.java:342: " + t);
            return "";
        }
    }

    private static String hashOf(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest(data));
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "LayerStore.java:351: " + t);
            return "";
        }
    }

    private static String hex(byte[] d) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < d.length; i++) sb.append(String.format(Locale.US, "%02x", d[i] & 0xff));
        return sb.toString();
    }
}
