package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The ☰ sheet of the old app, as a native screen: every group and every entry it had. */
public class MenuActivity extends BaseActivity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_menu);
        Ui.header(this, getString(R.string.menu_title), getString(R.string.menu_sub), true);
        Ui.bottomNav(this, "home");

        LinearLayout list = (LinearLayout) findViewById(R.id.menu_list);

        addGroup(list, R.string.mg_qbank);
        addItem(list, R.string.mi_qbank, R.string.mi_qbank_body);
        addItem(list, R.string.mi_mock, R.string.mi_mock_body);

        addGroup(list, R.string.mg_account);
        addItem(list, R.string.mi_account, 0);
        addItem(list, R.string.mi_sync, R.string.mi_sync_body);
        addItem(list, R.string.mi_rate, R.string.mi_rate_body);

        addGroup(list, R.string.mg_study);
        addItem(list, R.string.mi_subjects, 0);
        addItem(list, R.string.mi_modules, 0);
        addItem(list, R.string.mi_rounds, 0);
        addItem(list, R.string.mi_intern, 0);
        addItem(list, R.string.mi_cards, R.string.mi_cards_body);
        addItem(list, R.string.mi_plan, R.string.mi_plan_body);
        addItem(list, R.string.mi_labs, R.string.mi_labs_body);
        addItem(list, R.string.mi_fav, R.string.mi_fav_body);
        addItem(list, R.string.mi_research, R.string.mi_research_body);
        addItem(list, R.string.mi_library, R.string.mi_library_body);
        addItem(list, R.string.mi_drugsearch, R.string.mi_drugsearch_body);
        addItem(list, R.string.mi_timer, R.string.mi_timer_body);
        addItem(list, R.string.mi_cotd, R.string.mi_cotd_body);
        addItem(list, R.string.mi_ctab, R.string.mi_ctab_body);

        addGroup(list, R.string.mg_quran);
        addItem(list, R.string.mi_quran, R.string.mi_quran_body);
        addItem(list, R.string.mi_qhub, R.string.mi_qhub_body);
        addItem(list, R.string.mi_prayer, R.string.mi_prayer_body);
        addItem(list, R.string.mi_readings, R.string.mi_readings_body);
        addItem(list, R.string.mi_qaudio, R.string.mi_qaudio_body);
        addItem(list, R.string.mi_tajweed, R.string.mi_tajweed_body);
        addItem(list, R.string.mi_hadith, R.string.mi_hadith_body);
        addItem(list, R.string.mi_tafsir, R.string.mi_tafsir_body);

        addGroup(list, R.string.mg_tools);
        addItem(list, R.string.mi_drugs, R.string.mi_drugs_body);
        addItem(list, R.string.mi_medtrans, R.string.mi_medtrans_body);
        addItem(list, R.string.mi_ecg, R.string.mi_ecg_body);
        addItem(list, R.string.mi_dis, R.string.mi_dis_body);
        addItem(list, R.string.mi_anat3d, R.string.mi_anat3d_body);
        addItem(list, R.string.mi_calc, R.string.mi_calc_body);
        addItem(list, R.string.mi_games, R.string.mi_games_body);
        addItem(list, R.string.mi_backup, R.string.mi_backup_body);
        addItem(list, R.string.mi_update, 0);
    }

    private void addGroup(LinearLayout list, int titleRes) {
        TextView h = new TextView(this);
        h.setText(titleRes);
        h.setTextColor(Theme.accent(this));
        h.setTextSize(12);
        h.setTypeface(Theme.display(this));
        h.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 6));
        list.addView(h);
    }

    private void addItem(LinearLayout list, final int titleRes, final int bodyRes) {
        TextView t = new TextView(this);
        t.setText(titleRes);
        t.setTextColor(Theme.text(this));
        t.setTextSize(16);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { open(titleRes, bodyRes); }
        });
        list.addView(t);
        View line = new View(this);
        line.setBackgroundColor(Theme.line(this));
        line.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));
        list.addView(line);
    }

    private void open(int titleRes, int bodyRes) {
        if (titleRes == R.string.mi_update) { startActivity(new Intent(this, UpdateActivity.class)); return; }
        if (titleRes == R.string.mi_account || titleRes == R.string.mi_sync || titleRes == R.string.mi_rate) {
            startActivity(new Intent(this, AccountActivity.class)); return;
        }
        if (titleRes == R.string.mi_subjects) { startActivity(new Intent(this, AllSubjectsActivity.class)); return; }
        if (titleRes == R.string.mi_modules) { openSection("bms"); return; }
        if (titleRes == R.string.mi_rounds) { openSection("rounds"); return; }
        if (titleRes == R.string.mi_intern) { openSection("intern"); return; }
        String title = getString(titleRes);
        String body = bodyRes == 0 ? getString(R.string.soon_body) : getString(bodyRes);
        startActivity(SoonActivity.intent(this, title, body));
    }

    private void openSection(String id) {
        Intent i = new Intent(this, SubjectsActivity.class);
        i.putExtra("section", id);
        startActivity(i);
    }
}
