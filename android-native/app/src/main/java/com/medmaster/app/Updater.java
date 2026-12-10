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
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Native self-update: read version.json, download the newer APK with DownloadManager, install via FileProvider. */
final class Updater {

    private static final String TAG = "MYE_UPDATER";
    private static final String VERSION_URL = "https://mye-med.pages.dev/version.json";
    private static final String PREFS = "mye_update";
    private static long pendingId = -1;

    private Updater() {}

    static void check(final Activity act) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject v = new JSONObject(get(VERSION_URL));
                    final int remoteCode = v.optInt("versionCode", 0);
                    final String apkUrl = v.optString("apk", "");
                    final String remoteName = v.optString("versionName", "");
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    && !act.getPackageManager().canRequestPackageInstalls()) {
                Toast.makeText(act, "اسمح بتثبيت التطبيقات من MYE_N ثم حاول تاني", Toast.LENGTH_LONG).show();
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
}
