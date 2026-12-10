package com.medmaster.app;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Locale;

/** Home: wordmark, the numbers, the tools row and the numbered index of sections. */
public class MainActivity extends BaseActivity {

    private BroadcastReceiver receiver;
    private boolean routed;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // a launcher shortcut / test run can ask for the other language: store it, then rebuild
        String want = getIntent() == null ? null : getIntent().getStringExtra("lang");
        if (want != null && !want.equals(Lang.code(this))) {
            Lang.set(this, want);
            recreate();
            return;
        }
        Theme.apply(this);
        setContentView(R.layout.activity_main);

        TextView word = (TextView) findViewById(R.id.word);
        word.setTypeface(Theme.display(this));
        SpannableString mark = new SpannableString("MYE_N");
        mark.setSpan(new ForegroundColorSpan(Theme.accent(this)), 4, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        word.setText(mark);

        TextView lang = (TextView) findViewById(R.id.lang);
        if (lang != null) {
            lang.setTypeface(Theme.display(this));
            lang.setText(Lang.isArabic(this) ? "EN" : "ع");
            lang.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Lang.toggle(MainActivity.this); }
            });
        }

        Ui.action(this, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SearchActivity.class));
            }
        });

        Ui.bottomNav(this, "home");
        buildTools();

        final Repo repo = Repo.get(this);
        repo.start();
        fillRows(repo.sections());

        final TextView foot = (TextView) findViewById(R.id.foot);
        foot.setText("v" + versionName());

        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                fillRows(repo.sections());
                int parts = 0, subs = 0;
                for (int i = 0; i < repo.sections().size(); i++) {
                    Repo.Section s = repo.sections().get(i);
                    subs += s.subjects.size();
                    for (int j = 0; j < s.subjects.size(); j++) parts += s.subjects.get(j).parts;
                }
                showNumbers(repo.sections().size(), subs, parts);
                foot.setText(getString(R.string.foot_line, versionName(), subs, String.format(Locale.US, "%,d", parts)));
                route();
            }
        });

        receiver = Updater.receiver(this);
        Updater.check(this);
    }

    /** the six sections, drawn straight into the page instead of into their own scrolling box */
    private void fillRows(java.util.List<Repo.Section> secs) {
        LinearLayout rows = (LinearLayout) findViewById(R.id.rows);
        if (rows == null) return;
        rows.removeAllViews();
        for (int i = 0; i < secs.size(); i++) {
            final Repo.Section s = secs.get(i);
            View v = getLayoutInflater().inflate(R.layout.item_section, rows, false);
            TextView no = (TextView) v.findViewById(R.id.no);
            no.setText(String.format(Locale.US, "%02d", i + 1));
            no.setTypeface(Theme.display(this));
            ((TextView) v.findViewById(R.id.name_ar)).setText(s.nameAr);
            ((TextView) v.findViewById(R.id.name_en)).setText(s.nameEn);
            TextView count = (TextView) v.findViewById(R.id.count);
            count.setText(String.valueOf(s.subjects.size()));
            count.setTypeface(Theme.display(this));
            v.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    Intent i2 = new Intent(MainActivity.this, SubjectsActivity.class);
                    i2.putExtra("section", s.id);
                    startActivity(i2);
                }
            });
            rows.addView(v);
        }
    }

    private void showNumbers(int sections, int subjects, int parts) {
        TextView lead = (TextView) findViewById(R.id.lead);
        lead.setText(getString(R.string.home_lead, sections, subjects, String.format(Locale.US, "%,d", parts)));

        LinearLayout row = (LinearLayout) findViewById(R.id.stats);
        row.removeAllViews();
        Ui.stat(this, row, sections, getString(R.string.stat_sections));
        Ui.stat(this, row, subjects, getString(R.string.stat_subjects));
        Ui.stat(this, row, parts, getString(R.string.stat_parts));
    }

    private void addStat(LinearLayout row, int value, String label) {
        LinearLayout cell = new LinearLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(Ui.dp(this, 14));
        cell.setLayoutParams(lp);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(0, Ui.dp(this, 12), 0, 0);

        TextView v = new TextView(this);
        v.setText(String.format(Locale.US, "%,d", value));
        v.setTypeface(Theme.display(this));
        v.setTextSize(26);
        v.setTextColor(Theme.text(this));
        cell.addView(v);

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(10);
        l.setTextColor(Theme.faint(this));
        cell.addView(l);

        row.addView(cell);
    }

    /** The tools row: the screens that are not a drill-down of a subject. */
    private void buildTools() {
        LinearLayout row = (LinearLayout) findViewById(R.id.tools);
        String[] labels = {
                getString(R.string.tool_lessons),
                getString(R.string.tool_audio),
                getString(R.string.tool_pdf),
                getString(R.string.tool_update)
        };
        String[] screens = {"lessons", "audio", "pdf", "update"};
        for (int i = 0; i < labels.length; i++) {
            TextView t = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(Ui.dp(this, 8));
            t.setLayoutParams(lp);
            t.setText(labels[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(12);
            t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            Theme.chip(t);
            final String screen = screens[i];
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(screen, null); }
            });
            row.addView(t);
        }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    /** Entry for screenshots and deep links: --es screen part --es subj anat --ei chap 1 --ei part 1 */
    private void route() {
        if (routed) return;
        Intent it = getIntent();
        if (it == null) return;
        String screen = it.getStringExtra("screen");
        if (screen == null) return;
        routed = true;
        open(screen, it);
    }

    private void open(String screen, Intent src) {
        Intent i;
        if ("subjects".equals(screen)) {
            i = new Intent(this, SubjectsActivity.class);
            if (src != null) i.putExtra("section", src.getStringExtra("section"));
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
        } else if ("subjects".equals(screen)) {
            i = new Intent(this, SubjectsActivity.class);
            i.putExtra("section", src == null ? "bms" : src.getStringExtra("section"));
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
