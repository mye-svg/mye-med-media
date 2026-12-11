package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Everything the reader saved: questions from the bank and cards from the practical screens. */
public class FavoritesActivity extends BaseActivity {

    private LinearLayout host;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "المفضلة", "Saved"), "", true);
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        if (host != null) build();
    }

    private void build() {
        host.removeAllViews();
        List<Fav.Item> items = Fav.all(this);
        Ui.header(this, S.t(this, "المفضلة", "Saved"),
                S.n(this, items.size()) + " " + S.t(this, "عنصر محفوظ", "saved"), true);
        if (Fav.lastError.length() > 0) {
            TextView warn = new TextView(this);
            warn.setText(Fav.lastError);
            warn.setTextColor(Theme.dim(this));
            warn.setTextSize(13);
            warn.setPadding(0, Ui.dp(this, 10), 0, 0);
            host.addView(warn);
        }
        if (items.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(S.t(this,
                    "لسه مفيش حاجة محفوظة. دوس على النجمة ☆ جنب أي كارت في العملي، أو على «احفظ» في بنك الأسئلة.",
                    "Nothing saved yet. Tap the star next to any practical card, or Save in the question bank."));
            t.setTextColor(Theme.dim(this));
            t.setTextSize(14);
            t.setLineSpacing(0, 1.5f);
            t.setPadding(0, Ui.dp(this, 24), 0, 0);
            host.addView(t);
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            final Fav.Item it = items.get(i);
            TextView t = new TextView(this);
            t.setText((it.q == null || it.q.length() == 0 ? it.id : it.q) + "\n" + it.sub);
            t.setTextSize(14);
            t.setTextColor(Theme.text(this));
            t.setLineSpacing(0, 1.4f);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(it); }
            });
            host.addView(t);
        }
    }

    private void open(Fav.Item it) {
        String[] bits = it.part == null ? new String[0] : it.part.split("/");
        int chap = bits.length > 1 ? toInt(bits[1], 1) : 1;
        int part = bits.length > 2 ? toInt(bits[2], 1) : 1;
        Intent i = new Intent(this, PartActivity.class);
        i.putExtra("subject", it.subject);
        i.putExtra("chap", chap);
        i.putExtra("part", part);
        startActivity(i);
    }

    private static int toInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { android.util.Log.w("MYE_ERR", "FavoritesActivity.java:89: " + t);  return def; }
    }
}
