package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The ☰ drawer: the same groups, names and order as the site, drawn in the app's own style.
 * Each row is a numbered card, two per line, under a lime group heading.
 */
public class MenuActivity extends BaseActivity {

    /** group title, then the entries in the site's order */
    private static final String[][] GROUPS = {
        {"تحميل التطبيق", "تطبيق أندرويد (APK)", "ويندوز"},
        {"بنك الأسئلة والامتحانات", "بنك الأسئلة", "امتحان تجريبي"},
        {"الحساب", "حسابي", "المزامنة بين الأجهزة", "قيّم التطبيق"},
        {"المواد والمذاكرة", "المواد", "الموديولات", "الراوندات / الكلينيكال", "الامتياز", "البطاقات",
                "خطة المذاكرة", "القيم المرجعية للتحاليل", "المفضلة", "البحث الطبي"},
        {"أدوات ومزايا", "الأدوية", "ترجمة طبية", "ECG والأشعة", "تشريح 3D", "الأمراض", "الحاسبات الطبية",
                "التحديثات والألعاب", "كورس الإنجليزية", "كورس الألمانية", "استيراد ملفات", "المساعد الذكي",
                "نماذج الذكاء", "تقدمك", "تسبيت التطبيق", "أوصي الصور", "خريطة ذهنية", "النسخ الاحتياطي",
                "الموقع والبود"},
        {"", "المكتبة", "بحث الأدوية", "مؤقت المذاكرة", "المكتبة المنظمة (PDF)", "جداول مقارنة",
                "حالة اليوم", "فيديوهات الدروس", "المعادلة الأمريكية"},
        {"القرآن والسنة", "القرآن الكريم", "حفظ القرآن", "مواقيت الصلاة والقبلة", "القراءات العشر",
                "القرآن صوتي", "التجويد", "مكتبة الحديث", "مكتبة التفسير", "قصص الأنبياء",
                "فيديوهات سكينة", "قصص رعب", "دروس القرآن والتجويد"},
        {"المظهر", "تغيير الشكل"},
        {"أدوات إضافية", "استوديو الفيديو", "أدوات الملفات (PDF وصور)", "دليل الأدوية المصرية", "صانع الاستيكر"},
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_menu);
        Ui.header(this, getString(R.string.menu_title), getString(R.string.menu_sub), true);
        Ui.bottomNav(this, "home");

        LinearLayout list = (LinearLayout) findViewById(R.id.menu_list);
        for (int g = 0; g < GROUPS.length; g++) {
            String[] group = GROUPS[g];
            if (group[0].length() > 0) heading(list, group[0]);
            // two cards per line; a lone card in an odd group is centred, so no line ends in an empty square
            int n = group.length - 1;
            for (int i = 1; i <= n; i += 2) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                boolean lone = i + 1 > n;
                if (lone) row.addView(spacer());
                TextView c = card(group[i]);
                if (lone) {
                    LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) c.getLayoutParams();
                    lp.weight = 2f;
                    c.setLayoutParams(lp);
                }
                row.addView(c);
                if (lone) row.addView(spacer());
                else row.addView(card(group[i + 1]));
                list.addView(row);
            }
        }
        footer(list);
    }

    private View spacer() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    private void heading(LinearLayout list, String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextColor(Theme.accent(this));
        h.setTextSize(12);
        h.setTypeface(Theme.display(this));
        h.setPadding(Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 8));
        list.addView(h);
    }

    private TextView card(final String name) {
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(14);
        t.setTextColor(Theme.text(this));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setLineSpacing(0, 1.25f);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16));
        t.setBackground(Theme.card(this));
        t.setMinHeight(Ui.dp(this, 72));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { open(name); }
        });
        return t;
    }

    private void footer(LinearLayout list) {
        TextView f = new TextView(this);
        String v;
        try {
            v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            v = "";
        }
        f.setText("MYE_N v" + v + " \u00b7 " + getString(R.string.offline) + " \u00b7 ");
        f.append(getString(R.string.foot_update));
        f.setTextColor(Theme.faint(this));
        f.setTextSize(11);
        f.setPadding(Ui.dp(this, 18), Ui.dp(this, 22), Ui.dp(this, 18), Ui.dp(this, 26));
        f.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) { startActivity(new Intent(MenuActivity.this, UpdateActivity.class)); }
        });
        list.addView(f);
    }

    private void go(Class<?> c) {
        startActivity(new Intent(this, c));
    }

    private void open(String name) {
        if (name.equals("تطبيق أندرويد (APK)")) { go(UpdateActivity.class); return; }
        if (name.equals("بنك الأسئلة")) { go(BankActivity.class); return; }
        if (name.equals("امتحان تجريبي")) { bank("exam"); return; }
        if (name.equals("حسابي") || name.equals("المزامنة بين الأجهزة") || name.equals("تقدمك")
                || name.equals("النسخ الاحتياطي")) { go(AccountActivity.class); return; }
        if (name.equals("المواد")) { go(AllSubjectsActivity.class); return; }
        if (name.equals("الموديولات")) { section("bms"); return; }
        if (name.equals("الراوندات / الكلينيكال")) { section("rounds"); return; }
        if (name.equals("الامتياز")) { section("intern"); return; }
        if (name.equals("البطاقات")) { go(PracticalActivity.class); return; }
        if (name.equals("خطة المذاكرة")) { go(PlanActivity.class); return; }
        if (name.equals("المفضلة")) { go(FavoritesActivity.class); return; }
        if (name.equals("البحث الطبي")) { go(MedSearchActivity.class); return; }
        if (name.equals("الأدوية") || name.equals("بحث الأدوية") || name.equals("دليل الأدوية المصرية")) { go(DrugsActivity.class); return; }
        if (name.equals("ECG والأشعة")) { go(EcgActivity.class); return; }
        if (name.equals("تشريح 3D")) { go(AtlasActivity.class); return; }
        if (name.equals("الحاسبات الطبية")) { go(CalcActivity.class); return; }
        if (name.equals("التحديثات والألعاب")) { go(GamesActivity.class); return; }
        if (name.equals("خريطة ذهنية")) { go(MindMapActivity.class); return; }
        if (name.equals("المكتبة") || name.equals("المكتبة المنظمة (PDF)")) { go(LibraryActivity.class); return; }
        if (name.equals("مؤقت المذاكرة")) { go(TimerActivity.class); return; }
        if (name.equals("القرآن الكريم") || name.equals("مكتبة التفسير")) { go(QuranActivity.class); return; }
        if (name.equals("حفظ القرآن")) { quran("hifz"); return; }
        if (name.equals("مواقيت الصلاة والقبلة")) { go(PrayerActivity.class); return; }
        if (name.equals("القراءات العشر") || name.equals("القرآن صوتي")) { go(QiraatActivity.class); return; }
        if (name.equals("التجويد") || name.equals("دروس القرآن والتجويد")) { go(TajweedActivity.class); return; }
        if (name.equals("مكتبة الحديث")) { go(HadithActivity.class); return; }
        if (name.equals("تغيير الشكل")) { go(SettingsActivity.class); return; }
        if (name.equals("القيم المرجعية للتحاليل")) { go(ReferenceActivity.class); return; }
        if (name.equals("جداول مقارنة")) { go(CompareActivity.class); return; }
        if (name.equals("حالة اليوم")) { go(CaseActivity.class); return; }
        if (name.equals("المعادلة الأمريكية")) { go(MatchActivity.class); return; }
        if (name.equals("استيراد ملفات") || name.equals("أدوات الملفات (PDF وصور)")) { go(ImportActivity.class); return; }
        if (name.equals("تسبيت التطبيق")) { go(PinActivity.class); return; }
        if (name.equals("أوصي الصور")) { go(ShareActivity.class); return; }
        if (name.equals("قيّم التطبيق")) { go(RateActivity.class); return; }
        if (name.equals("كورس الإنجليزية")) { course("en"); return; }
        if (name.equals("كورس الألمانية")) { course("de"); return; }
        if (name.equals("ترجمة طبية")) { glossary("terms"); return; }
        if (name.equals("الأمراض")) { glossary("disease"); return; }
        if (name.equals("استوديو الفيديو")) { go(VideoStudioActivity.class); return; }
        if (name.equals("صانع الاستيكر")) { go(StickerActivity.class); return; }
        if (name.equals("ويندوز")) { go(WindowsActivity.class); return; }
        if (name.equals("الموقع والبود")) { link(name, Links.PODCAST); return; }
        if (name.equals("فيديوهات الدروس")) { catalog("lessons"); return; }
        if (name.equals("فيديوهات سكينة")) { catalog("sakina"); return; }
        if (name.equals("قصص رعب")) { catalog("drama"); return; }
        if (name.equals("قصص الأنبياء")) { catalog("prophets"); return; }
        if (name.equals("المساعد الذكي") || name.equals("نماذج الذكاء")) { link(name, Links.ASSISTANT); return; }
        startActivity(SoonActivity.intent(this, name, getString(R.string.soon_body)));
    }

    private void bank(String mode) {
        Intent i = new Intent(this, BankActivity.class);
        i.putExtra(BankActivity.MODE, mode);
        startActivity(i);
    }

    private void quran(String mode) {
        Intent i = new Intent(this, QuranActivity.class);
        i.putExtra(QuranActivity.MODE, mode);
        startActivity(i);
    }

    private void catalog(String mode) {
        Intent i = new Intent(this, CatalogActivity.class);
        i.putExtra(CatalogActivity.MODE, mode);
        startActivity(i);
    }

    private void glossary(String mode) {
        Intent i = new Intent(this, GlossaryActivity.class);
        i.putExtra(GlossaryActivity.MODE, mode);
        startActivity(i);
    }

    private void link(String title, String url) {
        Intent i = new Intent(this, LinkActivity.class);
        i.putExtra(LinkActivity.TITLE_AR, title);
        i.putExtra(LinkActivity.TITLE_EN, title);
        i.putExtra(LinkActivity.URL, url);
        startActivity(i);
    }

    private void course(String track) {
        Intent i = new Intent(this, CourseActivity.class);
        i.putExtra(CourseActivity.TRACK, track);
        startActivity(i);
    }

    private void section(String id) {
        Intent i = new Intent(this, SubjectsActivity.class);
        i.putExtra("section", id);
        startActivity(i);
    }
}
