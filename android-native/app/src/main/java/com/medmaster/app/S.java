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

    /** a count in the reader's own digits: Arabic-Indic in Arabic, Latin in English */
    static String n(Context c, long v) {
        if (!Lang.isArabic(c)) return Long.toString(v);
        return NumberFormat.getInstance(new Locale("ar", "EG")).format(v);
    }
}
