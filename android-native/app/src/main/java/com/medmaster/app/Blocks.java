package com.medmaster.app;

import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small building pieces shared by the newer screens, so they all look the same. */
final class Blocks {

    private Blocks() { }

    static TextView h1(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(Bidi.wrap(text));
        t.setTextColor(Theme.text(c));
        t.setTextSize(19);
        t.setTypeface(Theme.display(c));
        t.setPadding(0, Ui.dp(c, 18), 0, Ui.dp(c, 4));
        return t;
    }

    static TextView h2(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(Bidi.wrap(text));
        t.setTextColor(Theme.accent(c));
        t.setTextSize(12);
        t.setTypeface(Theme.display(c));
        t.setPadding(0, Ui.dp(c, 16), 0, Ui.dp(c, 6));
        return t;
    }

    static TextView p(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(Bidi.wrap(text));
        t.setTextColor(Theme.dim(c));
        t.setTextSize(13);
        t.setLineSpacing(0, 1.55f);
        t.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 6));
        return t;
    }

    static TextView mono(Context c, String text) {
        TextView t = p(c, text);
        t.setTextColor(Theme.text(c));
        t.setTextSize(13);
        return t;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12));
        l.setBackground(Theme.card(c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 8);
        l.setLayoutParams(lp);
        return l;
    }

    static TextView btn(Context c, String text, boolean primary, View.OnClickListener l) {
        TextView t = new TextView(c);
        t.setText(Bidi.wrap(text));
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12));
        if (primary) Theme.primary(t); else Theme.secondary(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 8);
        t.setLayoutParams(lp);
        t.setOnClickListener(l);
        return t;
    }

    static EditText input(Context c, String hint, int type) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setInputType(type);
        e.setTextColor(Theme.text(c));
        e.setHintTextColor(Theme.faint(c));
        e.setTextSize(14);
        e.setBackground(Theme.card(c));
        e.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
        return e;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    static LinearLayout.LayoutParams weight(int w) {
        return new LinearLayout.LayoutParams(w, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    static int inputNumber() { return InputType.TYPE_CLASS_NUMBER; }
}
