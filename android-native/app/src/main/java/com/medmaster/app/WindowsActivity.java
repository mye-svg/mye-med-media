package com.medmaster.app;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** The desktop copy of MYE, downloaded with the phone's own downloader. */
public class WindowsActivity extends BaseActivity {

    private TextView state;
    private TextView button;
    private long id = -1;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "ويندوز", "Windows"),
                S.t(this, "نسخة الكمبيوتر 9.0.83", "desktop copy 9.0.83"), true);
        host.addView(Blocks.p(this, S.t(this,
                "نسخة MYE للكمبيوتر، نفس المحتوى، حجمها حوالي 115 ميجا. التنزيل بيحصل بمدير التنزيل بتاع الموبايل، وتقدر تبعتها للكمبيوتر بعد كده.",
                "The desktop copy of MYE, same content, about 115 MB. The phone downloader fetches it, then you can send it to a computer.")));

        LinearLayout card = Blocks.card(this);
        TextView t = new TextView(this);
        t.setText("mye-med-windows-setup-9.0.83.exe");
        t.setTextColor(Theme.text(this));
        t.setTextSize(14);
        card.addView(t);
        TextView meta = Blocks.p(this, Links.WINDOWS_SIZE + " · Windows 10/11");
        meta.setTextColor(Theme.faint(this));
        card.addView(meta);
        state = Blocks.p(this, S.t(this, "لسه ما نزّلش", "not downloaded yet"));
        state.setTextColor(Theme.dim(this));
        card.addView(state);
        host.addView(card);

        button = Blocks.btn(this, S.t(this, "نزّل نسخة ويندوز", "Download the Windows copy"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { download(); }
        });
        host.addView(button);

        host.addView(Blocks.p(this, S.t(this,
                "الملف بيتحفظ في مجلد التنزيلات على الموبايل باسم mye-med-windows-setup-9.0.83.exe.",
                "The file lands in the phone downloads folder as mye-med-windows-setup-9.0.83.exe.")));
    }

    private void download() {
        try {
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm == null) { state.setText(S.t(this, "مفيش مدير تنزيل على الجهاز.", "No downloader on this device.")); return; }
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(Links.WINDOWS));
            r.setTitle("MYE_N Windows 9.0.83");
            r.setDescription("mye-med-windows-setup-9.0.83.exe");
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "mye-med-windows-setup-9.0.83.exe");
            id = dm.enqueue(r);
            button.setText(S.t(this, "بيتنزّل…", "Downloading…"));
            poll(dm);
        } catch (Throwable t) {
            state.setText(S.t(this, "التنزيل فشل: ", "Download failed: ") + t);
        }
    }

    private void poll(final DownloadManager dm) {
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    DownloadManager.Query q = new DownloadManager.Query().setFilterById(id);
                    Cursor c = dm.query(q);
                    if (c != null && c.moveToFirst()) {
                        long done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                        long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                        int st = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                        c.close();
                        if (st == DownloadManager.STATUS_SUCCESSFUL) {
                            state.setText(S.t(WindowsActivity.this, "اتنزّل — في مجلد التنزيلات.", "Downloaded, in the downloads folder."));
                            button.setText(S.t(WindowsActivity.this, "افتح الملف", "Open the file"));
                            button.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    try {
                                        startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));
                                    } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "WindowsActivity.java:96: " + swallowed);
                                        android.widget.Toast.makeText(WindowsActivity.this,
                                                S.t(WindowsActivity.this, "مفيش تطبيق بيفتح مجلد التنزيلات.",
                                                        "No app can open the downloads folder."),
                                                android.widget.Toast.LENGTH_LONG).show(); }
                                }
                            });
                            return;
                        }
                        if (st == DownloadManager.STATUS_FAILED) {
                            state.setText(S.t(WindowsActivity.this, "التنزيل وقف. جرّب تاني.", "The download stopped. Try again."));
                            button.setText(S.t(WindowsActivity.this, "جرّب تاني", "Try again"));
                            return;
                        }
                        int pct = total > 0 ? (int) (done * 100 / total) : 0;
                        state.setText(String.format(Locale.US, "%.1f MB", done / 1048576.0) + "  ·  " + pct + "%");
                    }
                } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "WindowsActivity.java:109: " + swallowed); }
                ui.postDelayed(this, 1200);
            }
        }, 1200);
    }
}
