package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Two quick games built from the same question bank: true or false against the clock, and pick the answer. */
public class GamesActivity extends BaseActivity {

    public static final String GAME = "game"; // tf | pick

    private LinearLayout host;
    private String game = "";
    private final List<Repo.Card> pool = new ArrayList<Repo.Card>();
    private int score, best;
    private CountDownTimer timer;
    private final Random rnd = new Random();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        game = getIntent().getStringExtra(GAME) == null ? "" : getIntent().getStringExtra(GAME);
        best = getSharedPreferences("mye_games", MODE_PRIVATE).getInt("best_" + game, 0);
        if (game.length() == 0) menu(); else start();
    }

    private void menu() {
        Ui.header(this, S.t(this, "الألعاب", "Games"), S.t(this, "60 ثانية للمرحلة", "60 seconds a round"), true);
        add("tf", S.t(this, "صح ولا غلط", "True or false"), S.t(this, "جملة قدامك، ممكن تكون صح أو متبدلة", "A statement that may have been swapped"));
        add("pick", S.t(this, "اختار الإجابة", "Pick the answer"), S.t(this, "أربع إجابات وواحد صح", "Four answers, one right"));
    }

    private void add(final String id, String title, String sub) {
        TextView t = new TextView(this);
        t.setText(title + "\n" + sub);
        t.setTextSize(16);
        t.setTextColor(Theme.text(this));
        t.setLineSpacing(0, 1.35f);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        t.setBackground(Theme.card(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 10);
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(GamesActivity.this, GamesActivity.class);
                i.putExtra(GAME, id);
                startActivity(i);
            }
        });
        host.addView(t);
    }

    private void start() {
        Ui.header(this, "tf".equals(game) ? S.t(this, "صح ولا غلط", "True or false") : S.t(this, "اختار الإجابة", "Pick the answer"),
                S.t(this, "بيتجهّز…", "Loading…"), true);
        final Repo repo = Repo.get(this);
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                new Thread(new Runnable() {
                    @Override public void run() {
                        List<String> ids = repo.cardSubjects();
                        Collections.shuffle(ids);
                        final List<Repo.Card> all = new ArrayList<Repo.Card>();
                        for (int i = 0; i < ids.size() && i < 6; i++) all.addAll(repo.allCards(ids.get(i), 0));
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                pool.clear();
                                pool.addAll(all);
                                if (pool.size() < 8) {
                                    host.removeAllViews();
                                    host.addView(text(S.t(GamesActivity.this, "مفيش أسئلة كفاية.", "Not enough questions.")));
                                    return;
                                }
                                score = 0;
                                timer = new CountDownTimer(60000, 1000) {
                                    @Override public void onTick(long ms) {
                                        TextView s = (TextView) findViewById(R.id.h_sub);
                                        if (s != null) s.setText(score + "  ·  " + String.format(Locale.US, "%02d", ms / 1000));
                                    }
                                    @Override public void onFinish() { done(); }
                                }.start();
                                round();
                            }
                        });
                    }
                }, "mye-game").start();
            }
        });
    }

    private void round() {
        host.removeAllViews();
        final Repo.Card c = pool.get(rnd.nextInt(pool.size()));
        if ("tf".equals(game)) {
            final boolean truth = rnd.nextBoolean();
            Repo.Card other = pool.get(rnd.nextInt(pool.size()));
            TextView q = text(c.q);
            q.setTextSize(18);
            host.addView(q);
            String claim = truth ? c.a : (other.a == null ? c.a : other.a);
            TextView a = text(claim);
            a.setTextColor(Theme.dim(this));
            a.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 10));
            host.addView(a);
            TextView yes = btn(S.t(this, "صح", "True"), true);
            TextView no = btn(S.t(this, "غلط", "False"), false);
            yes.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (truth) score++;
                    round();
                }
            });
            no.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!truth) score++;
                    round();
                }
            });
            host.addView(yes);
            host.addView(no);
            return;
        }

        TextView q = text(c.q);
        q.setTextSize(17);
        host.addView(q);
        List<String> opts = new ArrayList<String>();
        opts.add(c.a);
        int guard = 0;
        while (opts.size() < 4 && guard < 200) {
            guard++;
            String cand = pool.get(rnd.nextInt(pool.size())).a;
            if (cand != null && cand.length() > 2 && !opts.contains(cand)) opts.add(cand);
        }
        Collections.shuffle(opts);
        for (int i = 0; i < opts.size(); i++) {
            final String opt = opts.get(i);
            TextView t = btn(opt, false);
            t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (opt.equals(c.a)) score++;
                    round();
                }
            });
            host.addView(t);
        }
    }

    private void done() {
        if (timer != null) { timer.cancel(); timer = null; }
        if (score > best) {
            best = score;
            getSharedPreferences("mye_games", MODE_PRIVATE).edit().putInt("best_" + game, best).apply();
        }
        host.removeAllViews();
        Ui.header(this, S.t(this, "خلصت الوقت", "Time"), "", true);
        TextView big = text(String.valueOf(score));
        big.setTextSize(64);
        big.setTextColor(Theme.accent(this));
        big.setTypeface(Theme.display(this));
        big.setGravity(Gravity.CENTER);
        big.setPadding(0, Ui.dp(this, 30), 0, 0);
        host.addView(big);
        TextView b = text(S.t(this, "أفضل نتيجة: ", "Best: ") + best);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(Theme.faint(this));
        host.addView(b);
        TextView again = btn(S.t(this, "العب تاني", "Play again"), true);
        again.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { recreate(); }
        });
        host.addView(again);
    }

    private TextView text(String s) {
        TextView t = new TextView(this);
        t.setText(s == null ? "" : s);
        t.setTextSize(15);
        t.setTextColor(Theme.text(this));
        t.setLineSpacing(0, 1.4f);
        t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        return t;
    }

    private TextView btn(String text, boolean primary) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14));
        if (primary) Theme.primary(t); else Theme.secondary(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 10);
        t.setLayoutParams(lp);
        return t;
    }

    @Override protected void onDestroy() {
        if (timer != null) timer.cancel();
        super.onDestroy();
    }
}
