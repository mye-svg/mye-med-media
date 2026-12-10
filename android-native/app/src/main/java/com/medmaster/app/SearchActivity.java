package com.medmaster.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Native search over parts and lesson titles, all from the bundled index. */
public class SearchActivity extends BaseActivity {

    private Repo repo;
    private RowAdapter ad;
    private TextView empty;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_search);
        Ui.header(this, getString(R.string.search_title), getString(R.string.search_sub), true);
        Ui.bottomNav(this, "search");
        repo = Repo.get(this);
        final EditText q = (EditText) findViewById(R.id.q);
        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        ad = new RowAdapter();
        list.setAdapter(ad);
        empty = (TextView) findViewById(R.id.empty);
        empty.setVisibility(View.GONE);

        String pre = getIntent().getStringExtra("q");
        if (pre != null && pre.length() > 0) q.setText(pre);

        q.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { run(s.toString()); }
        });

        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() { run(q.getText().toString()); }
        });
    }

    private void run(String query) {
        final List<Repo.Hit> hits = repo.search(query);
        List<RowAdapter.Row> rows = new ArrayList<RowAdapter.Row>();
        for (int i = 0; i < hits.size(); i++) {
            final Repo.Hit h = hits.get(i);
            rows.add(new RowAdapter.Row(h.title, h.sub, getString(R.string.badge_part), new Runnable() {
                @Override public void run() {
                    Intent i2 = new Intent(SearchActivity.this, PartActivity.class);
                    i2.putExtra("subject", h.subjectId);
                    i2.putExtra("chap", h.chap);
                    i2.putExtra("part", h.part);
                    startActivity(i2);
                }
            }));
        }
        ad.set(rows);
        empty.setVisibility(rows.isEmpty() && query.trim().length() > 1 ? View.VISIBLE : View.GONE);
    }
}
