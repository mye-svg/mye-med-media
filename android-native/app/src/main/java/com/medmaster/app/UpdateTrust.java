package com.medmaster.app;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.SigningInfo;
import android.os.Build;
import android.util.Base64;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The one thing that makes an update real: a signature from our update key over the exact bytes the
 * server served, checked against the public key that is built into this APK.
 *
 * The key lives in res/raw/update_key.pem (PEM SPKI, RSA-3072) and is never fetched: a network
 * attacker can rewrite version.json, but it cannot produce a signature that this key accepts. The
 * SHA-256 of the key's DER is pinned here too, so swapping the resource file is caught as well.
 *
 * Scheme, measured on the live files on 12 Dec 2026, not assumed: version.json.sig is Base64 text
 * of a 384-byte signature, and `openssl dgst -sha256 -verify` (PKCS#1 v1.5) accepts it over the
 * bytes as served, which a PSS signature would not. So: SHA256withRSA, PKCS#1 v1.5.
 */
final class UpdateTrust {

    static final String TAG = "MYE_TRUST";

    /** SHA-256 of the SPKI DER of res/raw/update_key.pem; the key that signed the live manifests */
    static final String KEY_FP = "845c0267ee7b52fe4aa3ba3deca1752bc898ba4b805c3eff75df0deec9c1b983";

    /** RSA-3072 signature length; anything else is not a signature from our key */
    static final int SIG_BYTES = 384;

    private UpdateTrust() { }

    // ------------------------------------------------------------------ pinned key

    private static PublicKey cachedKey;
    private static boolean keyRead;
    private static String keyError = "";

    /** the key built into the APK, or null when the resource is missing or is not the pinned key */
    static synchronized PublicKey key(Context ctx) {
        if (keyRead) return cachedKey;
        keyRead = true;
        byte[] der = null;
        try {
            der = derFromPem(raw(ctx, R.raw.update_key));
        } catch (Throwable t) {
            keyError = "مش قادر أقرا مفتاح التحديث من داخل التطبيق: " + t;
            Log.w(TAG, "pinned key unreadable: " + t);
            return null;
        }
        if (der == null) {
            keyError = "ملف مفتاح التحديث مش PEM سليم.";
            Log.w(TAG, "pinned key is not a PEM public key");
            return null;
        }
        String fp = sha256Hex(der);
        if (!KEY_FP.equalsIgnoreCase(fp)) {
            keyError = "بصمة المفتاح المبني مش المتوقعة: " + fp;
            Log.w(TAG, "pinned key fingerprint mismatch: got " + fp + " expected " + KEY_FP);
            return null;
        }
        try {
            cachedKey = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
            Log.i(TAG, "pinned update key loaded, sha256 " + fp);
            return cachedKey;
        } catch (Throwable t) {
            keyError = "المفتاح المبني مش مفتاح RSA سليم: " + t;
            Log.w(TAG, "pinned key will not parse as RSA: " + t);
            return null;
        }
    }

    /** "" when the key is fine, otherwise what is wrong with it */
    static String keyProblem(Context ctx) {
        if (key(ctx) != null) return "";
        return keyError.length() == 0 ? "مفتاح التحديث المبني في التطبيق مش سليم." : keyError;
    }

    /** SHA-256 of the DER of the key this build carries, for the update screen */
    static String keyFingerprint(Context ctx) {
        try {
            byte[] der = derFromPem(raw(ctx, R.raw.update_key));
            return der == null ? "?" : sha256Hex(der);
        } catch (Throwable t) {
            Log.w(TAG, "fingerprint read failed: " + t);
            return "?";
        }
    }

    // ------------------------------------------------------------------ manifest signature

    /**
     * null when rawManifest carries a signature from our key over exactly these bytes; otherwise
     * the reason it does not. A manifest that fails this is not an update offer at all: nothing
     * inside it may be believed, including its hashes.
     */
    static String manifestProblem(Context ctx, byte[] rawManifest, byte[] sigText) {
        if (rawManifest == null || rawManifest.length == 0) {
            Log.w(TAG, "manifest empty");
            return "المانيفست فاضي.";
        }
        PublicKey key = key(ctx);
        if (key == null) return keyProblem(ctx);
        if (sigText == null || sigText.length == 0) {
            Log.w(TAG, "manifest has no signature beside it (" + rawManifest.length + " bytes)");
            return "المانيفست مش موقّع: مفيش ملف .sig.";
        }
        byte[] sig;
        try {
            sig = Base64.decode(noSpace(new String(sigText, "US-ASCII")), Base64.DEFAULT);
        } catch (Throwable t) {
            Log.w(TAG, "manifest signature is not Base64: " + t);
            return "التوقيع مش Base64 سليم.";
        }
        if (sig.length != SIG_BYTES) {
            Log.w(TAG, "manifest signature is " + sig.length + " bytes, expected " + SIG_BYTES);
            return "طول التوقيع " + sig.length + " بايت بدل " + SIG_BYTES + ".";
        }
        try {
            Signature s = Signature.getInstance("SHA256withRSA");
            s.initVerify(key);
            s.update(rawManifest);
            if (!s.verify(sig)) {
                Log.w(TAG, "manifest signature does not verify against the pinned key over "
                        + rawManifest.length + " bytes");
                return "توقيع المانيفست مش توقيع مفتاحنا.";
            }
            Log.i(TAG, "manifest signature ok over " + rawManifest.length + " bytes");
            return null;
        } catch (Throwable t) {
            Log.w(TAG, "manifest signature check threw: " + t);
            return "التحقق من التوقيع وقع: " + t;
        }
    }

    /** true only when the payload carries a signature from the pinned key */
    static boolean signed(Context ctx, byte[] payload, byte[] sigText) {
        return manifestProblem(ctx, payload, sigText) == null;
    }

    // ------------------------------------------------------------------ the downloaded file

    /**
     * null when the file is exactly what the signed manifest promised. There is no fallback: a
     * manifest without a SHA-256 for the file is refused, because md5 alone is not the promise.
     */
    static String fileProblem(File f, String sha256Hex, long bytes) {
        if (f == null || !f.isFile() || f.length() == 0) {
            Log.w(TAG, "update file missing");
            return "ملف التحديث مش موجود.";
        }
        if (bytes <= 0) {
            Log.w(TAG, "signed manifest has no size for the file");
            return "المانيفست الموقّع مفيهوش حجم الملف.";
        }
        if (f.length() != bytes) {
            Log.w(TAG, "update file is " + f.length() + " bytes, manifest says " + bytes);
            return "حجم الملف مش مطابق: " + f.length() + " بايت بدل " + bytes + ".";
        }
        String want = sha256Hex == null ? "" : sha256Hex.trim().toLowerCase(Locale.US);
        if (!isSha256Hex(want)) {
            Log.w(TAG, "signed manifest has no usable apkSha256");
            return "المانيفست الموقّع مفيهوش بصمة SHA-256 للملف، فمفيش حاجة أتحقق منها.";
        }
        String got = sha256Hex(f);
        if (!want.equals(got)) {
            Log.w(TAG, "update file sha256 " + got + " != manifest " + want);
            return "بصمة الملف (SHA-256) مش مطابقة للمعلن.";
        }
        Log.i(TAG, "update file hash ok: " + got + ", " + f.length() + " bytes");
        return null;
    }

    /** the APK must carry the same signing certificate as the installed app */
    static String signerProblem(Context ctx, File apk) {
        if (apk == null || !apk.isFile()) {
            Log.w(TAG, "no apk to compare the certificate with");
            return "مفيش ملف أقارن شهادته.";
        }
        PackageManager pm = ctx.getPackageManager();
        try {
            Set<String> mine = certs(pm, ctx.getPackageName(), null);
            Set<String> theirs = certs(pm, null, apk.getAbsolutePath());
            if (mine.isEmpty() || theirs.isEmpty()) {
                Log.w(TAG, "no certificates readable (mine=" + mine.size() + " theirs=" + theirs.size() + ")");
                return "مش قادر أقرا شهادة التوقيع.";
            }
            if (!mine.equals(theirs)) {
                Log.w(TAG, "apk certificate is not the app certificate (" + theirs.size() + " vs " + mine.size() + ")");
                return "توقيع الملف مش توقيع التطبيق.";
            }
            return null;
        } catch (Throwable t) {
            Log.w(TAG, "certificate compare threw: " + t);
            return "مقارنة الشهادة وقعت: " + t;
        }
    }

    @SuppressWarnings("deprecation")
    private static Set<String> certs(PackageManager pm, String pkg, String apkPath) throws Exception {
        Set<String> out = new HashSet<String>();
        if (Build.VERSION.SDK_INT >= 28) {
            int flags = PackageManager.GET_SIGNING_CERTIFICATES;
            PackageInfo pi = pkg != null
                    ? pm.getPackageInfo(pkg, flags)
                    : pm.getPackageArchiveInfo(apkPath, flags);
            if (pi == null || pi.signingInfo == null) return out;
            SigningInfo si = pi.signingInfo;
            android.content.pm.Signature[] arr = si.hasMultipleSigners() ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
            if (arr == null) return out;
            for (android.content.pm.Signature s : arr) out.add(sha256Hex(s.toByteArray()));
        } else {
            int flags = PackageManager.GET_SIGNATURES;
            PackageInfo pi = pkg != null
                    ? pm.getPackageInfo(pkg, flags)
                    : pm.getPackageArchiveInfo(apkPath, flags);
            if (pi == null || pi.signatures == null) return out;
            for (android.content.pm.Signature s : pi.signatures) out.add(sha256Hex(s.toByteArray()));
        }
        return out;
    }

    // ------------------------------------------------------------------ helpers

    static boolean isSha256Hex(String s) {
        if (s == null || s.length() != 64) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hex) return false;
        }
        return true;
    }

    static String sha256Hex(File f) {
        return digestHex(f, "SHA-256");
    }

    static String md5Hex(File f) {
        return digestHex(f, "MD5");
    }

    static String sha256Hex(byte[] b) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest(b));
        } catch (Throwable t) {
            Log.w(TAG, "sha256 of bytes failed: " + t);
            return "";
        }
    }

    private static String digestHex(File f, String alg) {
        try {
            MessageDigest md = MessageDigest.getInstance(alg);
            InputStream in = new FileInputStream(f);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            in.close();
            return hex(md.digest());
        } catch (Throwable t) {
            Log.w(TAG, alg + " of " + f.getName() + " failed: " + t);
            return "";
        }
    }

    private static String hex(byte[] d) {
        StringBuilder sb = new StringBuilder(d.length * 2);
        for (byte b : d) sb.append(String.format(Locale.US, "%02x", b & 0xff));
        return sb.toString();
    }

    static byte[] raw(Context ctx, int id) throws Exception {
        InputStream in = ctx.getResources().openRawResource(id);
        try {
            byte[] buf = new byte[4096];
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        } finally {
            in.close();
        }
    }

    /** the DER of a PEM "PUBLIC KEY" (SPKI) block, or null when the text is not one */
    static byte[] derFromPem(byte[] pem) {
        if (pem == null) return null;
        String text = new String(pem, java.nio.charset.Charset.forName("US-ASCII"));
        int a = text.indexOf("-----BEGIN PUBLIC KEY-----");
        int b = text.indexOf("-----END PUBLIC KEY-----");
        if (a < 0 || b < 0 || b <= a) return null;
        String body = noSpace(text.substring(a + "-----BEGIN PUBLIC KEY-----".length(), b));
        try {
            return Base64.decode(body, Base64.DEFAULT);
        } catch (Throwable t) {
            Log.w(TAG, "PEM body is not base64: " + t);
            return null;
        }
    }

    private static String noSpace(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') continue;
            sb.append(c);
        }
        return sb.toString();
    }

    static boolean same(byte[] a, byte[] b) {
        return Arrays.equals(a, b);
    }
}
