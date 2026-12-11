package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The PDF library: the same 1,700 organised parts as the site, opened in the native reader. */
public class LibraryActivity extends BaseActivity {

    public static final String SUBJECT = "subject";

    private LinearLayout host;
    private String subjectId = "";
    private Repo repo;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        subjectId = getIntent().getStringExtra(SUBJECT) == null ? "" : getIntent().getStringExtra(SUBJECT);
        repo = Repo.get(this);
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                if (subjectId.length() == 0) subjects(); else parts();
            }
        });
    }

    private void subjects() {
        Ui.header(this, S.t(this, "المكتبة", "Library"), S.t(this, "كتب PDF منظمة بالجزء", "PDFs organised by part"), true);
        for (int i = 0; i < repo.sections().size(); i++) {
            Repo.Section sec = repo.sections().get(i);
            for (int j = 0; j < sec.subjects.size(); j++) {
                final Repo.Subject su = sec.subjects.get(j);
                int withPdf = count(su.id);
                if (withPdf == 0) continue;
                TextView t = new TextView(this);
                t.setText((Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn)
                        + "\n" + S.n(this, withPdf) + " " + S.t(this, "جزء متاح", "parts available"));
                t.setTextSize(15);
                t.setTextColor(Theme.text(this));
                t.setLineSpacing(0, 1.35f);
                t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
                t.setBackground(Theme.card(this));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = Ui.dp(this, 8);
                t.setLayoutParams(lp);
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Intent i = new Intent(LibraryActivity.this, LibraryActivity.class);
                        i.putExtra(SUBJECT, su.id);
                        startActivity(i);
                    }
                });
                host.addView(t);
            }
        }
    }

    private int count(String id) {
        int n = 0;
        List<Repo.Chapter> chs = repo.chaptersOf(id);
        for (int i = 0; i < chs.size(); i++) {
            for (int j = 0; j < chs.get(i).parts.size(); j++) {
                if (repo.libraryPdf(chs.get(i).parts.get(j).key) != null) n++;
            }
        }
        return n;
    }

    private void parts() {
        Repo.Subject su = repo.subjectOf(subjectId);
        String name = su == null ? subjectId : (Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn);
        Ui.header(this, name, S.t(this, "اختار الجزء", "Pick a part"), true);
        List<Repo.Chapter> chs = repo.chaptersOf(subjectId);
        for (int i = 0; i < chs.size(); i++) {
            final Repo.Chapter ch = chs.get(i);
            final List<Repo.Part> withPdf = new ArrayList<Repo.Part>();
            for (int j = 0; j < ch.parts.size(); j++) {
                if (repo.libraryPdf(ch.parts.get(j).key) != null) withPdf.add(ch.parts.get(j));
            }
            if (withPdf.isEmpty()) continue;
            TextView h = new TextView(this);
            h.setText((i + 1) + " · " + ch.nameEn);
            h.setTextColor(Theme.accent(this));
            h.setTextSize(11);
            h.setTypeface(Theme.display(this));
            h.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 4));
            host.addView(h);
            for (int j = 0; j < withPdf.size(); j++) {
                final Repo.Part p = withPdf.get(j);
                TextView t = new TextView(this);
                t.setText(p.nameEn);
                t.setTextSize(15);
                t.setTextColor(Theme.text(this));
                t.setGravity(Gravity.CENTER_VERTICAL);
                t.setLineSpacing(0, 1.3f);
                t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
                t.setBackground(Theme.card(this));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = Ui.dp(this, 6);
                t.setLayoutParams(lp);
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Intent i = new Intent(LibraryActivity.this, PdfActivity.class);
                        i.putExtra("subject", subjectId);
                        i.putExtra("chap", ch.num);
                        i.putExtra("part", p.num);
                        startActivity(i);
                    }
                });
                host.addView(t);
            }
        }
    }
}
