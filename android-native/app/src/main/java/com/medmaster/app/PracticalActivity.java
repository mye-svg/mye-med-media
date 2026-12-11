package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * العملي: the practical cards (case questions, answers and images) of every part, with a search box
 * and section filters. Answers stay hidden until a card is tapped, same as the rest of the app.
 */
public class PracticalActivity extends BaseActivity {

    private final List<Repo.Card> cards = new ArrayList<Repo.Card>();
    private final List<String[]> flat = new ArrayList<String[]>();   // label, subject, partKey
    private CardAdapter adapter;
    private TextView state, empty;
    private EditText query;
    private String section = "all";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme.apply(this);
        setContentView(R.layout.activity_practical);
        Ui.header(this, getString(R.string.practical_title), getString(R.string.practical_sub), true);

        state = (TextView) findViewById(R.id.pstate);
        empty = (TextView) findViewById(R.id.empty);
        query = (EditText) findViewById(R.id.pq);
        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CardAdapter();
        list.setAdapter(adapter);

        final Repo repo = Repo.get(this);
        repo.start();
        state.setText(R.string.loading);

        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b2, int c) { }
            @Override public void afterTextChanged(Editable s) { filter(s.toString()); }
        });

        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() { buildChips(repo); load(repo); }
        });
    }

    private void buildChips(final Repo repo) {
        LinearLayout host = (LinearLayout) findViewById(R.id.pf);
        host.removeAllViews();
        chip(host, getString(R.string.filter_all), "all");
        for (int i = 0; i < repo.sections().size(); i++) {
            final Repo.Section s = repo.sections().get(i);
            if ("path".equals(s.id)) continue;
            chip(host, s.nameAr, s.id);
        }
    }

    private void chip(LinearLayout host, String label, final String key) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        boolean on = key.equals(section);
        t.setTextColor(on ? Theme.bg(this) : Theme.dim(this));
        t.setBackground(Theme.pill(this, on ? Theme.accent(this) : Theme.surface2(this)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(this, 8));
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                section = key;
                Repo r = Repo.get(PracticalActivity.this);
                buildChips(r);
                load(r);
            }
        });
        host.addView(t);
    }

    /** every part's cards for the chosen section, read off the main thread */
    private void load(final Repo repo) {
        state.setText(R.string.loading);
        cards.clear();
        adapter.set(new ArrayList<Repo.Card>());
        empty.setVisibility(View.GONE);
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Repo.Card> found = new ArrayList<Repo.Card>();
                List<Repo.Section> secs = repo.sections();
                for (int i = 0; i < secs.size(); i++) {
                    Repo.Section s = secs.get(i);
                    if (!"all".equals(section) && !s.id.equals(section)) continue;
                    for (int j = 0; j < s.subjects.size(); j++) {
                        Repo.Subject su = s.subjects.get(j);
                        List<Repo.Chapter> chs = repo.chaptersOf(su.id);
                        for (int k = 0; k < chs.size(); k++) {
                            Repo.Chapter ch = chs.get(k);
                            for (int m = 0; m < ch.parts.size(); m++) {
                                Repo.Part p = ch.parts.get(m);
                                List<Repo.Card> got = repo.cards(su.id, p.key);
                                for (int n = 0; n < got.size(); n++) {
                                    Repo.Card c = got.get(n);
                                    if (c.title == null) c.title = su.nameAr + " · " + p.nameEn;
                                    found.add(c);
                                }
                            }
                        }
                    }
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        cards.clear();
                        cards.addAll(found);
                        state.setText(S.f(PracticalActivity.this, R.string.practical_count, found.size()));
                        filter(query.getText().toString());
                    }
                });
            }
        }).start();
    }

    private void filter(String q) {
        String s = q == null ? "" : q.trim().toLowerCase();
        List<Repo.Card> out = new ArrayList<Repo.Card>();
        for (int i = 0; i < cards.size(); i++) {
            Repo.Card c = cards.get(i);
            if (s.isEmpty()
                    || (c.q != null && c.q.toLowerCase().contains(s))
                    || (c.a != null && c.a.toLowerCase().contains(s))
                    || (c.title != null && c.title.toLowerCase().contains(s))) {
                out.add(c);
            }
        }
        adapter.set(out);
        empty.setText(R.string.empty);
        empty.setVisibility(out.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
