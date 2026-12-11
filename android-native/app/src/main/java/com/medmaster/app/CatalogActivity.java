package com.medmaster.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The lists that come from the site: lesson videos, sakeena videos, prophets stories and the drama
 * series. Each one loads its manifest, falls back to the copy built into the app, and opens the
 * item itself instead of sending the reader to a browser.
 */
public class CatalogActivity extends BaseActivity {

    public static final String MODE = "mode";

    private static final class Item {
        String title, sub, url, group, pdf, cover;
        boolean audio;
        List<Item> episodes;
        int prophetIndex = -1;
        int number;
        long seconds;
    }

    private final List<Item> items = new ArrayList<Item>();
    private LinearLayout host, list;
    private TextView status;
    private String mode = "lessons";
    private String query = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        mode = getIntent().getStringExtra(MODE);
        if (mode == null) mode = "lessons";
        drawShell();
        new Thread(new Runnable() {
            @Override public void run() {
                load();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        fill();
                        int ep = getIntent().getIntExtra("episode_index", -1);
                        if (ep >= 0 && ep < items.size()) open(items.get(ep));
                    }
                });
            }
        }, "mye-catalog").start();
    }

    private String url() {
        if ("sakina".equals(mode)) return Links.SAKEENA;
        if ("prophets".equals(mode)) return Links.PROPHETS;
        if ("drama".equals(mode)) return Links.HORROR;
        return Links.LESSON_VIDEOS;
    }

    private String asset() {
        if ("sakina".equals(mode)) return "data/sakina.json";
        if ("prophets".equals(mode)) return "data/prophets.json";
        if ("drama".equals(mode)) return "data/drama.json";
        return "data/lesson-videos.json";
    }

    private String title() {
        if ("sakina".equals(mode)) return S.t(this, "فيديوهات سكينة", "Sakeena videos");
        if ("prophets".equals(mode)) return S.t(this, "قصص الأنبياء", "Prophets stories");
        if ("drama".equals(mode)) return S.t(this, "قصص رعب ودراما", "Horror and drama");
        return S.t(this, "فيديوهات الدروس", "Lesson videos");
    }

    private void drawShell() {
        host.removeAllViews();
        Ui.header(this, title(), S.t(this, "القائمة متاحة أوفلاين · التشغيل يحتاج إنترنت", "browse offline · playback needs internet"), true);
        status = Blocks.p(this, S.t(this, "بنجيب المحتوى…", "Loading…"));
        status.setTextColor(Theme.faint(this));
        status.setTextSize(12);
        host.addView(status);
        EditText search = Blocks.input(this, S.t(this, "دوّر في العناوين…", "Search the titles…"), 0);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { query = s.toString().trim(); fill(); }
        });
        host.addView(search);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        host.addView(list);
    }

    private String body(String url, String assetName) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(20000);
            c.connect();
            if (c.getResponseCode() / 100 == 2) {
                InputStream in = c.getInputStream();
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[65536];
                int r;
                while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
                in.close();
                c.disconnect();
                return bo.toString("UTF-8");
            }
            c.disconnect();
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "CatalogActivity.java:129: " + swallowed); }
        try {
            InputStream in = getAssets().open(assetName);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
            in.close();
            return bo.toString("UTF-8");
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "CatalogActivity.java:138: " + swallowed); }
        return null;
    }

    private void load() {
        items.clear();
        String raw = body(url(), asset());
        if (raw == null) return;
        try {
            JSONObject root = new JSONObject(raw);
            if ("sakina".equals(mode)) {
                JSONArray vs = root.optJSONArray("videos");
                for (int i = 0; vs != null && i < vs.length(); i++) {
                    JSONObject v = vs.optJSONObject(i);
                    if (v == null) continue;
                    Item it = new Item();
                    it.title = v.optString("title");
                    it.sub = v.optString("dur") + ("short".equals(v.optString("type"))
                            ? S.t(this, " · شورت", " · short") : "");
                    String id = v.optString("id");
                    if (id.length() > 0) {
                        it.url = "short".equals(v.optString("type"))
                                ? "https://www.youtube.com/shorts/" + id
                                : "https://www.youtube.com/watch?v=" + id;
                    }
                    String src = v.optString("src");
                    if (!src.isEmpty()) it.url = src;
                    JSONObject go = v.optJSONObject("go");
                    if (go != null && "prophets".equals(go.optString("p"))) it.prophetIndex = go.optInt("e", -1);
                    items.add(it);
                }
            } else if ("prophets".equals(mode)) {
                JSONArray gs = root.optJSONArray("groups");
                java.util.Map<String, String> names = new java.util.HashMap<String, String>();
                for (int i = 0; gs != null && i < gs.length(); i++) {
                    JSONObject g = gs.optJSONObject(i);
                    if (g != null) names.put(g.optString("id"), g.optString("ar"));
                }
                JSONArray eps = root.optJSONArray("episodes");
                for (int i = 0; eps != null && i < eps.length(); i++) {
                    JSONObject e = eps.optJSONObject(i);
                    if (e == null) continue;
                    Item it = new Item();
                    it.title = e.optString("ar");
                    it.sub = e.optString("dur") + " · " + e.optString("size_mb") + " MB";
                    it.url = e.optString("url");
                    it.group = names.containsKey(e.optString("g")) ? names.get(e.optString("g")) : "";
                    items.add(it);
                }
            } else if ("drama".equals(mode)) {
                JSONArray ss = root.optJSONArray("series");
                for (int i = 0; ss != null && i < ss.length(); i++) {
                    JSONObject s = ss.optJSONObject(i);
                    if (s == null) continue;
                    Item it = new Item();
                    JSONObject t = s.optJSONObject("title");
                    it.title = t == null ? s.optString("id") : t.optString("ar");
                    it.cover = s.optString("cover");
                    JSONObject d = s.optJSONObject("description");
                    it.sub = d == null ? "" : d.optString("ar");
                    JSONArray eps = s.optJSONArray("episodes");
                    if (eps != null && eps.length() > 0) {
                        it.episodes = new ArrayList<>();
                        for (int j = 0; j < eps.length(); j++) {
                            JSONObject e = eps.optJSONObject(j);
                            if (e == null) continue;
                            Item ep = new Item();
                            JSONObject title = e.optJSONObject("title");
                            ep.title = title == null ? String.valueOf(e.optInt("number", j + 1))
                                    : S.t(this, title.optString("ar"), title.optString("en"));
                            // a series that has a picture plays the picture; the audio file is the fallback
                            String epVideo = e.optString("videoUrl");
                            String epAudio = e.optString("audioUrl");
                            ep.url = epVideo.length() > 0 ? epVideo : epAudio;
                            ep.audio = epVideo.length() == 0 && epAudio.length() > 0;
                            ep.number = e.optInt("number", j + 1);
                            ep.seconds = e.optInt("duration", 0);
                            if (!ep.url.isEmpty()) it.episodes.add(ep);
                        }
                        java.util.Collections.sort(it.episodes, new java.util.Comparator<Item>() {
                            @Override public int compare(Item a, Item b) { return Integer.compare(a.number, b.number); }
                        });
                        it.group = "";
                        long total = 0;
                        for (int j = 0; j < it.episodes.size(); j++) total += it.episodes.get(j).seconds;
                        it.sub = S.n(this, it.episodes.size()) + S.t(this, " حلقة", " episodes")
                                + (total > 0 ? " · " + S.n(this, total / 60) + S.t(this, " دقيقة", " min") : "");
                    }
                    items.add(it);
                }
            } else {
                java.util.Iterator<String> keys = root.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    JSONObject o = root.optJSONObject(key);
                    if (o == null) continue;
                    Item it = new Item();
                    it.title = o.optString("t");
                    it.group = key;
                    JSONObject video = o.optJSONObject("video");
                    String v = video == null ? "" : video.optString("url");
                    String dur = video == null ? "" : video.optString("duration");
                    // a lesson we host ourselves carries its file in "s" and its minutes in "d"
                    if (v.isEmpty()) v = o.optString("s");
                    if (dur.isEmpty() && !o.optString("d").isEmpty()) dur = o.optString("d") + " min";
                    it.url = v;
                    it.pdf = o.optString("p");
                    if (it.url.isEmpty() && it.pdf.isEmpty()) continue;
                    it.sub = v.isEmpty() ? "PDF" : S.t(this, "فيديو", "Video")
                            + (it.pdf.isEmpty() ? "" : " + PDF")
                            + (dur.isEmpty() ? "" : " · " + dur);
                    items.add(it);
                }
            }
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "CatalogActivity.java:244: " + swallowed); }
    }

    private void fill() {
        if (list == null) return;
        list.removeAllViews();
        int shown = 0;
        String lastGroup = null;
        for (int i = 0; i < items.size() && shown < 120; i++) {
            Item it = items.get(i);
            if (query.length() > 0 && !(it.title != null && it.title.toLowerCase(Locale.ROOT)
                    .contains(query.toLowerCase(Locale.ROOT)))) continue;
            if (it.group != null && it.group.length() > 0 && !it.group.equals(lastGroup)) {
                list.addView(Blocks.h2(this, it.group));
                lastGroup = it.group;
            }
            shown++;
            final Item f = it;
            LinearLayout card = Blocks.card(this);
            TextView t = new TextView(this);
            t.setText(it.title);
            t.setTextColor(Theme.text(this));
            t.setTextSize(14);
            card.addView(t);
            if (it.sub != null && it.sub.length() > 0) {
                TextView s = Blocks.p(this, it.sub);
                s.setTextColor(Theme.faint(this));
                card.addView(s);
            }
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(f); }
            });
            list.addView(card);
        }
        status.setText(items.isEmpty()
                ? S.t(this, "مش قادر يجيب المحتوى دلوقتي — محتاج نت مرة واحدة.", "Could not load the content right now; it needs a connection once.")
                : S.n(this, shown) + S.t(this, " من ", " of ") + S.n(this, items.size()));
    }

    private void open(Item it) {
        if (it.prophetIndex >= 0) {
            Intent i = new Intent(this, CatalogActivity.class);
            i.putExtra(MODE, "prophets");
            i.putExtra("episode_index", it.prophetIndex);
            startActivity(i);
            return;
        }
        if (it.episodes != null && !it.episodes.isEmpty()) {
            org.json.JSONArray arr = new org.json.JSONArray();
            for (int j = 0; j < it.episodes.size(); j++) {
                Item ep = it.episodes.get(j);
                org.json.JSONObject o = new org.json.JSONObject();
                try {
                    o.put("t", ep.title == null ? "" : ep.title);
                    o.put("u", ep.url == null ? "" : ep.url);
                    o.put("d", ep.seconds);
                    o.put("a", ep.audio);
                } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "CatalogActivity.java:301: " + swallowed);
                }
                arr.put(o);
            }
            startActivity(new Intent(this, EpisodeActivity.class)
                    .putExtra(EpisodeActivity.TITLE, it.title)
                    .putExtra(EpisodeActivity.COVER, it.cover)
                    .putExtra(EpisodeActivity.EPISODES, arr.toString()));
            return;
        }
        if (it.pdf != null && !it.pdf.isEmpty() && it.url != null && !it.url.isEmpty()) {
            new android.app.AlertDialog.Builder(this).setTitle(it.title)
                    .setItems(new String[]{S.t(this, "فيديو", "Video"), "PDF"},
                            (dialog, which) -> play(it.title, which == 0 ? it.url : it.pdf)).show();
        } else play(it.title, it.url == null || it.url.isEmpty() ? it.pdf : it.url);
    }

    private void play(String title, String url) {
        if (url == null || url.isEmpty()) return;
        Uri uri = Uri.parse(url);
        if (!"https".equals(uri.getScheme())) return;
        String host = uri.getHost();
        String file = "mye-med.pages.dev".equals(host) ? uri.getQueryParameter("f") : null;
        if (file != null && file.endsWith(".pdf")) {
            startActivity(new Intent(this, PdfActivity.class)
                    .putExtra(PdfActivity.URL, url).putExtra("title", title));
        } else if (file != null && (file.endsWith(".mp4") || file.endsWith(".mp3") || file.endsWith(".m4a"))) {
            startActivity(new Intent(this, CatalogPlayerActivity.class)
                    .putExtra("url", url).putExtra("title", title));
        } else {
            try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
            catch (android.content.ActivityNotFoundException e) {
                android.widget.Toast.makeText(this, S.t(this, "مفيش تطبيق يفتح الرابط.", "No app can open this link."), android.widget.Toast.LENGTH_SHORT).show();
            }
        }
    }
}
