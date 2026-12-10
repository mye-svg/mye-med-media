package com.medmaster.app;

import android.content.BroadcastReceiver;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

/**
 * Home. It carries every control the old app's home had: the top bar (home, search, progress,
 * theme, text size, font, update, language, notifications, menu, badges), the daily-goal hero,
 * the streak/level card, the seven quick chips, "continue where you stopped", the section filters,
 * the section rows, progress and backup.
 */
public class MainActivity extends BaseActivity {

    private LinearLayout rows, cont, chips, topbar, hero, statsCard, more, filters;
    private ScrollView scroll;
    private BroadcastReceiver receiver;
    private boolean routed;
    private String filter = "all";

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

        topbar = (LinearLayout) findViewById(R.id.topbar);
        scroll = (ScrollView) findViewById(R.id.scroll);
        hero = (LinearLayout) findViewById(R.id.hero);
        statsCard = (LinearLayout) findViewById(R.id.stats_card);
        chips = (LinearLayout) findViewById(R.id.chips);
        cont = (LinearLayout) findViewById(R.id.cont);
        filters = (LinearLayout) findViewById(R.id.filters);
        rows = (LinearLayout) findViewById(R.id.rows);
        more = (LinearLayout) findViewById(R.id.more);

        buildTopBar();
        buildHero();
        buildStats();
        buildChips();
        buildFilters();
        buildMore();

        final Repo repo = Repo.get(this);
        repo.start();
        fill(repo.sections());
        fillContinue();

        final TextView foot = (TextView) findViewById(R.id.foot);
        foot.setText("v" + versionName());
        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                fill(repo.sections());
                int parts = 0, subs = 0;
                for (int i = 0; i < repo.sections().size(); i++) {
                    Repo.Section s = repo.sections().get(i);
                    subs += s.subjects.size();
                    for (int j = 0; j < s.subjects.size(); j++) parts += s.subjects.get(j).parts;
                }
                foot.setText(getString(R.string.foot_line, versionName(), subs,
                        String.format(Locale.US, "%,d", parts)));
                route();
            }
        });

        receiver = Updater.receiver(this);
        Updater.check(this);
    }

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
            @Override public void onClick(View v) { soon(R.string.tb_theme, R.string.tb_theme_body); }
        });
        addIcon("Aa", getString(R.string.tb_size), new View.OnClickListener() {
            @Override public void onClick(View v) { Lang.cycleScale(MainActivity.this); }
        });
        addIcon("\u0639A", getString(R.string.tb_font), new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.tb_font, R.string.tb_font_body); }
        });
        addIcon("\u21BB", getString(R.string.tb_update), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, UpdateActivity.class)); }
        });
        addIcon(Lang.isArabic(this) ? "EN" : "\u0639", getString(R.string.tb_lang), new View.OnClickListener() {
            @Override public void onClick(View v) { Lang.toggle(MainActivity.this); }
        });
        addIcon("\uD83D\uDD14", getString(R.string.tb_push), new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.tb_push, R.string.tb_push_body); }
        });
        addIcon("\u2630", getString(R.string.tb_menu), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, MenuActivity.class)); }
        });
        addIcon(getString(R.string.tb_badges_value), getString(R.string.tb_badges), new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.tb_badges, R.string.tb_badges_body); }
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

    private void buildHero() {
        TextView eyebrow = new TextView(this);
        eyebrow.setText("MYE_N");
        eyebrow.setTextColor(Theme.accent(this));
        eyebrow.setTextSize(11);
        eyebrow.setTypeface(Theme.display(this));
        hero.addView(eyebrow);

        TextView title = new TextView(this);
        title.setText(R.string.hero_goal);
        title.setTextColor(Theme.text(this));
        title.setTextSize(26);
        title.setTypeface(Theme.display(this));
        title.setPadding(0, Ui.dp(this, 6), 0, 0);
        hero.addView(title);

        TextView sub = new TextView(this);
        sub.setText(R.string.hero_goal_sub);
        sub.setTextColor(Theme.dim(this));
        sub.setTextSize(13);
        sub.setPadding(0, Ui.dp(this, 6), 0, 0);
        hero.addView(sub);

        TextView open = new TextView(this);
        open.setText(R.string.hero_open);
        open.setTextColor(Theme.bg(this));
        open.setTypeface(Theme.display(this));
        open.setTextSize(15);
        open.setGravity(Gravity.CENTER);
        open.setBackground(Theme.pill(this, Theme.accent(this)));
        open.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 14);
        open.setLayoutParams(lp);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String[][] rec = Recent.list(MainActivity.this);
                if (rec.length > 0) {
                    Intent i = new Intent(MainActivity.this, ChaptersActivity.class);
                    i.putExtra("subject", rec[0][2]);
                    startActivity(i);
                } else {
                    openSection("bms");
                }
            }
        });
        hero.addView(open);
    }

    private void buildStats() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        statsCard.addView(row);
        Ui.stat(this, row, 0, getString(R.string.stat_streak));
        Ui.stat(this, row, 1, getString(R.string.stat_level));
        Ui.stat(this, row, 0, getString(R.string.stat_focus));

        TextView badges = new TextView(this);
        badges.setText(getString(R.string.badges_show, 0, 7));
        badges.setTextColor(Theme.accent(this));
        badges.setTextSize(13);
        badges.setPadding(0, Ui.dp(this, 12), 0, 0);
        badges.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.tb_badges, R.string.tb_badges_body); }
        });
        statsCard.addView(badges);
    }

    private void buildChips() {
        chip(chips, getString(R.string.chip_modules), new View.OnClickListener() {
            @Override public void onClick(View v) { openSection("bms"); }
        });
        chip(chips, getString(R.string.chip_rounds), new View.OnClickListener() {
            @Override public void onClick(View v) { openSection("rounds"); }
        });
        chip(chips, getString(R.string.chip_fav), new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.chip_fav, R.string.chip_fav_body); }
        });
        chip(chips, getString(R.string.chip_drama), new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.chip_drama, R.string.chip_drama_body); }
        });
        chip(chips, getString(R.string.chip_mozakerti), new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.chip_mozakerti, R.string.chip_mozakerti_body); }
        });
        chip(chips, getString(R.string.chip_anat3d), new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.chip_anat3d, R.string.chip_anat3d_body); }
        });
        chip(chips, getString(R.string.chip_qbank), new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.chip_qbank, R.string.chip_qbank_body); }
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
                    fill(Repo.get(MainActivity.this).sections());
                }
            });
            filters.addView(t);
        }
    }

    private void fill(java.util.List<Repo.Section> secs) {
        if (rows == null) return;
        rows.removeAllViews();
        int shown = 0;
        for (int i = 0; i < secs.size(); i++) {
            final Repo.Section s = secs.get(i);
            if (!matches(s.id)) continue;
            shown++;
            View v = getLayoutInflater().inflate(R.layout.item_section, rows, false);
            TextView no = (TextView) v.findViewById(R.id.no);
            no.setText(String.format(Locale.US, "%02d", shown));
            no.setTypeface(Theme.display(this));
            ((TextView) v.findViewById(R.id.name_ar)).setText(s.nameAr);
            ((TextView) v.findViewById(R.id.name_en)).setText(s.nameEn);
            TextView count = (TextView) v.findViewById(R.id.count);
            count.setText(String.valueOf(s.subjects.size()));
            count.setTypeface(Theme.display(this));
            v.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) { openSection(s.id); }
            });
            rows.addView(v);
        }
    }

    private boolean matches(String id) {
        if ("all".equals(filter)) return true;
        if ("basic".equals(filter)) return "bms".equals(id) || "path".equals(id);
        if ("modules".equals(filter)) return "sys".equals(id);
        return "rounds".equals(id) || "intern".equals(id);
    }

    private void fillContinue() {
        if (cont == null) return;
        cont.removeAllViews();
        String[][] rec = Recent.list(this);
        if (rec.length == 0) return;
        TextView h = new TextView(this);
        h.setText(R.string.continue_title);
        h.setTextColor(Theme.accent(this));
        h.setTextSize(12);
        h.setTypeface(Theme.display(this));
        h.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 4));
        cont.addView(h);
        for (int i = 0; i < rec.length; i++) {
            final String subject = rec[i][2];
            TextView t = new TextView(this);
            t.setText(rec[i][0]);
            t.setTextColor(Theme.text(this));
            t.setTextSize(15);
            t.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i2 = new Intent(MainActivity.this, ChaptersActivity.class);
                    i2.putExtra("subject", subject);
                    startActivity(i2);
                }
            });
            cont.addView(t);
        }
    }

    private void buildMore() {
        moreRow(getString(R.string.more_progress), new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, AccountActivity.class)); }
        });
        moreRow(getString(R.string.more_export), new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.more_export, R.string.more_backup_body); }
        });
        moreRow(getString(R.string.more_import), new View.OnClickListener() {
            @Override public void onClick(View v) { soon(R.string.more_import, R.string.more_backup_body); }
        });
    }

    private void moreRow(String label, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(Theme.dim(this));
        t.setTextSize(14);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        t.setOnClickListener(l);
        more.addView(t);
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

    private void openSection(String id) {
        Intent i = new Intent(this, SubjectsActivity.class);
        i.putExtra("section", id);
        startActivity(i);
    }

    private void soon(int titleRes, int bodyRes) {
        startActivity(SoonActivity.intent(this, getString(titleRes), getString(bodyRes)));
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    private void route() {
        if (routed) return;
        Intent it = getIntent();
        String screen = it == null ? null : it.getStringExtra("screen");
        if (screen == null) { routed = true; return; }
        routed = true;
        open(screen, it);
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
        } else if ("update".equals(screen)) {
            i = new Intent(this, UpdateActivity.class);
            if (src != null) {
                i.putExtra("probe", src.getBooleanExtra("probe", false));
                i.putExtra("check", src.getBooleanExtra("check", false));
                i.putExtra("download", src.getBooleanExtra("download", false));
            }
        } else if ("soon".equals(screen)) {
            i = SoonActivity.intent(this, getString(R.string.mi_cards), getString(R.string.mi_cards_body));
        } else if ("menu".equals(screen)) {
            i = new Intent(this, MenuActivity.class);
        } else if ("account".equals(screen)) {
            i = new Intent(this, AccountActivity.class);
        } else if ("allsubjects".equals(screen)) {
            i = new Intent(this, AllSubjectsActivity.class);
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
            try { unregisterReceiver(receiver); } catch (Throwable ignored) { }
        }
        super.onDestroy();
    }
}
