package com.medmaster.app;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The Egyptian drug database, offline: search by trade name, Arabic name or active substance. */
public class DrugsActivity extends BaseActivity {

    private static JSONArray rows;
    private static List<String> sci = new ArrayList<String>();
    private static List<String> mfr = new ArrayList<String>();
    private static List<String> cls = new ArrayList<String>();
    private static List<String> frm = new ArrayList<String>();

    private LinearLayout results;
    private TextView status;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "دليل الأدوية", "Drug guide"), S.t(this, "قاعدة مصرية · أوفلاين", "Egyptian database · offline"), true);

        final EditText box = new EditText(this);
        box.setHint(S.t(this, "اسم الدواء أو المادة الفعالة", "Trade name or active substance"));
        box.setTextSize(15);
        box.setSingleLine(true);
        box.setTextColor(Theme.text(this));
        box.setHintTextColor(Theme.faint(this));
        box.setBackgroundColor(Theme.surface(this));
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        host.addView(box);

        String prefill = getIntent().getStringExtra("q");
        if (prefill != null) box.setText(prefill);

        status = new TextView(this);
        status.setTextColor(Theme.faint(this));
        status.setTextSize(12);
        status.setPadding(0, Ui.dp(this, 12), 0, 0);
        status.setText(S.t(this, "بنجهّز قاعدة الأدوية…", "Loading the database…"));
        host.addView(status);

        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        host.addView(results);

        new Thread(new Runnable() {
            @Override public void run() {
                load();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        if (rows == null) status.setText(S.t(DrugsActivity.this, "تعذّر تحميل القاعدة", "Could not load"));
                        else {
                            // the header count comes from the file itself, in the same digits as the counter line
                            TextView sub = (TextView) findViewById(R.id.h_sub);
                            if (sub != null) sub.setText(S.t(DrugsActivity.this,
                                    arabic(rows.length()) + " دواء مصري · أوفلاين",
                                    String.format(Locale.US, "%,d", rows.length()) + " Egyptian drugs · offline"));
                            find(box.getText().toString());
                        }
                    }
                });
            }
        }, "mye-drugs").start();

        box.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable s) { find(s == null ? "" : s.toString()); }
        });
    }

    private synchronized void load() {
        if (rows != null) return;
        try {
            InputStream in = getAssets().open("data/drugs.json");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            in.close();
            JSONObject root = new JSONObject(out.toString("UTF-8"));
            rows = root.optJSONArray("r");
            sci = list(root.optJSONArray("sci"));
            mfr = list(root.optJSONArray("mfr"));
            cls = list(root.optJSONArray("cls"));
            frm = list(root.optJSONArray("frm"));
        } catch (Throwable t) {
            android.util.Log.w("MYE_DRUGS", "load: " + t);
        }
    }

    /** Latin digits with grouping, then the same digits in Arabic-Indic, like the header. */
    private static String arabic(long n) {
        String s = String.format(Locale.US, "%,d", n);
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? (char) ('\u0660' + (c - '0')) : c);
        }
        return b.toString();
    }

    private static List<String> list(JSONArray a) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; a != null && i < a.length(); i++) out.add(a.optString(i));
        return out;
    }

    private void find(String q) {
        results.removeAllViews();
        String needle = q.trim().toLowerCase(Locale.ROOT);
        if (rows == null) return;
        if (needle.length() == 0) {
            status.setText(S.t(this, arabic(rows.length()) + " دواء — أول ٤٠ دواء، اكتب للبحث", String.format(Locale.US, "%,d", rows.length()) + " drugs — first 40, type to search"));
        }
        int shown = 0;
        for (int i = 0; i < rows.length() && shown < 40; i++) {
            final JSONArray row = rows.optJSONArray(i);
            if (row == null) continue;
            String en = row.optString(0), ar = row.optString(1);
            int sciIdx = row.optInt(2, -1);
            String substance = sciIdx >= 0 && sciIdx < sci.size() ? sci.get(sciIdx) : "";
            if (!en.toLowerCase(Locale.ROOT).contains(needle) && !ar.contains(q.trim())
                    && !substance.toLowerCase(Locale.ROOT).contains(needle)) continue;
            int mfrIdx = row.optInt(3, -1), clsIdx = row.optInt(4, -1), frmIdx = row.optInt(5, -1);
            String company = mfrIdx >= 0 && mfrIdx < mfr.size() ? mfr.get(mfrIdx) : "";
            String klass = clsIdx >= 0 && clsIdx < cls.size() ? cls.get(clsIdx) : "";
            String form = frmIdx >= 0 && frmIdx < frm.size() ? frm.get(frmIdx) : "";
            double price = row.optDouble(6, 0), old = row.optDouble(7, 0);
            StringBuilder sb = new StringBuilder();
            sb.append(ar.length() > 0 ? ar : en).append("\n").append(en);
            if (substance.length() > 0) sb.append("\n").append(S.t(this, "المادة الفعالة: ", "Active: ")).append(substance);
            if (form.length() > 0) sb.append("  ·  ").append(form);
            if (price > 0) sb.append("\n").append(String.format(Locale.US, "%.2f", price)).append(" EGP")
                    .append(old > price ? String.format(Locale.US, "  (كان %.2f)", old) : "");
            final String detail = sb.toString() + (company.length() > 0 ? "\n" + company : "")
                    + (klass.length() > 0 ? "\n" + klass : "")
                    + (row.optString(8).length() > 0 ? "\n" + S.t(this, "باركود: ", "Barcode: ") + row.optString(8) : "");
            TextView t = new TextView(this);
            t.setText(detail);
            t.setTextSize(14);
            t.setTextColor(Theme.text(this));
            t.setLineSpacing(0, 1.4f);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new AlertDialog.Builder(DrugsActivity.this).setMessage(detail)
                            .setPositiveButton(S.t(DrugsActivity.this, "تمام", "OK"), null).show();
                }
            });
            results.addView(t);
            shown++;
        }
        if (!needle.isEmpty()) status.setText(S.t(this, arabic(shown) + " نتيجة معروضة", shown + " results shown"));
        if (shown == 0) {
            TextView t = new TextView(this);
            t.setText(S.t(this, "مفيش دواء بالاسم ده.", "No drug with that name."));
            t.setTextColor(Theme.faint(this));
            t.setTextSize(13);
            t.setPadding(0, Ui.dp(this, 14), 0, 0);
            results.addView(t);
        }
    }
}
