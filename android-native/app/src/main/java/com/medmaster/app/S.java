package com.medmaster.app;

import android.content.Context;

import java.text.NumberFormat;
import java.util.Locale;

/** Two-language strings for the screens that build their text in code. */
final class S {

    private S() { }

    static String t(Context c, String ar, String en) {
        return Lang.isArabic(c) ? Bidi.wrap(ar) : en;
    }

    /** a resource string that carries numbers, always in Latin digits even on an Arabic device */
    static String f(Context c, int resId, Object... args) {
        return String.format(Locale.US, c.getString(resId), args);
    }

    /** a count in Latin digits everywhere, grouped with commas */
    static String n(Context c, long v) {
        return NumberFormat.getInstance(Locale.US).format(v);
    }
}
