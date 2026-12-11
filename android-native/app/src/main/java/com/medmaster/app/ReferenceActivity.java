package com.medmaster.app;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Reference ranges for the labs students and interns look up every day. The ranges are the adult
 * ones printed in the sources named at the top of the screen; each lab prints its own, so the
 * screen says that too.
 */
public class ReferenceActivity extends BaseActivity {

    private static final String SOURCE = "https://www.abim.org/media/e2wdwdqu/laboratory-reference-ranges.pdf";

    private static final String[][] DATA = {
        {"صورة الدم الكاملة (CBC)",
            "الهيموجلوبين، الدم | Hemoglobin: \u206612–16 g/dL\u2069 (إناث)؛ \u206614–18 g/dL\u2069 (ذكور)",
            "الهيماتوكريت، الدم | Hematocrit: \u206637–47%\u2069 (إناث)؛ \u206642–50%\u2069 (ذكور)",
            "عدد الكريات البيضاء | Leukocyte count: 4,000–11,000/µL",
            "عدد الصفائح | Platelet count: 150,000–450,000/µL",
            "متوسط حجم الكرية | MCV: 80–98 fL"},
        {"التجلط", "زمن الثرومبوبلاستين الجزئي المنشَّط | aPTT: 25–35 ثانية"},
        {"الكلى والأملاح (المصل)",
            "الكرياتينين | Creatinine: \u20660.50–1.10 mg/dL\u2069 (إناث)؛ \u20660.70–1.30 mg/dL\u2069 (ذكور)",
            "الصوديوم | Sodium: 136–145 mEq/L", "البوتاسيوم | Potassium: 3.5–5.0 mEq/L",
            "الكلوريد | Chloride: 98–106 mEq/L", "البيكربونات | Bicarbonate: 23–28 mEq/L",
            "الكالسيوم | Calcium: 8.6–10.2 mg/dL"},
        {"المصل", "الألبومين | Albumin: 3.5–5.5 g/dL"},
        {"السكر التراكمي", "HbA1c: 4.0–5.6%"},
        {"البول", "الكثافة النوعية | Specific gravity: 1.002–1.030"}
    };

    private LinearLayout host;
    private String query = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "القيم المرجعية للتحاليل", "Lab reference values"),
                S.t(this, "مدى البالغين · بالمصدر", "adult ranges · with source"), true);

        EditText search = Blocks.input(this, S.t(this, "دوّر على تحليل…", "Search a test…"), Blocks.inputNumber() & 0);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { query = s.toString().trim(); render(); }
        });
        host.addView(search);
        TextView src = Blocks.btn(this, "ABIM Laboratory Test Reference Ranges · January 2026", false, v -> {
            try { startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(SOURCE))); }
            catch (android.content.ActivityNotFoundException swallowed) {
                android.util.Log.w("MYE_ERR", "ReferenceActivity.java: no activity for this link: " + swallowed);
                android.widget.Toast.makeText(ReferenceActivity.this,
                        "مفيش متصفح يفتح الرابط ده.", android.widget.Toast.LENGTH_LONG).show();
            }
        });
        src.setTextSize(11);
        src.setTextColor(Theme.faint(this));
        host.addView(src);
        host.addView(Blocks.p(this, S.t(this,
                "قيم تعليمية للبالغين. استخدم المدى المطبوع على تقرير معملك لتفسير النتيجة؛ المدى بيتغيّر حسب طريقة القياس والسياق.",
                "Adult educational examples. Interpret results using the range on the lab report; ranges vary by assay and context.")));
        render();
    }

    private void render() {
        while (host.getChildCount() > 3) host.removeViewAt(3);
        int shown = 0;
        for (int g = 0; g < DATA.length; g++) {
            String[] group = DATA[g];
            boolean groupHit = query.length() == 0 || group[0].contains(query);
            StringBuilder body = new StringBuilder();
            for (int i = 1; i < group.length; i++) {
                if (query.length() == 0 || groupHit || group[i].toLowerCase(java.util.Locale.ROOT).contains(query.toLowerCase(java.util.Locale.ROOT))) {
                    if (body.length() > 0) body.append("\n");
                    body.append("· ").append(Bidi.wrap(group[i]));
                }
            }
            if (body.length() == 0) continue;
            shown++;
            host.addView(Blocks.h2(this, group[0]));
            host.addView(Blocks.mono(this, body.toString()));
        }
        if (shown == 0) host.addView(Blocks.p(this, S.t(this, "مفيش تحليل بالاسم ده. جرّب اسم تاني زي الكرياتينين أو TSH.",
                "No test by that name. Try another, like creatinine or TSH.")));
    }
}
