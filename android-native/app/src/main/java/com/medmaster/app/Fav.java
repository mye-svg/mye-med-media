package com.medmaster.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Saved questions and cards, kept on the device. Nothing leaves the phone. */
final class Fav {

    static final class Item {
        String subject, part, id, q, sub;

        String key() { return subject + "|" + part + "|" + id; }
    }

    private static final String PREFS = "mye_fav";
    private static final String KEY = "items";

    private Fav() { }

    /** set when the saved list could not be read, so the screen can say so */
    static String lastError = "";

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static List<Item> all(Context c) {
        List<Item> out = new ArrayList<Item>();
        String raw = sp(c).getString(KEY, "[]");
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Item it = new Item();
                it.subject = o.optString("s");
                it.part = o.optString("p");
                it.id = o.optString("i");
                it.q = o.optString("q");
                it.sub = o.optString("u");
                out.add(it);
            }
            lastError = "";
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "Fav.java:46: " + swallowed);
            lastError = "مش قادر أقرا المحفوظات على الجهاز."; }
        return out;
    }

    static boolean has(Context c, String subject, String part, String id) {
        String k = subject + "|" + part + "|" + id;
        List<Item> l = all(c);
        for (int i = 0; i < l.size(); i++) if (l.get(i).key().equals(k)) return true;
        return false;
    }

    static boolean hasKey(Context c, String key) {
        List<Item> l = all(c);
        for (int i = 0; i < l.size(); i++) if (l.get(i).key().equals(key)) return true;
        return false;
    }

    /** used when a favourite comes back from the account */
    static void addItem(Context c, String subject, String part, String id, String q, String sub) {
        if (hasKey(c, subject + "|" + part + "|" + id)) return;
        Item it = new Item();
        it.subject = subject;
        it.part = part;
        it.id = id;
        it.q = q;
        it.sub = sub;
        List<Item> l = all(c);
        l.add(it);
        save(c, l);
    }

    /** add or remove; returns true when the item is now saved */
    static boolean toggle(Context c, Item it) {
        List<Item> l = all(c);
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).key().equals(it.key())) {
                l.remove(i);
                save(c, l);
                return false;
            }
        }
        l.add(it);
        save(c, l);
        return true;
    }

    static void clear(Context c) {
        sp(c).edit().putString(KEY, "[]").apply();
    }

    private static void save(Context c, List<Item> l) {
        JSONArray a = new JSONArray();
        for (int i = 0; i < l.size(); i++) {
            Item it = l.get(i);
            try {
                JSONObject o = new JSONObject();
                o.put("s", it.subject);
                o.put("p", it.part);
                o.put("i", it.id);
                o.put("q", it.q == null ? "" : it.q);
                o.put("u", it.sub == null ? "" : it.sub);
                a.put(o);
            } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "Fav.java:108: " + swallowed); }
        }
        sp(c).edit().putString(KEY, a.toString()).apply();
    }
}
