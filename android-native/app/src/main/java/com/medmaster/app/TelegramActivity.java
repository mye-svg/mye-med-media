package com.medmaster.app;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** The Telegram bots and contacts the site links to. Tapping one opens Telegram itself. */
public class TelegramActivity extends BaseActivity {

    private static final String[][] BOTS = {
            {"MYE_N Helper — دعم", "https://t.me/MohammedYoussefHelper_bot"},
            {"تيليجرام — تواصل", "https://t.me/Elbarhomy0"},
            {"NUB Files", "https://t.me/NUBFiles_bot"},
            {"Medical Bot (New System)", "https://t.me/Medical_Newbot"},
            {"Future Doctors BOT", "https://t.me/Medical_194_bot"},
            {"Physiology — Dr. Mohammed Elsharif", "https://t.me/M_Elsharifbot"},
            {"Introduction Modules Bot", "https://t.me/Introduction_ModulesBot"},
            {"Ahmed Fathy AUD", "https://t.me/AUData_bot"},
            {"Shebl USMLE", "https://t.me/Shebl_USMLE"},
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "بوتات تيليجرام", "Telegram bots"), BOTS.length + " " + S.t(this, "بوت وحساب", "bots and contacts"), true);

        TextView note = new TextView(this);
        note.setText(S.t(this, "الدوس على أي بوت بيفتح تيليجرام نفسه.", "Tapping a bot opens Telegram itself."));
        note.setTextColor(Theme.faint(this));
        note.setTextSize(12);
        host.addView(note);

        for (int i = 0; i < BOTS.length; i++) {
            final String url = BOTS[i][1];
            TextView t = new TextView(this);
            t.setText(BOTS[i][0] + "\n" + url.replace("https://", ""));
            t.setTextSize(15);
            t.setTextColor(Theme.text(this));
            t.setLineSpacing(0, 1.35f);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(TelegramActivity.this,
                                S.t(TelegramActivity.this, "مفيش تطبيق يفتح اللينك ده", "Nothing can open that link"),
                                Toast.LENGTH_SHORT).show();
                    }
                }
            });
            host.addView(t);
        }
    }
}
