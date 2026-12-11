package com.medmaster.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * The account the reader already has on the site: an email code turns into a token, and the token
 * is kept encrypted on the phone and sent as a bearer header.
 */
final class Auth {

    static final String BASE = "https://mye-med-auth.mye-med.workers.dev";
    private static final String PREFS = "mye_account";

    private Auth() { }

    private static SharedPreferences sp(Context c) {
        try {
            MasterKey key = new MasterKey.Builder(c)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            return EncryptedSharedPreferences.create(c, PREFS, key,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
        } catch (Throwable t) {
            // some devices refuse the keystore; the file is still private to the app
            return c.getSharedPreferences(PREFS + "_plain", Context.MODE_PRIVATE);
        }
    }

    static String token(Context c) {
        return sp(c).getString("token", "");
    }

    static String email(Context c) {
        return sp(c).getString("email", "");
    }

    static boolean signedIn(Context c) {
        return token(c).length() > 0;
    }

    static void save(Context c, String token, String email) {
        sp(c).edit().putString("token", token == null ? "" : token)
                .putString("email", email == null ? "" : email).apply();
    }

    static void clear(Context c) {
        sp(c).edit().remove("token").apply();
    }

    static long lastSync(Context c) {
        return sp(c).getLong("lastSync", 0);
    }

    static void setLastSync(Context c, long ts) {
        sp(c).edit().putLong("lastSync", ts).apply();
    }

    static boolean pending(Context c) {
        return sp(c).getBoolean("pending", false);
    }

    static void setPending(Context c, boolean v) {
        sp(c).edit().putBoolean("pending", v).apply();
    }

    /** what the server records about the device, at most 80 characters */
    static String device(Context c) {
        String v;
        try {
            v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            v = "";
        }
        String s = "MYE_N " + v + " · Android " + Build.VERSION.RELEASE + " · " + Build.MANUFACTURER + " " + Build.MODEL;
        return s.length() > 80 ? s.substring(0, 80) : s;
    }

    static JSONObject post(String path, JSONObject body) throws Exception {
        return call("POST", path, null, body);
    }

    static JSONObject get(String path, String token) throws Exception {
        return call("GET", path, token, null);
    }

    static JSONObject put(String path, String token, JSONObject body) throws Exception {
        return call("PUT", path, token, body);
    }

    static JSONObject delete(String path, String token) throws Exception {
        return call("DELETE", path, token, null);
    }

    private static JSONObject call(String method, String path, String token, JSONObject body) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(BASE + path).openConnection();
        con.setRequestMethod(method);
        con.setConnectTimeout(15000);
        con.setReadTimeout(20000);
        con.setRequestProperty("content-type", "application/json");
        con.setRequestProperty("accept", "application/json");
        if (token != null && token.length() > 0) con.setRequestProperty("authorization", "Bearer " + token);
        if (body != null) {
            con.setDoOutput(true);
            OutputStream out = con.getOutputStream();
            out.write(body.toString().getBytes("UTF-8"));
            out.close();
        }
        int code = con.getResponseCode();
        InputStream in = code >= 400 ? con.getErrorStream() : con.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        if (in != null) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
        }
        con.disconnect();
        String text = new String(bo.toByteArray(), "UTF-8");
        JSONObject json;
        try {
            json = new JSONObject(text);
        } catch (Throwable t) {
            json = new JSONObject();
        }
        if (code == 401 || code == 403) json.put("_status", 401);
        else json.put("_status", code);
        return json;
    }

    /** true when the phone has a usable network right now */
    static boolean online(Context c) {
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable t) {
            return true;
        }
    }
}
