package com.medmaster.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Cross-device sync through the site's /api/sync, with the same token as the account.
 *
 * The blob belongs to the site: it keeps "fav" (key -> [0|1, ts]), "done", "tabs" and "del".
 * This app only writes the "fav" entries it knows about and leaves every other key exactly as it
 * found it, so a phone can never wipe what the site saved. The favourite rows themselves live
 * under "mye" -> "favItems", a key the site ignores, so a second phone can restore the text too.
 */
final class Sync {

    static final class Result {
        boolean ok;
        String message;
        Result(boolean ok, String message) { this.ok = ok; this.message = message; }
    }

    private Sync() { }

    static Result syncNow(Context c) {
        if (!Auth.signedIn(c)) return new Result(false, "مش داخل بحساب.");
        if (!Auth.online(c)) {
            Auth.setPending(c, true);
            return new Result(false, "مفيش نت دلوقتي — المزامنة هتحصل أول ما النت يرجع.");
        }
        try {
            String token = Auth.token(c);
            JSONObject answer = Auth.get("/api/sync", token);
            if (answer.optInt("_status", 0) == 401) {
                Auth.clear(c);
                return new Result(false, "الجلسة خلصت — سجّل دخول تاني.");
            }
            String raw = answer.optString("blob", "");
            JSONObject blob = raw.length() > 0 ? new JSONObject(raw) : new JSONObject();

            JSONObject fav = blob.optJSONObject("fav");
            if (fav == null) { fav = new JSONObject(); blob.put("fav", fav); }
            JSONObject mine = blob.optJSONObject("mye");
            if (mine == null) { mine = new JSONObject(); blob.put("mye", mine); }
            JSONObject items = mine.optJSONObject("favItems");
            if (items == null) { items = new JSONObject(); mine.put("favItems", items); }

            long now = System.currentTimeMillis();
            List<Fav.Item> local = Fav.all(c);
            for (int i = 0; i < local.size(); i++) {
                Fav.Item it = local.get(i);
                String k = it.key();
                JSONArray mark = new JSONArray();
                mark.put(1);
                mark.put(now);
                fav.put(k, mark);
                JSONObject row = new JSONObject();
                row.put("q", it.q == null ? "" : it.q);
                row.put("u", it.sub == null ? "" : it.sub);
                row.put("s", it.subject == null ? "" : it.subject);
                row.put("p", it.part == null ? "" : it.part);
                row.put("i", it.id == null ? "" : it.id);
                items.put(k, row);
            }

            int restored = 0;
            List<String> keys = new ArrayList<String>();
            for (Iterator<String> it2 = items.keys(); it2.hasNext(); ) keys.add(it2.next());
            for (int i = 0; i < keys.size(); i++) {
                String k = keys.get(i);
                JSONArray mark = fav.optJSONArray(k);
                if (mark == null || mark.optInt(0) != 1) continue;
                if (Fav.hasKey(c, k)) continue;
                JSONObject row = items.optJSONObject(k);
                if (row == null) continue;
                Fav.addItem(c, row.optString("s"), row.optString("p"), row.optString("i"),
                        row.optString("q"), row.optString("u"));
                restored++;
            }

            JSONObject body = new JSONObject();
            body.put("blob", blob.toString());
            JSONObject sent = Auth.put("/api/sync", token, body);
            if (sent.optInt("_status", 0) == 401) {
                Auth.clear(c);
                return new Result(false, "الجلسة خلصت — سجّل دخول تاني.");
            }
            if (sent.optInt("_status", 0) >= 400) {
                Auth.setPending(c, true);
                return new Result(false, "السيرفر رفض الحفظ — هنجرب تاني بعدين.");
            }
            Auth.setLastSync(c, now);
            Auth.setPending(c, false);
            String msg = "تمت المزامنة: " + local.size() + " محفوظ من الجهاز";
            if (restored > 0) msg += " · " + restored + " رجع من حسابك";
            return new Result(true, msg);
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Sync.java:102: " + t);
            Auth.setPending(c, true);
            return new Result(false, "المزامنة ما تمتش دلوقتي — هنجرب أول ما النت يرجع.");
        }
    }

    /** fire and forget, for app start and after sign-in */
    static void syncQuietly(final Context c) {
        if (!Auth.signedIn(c) || !Auth.online(c)) {
            if (Auth.signedIn(c)) Auth.setPending(c, true);
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() { syncNow(c); }
        }, "mye-sync").start();
    }
}
