package com.medmaster.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

/** Tell a colleague about the app: one tap to share, one to copy the link. */
public class ShareActivity extends BaseActivity {

    private static final String LINK = "https://mye-med.pages.dev";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "أوصي الصور", "Recommend MYE_N"),
                S.t(this, "شارك التطبيق مع زميل", "share it with a colleague"), true);
        host.addView(Blocks.p(this, S.t(this,
                "لو التطبيق عجبك، ابعته لزميل في الدفعة. الرسالة جاهزة وفيها اللينك، وبتفتح واتساب أو أي تطبيق تاني على الموبايل.",
                "If the app helps you, send it to a classmate. The message is ready with the link and opens WhatsApp or any other app on the phone.")));

        final String body = S.t(this,
                "جرب \u2066MYE_N\u2069 — تطبيق منهج طب بيشتغل أوفلاين: المواد والأجزاء، بنك أسئلة، أدوية، تشريح 3D، قرآن وتجويد، وحاسبات طبية.\n" + LINK,
                "Try MYE_N, an offline med-school app: subjects and parts, a question bank, drugs, 3D anatomy, Quran and tajweed, and medical calculators.\n" + LINK);

        host.addView(Blocks.h2(this, S.t(this, "نص الرسالة", "The message")));
        host.addView(Blocks.mono(this, body));

        host.addView(Blocks.btn(this, S.t(this, "شارك", "Share"), true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name));
                i.putExtra(Intent.EXTRA_TEXT, body);
                try { startActivity(Intent.createChooser(i, S.t(ShareActivity.this, "شارك عن طريق", "Share with"))); }
                catch (Throwable t) { copy(body); }
            }
        }));
        host.addView(Blocks.btn(this, S.t(this, "انسخ اللينك", "Copy the link"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { copy(LINK); }
        }));
    }

    private void copy(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("MYE_N", text));
            Toast.makeText(this, S.t(this, "اتنسخ.", "Copied."), Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, S.t(this, "النسخ مش متاح.", "Copy is not available."), Toast.LENGTH_SHORT).show();
        }
    }
}
