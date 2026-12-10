package com.medmaster.app;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

/** Home: the app's sections, all read from assets/nav.json. */
public class MainActivity extends Activity {

    private SectionAdapter adapter;
    private BroadcastReceiver receiver;
    private boolean routed;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        Ui.header(this, "MYE_N", getString(R.string.home_sub), false);
        Ui.action(this, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SearchActivity.class));
            }
        });

        buildTools();

        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new SectionAdapter(new SectionAdapter.Listener() {
            @Override public void onClick(Repo.Section s) {
                Intent i = new Intent(MainActivity.this, SubjectsActivity.class);
                i.putExtra("section", s.id);
                startActivity(i);
            }
        });
        list.setAdapter(adapter);

        final Repo repo = Repo.get(this);
        repo.start();
        adapter.set(repo.sections());

        final TextView foot = (TextView) findViewById(R.id.foot);
        foot.setText("v" + versionName());

        repo.withIndex(new Repo.Ready() {
            @Override public void onReady() {
                adapter.set(repo.sections());
                int parts = 0, subs = 0;
                for (int i = 0; i < repo.sections().size(); i++) {
                    Repo.Section s = repo.sections().get(i);
                    subs += s.subjects.size();
                    for (int j = 0; j < s.subjects.size(); j++) parts += s.subjects.get(j).parts;
                }
                foot.setText("v" + versionName() + " · " + subs + " مادة · " + parts + " جزء · أوفلاين");
                route();
            }
        });

        receiver = Updater.receiver(this);
        Updater.check(this);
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
            t.setTextSize(13);
            t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            Theme.secondary(t);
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
            }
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
