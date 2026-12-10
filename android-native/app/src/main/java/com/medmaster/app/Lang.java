package com.medmaster.app;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import java.util.Locale;

/** The UI language switch: Arabic (default) or English, stored on the device. */
final class Lang {

    private static final String PREFS = "mye_ui";
    private static final String KEY = "lang";

    private Lang() { }

    static String code(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getString(KEY, "ar");
    }

    static boolean isArabic(Context c) { return !"en".equals(code(c)); }

    static void set(Context c, String code) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, code).apply();
    }

    /** swap the language and rebuild the screen that asked for it */
    static void toggle(Activity a) {
        set(a, isArabic(a) ? "en" : "ar");
        a.recreate();
    }

    /** the reader's text size, one of three steps */
    static float scale(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getFloat("scale", 1f);
    }

    /** the Aa button: normal -> large -> larger -> normal */
    static void cycleScale(Activity a) {
        float cur = scale(a);
        float next = cur < 1.08f ? 1.15f : (cur < 1.25f ? 1.3f : 1f);
        a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putFloat("scale", next).apply();
        a.recreate();
    }

    /** wrap the base context so every resource string and the layout direction follow the choice */
    static Context wrap(Context base) {
        Locale locale = new Locale(code(base));
        Locale.setDefault(locale);
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.setLocale(locale);
        cfg.setLayoutDirection(locale);
        cfg.fontScale = scale(base);
        return base.createConfigurationContext(cfg);
    }
}
