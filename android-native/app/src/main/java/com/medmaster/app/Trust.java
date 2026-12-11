package com.medmaster.app;

import android.util.Base64;

import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;

/**
 * The one key the app trusts for updates. Both update.json and the atlas manifest must carry a
 * signature made with the private half of this key; a manifest that a network attacker rewrites
 * cannot carry one, so the hashes inside it are only believed after this check passes.
 *
 * The private half never ships: it lives outside the repository (see scripts/sign-update.py).
 * Rotating the key means a new build, which is the point.
 */
final class Trust {

    private static final String PUBLIC_KEY = ""
            + "MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEA0FM72X3Jp8bz/aN12/ffgUvCDltE7gZc"
            + "6gPmBmeoUs0G/eOaOCS1SBIkptE1ik/Y1rdcfaYtiCFzlR3qgP3C6ZM5B93WjGNcfuDiwQqVkQLk"
            + "Fh/oZYnduvxVoKv9OcvZgptJriAoPayicu5wd4dw18bZnfQ+iKP1B4xd6s3mlcy5FXLdK8O84paZ"
            + "8PkTcZpVTDxhybNhvVYLUDGFznrUcrun4zc3Kmo4746ZodLxmF+Ks86aUB22H0ZPGX3zSToJWaVT"
            + "DIpJbDKOJCexYcQ7XI5TsoPzGrDTCWlQ/gNAK8NYkqOPRouKB6LiVNdaIQZ3S1In7RTuRNVgGVRg"
            + "NCdFF6X39uzutwQ0J96oCTeYAYeJ5ev9WY7RmZ0kGyykWl56X4anCKbI6UI1p/pAzHhF9Rs7kcyG"
            + "vuo1J4NWchbwYW1+IrGLZs+rJl4XOWo6kqj68beAxxHwQNYep+9nCOLRocXHcbyFKa447JbgNovj"
            + "GbjzZ4KFsvvLGktPGtiDliVNAgMBAAE=";

    /** a fixed payload and its real signature, so the app can prove the check works on the phone */
    private static final String TEST_PAYLOAD = "mye-n-trust-test-v1";
    private static final String TEST_SIG = "DANlUKyUJo0FfxmCBro65kWxZ+QW/gW1BvbL3YEqaM92rx+JYUkqAWh7TTa2Hq+drku91tfrFhankSwxuIDxZjSYvhFtXocTW2lAmIidSDlgMalj9QjJeZ9fjxQHNk1RX02B2wvFYajACzGTl/sQFYy3F3pq/cBqt5OdckB6t6EOsIa58B59b25ckaBTripWR3oR9A+AfP0NdB+6uRRj1wI8d0eSYydfn1UzdeiaWm8jzo2dIu7ASe7Cbhsp04h8YxnBNXJ7om3D2Ebw83tQKznBBsuSWcmWKg8Vo0YImWg1P6Mye2lXOZUCqWNv0PuxohZrZ3sNDbYJmFyGuNEnr/jZv0j4sMLutJF7MjR382TnuuHmmUXixnRKfQmwVH1n+0hvSJkc/PyyaVUHvqqsRYgELTloer+PypsBxbXisqOJcuei5lIIzqqLHXJUD0xcao5A4J/8SN4t1H0JhjTkRQn38JitLX29ius1UHiunYg1hgfxnMjV0cjIT1ZxfQKB";

    private Trust() { }

    /** "ok" when the built-in vector verifies and a tampered copy does not; used by the update screen */
    static String selfTest() {
        boolean good = signed(TEST_PAYLOAD.getBytes(java.nio.charset.Charset.forName("UTF-8")), TEST_SIG);
        boolean bad = signed((TEST_PAYLOAD + "x").getBytes(java.nio.charset.Charset.forName("UTF-8")), TEST_SIG);
        if (good && !bad) return "ok";
        return "فشل: التوقيع السليم " + (good ? "اتقبل" : "اترفض") + " والمعدّل " + (bad ? "اتقبل" : "اترفض");
    }

    /** true only when sigBase64 is a real signature of payload made with our key */
    static boolean signed(byte[] payload, String sigBase64) {
        if (payload == null || sigBase64 == null) return false;
        String sig = sigBase64.trim();
        if (sig.length() == 0) return false;
        try {
            byte[] raw = Base64.decode(sig, Base64.DEFAULT);
            Signature s = Signature.getInstance("SHA256withRSA");
            s.initVerify(key());
            s.update(payload);
            return s.verify(raw);
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Trust.signed: " + t);
            return false;
        }
    }

    private static PublicKey cached;

    private static synchronized PublicKey key() throws Exception {
        if (cached != null) return cached;
        byte[] der = Base64.decode(PUBLIC_KEY, Base64.DEFAULT);
        cached = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        return cached;
    }
}
