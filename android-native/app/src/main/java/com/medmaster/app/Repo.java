package com.medmaster.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * All screen content comes from JSON bundled in assets/. Nothing here touches the network.
 *   nav.json            sections and subjects with their Arabic and English names
 *   content-index.json  subjects -> chapters -> parts -> lessons (the full curriculum index)
 *   cards/<subject>.json practical cards per part (question, answer, image url, credit)
 */
final class Repo {

    private static final String TAG = "MYE_REPO";
    private static Repo inst;

    static final class Section {
        String id, icon, nameAr, nameEn;
        final List<Subject> subjects = new ArrayList<Subject>();
    }

    static final class Subject {
        String id, nameAr, nameEn;
        int chapters, parts;
    }

    static final class Chapter {
        int num;
        String nameEn;
        final List<Part> parts = new ArrayList<Part>();
    }

    static final class Part {
        String key, nameEn, search;
        int num, lessons;
        final List<String[]> lessonTitles = new ArrayList<String[]>();
    }

    static final class Track {
        String id, en, ar, file;
    }

    static final class Card {
        String id, img, q, a, title, credit, lic, src;
    }

    static final class Hit {
        String kind, title, sub, subjectId;
        int chap, part;
    }

    interface Ready { void onReady(); }

    private final Context app;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Object lock = new Object();
    private final List<Ready> waiters = new ArrayList<Ready>();
    private final List<Section> sections = new ArrayList<Section>();
    private final Map<String, List<Chapter>> chapters = new HashMap<String, List<Chapter>>();
    private final Map<String, Map<String, List<Card>>> cards = new HashMap<String, Map<String, List<Card>>>();
    private final Map<String, String> partPdf = new HashMap<String, String>();
    private final Map<String, String> partLibFile = new HashMap<String, String>();
    private final List<Track> tracks = new ArrayList<Track>();
    private volatile boolean indexReady;
    private boolean loading;
    private boolean navLoaded;

    private Repo(Context c) { app = c.getApplicationContext(); }

    static Repo get(Context c) {
        if (inst == null) inst = new Repo(c);
        return inst;
    }

    List<Section> sections() { return sections; }

    void start() {
        if (!navLoaded) {
            navLoaded = true;
            try { loadNav(); } catch (Throwable t) { Log.w(TAG, "nav failed: " + t); }
            try { loadExtras(); } catch (Throwable t) { Log.w(TAG, "extras failed: " + t); }
        }
        withIndex(null);
    }

    /** Runs r on the UI thread once the curriculum index is in memory. */
    void withIndex(final Ready r) {
        boolean readyNow = false;
        boolean startLoader = false;
        synchronized (lock) {
            if (indexReady) {
                readyNow = true;
            } else {
                if (r != null) waiters.add(r);
                if (!loading) { loading = true; startLoader = true; }
            }
        }
        if (readyNow) { if (r != null) r.onReady(); return; }
        if (!startLoader) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try { loadIndex(); } catch (Throwable t) { Log.w(TAG, "index failed: " + t); }
                final List<Ready> copy = new ArrayList<Ready>();
                synchronized (lock) {
                    indexReady = true;
                    loading = false;
                    copy.addAll(waiters);
                    waiters.clear();
                }
                ui.post(new Runnable() {
                    @Override public void run() {
                        for (int i = 0; i < copy.size(); i++) copy.get(i).onReady();
                    }
                });
            }
        }, "mye-index").start();
    }

    private String asset(String path) throws Exception {
        InputStream in = app.getAssets().open(path);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    private void loadNav() throws Exception {
        JSONArray arr = new JSONArray(asset("nav.json"));
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Section s = new Section();
            s.id = o.optString("id");
            s.icon = o.optString("ic");
            JSONObject n = o.optJSONObject("n");
            if (n != null) { s.nameAr = n.optString("ar"); s.nameEn = n.optString("en"); }
            JSONArray subs = o.optJSONArray("s");
            if (subs != null) for (int j = 0; j < subs.length(); j++) {
                JSONObject so = subs.optJSONObject(j);
                if (so == null) continue;
                Subject su = new Subject();
                su.id = so.optString("id");
                JSONObject sn = so.optJSONObject("n");
                if (sn != null) { su.nameAr = sn.optString("ar"); su.nameEn = sn.optString("en"); }
                su.parts = so.optInt("parts", 0);
                su.chapters = so.optInt("ch", 0);
                s.subjects.add(su);
            }
            sections.add(s);
        }
    }

    /** Bundled PDF map, the library file map for downloads, and the audio track list. */
    private void loadExtras() {
        try {
            JSONObject m = new JSONObject(asset("pdf/index.json"));
            Iterator<String> it = m.keys();
            while (it.hasNext()) {
                String k = it.next();
                partPdf.put(k, m.optString(k));
            }
        } catch (Throwable t) {
            Log.w(TAG, "pdf index: " + t);
        }
        try {
            JSONArray a = new JSONArray(asset("audio/index.json"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Track tr = new Track();
                tr.id = o.optString("id");
                tr.en = o.optString("en");
                tr.ar = o.optString("ar");
                tr.file = o.optString("file");
                tracks.add(tr);
            }
        } catch (Throwable t) {
            Log.w(TAG, "audio index: " + t);
        }
        try {
            JSONObject lib = new JSONObject(asset("library.json"));
            JSONArray sections = lib.optJSONArray("sections");
            Map<String, String> idByName = new HashMap<String, String>();
            for (int i = 0; i < sections.length(); i++) {
                JSONObject sec = sections.optJSONObject(i);
                if (sec == null) continue;
                JSONArray subs = sec.optJSONArray("subjects");
                if (subs == null) continue;
                for (int j = 0; j < subs.length(); j++) {
                    JSONObject su = subs.optJSONObject(j);
                    if (su == null) continue;
                    String sid = null;
                    for (int k = 0; k < this.sections.size(); k++) {
                        List<Subject> list = this.sections.get(k).subjects;
                        for (int z = 0; z < list.size(); z++) {
                            if (list.get(z).nameEn.equals(su.optString("name"))) sid = list.get(z).id;
                        }
                    }
                    if (sid == null) continue;
                    JSONArray chs = su.optJSONArray("chapters");
                    if (chs == null) continue;
                    for (int c = 0; c < chs.length(); c++) {
                        JSONObject ch = chs.optJSONObject(c);
                        if (ch == null) continue;
                        JSONArray ps = ch.optJSONArray("parts");
                        if (ps == null) continue;
                        for (int q = 0; q < ps.length(); q++) {
                            JSONObject po = ps.optJSONObject(q);
                            if (po == null) continue;
                            int pn = po.optInt("pn", q + 1);
                            partLibFile.put(sid + "/" + (c + 1) + "/" + pn, po.optString("file"));
                        }
                    }
                }
            }
            Log.i(TAG, "library map: " + partLibFile.size() + " parts");
        } catch (Throwable t) {
            Log.w(TAG, "library: " + t);
        }
    }

    /** assets path of a bundled PDF for this part, or null. */
    String bundledPdf(String partKey) {
        return partPdf.get(partKey);
    }

    /** path inside /packs/library/ for this part, or null when the library has no PDF for it. */
    String libraryPdf(String partKey) {
        return partLibFile.get(partKey);
    }

    List<Track> tracks() {
        return tracks;
    }

    List<String[]> lessonTitles(String subjectId, int chapNum, int partNum) {
        Part p = partOf(subjectId, chapNum, partNum);
        return p == null ? new ArrayList<String[]>() : p.lessonTitles;
    }

    /**
     * content-index.json carries lesson titles for part of the curriculum; the pack index the site
     * loads carries every part. Add the parts only the pack index knows, so a subject's part list
     * is as long as the counter on its row.
     */
    private void mergePackIndex() {
        try {
            JSONObject root = new JSONObject(asset("index-core.json"));
            JSONObject subs = root.optJSONObject("subjects");
            if (subs == null) return;
            Iterator<String> it = subs.keys();
            while (it.hasNext()) {
                String sid = it.next();
                JSONObject so = subs.optJSONObject(sid);
                if (so == null) continue;
                JSONObject chs = so.optJSONObject("chapters");
                if (chs == null) continue;
                List<Chapter> list = chapters.get(sid);
                if (list == null) { list = new ArrayList<Chapter>(); chapters.put(sid, list); }
                Iterator<String> cit = chs.keys();
                while (cit.hasNext()) {
                    String ck = cit.next();
                    JSONObject co = chs.optJSONObject(ck);
                    if (co == null) continue;
                    int cnum = toInt(ck, 0);
                    Chapter ch = null;
                    for (int i = 0; i < list.size(); i++) if (list.get(i).num == cnum) ch = list.get(i);
                    if (ch == null) {
                        ch = new Chapter();
                        ch.num = cnum;
                        ch.nameEn = "Chapter " + ck;
                        list.add(ch);
                    }
                    JSONObject ps = co.optJSONObject("parts");
                    if (ps == null) continue;
                    Iterator<String> pit = ps.keys();
                    while (pit.hasNext()) {
                        String pk = pit.next();
                        JSONObject po = ps.optJSONObject(pk);
                        if (po == null) continue;
                        int pnum = toInt(pk, 0);
                        boolean have = false;
                        for (int i = 0; i < ch.parts.size(); i++) if (ch.parts.get(i).num == pnum) have = true;
                        if (have) continue;
                        Part p = new Part();
                        p.num = pnum;
                        p.key = sid + "/" + ck + "/" + pk;
                        String pn = po.optString("part_en", "");
                        if (pn.isEmpty() || pn.equals("null")) pn = "";
                        p.nameEn = pn.isEmpty() ? ("Part " + pk) : pn;
                        p.lessons = po.optInt("l", 0);
                        p.search = (p.nameEn + " " + sid + " " + ck + " " + pk).toLowerCase(Locale.ROOT);
                        ch.parts.add(p);
                    }
                }
                Collections.sort(list, new Comparator<Chapter>() {
                    @Override public int compare(Chapter a, Chapter b) { return a.num - b.num; }
                });
                for (int ci = 0; ci < list.size(); ci++) {
                    final List<Part> pl = list.get(ci).parts;
                    Collections.sort(pl, new Comparator<Part>() {
                        @Override public int compare(Part a, Part b) { return a.num - b.num; }
                    });
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "pack index merge failed: " + t);
        }
    }

    private void loadIndex() throws Exception {
        JSONObject root = new JSONObject(asset("content-index.json"));
        JSONObject subs = root.optJSONObject("subjects");
        if (subs == null) return;
        Iterator<String> it = subs.keys();
        while (it.hasNext()) {
            String sid = it.next();
            JSONObject so = subs.optJSONObject(sid);
            if (so == null) continue;
            JSONObject chs = so.optJSONObject("chapters");
            List<Chapter> list = new ArrayList<Chapter>();
            if (chs != null) {
                Iterator<String> cit = chs.keys();
                while (cit.hasNext()) {
                    String ck = cit.next();
                    JSONObject co = chs.optJSONObject(ck);
                    if (co == null) continue;
                    Chapter ch = new Chapter();
                    ch.num = toInt(ck, 0);
                    String cn = co.optString("app_chapter_en", "");
                    if (cn.isEmpty() || cn.equals("null")) cn = "";
                    ch.nameEn = cn.isEmpty() ? ("Chapter " + ck) : cn;
                    JSONObject ps = co.optJSONObject("parts");
                    if (ps != null) {
                        Iterator<String> pit = ps.keys();
                        while (pit.hasNext()) {
                            String pk = pit.next();
                            JSONObject po = ps.optJSONObject(pk);
                            if (po == null) continue;
                            Part p = new Part();
                            p.num = toInt(pk, 0);
                            p.key = sid + "/" + ck + "/" + pk;
                            String pn = po.optString("part_en", "");
                            if (pn.isEmpty() || pn.equals("null")) pn = "";
                            p.nameEn = pn.isEmpty() ? ("Part " + pk) : pn;
                            StringBuilder sb = new StringBuilder(p.nameEn.toLowerCase(Locale.ROOT));
                            JSONArray ls = po.optJSONArray("lessons");
                            if (ls != null) {
                                p.lessons = ls.length();
                                for (int k = 0; k < ls.length(); k++) {
                                    JSONObject lo = ls.optJSONObject(k);
                                    if (lo == null) continue;
                                    String te = lo.optString("title_en", "");
                                    String ta = lo.optString("title_ar", "");
                                    p.lessonTitles.add(new String[]{te, ta});
                                    sb.append(' ').append(te.toLowerCase(Locale.ROOT));
                                    sb.append(' ').append(ta.toLowerCase(Locale.ROOT));
                                }
                            }
                            p.search = sb.toString();
                            ch.parts.add(p);
                        }
                    }
                    list.add(ch);
                }
            }
            Collections.sort(list, new Comparator<Chapter>() {
                @Override public int compare(Chapter a, Chapter b) { return a.num - b.num; }
            });
            for (int ci = 0; ci < list.size(); ci++) {
                final List<Part> pl = list.get(ci).parts;
                Collections.sort(pl, new Comparator<Part>() {
                    @Override public int compare(Part a, Part b) { return a.num - b.num; }
                });
            }
            chapters.put(sid, list);
        }
        mergePackIndex();

        // the counters the subject rows show are the site's own numbers (nav.json); the chapter
        // tree above is only a fallback for a subject the mapping does not count
        for (int i = 0; i < sections.size(); i++) {
            Section s = sections.get(i);
            for (int j = 0; j < s.subjects.size(); j++) {
                Subject su = s.subjects.get(j);
                if (su.parts > 0 && su.chapters > 0) continue;
                List<Chapter> chs2 = chapters.get(su.id);
                if (chs2 == null) continue;
                if (su.chapters <= 0) su.chapters = chs2.size();
                if (su.parts <= 0) {
                    int n = 0;
                    for (int k = 0; k < chs2.size(); k++) n += chs2.get(k).parts.size();
                    su.parts = n;
                }
            }
        }
    }

    private static int toInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { android.util.Log.w("MYE_ERR", "Repo.java:418: " + t);  return def; }
    }

    List<Chapter> chaptersOf(String subjectId) {
        List<Chapter> l = chapters.get(subjectId);
        return l == null ? new ArrayList<Chapter>() : l;
    }

    Section sectionOfSubject(String subjectId) {
        for (int i = 0; i < sections.size(); i++) {
            Section s = sections.get(i);
            for (int j = 0; j < s.subjects.size(); j++) if (s.subjects.get(j).id.equals(subjectId)) return s;
        }
        return null;
    }

    Subject subjectOf(String subjectId) {
        for (int i = 0; i < sections.size(); i++) {
            Section s = sections.get(i);
            for (int j = 0; j < s.subjects.size(); j++) if (s.subjects.get(j).id.equals(subjectId)) return s.subjects.get(j);
        }
        return null;
    }

    Chapter chapterOf(String subjectId, int chapNum) {
        List<Chapter> l = chaptersOf(subjectId);
        for (int i = 0; i < l.size(); i++) if (l.get(i).num == chapNum) return l.get(i);
        return null;
    }

    Part partOf(String subjectId, int chapNum, int partNum) {
        Chapter ch = chapterOf(subjectId, chapNum);
        if (ch == null) return null;
        for (int i = 0; i < ch.parts.size(); i++) if (ch.parts.get(i).num == partNum) return ch.parts.get(i);
        return null;
    }

    /** Practical cards for one part. Call from a background thread. */
    List<Card> cards(String subjectId, String partKey) {
        Map<String, List<Card>> m;
        synchronized (lock) { m = cards.get(subjectId); }
        if (m == null) {
            m = new HashMap<String, List<Card>>();
            try {
                JSONObject root = new JSONObject(asset("cards/" + subjectId + ".json"));
                Iterator<String> it = root.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    JSONObject o = root.optJSONObject(k);
                    JSONArray items = o == null ? null : o.optJSONArray("items");
                    List<Card> list = new ArrayList<Card>();
                    if (items != null) for (int i = 0; i < items.length(); i++) {
                        JSONObject co = items.optJSONObject(i);
                        if (co == null) continue;
                        Card c = new Card();
                        c.id = co.optString("id");
                        c.img = co.optString("img");
                        c.q = co.optString("q");
                        c.a = co.optString("a");
                        c.title = co.optString("title");
                        c.credit = co.optString("credit");
                        c.lic = co.optString("lic");
                        c.src = co.optString("src");
                        list.add(c);
                    }
                    m.put(k, list);
                }
            } catch (Throwable t) {
                Log.w(TAG, "cards " + subjectId + ": " + t);
            }
            synchronized (lock) { cards.put(subjectId, m); }
        }
        List<Card> l = m.get(partKey);
        return l == null ? new ArrayList<Card>() : l;
    }

    /** Every card of a subject (or of one chapter), in curriculum order. Call from a background thread. */
    List<Card> allCards(String subjectId, int chapNum) {
        List<Card> out = new ArrayList<Card>();
        List<Chapter> chs = chaptersOf(subjectId);
        for (int i = 0; i < chs.size(); i++) {
            Chapter ch = chs.get(i);
            if (chapNum > 0 && ch.num != chapNum) continue;
            for (int j = 0; j < ch.parts.size(); j++) out.addAll(cards(subjectId, ch.parts.get(j).key));
        }
        return out;
    }

    /** Subject ids that ship a bundled practical-card file. */
    List<String> cardSubjects() {
        List<String> out = new ArrayList<String>();
        try {
            String[] files = app.getAssets().list("cards");
            if (files != null) for (int i = 0; i < files.length; i++) {
                String f = files[i];
                if (f.endsWith(".json")) out.add(f.substring(0, f.length() - 5));
            }
        } catch (Throwable t) {
            Log.w(TAG, "card list: " + t);
        }
        Collections.sort(out);
        return out;
    }

    /** Text search over parts and their lesson titles. */
    List<Hit> search(String query) {
        List<Hit> out = new ArrayList<Hit>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.length() < 2) return out;
        for (int i = 0; i < sections.size(); i++) {
            Section sec = sections.get(i);
            for (int j = 0; j < sec.subjects.size(); j++) {
                Subject su = sec.subjects.get(j);
                String suText = (su.nameEn + " " + su.nameAr).toLowerCase(Locale.ROOT);
                List<Chapter> chs = chaptersOf(su.id);
                for (int c = 0; c < chs.size(); c++) {
                    Chapter ch = chs.get(c);
                    for (int p = 0; p < ch.parts.size(); p++) {
                        Part part = ch.parts.get(p);
                        String hay = part.search + " " + ch.nameEn.toLowerCase(Locale.ROOT) + " " + suText;
                        if (hay.indexOf(q) < 0) continue;
                        Hit h = new Hit();
                        h.kind = "جزء";
                        h.title = part.nameEn;
                        h.sub = su.nameEn + " · " + ch.nameEn;
                        h.subjectId = su.id;
                        h.chap = ch.num;
                        h.part = part.num;
                        out.add(h);
                        if (out.size() >= 300) return out;
                    }
                }
            }
        }
        return out;
    }
}
