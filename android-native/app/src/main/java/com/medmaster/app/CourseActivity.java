package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Random;

/** The English and German basics a med student needs on the ward, as cards you flip. */
public class CourseActivity extends BaseActivity {

    public static final String TRACK = "track";

    private static final String[][] EN = {
        {"vital signs", "العلامات الحيوية", "Check the vital signs first."},
        {"history taking", "أخذ التاريخ المرضي", "Start with a full history taking."},
        {"chief complaint", "الشكوى الأساسية", "The chief complaint is chest pain."},
        {"diagnosis", "التشخيص", "The diagnosis is still unclear."},
        {"differential diagnosis", "التشخيص التفريقي", "List the differential diagnosis."},
        {"prognosis", "توقع سير المرض", "The prognosis is good."},
        {"treatment plan", "خطة العلاج", "We agreed on the treatment plan."},
        {"dosage", "الجرعة", "Reduce the dosage in renal failure."},
        {"side effect", "عرض جانبي", "Report any side effect."},
        {"contraindication", "ممنوع الاستخدام", "Pregnancy is a contraindication."},
        {"referral", "تحويل", "Send a referral to cardiology."},
        {"follow-up", "متابعة", "Come for follow-up in two weeks."},
        {"ward round", "مرور الأطباء على المرضى", "The ward round starts at eight."},
        {"discharge", "خروج من المستشفى", "He is fit for discharge."},
        {"informed consent", "موافقة بعد شرح", "Take an informed consent first."},
        {"prescription", "روشتة", "Write the prescription clearly."},
        {"suture", "خياطة", "The wound needs two sutures."},
        {"swelling", "تورم", "There is swelling around the ankle."},
        {"shortness of breath", "ضيق في النفس", "He complains of shortness of breath."},
        {"blood pressure", "ضغط الدم", "Her blood pressure is low."},
        {"complication", "مضاعفة", "Infection is the commonest complication."},
        {"screening", "فحص مبكر", "Screening starts at age forty."}
    };

    private static final String[][] DE = {
        {"der Patient", "المريض", "Der Patient hat Fieber."},
        {"die Untersuchung", "الفحص", "Die Untersuchung war normal."},
        {"der Schmerz", "الألم", "Der Schmerz ist stark."},
        {"das Fieber", "الحمى", "Das Fieber ist hoch."},
        {"der Blutdruck", "ضغط الدم", "Der Blutdruck ist zu hoch."},
        {"die Atmung", "التنفس", "Die Atmung ist ruhig."},
        {"das Herz", "القلب", "Das Herz schlaegt schnell."},
        {"die Lunge", "الرئة", "Die Lunge ist frei."},
        {"die Leber", "الكبد", "Die Leber ist vergroessert."},
        {"die Niere", "الكلى", "Die Niere arbeitet normal."},
        {"das Blut", "الدم", "Wir brauchen eine Blutprobe."},
        {"die Wunde", "الجرح", "Die Wunde muss sauber bleiben."},
        {"die Spritze", "الحقنة", "Der Patient bekommt eine Spritze."},
        {"die Tablette", "القرص", "Nehmen Sie eine Tablette taeglich."},
        {"das Krankenhaus", "المستشفى", "Er ist im Krankenhaus."},
        {"die Notaufnahme", "الطوارئ", "Wir gehen in die Notaufnahme."},
        {"der Arzt", "الطبيب", "Der Arzt kommt gleich."},
        {"die Schwester", "الممرضة", "Die Schwester misst den Puls."},
        {"die Allergie", "الحساسية", "Haben Sie eine Allergie?"},
        {"die Diagnose", "التشخيص", "Die Diagnose ist noch offen."}
    };

    private String[][] deck;
    private String title;
    private LinearLayout host;
    private int at;
    private boolean flipped;
    private final Random rnd = new Random();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        String track = getIntent().getStringExtra(TRACK);
        if ("de".equals(track)) { deck = DE; title = S.t(this, "كورس الألمانية", "German basics"); }
        else { deck = EN; title = S.t(this, "كورس الإنجليزية", "English basics"); }
        draw();
    }

    private void draw() {
        host.removeAllViews();
        Ui.header(this, title, S.t(this, "بطاقة ", "card ") + (at + 1) + S.t(this, " من ", " / ") + deck.length, true);
        final String[] c = deck[at];

        LinearLayout card = Blocks.card(this);
        TextView word = new TextView(this);
        word.setText(c[0]);
        word.setTextColor(Theme.accent(this));
        word.setTextSize(26);
        word.setTypeface(Theme.display(this));
        word.setGravity(Gravity.CENTER);
        word.setPadding(0, Ui.dp(this, 26), 0, Ui.dp(this, 8));
        card.addView(word);

        if (flipped) {
            TextView m = new TextView(this);
            m.setText(c[1]);
            m.setTextColor(Theme.text(this));
            m.setTextSize(17);
            m.setGravity(Gravity.CENTER);
            m.setPadding(0, 0, 0, Ui.dp(this, 6));
            card.addView(m);
            TextView ex = Blocks.p(this, c[2]);
            ex.setGravity(Gravity.CENTER);
            ex.setTextColor(Theme.faint(this));
            ex.setPadding(0, 0, 0, Ui.dp(this, 22));
            card.addView(ex);
        } else {
            TextView hint = Blocks.p(this, S.t(this, "دوس على البطاقة تشوف المعنى", "Tap the card to see the meaning"));
            hint.setGravity(Gravity.CENTER);
            hint.setPadding(0, 0, 0, Ui.dp(this, 34));
            card.addView(hint);
        }
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { flipped = !flipped; draw(); }
        });
        host.addView(card);

        LinearLayout row = Blocks.row(this);
        TextView prev = Blocks.btn(this, S.t(this, "السابق", "Previous"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { at = (at - 1 + deck.length) % deck.length; flipped = false; draw(); }
        });
        TextView next = Blocks.btn(this, S.t(this, "التالي", "Next"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { at = (at + 1) % deck.length; flipped = false; draw(); }
        });
        prev.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        next.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(prev);
        row.addView(next);
        host.addView(row);

        host.addView(Blocks.h2(this, S.t(this, "اختبار سريع", "Quick check")));
        final int correct = rnd.nextInt(deck.length);
        host.addView(Blocks.p(this, S.t(this, "معنى كلمة ", "What does ") + deck[correct][0] + S.t(this, "؟", " mean?")));
        final String[] options = new String[4];
        int slot = rnd.nextInt(4);
        options[slot] = deck[correct][1];
        int filled = 1;
        while (filled < 4) {
            int cand = rnd.nextInt(deck.length);
            if (cand == correct) continue;
            boolean dup = false;
            for (int i = 0; i < 4; i++) if (deck[cand][1].equals(options[i])) dup = true;
            if (dup) continue;
            for (int i = 0; i < 4; i++) {
                if (options[i] == null) { options[i] = deck[cand][1]; filled++; break; }
            }
        }
        for (int i = 0; i < 4; i++) {
            final String opt = options[i];
            final boolean ok = i == slot;
            host.addView(Blocks.btn(this, opt, false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    android.widget.Toast.makeText(CourseActivity.this,
                            ok ? S.t(CourseActivity.this, "صح", "Correct") : S.t(CourseActivity.this, "الإجابة الصح: ", "Answer: ") + deck[correct][1],
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            }));
        }

        host.addView(Blocks.btn(this, S.t(this, "بدّل الكورس", "Switch course"), false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(CourseActivity.this, CourseActivity.class);
                i.putExtra(TRACK, "de".equals(getIntent().getStringExtra(TRACK)) ? "en" : "de");
                startActivity(i);
                finish();
            }
        }));
    }
}
