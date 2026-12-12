package com.medmaster.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * The two 3D atlases that were on the old app. Each one downloads its light copy once (about 69 MB
 * together) and then opens offline inside the app; the heavy layers stay optional.
 */
public class AtlasActivity extends BaseActivity {

    private boolean askedTotal;

    private LinearLayout host;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);
        // the layered atlas ships inside the APK: seed it before the card decides what to show
        LayerStore.seedFromAssets(this);
        build();
    }

    private void build() {
        host.removeAllViews();
        Ui.header(this, S.t(this, "تشريح 3D", "3D anatomy"), S.t(this, "تنزيل مرة واحدة · بعدها أوفلاين", "download once · then offline"), true);

        TextView note = new TextView(this);
        note.setText(S.t(this,
                "التنزيل بيحصل مرة واحدة وبيتحفظ على الجهاز، وبعدها بيفتح من غير إنترنت. الحجم بيتحسب من ملف الأطلس نفسه. الطبقات الثقيلة وشرائح الأشعة مش موجودة في النسخة دي.",
                "The light copy of both atlases is about 69 MB (36 + 32). It downloads once, stays on the phone and opens without a connection. Heavy layers and scan slices are not included."));
        note.setTextColor(Theme.faint(this));
        note.setTextSize(12);
        note.setLineSpacing(0, 1.5f);
        host.addView(note);

        layerCard(host);

        final AtlasStore.Atlas[] list = AtlasStore.all();
        for (int i = 0; i < list.length; i++) {
            final AtlasStore.Atlas a = list[i];
            boolean ready = AtlasStore.ready(this, a);
            long onDisk = AtlasStore.sizeOnDisk(this, a);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
            card.setBackground(Theme.card(this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 12);
            card.setLayoutParams(lp);

            TextView t = new TextView(this);
            t.setText(a.title);
            t.setTextSize(17);
            t.setTextColor(Theme.text(this));
            t.setTypeface(Theme.display(this));
            card.addView(t);

            final TextView state = new TextView(this);
            state.setText(stateText(a, ready, onDisk));
            state.setTextSize(12);
            state.setTextColor(ready ? Theme.accent(this) : Theme.faint(this));
            state.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));
            card.addView(state);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            long total = AtlasStore.total(this, a);
            String dlLabel = ready
                    ? S.t(this, "إعادة التنزيل", "Download again")
                    : onDisk > 0
                        ? S.t(this, "كمّل التنزيل", "Continue the download")
                        : total > 0
                            ? S.t(this, "تنزيل — ", "Download — ") + amount(total)
                            : S.t(this, "تنزيل", "Download");
            TextView download = btn(dlLabel, !ready);
            TextView open = btn(S.t(this, "افتح", "Open"), ready);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            blp.setMarginEnd(Ui.dp(this, 8));
            download.setLayoutParams(blp);
            open.setLayoutParams(blp);
            open.setEnabled(ready);
            open.setAlpha(ready ? 1f : 0.4f);
            download.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    start(a, state);
                }
            });
            open.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!AtlasStore.ready(AtlasActivity.this, a)) return;
                    Intent i = new Intent(AtlasActivity.this, AtlasViewActivity.class);
                    i.putExtra(AtlasViewActivity.ATLAS_ID, a.id);
                    startActivity(i);
                }
            });
            row.addView(download);
            row.addView(open);
            card.addView(row);

            final TextView why = new TextView(this);
            why.setTextSize(11);
            why.setTextColor(Theme.faint(this));
            why.setPadding(0, Ui.dp(this, 6), 0, 0);
            why.setText(ready ? "" : S.t(this, "زر «افتح» بيتفتح بعد ما التنزيل يخلص",
                    "«Open» unlocks when the download finishes"));
            card.addView(why);
            host.addView(card);
        }

        if (!askedTotal) {
            askedTotal = true;
            for (int i = 0; i < AtlasStore.all().length; i++) {
                final AtlasStore.Atlas a = AtlasStore.all()[i];
                if (AtlasStore.total(this, a) != 0) continue;
                AtlasStore.fetchTotal(this, a, new Runnable() {
                    @Override public void run() { ui.post(new Runnable() { @Override public void run() { build(); } }); }
                });
            }
        }

        TextView explorer = btn(S.t(this, "مستكشف الصور — أوفلاين", "Picture explorer — offline"), false);
        explorer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(AtlasActivity.this, AnatomyActivity.class)); }
        });
        host.addView(explorer);
    }


    /** the layered atlas: about four megabytes, seven files, opens in the /layers viewer */
    private void layerCard(LinearLayout host) {
        boolean ready = LayerStore.ready(this);
        long onDisk = LayerStore.sizeOnDisk(this);
        long total = LayerStore.total(this);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        card.setBackground(Theme.card(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 12);
        card.setLayoutParams(lp);

        TextView t = new TextView(this);
        t.setText(S.t(this, "الأطلس الطبقي — الجديد", "Layered atlas — new"));
        t.setTextSize(17);
        t.setTextColor(Theme.text(this));
        t.setTypeface(Theme.display(this));
        card.addView(t);

        final TextView state = new TextView(this);
        state.setTextSize(12);
        state.setTextColor(ready ? Theme.accent(this) : Theme.faint(this));
        state.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));
        if (ready) {
            state.setText(S.t(this, "جاهز على الجهاز · ", "on the phone · ") + amount(onDisk));
        } else if (onDisk > 0 && total > onDisk) {
            int pct = (int) (onDisk * 100 / total);
            state.setText(amount(onDisk) + S.t(this, " من ", " of ") + amount(total) + " (" + pct + "%)");
        } else if (total > 0) {
            state.setText(S.t(this, "مش منزّل — التنزيل مرة واحدة، ", "not downloaded — one download, ") + amount(total));
        } else {
            state.setText(S.t(this, "مش منزّل — التنزيل مرة واحدة بس", "not downloaded — one download only"));
        }
        card.addView(state);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String label = ready
                ? S.t(this, "إعادة التنزيل", "Download again")
                : onDisk > 0
                    ? S.t(this, "كمّل التنزيل", "Continue the download")
                    : total > 0
                        ? S.t(this, "تنزيل — ", "Download — ") + amount(total)
                        : S.t(this, "تنزيل", "Download");
        final TextView download = btn(label, !ready);
        TextView open = btn(S.t(this, "افتح", "Open"), ready);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        blp.setMarginEnd(Ui.dp(this, 8));
        download.setLayoutParams(blp);
        open.setLayoutParams(blp);
        open.setEnabled(ready);
        open.setAlpha(ready ? 1f : 0.4f);
        download.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startLayers(state); }
        });
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!LayerStore.ready(AtlasActivity.this)) return;
                Intent i = new Intent(AtlasActivity.this, AtlasViewActivity.class);
                i.putExtra(AtlasViewActivity.ATLAS_ID, "layers");
                startActivity(i);
            }
        });
        row.addView(download);
        row.addView(open);
        card.addView(row);

        TextView why = new TextView(this);
        why.setTextSize(11);
        why.setTextColor(Theme.faint(this));
        why.setPadding(0, Ui.dp(this, 6), 0, 0);
        why.setText(ready ? "" : S.t(this, "زر «افتح» بيتفتح بعد ما التنزيل يخلص",
                "«Open» unlocks when the download finishes"));
        card.addView(why);
        host.addView(card);

        if (ready) {
            LayerStore.checkUpdate(this, new LayerStore.UpdateCb() {
                @Override public void onResult(final boolean changed, final long delta) {
                    if (!changed) return;
                    ui.post(new Runnable() {
                        @Override public void run() {
                            state.setText(S.t(AtlasActivity.this, "فيه تحديث للأطلس · ", "atlas update · ") + amount(delta));
                            state.setTextColor(Theme.accent(AtlasActivity.this));
                            download.setText(S.t(AtlasActivity.this, "نزّل التحديث", "Download the update"));
                        }
                    });
                }
            });
        }

        if (!askedLayersTotal) {
            askedLayersTotal = true;
            if (LayerStore.total(this) == 0) {
                LayerStore.fetchTotal(this, new Runnable() {
                    @Override public void run() { ui.post(new Runnable() { @Override public void run() { build(); } }); }
                });
            }
        }
    }

    private void startLayers(final TextView state) {
        state.setText(S.t(this, "بيبدأ…", "Starting…"));
        new Thread(new Runnable() {
            @Override public void run() {
                LayerStore.download(AtlasActivity.this, new LayerStore.Progress() {
                    @Override public void onProgress(final long done, final long total, String file) {
                        ui.post(new Runnable() {
                            @Override public void run() {
                                int pct = total <= 0 ? 0 : (int) (done * 100 / total);
                                state.setText(amount(done) + S.t(AtlasActivity.this, " من ", " of ")
                                        + amount(total) + " (" + pct + "%)");
                            }
                        });
                    }
                    @Override public void onDone(final boolean ok, final String error, final boolean changed) {
                        ui.post(new Runnable() {
                            @Override public void run() {
                                if (ok) build();
                                else state.setText(S.t(AtlasActivity.this, "التنزيل فشل: ", "Download failed: ") + error);
                            }
                        });
                    }
                });
            }
        }, "mye-layers-dl").start();
    }

    private boolean askedLayersTotal;

    private String stateText(AtlasStore.Atlas a, boolean ready, long onDisk) {
        long total = AtlasStore.total(this, a);
        if (ready) return S.t(this, "جاهز على الجهاز · ", "on the phone · ") + amount(onDisk);
        if (onDisk > 0) {
            if (total > onDisk) {
                int pct = (int) (onDisk * 100 / total);
                return amount(onDisk) + S.t(this, " من ", " of ") + amount(total) + " (" + pct + "%)";
            }
            return amount(onDisk) + S.t(this, " منزّل — التنزيل لسه ما خلصش", " downloaded — the download is not finished");
        }
        return total > 0
                ? S.t(this, "مش منزّل — التنزيل مرة واحدة، ", "not downloaded — one download, ") + amount(total)
                : S.t(this, "مش منزّل — التنزيل مرة واحدة بس", "not downloaded — one download only");
    }

    /** "0.8 ميجا" in Arabic, "0.8 MB" in English */
    private String amount(long bytes) {
        String n = String.format(Locale.US, bytes >= 10485760L ? "%.0f" : "%.1f", bytes / 1048576.0);
        return n + S.t(this, " ميجا", " MB");
    }

    private void start(final AtlasStore.Atlas a, final TextView state) {
        state.setText(S.t(this, "بيبدأ…", "Starting…"));
        new Thread(new Runnable() {
            @Override public void run() {
                AtlasStore.download(AtlasActivity.this, a, new AtlasStore.Progress() {
                    @Override public void onProgress(final long done, final long total, final String file) {
                        ui.post(new Runnable() {
                            @Override public void run() {
                                int pct = total <= 0 ? 0 : (int) (done * 100 / total);
                                state.setText(amount(done) + S.t(AtlasActivity.this, " من ", " of ") + amount(total)
                                        + " (" + pct + "%)");
                            }
                        });
                    }
                    @Override public void onDone(final boolean ok, final String error) {
                        ui.post(new Runnable() {
                            @Override public void run() {
                                if (ok) build();
                                else state.setText(S.t(AtlasActivity.this, "التنزيل فشل: ", "Download failed: ") + error);
                            }
                        });
                    }
                });
            }
        }, "mye-atlas-dl").start();
    }

    private static String mb(long bytes) {
        return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
    }

    private TextView btn(String text, boolean primary) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 13), Ui.dp(this, 10), Ui.dp(this, 13));
        if (primary) Theme.primary(t); else Theme.secondary(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 10);
        t.setLayoutParams(lp);
        return t;
    }
}
