package com.medmaster.app;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * The bilingual medical dictionary and the disease list, both read from a file built into the app.
 * The file is generated from Wikipedia at build time, so the screen names its source and never
 * shows anything that was not in it.
 */
public class GlossaryActivity extends BaseActivity {

    public static final String MODE = "mode";

    private static final String SOURCE =
        "المصدر: ويكيبيديا الإنجليزية والعربية (رخصة CC BY-SA) — أسماء المصطلحات بالإنجليزي والعربي، والملف بيتبني مع كل نسخة.";

    private static final class Row {
        String en, ar, desc, kind;
    }

    private final List<Row> all = new ArrayList<Row>();
    private LinearLayout host;
    private LinearLayout results;
    private String mode = "terms";
    private String query = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        mode = getIntent().getStringExtra(MODE);
        if (mode == null) mode = "terms";
        load();
        draw();
    }

    private void load() {
        try {
            InputStream in = getAssets().open("glossary.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
            in.close();
            JSONArray arr = new JSONArray(bo.toString("UTF-8"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Row row = new Row();
                row.en = o.optString("en");
                row.ar = o.optString("ar");
                row.desc = o.optString("desc");
                row.kind = o.optString("kind");
                if (row.en.length() > 0 && row.ar.length() > 0) all.add(row);
            }
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "GlossaryActivity.java:69: " + swallowed);
            // the file is written at build time; if it is missing the screen says so below
        }
    }

    private boolean keep(Row r) {
        if ("disease".equals(mode) && !"disease".equals(r.kind)) return false;
        if ("anatomy".equals(mode) && !"anatomy".equals(r.kind)) return false;
        if (query.length() == 0) return true;
        return r.ar.contains(query) || r.en.toLowerCase().contains(query.toLowerCase());
    }

    private void draw() {
        host.removeAllViews();
        String title = "disease".equals(mode) ? S.t(this, "الأمراض", "Diseases")
                : "anatomy".equals(mode) ? S.t(this, "مصطلحات التشريح", "Anatomy terms")
                : S.t(this, "ترجمة طبية", "Medical dictionary");
        Ui.header(this, title, S.t(this, "إنجليزي ↔ عربي", "English ↔ Arabic"), true);

        TextView src = Blocks.p(this, SOURCE);
        src.setTextSize(11);
        src.setTextColor(Theme.faint(this));
        host.addView(src);

        EditText search = Blocks.input(this, S.t(this, "دوّر بالعربي أو الإنجليزي…", "Search Arabic or English…"), 0);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { query = s.toString().trim(); fill(); }
        });
        host.addView(search);

        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        host.addView(results);
        fill();
    }

    private void fill() {
        results.removeAllViews();
        int shown = 0;
        for (int i = 0; i < all.size() && shown < 300; i++) {
            Row r = all.get(i);
            if (!keep(r)) continue;
            shown++;
            LinearLayout card = Blocks.card(this);
            TextView ar = new TextView(this);
            ar.setText(r.ar);
            ar.setTextColor(Theme.text(this));
            ar.setTextSize(15);
            ar.setTypeface(Theme.display(this));
            card.addView(ar);
            TextView en = Blocks.p(this, r.en);
            en.setTextColor(Theme.accent(this));
            card.addView(en);
            if (r.desc != null && r.desc.length() > 0) card.addView(Blocks.p(this, r.desc));
            results.addView(card);
        }
        if (shown == 0) {
            results.addView(Blocks.p(this, all.isEmpty()
                    ? S.t(this, "ملف القاموس لسه بيتولد في البيلد. أول ما يتولد بيظهر هنا.",
                    "The dictionary file is built with the app. It appears here once it is built.")
                    : S.t(this, "مفيش نتيجة بالكلمة دي.", "Nothing matches that word.")));
        } else {
            results.addView(Blocks.p(this, S.t(this, "الظاهر ", "Showing ") + S.n(this, shown) + S.t(this, " من ", " of ") + S.n(this, all.size())));
        }
    }
}
