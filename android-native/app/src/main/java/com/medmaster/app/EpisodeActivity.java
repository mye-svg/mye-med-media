package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** The episodes of one drama series, as real rows that open the player. */
public class EpisodeActivity extends BaseActivity {

    public static final String EPISODES = "episodes";
    public static final String TITLE = "title";
    public static final String COVER = "cover";

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        String series = getIntent().getStringExtra(TITLE);
        String raw = getIntent().getStringExtra(EPISODES);
        final String cover = getIntent().getStringExtra(COVER);
        final String seriesName = series == null ? "" : series;
        JSONArray arr = null;
        try {
            arr = new JSONArray(raw == null ? "[]" : raw);
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "EpisodeActivity.java:31: " + swallowed);
            arr = null;
        }
        int count = arr == null ? 0 : arr.length();
        if (raw != null && raw.length() > 2 && count == 0) {
            TextView broken = Blocks.p(this, S.t(this, "قايمة الحلقات مش مقروءة. جرّب تفتح السلسلة تاني.",
                    "The episode list could not be read. Open the series again."));
            broken.setTextColor(Theme.dim(this));
            host.addView(broken);
        }
        Ui.header(this, series == null ? "" : series,
                S.n(this, count) + S.t(this, " حلقة", " episodes"), true);
        for (int i = 0; i < count; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String url = o.optString("u");
            final boolean audioOnly = o.optBoolean("a", false);
            final String title = o.optString("t");
            int secs = o.optInt("d", 0);
            LinearLayout card = Blocks.card(this);
            TextView head = Blocks.p(this, (i + 1) + " · " + title);
            head.setTextColor(Theme.text(this));
            head.setTextSize(14);
            card.addView(head);
            if (secs > 0) {
                TextView sub = Blocks.p(this, CatalogPlayerActivity.fmt(secs * 1000));
                sub.setTextColor(Theme.faint(this));
                card.addView(sub);
            }
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(EpisodeActivity.this, CatalogPlayerActivity.class)
                            .putExtra("url", url).putExtra("title", title)
                            .putExtra("sub", seriesName).putExtra("poster", cover)
                            .putExtra("audio", audioOnly));
                }
            });
            host.addView(card);
        }
        if (count == 0) {
            host.addView(Blocks.p(this, S.t(this, "مفيش حلقات متاحة.", "No episodes available.")));
        }
    }
}
