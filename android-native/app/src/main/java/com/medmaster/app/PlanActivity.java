package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A study plan: pick a subject and how many days you have, and the parts are spread over the days. */
public class PlanActivity extends BaseActivity {

    public static final String SUBJECT = "subject";
    public static final String DAYS = "days";

    private LinearLayout host;
    private String subjectId = "";
    private int days = 0;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        subjectId = getIntent().getStringExtra(SUBJECT) == null ? "" : getIntent().getStringExtra(SUBJECT);
        days = getIntent().getIntExtra(DAYS, 0);
        final Repo repo = Repo.get(this);
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                if (subjectId.length() == 0) pick(repo);
                else if (days == 0) pickDays(repo);
                else plan(repo);
            }
        });
    }

    private void pick(Repo repo) {
        Ui.header(this, S.t(this, "خطة المذاكرة", "Study plan"), S.t(this, "اختار مادة", "Pick a subject"), true);
        for (int i = 0; i < repo.sections().size(); i++) {
            Repo.Section sec = repo.sections().get(i);
            for (int j = 0; j < sec.subjects.size(); j++) {
                final Repo.Subject su = sec.subjects.get(j);
                if (su.parts == 0) continue;
                TextView t = row((Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn)
                        + "\n" + S.n(this, su.parts) + " " + S.t(this, "جزء", "parts"));
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Intent i = new Intent(PlanActivity.this, PlanActivity.class);
                        i.putExtra(SUBJECT, su.id);
                        startActivity(i);
                    }
                });
                host.addView(t);
            }
        }
    }

    private void pickDays(final Repo repo) {
        Repo.Subject su = repo.subjectOf(subjectId);
        String name = su == null ? subjectId : (Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn);
        Ui.header(this, name, S.t(this, "عندك كام يوم؟", "How many days?"), true);
        int[] opts = {7, 14, 21, 30, 45, 60};
        for (int i = 0; i < opts.length; i++) {
            final int d = opts[i];
            TextView t = row(S.n(this, d) + " " + S.t(this, "يوم", "days"));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(PlanActivity.this, PlanActivity.class);
                    i.putExtra(SUBJECT, subjectId);
                    i.putExtra(DAYS, d);
                    startActivity(i);
                }
            });
            host.addView(t);
        }
    }

    private void plan(Repo repo) {
        Repo.Subject su = repo.subjectOf(subjectId);
        String name = su == null ? subjectId : (Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn);
        List<Repo.Part> parts = new ArrayList<Repo.Part>();
        List<Integer> chaps = new ArrayList<Integer>();
        List<Repo.Chapter> chs = repo.chaptersOf(subjectId);
        for (int i = 0; i < chs.size(); i++) {
            for (int j = 0; j < chs.get(i).parts.size(); j++) {
                parts.add(chs.get(i).parts.get(j));
                chaps.add(chs.get(i).num);
            }
        }
        Ui.header(this, name, S.n(this, days) + " " + S.t(this, "يوم · ", "days · ") + S.n(this, parts.size()) + " " + S.t(this, "جزء", "parts"), true);
        if (parts.isEmpty()) {
            host.addView(row(S.t(this, "مفيش أجزاء لهذه المادة.", "This subject has no parts.")));
            return;
        }
        final Set<String> done = done();
        int perDay = (int) Math.ceil(parts.size() / (double) days);
        int idx = 0;
        for (int d = 1; d <= days && idx < parts.size(); d++) {
            TextView head = new TextView(this);
            head.setText(S.t(this, "يوم ", "Day ") + S.n(this, d) + "  ·  " + S.n(this, Math.min(perDay, parts.size() - idx)) + " " + S.t(this, "جزء", "parts"));
            head.setTextColor(Theme.accent(this));
            head.setTextSize(11);
            head.setTypeface(Theme.display(this));
            head.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 4));
            host.addView(head);
            for (int k = 0; k < perDay && idx < parts.size(); k++, idx++) {
                final Repo.Part p = parts.get(idx);
                final int chap = chaps.get(idx);
                boolean isDone = done.contains(p.key);
                TextView t = row((isDone ? "✓ " : "○ ") + p.nameEn);
                t.setTextColor(isDone ? Theme.faint(this) : Theme.text(this));
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Set<String> set = done();
                        if (set.contains(p.key)) set.remove(p.key); else set.add(p.key);
                        save(set);
                        recreate();
                    }
                });
                host.addView(t);
            }
        }
    }

    private Set<String> done() {
        Set<String> set = new HashSet<String>();
        String raw = getSharedPreferences("mye_plan", MODE_PRIVATE).getString("done", "[]");
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) set.add(a.optString(i));
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "PlanActivity.java:138: " + swallowed); }
        return set;
    }

    private void save(Set<String> set) {
        JSONArray a = new JSONArray();
        for (String s : set) a.put(s);
        getSharedPreferences("mye_plan", MODE_PRIVATE).edit().putString("done", a.toString()).apply();
    }

    private TextView row(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(15);
        t.setTextColor(Theme.text(this));
        t.setLineSpacing(0, 1.35f);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        t.setBackground(Theme.card(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        t.setLayoutParams(lp);
        return t;
    }
}
