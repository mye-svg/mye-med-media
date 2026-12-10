package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The ☰ drawer, with every group and every entry the live drawer has, in the same order:
 * Get the app, Question bank &amp; exams, Account, Study, Quran &amp; Sunnah, Tools &amp; extras,
 * Appearance, the entries below the divider, and the version footer.
 */
public class MenuActivity extends BaseActivity {

    private static final String[] FLOW = {
        "#mg_getapp", "it_apk", "it_windows",
        "#mg_qbank", "it_qbank", "it_mock",
        "#mg_account", "it_account", "it_sync", "it_rate",
        "#mg_study", "it_subjects", "it_modules", "it_rounds", "it_intern", "it_flash", "it_plan",
        "it_labs", "it_fav", "it_research", "it_library", "it_drugsearch", "it_timer",
        "it_cotd", "it_ctab", "it_orglib", "it_lessonvids",
        "#mg_quran", "it_quran", "it_qhifz", "it_prayer", "it_qiraat", "it_qaudio", "it_tajweed",
        "it_hadith", "it_tafsir", "it_prophets", "it_sakina", "it_horror", "it_qlessons",
        "#mg_tools", "it_drugs", "it_medtrans", "it_ecg", "it_diseases", "it_anat3d", "it_calc",
        "it_games", "it_tgbots", "it_boards", "it_german", "it_english", "it_import", "it_progress",
        "it_aimodels", "it_aichat", "it_mindmap", "it_ospe", "it_install", "it_website", "it_backup",
        "#mg_appearance", "it_appearance",
        "#mg_below", "it_studio", "it_filetools", "it_drugguide", "it_sticker", "it_look"
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_menu);
        Ui.header(this, getString(R.string.menu_title), getString(R.string.menu_sub), true);
        Ui.bottomNav(this, "home");

        LinearLayout list = (LinearLayout) findViewById(R.id.menu_list);
        for (int i = 0; i < FLOW.length; i++) {
            String key = FLOW[i];
            if (key.startsWith("#")) {
                addGroup(list, key.substring(1));
            } else {
                addItem(list, key);
            }
        }
        addFooter(list);
    }

    private int id(String name) {
        return getResources().getIdentifier(name, "string", getPackageName());
    }

    private void addGroup(LinearLayout list, String name) {
        TextView h = new TextView(this);
        h.setText(id(name));
        h.setTextColor(Theme.accent(this));
        h.setTextSize(12);
        h.setTypeface(Theme.display(this));
        h.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 6));
        list.addView(h);
    }

    private void addItem(LinearLayout list, final String name) {
        TextView t = new TextView(this);
        t.setText(id(name));
        t.setTextColor(Theme.text(this));
        t.setTextSize(16);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(this, 18), Ui.dp(this, 15), Ui.dp(this, 18), Ui.dp(this, 15));
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { open(name); }
        });
        list.addView(t);
        View line = new View(this);
        line.setBackgroundColor(Theme.line(this));
        line.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));
        list.addView(line);
    }

    private void addFooter(LinearLayout list) {
        TextView f = new TextView(this);
        String v;
        try {
            v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            v = "";
        }
        f.setText("MYE_N v" + v + " \u00b7 " + getString(R.string.offline) + " \u00b7 ");
        f.append(getString(R.string.foot_update));
        f.append(" \u00b7 ");
        f.append(getString(R.string.it_whatsnew));
        f.setTextColor(Theme.faint(this));
        f.setTextSize(11);
        f.setPadding(Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20));
        f.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) { startActivity(new Intent(MenuActivity.this, UpdateActivity.class)); }
        });
        list.addView(f);
    }

    private void open(String name) {
        if ("it_update".equals(name) || "it_whatsnew".equals(name)) {
            startActivity(new Intent(this, UpdateActivity.class));
            return;
        }
        if ("it_account".equals(name) || "it_sync".equals(name) || "it_rate".equals(name)
                || "it_progress".equals(name) || "it_backup".equals(name)) {
            startActivity(new Intent(this, AccountActivity.class));
            return;
        }
        if ("it_subjects".equals(name)) { startActivity(new Intent(this, AllSubjectsActivity.class)); return; }
        if ("it_modules".equals(name)) { openSection("bms"); return; }
        if ("it_rounds".equals(name)) { openSection("rounds"); return; }
        if ("it_intern".equals(name)) { openSection("intern"); return; }
        if ("it_flash".equals(name)) { startActivity(new Intent(this, PracticalActivity.class)); return; }
        if ("it_apk".equals(name) || "it_install".equals(name)) { startActivity(new Intent(this, UpdateActivity.class)); return; }
        if ("it_qbank".equals(name)) { bank("cards"); return; }
        if ("it_mock".equals(name)) { bank("exam"); return; }
        if ("it_fav".equals(name)) { startActivity(new Intent(this, FavoritesActivity.class)); return; }
        if ("it_quran".equals(name) || "it_tafsir".equals(name)) { startActivity(new Intent(this, QuranActivity.class)); return; }
        if ("it_qhifz".equals(name)) {
            Intent i = new Intent(this, QuranActivity.class);
            i.putExtra(QuranActivity.MODE, "hifz");
            startActivity(i);
            return;
        }
        if ("it_qiraat".equals(name) || "it_qaudio".equals(name)) { startActivity(new Intent(this, QiraatActivity.class)); return; }
        if ("it_tajweed".equals(name)) { startActivity(new Intent(this, TajweedActivity.class)); return; }
        if ("it_hadith".equals(name)) { startActivity(new Intent(this, HadithActivity.class)); return; }
        if ("it_prayer".equals(name)) { startActivity(new Intent(this, PrayerActivity.class)); return; }
        if ("it_calc".equals(name)) { startActivity(new Intent(this, CalcActivity.class)); return; }
        if ("it_ecg".equals(name)) { startActivity(new Intent(this, EcgActivity.class)); return; }
        if ("it_mindmap".equals(name)) { startActivity(new Intent(this, MindMapActivity.class)); return; }
        if ("it_timer".equals(name)) { startActivity(new Intent(this, TimerActivity.class)); return; }
        if ("it_library".equals(name) || "it_orglib".equals(name)) { startActivity(new Intent(this, LibraryActivity.class)); return; }
        if ("it_ospe".equals(name)) { startActivity(new Intent(this, OspeActivity.class)); return; }
        if ("it_games".equals(name)) { startActivity(new Intent(this, GamesActivity.class)); return; }
        if ("it_research".equals(name)) { startActivity(new Intent(this, MedSearchActivity.class)); return; }
        if ("it_plan".equals(name)) { startActivity(new Intent(this, PlanActivity.class)); return; }
        if ("it_anat3d".equals(name)) { startActivity(new Intent(this, AnatomyActivity.class)); return; }
        if ("it_drugs".equals(name) || "it_drugsearch".equals(name) || "it_drugguide".equals(name)) {
            startActivity(new Intent(this, DrugsActivity.class));
            return;
        }
        if ("it_tgbots".equals(name)) { startActivity(new Intent(this, TelegramActivity.class)); return; }
        if ("it_appearance".equals(name) || "it_look".equals(name)) {
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        startActivity(SoonActivity.intent(this, getString(id(name)), getString(R.string.soon_body)));
    }

    private void bank(String mode) {
        Intent i = new Intent(this, BankActivity.class);
        i.putExtra(BankActivity.MODE, mode);
        startActivity(i);
    }

    private void openSection(String id) {
        Intent i = new Intent(this, SubjectsActivity.class);
        i.putExtra("section", id);
        startActivity(i);
    }
}
