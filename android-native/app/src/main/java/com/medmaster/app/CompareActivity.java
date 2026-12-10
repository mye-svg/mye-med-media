package com.medmaster.app;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The comparison tables students keep asking for: one card per table, one line per drug. */
public class CompareActivity extends BaseActivity {

    private static final String[][] TABLES = {
        {"مضادات الالتهاب غير الستيرويدية (NSAIDs)",
            "إيبوبروفين | 400–600 mg كل 6–8 س | 2 س | أقل خطر على المعدة من الديكلوفيناك، مناسب للأطفال",
            "ديكلوفيناك | 50 mg كل 8 س | 1–2 س | الأقوى في الألم الالتهابي، أعلى خطر معدي وقلبي",
            "نابروكسين | 250–500 mg كل 12 س | 12–17 س | الأطول مفعولاً، مناسب للألم المزمن",
            "كيتورولاك | 10–30 mg كل 6 س | 4–6 س | حقن فقط للألم الحاد، لا يزيد عن 5 أيام",
            "سيليكوكسيب | 100–200 mg كل 12 س | 11 س | أقل نزيف معدي، ممنوع في أمراض القلب"},
        {"المضادات الحيوية — العائلات",
            "البنسلينات | أموكسيسيلين، بنزيل بنسلين | موجبة الغرام وبعض السالبة | حساسية، طفح في EBV",
            "السيفالوسبورينات | سيفترياكسون، سيفيكسيم | واسعة، الجيل الثالث يعبر السائل النخاعي | تجنبها مع حساسية بنسلين شديدة",
            "الماكروليدات | أزيثرومايسين، كلاريثرومايسين | اللانمطية (Mycoplasma) وLegionella | إطالة QT",
            "الكينولونات | سيبروفلوكساسين، ليفوفلوكساسين | سالبة الغرام قوية | التهاب أوتار، ممنوعة في الحمل والأطفال",
            "الأمينوجليكوزيدات | جنتاميسين، أميكاسين | سالبة الغرام الهوائية | سمية كلوية وسمعية، متابعة المستوى"},
        {"الأنسولين",
            "سريع المفعول | ليزبرو / أسبارت | 10–15 دقيقة | القمة 1–2 س | المدة 3–5 س",
            "قصير المفعول | ريجولار (R) | 30 دقيقة | القمة 2–4 س | المدة 6–8 س",
            "متوسط المفعول | NPH | 1–2 س | القمة 4–12 س | المدة 14–24 س",
            "طويل المفعول | جلارجين / ديتيمير | 1–2 س | بلا قمة واضحة | المدة 20–24 س",
            "فائق الطول | ديجلوديك | 30–90 دقيقة | بلا قمة | أكثر من 42 س"},
        {"خافضات الضغط",
            "ACE inhibitors | إينالابريل، ليزينوبريل | تثبيط تحويل أنجيوتنسين II | كحة جافة، فرط بوتاسيوم، ممنوعة في الحمل",
            "ARBs | لوسارتان، فالسارتان | حجب مستقبلات AT1 | أقل كحة، نفس تحذير الحمل",
            "حاصرات بيتا | بيسوبرولول، ميتوبرولول | تقليل معدل القلب والقوة | بطء القلب، لا توقفها فجأة",
            "حاصرات الكالسيوم | أملوديبين، فيراباميل | توسيع الأوعية | تورم القدمين (أملوديبين)",
            "مدرات الثيازيد | هيدروكلوروثيازيد | فقد صوديوم وماء | نقص بوتاسيوم وصوديوم، ارتفاع حمض اليوريك"}
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "جداول مقارنة", "Comparison tables"),
                S.t(this, "الأدوية والجرعات في جدول واحد", "drugs side by side"), true);
        host.addView(Blocks.p(this, S.t(this,
                "الجرعات المكتوبة هي جرعات البالغين الشائعة، والمرجع هو نشرة الدواء. راجع المريض ووظائف كليته وكبده قبل ما تحدد.",
                "Doses are common adult ones and the leaflet is the reference. Check the patient, kidneys and liver before deciding.")));
        for (int t = 0; t < TABLES.length; t++) {
            String[] table = TABLES[t];
            host.addView(Blocks.h2(this, table[0]));
            for (int r = 1; r < table.length; r++) {
                LinearLayout card = Blocks.card(this);
                String[] cells = table[r].split(" \\| ");
                TextView name = new TextView(this);
                name.setText(cells[0]);
                name.setTextColor(Theme.text(this));
                name.setTextSize(14);
                name.setTypeface(Theme.display(this));
                card.addView(name);
                for (int c = 1; c < cells.length; c++) {
                    TextView v = Blocks.p(this, cells[c]);
                    v.setTextColor(c == cells.length - 1 ? Theme.faint(this) : Theme.dim(this));
                    card.addView(v);
                }
                host.addView(card);
            }
        }
    }
}
