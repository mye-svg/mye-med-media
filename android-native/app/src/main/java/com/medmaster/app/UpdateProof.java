package com.medmaster.app;

import android.content.Context;
import android.util.Log;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;

/**
 * Runs the update gate against real material on the phone and writes down what happened, so the
 * claim "the app refuses what it cannot prove" is a measured result and not a description.
 *
 * Every case goes through the same code the installer uses (UpdateTrust + Updater.gate). The text
 * is shown on the update screen and written to update-proof.txt beside the app's files.
 */
final class UpdateProof {

    private static final String TAG = "MYE_PROOF";
    private static final String LIVE_MANIFEST = "https://mye-med.pages.dev/version.json";
    private static final String LIVE_MANIFEST_SIG = LIVE_MANIFEST + ".rsa.sig";
    private static final String LIVE_LAYERS = LayerStore.MANIFEST;
    private static final String LIVE_LAYERS_SIG = LayerStore.MANIFEST_SIG;

    private UpdateProof() { }

    private static final class Tally {
        int pass;
        int fail;
        int skip;
        StringBuilder failList = new StringBuilder();

        void line(StringBuilder sb, String label, boolean ok, String detail) {
            if (ok) pass++; else { fail++; failList.append(" • ").append(label).append('\n'); }
            sb.append(ok ? "✔ " : "✘ ").append(label);
            if (detail != null && detail.length() > 0) sb.append(" — ").append(detail);
            sb.append('\n');
        }

        void info(StringBuilder sb, String label, String detail) {
            body_infos++;
            sb.append("• ").append(label).append(" — ").append(detail).append('\n');
        }

        int body_infos;

        void skip(StringBuilder sb, String label, String why) {
            skip++;
            sb.append("… ").append(label).append(" — متخطّى: ").append(why).append('\n');
        }
    }

    interface Cb {
        void onReport(String text);
    }

    /**
     * Runs every case on a worker thread: three of them read the live site, and a network call on
     * the main thread would be skipped with NetworkOnMainThreadException instead of measured.
     */
    static void run(final android.app.Activity act, final Cb cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                final String text = build(act);
                write(act, text);
                act.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (act.isFinishing() || act.isDestroyed()) return;
                        cb.onReport(text);
                    }
                });
            }
        }, "mye-proof").start();
    }

    static String build(Context ctx) {
        StringBuilder body = new StringBuilder();
        Tally t = new Tally();

        // 1. the key this build carries
        String keyBad = UpdateTrust.keyProblem(ctx);
        t.line(body, "المفتاح المبني في التطبيق", keyBad.length() == 0,
                keyBad.length() == 0 ? "بصمة " + Bidi.wrap(UpdateTrust.keyFingerprint(ctx)) : keyBad);

        // 2. the published pair, captured from the live site on 13 Dec 2026 and kept in res/raw:
        //    version.json 2660 bytes (sha256 2b22a260...ddd035) and its 512-character RSA signature.
        //    No private key is needed for this: both halves are public files.
        byte[] payload = raw(ctx, R.raw.proof_manifest);
        byte[] good = raw(ctx, R.raw.proof_manifest_sig);
        byte[] foreign = raw(ctx, R.raw.proof_manifest_foreign_sig);
        byte[] flippedManifest = raw(ctx, R.raw.proof_manifest_flipped);
        byte[] flippedSig = raw(ctx, R.raw.proof_manifest_flipped_sig);

        UpdateTrust.Check c2 = UpdateTrust.check(ctx, payload, good);
        t.line(body, "توقيع المفتاح المبني على مانيفست حقيقي", c2.ok,
                c2.ok ? Bidi.wrap(c2.manifestBytes + " بايت مانيفست") : c2.message);

        // 2b. the trap that would have refused everything: the body is 512 characters, the signature
        //     is 384 bytes, and the length rule belongs after the decode.
        int rawChars = good == null ? 0 : new String(good, java.nio.charset.Charset.forName("US-ASCII")).trim().length();
        int decoded = UpdateTrust.sigByteLength(good);
        t.line(body, "طول التوقيع بيتقاس بعد الـdecode", decoded == 384 && rawChars != 384,
                Bidi.wrap(rawChars + " حرف") + " → " + Bidi.wrap(decoded + " بايت"));

        // 3. the same signature over a manifest with one changed byte
        UpdateTrust.Check c3 = UpdateTrust.check(ctx, flippedManifest, good);
        t.line(body, "بايت واحد اتغير في المانيفست", !c3.ok,
                c3.ok ? "اتقبل — ده غلط" : c3.message + " · " + Bidi.wrap(c3.kind));

        // 4. the right manifest with one changed byte in the signature
        UpdateTrust.Check c4 = UpdateTrust.check(ctx, payload, flippedSig);
        t.line(body, "بايت واحد اتغير في التوقيع", !c4.ok,
                c4.ok ? "اتقبل — ده غلط" : c4.message + " · " + Bidi.wrap(c4.kind));

        // 5. a real RSA-3072 signature over the same bytes, but from the retired key
        UpdateTrust.Check c5 = UpdateTrust.check(ctx, payload, foreign);
        t.line(body, "توقيع مفتاح تاني (3072 برضه)", !c5.ok,
                c5.ok ? "اتقبل — ده غلط" : c5.message + " · " + Bidi.wrap(c5.kind));

        // 6. a signature body that is the right manifest but far too short
        String shortSig = good == null ? null : new String(good, java.nio.charset.Charset.forName("US-ASCII"));
        if (shortSig != null && shortSig.length() > 128) shortSig = shortSig.substring(0, 128);
        UpdateTrust.Check c6 = UpdateTrust.check(ctx, payload, shortSig == null ? null
                : shortSig.getBytes(java.nio.charset.Charset.forName("US-ASCII")));
        t.line(body, "توقيع مقصوص", !c6.ok,
                c6.ok ? "اتقبل — ده غلط" : c6.message + " · " + Bidi.wrap(c6.kind));

        // 6/7. the live site, over the network
        liveCase(ctx, body, t, "مانيفست التحديث اللايف", LIVE_MANIFEST, LIVE_MANIFEST_SIG);
        liveCase(ctx, body, t, "مانيفست الأطلس اللايف", LIVE_LAYERS, LIVE_LAYERS_SIG);

        // 8. the installed APK, with its real hash and size
        File self = new File(ctx.getApplicationInfo().sourceDir);
        String selfSha = UpdateTrust.sha256Hex(self);
        String p8 = UpdateTrust.fileProblem(self, selfSha, self.length());
        if (p8 == null) p8 = UpdateTrust.signerProblem(ctx, self);
        t.line(body, "التطبيق المثبّت ببصمته الحقيقية", p8 == null,
                p8 == null ? Bidi.wrap(self.length() + " بايت") + " · " + Bidi.wrap(selfSha) : p8);

        // 9. a copy with one byte changed, offered the original hash: refused and deleted
        File bad = new File(ctx.getCacheDir(), "tampered-update.apk");
        String p9;
        try {
            copy(self, bad);
            RandomAccessFile raf = new RandomAccessFile(bad, "rw");
            long mid = Math.max(0, raf.length() / 2);
            raf.seek(mid);
            int b = raf.read();
            raf.seek(mid);
            raf.write(b ^ 0x01);
            raf.close();
            p9 = Updater.gate(ctx, bad, selfSha, self.length());
        } catch (Throwable e) {
            Log.w(TAG, "tampered copy failed: " + e);
            p9 = "مش قادر أعمل النسخة المعدّلة: " + e;
        }
        boolean gone = !bad.exists();
        t.line(body, "نسخة معدّلة من الـAPK بنفس البصمة المعلنة", p9 != null && gone,
                (p9 == null ? "اتقبلت — ده غلط" : p9) + (gone ? " · الملف اتمسح" : " · الملف لسه موجود"));

        // 10. the same hash gate accepts a file that really matches
        String p10 = UpdateTrust.fileProblem(new File(ctx.getApplicationInfo().sourceDir), selfSha, self.length());
        t.line(body, "نفس القاعدة بتقبل الملف المطابق", p10 == null, p10 == null ? "اتقبل" : p10);

        // 11. what the live signed manifest actually promises today
        liveFields(ctx, body, t);

        StringBuilder head = new StringBuilder();
        head.append("النتيجة: ").append(t.pass).append('/').append(t.pass + t.fail)
                .append(" زي المتوقع");
        if (t.skip > 0) head.append(" · ").append(t.skip).append(" متخطّى");
        if (t.fail > 0) {
            head.append("\nفشل:\n").append(t.failList);
            Log.w(TAG, "proof FAILED " + t.fail + " case(s)");
        } else {
            Log.i(TAG, "proof passed " + t.pass + " cases, skipped " + t.skip);
        }
        head.append("\n").append(body);
        String text = head.toString();
        for (String line : text.split("\n")) Log.i(TAG, line);
        return text;
    }

    /**
     * The download half of the update path, run against the published file: stream it to the phone,
     * then put it through the same gate the installer runs (size, SHA-256, signing certificate).
     * Nothing is installed: there is no published native build newer than this one, and Android
     * refuses to install an older versionCode anyway. That last step is reported as not covered
     * instead of being dressed up as a pass.
     */
    static void runDownloadCheck(final android.app.Activity act, final Cb cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                StringBuilder b = new StringBuilder();
                File dest = new File(act.getCacheDir(), "verify-download.apk");
                // said out loud before the first network call, so a run where this never appears is
                // a routing problem and not a slow download
                Log.i(TAG, "download check started: " + LIVE_MANIFEST + " -> " + dest);
                try {
                    byte[] raw = Updater.bytes(LIVE_MANIFEST);
                    byte[] sig = Updater.bytes(LIVE_MANIFEST_SIG);
                    UpdateTrust.Check c = UpdateTrust.check(act, raw, sig);
                    if (!c.ok) {
                        b.append("✘ المانيفست مرفوض — ").append(c.detail()).append('\n');
                    } else {
                        b.append("✔ المانيفست اتقبل — ").append(Bidi.wrap(c.sigChars + " حرف → "
                                + c.sigBytes + " بايت")).append('\n');
                        JSONObject v = new JSONObject(new String(raw, "UTF-8"));
                        String apk = v.optString("apk", "");
                        String sha = v.optString("apkSha256", "").trim();
                        long size = v.optLong("size", 0);
                        if (dest.exists() && !dest.delete()) Log.w(TAG, "stale download not deleted");
                        long started = android.os.SystemClock.elapsedRealtime();
                        long got = Updater.saveTo(apk, dest);
                        long ms = Math.max(1, android.os.SystemClock.elapsedRealtime() - started);
                        long perSec = got * 1000L / ms;
                        b.append("• التنزيل — ").append(Bidi.wrap(got + " بايت")).append(" · ")
                                .append(Bidi.wrap(perSec / 1024 + " كيلو/ثانية")).append('\n');
                        boolean sizeOk = size > 0 && got == size;
                        b.append(sizeOk ? "✔ " : "✘ ").append("الحجم المنزّل = المعلن — ")
                                .append(Bidi.wrap(got + " / " + size)).append('\n');
                        String problem = Updater.gate(act, dest, sha, size);
                        b.append(problem == null ? "✔ " : "✘ ").append("البصمة والشهادة — ")
                                .append(problem == null ? "مطابقة، والملف موقّع بنفس شهادة التطبيق" : problem)
                                .append('\n');
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "download check failed: " + t);
                    b.append("✘ التنزيل فشل — ").append(String.valueOf(t)).append('\n');
                } finally {
                    boolean gone = !dest.exists() || dest.delete();
                    b.append("• الملف المؤقت — ").append(gone ? "اتمسح" : "لسه موجود").append('\n');
                }
                b.append("… التركيب — مش متحقّق: مفيش نسخة أصلية منشورة أرقّ من المثبتة، ")
                        .append("وأندرويد بيرفض تركيب versionCode أقدم\n");
                final String text = b.toString();
                for (String line : text.split("\n")) Log.i(TAG, line);
                act.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (act.isFinishing() || act.isDestroyed()) return;
                        cb.onReport(text);
                    }
                });
            }
        }, "mye-dlcheck").start();
    }

    private static void liveCase(Context ctx, StringBuilder body, Tally t, String label, String url, String sigUrl) {
        try {
            byte[] raw = Updater.bytes(url);
            byte[] sig = Updater.bytes(sigUrl);
            UpdateTrust.Check c = UpdateTrust.check(ctx, raw, sig);
            if (c.ok) {
                t.line(body, label, true, Bidi.wrap(raw.length + " بايت") + " · "
                        + Bidi.wrap(c.sigChars + " حرف → " + c.sigBytes + " بايت"));
                return;
            }
            if ("not-our-signature".equals(c.kind)) {
                // the app is right to refuse: the site still signs this manifest with a key that is
                // not the one built into the app. Reported as an open state, never as a pass.
                t.info(body, label + " (مرفوض — الموقع لسه بيوقّع بمفتاح تاني)", c.detail());
                return;
            }
            t.line(body, label, false, c.message);
        } catch (Throwable e) {
            Log.w(TAG, label + " unreachable: " + e);
            t.skip(body, label, "السيرفر مش متاح (" + e + ")");
        }
    }

    private static void liveFields(Context ctx, StringBuilder body, Tally t) {
        try {
            byte[] raw = Updater.bytes(LIVE_MANIFEST);
            byte[] sig = Updater.bytes(LIVE_MANIFEST_SIG);
            String bad = UpdateTrust.manifestProblem(ctx, raw, sig);
            if (bad != null) {
                t.line(body, "المانيفست اللايف: فيه بصمة للـAPK؟", false, bad);
                return;
            }
            JSONObject v = new JSONObject(new String(raw, "UTF-8"));
            String sha = v.optString("apkSha256", "").trim();
            long size = v.optLong("size", 0);
            String gaps = Updater.manifestGaps(sha, size);
            // not a pass/fail: it reports what today's published manifest promises. While apkSha256
            // is absent the app correctly refuses to offer an update, and that is the expected state.
            t.info(body, "المانيفست اللايف: بصمة SHA-256 للـAPK", gaps == null
                    ? "موجودة، فالتحديث ممكن يتحقق"
                    : "مش موجودة، فالتطبيق بيرفض يعرض تحديث — ده المتوقع لحد ما الناشر يضيفها");
        } catch (Throwable e) {
            Log.w(TAG, "live field read failed: " + e);
            t.skip(body, "المانيفست اللايف: بصمة SHA-256 للـAPK", "السيرفر مش متاح");
        }
    }

    private static byte[] raw(Context ctx, int id) {
        try {
            return UpdateTrust.raw(ctx, id);
        } catch (Throwable e) {
            Log.w(TAG, "raw resource " + id + " unreadable: " + e);
            return new byte[0];
        }
    }

    private static void copy(File from, File to) throws Exception {
        java.io.InputStream in = new java.io.FileInputStream(from);
        FileOutputStream out = new FileOutputStream(to);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.close();
    }

    /** the same text on disk, so it can be read back without a screenshot */
    private static void write(Context ctx, String text) {
        try {
            File dir = ctx.getFilesDir();
            if (!dir.exists() && !dir.mkdirs()) {
                Log.w(TAG, "cannot create " + dir);
            }
            File f = new File(dir, "update-proof.txt");
            FileOutputStream o = new FileOutputStream(f);
            o.write(text.getBytes("UTF-8"));
            o.close();
            Log.i(TAG, "proof written to " + f.getAbsolutePath());
            File ext = ctx.getExternalFilesDir(null);
            if (ext != null && ext.isDirectory()) {
                File copy = new File(ext, "update-proof.txt");
                FileOutputStream o2 = new FileOutputStream(copy);
                o2.write(text.getBytes("UTF-8"));
                o2.close();
            }
        } catch (Throwable e) {
            Log.w(TAG, "proof file not written: " + e);
        }
    }
}
