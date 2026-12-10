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
        {"ألم شرسوفي", "شاب 22 سنة، ألم حارق في وسط البطن بيزيد بالصيام ويخف بالأكل، وصحي مرة الفجر من الألم. مفيش قيء دموي ومفيش نقص وزن.",
            "إيه أفضل تحليل أول؟", "المزرعة أو مستضد H. pylori في البراز، أو اختبار النفس باليوريا.",
            "الصورة دي قرحة إثني عشرية نمطية. السبب الأشهر H. pylori، ولازم نشخصه قبل العلاج الثلاثي."},
        {"ضعف مفاجئ", "ست 65 سنة، ضعف في الجانب الأيمن وبؤبؤة الفم مال للشمال، بدأ قبل 40 دقيقة. الضغط 180/100.",
            "إيه أول خطوة في الطوارئ؟", "أشعة مقطعية على المخ بدون صبغة لاستبعاد النزيف، ثم تفعيل مسار الجلطة.",
            "نافذة إعطاء منشط البلازمينوجين 4.5 ساعة من البداية. لازم نستبعد النزيف بالأشعة قبل أي حاجة."},
        {"ألم صدري", "رجل 55 سنة مدخن، ألم ضاغط خلف القص من 30 دقيقة، عرق بارد، ارتفاع ST في II و III و aVF.",
            "إيه التشخيص والخطوة الفورية؟", "احتشاء حاد في الجدار السفلي (STEMI). أسبرين 300 mg مضغ + تحويل فوري لقسطرة.",
            "الجدار السفلي غالباً بسبب الشريان التاجي الأيمن. خلي بالك من النترات لو فيه احتشاء بطين أيمن."},
        {"طفل بيسيل لعابه", "طفل 3 سنين، حمى 39، بيسيل لعابه كتير، رافض الأكل، صوته مكتوم ومفيش كحة.",
            "إيه التصرف الصح؟", "التهاب لسان المزمار. ممنوع نكشف على الزور، ونجهز مجرى هواء آمن في غرفة العمليات.",
            "السيلان مع عدم وجود كحة علامة خطر. أي محاولة لكشف الزور ممكن تسد مجرى الهواء."},
        {"حرقان بول", "بنت 24 سنة، حرقان بول وتكرار من يومين، مفيش حمى ولا ألم في الخاصرة.",
            "إيه العلاج المناسب؟", "نتروفورانتوين 100 mg كل 12 ساعة لمدة 5 أيام.",
            "التهاب مثانة بسيط في بنت مش حامل. لو فيه حمى أو ألم خاصرة يبقى التهاب حوض كلوي ويحتاج مزرعة."},
        {"سعال دموي", "رجل 60 سنة مدخن 40 علبة/سنة، كحة من شهرين، دم مع البلغم ونقص وزن 6 كيلو.",
            "إيه الترتيب التشخيصي؟", "أشعة صدر أولاً، ثم مقطعية بالصبغة ومنظار شعبي مع عينة.",
            "السرطان الرئوي لازم يبقى أول احتمال في مدخن بأعراض إنذارية زي ده."},
        {"تنفس عميق", "طفل 12 سنة، سكري جديد، تنفس عميق سريع، رائحة أسيتون، سكر 480 mg/dL.",
            "إيه العلاج؟", "سوائل وريدية + أنسولين وريدي مستمر + متابعة البوتاسيوم كل ساعة.",
            "الحماض الكيتوني. البوتاسيوم بيقع بسرعة مع الأنسولين، فنقيسه قبل وأثناء العلاج."},
        {"رقبة متضخمة", "بنت 30 سنة، تضخم بالغدة الدرقية، رجفة في الإيد، نقص وزن 8 كيلو، تسارع قلب 112.",
            "إيه التشخيص؟", "فرط نشاط الغدة الدرقية (داء جريفز).",
            "التشخيص بـ TSH منخفض مع T4 حر مرتفع، والأجسام المضادة لمستقبل TSH تؤكد جريفز."},
        {"احتباس بول", "رجل 70 سنة، مش قادر يبول من 12 ساعة، ألم أسفل البطن، بروستاتا متضخمة في الفحص.",
            "إيه الخطوة الفورية؟", "قسطرة بول فورية ثم حاصر ألفا (تامسولوسين).",
            "تضخم البروستاتا الحميد مع احتباس حاد. القسطرة بتريح المريض وبتمنع ضرر الكلى."},
        {"طفل بيرفض الرضاعة", "طفل 8 شهور، إسهال مائي 8 مرات، عين غايبة، رفض الرضاعة، مفيش دم في البراز.",
            "إيه الخطة؟", "محلول معالجة الجفاف بالفم (ORS) على خطة B، ورضاعة مستمرة، ومتابعة الوزن.",
            "الجفاف المتوسط بيتعالج بـ ORS. المحاليل الوريدية للحالات الشديدة أو اللي مش بتشرب."}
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
                S.t(this, "حالة ", "case ") + (index + 1) + " / " + CASES.length, true);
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
