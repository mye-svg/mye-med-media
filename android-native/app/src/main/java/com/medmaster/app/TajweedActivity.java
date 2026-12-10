package com.medmaster.app;

import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** The tajweed rules, written out and bundled: open a section to read it with its examples. */
public class TajweedActivity extends BaseActivity {

    private LinearLayout host;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "التجويد", "Tajweed"), S.t(this, "أحكام ومخارج ومدود · أوفلاين", "rules, exits and madd · offline"), true);
        try {
            InputStream in = getAssets().open("quran/tajweed.json");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            in.close();
            JSONArray arr = new JSONObject(out.toString("UTF-8")).getJSONArray("sections");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                addSection(i + 1, o.optString("t"), o.optString("b"), o.optJSONArray("e"));
            }
        } catch (Throwable t) {
            Log.w("MYE_TAJWEED", "load: " + t);
        }
    }

    private void addSection(int no, String title, final String body, JSONArray examples) {
        final TextView t = new TextView(this);
        t.setText(String.format(java.util.Locale.US, "%02d", no) + "  " + title);
        t.setTextSize(17);
        t.setTextColor(Theme.text(this));
        t.setTypeface(Theme.display(this));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 15), Ui.dp(this, 14), Ui.dp(this, 15));
        t.setBackground(Theme.card(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        host.addView(t);

        final TextView text = new TextView(this);
        StringBuilder sb = new StringBuilder(body);
        if (examples != null && examples.length() > 0) {
            sb.append("\n\n").append(S.t(this, "أمثلة:", "Examples:"));
            for (int i = 0; i < examples.length(); i++) sb.append("\n• ").append(examples.optString(i));
        }
        text.setText(sb.toString());
        text.setTextSize(14);
        text.setTextColor(Theme.dim(this));
        text.setLineSpacing(0, 1.6f);
        text.setGravity(Gravity.END | Gravity.TOP);
        text.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 14));
        text.setBackground(Theme.card(this));
        text.setVisibility(View.GONE);
        host.addView(text);

        View.OnClickListener toggle = new View.OnClickListener() {
            @Override public void onClick(View v) {
                text.setVisibility(text.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            }
        };
        t.setOnClickListener(toggle);
        text.setOnClickListener(toggle);
    }
}
