package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Question bank setup: pick a mode, how many questions, and the subject.
 * Every question comes from the practical cards bundled in assets/cards, so it works offline.
 */
public class BankActivity extends BaseActivity {

    public static final String MODE = "mode"; // cards | quiz | exam

    private LinearLayout host;
    private String mode = "cards";
    private int count = 20;
    private final List<TextView> modeViews = new ArrayList<TextView>();
    private final List<TextView> countViews = new ArrayList<TextView>();
    private Repo repo;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        repo = Repo.get(this);
        String m = getIntent().getStringExtra(MODE);
        if (m != null) mode = m;
        Ui.header(this, S.t(this, "بنك الأسئلة", "Question bank"),
                S.t(this, "أسئلة كروت العملي · أوفلاين", "Practical cards · offline"), true);
        build();
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() { addSubjects(); }
        });
    }

    private void build() {
        host.removeAllViews();

        TextView lead = new TextView(this);
        lead.setText(S.t(this,
                "اختر طريقة المراجعة وعدد الأسئلة والمادة. كل الأسئلة من الكروت اللي جوّه التطبيق، مفيش إنترنت.",
                "Pick how to revise, how many questions, and the subject. Every question comes from the cards inside the app, no internet."));
        lead.setTextColor(Theme.dim(this));
        lead.setTextSize(13);
        lead.setLineSpacing(0, 1.4f);
        host.addView(lead);

        head(S.t(this, "الطريقة", "Mode"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        modeViews.clear();
        addChip(row, S.t(this, "بطاقات", "Cards"), "cards");
        addChip(row, S.t(this, "كويز", "Quiz"), "quiz");
        addChip(row, S.t(this, "امتحان", "Exam"), "exam");
        host.addView(row);

        head(S.t(this, "عدد الأسئلة", "Questions"));
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        countViews.clear();
        int[] counts = {10, 20, 30, 50};
        for (int i = 0; i < counts.length; i++) {
            final int n = counts[i];
            TextView t = chipView(String.format(Locale.US, "%d", n));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { count = n; paintCounts(); }
            });
            row2.addView(t);
            countViews.add(t);
        }
        host.addView(row2);
        paintCounts();

        head(S.t(this, "المادة", "Subject"));
        TextView note = new TextView(this);
        note.setText(S.t(this, "بيتجهّز…", "Loading…"));
        note.setTextColor(Theme.faint(this));
        note.setTextSize(12);
        note.setId(1001);
        host.addView(note);
        paintModes();
    }

    private void paintModes() {
        for (int i = 0; i < modeViews.size(); i++) {
            TextView t = modeViews.get(i);
            boolean on = t.getTag().equals(mode);
            t.setTextColor(on ? Theme.bg(this) : Theme.text(this));
            t.setBackground(Theme.pill(this, on ? Theme.accent(this) : Theme.surface2(this)));
        }
    }

    private void paintCounts() {
        for (int i = 0; i < countViews.size(); i++) {
            TextView t = countViews.get(i);
            boolean on = t.getText().toString().equals(String.valueOf(count));
            t.setTextColor(on ? Theme.bg(this) : Theme.text(this));
            t.setBackground(Theme.pill(this, on ? Theme.accent(this) : Theme.surface2(this)));
        }
    }

    private void head(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextColor(Theme.accent(this));
        h.setTextSize(11);
        h.setTypeface(Theme.display(this));
        h.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 8));
        host.addView(h);
    }

    private TextView chipView(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13);
        t.setTypeface(Theme.body(this));
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 9), Ui.dp(this, 16), Ui.dp(this, 9));
        t.setTextColor(Theme.text(this));
        t.setBackground(Theme.pill(this, Theme.surface2(this)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(this, 8));
        t.setLayoutParams(lp);
        return t;
    }

    private void addChip(LinearLayout row, String label, final String value) {
        TextView t = chipView(label);
        t.setTag(value);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { mode = value; paintModes(); }
        });
        row.addView(t);
        modeViews.add(t);
    }

    private void addSubjects() {
        LinearLayout hostRef = host;
        // drop the loading note
        View n = hostRef.findViewById(1001);
        if (n != null) hostRef.removeView(n);

        List<String> ids = repo.cardSubjects();
        TextView all = subjectRow(S.t(this, "كل المواد", "All subjects"), S.n(this, ids.size()) + " " + S.t(this, "مادة", "subjects"), "");
        host.addView(all);
        for (int i = 0; i < ids.size(); i++) {
            final String id = ids.get(i);
            Repo.Subject su = repo.subjectOf(id);
            String name = su == null ? id : (Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn);
            int parts = 0;
            List<Repo.Chapter> chs = repo.chaptersOf(id);
            for (int j = 0; j < chs.size(); j++) parts += chs.get(j).parts.size();
            host.addView(subjectRow(name, S.n(this, parts) + " " + S.t(this, "جزء", "parts"), id));
        }
    }

    private TextView subjectRow(String name, String sub, final String id) {
        TextView t = new TextView(this);
        t.setText(name + "\n" + sub);
        t.setTextSize(16);
        t.setTextColor(Theme.text(this));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setLineSpacing(0, 1.3f);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        t.setBackground(Theme.card(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { start(id); }
        });
        return t;
    }

    private void start(String subjectId) {
        Intent i = new Intent(this, QuizActivity.class);
        i.putExtra(QuizActivity.SUBJECT, subjectId);
        i.putExtra(QuizActivity.MODE, mode);
        i.putExtra(QuizActivity.COUNT, count);
        Repo.Subject su = subjectId.length() == 0 ? null : repo.subjectOf(subjectId);
        i.putExtra(QuizActivity.NAME, su == null
                ? S.t(this, "كل المواد", "All subjects")
                : (Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn));
        startActivity(i);
    }
}
