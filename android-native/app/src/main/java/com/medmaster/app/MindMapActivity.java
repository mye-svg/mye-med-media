package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** A mind map built from the bundled index: subject, its chapters, their parts and lesson titles. */
public class MindMapActivity extends BaseActivity {

    public static final String SUBJECT = "subject";

    private LinearLayout host;
    private String subjectId = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        subjectId = getIntent().getStringExtra(SUBJECT) == null ? "" : getIntent().getStringExtra(SUBJECT);
        final Repo repo = Repo.get(this);
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                if (subjectId.length() == 0) pick(repo); else map(repo);
            }
        });
    }

    private void pick(Repo repo) {
        Ui.header(this, S.t(this, "الخريطة الذهنية", "Mind map"), S.t(this, "اختار مادة", "Pick a subject"), true);
        for (int i = 0; i < repo.sections().size(); i++) {
            Repo.Section sec = repo.sections().get(i);
            for (int j = 0; j < sec.subjects.size(); j++) {
                final Repo.Subject su = sec.subjects.get(j);
                TextView t = new TextView(this);
                t.setText((Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn)
                        + "\n" + S.n(this, su.chapters) + " " + S.t(this, "فصل · ", "chapters · ") + S.n(this, su.parts) + " " + S.t(this, "جزء", "parts"));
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
                        Intent i = new Intent(MindMapActivity.this, MindMapActivity.class);
                        i.putExtra(SUBJECT, su.id);
                        startActivity(i);
                    }
                });
                host.addView(t);
            }
        }
    }

    private void map(Repo repo) {
        Repo.Subject su = repo.subjectOf(subjectId);
        String name = su == null ? subjectId : (Lang.isArabic(this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn);
        Ui.header(this, name, S.t(this, "خريطة المادة", "the subject map"), true);

        TextView root = new TextView(this);
        root.setText(name);
        root.setTextSize(20);
        root.setTextColor(Theme.bg(this));
        root.setTypeface(Theme.display(this));
        root.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        root.setBackground(Theme.pill(this, Theme.accent(this)));
        host.addView(root);

        List<Repo.Chapter> chs = repo.chaptersOf(subjectId);
        for (int i = 0; i < chs.size(); i++) {
            final Repo.Chapter ch = chs.get(i);
            final LinearLayout kids = new LinearLayout(this);
            kids.setOrientation(LinearLayout.VERTICAL);
            kids.setPadding(Ui.dp(this, 18), 0, 0, 0);
            kids.setVisibility(View.GONE);

            final TextView head = new TextView(this);
            head.setText("└ " + S.n(this, i + 1) + " · " + ch.nameEn + "  (" + S.n(this, ch.parts.size()) + ")");
            head.setTextSize(15);
            head.setTextColor(Theme.text(this));
            head.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
            head.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 6);
            head.setLayoutParams(lp);
            head.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (kids.getChildCount() == 0) {
                        for (int j = 0; j < ch.parts.size(); j++) {
                            Repo.Part p = ch.parts.get(j);
                            TextView pt = new TextView(MindMapActivity.this);
                            pt.setText("  ├ " + p.nameEn);
                            pt.setTextSize(13);
                            pt.setTextColor(Theme.dim(MindMapActivity.this));
                            pt.setPadding(Ui.dp(MindMapActivity.this, 10), Ui.dp(MindMapActivity.this, 8), Ui.dp(MindMapActivity.this, 10), Ui.dp(MindMapActivity.this, 8));
                            kids.addView(pt);
                            for (int k = 0; k < p.lessonTitles.size() && k < 8; k++) {
                                TextView lt = new TextView(MindMapActivity.this);
                                String[] t = p.lessonTitles.get(k);
                                String title = t.length > 0 && t[0] != null && t[0].length() > 0 ? t[0] : (t.length > 1 ? t[1] : "");
                                lt.setText("  │   · " + title);
                                lt.setTextSize(12);
                                lt.setTextColor(Theme.faint(MindMapActivity.this));
                                lt.setPadding(Ui.dp(MindMapActivity.this, 18), Ui.dp(MindMapActivity.this, 4), Ui.dp(MindMapActivity.this, 4), Ui.dp(MindMapActivity.this, 4));
                                kids.addView(lt);
                            }
                        }
                    }
                    kids.setVisibility(kids.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                }
            });
            host.addView(head);
            host.addView(kids);
        }

        TextView note = new TextView(this);
        note.setText(S.t(this, "دوس على أي فصل يفتح أجزاؤه ودروسه.", "Tap a chapter to open its parts and lessons."));
        note.setTextColor(Theme.faint(this));
        note.setTextSize(11);
        note.setPadding(0, Ui.dp(this, 16), 0, 0);
        host.addView(note);
    }
}
