package com.medmaster.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Chapters of one subject. */
public class ChaptersActivity extends BaseActivity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_list);
        final String subjectId = getIntent().getStringExtra("subject");
        final Repo repo = Repo.get(this);
        Repo.Subject su = repo.subjectOf(subjectId);
        Ui.header(this, su == null ? getString(R.string.chapters_title) : su.nameAr, su == null ? "" : su.nameEn, true);

        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        RowAdapter ad = new RowAdapter();
        list.setAdapter(ad);
        final TextView empty = (TextView) findViewById(R.id.empty);
        empty.setText(R.string.loading);

        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                List<Repo.Chapter> chs = repo.chaptersOf(subjectId);
                List<RowAdapter.Row> rows = new ArrayList<RowAdapter.Row>();
                for (int i = 0; i < chs.size(); i++) {
                    final Repo.Chapter ch = chs.get(i);
                    rows.add(new RowAdapter.Row(ch.nameEn, getString(R.string.chapter_n, S.n(ChaptersActivity.this, ch.num)), S.n(ChaptersActivity.this, ch.parts.size()) + " " + getString(R.string.badge_part), new Runnable() {
                        @Override public void run() {
                            Intent i2 = new Intent(ChaptersActivity.this, PartsActivity.class);
                            i2.putExtra("subject", subjectId);
                            i2.putExtra("chap", ch.num);
                            startActivity(i2);
                        }
                    }));
                }
                ad.set(rows);
                empty.setText(R.string.no_chapters);
                empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
    }
}
