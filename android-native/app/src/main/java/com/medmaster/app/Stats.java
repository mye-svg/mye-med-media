package com.medmaster.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The numbers the home screen shows: quizzes taken, answers right, minutes of study, the day streak
 * and the level. Every one of them is counted from something the reader actually did on this phone -
 * nothing here is a placeholder, and nothing is guessed.
 */
final class Stats {

    private static final String PREFS = "mye_stats";
    private static final String K_QUIZ = "quizzes";
    private static final String K_RIGHT = "right";
    private static final String K_FOCUS = "focusMin";
    private static final String K_DAY = "lastDay";
    private static final String K_STREAK = "streak";
    private static final String K_XP = "xp";

    private Stats() { }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String today() { return day(new Date()); }

    private static String day(Date d) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d);
    }

    /** keeps the streak honest: a day with no app use breaks it, the next day starts it again */
    static void touch(Context c) {
        try {
            SharedPreferences p = sp(c);
            String now = day(new Date());
            String last = p.getString(K_DAY, "");
            if (now.equals(last)) return;
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_YEAR, -1);
            int streak = p.getInt(K_STREAK, 0);
            streak = day(cal.getTime()).equals(last) ? streak + 1 : 1;
            p.edit().putString(K_DAY, now).putInt(K_STREAK, streak).apply();
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Stats.touch: " + t);
        }
    }

    static void quiz(Context c, int right, int total) {
        try {
            SharedPreferences p = sp(c);
            p.edit().putInt(K_QUIZ, p.getInt(K_QUIZ, 0) + 1)
                    .putInt(K_RIGHT, p.getInt(K_RIGHT, 0) + right)
                    .putInt(K_XP, p.getInt(K_XP, 0) + 10 + right * 2)
                    .apply();
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Stats.quiz: " + t);
        }
    }

    static void focus(Context c, int minutes) {
        try {
            SharedPreferences p = sp(c);
            p.edit().putInt(K_FOCUS, p.getInt(K_FOCUS, 0) + minutes)
                    .putInt(K_XP, p.getInt(K_XP, 0) + minutes)
                    .apply();
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "Stats.focus: " + t);
        }
    }

    static int quizzes(Context c) { return sp(c).getInt(K_QUIZ, 0); }
    static int right(Context c) { return sp(c).getInt(K_RIGHT, 0); }
    static int focusMinutes(Context c) { return sp(c).getInt(K_FOCUS, 0); }
    static int streak(Context c) { return sp(c).getInt(K_STREAK, 0); }
    static int xp(Context c) { return sp(c).getInt(K_XP, 0); }
    static int level(Context c) { return 1 + xp(c) / 50; }
    static int xpToNext(Context c) { return 50 - (xp(c) % 50); }

    static void clear(Context c) {
        sp(c).edit().clear().apply();
    }

    /** one badge: what it takes, and where the reader is against it */
    static final class Badge {
        String id, titleAr, titleEn, subAr, subEn;
        int have, need;

        Badge(String id, String ar, String en, int have, int need) {
            this.id = id;
            this.titleAr = ar;
            this.titleEn = en;
            this.have = have;
            this.need = need;
        }

        boolean earned() { return have >= need; }
    }

    /** the seven badges, each tied to a number the app actually counts */
    static List<Badge> badges(Context c) {
        List<Badge> out = new ArrayList<Badge>();
        out.add(new Badge("q1", "أول كويز", "First quiz", quizzes(c), 1));
        out.add(new Badge("q10", "10 كويزات", "10 quizzes", quizzes(c), 10));
        out.add(new Badge("r100", "100 سؤال صح", "100 answers right", right(c), 100));
        out.add(new Badge("r1000", "1000 سؤال صح", "1000 answers right", right(c), 1000));
        out.add(new Badge("f100", "100 دقيقة تركيز", "100 minutes of study", focusMinutes(c), 100));
        out.add(new Badge("s30", "30 يوم متتابع", "30 days in a row", streak(c), 30));
        out.add(new Badge("l5", "المستوى 5", "Level 5", level(c), 5));
        return out;
    }

    static int earned(Context c) {
        int n = 0;
        List<Badge> all = badges(c);
        for (int i = 0; i < all.size(); i++) if (all.get(i).earned()) n++;
        return n;
    }
}
