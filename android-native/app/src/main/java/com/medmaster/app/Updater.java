package com.medmaster.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.content.pm.PackageInfo;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Native self-update: read version.json, download the newer APK with DownloadManager, install via
 * FileProvider.
 *
 * Nothing is offered and nothing is installed unless the manifest carries our signature and the
 * downloaded file matches the SHA-256 and the size that the signed manifest promised. There is no
 * weaker fallback: a manifest without apkSha256 is refused rather than trusted on md5 alone.
 */
final class Updater {

    private static final String TAG = "MYE_UPDATER";
    private static final String VERSION_URL = "https://mye-med.pages.dev/version.json";
    /**
     * The RSA signature the site publishes beside the manifest. It is NOT version.json.sig: that file
     * now carries a 64-byte Ed25519 signature for the Windows build. This one is 512 Base64
     * characters that decode to a 384-byte RSA-3072 signature over the manifest bytes as served.
     */
    private static final String VERSION_SIG_URL = VERSION_URL + ".rsa.sig";
    private static final String PREFS = "mye_update";
    private static long pendingId = -1;
    private static boolean autoInstall;
    /** what the signed version.json says the update file must be; the file is refused unless it matches */
    private static String expectedSha256 = "";
    private static String expectedMd5 = "";
    private static long expectedSize = 0;
    /** the last reason the app did not offer an update, so the screen can say it instead of guessing */
    private static volatile String refusal = "";

    private Updater() {}

    static String lastRefusal() {
        return refusal;
    }

    static void check(final Activity act) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    byte[] raw;
                    byte[] sig;
                    try {
                        raw = bytes(VERSION_URL);
                    } catch (Throwable net) {
                        refusal = "مش قادر أجيب المانيفست: " + net.getMessage();
                        Log.w(TAG, "update refused: missing-manifest (" + net + ")");
                        return;
                    }
                    try {
                        sig = bytes(VERSION_SIG_URL);
                    } catch (Throwable net) {
                        refusal = "مش قادر أجيب توقيع المانيفست: " + net.getMessage();
                        Log.w(TAG, "update refused: missing-signature (" + net + ")");
                        return;
                    }
                    UpdateTrust.Check checked = UpdateTrust.check(act, raw, sig);
                    if (!checked.ok) {
                        // an unsigned or re-signed manifest is not an update offer: nothing to trust in it
                        refusal = checked.message;
                        Log.w(TAG, "update refused: " + checked.detail());
                        return;
                    }
                    JSONObject v = new JSONObject(new String(raw, "UTF-8"));
                    final int remoteCode = v.optInt("versionCode", 0);
                    final String apkUrl = v.optString("apk", "");
                    final String remoteName = v.optString("versionName", "");
                    expectedMd5 = v.optString("md5", "").trim();
                    expectedSha256 = v.optString("apkSha256", "").trim();
                    expectedSize = v.optLong("size", 0);
                    String missing = manifestGaps(expectedSha256, expectedSize);
                    if (missing != null) {
                        refusal = missing;
                        Log.w(TAG, "signed version.json cannot vouch for a file: " + missing);
                        return;
                    }
                    int localCode = act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionCode;
                    if (remoteCode <= localCode) {
                        // a replay of an older, validly signed manifest is not an update; it is refused
                        // and said out loud, so a stale channel is a log line and not a mystery
                        Log.i(TAG, "update refused: not-newer (signed versionCode " + remoteCode
                                + " <= installed " + localCode + ")");
                        return;
                    }
                    if (apkUrl.length() == 0) {
                        refusal = "المانيفست الموقّع مفيهوش رابط للـAPK.";
                        Log.w(TAG, "update refused: no-apk-url (signed manifest has no apk field)");
                        return;
                    }
                    SharedPreferences sp = act.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                    if (sp.getInt("offered", 0) >= remoteCode) return;
                    sp.edit().putInt("offered", remoteCode).apply();
                    refusal = "";
                    download(act, apkUrl, remoteName);
                } catch (Throwable t) {
                    refusal = "مش قادر أقرا المانيفست: " + t;
                    Log.w(TAG, "update check skipped: " + t);
                }
            }
        }, "mye-update").start();
    }

    /** null when the signed manifest carries what the file check needs; otherwise what is missing */
    static String manifestGaps(String sha256Hex, long bytes) {
        if (bytes <= 0) return "المانيفست الموقّع مفيهوش حجم الملف (size)، فمش هعرض تحديث مش قادر أتحقق منه.";
        if (!UpdateTrust.isSha256Hex(sha256Hex == null ? "" : sha256Hex.trim())) {
            return "المانيفست الموقّع مفيهوش بصمة SHA-256 للـAPK (apkSha256)، فمش هعرض تحديث مش قادر أتحقق منه.";
        }
        return null;
    }

    /**
     * Streams a URL to a file instead of holding it in memory: the published APK is 78 MB and a
     * byte[] of that size is an OutOfMemoryError waiting for a slower phone. Returns bytes written.
     */
    static long saveTo(String url, File dest) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(20000);
        con.setReadTimeout(60000);
        con.setRequestProperty("User-Agent", "MYE_N");
        con.setRequestProperty("Cache-Control", "no-store");
        int code = con.getResponseCode();
        if (code != 200) {
            con.disconnect();
            throw new java.io.IOException("http " + code + " for " + url);
        }
        InputStream in = con.getInputStream();
        FileOutputStream out = new FileOutputStream(dest);
        long total = 0;
        try {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                total += n;
            }
        } finally {
            out.close();
            in.close();
            con.disconnect();
        }
        Log.i(TAG, "downloaded " + total + " bytes from " + url);
        return total;
    }

    static byte[] bytes(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(20000);
        con.setRequestProperty("User-Agent", "MYE_N");
        con.setRequestProperty("Cache-Control", "no-store");
        int code = con.getResponseCode();
        if (code != 200) {
            con.disconnect();
            throw new java.io.IOException("http " + code + " for " + url);
        }
        InputStream in = con.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        con.disconnect();
        return bo.toByteArray();
    }

    private static void download(Context ctx, String apkUrl, String name) {
        try {
            File out = new File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "mye-n-update.apk");
            if (out.exists()) out.delete();
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(apkUrl));
            r.setTitle("MYE_N " + name);
            r.setDescription("تحديث التطبيق");
            r.setDestinationInExternalFilesDir(ctx, Environment.DIRECTORY_DOWNLOADS, "mye-n-update.apk");
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm == null) {
                Log.w(TAG, "no DownloadManager on this device");
                return;
            }
            pendingId = dm.enqueue(r);
        } catch (Throwable t) {
            Log.w(TAG, "download failed: " + t);
        }
    }

    /** Register on the activity; call from onCreate and unregister in onDestroy. */
    static BroadcastReceiver receiver(final Activity act) {
        BroadcastReceiver br = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (id < 0 || id != pendingId) return;
                prompt(act);
            }
        };
        IntentFilter f = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= 33) act.registerReceiver(br, f, Context.RECEIVER_EXPORTED);
        else act.registerReceiver(br, f);
        return br;
    }

    private static void prompt(final Activity act) {
        if (act.isFinishing()) return;
        String problem = gate(act, updateFile(act), expectedSha256, expectedSize);
        if (problem != null) {
            refusal = problem;
            new AlertDialog.Builder(act)
                    .setTitle("التحديث مرفوض")
                    .setMessage(problem + "\n\nالملف اتمسح، والتطبيق زي ما هو.")
                    .setPositiveButton("تمام", null)
                    .show();
            return;
        }
        if (autoInstall) { install(act); return; }
        new AlertDialog.Builder(act)
                .setTitle("تحديث جديد متاح")
                .setMessage("النسخة الجديدة جاهزة للتثبيت.")
                .setPositiveButton("تثبيت", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { install(act); }
                })
                .setNegativeButton("لاحقًا", null)
                .show();
    }

    private static void install(Activity act) {
        try {
            File checked = updateFile(act);
            String problem = gate(act, checked, expectedSha256, expectedSize);
            if (problem != null) {
                refusal = problem;
                Toast.makeText(act, problem, Toast.LENGTH_LONG).show();
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    && !act.getPackageManager().canRequestPackageInstalls()) {
                Toast.makeText(act, Bidi.wrap("اسمح بتثبيت التطبيقات من MYE_N ثم حاول تاني"), Toast.LENGTH_LONG).show();
                act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + act.getPackageName())));
                return;
            }
            File f = new File(act.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "mye-n-update.apk");
            Uri uri = FileProvider.getUriForFile(act, act.getPackageName() + ".fileprovider", f);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        } catch (Throwable t) {
            Log.w(TAG, "install failed: " + t);
            Toast.makeText(act, "مش قادر أفتح المثبّت", Toast.LENGTH_LONG).show();
        }
    }

    private static File updateFile(Context ctx) {
        return new File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "mye-n-update.apk");
    }

    /**
     * The whole gate a downloaded file must pass before the installer is allowed to open: the
     * SHA-256 and size from the signed manifest, then the signing certificate. A file that fails
     * is deleted here, so nothing unverified is left on the phone.
     */
    static String gate(Context ctx, File f, String sha256Hex, long bytes) {
        String problem = UpdateTrust.fileProblem(f, sha256Hex, bytes);
        if (problem == null) problem = UpdateTrust.signerProblem(ctx, f);
        if (problem != null && f != null && f.isFile()) {
            boolean gone = f.delete();
            Log.w(TAG, "refused update file deleted=" + gone + ": " + problem);
        }
        return problem;
    }

    static String md5(File f) {
        return UpdateTrust.md5Hex(f);
    }

    static String sha256(File f) {
        return UpdateTrust.sha256Hex(f);
    }

    /** kept for the install-path screen: the file must carry the same certificate as the app */
    static boolean sameSigner(Context ctx, File apk) {
        return UpdateTrust.signerProblem(ctx, apk) == null;
    }

    /** Test path: read version.json and download the APK it points at even when it is not newer. */
    static void testDownload(final Activity act, final VersionCb cb) {
        autoInstall = true;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    byte[] raw = bytes(VERSION_URL);
                    byte[] sig = bytes(VERSION_SIG_URL);
                    String bad = UpdateTrust.manifestProblem(act, raw, sig);
                    if (bad != null) throw new java.io.IOException("المانيفست مش موثوق: " + bad);
                    JSONObject v = new JSONObject(new String(raw, "UTF-8"));
                    final int code = v.optInt("versionCode", 0);
                    final String name = v.optString("versionName", "");
                    final String apk = v.optString("apk", "");
                    expectedMd5 = v.optString("md5", "").trim();
                    expectedSha256 = v.optString("apkSha256", "").trim();
                    expectedSize = v.optLong("size", 0);
                    String gaps = manifestGaps(expectedSha256, expectedSize);
                    if (gaps != null) throw new java.io.IOException(gaps);
                    act.runOnUiThread(new Runnable() {
                        @Override public void run() { cb.onVersion(code, name, apk); }
                    });
                    if (apk.length() > 0) download(act, apk, name);
                } catch (final Throwable t) {
                    act.runOnUiThread(new Runnable() {
                        @Override public void run() { cb.onError(String.valueOf(t)); }
                    });
                }
            }
        }, "mye-version").start();
    }

    interface VersionCb {
        void onVersion(int code, String name, String apk);
        void onError(String message);
    }

    /** Reads version.json and hands the numbers back, without downloading anything. */
    static void fetchVersion(final Activity act, final VersionCb cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    byte[] raw = bytes(VERSION_URL);
                    byte[] sig = bytes(VERSION_SIG_URL);
                    String bad = UpdateTrust.manifestProblem(act, raw, sig);
                    if (bad != null) throw new java.io.IOException("المانيفست مش موثوق: " + bad);
                    JSONObject v = new JSONObject(new String(raw, "UTF-8"));
                    final int code = v.optInt("versionCode", 0);
                    final String name = v.optString("versionName", "");
                    final String apk = v.optString("apk", "");
                    final String gaps = manifestGaps(v.optString("apkSha256", "").trim(), v.optLong("size", 0));
                    if (gaps != null) {
                        refusal = gaps;
                        Log.w(TAG, "signed version.json cannot vouch for a file: " + gaps);
                    }
                    act.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            cb.onVersion(code, name, apk);
                            if (gaps != null) cb.onError(gaps);
                        }
                    });
                } catch (final Throwable t) {
                    act.runOnUiThread(new Runnable() {
                        @Override public void run() { cb.onError(String.valueOf(t)); }
                    });
                }
            }
        }, "mye-version").start();
    }

    /** Proves the install half of the self-update: FileProvider URI + a package installer that answers. */
    static String installPathReport(Activity act) {
        StringBuilder sb = new StringBuilder();
        try {
            PackageInfo pi = act.getPackageManager().getPackageInfo(act.getPackageName(), 0);
            sb.append("النسخة: ").append(pi.versionName).append(" (").append(pi.versionCode).append(")\n");
        } catch (Throwable t) {
            Log.w("MYE_ERR", "Updater.installPathReport: " + t); }
        try {
            File dir = act.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir != null && !dir.exists()) dir.mkdirs();
            File probe = new File(dir, "mye-n-update.apk");
            if (!probe.exists()) {
                FileOutputStream o = new FileOutputStream(probe);
                o.write(new byte[]{0x50, 0x4b, 0x03, 0x04});
                o.close();
            }
            Uri uri = FileProvider.getUriForFile(act, act.getPackageName() + ".fileprovider", probe);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            int handlers = act.getPackageManager().queryIntentActivities(i, 0).size();
            sb.append("FileProvider: ").append(uri).append("\n");
            sb.append("مثبّتات جاهزة للـAPK: ").append(handlers).append("\n");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                sb.append("مسموح بالتثبيت من التطبيق: ")
                        .append(act.getPackageManager().canRequestPackageInstalls()).append("\n");
            }
            sb.append("مسار التنزيل: ").append(probe.getAbsolutePath()).append("\n");
            sb.append("DownloadManager: ")
                    .append(act.getSystemService(Context.DOWNLOAD_SERVICE) != null ? "موجود" : "مش موجود");
        } catch (Throwable t) {
            Log.w(TAG, "install path probe failed: " + t);
            sb.append("فشل الاختبار: ").append(t);
        }
        return sb.toString();
    }
}
