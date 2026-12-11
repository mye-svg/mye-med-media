package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Cross-device sync: the account, the last run, and a button that really talks to /api/sync. */
public class SyncActivity extends BaseActivity {

    private TextView who, state, count, run;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "المزامنة بين الأجهزة", "Cross-device sync"),
                S.t(this, "بنفس حساب الموقع", "The same account as the site"), true);

        who = Blocks.p(this, "");
        host.addView(who);

        count = Blocks.p(this, "");
        count.setTextColor(Theme.dim(this));
        host.addView(count);

        state = Blocks.p(this, "");
        state.setTextColor(Theme.dim(this));
        host.addView(state);

        run = Blocks.btn(this, S.t(this, "زامن دلوقتي", "Sync now"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { go(); }
        });
        host.addView(run);

        TextView open = Blocks.btn(this, S.t(this, "افتح حسابي", "Open my account"), false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(SyncActivity.this, Auth.signedIn(SyncActivity.this)
                        ? AccountActivity.class : SignInActivity.class));
            }
        });
        host.addView(open);

        refresh();
        if (Auth.signedIn(this) && Auth.pending(this)) go();
    }

    private void refresh() {
        if (Auth.signedIn(this)) {
            who.setText(S.t(this, "داخل بحساب: ", "Signed in as: ") + Auth.email(this));
            run.setVisibility(View.VISIBLE);
        } else {
            who.setText(S.t(this, "مش داخل بحساب.", "Not signed in."));
            run.setVisibility(View.GONE);
        }
        count.setText(S.t(this, "المحفوظ على الجهاز: ", "Saved on this phone: ") + S.n(this, Fav.all(this).size()));
        long last = Auth.lastSync(this);
        if (last == 0) {
            state.setText(Auth.signedIn(this)
                    ? S.t(this, "لسه ما اتزامنتش.", "Not synced yet.")
                    : S.t(this, "سجّل دخول عشان المزامنة تشتغل.", "Sign in so sync can run."));
        } else {
            java.text.DateFormat df = java.text.DateFormat.getDateTimeInstance(
                    java.text.DateFormat.SHORT, java.text.DateFormat.SHORT);
            state.setText(S.t(this, "آخر مزامنة: ", "Last sync: ") + df.format(new java.util.Date(last))
                    + (Auth.pending(this) ? S.t(this, " · فيه تغييرات مستنية", " · changes waiting") : ""));
        }
    }

    private void go() {
        if (!Auth.signedIn(this)) {
            startActivity(new Intent(this, SignInActivity.class));
            return;
        }
        run.setEnabled(false);
        state.setText(S.t(this, "بنتزامن…", "Syncing…"));
        new Thread(new Runnable() {
            @Override public void run() {
                final Sync.Result r = Sync.syncNow(SyncActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        run.setEnabled(true);
                        refresh();
                        state.setText(r.message);
                    }
                });
            }
        }, "mye-sync-now").start();
    }
}
