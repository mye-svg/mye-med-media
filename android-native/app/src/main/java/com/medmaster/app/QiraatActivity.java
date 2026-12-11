package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** The reciters. Pick one, then any of the 114 surahs streams from their server. */
public class QiraatActivity extends BaseActivity {

    private LinearLayout host;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);

        List<QuranRepo.Reciter> recs = QuranRepo.get(this).reciters();
        Ui.header(this, S.t(this, "القراءات", "Reciters"), S.n(this, recs.size()) + " " + S.t(this, "قارئ · كل السور", "reciters · every surah"), true);
        for (int i = 0; i < recs.size(); i++) {
            final QuranRepo.Reciter r = recs.get(i);
            TextView t = new TextView(this);
            t.setText(r.name + "\n" + r.rewaya);
            t.setTextSize(16);
            t.setTextColor(Theme.text(this));
            t.setLineSpacing(0, 1.35f);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(QiraatActivity.this, QuranActivity.class);
                    i.putExtra(QuranActivity.RECITER, r.id);
                    startActivity(i);
                }
            });
            host.addView(t);
        }
    }
}
