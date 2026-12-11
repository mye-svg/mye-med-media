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

/** Hadith books bundled offline: Riyad as-Salihin and the Forty of an-Nawawi. */
public class HadithActivity extends BaseActivity {

    public static final String BOOK = "book";

    private LinearLayout host;
    private String book = "";
    private String query = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        book = getIntent().getStringExtra(BOOK) == null ? "" : getIntent().getStringExtra(BOOK);
        render();
    }

    private void render() {
        host.removeAllViews();
        QuranRepo repo = QuranRepo.get(this);
        if (book.length() == 0) {
            Ui.header(this, S.t(this, "الحديث", "Hadith"), S.t(this, "كتابان · أوفلاين", "two books · offline"), true);
            for (int i = 0; i < QuranRepo.BOOKS.length; i++) {
                final QuranRepo.Book b = repo.book(QuranRepo.BOOKS[i]);
                TextView t = row(b.title + "\n" + S.n(this, b.hadiths.size()) + " " + S.t(this, "حديث · ", "hadiths · ") + S.n(this, b.chapters.size()) + " " + S.t(this, "باب", "chapters"));
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Intent i = new Intent(HadithActivity.this, HadithActivity.class);
                        i.putExtra(BOOK, b.slug);
                        startActivity(i);
                    }
                });
                host.addView(t);
            }
            return;
        }

        final QuranRepo.Book b = repo.book(book);
        Ui.header(this, b.title, S.n(this, b.hadiths.size()) + " " + S.t(this, "حديث", "hadiths"), true);

        EditText box = new EditText(this);
        box.setHint(S.t(this, "ابحث في نص الأحاديث", "Search the hadith text"));
        box.setTextSize(14);
        box.setSingleLine(true);
        box.setTextColor(Theme.text(this));
        box.setHintTextColor(Theme.faint(this));
        box.setBackgroundColor(Theme.surface(this));
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        host.addView(box);

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        host.addView(list);
        fill(list, b, "");

        box.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable s) {
                fill(list, b, s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT));
            }
        });
    }

    private void fill(LinearLayout list, QuranRepo.Book b, String q) {
        list.removeAllViews();
        int shown = 0;
        for (int i = 0; i < b.hadiths.size() && shown < 300; i++) {
            QuranRepo.Hadith h = b.hadiths.get(i);
            if (q.length() > 0 && !h.ar.toLowerCase(Locale.ROOT).contains(q)) continue;
            String chapter = "";
            for (int c = 0; c < b.chapters.size(); c++) {
                if (b.chapters.get(c)[0].equals(String.valueOf(h.chapter))) { chapter = b.chapters.get(c)[1]; break; }
            }
            TextView t = new TextView(this);
            t.setText(h.n + " · " + chapter + "\n" + h.ar);
            t.setTextSize(15);
            t.setTextColor(Theme.text(this));
            t.setLineSpacing(0, 1.6f);
            t.setGravity(Gravity.END | Gravity.TOP);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            t.setLayoutParams(lp);
            list.addView(t);
            shown++;
        }
        if (shown == 0) {
            TextView t = new TextView(this);
            t.setText(S.t(this, "مفيش نتائج.", "Nothing found."));
            t.setTextColor(Theme.faint(this));
            t.setTextSize(13);
            t.setPadding(0, Ui.dp(this, 18), 0, 0);
            list.addView(t);
        }
    }

    private TextView row(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(16);
        t.setTextColor(Theme.text(this));
        t.setLineSpacing(0, 1.35f);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        t.setBackground(Theme.card(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        return t;
    }
}
