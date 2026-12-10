package com.medmaster.app;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The American pathway: the steps, the order, and a rough read on where a score sits. */
public class MatchActivity extends BaseActivity {

    private TextView out;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "المعادلة الأمريكية", "USMLE pathway"),
                S.t(this, "الخطوات والترتيب والدرجة", "steps, order and score"), true);

        host.addView(Blocks.h2(this, S.t(this, "الخطوات بالترتيب", "The steps in order")));
        host.addView(Blocks.mono(this, S.t(this,
                "1 · Step 1 — نجاح/رسوب من 2022، مش بدرجة. بيتاخد بعد سنة أو سنتين من الكلية.\n"
                + "2 · Step 2 CK — بدرجة من 150 لـ 300، وده أهم رقم في التقديم.\n"
                + "3 · OET Medicine أو Step 2 CS سابقاً — إثبات اللغة الإنجليزية (ECFMG).\n"
                + "4 · ECFMG Certificate — بعد استكمال الخطوات والشهادة.\n"
                + "5 · Step 3 — بعد التخرج، وشرط لبعض الولايات للت licensure.\n"
                + "6 · ERAS + Match — التقديم في سبتمبر، النتيجة في مارس.",
                "1 · Step 1 — pass/fail since 2022, no score. Usually after 1 to 2 years of medical school.\n"
                + "2 · Step 2 CK — scored 150 to 300. This is the number programs look at.\n"
                + "3 · OET Medicine (or the old Step 2 CS) — English proficiency for ECFMG.\n"
                + "4 · ECFMG Certificate — after the steps and your degree are verified.\n"
                + "5 · Step 3 — after graduation; some states need it for a licence.\n"
                + "6 · ERAS and the Match — apply in September, results in March.")));

        host.addView(Blocks.h2(this, S.t(this, "اقرأ درجتك", "Read your score")));
        final EditText score = Blocks.input(this, S.t(this, "Step 2 CK — من 150 لـ 300", "Step 2 CK, 150 to 300"), Blocks.inputNumber());
        host.addView(score);
        out = new TextView(this);
        LinearLayout card = Blocks.card(this);
        out.setTextColor(Theme.text(this));
        out.setTextSize(13);
        out.setLineSpacing(0, 1.5f);
        card.addView(out);
        host.addView(card);
        score.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { read(s.toString()); }
        });
        read("");

        host.addView(Blocks.h2(this, S.t(this, "حاجات بتفرق في التقديم", "What else counts")));
        host.addView(Blocks.mono(this, S.t(this,
                "· US clinical experience (USCE) و خطابات توصية أمريكية.\n"
                + "· الأبحاث والنشر، خصوصاً في التخصصات التنافسية.\n"
                + "· سنة التخرج: الفجوة بتتسأل عنها في الإنترفيو.\n"
                + "· عدد البرامج اللي بتقدم لها وترتيبها في قائمة الرغبات.",
                "· US clinical experience and American letters of recommendation.\n"
                + "· Research and publications, especially for competitive specialties.\n"
                + "· Year of graduation: gaps get asked about at interviews.\n"
                + "· How many programs you apply to, and how you rank them.")));
        TextView note = Blocks.p(this, S.t(this,
                "الأرقام دي قراءة تقريبية من بيانات NRMP Charting Outcomes المنشورة، ومش وعد بقبول. القرار بيرجع لبيانات السنة اللي بتقدم فيها.",
                "These bands are a rough read of the published NRMP Charting Outcomes data, not a promise of an interview. The year you apply decides."));
        note.setTextSize(11);
        note.setTextColor(Theme.faint(this));
        host.addView(note);
    }

    private void read(String raw) {
        int v;
        try { v = Integer.parseInt(raw.trim()); } catch (Throwable t) { v = 0; }
        if (raw.trim().length() == 0) {
            out.setText(S.t(this, "اكتب الدرجة وهقولك مكانها فين.", "Type a score and I will place it."));
            return;
        }
        if (v < 150 || v > 300) {
            out.setText(S.t(this, "الدرجة بين 150 و 300.", "The score runs from 150 to 300."));
            return;
        }
        String ar, en;
        if (v >= 250) { ar = "فوق المتوسط بكتير — تنافسي في أغلب التخصصات."; en = "Well above average: competitive for most specialties."; }
        else if (v >= 240) { ar = "فوق المتوسط — مقبول في تخصصات كتير، والتنافسية بتحتاج باقي الملف."; en = "Above average: solid for many specialties, the rest of the file decides the competitive ones."; }
        else if (v >= 230) { ar = "حول المتوسط — ركّز على USCE والتوصيات والخطابات."; en = "Around the average: lean on US experience and letters."; }
        else if (v >= 215) { ar = "تحت المتوسط شوية — وسّع قايمة البرامج وقدّم في تخصصات أقل تنافسية."; en = "A little below average: widen your program list and consider less competitive specialties."; }
        else { ar = "أقل من المتوسط بوضوح — الأفضل تعيد الامتحان قبل ما تقدم."; en = "Clearly below average: retaking before you apply is usually the better move."; }
        out.setText(S.t(this, "الدرجة ", "Score ") + v + "\n" + S.t(this, ar, en));
    }
}
