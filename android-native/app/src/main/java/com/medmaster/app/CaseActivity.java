package com.medmaster.app;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/** A clinical case a day: one vignette, the question, then the answer with why. */
public class CaseActivity extends BaseActivity {

    private static final String[][] CASES = {
        {"عسر هضم", "شاب ٢٢ سنة عنده ألم متكرر أعلى البطن، من غير علامات إنذار أو عوامل خطر خاصة لسرطان المعدة.",
            "إيه الفحص الأول اللي الإرشادات بتقترحه للحالة دي؟", "اختبار غير تدخلي لجرثومة المعدة (H. pylori).",
            "إرشادات ACG/CAG بتوصي بالاختبار غير التدخلي في عسر الهضم للي أقل من ٦٠ سنة. عوامل الخطر والأعراض غير المعتادة ممكن تغيّر التقييم.",
            "ACG/CAG · Dyspepsia guideline, statement 3", "https://journals.lww.com/ajg/fulltext/2017/07000/ACG_and_CAG_Clinical_Guideline__Management_of.10.aspx"},
        {"ضعف مفاجئ", "مريضة ٦٥ سنة، بدأ عندها من ٤٠ دقيقة ضعف في الذراع والوجه على ناحية واحدة مع صعوبة في الكلام.",
            "إيه الحالة اللي لازم ناخدها في الاعتبار؟", "سكتة دماغية محتملة. دي حالة طوارئ.",
            "ضعف مفاجئ في ناحية واحدة وصعوبة الكلام من علامات السكتة الدماغية. لو ده حصل في الواقع، اتصل بالطوارئ فوراً حتى لو الأعراض اختفت.",
            "CDC · Signs and symptoms of stroke", "https://www.cdc.gov/stroke/signs-symptoms/"}
    };

    private static final String KEY = "case_day_answered";
    private int index;
    private LinearLayout host;
    private boolean revealed;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        Calendar c = Calendar.getInstance();
        int day = c.get(Calendar.DAY_OF_YEAR) + c.get(Calendar.YEAR);
        index = Math.abs(day) % CASES.length;
        SharedPreferences sp = getSharedPreferences("mye", 0);
        revealed = sp.getBoolean(KEY + index, false);
        draw();
    }

    private void draw() {
        host.removeAllViews();
        final String[] k = CASES[index];
        Ui.header(this, S.t(this, "حالة اليوم", "Case of the day"),
                S.t(this, "حالة ", "case ") + Bidi.wrap((index + 1) + " / " + CASES.length), true);
        host.addView(Blocks.h2(this, k[0]));
        host.addView(Blocks.p(this, k[1]));
        LinearLayout q = Blocks.card(this);
        TextView qt = new TextView(this);
        qt.setText(k[2]);
        qt.setTextColor(Theme.accent(this));
        qt.setTextSize(14);
        qt.setTypeface(Theme.display(this));
        q.addView(qt);
        host.addView(q);

        if (revealed) {
            host.addView(Blocks.h2(this, S.t(this, "الإجابة", "Answer")));
            host.addView(Blocks.mono(this, k[3]));
            host.addView(Blocks.p(this, k[4]));
            SourceButton.add(this, host, k[5], k[6]);
            host.addView(Blocks.btn(this, S.t(this, "حالة تانية", "Another case"), false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    index = (index + 1) % CASES.length;
                    revealed = getSharedPreferences("mye", 0).getBoolean(KEY + index, false);
                    draw();
                }
            }));
        } else {
            host.addView(Blocks.btn(this, S.t(this, "وريني الإجابة", "Show the answer"), true, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    revealed = true;
                    getSharedPreferences("mye", 0).edit().putBoolean(KEY + index, true).apply();
                    draw();
                }
            }));
        }
    }
}
