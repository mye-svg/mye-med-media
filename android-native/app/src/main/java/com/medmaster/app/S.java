package com.medmaster.app;

import android.content.Context;

/** Two-language strings for the screens that build their text in code. */
final class S {

    private S() { }

    static String t(Context c, String ar, String en) {
        return Lang.isArabic(c) ? Bidi.wrap(ar) : en;
    }
}
