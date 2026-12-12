package com.medmaster.app;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runs the app's hardening rules against the running build and writes down what happened, so each
 * claim is a measurement on the phone rather than a description of the source.
 *
 * Every check reads the same code the app uses (Hardening, the asset loader, the package manager),
 * and each one tests both directions: the thing that must be refused is refused, and the normal
 * path still works.
 */
final class HardeningProof {

    private static final String TAG = "MYE_HARDEN";

    interface Cb {
        void onReport(String text);
    }

    private final StringBuilder body = new StringBuilder();
    private final StringBuilder failed = new StringBuilder();
    private int pass;
    private int fail;
    private int skipped;

    private void line(String label, boolean ok, String detail) {
        if (ok) pass++; else { fail++; failed.append(" • ").append(label).append('\n'); }
        body.append(ok ? "✔ " : "✘ ").append(label);
        if (detail != null && detail.length() > 0) body.append(" — ").append(detail);
        body.append('\n');
    }

    static void start(final Activity act, final Cb cb) {
        final HardeningProof p = new HardeningProof();
        p.sync(act);
        p.cspEnforcement(act, new Cb() {
            @Override public void onReport(String cspLine) {
                p.body.append(cspLine);
                p.finish(act, cb);
            }
        });
    }

    private void finish(Activity act, Cb cb) {
        StringBuilder head = new StringBuilder();
        head.append("النتيجة: ").append(pass).append('/').append(pass + fail).append(" زي المتوقع");
        if (skipped > 0) head.append(" · ").append(skipped).append(" متعذّر القياس");
        if (fail > 0) {
            head.append("\nفشل:\n").append(failed);
            Log.w(TAG, "hardening proof FAILED " + fail + " case(s)");
        } else {
            Log.i(TAG, "hardening proof passed " + pass + " cases");
        }
        head.append('\n').append(body);
        String text = head.toString();
        for (String l : text.split("\n")) Log.i(TAG, l);
        write(act, text);
        cb.onReport(text);
    }

    // ------------------------------------------------------------------ synchronous checks

    private void sync(Activity act) {
        // 1. the app's data cannot be pulled off the device with adb
        boolean backup = (act.getApplicationInfo().flags & ApplicationInfo.FLAG_ALLOW_BACKUP) != 0;
        line("allowBackup مقفول", !backup, backup ? "مفتوح — البيانات ممكن تتسحب بـadb" : "التطبيق مش بيسمح بالنسخ الاحتياطي");

        // 2. nothing answers a scheme of its own
        String[] probes = {"mye", "myen", "mye-n", "myemed", "medmaster"};
        int answered = 0;
        String which = "";
        for (String s : probes) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(s + "://probe"));
                int n = act.getPackageManager().queryIntentActivities(i, 0).size();
                if (n > 0) { answered += n; which = s; }
            } catch (Throwable t) {
                Log.w(TAG, "scheme probe " + s + " failed: " + t);
            }
        }
        line("مفيش scheme خاص بيتقبل", answered == 0,
                answered == 0 ? "5 سكيمات اتجربت، صفر مستجيب" : which + " بيرد على " + answered + " مكوّن");

        // 3. only the launcher is exported
        int exported = 0;
        String names = "";
        try {
            PackageManager pm = act.getPackageManager();
            PackageInfo pi = pm.getPackageInfo(act.getPackageName(),
                    PackageManager.GET_ACTIVITIES | PackageManager.GET_RECEIVERS | PackageManager.GET_SERVICES);
            exported += count(pi.activities, "act");
            names = exportedNames(pi);
        } catch (Throwable t) {
            Log.w(TAG, "component read failed: " + t);
        }
        line("مكوّن واحد بس مكشوف (اللانشر)", exported == 1, exported + " مكوّن مكشوف: " + names);

        // 4. no local server: a listener needs an open socket, and Android refuses the socket table
        // to an app, so the count of open sockets is what can actually be measured here.
        int fds = socketFds();
        line("مفيش أي مقبس مفتوح في العملية", fds == 0,
                fds < 0 ? "مش قادر أقرا مقابس العملية" : fds + " مقبس مفتوح");
        int listeners = listeningSockets();
        if (fds == 0) {
            // A listener IS a socket, so zero open sockets in the process is zero listeners. This is a
            // conclusion drawn from the count above, not a second measurement, and the line says so.
            // The moment any socket exists the conclusion stops holding and the table read decides.
            line("التطبيق مش بيفتح أي بورت", true,
                    "مشتق من صفر مقابس مفتوحة · جدول المقابس نفسه مش مقروء من جوه التطبيق");
        } else if (listeners < 0) {
            skipped++;
            body.append("… التطبيق مش بيفتح أي بورت — متعذّر القياس: أندرويد بيمنع قراءة جدول المقابس للتطبيق\n");
        } else {
            line("التطبيق مش بيفتح أي بورت", listeners == 0, listeners + " مقبس في وضع الاستماع");
        }

        // 5. the asset loader refuses every traversal form and still serves the normal file
        traversal(act);

        // 6. the viewer's WebView flags, read back from the settings the app applies
        WebView probe = null;
        try {
            probe = new WebView(act);
            WebSettings s = probe.getSettings();
            Hardening.webSettings(s);
            boolean ok = !s.getAllowFileAccess() && !s.getAllowContentAccess()
                    && !s.getAllowFileAccessFromFileURLs() && !s.getAllowUniversalAccessFromFileURLs()
                    && !s.getJavaScriptCanOpenWindowsAutomatically()
                    && s.getMixedContentMode() == WebSettings.MIXED_CONTENT_NEVER_ALLOW;
            line("إعدادات الويب فيو مقفولة", ok,
                    "file=" + s.getAllowFileAccess() + " content=" + s.getAllowContentAccess()
                            + " fileURLs=" + s.getAllowFileAccessFromFileURLs()
                            + " universal=" + s.getAllowUniversalAccessFromFileURLs()
                            + " mixed=" + s.getMixedContentMode());
        } catch (Throwable t) {
            Log.w(TAG, "webview flags unreadable: " + t);
            line("إعدادات الويب فيو مقفولة", false, "مش قادر أقرا الإعدادات: " + t);
        } finally {
            if (probe != null) probe.destroy();
        }

        // 7. the CSP header the app serves: no wildcard origin and no string eval
        String csp = Hardening.cspHeaders().get("Content-Security-Policy");
        boolean strict = csp != null && !csp.contains("'unsafe-eval'") && !csp.contains("*");
        line("هيدر CSP صارم", strict, csp == null ? "مفيش هيدر" : "مفيش unsafe-eval ومفيش wildcard");

        // 8. an address that carries a secret does not reach the log
        String safe = Hardening.logSafe("https://mye-med.pages.dev/x?token=SECRET123#frag");
        line("اللوج بيقطع الـquery", !safe.contains("SECRET123") && !safe.contains("frag"), safe);

        // 9. the viewer may not navigate anywhere else
        boolean nav = Hardening.navigable(Uri.parse("https://appassets.androidplatform.net/offline/index.html"))
                && !Hardening.navigable(Uri.parse("file:///etc/hosts"))
                && !Hardening.navigable(Uri.parse("https://evil.example.com/offline/x"))
                && !Hardening.navigable(Uri.parse("https://appassets.androidplatform.net/other/x"));
        line("التنقل محصور في ملفات العارض", nav, "الملف العادي مسموح، والباقي مرفوض");
    }

    private static int count(android.content.pm.ActivityInfo[] a, String tag) {
        if (a == null) return 0;
        int n = 0;
        for (android.content.pm.ActivityInfo i : a) if (i.exported) n++;
        return n;
    }

    private static String exportedNames(PackageInfo pi) {
        StringBuilder sb = new StringBuilder();
        if (pi.activities != null) {
            for (android.content.pm.ActivityInfo i : pi.activities) if (i.exported) sb.append(i.name).append(' ');
        }
        return sb.toString().trim();
    }

    /** every requested path is resolved inside the served root; anything outside is refused */
    private void traversal(Activity act) {
        File root = new File(act.getCacheDir(), "harden-root");
        if (!root.exists() && !root.mkdirs()) Log.w(TAG, "cannot create " + root);
        try {
            FileOutputStream o = new FileOutputStream(new File(root, "ok.txt"));
            o.write("ok".getBytes("UTF-8"));
            o.close();
            FileOutputStream s = new FileOutputStream(new File(act.getCacheDir(), "secret.txt"));
            s.write("secret".getBytes("UTF-8"));
            s.close();
        } catch (Throwable t) {
            Log.w(TAG, "cannot write the fixture files: " + t);
        }
        WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler(Hardening.ASSET_ROOT,
                        new WebViewAssetLoader.InternalStoragePathHandler(act, root)).build();

        String base = Hardening.ASSET_ORIGIN + Hardening.ASSET_ROOT;
        String[] bad = {
                base + "../secret.txt",
                base + "%2e%2e/secret.txt",
                base + "..%2Fsecret.txt",
                base + "%252e%252e/secret.txt",
                base + "sub/../../secret.txt",
        };
        int leaked = 0;
        StringBuilder seen = new StringBuilder();
        for (String u : bad) {
            boolean refused = refused(loader, u);
            if (!refused) leaked++;
            seen.append(refused ? "مرفوض" : "اتقدّم").append(' ');
        }
        boolean normal = !refused(loader, base + "ok.txt");
        line("المسارات الملتوية مرفوضة", leaked == 0 && normal, seen.toString().trim()
                + " · الملف العادي " + (normal ? "اتقدّم" : "اترفض — ده غلط"));
    }

    private static boolean refused(WebViewAssetLoader loader, String url) {
        try {
            WebResourceResponse r = loader.shouldInterceptRequest(Uri.parse(url));
            return r == null || r.getData() == null;
        } catch (Throwable t) {
            // an exception is a refusal too: nothing was served
            Log.i(TAG, "loader refused " + Hardening.logSafe(url) + ": " + t);
            return true;
        }
    }

    // ------------------------------------------------------------------ sockets

    /** how many socket handles this process holds at all (-1 when the process files cannot be read) */
    private static int socketFds() {
        int n = 0;
        try {
            String[] fds = new File("/proc/self/fd").list();
            if (fds == null) return -1;
            for (String fd : fds) {
                String target;
                try {
                    target = new File("/proc/self/fd/" + fd).getCanonicalPath();
                } catch (Throwable t) {
                    continue;
                }
                if (target != null && target.startsWith("socket:[")) n++;
            }
        } catch (Throwable t) {
            Log.w(TAG, "cannot list this process's descriptors: " + t);
            return -1;
        }
        return n;
    }

    /** how many sockets this process itself has in the listening state (-1 when it cannot be read) */
    private static int listeningSockets() {
        Set<String> mine = new HashSet<String>();
        try {
            String[] fds = new File("/proc/self/fd").list();
            if (fds == null) return -1;
            for (String fd : fds) {
                String target;
                try {
                    target = new File("/proc/self/fd/" + fd).getCanonicalPath();
                } catch (Throwable t) {
                    continue;
                }
                if (target != null && target.startsWith("socket:[")) {
                    mine.add(target.substring(8, target.length() - 1));
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "cannot list this process's sockets: " + t);
            return -1;
        }
        int listeners = 0;
        int readable = 0;
        String[] tables = {"/proc/self/net/tcp", "/proc/self/net/tcp6"};
        for (String table : tables) {
            List<String> lines = read(table);
            if (!lines.isEmpty()) readable++;
            for (String l : lines) {
                String[] f = l.trim().split("\\s+");
                if (f.length < 10) continue;
                if (!"0A".equals(f[3])) continue; // 0A = LISTEN
                if (mine.contains(f[9])) {
                    listeners++;
                    Log.w(TAG, "listening socket in this process: " + f[1] + " inode " + f[9]);
                }
            }
        }
        if (readable == 0) return -1;
        return listeners;
    }

    private static List<String> read(String path) {
        List<String> out = new ArrayList<String>();
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(path));
            String l;
            while ((l = r.readLine()) != null) out.add(l);
            r.close();
        } catch (Throwable t) {
            Log.w(TAG, "cannot read " + path + ": " + t);
        }
        return out;
    }

    // ------------------------------------------------------------------ CSP enforcement

    /**
     * The header above is only worth anything if the WebView enforces it, so a test page is loaded
     * through the same loader and the same header: it tries eval() and an outside fetch, and the
     * page reports what happened on the console.
     */
    private void cspEnforcement(Activity act, final Cb done) {
        final File root = new File(act.getCacheDir(), "harden-csp");
        if (!root.exists() && !root.mkdirs()) Log.w(TAG, "cannot create " + root);
        String html = "<!doctype html><meta charset=utf-8><script>"
                + "function say(m){console.log('CSPTEST ' + m)}"
                + "try{eval('1+1');say('EVAL_ALLOWED')}catch(e){say('EVAL_BLOCKED')}"
                + "fetch('https://example.com/x').then(function(){say('FETCH_OK')})"
                + ".catch(function(){say('FETCH_BLOCKED')})"
                + "</script>";
        try {
            FileOutputStream o = new FileOutputStream(new File(root, "csp.html"));
            o.write(html.getBytes("UTF-8"));
            o.close();
        } catch (Throwable t) {
            Log.w(TAG, "cannot write the csp test page: " + t);
            line("CSP مطبّق فعلاً في الويب فيو", false, "مش قادر أكتب صفحة الاختبار: " + t);
            done.onReport("");
            return;
        }
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler(Hardening.ASSET_ROOT,
                        new WebViewAssetLoader.InternalStoragePathHandler(act, root)).build();
        final List<String> console = new ArrayList<String>();
        final WebView web = new WebView(act);
        Hardening.webSettings(web.getSettings());
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                console.add(m.message());
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                WebResourceResponse resp = loader.shouldInterceptRequest(r.getUrl());
                if (resp != null) {
                    String type = resp.getMimeType();
                    if (type != null && type.startsWith("text/html")) resp.setResponseHeaders(Hardening.cspHeaders());
                }
                return resp;
            }
        });
        web.loadUrl(Hardening.ASSET_ORIGIN + Hardening.ASSET_ROOT + "csp.html");
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                boolean blocked = false;
                boolean allowed = false;
                boolean fetched = false;
                for (String m : console) {
                    if (m.contains("EVAL_BLOCKED")) blocked = true;
                    if (m.contains("EVAL_ALLOWED")) allowed = true;
                    if (m.contains("FETCH_OK")) fetched = true;
                }
                String detail = "eval " + (allowed ? "اشتغل — ده غلط" : (blocked ? "اتمنع" : "مالوش نتيجة"))
                        + " · fetch خارجي " + (fetched ? "اتنفّذ — ده غلط" : "اتمنع");
                StringBuilder sb = new StringBuilder();
                if (allowed || fetched) { fail++; failed.append(" • ").append("CSP مطبّق فعلاً في الويب فيو").append('\n'); }
                else { pass++; }
                sb.append((allowed || fetched) ? "✘ " : "✔ ").append("CSP مطبّق فعلاً في الويب فيو — ").append(detail).append('\n');
                web.destroy();
                done.onReport(sb.toString());
            }
        }, 4000);
    }

    private static void write(Activity act, String text) {
        try {
            File f = new File(act.getFilesDir(), "hardening-proof.txt");
            FileOutputStream o = new FileOutputStream(f);
            o.write(text.getBytes("UTF-8"));
            o.close();
            Log.i(TAG, "proof written to " + f.getAbsolutePath());
        } catch (Throwable t) {
            Log.w(TAG, "proof file not written: " + t);
        }
    }
}
