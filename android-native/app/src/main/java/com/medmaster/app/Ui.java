package com.medmaster.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import java.util.Locale;

final class Ui {

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(c.getResources().getDisplayMetrics().density * v);
    }

    static void header(Activity a, String title, String sub, boolean back) {
        TextView t = (TextView) a.findViewById(R.id.h_title);
        TextView s = (TextView) a.findViewById(R.id.h_sub);
        if (t != null) {
            String head = title == null ? "" : title;
            t.setText(head);
            // a long episode or file name keeps its whole text: smaller type, one more line
            if (head.length() > 34) {
                t.setTextSize(19);
                t.setMaxLines(3);
            } else {
                t.setTextSize(26);
                t.setMaxLines(2);
            }
        }
        if (s != null) s.setText(sub == null ? "" : sub);
        ImageButton b = (ImageButton) a.findViewById(R.id.h_back);
        if (b != null) {
            // the platform can draw its own button plate behind the arrow on some screens
            b.setBackground(null);
            // and a focused view gets a grey highlight square from colorControlHighlight
            if (android.os.Build.VERSION.SDK_INT >= 26) b.setDefaultFocusHighlightEnabled(false);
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

    /** The bottom tabs: الرئيسية / المواد / البحث / حسابي. */
    static void bottomNav(final Activity a, String active) {
        int[] ids = {R.id.nav_home, R.id.nav_subjects, R.id.nav_search, R.id.nav_account};
        String[] keys = {"home", "subjects", "search", "account"};
        for (int i = 0; i < ids.length; i++) {
            final TextView t = (TextView) a.findViewById(ids[i]);
            if (t == null) continue;
            final String key = keys[i];
            boolean on = key.equals(active);
            t.setTextColor(on ? Theme.accent(a) : Theme.faint(a));
            t.setTypeface(on ? Theme.display(a) : Theme.body(a));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (key.equals(active)) return;
                    Intent i = null;
                    if ("home".equals(key)) {
                        i = new Intent(a, MainActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    } else if ("subjects".equals(key)) {
                        i = new Intent(a, AllSubjectsActivity.class);
                    } else if ("search".equals(key)) {
                        i = new Intent(a, SearchActivity.class);
                    } else {
                        i = new Intent(a, AccountActivity.class);
                    }
                    a.startActivity(i);
                    if (!(a instanceof MainActivity)) a.finish();
                }
            });
        }
    }

    /** one number + label cell of a stats row */
    static void stat(Activity a, LinearLayout row, int value, String label) {
        LinearLayout cell = new LinearLayout(a);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(dp(a, 14));
        cell.setLayoutParams(lp);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(0, dp(a, 12), 0, 0);

        TextView v = new TextView(a);
        v.setText(S.n(a, value));
        v.setTypeface(Theme.display(a));
        v.setTextSize(26);
        v.setTextColor(Theme.text(a));
        cell.addView(v);

        TextView l = new TextView(a);
        l.setText(label);
        l.setTextSize(10);
        l.setTextColor(Theme.faint(a));
        cell.addView(l);
        row.addView(cell);
    }
}
