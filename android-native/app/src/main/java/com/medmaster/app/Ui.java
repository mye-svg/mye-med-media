package com.medmaster.app;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

final class Ui {

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(c.getResources().getDisplayMetrics().density * v);
    }

    static void header(Activity a, String title, String sub, boolean back) {
        TextView t = (TextView) a.findViewById(R.id.h_title);
        TextView s = (TextView) a.findViewById(R.id.h_sub);
        if (t != null) t.setText(title == null ? "" : title);
        if (s != null) s.setText(sub == null ? "" : sub);
        ImageButton b = (ImageButton) a.findViewById(R.id.h_back);
        if (b != null) {
            if (back) {
                b.setVisibility(View.VISIBLE);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { ((Activity) v.getContext()).finish(); }
                });
            } else {
                b.setVisibility(View.INVISIBLE);
            }
        }
    }

    static void action(Activity a, View.OnClickListener l) {
        ImageButton b = (ImageButton) a.findViewById(R.id.h_action);
        if (b == null) return;
        b.setVisibility(View.VISIBLE);
        b.setOnClickListener(l);
    }
}
