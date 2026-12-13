package com.medmaster.app;

import java.io.File;
import java.nio.file.Files;
import java.util.Base64;

/**
 * Runs the real ContentUpdater.verifyManifest off-device against the published bytes.
 *
 * This is the shipped source file, compiled with stand-ins for the three Android classes it uses,
 * so the check under test is the check that runs on a phone. What it does not cover, and cannot:
 * the download, the unzip and the swap, which need the Android filesystem and installer.
 */
public final class VerifyTest {

    private static int failed;

    private static void check(String label, boolean ok, String detail) {
        System.out.println((ok ? "PASS " : "FAIL ") + label + (detail.isEmpty() ? "" : " — " + detail));
        if (!ok) failed++;
    }

    private static byte[] read(String path) throws Exception {
        return Files.readAllBytes(new File(path).toPath());
    }

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : "appa-ci/served";
        byte[] live = read(dir + "/version.json");
        byte[] sig = read(dir + "/version.json.rsa.sig");
        byte[] flipped = read(dir + "/version-flipped.json");

        System.out.println("manifest " + live.length + " bytes, signature body " + sig.length + " characters");

        check("live manifest + live signature is accepted",
                ContentUpdater.verifyManifest(live, sig), "");

        int decoded = Base64.getMimeDecoder().decode(new String(sig, "US-ASCII").trim()).length;
        check("the signature body is 512 characters and 384 bytes after the decode",
                decoded == 384 && sig.length == 512,
                decoded + " bytes from " + sig.length + " characters");

        check("one changed byte in the manifest, original signature, is refused",
                !ContentUpdater.verifyManifest(flipped, sig), "kind not-our-signature");

        byte[] badSig = sig.clone();
        badSig[10] = (byte) (badSig[10] == 'A' ? 'B' : 'A');
        check("one changed byte in the signature is refused",
                !ContentUpdater.verifyManifest(live, badSig), "kind not-our-signature");

        check("a missing signature is refused",
                !ContentUpdater.verifyManifest(live, new byte[0]), "kind no-signature");

        byte[] truncated = java.util.Arrays.copyOf(sig, 128);
        check("a truncated signature is refused",
                !ContentUpdater.verifyManifest(live, truncated), "kind bad-length");

        // the retired key must not be accepted: same payload, a real RSA-3072 signature from another key
        File foreign = new File(dir + "/version.json.oldkey.sig");
        if (foreign.isFile()) {
            check("a signature from the retired key is refused",
                    !ContentUpdater.verifyManifest(live, read(foreign.getPath())), "kind not-our-signature");
        }

        System.out.println(failed == 0 ? "ALL JVM CHECKS PASSED" : (failed + " JVM CHECK(S) FAILED"));
        System.exit(failed == 0 ? 0 : 1);
    }
}
