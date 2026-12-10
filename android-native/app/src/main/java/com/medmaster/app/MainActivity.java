package com.medmaster.app;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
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
        if ("subjects".equals(screen)) {
            Intent i = new Intent(this, SubjectsActivity.class);
            i.putExtra("section", it.getStringExtra("section"));
            startActivity(i);
        } else if ("chapters".equals(screen)) {
            Intent i = new Intent(this, ChaptersActivity.class);
            i.putExtra("subject", it.getStringExtra("subj"));
            startActivity(i);
        } else if ("part".equals(screen)) {
            Intent i = new Intent(this, PartActivity.class);
            i.putExtra("subject", it.getStringExtra("subj"));
            i.putExtra("chap", it.getIntExtra("chap", 1));
            i.putExtra("part", it.getIntExtra("part", 1));
            startActivity(i);
        } else if ("search".equals(screen)) {
            Intent i = new Intent(this, SearchActivity.class);
            i.putExtra("q", it.getStringExtra("q"));
            startActivity(i);
        }
    }

    @Override protected void onDestroy() {
        if (receiver != null) {
            try { unregisterReceiver(receiver); } catch (Throwable ignored) { }
        }
        super.onDestroy();
    }
}
