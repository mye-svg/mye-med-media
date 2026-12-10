package com.medmaster.app;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** One part: its practical cards, from assets/cards/<subject>.json. */
public class PartActivity extends Activity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_part);
        final String subjectId = getIntent().getStringExtra("subject");
        final int chapNum = getIntent().getIntExtra("chap", 1);
        final int partNum = getIntent().getIntExtra("part", 1);
        TextView bLessons = (TextView) findViewById(R.id.b_lessons);
        TextView bPdf = (TextView) findViewById(R.id.b_pdf);
        TextView bAudio = (TextView) findViewById(R.id.b_audio);
        Theme.primary(bLessons);
        Theme.secondary(bPdf);
        Theme.secondary(bAudio);
        bLessons.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(PartActivity.this, LessonActivity.class);
                i.putExtra("subject", subjectId);
                i.putExtra("chap", chapNum);
                i.putExtra("part", partNum);
                startActivity(i);
            }
        });
        bPdf.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(PartActivity.this, PdfActivity.class);
                i.putExtra("subject", subjectId);
                i.putExtra("chap", chapNum);
                i.putExtra("part", partNum);
                startActivity(i);
            }
        });
        bAudio.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(PartActivity.this, AudioActivity.class));
            }
        });

        final Repo repo = Repo.get(this);

        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        final CardAdapter ad = new CardAdapter();
        list.setAdapter(ad);
        final TextView empty = (TextView) findViewById(R.id.empty);
        empty.setText(R.string.loading);

        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                Repo.Subject su = repo.subjectOf(subjectId);
                Repo.Chapter ch = repo.chapterOf(subjectId, chapNum);
                final Repo.Part p = repo.partOf(subjectId, chapNum, partNum);
                String title = p == null ? "الجزء" : p.nameEn;
                String sub = (su == null ? subjectId : su.nameEn) + (ch == null ? "" : " · " + ch.nameEn);
                Ui.header(PartActivity.this, title, sub, true);
                empty.setText(p == null ? "الجزء مش موجود" : ("مفيش كروت عملية للجزء ده · " + p.lessons + " درس"));
                final String key = p == null ? "" : p.key;
                new Thread(new Runnable() {
                    @Override public void run() {
                        final List<Repo.Card> cs = repo.cards(subjectId, key);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                ad.set(cs);
                                empty.setVisibility(cs.isEmpty() ? View.VISIBLE : View.GONE);
                            }
                        });
                    }
                }, "mye-cards").start();
            }
        });
    }
}
