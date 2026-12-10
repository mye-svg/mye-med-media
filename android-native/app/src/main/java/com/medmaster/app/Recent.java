package com.medmaster.app;

import android.content.Context;
import android.content.SharedPreferences;

/** The last chapters a reader opened, so home can offer "continue where you stopped". */
final class Recent {

    private static final String PREFS = "mye_recent";
    private static final String KEY = "items";
    private static final int MAX = 4;

    private Recent() { }

    static void add(Context c, String label, String section, String subject, int chap) {
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String line = label + "\u0001" + section + "\u0001" + subject + "\u0001" + chap;
        StringBuilder out = new StringBuilder(line);
        String old = sp.getString(KEY, "");
        int n = 0;
        if (!old.isEmpty()) {
            for (String s : old.split("\n")) {
                if (s.isEmpty() || s.equals(line)) continue;
                if (n >= MAX - 1) break;
                out.append('\n').append(s);
                n++;
            }
        }
        sp.edit().putString(KEY, out.toString()).apply();
    }

    static int count(Context c) {
        return list(c).length;
    }

    static void clear(Context c) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, "").apply();
    }

    static String[][] list(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY, "");
        if (raw.isEmpty()) return new String[0][];
        java.util.List<String[]> out = new java.util.ArrayList<String[]>();
        for (String s : raw.split("\n")) {
            String[] p = s.split("\u0001");
            if (p.length == 4) out.add(p);
        }
        return out.toArray(new String[0][]);
    }
}
