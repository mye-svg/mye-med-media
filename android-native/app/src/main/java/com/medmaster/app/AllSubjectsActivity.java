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

/** كل المواد: every subject of every section in one numbered index. */
public class AllSubjectsActivity extends BaseActivity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_list);
        Ui.header(this, getString(R.string.all_subjects_title), "", true);

        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        final RowAdapter ad = new RowAdapter();
        list.setAdapter(ad);
        final TextView empty = (TextView) findViewById(R.id.empty);
        empty.setText(R.string.loading);

        final Repo repo = Repo.get(this);
        repo.start();
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                List<RowAdapter.Row> rows = new ArrayList<RowAdapter.Row>();
                // a few pre-clinical subjects are listed in two sections (as on the site); the
                // full list shows each subject once
                java.util.HashSet<String> seen = new java.util.HashSet<String>();
                for (int i = 0; i < repo.sections().size(); i++) {
                    Repo.Section sec = repo.sections().get(i);
                    for (int j = 0; j < sec.subjects.size(); j++) {
                        final Repo.Subject su = sec.subjects.get(j);
                        if (su == null || !seen.add(su.id)) continue;
                        rows.add(new RowAdapter.Row(su.nameAr, su.nameEn, S.n(AllSubjectsActivity.this, su.parts) + " " + getString(R.string.badge_part), new Runnable() {
                            @Override public void run() {
                                Intent i2 = new Intent(AllSubjectsActivity.this, ChaptersActivity.class);
                                i2.putExtra("subject", su.id);
                                startActivity(i2);
                            }
                        }));
                    }
                }
                ad.set(rows);
                Ui.header(AllSubjectsActivity.this, getString(R.string.all_subjects_title),
                        S.f(AllSubjectsActivity.this, R.string.all_subjects_sub, rows.size()), true);
                empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
    }
}
