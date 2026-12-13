package com.medmaster.app;

import android.content.Context;

/** JVM stand-in for the release class: the real addresses, with a switch so the rollback can be exercised. */
final class TestUrls {
    private TestUrls() { }

    static String manifest(Context c) { return Net.VERSION_URL; }

    static String manifestSig(Context c) { return ContentUpdater.MANIFEST_SIG_URL; }

    static boolean failRename(Context c) { return Boolean.getBoolean("mye.failrename"); }
}
