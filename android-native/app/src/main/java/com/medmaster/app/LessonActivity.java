package com.medmaster.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The lessons of one part. Titles come from assets/content-index.json, nothing hits the network. */
public class LessonActivity extends BaseActivity {

    private String subjectId;
    private int chapNum = 1;
    private int partNum = 1;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_lessons);

        subjectId = getIntent().getStringExtra("subject");
        chapNum = getIntent().getIntExtra("chap", 1);
        partNum = getIntent().getIntExtra("part", 1);

        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        final Adapter ad = new Adapter();
        list.setAdapter(ad);
        final TextView empty = (TextView) findViewById(R.id.empty);

        TextView cards = (TextView) findViewById(R.id.b_cards);
        TextView pdf = (TextView) findViewById(R.id.b_pdf);
        TextView audio = (TextView) findViewById(R.id.b_audio);
        Theme.primary(cards);
        Theme.secondary(pdf);
        Theme.secondary(audio);

        cards.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(LessonActivity.this, PartActivity.class);
                i.putExtra("subject", subjectId);
                i.putExtra("chap", chapNum);
                i.putExtra("part", partNum);
                startActivity(i);
                finish();
            }
        });
        pdf.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openPdf(); }
        });
        audio.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(LessonActivity.this, AudioActivity.class));
            }
        });

        final Repo repo = Repo.get(this);
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                Repo.Subject su = repo.subjectOf(subjectId);
                Repo.Chapter ch = repo.chapterOf(subjectId, chapNum);
                Repo.Part p = repo.partOf(subjectId, chapNum, partNum);
                String title = p == null ? getString(R.string.lessons_title) : p.nameEn;
                String sub = (su == null ? "" : su.nameEn) + (ch == null ? "" : " · " + ch.nameEn);
                Ui.header(LessonActivity.this, title, sub, true);
                List<String[]> ls = p == null ? new ArrayList<String[]>() : p.lessonTitles;
                ad.set(ls);
                if (ls.isEmpty()) {
                    empty.setText(R.string.no_lessons);
                    empty.setVisibility(View.VISIBLE);
                } else {
                    empty.setVisibility(View.GONE);
                }
            }
        });
    }

    private void openPdf() {
        Intent i = new Intent(this, PdfActivity.class);
        i.putExtra("subject", subjectId);
        i.putExtra("chap", chapNum);
        i.putExtra("part", partNum);
        startActivity(i);
    }

    private final class Adapter extends RecyclerView.Adapter<Adapter.VH> {

        private final List<String[]> items = new ArrayList<String[]>();

        void set(List<String[]> l) {
            items.clear();
            items.addAll(l);
            notifyDataSetChanged();
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_lesson, parent, false));
        }

        @Override public void onBindViewHolder(VH h, int pos) { h.bind(items.get(pos), pos + 1); }

        @Override public int getItemCount() { return items.size(); }

        final class VH extends RecyclerView.ViewHolder {
            final TextView no, t, sub;

            VH(View v) {
                super(v);
                no = (TextView) v.findViewById(R.id.no);
                t = (TextView) v.findViewById(R.id.t);
                sub = (TextView) v.findViewById(R.id.sub);
            }

            void bind(String[] l, int n) {
                no.setText(String.format(Locale.US, "%02d", n));
                String en = l.length > 0 && l[0] != null ? l[0] : "";
                String ar = l.length > 1 && l[1] != null ? l[1] : "";
                if (en.equals("null")) en = "";
                if (ar.equals("null")) ar = "";
                t.setText(ar.isEmpty() ? (en.isEmpty() ? S.f(LessonActivity.this, R.string.lesson_n, n) : en) : ar);
                sub.setText(en.isEmpty() ? "" : en);
            }
        }
    }
}
