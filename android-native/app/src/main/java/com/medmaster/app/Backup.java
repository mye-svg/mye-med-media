package com.medmaster.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.Iterator;
import java.util.Map;

/**
 * The reader's own progress, as one file they can keep: favourites, what they were reading, the
 * plan, the counters and the language. Export writes it out, import puts it back on any phone.
 */
final class Backup {

    /** every store that holds something the reader would miss if the phone was replaced */
    static final String[] STORES = {
            "mye_stats", "mye_plan", "mye_fav", "mye_recent", "mye_ui", "mye_games"
    };

    private Backup() { }

    static String dump(Context c) throws Exception {
        JSONObject root = new JSONObject();
        root.put("app", "MYE_N");
        root.put("version", version(c));
        root.put("savedAt", System.currentTimeMillis());
        JSONObject stores = new JSONObject();
        for (int i = 0; i < STORES.length; i++) {
            SharedPreferences p = c.getSharedPreferences(STORES[i], Context.MODE_PRIVATE);
            JSONObject one = new JSONObject();
            Map<String, ?> all = p.getAll();
            Iterator<? extends Map.Entry<String, ?>> it = all.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<String, ?> e = it.next();
                Object v = e.getValue();
                JSONObject cell = new JSONObject();
                if (v instanceof Boolean) {
                    cell.put("t", "b");
                    cell.put("v", ((Boolean) v).booleanValue());
                } else if (v instanceof Integer) {
                    cell.put("t", "i");
                    cell.put("v", ((Integer) v).intValue());
                } else if (v instanceof Long) {
                    cell.put("t", "l");
                    cell.put("v", ((Long) v).longValue());
                } else if (v instanceof Float) {
                    cell.put("t", "f");
                    cell.put("v", ((Float) v).doubleValue());
                } else {
                    cell.put("t", "s");
                    cell.put("v", String.valueOf(v));
                }
                one.put(e.getKey(), cell);
            }
            stores.put(STORES[i], one);
        }
        root.put("stores", stores);
        return root.toString(1);
    }

    /** returns how many values were put back; throws when the file is not one of ours */
    static int restore(Context c, String text) throws Exception {
        JSONObject root = new JSONObject(text);
        if (!root.has("stores")) throw new IllegalArgumentException("not a MYE_N backup");
        JSONObject stores = root.getJSONObject("stores");
        int n = 0;
        for (int i = 0; i < STORES.length; i++) {
            if (!stores.has(STORES[i])) continue;
            JSONObject one = stores.getJSONObject(STORES[i]);
            SharedPreferences.Editor ed = c.getSharedPreferences(STORES[i], Context.MODE_PRIVATE).edit();
            ed.clear();
            Iterator<String> keys = one.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                JSONObject cell = one.getJSONObject(k);
                String t = cell.optString("t", "s");
                if ("b".equals(t)) ed.putBoolean(k, cell.optBoolean("v"));
                else if ("i".equals(t)) ed.putInt(k, cell.optInt("v"));
                else if ("l".equals(t)) ed.putLong(k, cell.optLong("v"));
                else if ("f".equals(t)) ed.putFloat(k, (float) cell.optDouble("v"));
                else ed.putString(k, cell.optString("v"));
                n++;
            }
            ed.apply();
        }
        return n;
    }

    static String name() {
        return "mye-n-backup-" + Stats.today() + ".json";
    }

    private static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Backup.version: " + t);
            return "";
        }
    }
}
