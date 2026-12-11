package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.Locale;

/** Settings as their own screen: language, text size, saved data, storage and the update link. */
public class SettingsActivity extends BaseActivity {

    private LinearLayout host;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "الإعدادات", "Settings"), S.t(this, "اللغة · الخط · البيانات", "Language · text · data"), true);
        build();
    }

    private void build() {
        host.removeAllViews();

        head(S.t(this, "اللغة", "Language"));
        final boolean ar = Lang.isArabic(this);
        row(S.t(this, "العربية", "Arabic"), ar ? S.t(this, "مختارة", "selected") : "", new Runnable() {
            @Override public void run() { Lang.set(SettingsActivity.this, "ar"); recreate(); }
        });
        row("English", ar ? "" : S.t(this, "مختارة", "selected"), new Runnable() {
            @Override public void run() { Lang.set(SettingsActivity.this, "en"); recreate(); }
        });

        head(S.t(this, "حجم الخط", "Text size"));
        final float sc = Lang.scale(this);
        String[] names = {S.t(this, "عادي", "Normal"), S.t(this, "كبير", "Large"), S.t(this, "أكبر", "Larger")};
        final float[] vals = {1f, 1.15f, 1.3f};
        for (int i = 0; i < vals.length; i++) {
            final float v = vals[i];
            row(names[i], Math.abs(sc - v) < 0.02f ? S.t(this, "مختار", "selected") : "", new Runnable() {
                @Override public void run() {
                    getSharedPreferences("mye_ui", MODE_PRIVATE).edit().putFloat("scale", v).apply();
                    recreate();
                }
            });
        }

        head(S.t(this, "التنبيهات", "Reminders"));
        final boolean remOn = Reminder.on(this);
        row(S.t(this, "تنبيه المذاكرة اليومي", "Daily study reminder"),
                remOn ? S.t(this, "مفتوح · ", "on · ") + Reminder.hour(this) + ":00"
                      : S.t(this, "مقفول", "off"),
                new Runnable() {
                    @Override public void run() {
                        boolean next = !Reminder.on(SettingsActivity.this);
                        if (next) askNotifications();
                        Reminder.set(SettingsActivity.this, next, Reminder.hour(SettingsActivity.this));
                        if (next) Reminder.show(SettingsActivity.this);
                        build();
                    }
                });
        if (remOn) {
            int[] hours = {18, 20, 21};
            for (int i = 0; i < hours.length; i++) {
                final int h = hours[i];
                row(S.t(this, "الساعة ", "Hour ") + h + ":00",
                        Reminder.hour(this) == h ? S.t(this, "مختارة", "selected") : "",
                        new Runnable() {
                            @Override public void run() {
                                Reminder.set(SettingsActivity.this, true, h);
                                build();
                            }
                        });
            }
        }
        row(S.t(this, "جرّب التنبيه دلوقتي", "Send a test reminder"), "", new Runnable() {
            @Override public void run() { Reminder.show(SettingsActivity.this); }
        });

        head(S.t(this, "البيانات", "Data"));
        row(S.t(this, "تابع من حيث توقفت", "Continue reading"), S.n(this, Recent.count(this)) + " " + S.t(this, "عنصر", "items"), new Runnable() {
            @Override public void run() { Recent.clear(SettingsActivity.this); build(); }
        });
        row(S.t(this, "المفضلة", "Saved items"), S.n(this, Fav.all(this).size()) + " " + S.t(this, "عنصر", "items"), new Runnable() {
            @Override public void run() { Fav.clear(SettingsActivity.this); build(); }
        });
        row(S.t(this, "مسح الكاش (الـPDF والصور)", "Clear cache (PDF and images)"), size(cacheSize()), new Runnable() {
            @Override public void run() { wipe(new File(getCacheDir(), "")); build(); }
        });

        head(S.t(this, "عن التطبيق", "About"));
        row(S.t(this, "الإصدار", "Version"), version() + "  ·  " + getPackageName(), null);
        row(S.t(this, "حجم المحتوى داخل التطبيق", "Bundled content"), S.t(this, "كتالوج + 36 ألف سؤال + 4 PDF", "catalogue + 36k questions + 4 PDFs"), null);
        row(S.t(this, "تحديث التطبيق", "Update the app"), "", new Runnable() {
            @Override public void run() { startActivity(new Intent(SettingsActivity.this, UpdateActivity.class)); }
        });
        row(S.t(this, "حسابي وتقدمي", "Account and progress"), "", new Runnable() {
            @Override public void run() { startActivity(new Intent(SettingsActivity.this, AccountActivity.class)); }
        });
    }

    private void askNotifications() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            try {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 77);
            } catch (Throwable t) {
                android.util.Log.w("MYE_ERR", "SettingsActivity.askNotifications: " + t);
            }
        }
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) { android.util.Log.w("MYE_ERR", "SettingsActivity.java:78: " + t);  return ""; }
    }

    private long cacheSize() {
        return dirSize(getCacheDir());
    }

    private long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        File[] kids = f.listFiles();
        long n = 0;
        if (kids != null) for (int i = 0; i < kids.length; i++) n += dirSize(kids[i]);
        return n;
    }

    private void wipe(File f) {
        if (f == null || !f.exists()) return;
        if (f.isFile()) { f.delete(); return; }
        File[] kids = f.listFiles();
        if (kids != null) for (int i = 0; i < kids.length; i++) wipe(kids[i]);
    }

    private String size(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.0f KB", bytes / 1024f);
        return String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f));
    }

    private void head(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextColor(Theme.accent(this));
        h.setTextSize(11);
        h.setTypeface(Theme.display(this));
        h.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 8));
        host.addView(h);
    }

    private void row(String title, String sub, final Runnable action) {
        TextView t = new TextView(this);
        t.setText(title + (sub == null || sub.length() == 0 ? "" : "\n" + sub));
        t.setTextSize(15);
        t.setTextColor(Theme.text(this));
        t.setLineSpacing(0, 1.35f);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
        t.setBackground(Theme.card(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        if (action != null) {
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { action.run(); }
            });
        }
        host.addView(t);
    }
}
