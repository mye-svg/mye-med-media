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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * The question engine behind the bank, the quiz and the mock exam. Questions come from the
 * practical cards bundled in assets/cards, so it runs with no connection.
 *   cards : read the question, reveal the answer, say whether you knew it
 *   quiz  : four options, the right one lights up straight away
 *   exam  : four options, no feedback until the end, one timer for the whole paper
 */
public class QuizActivity extends BaseActivity {

    public static final String SUBJECT = "subject";
    public static final String NAME = "name";
    public static final String MODE = "mode";
    public static final String COUNT = "count";
    public static final String CHAP = "chap";

    private static final class Q {
        String q, correct, subject, part;
        final List<String> opts = new ArrayList<String>();
        int right;
    }

    private final List<Q> qs = new ArrayList<Q>();
    private final List<Q> missed = new ArrayList<Q>();
    private final List<Integer> picked = new ArrayList<Integer>();
    private LinearLayout host;
    private String mode = "cards";
    private String name = "";
    private String subjectId = "";
    private int count = 20, chap;
    private int idx, right;
    private boolean exam, cards, recorded;
    private CountDownTimer timer;
    private long msLeft;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);

        Intent it = getIntent();
        subjectId = it.getStringExtra(SUBJECT) == null ? "" : it.getStringExtra(SUBJECT);
        name = it.getStringExtra(NAME) == null ? "" : it.getStringExtra(NAME);
        mode = it.getStringExtra(MODE) == null ? "cards" : it.getStringExtra(MODE);
        count = it.getIntExtra(COUNT, 20);
        chap = it.getIntExtra(CHAP, 0);
        cards = "cards".equals(mode);
        exam = "exam".equals(mode);

        Ui.header(this, name, S.t(this, "بيتجهّز…", "Loading…"), true);
        host.addView(message(S.t(this, "بنجهّز الأسئلة…", "Building the questions…")));

        final Repo repo = Repo.get(this);
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                new Thread(new Runnable() {
                    @Override public void run() {
                        final List<Q> built = build(repo);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                qs.clear();
                                qs.addAll(built);
                                if (qs.isEmpty()) {
                                    host.removeAllViews();
                                    host.addView(message(S.t(QuizActivity.this,
                                            "مفيش أسئلة كفاية في النطاق ده. جرّب مادة تانية.",
                                            "Not enough questions in this range. Try another subject.")));
                                    Ui.header(QuizActivity.this, name, "", true);
                                    return;
                                }
                                if (exam) startTimer();
                                render();
                            }
                        });
                    }
                }, "mye-quiz").start();
            }
        });
    }

    private List<Q> build(Repo repo) {
        List<Repo.Card> pool = new ArrayList<Repo.Card>();
        if (subjectId.length() > 0) {
            pool.addAll(repo.allCards(subjectId, chap));
        } else {
            List<String> ids = repo.cardSubjects();
            Collections.shuffle(ids);
            int take = Math.min(8, ids.size());
            for (int i = 0; i < take; i++) pool.addAll(repo.allCards(ids.get(i), 0));
        }
        Collections.shuffle(pool, new Random());

        List<Q> out = new ArrayList<Q>();
        Set<String> usedQ = new HashSet<String>();
        Random rnd = new Random();
        for (int i = 0; i < pool.size() && out.size() < count; i++) {
            Repo.Card c = pool.get(i);
            if (c.q == null || c.a == null) continue;
            String qt = c.q.trim(), at = c.a.trim();
            if (qt.length() < 6 || at.length() < 2) continue;
            if (!usedQ.add(qt)) continue;
            Q q = new Q();
            q.q = qt;
            q.correct = at;
            q.subject = subjectId;
            q.part = "";
            if (!cards) {
                Set<String> taken = new HashSet<String>();
                taken.add(at);
                q.opts.add(at);
                int guard = 0;
                while (q.opts.size() < 4 && guard < 400) {
                    guard++;
                    Repo.Card d = pool.get(rnd.nextInt(pool.size()));
                    if (d.a == null) continue;
                    String da = d.a.trim();
                    if (da.length() < 2 || da.length() > 420 || !taken.add(da)) continue;
                    q.opts.add(da);
                }
                if (q.opts.size() < 4) continue;
                Collections.shuffle(q.opts, rnd);
                q.right = q.opts.indexOf(at);
            }
            out.add(q);
        }
        return out;
    }

    private void startTimer() {
        msLeft = Math.max(60, count) * 40L * 1000L;
        timer = new CountDownTimer(msLeft, 1000) {
            @Override public void onTick(long left) {
                msLeft = left;
                tick();
            }
            @Override public void onFinish() {
                msLeft = 0;
                idx = qs.size();
                result();
            }
        }.start();
    }

    private void tick() {
        TextView s = (TextView) findViewById(R.id.h_sub);
        if (s != null) s.setText(label());
    }

    private String label() {
        StringBuilder sb = new StringBuilder();
        sb.append(Math.min(idx + 1, qs.size())).append(" / ").append(qs.size());
        if (exam) {
            long sec = msLeft / 1000;
            sb.append("  ·  ").append(String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60));
        }
        return sb.toString();
    }

    private void render() {
        host.removeAllViews();
        if (idx >= qs.size()) { result(); return; }
        Ui.header(this, name, label(), true);
        final Q q = qs.get(idx);

        TextView no = new TextView(this);
        no.setText(S.t(this, "سؤال ", "Question ") + String.format(Locale.US, "%02d", idx + 1));
        no.setTextColor(Theme.accent(this));
        no.setTextSize(11);
        no.setTypeface(Theme.display(this));
        host.addView(no);

        TextView qt = new TextView(this);
        qt.setText(q.q);
        qt.setTextColor(Theme.text(this));
        qt.setTextSize(18);
        qt.setTypeface(Theme.body(this));
        qt.setLineSpacing(0, 1.35f);
        qt.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
        host.addView(qt);

        if (cards) {
            final TextView ans = new TextView(this);
            ans.setText(q.correct);
            ans.setTextColor(Theme.dim(this));
            ans.setTextSize(14);
            ans.setLineSpacing(0, 1.5f);
            ans.setVisibility(View.GONE);
            ans.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 6));
            host.addView(ans);

            final TextView reveal = action(S.t(this, "أظهر الإجابة", "Show the answer"), false);
            host.addView(reveal);

            final LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setVisibility(View.GONE);
            TextView yes = action(S.t(this, "عرفت", "I knew it"), true);
            TextView no2 = action(S.t(this, "مش عارف", "Did not know"), false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(Ui.dp(this, 8));
            yes.setLayoutParams(lp);
            no2.setLayoutParams(lp);
            yes.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { right++; idx++; render(); }
            });
            no2.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { missed.add(q); idx++; render(); }
            });
            row.addView(yes);
            row.addView(no2);
            host.addView(row);

            reveal.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ans.setVisibility(View.VISIBLE);
                    reveal.setVisibility(View.GONE);
                    row.setVisibility(View.VISIBLE);
                }
            });
            return;
        }

        for (int i = 0; i < q.opts.size(); i++) {
            final int pos = i;
            TextView o = new TextView(this);
            o.setText(q.opts.get(i));
            o.setTextSize(14);
            o.setTextColor(Theme.text(this));
            o.setLineSpacing(0, 1.4f);
            o.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
            o.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 10);
            o.setLayoutParams(lp);
            o.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pick(q, pos); }
            });
            host.addView(o);
        }
    }

    private void pick(final Q q, int pos) {
        if (picked.size() > idx) return;
        picked.add(pos);
        boolean ok = pos == q.right;
        if (exam) {
            if (ok) right++; else missed.add(q);
            idx++;
            render();
            return;
        }
        // quiz: paint the answer, then move on with a button
        LinearLayout hostRef = host;
        for (int i = 0; i < hostRef.getChildCount(); i++) {
            View v = hostRef.getChildAt(i);
            if (!(v instanceof TextView)) continue;
            TextView t = (TextView) v;
            int p = q.opts.indexOf(t.getText().toString());
            if (p < 0) continue;
            t.setOnClickListener(null);
            if (p == q.right) {
                t.setBackground(Theme.pill(this, Theme.accent(this)));
                t.setTextColor(Theme.bg(this));
            } else if (p == pos) {
                t.setBackground(Theme.pill(this, 0xFFB3261E));
                t.setTextColor(0xFFFFFFFF);
            }
        }
        if (ok) right++; else missed.add(q);
        TextView next = action(S.t(this, "التالي", "Next"), true);
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { idx++; render(); }
        });
        host.addView(next);
    }

    private void result() {
        if (timer != null) { timer.cancel(); timer = null; }
        host.removeAllViews();
        int total = qs.size();
        if (!recorded) { recorded = true; Stats.quiz(this, right, total); }
        int pct = total == 0 ? 0 : Math.round(right * 100f / total);
        Ui.header(this, S.t(this, "النتيجة", "Result"), name, true);

        TextView big = new TextView(this);
        big.setText(pct + "%");
        big.setTextColor(Theme.accent(this));
        big.setTextSize(56);
        big.setTypeface(Theme.display(this));
        big.setGravity(Gravity.CENTER);
        host.addView(big);

        TextView sc = new TextView(this);
        sc.setText(right + " / " + total + "  ·  " + S.t(this, "صح", "correct"));
        sc.setTextColor(Theme.text(this));
        sc.setTextSize(15);
        sc.setGravity(Gravity.CENTER);
        host.addView(sc);

        if (!missed.isEmpty()) {
            TextView h = new TextView(this);
            h.setText(S.t(this, "اللي فاتك", "What you missed"));
            h.setTextColor(Theme.accent(this));
            h.setTextSize(11);
            h.setTypeface(Theme.display(this));
            h.setPadding(0, Ui.dp(this, 22), 0, Ui.dp(this, 6));
            host.addView(h);
            for (int i = 0; i < missed.size() && i < 40; i++) {
                Q q = missed.get(i);
                TextView t = new TextView(this);
                t.setText(q.q + "\n" + q.correct);
                t.setTextSize(13);
                t.setTextColor(Theme.dim(this));
                t.setLineSpacing(0, 1.4f);
                t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
                t.setBackground(Theme.card(this));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = Ui.dp(this, 8);
                t.setLayoutParams(lp);
                host.addView(t);
            }
        }

        TextView again = action(S.t(this, "أعد من الأول", "Start again"), true);
        again.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Collections.shuffle(qs);
                idx = 0;
                right = 0;
                recorded = false;
                picked.clear();
                missed.clear();
                if (exam) startTimer();
                render();
            }
        });
        host.addView(again);

        TextView back = action(S.t(this, "رجوع", "Back"), false);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        host.addView(back);
    }

    private TextView message(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Theme.dim(this));
        t.setTextSize(14);
        t.setPadding(0, Ui.dp(this, 30), 0, 0);
        return t;
    }

    private TextView action(String text, boolean primary) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        if (primary) Theme.primary(t); else Theme.secondary(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 14);
        t.setLayoutParams(lp);
        return t;
    }

    @Override protected void onDestroy() {
        if (timer != null) timer.cancel();
        super.onDestroy();
    }
}
