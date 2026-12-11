package com.medmaster.app;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** The seven badges, each one showing the real number behind it. */
public class BadgesActivity extends BaseActivity {

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        List<Stats.Badge> all = Stats.badges(this);
        int got = Stats.earned(this);
        Ui.header(this, S.t(this, "الأوسمة", "Badges"),
                S.f(this, R.string.badges_show, got, all.size()), true);

        for (int i = 0; i < all.size(); i++) {
            Stats.Badge b = all.get(i);
            host.addView(card(b, i + 1));
        }

        TextView note = new TextView(this);
        note.setText(S.t(this,
                "الأوسمة بتتفتح من اللي بتعمله فعلاً على الجهاز: كويزات، إجابات صح، دقايق مذاكرة، وأيام متتابعة.",
                "Badges open from what you actually do on this phone: quizzes, right answers, study minutes and days in a row."));
        note.setTextColor(Theme.faint(this));
        note.setTextSize(12);
        note.setLineSpacing(0, 1.4f);
        note.setPadding(Ui.dp(this, 18), Ui.dp(this, 22), Ui.dp(this, 18), Ui.dp(this, 22));
        host.addView(note);
    }

    private View card(Stats.Badge b, int no) {
        boolean on = b.earned();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        card.setBackground(Theme.card(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 14), Ui.dp(this, 5), Ui.dp(this, 14), Ui.dp(this, 5));
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top);

        TextView num = new TextView(this);
        num.setText(S.f(this, R.string.badge_no, no));
        num.setTextSize(12);
        num.setTextColor(on ? Theme.accent(this) : Theme.faint(this));
        num.setTypeface(Theme.display(this));
        num.setPadding(0, 0, Ui.dp(this, 10), 0);
        top.addView(num);

        TextView title = new TextView(this);
        title.setText(Lang.isArabic(this) ? b.titleAr : b.titleEn);
        title.setTextSize(16);
        title.setTextColor(on ? Theme.text(this) : Theme.dim(this));
        title.setTypeface(Theme.display(this));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(tlp);
        top.addView(title);

        TextView state = new TextView(this);
        state.setText(on ? S.t(this, "مفتوح", "open") : S.t(this, "مقفول", "locked"));
        state.setTextSize(12);
        state.setTextColor(on ? Theme.accent(this) : Theme.faint(this));
        top.addView(state);

        TextView prog = new TextView(this);
        int have = Math.min(b.have, b.need);
        prog.setText(S.n(this, have) + " / " + S.n(this, b.need));
        prog.setTextSize(12);
        prog.setTextColor(Theme.faint(this));
        prog.setPadding(0, Ui.dp(this, 8), 0, 0);
        card.addView(prog);

        View bar = new View(this);
        int pct = b.need == 0 ? 100 : (int) (have * 100L / b.need);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                0, Ui.dp(this, 3));
        bar.setBackground(Theme.pill(this, on ? Theme.accent(this) : Theme.line(this)));
        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(Theme.pill(this, Theme.surface2(this)));
        track.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 3));
        trackLp.topMargin = Ui.dp(this, 8);
        track.setLayoutParams(trackLp);
        blp.weight = Math.max(pct, 0);
        bar.setLayoutParams(blp);
        LinearLayout rest = new LinearLayout(this);
        rest.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, 3), Math.max(100 - pct, 0.0001f)));
        track.addView(bar);
        track.addView(rest);
        card.addView(track);

        return card;
    }
}
