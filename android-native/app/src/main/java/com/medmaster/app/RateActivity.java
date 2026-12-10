package com.medmaster.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Rate the app: stars are kept on the phone, and the store button opens the listing when it exists. */
public class RateActivity extends BaseActivity {

    private static final String KEY = "mye_rating";
    private LinearLayout stars;
    private TextView note;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "قيّم التطبيق", "Rate the app"),
                S.t(this, "رأيك بيحدد اللي جاي", "your view shapes what comes next"), true);
        host.addView(Blocks.p(this, S.t(this,
                "قول لنا التطبيق بيخدمك ولا لأ. التقييم بيتحفظ على جهازك، ولما الصفحة تبقى على جوجل بلاي الزر تحت بيفتحها.",
                "Tell us whether the app serves you. The rating stays on your phone, and once the listing is on Google Play the button below opens it.")));
        stars = Blocks.row(this);
        stars.setGravity(Gravity.CENTER);
        host.addView(stars);
        note = Blocks.p(this, "");
        note.setGravity(Gravity.CENTER);
        host.addView(note);
        paint(getSharedPreferences("mye", 0).getInt(KEY, 0));

        host.addView(Blocks.btn(this, S.t(this, "افتح صفحة التطبيق", "Open the app page"), true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + getPackageName())));
                } catch (Throwable t) {
                    if (!Links.live(Links.STORE)) {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Links.SITE)));
                        return;
                    }
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + getPackageName()))); }
                    catch (Throwable t2) {
                        android.widget.Toast.makeText(RateActivity.this,
                                S.t(RateActivity.this, "مفيش متجر على الجهاز.", "No store on this phone."), android.widget.Toast.LENGTH_SHORT).show();
                    }
                }
            }
        }));
    }

    private void paint(final int score) {
        stars.removeAllViews();
        for (int i = 1; i <= 5; i++) {
            TextView s = new TextView(this);
            s.setText(i <= score ? "\u2605" : "\u2606");
            s.setTextSize(30);
            s.setTextColor(i <= score ? Theme.accent(this) : Theme.faint(this));
            s.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
            final int v = i;
            s.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) {
                    getSharedPreferences("mye", 0).edit().putInt(KEY, v).apply();
                    paint(v);
                }
            });
            stars.addView(s);
        }
        note.setText(score == 0
                ? S.t(this, "اختار من نجمة لخمس", "Pick one to five stars")
                : S.t(this, "شكراً — سجلنا ", "Thank you, recorded ") + score + "/5");
    }
}
