package com.medmaster.app;

import android.content.BroadcastReceiver;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;

/**
 * Home, rebuilt to carry every control the live home has, in the same order: the top bar, the
 * counters header, the streak/level card, the ten quick chips, "continue where you stopped",
 * the filter chips, the modules and rounds blocks, the postgraduate and favorites blocks, the
 * progress/backup buttons and the foot.
 *
 * The daily-goal card is deliberately absent: Mohammed asked for it to be removed from the design.
 */
public class MainActivity extends BaseActivity {

    private LinearLayout rows, rows2, extra, cont, chips, topbar, statsCard, more, filters, head;
    private ScrollView scroll;
    private BroadcastReceiver receiver;
    private boolean routed;
    private String filter = "all";
    private String query = "";
    private Repo repo;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String want = getIntent() == null ? null : getIntent().getStringExtra("lang");
        if (want != null && !want.equals(Lang.code(this))) {
            Lang.set(this, want);
            recreate();
            return;
        }
        Theme.apply(this);
        setContentView(R.layout.activity_main);
        Ui.bottomNav(this, "home");
        // if the reader signed in before, catch up on anything the phone saved while offline
        Sync.syncQuietly(this);
        seedBundledAtlas();

        topbar = (LinearLayout) findViewById(R.id.topbar);
        scroll = (ScrollView) findViewById(R.id.scroll);
        head = (LinearLayout) findViewById(R.id.head);
        statsCard = (LinearLayout) findViewById(R.id.stats_card);
        chips = (LinearLayout) findViewById(R.id.chips);
        cont = (LinearLayout) findViewById(R.id.cont);
        filters = (LinearLayout) findViewById(R.id.filters);
        final android.widget.EditText hq = (android.widget.EditText) findViewById(R.id.hq);
        hq.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c2) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c2) { }
            @Override public void afterTextChanged(android.text.Editable e) {
                query = e == null ? "" : e.toString();
                fill(repo == null ? Repo.get(MainActivity.this).sections() : repo.sections());
            }
        });
        rows = (LinearLayout) findViewById(R.id.rows);
        rows2 = (LinearLayout) findViewById(R.id.rows2);
        extra = (LinearLayout) findViewById(R.id.extra);
        more = (LinearLayout) findViewById(R.id.more);

        buildTopBar();
        buildHead();
        buildStats();
        buildChips();
        buildFilters();
        buildMore();

        repo = Repo.get(this);
        repo.start();
        fill(repo.sections());
        fillContinue();

        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                buildHead();
                fill(repo.sections());
                route();
            }
        });

        receiver = Updater.receiver(this);
        Updater.check(this);
    }

    // ---------------------------------------------------------------- top bar

    private void buildTopBar() {
        addIcon("\uD83C\uDFE0", getString(R.string.tb_home), new View.OnClickListener() {
            @Override public void onClick(View v) { if (scroll != null) scroll.smoothScrollTo(0, 0); }
        });
        addIcon("\uD83D\uDD0D", getString(R.string.tb_search), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, SearchActivity.class)); }
        });
        addIcon("\uD83D\uDCCA", getString(R.string.tb_prog), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, AccountActivity.class)); }
        });
        addIcon("\uD83C\uDF19", getString(R.string.tb_theme), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new android.content.Intent(MainActivity.this, SettingsActivity.class)); }
        });
        addIcon("Aa", getString(R.string.tb_size), new View.OnClickListener() {
            @Override public void onClick(View v) { Lang.cycleScale(MainActivity.this); }
        });
        addIcon("\u0639A", getString(R.string.tb_font), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new android.content.Intent(MainActivity.this, SettingsActivity.class)); }
        });
        addIcon("\u21BB", getString(R.string.tb_update), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, UpdateActivity.class)); }
        });
        addIcon(Lang.isArabic(this) ? "EN" : "\u0639", getString(R.string.tb_lang), new View.OnClickListener() {
            @Override public void onClick(View v) { Lang.toggle(MainActivity.this); }
        });
        addIcon("\uD83D\uDD14", getString(R.string.tb_push), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, SettingsActivity.class)); }
        });
        addIcon("\u2630", getString(R.string.tb_menu), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, MenuActivity.class)); }
        });
        addIcon(S.n(this, Stats.earned(this)), getString(R.string.tb_badges), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new android.content.Intent(MainActivity.this, BadgesActivity.class)); }
        });
    }

    private void addIcon(String glyph, String label, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(glyph);
        t.setContentDescription(label);
        t.setTextColor(Theme.text(this));
        t.setTextSize(15);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(Ui.dp(this, 40));
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
        t.setOnClickListener(l);
        topbar.addView(t);
    }

    // ---------------------------------------------------------------- header counters

    private void buildHead() {
        head.removeAllViews();
        int secs = repo == null ? 0 : repo.sections().size();
        int subs = 0, parts = 0;
        // seven pre-clinical subjects are listed inside two sections (the site does the same), so
        // the totals count each subject once
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        if (repo != null) for (int i = 0; i < repo.sections().size(); i++) {
            Repo.Section s = repo.sections().get(i);
            for (int j = 0; j < s.subjects.size(); j++) {
                Repo.Subject su = s.subjects.get(j);
                if (su == null || !seen.add(su.id)) continue;
                subs++;
                parts += su.parts;
            }
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        head.addView(row);
        Ui.stat(this, row, secs, getString(R.string.stat_sections));
        Ui.stat(this, row, subs, getString(R.string.stat_subjects));
        Ui.stat(this, row, parts, getString(R.string.stat_parts));

        TextView sub = new TextView(this);
        sub.setText(R.string.app_tag);
        sub.setTextColor(Theme.faint(this));
        sub.setTextSize(12);
        head.addView(sub);
    }

    // ---------------------------------------------------------------- stats card

    private void buildStats() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        statsCard.addView(row);
        Ui.stat(this, row, Stats.streak(this), getString(R.string.stat_streak));
        Ui.stat(this, row, Stats.level(this), getString(R.string.stat_level));
        Ui.stat(this, row, Stats.focusMinutes(this), getString(R.string.stat_focus));

        TextView xp = new TextView(this);
        xp.setText(S.f(this, R.string.xp_next, S.n(this, Stats.xpToNext(this))));
        xp.setTextColor(Theme.dim(this));
        xp.setTextSize(12);
        xp.setPadding(0, Ui.dp(this, 8), 0, 0);
        statsCard.addView(xp);

        TextView badges = new TextView(this);
        badges.setText(S.f(this, R.string.badges_show, Stats.earned(this), Stats.badges(this).size()) + " \u25BE");
        badges.setTextColor(Theme.accent(this));
        badges.setTextSize(13);
        badges.setPadding(0, Ui.dp(this, 10), 0, 0);
        badges.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new android.content.Intent(MainActivity.this, BadgesActivity.class)); }
        });
        statsCard.addView(badges);

        LinearLayout locks = new LinearLayout(this);
        locks.setOrientation(LinearLayout.HORIZONTAL);
        locks.setPadding(0, Ui.dp(this, 6), 0, 0);
        statsCard.addView(locks);
        lock(locks, R.string.badge_quiz1);
        lock(locks, R.string.badge_quiz10);
        lock(locks, R.string.badge_streak30);
    }

    private void lock(LinearLayout host, int label) {
        TextView t = new TextView(this);
        t.setText("\uD83D\uDD12 " + getString(label));
        t.setTextSize(11);
        t.setTextColor(Theme.faint(this));
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        t.setBackground(Theme.pill(this, Theme.surface2(this)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(this, 6));
        t.setLayoutParams(lp);
        host.addView(t);
    }

    // ---------------------------------------------------------------- strips

    private void buildChips() {
        chip(chips, getString(R.string.chip_practical), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, PracticalActivity.class)); }
        });
        chip(chips, getString(R.string.chip_modules), new View.OnClickListener() {
            @Override public void onClick(View v) { jump(rows); }
        });
        chip(chips, getString(R.string.chip_rounds), new View.OnClickListener() {
            @Override public void onClick(View v) { jump(rows2); }
        });
        chip(chips, getString(R.string.chip_fav), new View.OnClickListener() {
            @Override public void onClick(View v) { jump(extra); }
        });
        chip(chips, getString(R.string.chip_dis), new View.OnClickListener() {
            @Override public void onClick(View v) { glossary("disease"); }
        });
        chip(chips, getString(R.string.chip_drama), new View.OnClickListener() {
            @Override public void onClick(View v) { catalog("drama"); }
        });
        chip(chips, getString(R.string.chip_mozakerti), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new android.content.Intent(MainActivity.this, PlanActivity.class)); }
        });
        chip(chips, getString(R.string.chip_anat3d), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new android.content.Intent(MainActivity.this, AtlasActivity.class)); }
        });
        chip(chips, getString(R.string.chip_qbank), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new android.content.Intent(MainActivity.this, BankActivity.class)); }
        });
        chip(chips, getString(R.string.chip_usmle), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new android.content.Intent(MainActivity.this, MatchActivity.class)); }
        });
        chip(chips, getString(R.string.chip_usmle_q), new View.OnClickListener() {
            @Override public void onClick(View v) { bank("exam"); }
        });
    }

    private void buildFilters() {
        String[] keys = {"all", "basic", "modules", "rounds"};
        int[] labels = {R.string.filter_all, R.string.filter_basic, R.string.filter_modules, R.string.filter_rounds};
        for (int i = 0; i < keys.length; i++) {
            final String key = keys[i];
            TextView t = new TextView(this);
            t.setText(labels[i]);
            t.setTextSize(13);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            boolean on = key.equals(filter);
            t.setTextColor(on ? Theme.bg(this) : Theme.dim(this));
            t.setBackground(Theme.pill(this, on ? Theme.accent(this) : Theme.surface2(this)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(Ui.dp(this, 8));
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    filter = key;
                    filters.removeAllViews();
                    buildFilters();
                    fill(repo == null ? Repo.get(MainActivity.this).sections() : repo.sections());
                }
            });
            filters.addView(t);
        }
    }

    // ---------------------------------------------------------------- blocks

    private void fill(List<Repo.Section> secs) {
        if (rows == null) return;
        rows.removeAllViews();
        rows2.removeAllViews();
        extra.removeAllViews();

        heading(rows, R.string.sec_modules_title);
        heading(rows2, R.string.sec_rounds_title);
        int n = 0;
        for (int i = 0; i < secs.size(); i++) {
            final Repo.Section s = secs.get(i);
            if ("path".equals(s.id)) continue;          // the site hides path on the home too
            if (!matches(s.id) || !matchesQuery(s)) continue;
            n++;
            LinearLayout host = ("bms".equals(s.id) || "sys".equals(s.id)) ? rows : rows2;
            sectionRow(host, n, s);
        }

        heading(extra, R.string.sec_pg_title);
        card(extra, getString(R.string.sec_pg_title), getString(R.string.pg_card_sub), new View.OnClickListener() {
            @Override public void onClick(View v) { openSection("pgm"); }
        });
        heading(extra, R.string.sec_fav_title);
        TextView none = new TextView(this);
        none.setText(R.string.fav_empty);
        none.setTextColor(Theme.faint(this));
        none.setTextSize(13);
        none.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 14));
        extra.addView(none);
    }

    private void sectionRow(LinearLayout host, int no, final Repo.Section s) {
        int chapters = 0, parts = 0;
        for (int j = 0; j < s.subjects.size(); j++) {
            chapters += s.subjects.get(j).chapters;
            parts += s.subjects.get(j).parts;
        }
        View v = getLayoutInflater().inflate(R.layout.item_section, host, false);
        TextView num = (TextView) v.findViewById(R.id.no);
        num.setText(String.format(Locale.US, "%02d", no));
        num.setTypeface(Theme.display(this));
        ((TextView) v.findViewById(R.id.name_ar)).setText(s.nameAr);
        ((TextView) v.findViewById(R.id.name_en)).setText(s.nameEn);
        ((TextView) v.findViewById(R.id.count)).setText(S.f(this, R.string.sec_count, s.subjects.size(), chapters));
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { openSection(s.id); }
        });
        host.addView(v);
    }

    private boolean matchesQuery(Repo.Section s) {
        String q = query == null ? "" : query.trim().toLowerCase();
        if (q.isEmpty()) return true;
        if (s.nameAr != null && s.nameAr.toLowerCase().contains(q)) return true;
        if (s.nameEn != null && s.nameEn.toLowerCase().contains(q)) return true;
        for (int i = 0; i < s.subjects.size(); i++) {
            Repo.Subject su = s.subjects.get(i);
            if ((su.nameAr != null && su.nameAr.toLowerCase().contains(q))
                    || (su.nameEn != null && su.nameEn.toLowerCase().contains(q))) return true;
        }
        return false;
    }

    private boolean matches(String id) {
        if ("all".equals(filter)) return true;
        if ("basic".equals(filter)) return "bms".equals(id) || "sys".equals(id) || "path".equals(id);
        if ("modules".equals(filter)) return "bms".equals(id) || "sys".equals(id) || "pgm".equals(id);
        return "rounds".equals(id) || "intern".equals(id);
    }

    private void fillContinue() {
        if (cont == null) return;
        cont.removeAllViews();
        String[][] rec = Recent.list(this);
        if (rec.length == 0) return;
        heading(cont, R.string.continue_title);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        cont.addView(strip);
        for (int i = 0; i < rec.length; i++) {
            final String subject = rec[i][2];
            TextView t = new TextView(this);
            t.setText(rec[i][0]);
            t.setTextColor(Theme.text(this));
            t.setTextSize(14);
            t.setMaxWidth(Ui.dp(this, 190));
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(Ui.dp(this, 10));
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i2 = new Intent(MainActivity.this, ChaptersActivity.class);
                    i2.putExtra("subject", subject);
                    startActivity(i2);
                }
            });
            strip.addView(t);
        }
    }

    private void buildMore() {
        heading(more, R.string.sec_prog_title);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 10));
        more.addView(row);
        pillButton(row, R.string.more_progress, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, AccountActivity.class)); }
        });
        pillButton(row, R.string.more_export, new View.OnClickListener() {
            @Override public void onClick(View v) { exportBackup(); }
        });
        pillButton(row, R.string.more_import, new View.OnClickListener() {
            @Override public void onClick(View v) { importBackup(); }
        });

        TextView foot = new TextView(this);
        foot.setText("v" + versionName() + " \u00b7 " + getString(R.string.offline) + " \u00b7 ");
        foot.append(clickable(getString(R.string.foot_update)));
        foot.setTextColor(Theme.faint(this));
        foot.setTextSize(11);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 18));
        more.addView(foot);
    }

    private CharSequence clickable(String label) {
        android.text.SpannableString s = new android.text.SpannableString(label);
        s.setSpan(new android.text.style.ClickableSpan() {
            @Override public void onClick(View w) { startActivity(new Intent(MainActivity.this, UpdateActivity.class)); }
            @Override public void updateDrawState(android.text.TextPaint tp) {
                tp.setColor(Theme.accent(MainActivity.this));
                tp.setUnderlineText(true);
            }
        }, 0, label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private void heading(LinearLayout host, int textRes) {
        TextView h = new TextView(this);
        h.setText(textRes);
        h.setTextColor(Theme.accent(this));
        h.setTextSize(13);
        h.setTypeface(Theme.display(this));
        h.setPadding(Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 6));
        host.addView(h);
    }

    private void card(LinearLayout host, String title, String sub, View.OnClickListener l) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Theme.card(this));
        box.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 16);
        lp.rightMargin = Ui.dp(this, 16);
        lp.bottomMargin = Ui.dp(this, 10);
        box.setLayoutParams(lp);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(Theme.text(this));
        t.setTextSize(16);
        t.setTypeface(Theme.display(this));
        box.addView(t);
        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextColor(Theme.faint(this));
        s.setTextSize(12);
        s.setPadding(0, Ui.dp(this, 4), 0, 0);
        box.addView(s);
        box.setOnClickListener(l);
        host.addView(box);
    }

    private void pillButton(LinearLayout row, int label, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13);
        t.setTextColor(Theme.text(this));
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 9), Ui.dp(this, 14), Ui.dp(this, 9));
        t.setBackground(Theme.pill(this, Theme.surface2(this)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(this, 8));
        t.setLayoutParams(lp);
        t.setOnClickListener(l);
        row.addView(t);
    }

    private void chip(LinearLayout host, String label, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13);
        t.setTextColor(Theme.text(this));
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 9), Ui.dp(this, 14), Ui.dp(this, 9));
        t.setBackground(Theme.pill(this, Theme.surface2(this)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(this, 8));
        t.setLayoutParams(lp);
        t.setOnClickListener(l);
        host.addView(t);
    }

    private void jump(View target) {
        if (scroll == null || target == null) return;
        scroll.smoothScrollTo(0, Math.max(0, target.getTop() - Ui.dp(this, 40)));
    }

    private void openSection(String id) {
        Intent i = new Intent(this, SubjectsActivity.class);
        i.putExtra("section", id);
        startActivity(i);
    }

    private void glossary(String mode) {
        Intent i = new Intent(this, GlossaryActivity.class);
        i.putExtra(GlossaryActivity.MODE, mode);
        startActivity(i);
    }

    private void catalog(String mode) {
        Intent i = new Intent(this, CatalogActivity.class);
        i.putExtra(CatalogActivity.MODE, mode);
        startActivity(i);
    }

    private void bank(String mode) {
        Intent i = new Intent(this, BankActivity.class);
        i.putExtra(BankActivity.MODE, mode);
        startActivity(i);
    }

    // ---------------------------------------------------------------- backup

    private static final int REQ_EXPORT = 9101;
    private static final int REQ_IMPORT = 9102;

    private void exportBackup() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, Backup.name());
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "MainActivity.exportBackup: " + t);
            say(S.t(this, "مفيش تطبيق على الجهاز بيحفظ الملفات.", "No app on this phone can save a file."));
        }
    }

    private void importBackup() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "MainActivity.importBackup: " + t);
            say(S.t(this, "مفيش تطبيق على الجهاز بيفتح ملفات.", "No app on this phone can open a file."));
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        if (req == REQ_EXPORT) {
            new Thread(new Runnable() {
                @Override public void run() {
                    String msg;
                    try {
                        String text = Backup.dump(MainActivity.this);
                        OutputStream out = getContentResolver().openOutputStream(uri);
                        if (out == null) throw new java.io.IOException("no stream");
                        out.write(text.getBytes("UTF-8"));
                        out.close();
                        msg = S.t(MainActivity.this, "النسخة الاحتياطية اتحفظت.", "The backup was saved.");
                    } catch (Throwable t) {
                        android.util.Log.w("MYE_ERR", "MainActivity.export: " + t);
                        msg = S.t(MainActivity.this, "الحفظ فشل: ", "Saving failed: ") + t;
                    }
                    final String m = msg;
                    runOnUiThread(new Runnable() {
                        @Override public void run() { say(m); }
                    });
                }
            }, "mye-backup-out").start();
        } else if (req == REQ_IMPORT) {
            new Thread(new Runnable() {
                @Override public void run() {
                    String msg;
                    boolean ok = false;
                    try {
                        InputStream in = getContentResolver().openInputStream(uri);
                        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                        in.close();
                        int count = Backup.restore(MainActivity.this, new String(bo.toByteArray(), "UTF-8"));
                        msg = S.f(MainActivity.this, R.string.backup_restored, count);
                        ok = true;
                    } catch (Throwable t) {
                        android.util.Log.w("MYE_ERR", "MainActivity.import: " + t);
                        msg = S.t(MainActivity.this, "الملف ده مش نسخة احتياطية للتطبيق.", "That file is not a MYE_N backup.");
                    }
                    final String m = msg;
                    final boolean good = ok;
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            say(m);
                            if (good) {
                                fill(repo == null ? Repo.get(MainActivity.this).sections() : repo.sections());
                                buildStats();
                            }
                        }
                    });
                }
            }, "mye-backup-in").start();
        }
    }

    /** a short line at the top of the screen, in the app's own colours */
    private void say(String text) {
        android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_LONG).show();
    }

    private void soon(int titleRes, int bodyRes) {
        startActivity(SoonActivity.intent(this, getString(titleRes), getString(bodyRes)));
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "MainActivity.java:520: " + t);
            return "";
        }
    }

    private void seedBundledAtlas() {
        new Thread(new Runnable() {
            @Override public void run() {
                LayerStore.seedFromAssets(getApplicationContext());
            }
        }, "mye-atlas-seed").start();
    }

    private void route() {
        if (routed) return;
        Intent it = getIntent();
        String screen = it == null ? null : it.getStringExtra("screen");
        routed = true;
        if (screen != null) open(screen, it);
    }

    private void open(String screen, Intent src) {
        Intent i;
        if ("subjects".equals(screen)) {
            i = new Intent(this, SubjectsActivity.class);
            i.putExtra("section", src == null ? "bms" : src.getStringExtra("section"));
        } else if ("chapters".equals(screen)) {
            i = new Intent(this, ChaptersActivity.class);
            i.putExtra("subject", src == null ? "anat" : src.getStringExtra("subj"));
        } else if ("part".equals(screen)) {
            i = new Intent(this, PartActivity.class);
            i.putExtra("subject", src == null ? "anat" : src.getStringExtra("subj"));
            i.putExtra("chap", src == null ? 1 : src.getIntExtra("chap", 1));
            i.putExtra("part", src == null ? 1 : src.getIntExtra("part", 1));
        } else if ("lessons".equals(screen)) {
            i = new Intent(this, LessonActivity.class);
            i.putExtra("subject", src == null ? "anat" : src.getStringExtra("subj"));
            i.putExtra("chap", src == null ? 1 : src.getIntExtra("chap", 1));
            i.putExtra("part", src == null ? 1 : src.getIntExtra("part", 1));
        } else if ("pdf".equals(screen)) {
            i = new Intent(this, PdfActivity.class);
            i.putExtra("subject", src == null ? "anat" : src.getStringExtra("subj"));
            i.putExtra("chap", src == null ? 1 : src.getIntExtra("chap", 1));
            i.putExtra("part", src == null ? 1 : src.getIntExtra("part", 1));
        } else if ("audio".equals(screen)) {
            i = new Intent(this, AudioActivity.class);
            if (src != null) i.putExtra("track", src.getIntExtra("track", -1));
        } else if ("signin".equals(screen)) {
            i = new Intent(this, SignInActivity.class);
        } else if ("sync".equals(screen)) {
            i = new Intent(this, SyncActivity.class);
        } else if ("update".equals(screen)) {
            i = new Intent(this, UpdateActivity.class);
            if (src != null) {
                i.putExtra("probe", src.getBooleanExtra("probe", false));
                i.putExtra("check", src.getBooleanExtra("check", false));
                i.putExtra("download", src.getBooleanExtra("download", false));
                i.putExtra("verify", src.getBooleanExtra("verify", false));
                // the download-half proof: without this line the flag never reaches the screen, the
                // check never runs, and the run looks like a passing screen with nothing in it
                i.putExtra("verifydl", src.getBooleanExtra("verifydl", false));
            }
        } else if ("practical".equals(screen)) {
            i = new Intent(this, PracticalActivity.class);
        } else if ("soon".equals(screen)) {
            i = SoonActivity.intent(this, getString(R.string.mi_cards), getString(R.string.mi_cards_body));
        } else if ("menu".equals(screen)) {
            i = new Intent(this, MenuActivity.class);
        } else if ("bank".equals(screen) || "quiz".equals(screen) || "exam".equals(screen)) {
            i = new Intent(this, BankActivity.class);
            i.putExtra(BankActivity.MODE, "quiz".equals(screen) ? "quiz" : ("exam".equals(screen) ? "exam" : "cards"));
        } else if ("fav".equals(screen)) {
            i = new Intent(this, FavoritesActivity.class);
        } else if ("quran".equals(screen)) {
            i = new Intent(this, QuranActivity.class);
            if (src != null) i.putExtra(QuranActivity.MODE, src.getStringExtra("mode"));
        } else if ("qiraat".equals(screen)) {
            i = new Intent(this, QiraatActivity.class);
        } else if ("tajweed".equals(screen)) {
            i = new Intent(this, TajweedActivity.class);
        } else if ("hadith".equals(screen)) {
            i = new Intent(this, HadithActivity.class);
        } else if ("prayer".equals(screen)) {
            i = new Intent(this, PrayerActivity.class);
        } else if ("calc".equals(screen)) {
            i = new Intent(this, CalcActivity.class);
        } else if ("ecg".equals(screen)) {
            i = new Intent(this, EcgActivity.class);
        } else if ("mindmap".equals(screen)) {
            i = new Intent(this, MindMapActivity.class);
        } else if ("timer".equals(screen)) {
            i = new Intent(this, TimerActivity.class);
        } else if ("library".equals(screen)) {
            i = new Intent(this, LibraryActivity.class);
        } else if ("ospe".equals(screen)) {
            i = new Intent(this, OspeActivity.class);
        } else if ("games".equals(screen)) {
            i = new Intent(this, GamesActivity.class);
        } else if ("medsearch".equals(screen)) {
            i = new Intent(this, MedSearchActivity.class);
        } else if ("plan".equals(screen)) {
            i = new Intent(this, PlanActivity.class);
        } else if ("anatomy".equals(screen)) {
            i = new Intent(this, AnatomyActivity.class);
        } else if ("drugs".equals(screen)) {
            i = new Intent(this, DrugsActivity.class);
            i.putExtra("q", src.getStringExtra("q"));
        } else if ("atlas".equals(screen)) {
            i = new Intent(this, AtlasActivity.class);
        } else if ("settings".equals(screen)) {
            i = new Intent(this, SettingsActivity.class);
        } else if ("account".equals(screen)) {
            i = new Intent(this, AccountActivity.class);
        } else if ("allsubjects".equals(screen)) {
            i = new Intent(this, AllSubjectsActivity.class);
        } else if ("reference".equals(screen)) {
            i = new Intent(this, ReferenceActivity.class);
        } else if ("compare".equals(screen)) {
            i = new Intent(this, CompareActivity.class);
        } else if ("case".equals(screen)) {
            i = new Intent(this, CaseActivity.class);
        } else if ("match".equals(screen)) {
            i = new Intent(this, MatchActivity.class);
        } else if ("import".equals(screen)) {
            i = new Intent(this, ImportActivity.class);
        } else if ("pin".equals(screen)) {
            i = new Intent(this, PinActivity.class);
        } else if ("share".equals(screen)) {
            i = new Intent(this, ShareActivity.class);
        } else if ("rate".equals(screen)) {
            i = new Intent(this, RateActivity.class);
        } else if ("course".equals(screen)) {
            i = new Intent(this, CourseActivity.class);
            if (src != null) i.putExtra(CourseActivity.TRACK, src.getStringExtra("track"));
        } else if ("terms".equals(screen) || "diseases".equals(screen)) {
            i = new Intent(this, GlossaryActivity.class);
            i.putExtra(GlossaryActivity.MODE, "diseases".equals(screen) ? "disease" : "terms");
        } else if ("video".equals(screen)) {
            i = new Intent(this, VideoStudioActivity.class);
        } else if ("sticker".equals(screen)) {
            i = new Intent(this, StickerActivity.class);
        } else if ("catalog".equals(screen)) {
            i = new Intent(this, CatalogActivity.class);
            if (src != null) i.putExtra(CatalogActivity.MODE, src.getStringExtra("mode"));
        } else if ("windows".equals(screen)) {
            i = new Intent(this, WindowsActivity.class);
        } else if ("player".equals(screen)) {
            String mediaUrl = src == null ? null : src.getStringExtra("url");
            if (!Links.media(mediaUrl)) {
                // this intent can come from any app on the phone: an address we would not stream
                // from ourselves does not get to open the player
                android.util.Log.w("MYE_ERR", "MainActivity: player intent refused (address not allowed)");
                return;
            }
            i = new Intent(this, CatalogPlayerActivity.class);
            i.putExtra("url", mediaUrl);
            i.putExtra("title", src.getStringExtra("title"));
        } else if ("hardening".equals(screen)) {
            i = new Intent(this, HardeningActivity.class);
        } else if ("qibla".equals(screen)) {
            i = new Intent(this, QiblaActivity.class);
        } else if ("search".equals(screen)) {
            i = new Intent(this, SearchActivity.class);
            if (src != null) i.putExtra("q", src.getStringExtra("q"));
        } else {
            return;
        }
        startActivity(i);
    }

    @Override protected void onDestroy() {
        if (receiver != null) {
            try { unregisterReceiver(receiver); } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "MainActivity.java:674: " + swallowed); }
        }
        super.onDestroy();
    }
}
