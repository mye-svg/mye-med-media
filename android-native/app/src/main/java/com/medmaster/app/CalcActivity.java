package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The clinical calculators: a list, then one form per calculator with the result under it. */
public class CalcActivity extends BaseActivity {

    public static final String INDEX = "index";

    private LinearLayout host;
    private Calc[] calcs;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        calcs = Calc.all();
        int idx = getIntent().getIntExtra(INDEX, -1);
        if (idx >= 0 && idx < calcs.length) detail(calcs[idx]); else list();
    }

    private void list() {
        Ui.header(this, S.t(this, "الحاسبات الطبية", "Calculators"), S.n(this, calcs.length) + " " + S.t(this, "حاسبة · أوفلاين", "calculators · offline"), true);
        for (int i = 0; i < calcs.length; i++) {
            final int pos = i;
            TextView t = new TextView(this);
            t.setText(calcs[i].name + "\n" + calcs[i].sub);
            t.setTextSize(16);
            t.setTextColor(Theme.text(this));
            t.setLineSpacing(0, 1.35f);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(CalcActivity.this, CalcActivity.class);
                    i.putExtra(INDEX, pos);
                    startActivity(i);
                }
            });
            host.addView(t);
        }
    }

    private void detail(final Calc c) {
        Ui.header(this, c.name, c.sub, true);
        final EditText[] fields = new EditText[c.labels.length];
        for (int i = 0; i < c.labels.length; i++) {
            TextView l = new TextView(this);
            l.setText(c.labels[i]);
            l.setTextColor(Theme.faint(this));
            l.setTextSize(12);
            l.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
            host.addView(l);

            EditText e = new EditText(this);
            e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            e.setHint(c.hints[i]);
            e.setTextSize(16);
            e.setTextColor(Theme.text(this));
            e.setHintTextColor(Theme.faint(this));
            e.setBackgroundColor(Theme.surface(this));
            e.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            host.addView(e);
            fields[i] = e;
        }

        final TextView out = new TextView(this);
        out.setTextSize(18);
        out.setTextColor(Theme.accent(this));
        out.setTypeface(Theme.display(this));
        out.setPadding(0, Ui.dp(this, 18), 0, 0);
        out.setText(S.t(this, "النتيجة تظهر هنا", "The result shows here"));

        TextView go = new TextView(this);
        go.setText(S.t(this, "احسب", "Calculate"));
        go.setTextSize(15);
        go.setGravity(Gravity.CENTER);
        go.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
        Theme.primary(go);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 18);
        go.setLayoutParams(lp);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                double[] vals = new double[fields.length];
                for (int i = 0; i < fields.length; i++) {
                    String s = fields[i].getText().toString().trim().replace(',', '.');
                    if (s.length() == 0) {
                        out.setText(S.t(CalcActivity.this, "املأ كل الخانات", "Fill every field"));
                        return;
                    }
                    try { vals[i] = Double.parseDouble(s); }
                    catch (Throwable t) {
                        android.util.Log.w("MYE_ERR", "CalcActivity.java:107: " + t);
                        out.setText(S.t(CalcActivity.this, "رقم غير صحيح: ", "Not a number: ") + s);
                        return;
                    }
                }
                out.setText(c.f.run(vals));
            }
        });
        host.addView(go);
        host.addView(out);
    }
}
