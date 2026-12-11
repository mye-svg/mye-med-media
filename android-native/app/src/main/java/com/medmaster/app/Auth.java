package com.medmaster.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;
import java.security.spec.AlgorithmParameterSpec;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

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

    private static final String ALIAS = "mye_account_key";

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** the token is sealed with a key that never leaves the phone's keystore */
    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(ALIAS)) {
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            AlgorithmParameterSpec spec = new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build();
            kg.init(spec);
            kg.generateKey();
        }
        return (SecretKey) ks.getKey(ALIAS, null);
    }

    static String email(Context c) {
        return sp(c).getString("email", "");
    }

    static boolean signedIn(Context c) {
        return token(c).length() > 0;
    }

    static void save(Context c, String token, String email) {
        String t = token == null ? "" : token;
        try {
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = ci.getIV();
            byte[] ct = ci.doFinal(t.getBytes("UTF-8"));
            byte[] all = new byte[1 + iv.length + ct.length];
            all[0] = (byte) iv.length;
            System.arraycopy(iv, 0, all, 1, iv.length);
            System.arraycopy(ct, 0, all, 1 + iv.length, ct.length);
            sp(c).edit().putString("tokenSealed", Base64.encodeToString(all, Base64.NO_WRAP))
                    .remove("tokenPlain").putString("email", email == null ? "" : email).apply();
        } catch (Throwable t2) {
            // no keystore: keep it in the app-private file rather than fail the sign-in
            sp(c).edit().putString("tokenPlain", t).remove("tokenSealed")
                    .putString("email", email == null ? "" : email).apply();
        }
    }

    static String token(Context c) {
        String sealed = sp(c).getString("tokenSealed", "");
        if (sealed.length() > 0) {
            try {
                byte[] all = Base64.decode(sealed, Base64.NO_WRAP);
                int ivLen = all[0] & 0xff;
                Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
                ci.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, all, 1, ivLen));
                return new String(ci.doFinal(all, 1 + ivLen, all.length - 1 - ivLen), "UTF-8");
            } catch (Throwable t) {
                android.util.Log.w("MYE_ERR", "Auth.java:97: " + t);
                return "";
            }
        }
        return sp(c).getString("tokenPlain", "");
    }

    static void clear(Context c) {
        sp(c).edit().remove("tokenSealed").remove("tokenPlain").apply();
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
            android.util.Log.w("MYE_ERR", "Auth.java:196: " + t);
            return true;
        }
    }
}
