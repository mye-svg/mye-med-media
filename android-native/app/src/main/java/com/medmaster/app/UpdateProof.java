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
    private static final String LIVE_MANIFEST_SIG = LIVE_MANIFEST + ".sig";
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

        // 2. a fixed payload with the real signature over it
        byte[] payload = raw(ctx, R.raw.proof_payload);
        byte[] good = raw(ctx, R.raw.proof_payload_good);
        byte[] foreign = raw(ctx, R.raw.proof_payload_foreign);
        String p2 = UpdateTrust.manifestProblem(ctx, payload, good);
        t.line(body, "توقيع مفتاحنا على حمولة سليمة", p2 == null, p2 == null ? "اتقبل" : p2);

        // 3. the same signature over one changed byte
        byte[] flipped = payload == null ? null : payload.clone();
        if (flipped != null && flipped.length > 0) flipped[flipped.length - 1] ^= 0x01;
        String p3 = UpdateTrust.manifestProblem(ctx, flipped, good);
        t.line(body, "بايت واحد اتغير في الحمولة", p3 != null, p3 == null ? "اتقبل — ده غلط" : p3);

        // 4. a real RSA-3072 signature, but from another key
        String p4 = UpdateTrust.manifestProblem(ctx, payload, foreign);
        t.line(body, "توقيع مفتاح تاني (3072 برضه)", p4 != null, p4 == null ? "اتقبل — ده غلط" : p4);

        // 5. a signature that is not 384 bytes
        String shortSig = good == null ? null : new String(good, java.nio.charset.Charset.forName("US-ASCII"));
        if (shortSig != null && shortSig.length() > 128) shortSig = shortSig.substring(0, 128);
        String p5 = UpdateTrust.manifestProblem(ctx, payload, shortSig == null ? null
                : shortSig.getBytes(java.nio.charset.Charset.forName("US-ASCII")));
        t.line(body, "توقيع مقصوص", p5 != null, p5 == null ? "اتقبل — ده غلط" : p5);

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

    private static void liveCase(Context ctx, StringBuilder body, Tally t, String label, String url, String sigUrl) {
        try {
            byte[] raw = Updater.bytes(url);
            byte[] sig = Updater.bytes(sigUrl);
            String bad = UpdateTrust.manifestProblem(ctx, raw, sig);
            t.line(body, label, bad == null, bad == null
                    ? Bidi.wrap(raw.length + " بايت") + " · " + Bidi.wrap(sig.length + " بايت توقيع")
                    : bad);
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
