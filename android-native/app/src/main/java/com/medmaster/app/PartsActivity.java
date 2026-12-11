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

/** Parts of one chapter. */
public class PartsActivity extends BaseActivity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_list);
        final String subjectId = getIntent().getStringExtra("subject");
        final int chapNum = getIntent().getIntExtra("chap", 1);
        final Repo repo = Repo.get(this);
        Repo.Subject su = repo.subjectOf(subjectId);
        Ui.header(this, getString(R.string.parts_title), su == null ? "" : su.nameEn, true);

        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        RowAdapter ad = new RowAdapter();
        list.setAdapter(ad);
        final TextView empty = (TextView) findViewById(R.id.empty);
        empty.setText(R.string.loading);

        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                Repo.Chapter ch = repo.chapterOf(subjectId, chapNum);
                List<RowAdapter.Row> rows = new ArrayList<RowAdapter.Row>();
                if (ch != null) for (int i = 0; i < ch.parts.size(); i++) {
                    final Repo.Part p = ch.parts.get(i);
                    rows.add(new RowAdapter.Row(p.nameEn, getString(R.string.part_n, S.n(PartsActivity.this, p.num)), S.n(PartsActivity.this, p.lessons) + " " + getString(R.string.badge_lesson), new Runnable() {
                        @Override public void run() {
                            Intent i2 = new Intent(PartsActivity.this, PartActivity.class);
                            i2.putExtra("subject", subjectId);
                            i2.putExtra("chap", chapNum);
                            i2.putExtra("part", p.num);
                            startActivity(i2);
                        }
                    }));
                }
                ad.set(rows);
                empty.setText(R.string.no_parts);
                empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
    }
}
