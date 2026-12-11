package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Subjects of one section. */
public class SubjectsActivity extends BaseActivity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_list);
        String sectionId = getIntent().getStringExtra("section");
        Repo repo = Repo.get(this);
        Repo.Section sec = null;
        for (int i = 0; i < repo.sections().size(); i++) {
            if (repo.sections().get(i).id.equals(sectionId)) sec = repo.sections().get(i);
        }
        Ui.header(this, sec == null ? getString(R.string.nav_subjects) : sec.nameAr,
                sec == null ? "" : sec.nameEn, true);

        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        RowAdapter ad = new RowAdapter();
        list.setAdapter(ad);
        TextView empty = (TextView) findViewById(R.id.empty);
        empty.setVisibility(View.GONE);

        if (sec == null) {
            empty.setText(R.string.section_missing);
            empty.setVisibility(View.VISIBLE);
            return;
        }
        List<RowAdapter.Row> rows = new ArrayList<RowAdapter.Row>();
        for (int i = 0; i < sec.subjects.size(); i++) {
            final Repo.Subject su = sec.subjects.get(i);
            rows.add(new RowAdapter.Row(su.nameAr, su.nameEn,
                    S.n(this, su.parts) + " " + getString(R.string.badge_part), new Runnable() {
                @Override public void run() {
                    Intent i2 = new Intent(SubjectsActivity.this, ChaptersActivity.class);
                    i2.putExtra("subject", su.id);
                    startActivity(i2);
                }
            }));
        }
        ad.set(rows);
        if (rows.isEmpty()) {
            empty.setText(R.string.no_subjects);
            empty.setVisibility(View.VISIBLE);
        }
    }
}
