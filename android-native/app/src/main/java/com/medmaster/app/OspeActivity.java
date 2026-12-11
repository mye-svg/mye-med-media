package com.medmaster.app;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** OSPE: one station at a time, a picture and a question, a minute and a half each. */
public class OspeActivity extends BaseActivity {

    private static final int STATIONS = 10;
    private static final long STATION_MS = 90 * 1000L;

    private static final class Station {
        Repo.Card card;
        String subject;
        int chap, part;
    }

    private LinearLayout host;
    private final List<Station> stations = new ArrayList<Station>();
    private int idx, right;
    private CountDownTimer timer;
    private long left = STATION_MS;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "OSPE", "OSPE"), S.t(this, "بيتجهّز…", "Loading…"), true);

        final Repo repo = Repo.get(this);
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                new Thread(new Runnable() {
                    @Override public void run() {
                        List<String> ids = repo.cardSubjects();
                        List<Station> all = new ArrayList<Station>();
                        for (int i = 0; i < ids.size(); i++) {
                            String sid = ids.get(i);
                            List<Repo.Chapter> chs = repo.chaptersOf(sid);
                            for (int c = 0; c < chs.size(); c++) {
                                Repo.Chapter ch = chs.get(c);
                                for (int p = 0; p < ch.parts.size(); p++) {
                                    Repo.Part part = ch.parts.get(p);
                                    List<Repo.Card> cards = repo.cards(sid, part.key);
                                    for (int k = 0; k < cards.size(); k++) {
                                        Repo.Card card = cards.get(k);
                                        if (card.img == null || card.img.length() == 0) continue;
                                        Station st = new Station();
                                        st.card = card;
                                        st.subject = sid;
                                        st.chap = ch.num;
                                        st.part = part.num;
                                        all.add(st);
                                    }
                                }
                            }
                        }
                        Collections.shuffle(all);
                        final List<Station> picked = new ArrayList<Station>();
                        for (int i = 0; i < all.size() && picked.size() < STATIONS; i++) picked.add(all.get(i));
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                stations.clear();
                                stations.addAll(picked);
                                if (stations.isEmpty()) {
                                    host.removeAllViews();
                                    host.addView(msg(S.t(OspeActivity.this, "مفيش محطات بصور.", "No stations with pictures.")));
                                    return;
                                }
                                station();
                            }
                        });
                    }
                }, "mye-ospe").start();
            }
        });
    }

    private void station() {
        if (idx >= stations.size()) { finishRound(); return; }
        host.removeAllViews();
        final Station st = stations.get(idx);
        Ui.header(this, S.t(this, "محطة ", "Station ") + S.n(this, idx + 1) + " / " + S.n(this, stations.size()), clock(left), true);

        ImageView iv = new ImageView(this);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 240));
        iv.setLayoutParams(ilp);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackgroundColor(Theme.surface2(this));
        Images.load(this, iv, st.card.img);
        host.addView(iv);

        TextView q = new TextView(this);
        q.setText(st.card.q);
        q.setTextSize(17);
        q.setTextColor(Theme.text(this));
        q.setLineSpacing(0, 1.35f);
        q.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6));
        host.addView(q);

        final TextView a = new TextView(this);
        a.setText(st.card.a);
        a.setTextSize(14);
        a.setTextColor(Theme.dim(this));
        a.setLineSpacing(0, 1.5f);
        a.setVisibility(View.GONE);
        a.setPadding(0, Ui.dp(this, 8), 0, 0);
        host.addView(a);

        final LinearLayout grade = new LinearLayout(this);
        grade.setOrientation(LinearLayout.HORIZONTAL);
        grade.setVisibility(View.GONE);
        TextView yes = btn(S.t(this, "عرفت", "Knew it"), true);
        TextView no = btn(S.t(this, "مش عارف", "Did not"), false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(Ui.dp(this, 8));
        yes.setLayoutParams(lp);
        no.setLayoutParams(lp);
        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { right++; idx++; station(); }
        });
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { idx++; station(); }
        });
        grade.addView(yes);
        grade.addView(no);
        host.addView(grade);

        TextView reveal = btn(S.t(this, "أظهر الإجابة", "Show the answer"), true);
        reveal.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                a.setVisibility(View.VISIBLE);
                grade.setVisibility(View.VISIBLE);
                v.setVisibility(View.GONE);
            }
        });
        host.addView(reveal);

        TextView next = btn(S.t(this, "تخطي المحطة", "Skip"), false);
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { idx++; station(); }
        });
        host.addView(next);

        startTimer();
    }

    private void startTimer() {
        if (timer != null) timer.cancel();
        left = STATION_MS;
        timer = new CountDownTimer(left, 1000) {
            @Override public void onTick(long ms) {
                left = ms;
                TextView s = (TextView) findViewById(R.id.h_sub);
                if (s != null) s.setText(clock(left));
            }
            @Override public void onFinish() {
                idx++;
                station();
            }
        }.start();
    }

    private void finishRound() {
        if (timer != null) { timer.cancel(); timer = null; }
        host.removeAllViews();
        Ui.header(this, S.t(this, "خلصت المحطات", "Stations done"), "", true);
        TextView big = new TextView(this);
        big.setText(S.n(this, right) + " / " + S.n(this, stations.size()));
        big.setTextSize(56);
        big.setTextColor(Theme.accent(this));
        big.setTypeface(Theme.display(this));
        big.setGravity(Gravity.CENTER);
        big.setPadding(0, Ui.dp(this, 40), 0, 0);
        host.addView(big);

        TextView again = btn(S.t(this, "جولة تانية", "Another round"), true);
        again.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { recreate(); }
        });
        host.addView(again);
    }

    private static String clock(long ms) {
        long s = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    private TextView btn(String text, boolean primary) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        if (primary) Theme.primary(t); else Theme.secondary(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 12);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView msg(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Theme.dim(this));
        t.setTextSize(14);
        t.setPadding(0, Ui.dp(this, 24), 0, 0);
        return t;
    }

    @Override protected void onDestroy() {
        if (timer != null) timer.cancel();
        super.onDestroy();
    }
}
