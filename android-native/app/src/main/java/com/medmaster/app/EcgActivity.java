package com.medmaster.app;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** ECG reading help: type the intervals, get the rate, the QTc and the abnormal findings. */
public class EcgActivity extends BaseActivity {

    private LinearLayout host;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "تفسير ECG", "ECG read"), S.t(this, "معدل · فترات · محور", "rate · intervals · axis"), true);

        final EditText hr = field(S.t(this, "معدل النبض (نبضة/دقيقة)", "Heart rate (bpm)"), "75");
        final EditText pr = field(S.t(this, "PR (ms)", "PR (ms)"), "160");
        final EditText qrs = field(S.t(this, "QRS (ms)", "QRS (ms)"), "90");
        final EditText qt = field(S.t(this, "QT (ms)", "QT (ms)"), "400");
        final EditText axis = field(S.t(this, "المحور (درجة)", "Axis (degrees)"), "60");

        final TextView out = new TextView(this);
        out.setTextSize(15);
        out.setTextColor(Theme.accent(this));
        out.setLineSpacing(0, 1.5f);
        out.setPadding(0, Ui.dp(this, 18), 0, 0);

        TextView go = new TextView(this);
        go.setText(S.t(this, "اقرأ", "Read"));
        go.setGravity(Gravity.CENTER);
        go.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
        Theme.primary(go);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 18);
        go.setLayoutParams(lp);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                double h = num(hr, 75), p = num(pr, 160), q = num(qrs, 90), t = num(qt, 400), a = num(axis, 60);
                double rr = 60.0 / Math.max(1, h);
                double qtc = t / Math.sqrt(rr);
                StringBuilder sb = new StringBuilder();
                sb.append(S.t(EcgActivity.this, "المعدل: ", "Rate: ")).append(String.format(Locale.US, "%.0f", h)).append(" bpm");
                sb.append(h < 60 ? "  ·  " + S.t(EcgActivity.this, "بطء", "bradycardia") : h > 100 ? "  ·  " + S.t(EcgActivity.this, "تسارع", "tachycardia") : "  ·  " + S.t(EcgActivity.this, "طبيعي", "normal"));
                sb.append("\nQTc: ").append(String.format(Locale.US, "%.0f", qtc)).append(" ms")
                        .append(qtc > 500 ? "  ·  " + S.t(EcgActivity.this, "ممدد بشدة", "severely prolonged")
                                : qtc > 450 ? "  ·  " + S.t(EcgActivity.this, "ممدد", "prolonged") : "  ·  " + S.t(EcgActivity.this, "طبيعي", "normal"));
                sb.append("\nPR: ").append(String.format(Locale.US, "%.0f", p)).append(" ms")
                        .append(p > 200 ? "  ·  " + S.t(EcgActivity.this, "مطول (بلوك من الدرجة الأولى)", "prolonged (first degree block)") : "  ·  " + S.t(EcgActivity.this, "طبيعي", "normal"));
                sb.append("\nQRS: ").append(String.format(Locale.US, "%.0f", q)).append(" ms")
                        .append(q >= 120 ? "  ·  " + S.t(EcgActivity.this, "عريض (اضطراب توصيل أو بطيني)", "wide (conduction or ventricular)") : "  ·  " + S.t(EcgActivity.this, "ضيق", "narrow"));
                String ax = a >= -30 && a <= 90 ? S.t(EcgActivity.this, "طبيعي", "normal")
                        : a < -30 ? S.t(EcgActivity.this, "انحراف يسار", "left axis deviation")
                        : S.t(EcgActivity.this, "انحراف يمين", "right axis deviation");
                sb.append("\n").append(S.t(EcgActivity.this, "المحور: ", "Axis: ")).append(ax);
                out.setText(sb.toString());
            }
        });
        host.addView(go);
        host.addView(out);

        head(S.t(this, "قواعد سريعة", "Quick rules"));
        String[] rules = {
                S.t(this, "الموجة P قبل كل QRS = إيقاع جيبي.", "A P wave before every QRS = sinus rhythm."),
                S.t(this, "P غائبة مع QRS غير منتظم = رجفان أذيني.", "No P waves with an irregular QRS = atrial fibrillation."),
                S.t(this, "ST مرتفع في تخصيصان متجاوران = إقفار حاد (STEMI).", "ST elevation in two contiguous leads = acute injury (STEMI)."),
                S.t(this, "QRS عريض + تسارع = فكّر في البطيني.", "Wide QRS + tachycardia = think ventricular."),
                S.t(this, "انقلاب T في تخصيصان متجاوران = إقفار.", "T inversion in two contiguous leads = ischaemia."),
                S.t(this, "PR يطول تدريجيًا حتى تسقط QRS = Wenckebach.", "PR lengthens until a QRS drops = Wenckebach."),
        };
        for (int i = 0; i < rules.length; i++) {
            TextView t = new TextView(this);
            t.setText("• " + rules[i]);
            t.setTextSize(13);
            t.setTextColor(Theme.dim(this));
            t.setLineSpacing(0, 1.5f);
            t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            host.addView(t);
        }
    }

    private void head(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextColor(Theme.accent(this));
        h.setTextSize(11);
        h.setTypeface(Theme.display(this));
        h.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 6));
        host.addView(h);
    }

    private EditText field(String label, String hint) {
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(Theme.faint(this));
        l.setTextSize(12);
        l.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        host.addView(l);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setHint(hint);
        e.setTextSize(16);
        e.setTextColor(Theme.text(this));
        e.setHintTextColor(Theme.faint(this));
        e.setBackgroundColor(Theme.surface(this));
        e.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        host.addView(e);
        return e;
    }

    private static double num(EditText e, double def) {
        try {
            String s = e.getText().toString().trim().replace(',', '.');
            return s.length() == 0 ? def : Double.parseDouble(s);
        } catch (Throwable t) { android.util.Log.w("MYE_ERR", "EcgActivity.java:124: " + t);  return def; }
    }
}
