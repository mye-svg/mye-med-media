package com.medmaster.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** حسابي: the offline numbers, the tools and the installed version. */
public class AccountActivity extends BaseActivity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_account);
        Ui.header(this, getString(R.string.account_title), getString(R.string.acct_sub), false);
        Ui.bottomNav(this, "account");

        final LinearLayout stats = (LinearLayout) findViewById(R.id.stats);
        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        final RowAdapter ad = new RowAdapter();
        list.setAdapter(ad);

        final Repo repo = Repo.get(this);
        repo.start();
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                int parts = 0, subs = 0;
                for (int i = 0; i < repo.sections().size(); i++) {
                    Repo.Section s = repo.sections().get(i);
                    subs += s.subjects.size();
                    for (int j = 0; j < s.subjects.size(); j++) parts += s.subjects.get(j).parts;
                }
                stats.removeAllViews();
                Ui.stat(AccountActivity.this, stats, repo.sections().size(), getString(R.string.stat_sections));
                Ui.stat(AccountActivity.this, stats, subs, getString(R.string.stat_subjects));
                Ui.stat(AccountActivity.this, stats, parts, getString(R.string.stat_parts));

                List<RowAdapter.Row> rows = new ArrayList<RowAdapter.Row>();
                final boolean in = Auth.signedIn(AccountActivity.this);
                rows.add(new RowAdapter.Row(
                        in ? Auth.email(AccountActivity.this) : "مش داخل بحساب",
                        in ? "الحساب اللي المزامنة شغالة عليه" : "دخول بكود على الإيميل",
                        in ? "خروج" : "دخول",
                        new Runnable() {
                            @Override public void run() {
                                if (in) {
                                    Auth.clear(AccountActivity.this);
                                    recreate();
                                } else {
                                    startActivity(new Intent(AccountActivity.this, SignInActivity.class));
                                }
                            }
                        }));
                rows.add(new RowAdapter.Row("المزامنة بين الأجهزة",
                        Auth.lastSync(AccountActivity.this) == 0 ? "لسه ما اتزامنتش" : "شغالة على حسابك",
                        "", new Runnable() {
                            @Override public void run() {
                                startActivity(new Intent(AccountActivity.this, SyncActivity.class));
                            }
                        }));
                rows.add(new RowAdapter.Row(getString(R.string.lessons_title), getString(R.string.acct_lessons_sub), "", new Runnable() {
                    @Override public void run() { startActivity(new Intent(AccountActivity.this, LessonActivity.class)); }
                }));
                rows.add(new RowAdapter.Row(getString(R.string.audio_title), getString(R.string.acct_audio_sub), "", new Runnable() {
                    @Override public void run() { startActivity(new Intent(AccountActivity.this, AudioActivity.class)); }
                }));
                rows.add(new RowAdapter.Row(getString(R.string.pdf_title), getString(R.string.acct_pdf_sub), "", new Runnable() {
                    @Override public void run() { startActivity(new Intent(AccountActivity.this, PdfActivity.class)); }
                }));
                rows.add(new RowAdapter.Row(getString(R.string.update_title), getString(R.string.acct_update_sub, version()), "", new Runnable() {
                    @Override public void run() { startActivity(new Intent(AccountActivity.this, UpdateActivity.class)); }
                }));
                rows.add(new RowAdapter.Row(getString(R.string.lang_label),
                        Lang.isArabic(AccountActivity.this) ? "العربية" : "English",
                        Lang.isArabic(AccountActivity.this) ? "EN" : "ع",
                        new Runnable() {
                            @Override public void run() { Lang.toggle(AccountActivity.this); }
                        }));
                ad.set(rows);
            }
        });
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName
                    + " (" + getPackageManager().getPackageInfo(getPackageName(), 0).versionCode + ")";
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "AccountActivity.java:98: " + t);
            return "?";
        }
    }
}
