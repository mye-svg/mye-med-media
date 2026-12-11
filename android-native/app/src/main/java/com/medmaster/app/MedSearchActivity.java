package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Search inside every practical card: the question and the answer, across all 94 subjects. */
public class MedSearchActivity extends BaseActivity {

    private static final class Hit {
        Repo.Card card;
        String subject, partKey;
        int chap, part;
        String subjectName;
    }

    private static List<Hit> index;

    private LinearLayout host;
    private LinearLayout results;
    private TextView status;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "البحث الطبي", "Medical search"), S.t(this, "٣٦ ألف سؤال وجواب", "36k questions and answers"), true);

        final EditText box = new EditText(this);
        box.setHint(S.t(this, "اكتب أي كلمة: clavicle، asthma، Glasgow…", "Type anything: clavicle, asthma, Glasgow…"));
        box.setTextSize(15);
        box.setSingleLine(true);
        box.setTextColor(Theme.text(this));
        box.setHintTextColor(Theme.faint(this));
        box.setBackgroundColor(Theme.surface(this));
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        host.addView(box);

        status = new TextView(this);
        status.setTextColor(Theme.faint(this));
        status.setTextSize(12);
        status.setPadding(0, Ui.dp(this, 12), 0, 0);
        status.setText(S.t(this, "بنجهّز الفهرس…", "Building the index…"));
        host.addView(status);

        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        host.addView(results);

        final Repo repo = Repo.get(this);
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                if (index != null) {
                    status.setText(S.n(MedSearchActivity.this, index.size()) + " " + S.t(MedSearchActivity.this, "سؤال في الفهرس", "questions indexed"));
                    return;
                }
                new Thread(new Runnable() {
                    @Override public void run() {
                        final List<Hit> built = new ArrayList<Hit>();
                        List<String> ids = repo.cardSubjects();
                        for (int i = 0; i < ids.size(); i++) {
                            String sid = ids.get(i);
                            Repo.Subject su = repo.subjectOf(sid);
                            String name = su == null ? sid : (su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn);
                            List<Repo.Chapter> chs = repo.chaptersOf(sid);
                            for (int c = 0; c < chs.size(); c++) {
                                Repo.Chapter ch = chs.get(c);
                                for (int p = 0; p < ch.parts.size(); p++) {
                                    Repo.Part part = ch.parts.get(p);
                                    List<Repo.Card> cards = repo.cards(sid, part.key);
                                    for (int k = 0; k < cards.size(); k++) {
                                        Hit h = new Hit();
                                        h.card = cards.get(k);
                                        h.subject = sid;
                                        h.subjectName = name;
                                        h.partKey = part.key;
                                        h.chap = ch.num;
                                        h.part = part.num;
                                        built.add(h);
                                    }
                                }
                            }
                        }
                        index = built;
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                status.setText(S.n(MedSearchActivity.this, built.size()) + " " + S.t(MedSearchActivity.this, "سؤال في الفهرس", "questions indexed"));
                            }
                        });
                    }
                }, "mye-idx").start();
            }
        });

        box.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable s) { search(s == null ? "" : s.toString()); }
        });
    }

    private void search(String q) {
        results.removeAllViews();
        String needle = q.trim().toLowerCase(Locale.ROOT);
        if (needle.length() < 2 || index == null) return;
        int shown = 0;
        for (int i = 0; i < index.size() && shown < 40; i++) {
            final Hit h = index.get(i);
            String hay = ((h.card.q == null ? "" : h.card.q) + " " + (h.card.a == null ? "" : h.card.a)
                    + " " + (h.card.title == null ? "" : h.card.title)).toLowerCase(Locale.ROOT);
            if (!hay.contains(needle)) continue;
            TextView t = new TextView(this);
            t.setText((h.card.q == null ? "" : h.card.q) + "\n" + h.subjectName + " · " + S.t(this, "جزء ", "part ") + h.part);
            t.setTextSize(14);
            t.setTextColor(Theme.text(this));
            t.setLineSpacing(0, 1.4f);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(MedSearchActivity.this, PartActivity.class);
                    i.putExtra("subject", h.subject);
                    i.putExtra("chap", h.chap);
                    i.putExtra("part", h.part);
                    startActivity(i);
                }
            });
            results.addView(t);
            shown++;
        }
        if (shown == 0) {
            TextView t = new TextView(this);
            t.setText(S.t(this, "مفيش نتائج.", "Nothing found."));
            t.setTextColor(Theme.faint(this));
            t.setTextSize(13);
            t.setPadding(0, Ui.dp(this, 14), 0, 0);
            results.addView(t);
        }
    }
}
