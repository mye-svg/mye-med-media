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

    private static final String SOURCE = "المصدر: MSD Manual Professional — Reference Ranges؛ Harrison's Principles of Internal Medicine, 21st ed.؛ ومنظمة الصحة العالمية (WHO) للهيموجلوبين. المدى بيختلف شوية من معمل لمعمل، والمدى اللي على تقرير معملك هو المرجع.";

    private static final String[][] DATA = {
        {"صورة الدم الكاملة (CBC)",
            "الهيموجلوبين — 13–17 g/dL (رجال) · 12–15 g/dL (نساء)",
            "الهيماتوكريت — 40–50% (رجال) · 36–46% (نساء)",
            "كريات الدم الحمراء — 4.5–5.9 ×10¹²/L (رجال) · 4.1–5.1 (نساء)",
            "كريات الدم البيضاء — 4–11 ×10⁹/L",
            "النيوتروفيل — 40–75% · الليمفوسيت — 20–45%",
            "الصفائح — 150–400 ×10⁹/L",
            "MCV — 80–100 fL · MCH — 27–32 pg · MCHC — 32–36 g/dL",
            "الريتيكيولوسيت — 0.5–2.5% · ESR — أقل من 15 mm/h (رجال) وأقل من 20 (نساء)"},
        {"التجلط",
            "PT — 11–13.5 ثانية · INR — 0.8–1.2",
            "APTT — 25–35 ثانية",
            "الفايبرينوجين — 200–400 mg/dL",
            "D-dimer — أقل من 500 ng/mL (FEU)"},
        {"الكلى والأملاح",
            "اليوريا — 15–40 mg/dL · الكرياتينين — 0.7–1.3 (رجال) · 0.6–1.1 (نساء) mg/dL",
            "eGFR — أكثر من 90 mL/min/1.73m²",
            "الصوديوم — 135–145 mEq/L · البوتاسيوم — 3.5–5.0 mEq/L",
            "الكلوريد — 98–107 mEq/L · البيكربونات — 22–26 mEq/L",
            "الكالسيوم الكلي — 8.6–10.2 mg/dL · الفوسفات — 2.5–4.5 mg/dL · الماغنيسيوم — 1.7–2.2 mg/dL",
            "حمض اليوريك — 3.5–7.2 mg/dL (رجال) · 2.6–6.0 (نساء)"},
        {"وظائف الكبد",
            "ALT — 7–56 U/L · AST — 10–40 U/L",
            "ALP — 44–147 U/L · GGT — 9–48 U/L",
            "البيليروبين الكلي — 0.3–1.2 mg/dL · المباشر — أقل من 0.3 mg/dL",
            "الألبومين — 3.5–5.0 g/dL · البروتين الكلي — 6.0–8.3 g/dL"},
        {"السكر والدهون",
            "سكر صائم — 70–99 mg/dL · HbA1c — 4.0–5.6%",
            "الكوليسترول الكلي — أقل من 200 mg/dL · LDL — أقل من 100 mg/dL",
            "HDL — أكثر من 40 (رجال) وأكثر من 50 (نساء) mg/dL · الدهون الثلاثية — أقل من 150 mg/dL"},
        {"الغدة الدرقية",
            "TSH — 0.4–4.0 mIU/L",
            "Free T4 — 0.8–1.8 ng/dL · Free T3 — 2.3–4.2 pg/mL"},
        {"غازات الدم (ABG)",
            "pH — 7.35–7.45 · PaCO₂ — 35–45 mmHg · PaO₂ — 80–100 mmHg",
            "HCO₃ — 22–26 mEq/L · SaO₂ — 95–100%"},
        {"الالتهاب والقلب",
            "CRP — أقل من 5 mg/L · hs-CRP — أقل من 1 (خطورة منخفضة) mg/L",
            "Procalcitonin — أقل من 0.1 ng/mL",
            "Troponin I — أقل من 0.04 ng/mL · CK — 30–200 U/L · LDH — 140–280 U/L",
            "BNP — أقل من 100 pg/mL"},
        {"الفيتامينات والحديد",
            "الحديد (Ferritin) — 30–300 ng/mL (رجال) · 15–200 (نساء)",
            "فيتامين B12 — 200–900 pg/mL · الفوليك — 3–17 ng/mL",
            "فيتامين D (25-OH) — 30–100 ng/mL"},
        {"التحليل العام للبول",
            "الكثافة النوعية — 1.005–1.030 · pH — 4.5–8.0",
            "البروتين — أقل من 150 mg/24 ساعة · كرات بيضاء — أقل من 5 في المجال"}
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
        TextView src = Blocks.p(this, SOURCE);
        src.setTextSize(11);
        src.setTextColor(Theme.faint(this));
        host.addView(src);
        render();
    }

    private void render() {
        while (host.getChildCount() > 2) host.removeViewAt(2);
        int shown = 0;
        for (int g = 0; g < DATA.length; g++) {
            String[] group = DATA[g];
            boolean groupHit = query.length() == 0 || group[0].contains(query);
            StringBuilder body = new StringBuilder();
            for (int i = 1; i < group.length; i++) {
                if (query.length() == 0 || groupHit || group[i].contains(query)) {
                    if (body.length() > 0) body.append("\n");
                    body.append("· ").append(group[i]);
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
