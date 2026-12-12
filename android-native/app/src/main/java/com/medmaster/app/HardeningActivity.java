package com.medmaster.app;

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shows what the app's hardening rules actually do on this build, one line per rule. */
public class HardeningActivity extends BaseActivity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "فحص التحصين", "Hardening check"),
                S.t(this, "اللي بيترفض فعلاً على الجهاز", "what the app actually refuses"), true);
        final TextView out = new TextView(this);
        out.setTextSize(11);
        out.setTextColor(Theme.dim(this));
        out.setText(S.t(this, "بيشتغل…", "Running…"));
        host.addView(out, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        HardeningProof.start(this, new HardeningProof.Cb() {
            @Override public void onReport(String text) {
                if (isFinishing() || isDestroyed()) return;
                out.setText(text);
            }
        });
    }
}
