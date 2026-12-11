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
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;

/** Native self-update: read version.json, download the newer APK with DownloadManager, install via FileProvider. */
final class Updater {

    private static final String TAG = "MYE_UPDATER";
    private static final String VERSION_URL = "https://mye-med.pages.dev/version.json";
    private static final String VERSION_SIG_URL = VERSION_URL + ".sig";
    private static final String PREFS = "mye_update";
    private static long pendingId = -1;
    private static boolean autoInstall;
    /** what the signed version.json says the update file must be; the file is refused unless it matches */
    private static String expectedMd5 = "";
    private static String expectedSha256 = "";
    private static long expectedSize = 0;

    private Updater() {}

    static void check(final Activity act) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    byte[] raw = bytes(VERSION_URL);
                    String sig = new String(bytes(VERSION_SIG_URL), "UTF-8");
                    if (!Trust.signed(raw, sig)) {
                        // an unsigned or re-signed manifest is not an update offer: nothing to trust in it
                        Log.w(TAG, "version.json signature missing or wrong - update refused");
                        return;
                    }
                    JSONObject v = new JSONObject(new String(raw, "UTF-8"));
                    final int remoteCode = v.optInt("versionCode", 0);
                    final String apkUrl = v.optString("apk", "");
                    final String remoteName = v.optString("versionName", "");
                    expectedMd5 = v.optString("md5", "").trim();
                    expectedSha256 = v.optString("apkSha256", "").trim();
                    expectedSize = v.optLong("size", 0);
                    int localCode = act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionCode;
                    if (remoteCode <= localCode || apkUrl.length() == 0) return;
                    SharedPreferences sp = act.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                    if (sp.getInt("offered", 0) >= remoteCode) return;
                    sp.edit().putInt("offered", remoteCode).apply();
                    download(act, apkUrl, remoteName);
                } catch (Throwable t) {
                    Log.w(TAG, "update check skipped: " + t);
                }
            }
        }, "mye-update").start();
    }

    private static byte[] bytes(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(20000);
        con.setRequestProperty("User-Agent", "MYE_N");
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

    private static String get(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(20000);
        con.setRequestProperty("User-Agent", "MYE_N");
        InputStream in = con.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        con.disconnect();
        return new String(bo.toByteArray(), "UTF-8");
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
            if (dm == null) return;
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
        String problem = verify(act, updateFile(act));
        if (problem != null) {
            updateFile(act).delete();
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
            String problem = verify(act, checked);
            if (problem != null) {
                checked.delete();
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

    /** null when the file is exactly what version.json promised and is signed with our own key. */
    private static String verify(Context ctx, File f) {
        if (f == null || !f.exists() || f.length() == 0) return "ملف التحديث مش موجود.";
        if (expectedSize > 0 && f.length() != expectedSize) {
            return "حجم الملف مش مطابق: " + f.length() + " بايت بدل " + expectedSize + ".";
        }
        if (expectedSha256.length() > 0) {
            String got = sha256(f);
            if (!expectedSha256.equalsIgnoreCase(got)) return "بصمة الملف (SHA-256) مش مطابقة للمعلن.";
        }
        if (expectedMd5.length() > 0) {
            String got = md5(f);
            if (!expectedMd5.equalsIgnoreCase(got)) return "بصمة الملف (md5) مش مطابقة للمعلن.";
        }
        if (!sameSigner(ctx, f)) return "توقيع الملف مش توقيع التطبيق.";
        Log.i(TAG, "update verified: " + f.length() + " bytes, md5 " + md5(f) + ", signer ok");
        return null;
    }

    static String md5(File f) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            InputStream in = new java.io.FileInputStream(f);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            in.close();
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format(Locale.US, "%02x", b & 0xff));
            return sb.toString();
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Updater.java:199: " + t);
            return "";
        }
    }

    static String sha256(File f) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            InputStream in = new java.io.FileInputStream(f);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            in.close();
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format(Locale.US, "%02x", b & 0xff));
            return sb.toString();
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Updater.sha256: " + t);
            return "";
        }
    }

    /** the file must carry the same signing certificate as the installed app */
    static boolean sameSigner(Context ctx, File apk) {
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            PackageInfo mine = pm.getPackageInfo(ctx.getPackageName(), android.content.pm.PackageManager.GET_SIGNATURES);
            PackageInfo theirs = pm.getPackageArchiveInfo(apk.getAbsolutePath(),
                    android.content.pm.PackageManager.GET_SIGNATURES);
            if (mine == null || theirs == null || mine.signatures == null || theirs.signatures == null) return false;
            if (mine.signatures.length != theirs.signatures.length || mine.signatures.length == 0) return false;
            for (int i = 0; i < mine.signatures.length; i++) {
                if (!Arrays.equals(mine.signatures[i].toByteArray(), theirs.signatures[i].toByteArray())) return false;
            }
            return true;
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Updater.java:217: " + t);
            return false;
        }
    }

    /**
     * What the new check does, on two real files: the installed APK (must pass every check) and a
     * copy with its last kilobyte cut off (must be refused). The same verify() runs on a downloaded
     * update before the installer is allowed to open.
     */
    static String verifyReport(Context ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("0) توقيع المانيفست (المفتاح المبني في التطبيق)\n");
        sb.append("   الاختبار الذاتي: ").append(Trust.selfTest()).append("\n\n");
        File self = new File(ctx.getApplicationInfo().sourceDir);
        sb.append("1) التطبيق المثبّت\n");
        sb.append("   الملف: ").append(self.getName()).append(" · ").append(self.length()).append(" بايت\n");
        sb.append("   md5: ").append(md5(self)).append("\n");
        sb.append("   نفس توقيع التطبيق: ").append(sameSigner(ctx, self) ? "أيوه" : "لأ").append("\n\n");

        sb.append("2) نسخة معدّلة (آخر كيلوبايت مقطوع)\n");
        File bad = new File(ctx.getCacheDir(), "tampered.apk");
        try {
            copy(self, bad);
            java.io.RandomAccessFile raf = new java.io.RandomAccessFile(bad, "rw");
            long cut = Math.max(0, raf.length() - 1024);
            raf.setLength(cut);
            raf.close();
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Updater.java:243: " + t);
            return sb.append("   مش قادر أعمل النسخة المعدّلة: ").append(t).toString();
        }
        sb.append("   الملف: ").append(bad.length()).append(" بايت\n");
        sb.append("   md5: ").append(md5(bad)).append("\n");
        sb.append("   الحجم مطابق؟ ").append(bad.length() == self.length() ? "أيوه" : "لأ").append("\n");
        sb.append("   md5 مطابق؟ ").append(md5(bad).equals(md5(self)) ? "أيوه" : "لأ").append("\n");
        sb.append("   التوقيع مقروء ومطابق؟ ").append(sameSigner(ctx, bad) ? "أيوه" : "لأ").append("\n");
        String verdict = verifyAgainst(ctx, bad, md5(self), self.length());
        sb.append("   القرار: ").append(verdict == null ? "هيتثبت" : "مرفوض — " + verdict);
        bad.delete();
        return sb.toString();
    }

    /** the same checks verify() runs, against explicit expected values */
    private static String verifyAgainst(Context ctx, File f, String md5, long size) {
        if (size > 0 && f.length() != size) return "الحجم مش مطابق";
        if (md5.length() > 0 && !md5.equalsIgnoreCase(Updater.md5(f))) return "البصمة مش مطابقة";
        if (!sameSigner(ctx, f)) return "التوقيع مش توقيع التطبيق";
        return null;
    }

    private static void copy(File from, File to) throws Exception {
        InputStream in = new java.io.FileInputStream(from);
        FileOutputStream out = new FileOutputStream(to);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.close();
    }

    /** Test path: read version.json and download the APK it points at even when it is not newer. */
    static void testDownload(final Activity act, final VersionCb cb) {
        autoInstall = true;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    byte[] raw = bytes(VERSION_URL);
                    String sig = new String(bytes(VERSION_SIG_URL), "UTF-8");
                    if (!Trust.signed(raw, sig)) {
                        throw new java.io.IOException("المانيفست مش موقّع — مفيش نسخة موثوقة أقدر أعرضها");
                    }
                    JSONObject v = new JSONObject(new String(raw, "UTF-8"));
                    final int code = v.optInt("versionCode", 0);
                    final String name = v.optString("versionName", "");
                    final String apk = v.optString("apk", "");
                    expectedMd5 = v.optString("md5", "").trim();
                    expectedSize = v.optLong("size", 0);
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
                    String sig = new String(bytes(VERSION_SIG_URL), "UTF-8");
                    if (!Trust.signed(raw, sig)) {
                        throw new java.io.IOException("المانيفست مش موقّع — مفيش نسخة موثوقة أقدر أعرضها");
                    }
                    JSONObject v = new JSONObject(new String(raw, "UTF-8"));
                    final int code = v.optInt("versionCode", 0);
                    final String name = v.optString("versionName", "");
                    final String apk = v.optString("apk", "");
                    act.runOnUiThread(new Runnable() {
                        @Override public void run() { cb.onVersion(code, name, apk); }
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
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "Updater.java:332: " + swallowed); }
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
            sb.append("فشل الاختبار: ").append(t);
        }
        return sb.toString();
    }
}
