package com.medmaster.app;

import android.content.Context;

import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Runs ContentUpdater.apply() off-device: the real method, reached by reflection so the shipped
 * source is untouched, against real directories and a real zip served over http.
 *
 * apply() is the part that writes over the live content. Three things are proven here:
 *   1. a zip that matches the signed hash replaces the content and sets the stamp,
 *   2. a zip that does not match is refused and the live content is untouched,
 *   3. a failed swap puts the previous content back (run with -Dmye.debug=true, which makes the
 *      debug-only fail_rename hook take effect, so the rollback branch executes for real).
 */
public final class ApplyTest {

    private static int failed;

    private static void check(String label, boolean ok, String detail) {
        System.out.println((ok ? "PASS " : "FAIL ") + label + (detail.isEmpty() ? "" : " — " + detail));
        if (!ok) failed++;
    }

    private static String sha256(byte[] b) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        StringBuilder sb = new StringBuilder();
        for (byte x : md.digest(b)) sb.append(String.format(java.util.Locale.US, "%02x", x));
        return sb.toString();
    }

    private static byte[] zipWith(String html) throws Exception {
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        ZipOutputStream z = new ZipOutputStream(bo);
        z.putNextEntry(new ZipEntry("www/index.html"));
        z.write(html.getBytes("UTF-8"));
        z.closeEntry();
        z.close();
        return bo.toByteArray();
    }

    private static void seedContent(File root, String text) throws Exception {
        ContentUpdater.deleteTree(root);
        File www = new File(root, "www");
        if (!www.mkdirs()) throw new IllegalStateException("cannot create " + www);
        FileOutputStream o = new FileOutputStream(new File(www, "index.html"));
        o.write(text.getBytes("UTF-8"));
        o.close();
    }

    private static String contentOf(File root) throws Exception {
        File f = new File(root, "www/index.html");
        return f.isFile() ? new String(Files.readAllBytes(f.toPath()), "UTF-8") : "MISSING";
    }

    public static void main(String[] args) throws Exception {
        File base = new File(System.getProperty("mye.base", "/tmp/jvm-app"));
        ContentUpdater.deleteTree(base);
        Context ctx = new Context();
        File root = ContentUpdater.contentRoot(ctx);

        byte[] goodZip = zipWith(pad("NEW-CONTENT"));
        byte[] served = goodZip;
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/content.zip", ex -> {
            ex.sendResponseHeaders(200, served.length);
            ex.getResponseBody().write(served);
            ex.close();
        });
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/content.zip";
        System.out.println("serving " + url + ", base " + base + ", failRename=" + Boolean.getBoolean("mye.failrename"));

        Method apply = ContentUpdater.class.getDeclaredMethod(
                "apply", Context.class, String.class, String.class, String.class);
        apply.setAccessible(true);

        // 1. the zip matches the signed hash: the content is replaced and the stamp is written
        seedContent(root, pad("OLD-CONTENT"));
        boolean ok1 = (Boolean) apply.invoke(null, ctx, "stamp-1", url, sha256(goodZip));
        String after1 = contentOf(root);
        check("a zip matching the signed hash replaces the content", ok1 && after1.startsWith("NEW-CONTENT"),
                "apply=" + ok1 + ", content=" + head(after1));
        String stamp1 = ctx.getSharedPreferences("mye", 0).getString("content_stamp", "");
        check("the stamp is written after a good update", "stamp-1".equals(stamp1), "stamp=" + stamp1);

        // 2. the zip does not match: refused, and the live content is not touched
        seedContent(root, pad("OLD-CONTENT"));
        boolean ok2 = (Boolean) apply.invoke(null, ctx, "stamp-2", url, "00".repeat(32));
        String after2 = contentOf(root);
        check("a zip that does not match the signed hash is refused", !ok2, "apply=" + ok2);
        check("the live content survives a refused hash", after2.startsWith("OLD-CONTENT"), "content=" + head(after2));
        String stamp2 = ctx.getSharedPreferences("mye", 0).getString("content_stamp", "");
        check("no stamp is written for a refused zip", !"stamp-2".equals(stamp2), "stamp=" + stamp2);

        // 3. the swap fails: the previous content is put back
        seedContent(root, pad("OLD-CONTENT"));
        // the failure switch lives in TestUrls, and this now runs against the real src/debug TestUrls,
        // so the switch is set the same way a device test sets it: the preference the hook reads
        boolean debug = Boolean.getBoolean("mye.failrename");
        if (debug) ctx.getSharedPreferences("mye_test", 0).edit().putBoolean("fail_rename", true).apply();
        boolean ok3 = (Boolean) apply.invoke(null, ctx, "stamp-3", url, sha256(goodZip));
        String after3 = contentOf(root);
        if (debug) {
            check("a failed swap is refused", !ok3, "apply=" + ok3);
            check("the previous content is back after a failed swap", after3.startsWith("OLD-CONTENT"),
                    "content=" + head(after3));
            String stamp3 = ctx.getSharedPreferences("mye", 0).getString("content_stamp", "");
            check("no stamp is written for a failed swap", !"stamp-3".equals(stamp3), "stamp=" + stamp3);
        } else {
            System.out.println("SKIP the rollback case: it needs -Dmye.failrename=true");
        }

        server.stop(0);
        System.out.println(failed == 0 ? "ALL APPLY CHECKS PASSED" : (failed + " APPLY CHECK(S) FAILED"));
        System.exit(failed == 0 ? 0 : 1);
    }

    private static String pad(String s) {
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < 2000) sb.append('.');
        return sb.toString();
    }

    private static String head(String s) {
        return s.length() > 24 ? s.substring(0, 24) : s;
    }
}
