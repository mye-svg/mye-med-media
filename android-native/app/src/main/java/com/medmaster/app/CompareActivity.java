package com.medmaster.app;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The comparison tables students keep asking for: one card per table, one line per drug. */
public class CompareActivity extends BaseActivity {

    private static final String SOURCE = "https://www.cdc.gov/diabetes/about/how-to-use-insulin.html";
    private static final String[][] TABLES = {
        {"أنواع الأنسولين | Insulin types",
            "سريع المفعول | البداية: ١٥ دقيقة | الذروة: ساعة | المدة: ٢–٤ ساعات",
            "سريع المفعول بالاستنشاق | البداية: ١٠–١٥ دقيقة | الذروة: ٣٠ دقيقة | المدة: ٣ ساعات",
            "الأنسولين العادي (قصير المفعول) | البداية: ٣٠ دقيقة | الذروة: ٢–٣ ساعات | المدة: ٣–٦ ساعات",
            "متوسط المفعول | البداية: ٢–٤ ساعات | الذروة: ٤–١٢ ساعة | المدة: ١٢–١٨ ساعة",
            "طويل المفعول | البداية: ساعتان | من غير ذروة | المدة: لحد ٢٤ ساعة",
            "فائق الطول | البداية: ٦ ساعات | من غير ذروة | المدة: ٣٦ ساعة أو أكتر",
            "مخلوط مسبقاً | البداية: ٥–٦٠ دقيقة | الذروة بتختلف | المدة: ١٠–١٦ ساعة"}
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
                    TextView v = Blocks.p(this, cells[c]);
                    v.setTextColor(c == cells.length - 1 ? Theme.faint(this) : Theme.dim(this));
                    card.addView(v);
                }
                host.addView(card);
            }
        }
    }
}
