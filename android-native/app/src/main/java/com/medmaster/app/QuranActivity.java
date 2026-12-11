package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/** The 114 surahs, offline. Tap one to read it, with tafsir, recitation and a memorising mode. */
public class QuranActivity extends BaseActivity {

    public static final String MODE = "mode";       // read | hifz
    public static final String RECITER = "reciter"; // reciter id, empty = the first one
    public static final String SURAH = "surah";

    private LinearLayout host;
    private List<QuranRepo.Surah> all;
    private String query = "";
    private String mode = "read";
    private String reciter = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        mode = getIntent().getStringExtra(MODE) == null ? "read" : getIntent().getStringExtra(MODE);
        reciter = getIntent().getStringExtra(RECITER) == null ? "" : getIntent().getStringExtra(RECITER);
        String title = "hifz".equals(mode)
                ? S.t(this, "حفظ القرآن", "Memorise")
                : S.t(this, "القرآن الكريم", "Quran");
        String sub = S.t(this, "١١٤ سورة · نص عثماني · أوفلاين", "114 surahs · Uthmani · offline");
        if (reciter.length() > 0) {
            java.util.List<QuranRepo.Reciter> recs = QuranRepo.get(this).reciters();
            for (int i = 0; i < recs.size(); i++) {
                if (recs.get(i).id.equals(reciter)) {
                    sub = recs.get(i).name + "  ·  " + recs.get(i).rewaya;
                    break;
                }
            }
        }
        Ui.header(this, title, sub, true);

        EditText box = new EditText(this);
        box.setHint(S.t(this, "ابحث باسم السورة أو رقمها", "Search by name or number"));
        box.setTextSize(14);
        box.setSingleLine(true);
        box.setTextColor(Theme.text(this));
        box.setHintTextColor(Theme.faint(this));
        box.setBackgroundColor(Theme.surface(this));
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        host.addView(box);
        box.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                fill();
            }
        });

        all = QuranRepo.get(this).surahs();
        fill();
    }

    private void fill() {
        while (host.getChildCount() > 1) host.removeViewAt(1);
        for (int i = 0; i < all.size(); i++) {
            final QuranRepo.Surah s = all.get(i);
            String hay = (s.ar + " " + s.en + " " + s.n).toLowerCase(Locale.ROOT);
            if (query.length() > 0 && !hay.contains(query)) continue;
            TextView t = new TextView(this);
            t.setText(s.ar + "\n" + s.n + " · " + ("Meccan".equals(s.type) ? S.t(this, "مكية", "Meccan") : S.t(this, "مدنية", "Medinan"))
                    + " · " + S.n(this, s.ayahs.size()) + " " + S.t(this, "آية", "ayahs"));
            t.setTextSize(16);
            t.setTextColor(Theme.text(this));
            t.setLineSpacing(0, 1.4f);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(s.n); }
            });
            host.addView(t);
        }
    }

    private void open(int surah) {
        Intent i = new Intent(this, QuranReaderActivity.class);
        i.putExtra(QuranReaderActivity.SURAH, surah);
        i.putExtra(QuranReaderActivity.MODE, mode);
        i.putExtra(QuranReaderActivity.RECITER, reciter);
        startActivity(i);
    }
}
