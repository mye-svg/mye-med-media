package com.medmaster.app;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Study timer: 25 minutes of work, 5 minutes of rest, counted on the phone. */
public class TimerActivity extends BaseActivity {

    private TextView big, phase, start;
    private CountDownTimer timer;
    private long left = 25 * 60 * 1000L;
    private boolean running, rest;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "مؤقت المذاكرة", "Study timer"), S.t(this, "25 دقيقة شغل · 5 راحة", "25 minutes work · 5 rest"), true);

        big = new TextView(this);
        big.setTextSize(64);
        big.setTypeface(Theme.display(this));
        big.setTextColor(Theme.accent(this));
        big.setGravity(Gravity.CENTER);
        big.setPadding(0, Ui.dp(this, 40), 0, 0);
        host.addView(big);

        phase = new TextView(this);
        phase.setTextSize(14);
        phase.setGravity(Gravity.CENTER);
        phase.setTextColor(Theme.dim(this));
        host.addView(phase);

        start = new TextView(this);
        start.setGravity(Gravity.CENTER);
        start.setPadding(0, Ui.dp(this, 15), 0, Ui.dp(this, 15));
        start.setTextSize(15);
        Theme.primary(start);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 30);
        start.setLayoutParams(lp);
        start.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggle(); }
        });
        host.addView(start);

        TextView reset = new TextView(this);
        reset.setText(S.t(this, "تصفير", "Reset"));
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
        reset.setTextSize(14);
        Theme.secondary(reset);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp2.topMargin = Ui.dp(this, 10);
        reset.setLayoutParams(lp2);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (timer != null) timer.cancel();
                running = false;
                rest = false;
                left = 25 * 60 * 1000L;
                paint();
            }
        });
        host.addView(reset);
        paint();
    }

    private void toggle() {
        if (running) {
            if (timer != null) timer.cancel();
            running = false;
            paint();
            return;
        }
        running = true;
        timer = new CountDownTimer(left, 1000) {
            @Override public void onTick(long ms) { left = ms; paint(); }
            @Override public void onFinish() {
                running = false;
                if (!rest) Stats.focus(TimerActivity.this, 25);
                rest = !rest;
                left = (rest ? 5 : 25) * 60 * 1000L;
                paint();
            }
        }.start();
        paint();
    }

    private void paint() {
        long s = left / 1000;
        big.setText(String.format(Locale.US, "%02d:%02d", s / 60, s % 60));
        phase.setText(rest ? S.t(this, "وقت الراحة", "Rest") : S.t(this, "وقت الشغل", "Work"));
        start.setText(running ? S.t(this, "إيقاف مؤقت", "Pause") : S.t(this, "ابدأ", "Start"));
    }

    @Override protected void onDestroy() {
        if (timer != null) timer.cancel();
        super.onDestroy();
    }
}
