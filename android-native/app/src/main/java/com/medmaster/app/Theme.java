package com.medmaster.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.widget.TextView;

/**
 * One place for the app's look. Every colour, corner radius and surface used by the screens comes
 * from here or from res/values/colors.xml, so picking another design direction is a values swap
 * (colours + radii) instead of rewriting screens.
 */
final class Theme {

    private Theme() { }

    static int color(Context c, int id) {
        if (Build.VERSION.SDK_INT >= 23) return c.getResources().getColor(id, c.getTheme());
        return c.getResources().getColor(id);
    }

    static int bg(Context c) { return color(c, R.color.bg); }
    static int surface(Context c) { return color(c, R.color.surface); }
    static int surface2(Context c) { return color(c, R.color.surface2); }
    static int line(Context c) { return color(c, R.color.line); }
    static int text(Context c) { return color(c, R.color.text); }
    static int dim(Context c) { return color(c, R.color.text_dim); }
    static int faint(Context c) { return color(c, R.color.text_faint); }
    static int accent(Context c) { return color(c, R.color.accent); }

    /** call first in onCreate: window background, status bar and navigation bar */
    static void apply(Activity a) {
        // direction follows the UI language, not the device locale
        a.getWindow().getDecorView().setLayoutDirection(
                Lang.isArabic(a) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        a.getWindow().setBackgroundDrawable(new ColorDrawable(bg(a)));
        if (Build.VERSION.SDK_INT >= 21) {
            a.getWindow().setStatusBarColor(bg(a));
            a.getWindow().setNavigationBarColor(bg(a));
        }
    }


    /** solid pill: chips, filter toggles and the accent call to action */
    static Drawable pill(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(Ui.dp(c, 18));
        return g;
    }

    /** rounded card surface shared by rows, cards and panels */
    static Drawable card(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(surface(c));
        g.setCornerRadius(Ui.dp(c, 18));
        g.setStroke(Math.max(1, Ui.dp(c, 1)), line(c));
        return g;
    }

    static void card(View v) { v.setBackground(card(v.getContext())); }

    /** filled accent button: the primary action on a screen */
    static void primary(TextView b) {
        Context c = b.getContext();
        GradientDrawable g = new GradientDrawable();
        g.setColor(accent(c));
        g.setCornerRadius(Ui.dp(c, 14));
        b.setBackground(g);
        b.setTextColor(bg(c));
        b.setTypeface(Typeface.DEFAULT_BOLD);
    }

    /** outline button: secondary actions */
    static void secondary(TextView b) {
        Context c = b.getContext();
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.TRANSPARENT);
        g.setCornerRadius(Ui.dp(c, 14));
        g.setStroke(Math.max(1, Ui.dp(c, 1)), line(c));
        b.setBackground(g);
        b.setTextColor(text(c));
    }

    /** condensed heavy face for numbers, counts and labels */
    static Typeface display(Context c) { return Typeface.create("sans-serif-condensed", Typeface.BOLD); }

    /** serif face for the big Arabic headings */
    static Typeface serif(Context c) { return Typeface.create("serif", Typeface.BOLD); }

    static Typeface body(Context c) { return Typeface.create("sans-serif", Typeface.NORMAL); }

    /** small outlined chip: the tools row on the home screen */
    static void chip(TextView t) {
        Context c = t.getContext();
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.TRANSPARENT);
        g.setCornerRadius(Ui.dp(c, 10));
        g.setStroke(Math.max(1, Ui.dp(c, 1)), line(c));
        t.setBackground(g);
        t.setTextColor(text(c));
        t.setTypeface(body(c));
    }
}
