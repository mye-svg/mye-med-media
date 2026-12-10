package com.medmaster.app;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Quran text, tafsir, reciters and the hadith books, all bundled in assets/ and read offline. */
final class QuranRepo {

    private static final String TAG = "MYE_QURAN";
    private static QuranRepo inst;

    static final class Surah {
        int n;
        String ar, en, tr, type;
        final List<String> ayahs = new ArrayList<String>();
        final List<String> tafsir = new ArrayList<String>();
    }

    static final class Reciter {
        String id, name, rewaya, server;
    }

    static final class Hadith {
        int n, chapter;
        String ar, en;
    }

    static final class Book {
        String slug, title, author;
        final List<int[]> none = new ArrayList<int[]>();
        final List<String[]> chapters = new ArrayList<String[]>(); // id, ar, en
        final List<Hadith> hadiths = new ArrayList<Hadith>();
    }

    private final Context app;
    private List<Surah> surahs;
    private List<Reciter> reciters;
    private final List<Book> books = new ArrayList<Book>();

    private QuranRepo(Context c) { app = c.getApplicationContext(); }

    static synchronized QuranRepo get(Context c) {
        if (inst == null) inst = new QuranRepo(c);
        return inst;
    }

    private String asset(String path) throws Exception {
        InputStream in = app.getAssets().open(path);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
        in.close();
        return out.toString("UTF-8");
    }

    synchronized List<Surah> surahs() {
        if (surahs != null) return surahs;
        List<Surah> out = new ArrayList<Surah>();
        try {
            JSONObject root = new JSONObject(asset("quran/text.json"));
            JSONArray arr = root.getJSONArray("surahs");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Surah s = new Surah();
                s.n = o.optInt("n", i + 1);
                s.ar = o.optString("ar");
                s.en = o.optString("en");
                s.tr = o.optString("tr");
                s.type = o.optString("type");
                JSONArray a = o.optJSONArray("ayahs");
                for (int j = 0; a != null && j < a.length(); j++) s.ayahs.add(a.optString(j));
                out.add(s);
            }
        } catch (Throwable t) {
            Log.w(TAG, "surahs: " + t);
        }
        surahs = out;
        return out;
    }

    synchronized List<String> tafsir(int surah) {
        List<Surah> list = surahs();
        if (surah < 1 || surah > list.size()) return new ArrayList<String>();
        Surah s = list.get(surah - 1);
        if (!s.tafsir.isEmpty()) return s.tafsir;
        try {
            JSONObject root = new JSONObject(asset("quran/tafsir.json"));
            JSONArray arr = root.getJSONArray("surahs");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (o.optInt("n") != surah) continue;
                JSONArray a = o.optJSONArray("ayahs");
                for (int j = 0; a != null && j < a.length(); j++) s.tafsir.add(a.optString(j));
                break;
            }
        } catch (Throwable t) {
            Log.w(TAG, "tafsir: " + t);
        }
        return s.tafsir;
    }

    synchronized List<Reciter> reciters() {
        if (reciters != null) return reciters;
        List<Reciter> out = new ArrayList<Reciter>();
        try {
            JSONObject root = new JSONObject(asset("quran/reciters.json"));
            JSONArray arr = root.getJSONArray("reciters");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Reciter r = new Reciter();
                r.id = o.optString("id");
                r.name = o.optString("name");
                r.rewaya = o.optString("rewaya");
                r.server = o.optString("server");
                out.add(r);
            }
        } catch (Throwable t) {
            Log.w(TAG, "reciters: " + t);
        }
        reciters = out;
        return out;
    }

    /** the stream url of one surah for one reciter: the server plus a three digit number */
    static String url(Reciter r, int surah) {
        String s = r.server == null ? "" : r.server;
        if (!s.endsWith("/")) s = s + "/";
        return s + String.format(java.util.Locale.US, "%03d", surah) + ".mp3";
    }

    synchronized Book book(String slug) {
        for (int i = 0; i < books.size(); i++) if (books.get(i).slug.equals(slug)) return books.get(i);
        Book b = new Book();
        b.slug = slug;
        try {
            JSONObject root = new JSONObject(asset("hadith/" + slug + ".json"));
            b.title = root.optString("title");
            b.author = root.optString("author");
            JSONArray ch = root.optJSONArray("chapters");
            for (int i = 0; ch != null && i < ch.length(); i++) {
                JSONObject o = ch.getJSONObject(i);
                b.chapters.add(new String[]{o.optString("id"), o.optString("ar"), o.optString("en")});
            }
            JSONArray hs = root.optJSONArray("hadiths");
            for (int i = 0; hs != null && i < hs.length(); i++) {
                JSONObject o = hs.getJSONObject(i);
                Hadith h = new Hadith();
                h.n = o.optInt("n");
                h.chapter = o.optInt("ch");
                h.ar = o.optString("ar");
                h.en = o.optString("en");
                b.hadiths.add(h);
            }
        } catch (Throwable t) {
            Log.w(TAG, "book " + slug + ": " + t);
        }
        books.add(b);
        return b;
    }

    static final String[] BOOKS = {"riyad", "nawawi40"};
}
