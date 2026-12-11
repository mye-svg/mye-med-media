package com.medmaster.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** One part: the thumbnail strip of its cards, then the cards themselves. Answers stay hidden. */
public class PartActivity extends BaseActivity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_part);

        final String subjectId = getIntent().getStringExtra("subject");
        final int chapNum = getIntent().getIntExtra("chap", 1);
        final int partNum = getIntent().getIntExtra("part", 1);
        final Repo repo = Repo.get(this);

        final RecyclerView list = (RecyclerView) findViewById(R.id.list);
        final LinearLayoutManager lm = new LinearLayoutManager(this);
        list.setLayoutManager(lm);
        final CardAdapter ad = new CardAdapter();
        list.setAdapter(ad);
        final TextView empty = (TextView) findViewById(R.id.empty);
        empty.setText(R.string.loading);
        final LinearLayout strip = (LinearLayout) findViewById(R.id.strip);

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

        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                Repo.Subject su = repo.subjectOf(subjectId);
                Repo.Chapter ch = repo.chapterOf(subjectId, chapNum);
                final Repo.Part p = repo.partOf(subjectId, chapNum, partNum);
                String title = p == null ? getString(R.string.part_word) : p.nameEn;
                String sub = (su == null ? subjectId : su.nameEn)
                        + (ch == null ? "" : " · " + ch.nameEn)
                        + " · " + getString(R.string.part_n, S.n(PartActivity.this, partNum));
                Ui.header(PartActivity.this, title, sub, true);
                // home offers "continue where you stopped" from this list
                Recent.add(PartActivity.this,
                        (su == null ? subjectId : su.nameAr) + " · " + title, "", subjectId, chapNum);
                empty.setText(p == null ? getString(R.string.part_missing) : S.f(PartActivity.this, R.string.no_cards, p.lessons));
                final String key = p == null ? "" : p.key;
                new Thread(new Runnable() {
                    @Override public void run() {
                        final List<Repo.Card> cs = repo.cards(subjectId, key);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                ad.where(subjectId, key,
                                        su == null ? subjectId : (Lang.isArabic(PartActivity.this) && su.nameAr != null && su.nameAr.length() > 0 ? su.nameAr : su.nameEn));
                                ad.set(cs);
                                empty.setVisibility(cs.isEmpty() ? View.VISIBLE : View.GONE);
                                buildStrip(strip, cs, list);
                            }
                        });
                    }
                }, "mye-cards").start();
            }
        });
    }

    /** "الكروت التالية": small thumbnails under the header, tap to jump to that card. */
    private void buildStrip(LinearLayout strip, final List<Repo.Card> cards, final RecyclerView list) {
        strip.removeAllViews();
        int n = Math.min(cards.size(), 10);
        int size = Ui.dp(this, 62);
        for (int i = 0; i < n; i++) {
            Repo.Card c = cards.get(i);
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginEnd(Ui.dp(this, 8));
            iv.setLayoutParams(lp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Theme.surface2(this));
            if (c.img != null && c.img.length() > 0) Images.load(this, iv, c.img);
            final int pos = i;
            iv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { list.scrollToPosition(pos); }
            });
            strip.addView(iv);
        }
        strip.setVisibility(n == 0 ? View.GONE : View.VISIBLE);
    }
}
