package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The two 3D atlases that were on the old app, plus the offline picture explorer. */
public class AtlasActivity extends BaseActivity {

    static final String[] TITLES = {"الأطلس ثلاثي الأبعاد — الجديد", "الأطلس ثلاثي الأبعاد — المتقدم", "مستكشف الصور — أوفلاين"};
    static final String[] SUBS = {
            "يفتح من الموقع · /atlas/",
            "يفتح من الموقع · /atlas3d/",
            "صور التشريح جوّه التطبيق · يشتغل بدون إنترنت"};
    static final String[] URLS = {"https://mye-med.pages.dev/atlas/", "https://mye-med.pages.dev/atlas3d/", ""};

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "الأطلس", "Atlas"), S.t(this, "٣D داخل التطبيق", "3D inside the app"), true);

        TextView note = new TextView(this);
        note.setText(S.t(this,
                "الأطلس بيفتح جوه التطبيق في شاشة معزولة. أول فتح محتاج إنترنت لأنه بيحمّل ملفات الأطلس من السيرفر.",
                "The atlas opens inside the app in its own screen. The first open needs a connection because it loads the atlas files from the server."));
        note.setTextColor(Theme.faint(this));
        note.setTextSize(12);
        note.setLineSpacing(0, 1.5f);
        host.addView(note);

        for (int i = 0; i < TITLES.length; i++) {
            final int pos = i;
            TextView t = new TextView(this);
            t.setText(TITLES[i] + "\n" + SUBS[i]);
            t.setTextSize(16);
            t.setTextColor(Theme.text(this));
            t.setLineSpacing(0, 1.35f);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 10);
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (pos == 2) {
                        startActivity(new Intent(AtlasActivity.this, AnatomyActivity.class));
                    } else {
                        Intent i = new Intent(AtlasActivity.this, AtlasViewActivity.class);
                        i.putExtra(AtlasViewActivity.URL, URLS[pos]);
                        i.putExtra(AtlasViewActivity.TITLE, TITLES[pos]);
                        startActivity(i);
                    }
                }
            });
            host.addView(t);
        }
    }
}
