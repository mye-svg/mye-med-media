package com.medmaster.app;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The comparison tables students keep asking for: one card per table, one line per drug. */
public class CompareActivity extends BaseActivity {

    private static final String SOURCE = "https://www.cdc.gov/diabetes/about/how-to-use-insulin.html";
    private static final String[][] TABLES = {
        {"أنواع الأنسولين | Insulin types",
            "سريع المفعول | البداية: 15 دقيقة | الذروة: ساعة | المدة: 2–4 ساعات",
            "سريع المفعول بالاستنشاق | البداية: 10–15 دقيقة | الذروة: 30 دقيقة | المدة: 3 ساعات",
            "الأنسولين العادي (قصير المفعول) | البداية: 30 دقيقة | الذروة: 2–3 ساعات | المدة: 3–6 ساعات",
            "متوسط المفعول | البداية: 2–4 ساعات | الذروة: 4–12 ساعة | المدة: 12–18 ساعة",
            "طويل المفعول | البداية: ساعتان | من غير ذروة | المدة: لحد 24 ساعة",
            "فائق الطول | البداية: 6 ساعات | من غير ذروة | المدة: 36 ساعة أو أكتر",
            "مخلوط مسبقاً | البداية: 5–60 دقيقة | الذروة بتختلف | المدة: 10–16 ساعة"}
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "جداول مقارنة", "Comparison tables"),
                S.t(this, "البداية والذروة والمدة", "onset, peak and duration"), true);
        host.addView(Blocks.p(this, S.t(this,
                "للمذاكرة. الأزمنة تقديرية وبتختلف حسب المستحضر ومن شخص للتاني. مش تعليمات جرعات أو مواعيد حقن.",
                "For study. Times are approximate and vary by product and person. Not dosing or injection instructions.")));
        SourceButton.add(this, host, "CDC · Types of insulin", SOURCE);
        for (int t = 0; t < TABLES.length; t++) {
            String[] table = TABLES[t];
            host.addView(Blocks.h2(this, table[0]));
            for (int r = 1; r < table.length; r++) {
                LinearLayout card = Blocks.card(this);
                String[] cells = table[r].split(" \\| ");
                TextView name = new TextView(this);
                name.setText(cells[0]);
                name.setTextColor(Theme.text(this));
                name.setTextSize(14);
                name.setTypeface(Theme.display(this));
                card.addView(name);
                for (int c = 1; c < cells.length; c++) {
                    TextView v = Blocks.p(this, Bidi.wrap(cells[c]));
                    v.setTextColor(c == cells.length - 1 ? Theme.faint(this) : Theme.dim(this));
                    card.addView(v);
                }
                host.addView(card);
            }
        }
    }
}
