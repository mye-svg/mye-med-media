package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The anatomy atlas: every anatomy picture in the app, by chapter, opened in a zoomable viewer. */
public class AnatomyActivity extends BaseActivity {

    public static final String SUBJECT = "subject";
    public static final String CHAP = "chap";

    private LinearLayout host;
    private String subjectId = "";
    private int chapNum;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        subjectId = getIntent().getStringExtra(SUBJECT) == null ? "" : getIntent().getStringExtra(SUBJECT);
        chapNum = getIntent().getIntExtra(CHAP, 0);
        final Repo repo = Repo.get(this);
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                if (subjectId.length() == 0) subjects(repo);
                else if (chapNum == 0) chapters(repo);
                else gallery(repo);
            }
        });
    }

    private void subjects(Repo repo) {
        Ui.header(this, S.t(this, "مستكشف التشريح", "Anatomy explorer"), S.t(this, "اختار المادة", "Pick a subject"), true);
        String[] wanted = {"anat", "hist", "embryo", "bio", "phys", "path"};
        for (int w = 0; w < wanted.length; w++) {
            final Repo.Subject su = repo.subjectOf(wanted[w]);
            if (su == null) continue;
            TextView t = row((Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn)
                    + "\n" + S.n(this, su.chapters) + " " + S.t(this, "فصل", "chapters"));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(AnatomyActivity.this, AnatomyActivity.class);
                    i.putExtra(SUBJECT, su.id);
                    startActivity(i);
                }
            });
            host.addView(t);
        }
    }

    private void chapters(Repo repo) {
        Repo.Subject su = repo.subjectOf(subjectId);
        String name = su == null ? subjectId : (Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn);
        Ui.header(this, name, S.t(this, "اختار الفصل", "Pick a chapter"), true);
        List<Repo.Chapter> chs = repo.chaptersOf(subjectId);
        for (int i = 0; i < chs.size(); i++) {
            final Repo.Chapter ch = chs.get(i);
            TextView t = row(ch.nameEn + "\n" + S.n(this, ch.parts.size()) + " " + S.t(this, "جزء", "parts"));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(AnatomyActivity.this, AnatomyActivity.class);
                    i.putExtra(SUBJECT, subjectId);
                    i.putExtra(CHAP, ch.num);
                    startActivity(i);
                }
            });
            host.addView(t);
        }
    }

    private void gallery(Repo repo) {
        Repo.Chapter ch = repo.chapterOf(subjectId, chapNum);
        Ui.header(this, ch == null ? subjectId : ch.nameEn, S.t(this, "دوس على أي صورة تكبّرها", "Tap a picture to zoom"), true);
        List<Repo.Card> cards = repo.allCards(subjectId, chapNum);
        List<Repo.Card> withImg = new ArrayList<Repo.Card>();
        for (int i = 0; i < cards.size(); i++) {
            Repo.Card c = cards.get(i);
            if (c.img != null && c.img.length() > 0) withImg.add(c);
        }
        if (withImg.isEmpty()) {
            host.addView(row(S.t(this, "مفيش صور في الفصل ده.", "No pictures in this chapter.")));
            return;
        }
        LinearLayout row = null;
        int size = Ui.dp(this, 108);
        for (int i = 0; i < withImg.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = Ui.dp(this, 8);
                row.setLayoutParams(rlp);
                host.addView(row);
            }
            final Repo.Card c = withImg.get(i);
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginEnd(Ui.dp(this, 8));
            iv.setLayoutParams(lp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Theme.surface2(this));
            Images.load(this, iv, c.img);
            iv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(AnatomyActivity.this, AnatomyViewActivity.class);
                    i.putExtra(AnatomyViewActivity.IMG, c.img);
                    i.putExtra(AnatomyViewActivity.Q, c.q);
                    i.putExtra(AnatomyViewActivity.A, c.a);
                    startActivity(i);
                }
            });
            if (row != null) row.addView(iv);
        }
    }

    private TextView row(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(15);
        t.setTextColor(Theme.text(this));
        t.setLineSpacing(0, 1.35f);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        t.setBackground(Theme.card(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        return t;
    }
}
