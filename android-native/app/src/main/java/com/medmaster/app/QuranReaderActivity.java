package com.medmaster.app;

import android.content.Intent;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * One surah: the ayahs, the Muyassar tafsir next to them, the recitation streaming from the
 * reciter's server (or from the phone once downloaded), and a memorising mode that hides the text.
 */
public class QuranReaderActivity extends BaseActivity {

    public static final String SURAH = "surah";
    public static final String MODE = "mode";
    public static final String RECITER = "reciter";

    private static final String TAG = "MYE_QURAN_READ";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout host;
    private List<QuranRepo.Surah> surahs;
    private QuranRepo.Surah surah;
    private List<String> tafsir = new ArrayList<String>();
    private QuranRepo.Reciter reciter;
    private boolean showTafsir, hifz;
    private final List<Boolean> hidden = new ArrayList<Boolean>();
    private MediaPlayer mp;
    private TextView audioBtn, downloadBtn;
    private boolean preparing;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        host = (LinearLayout) findViewById(R.id.host);

        QuranRepo repo = QuranRepo.get(this);
        surahs = repo.surahs();
        int n = Math.max(1, Math.min(114, getIntent().getIntExtra(SURAH, 1)));
        surah = surahs.isEmpty() ? null : surahs.get(n - 1);
        hifz = "hifz".equals(getIntent().getStringExtra(MODE));
        if (surah == null) { finish(); return; }

        String rid = getIntent().getStringExtra(RECITER);
        List<QuranRepo.Reciter> recs = repo.reciters();
        for (int i = 0; i < recs.size(); i++) {
            if (rid != null && rid.equals(recs.get(i).id)) { reciter = recs.get(i); break; }
        }
        if (reciter == null && !recs.isEmpty()) reciter = recs.get(0);
        tafsir = repo.tafsir(surah.n);

        Ui.header(this, surah.ar, S.n(this, surah.ayahs.size()) + " " + S.t(this, "آية", "ayahs")
                + (reciter == null ? "" : "  ·  " + reciter.name), true);
        render();
    }

    private void render() {
        host.removeAllViews();
        hidden.clear();

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);

        audioBtn = pill(reciter == null ? S.t(this, "مفيش قارئ", "No reciter")
                : (preparing ? S.t(this, "بيحمّل…", "Loading…") : S.t(this, "▶ استماع", "▶ Listen")), true);
        audioBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleAudio(); }
        });
        downloadBtn = pill(localFile().exists() ? S.t(this, "محفوظة ✓", "Saved ✓") : S.t(this, "⤓ تحميل", "⤓ Download"), false);
        downloadBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { download(); }
        });
        TextView tafsirBtn = pill(showTafsir ? S.t(this, "إخفاء التفسير", "Hide tafsir") : S.t(this, "التفسير", "Tafsir"), false);
        tafsirBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTafsir = !showTafsir; render(); }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(Ui.dp(this, 8));
        audioBtn.setLayoutParams(lp);
        downloadBtn.setLayoutParams(lp);
        tafsirBtn.setLayoutParams(lp);
        tools.addView(audioBtn);
        tools.addView(downloadBtn);
        tools.addView(tafsirBtn);
        host.addView(tools);

        for (int i = 0; i < surah.ayahs.size(); i++) {
            final int idx = i;
            hidden.add(Boolean.FALSE);
            TextView t = new TextView(this);
            String text = (hifz && hidden.get(i)) ? "• • •" : ("\uFD3F" + toArabic(i + 1) + "\uFD3E  " + surah.ayahs.get(i));
            if (showTafsir && i < tafsir.size()) text = text + "\n\n" + tafsir.get(i);
            t.setText(text);
            t.setTextSize(hifz ? 20 : 18);
            t.setTextColor(Theme.text(this));
            t.setLineSpacing(0, 1.7f);
            t.setGravity(Gravity.END | Gravity.TOP);
            t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            t.setBackground(Theme.card(this));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            p.topMargin = Ui.dp(this, 8);
            t.setLayoutParams(p);
            if (hifz) {
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { toggleAyah(idx, (TextView) v); }
                });
            }
            host.addView(t);
        }

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        TextView prev = pill(S.t(this, "السورة السابقة", "Previous"), false);
        TextView next = pill(S.t(this, "السورة التالية", "Next"), true);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        np.setMarginEnd(Ui.dp(this, 8));
        prev.setLayoutParams(np);
        next.setLayoutParams(np);
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { go(-1); }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { go(1); }
        });
        LinearLayout.LayoutParams navLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        navLp.topMargin = Ui.dp(this, 18);
        nav.setLayoutParams(navLp);
        nav.addView(prev);
        nav.addView(next);
        host.addView(nav);
    }

    private void toggleAyah(int idx, TextView v) {
        boolean now = !hidden.get(idx);
        hidden.set(idx, Boolean.valueOf(now));
        String text = now ? "• • •" : ("\uFD3F" + toArabic(idx + 1) + "\uFD3E  " + surah.ayahs.get(idx));
        if (showTafsir && idx < tafsir.size()) text = text + "\n\n" + tafsir.get(idx);
        v.setText(text);
    }

    private void go(int step) {
        int n = surah.n + step;
        if (n < 1 || n > 114) return;
        Intent i = new Intent(this, QuranReaderActivity.class);
        i.putExtra(SURAH, n);
        i.putExtra(MODE, hifz ? "hifz" : "read");
        i.putExtra(RECITER, reciter == null ? "" : reciter.id);
        startActivity(i);
        finish();
    }

    private File localFile() {
        if (reciter == null) return new File(getFilesDir(), "quran/none");
        return new File(getFilesDir(), "quran/" + reciter.id + "/" + surah.n + ".mp3");
    }

    private void toggleAudio() {
        if (reciter == null) return;
        if (mp != null) {
            if (mp.isPlaying()) { mp.pause(); audioBtn.setText(S.t(this, "▶ استماع", "▶ Listen")); }
            else { mp.start(); audioBtn.setText(S.t(this, "⏸ إيقاف", "⏸ Pause")); }
            return;
        }
        preparing = true;
        audioBtn.setText(S.t(this, "بيحمّل…", "Loading…"));
        try {
            mp = new MediaPlayer();
            File f = localFile();
            if (f.exists()) mp.setDataSource(f.getAbsolutePath());
            else mp.setDataSource(QuranRepo.url(reciter, surah.n));
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer player) {
                    preparing = false;
                    player.start();
                    audioBtn.setText(S.t(QuranReaderActivity.this, "⏸ إيقاف", "⏸ Pause"));
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer player) {
                    audioBtn.setText(S.t(QuranReaderActivity.this, "▶ استماع", "▶ Listen"));
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer player, int what, int extra) {
                    preparing = false;
                    audioBtn.setText(S.t(QuranReaderActivity.this, "▶ استماع", "▶ Listen"));
                    Toast.makeText(QuranReaderActivity.this,
                            S.t(QuranReaderActivity.this, "محتاج إنترنت للتشغيل", "Needs a connection to stream"),
                            Toast.LENGTH_SHORT).show();
                    return true;
                }
            });
            mp.prepareAsync();
        } catch (Throwable t) {
            preparing = false;
            Log.w(TAG, "audio: " + t);
            audioBtn.setText(S.t(this, "▶ استماع", "▶ Listen"));
        }
    }

    private void download() {
        if (reciter == null || localFile().exists()) return;
        final File out = localFile();
        downloadBtn.setText(S.t(this, "بيتحمّل…", "Downloading…"));
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = false;
                try {
                    File dir = out.getParentFile();
                    if (dir != null && !dir.exists()) dir.mkdirs();
                    HttpURLConnection c = (HttpURLConnection) new URL(QuranRepo.url(reciter, surah.n)).openConnection();
                    c.setConnectTimeout(20000);
                    c.setReadTimeout(60000);
                    c.connect();
                    if (c.getResponseCode() / 100 == 2) {
                        InputStream in = c.getInputStream();
                        FileOutputStream fo = new FileOutputStream(out);
                        byte[] buf = new byte[16384];
                        int r;
                        while ((r = in.read(buf)) > 0) fo.write(buf, 0, r);
                        fo.close();
                        in.close();
                        ok = out.length() > 10000;
                    }
                    c.disconnect();
                } catch (Throwable t) {
                    Log.w(TAG, "download: " + t);
                }
                final boolean done = ok;
                ui.post(new Runnable() {
                    @Override public void run() {
                        downloadBtn.setText(done ? S.t(QuranReaderActivity.this, "محفوظة ✓", "Saved ✓")
                                : S.t(QuranReaderActivity.this, "⤓ تحميل", "⤓ Download"));
                        Toast.makeText(QuranReaderActivity.this, done
                                ? S.t(QuranReaderActivity.this, "السورة اتحفظت على الجهاز", "Saved on the phone")
                                : S.t(QuranReaderActivity.this, "التحميل فشل — جرّب تاني", "Download failed, try again"),
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }, "mye-dl").start();
    }

    private TextView pill(String text, boolean primary) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 11), Ui.dp(this, 10), Ui.dp(this, 11));
        if (primary) Theme.primary(t); else Theme.secondary(t);
        return t;
    }

    private static final String[] AR_DIGITS = {"٠", "١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩"};

    private static String toArabic(int n) {
        StringBuilder sb = new StringBuilder();
        String s = String.valueOf(n);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append(c >= '0' && c <= '9' ? AR_DIGITS[c - '0'] : String.valueOf(c));
        }
        return sb.toString();
    }

    @Override protected void onDestroy() {
        if (mp != null) { mp.release(); mp = null; }
        super.onDestroy();
    }
}
