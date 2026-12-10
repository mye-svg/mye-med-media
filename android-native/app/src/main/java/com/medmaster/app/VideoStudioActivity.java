package com.medmaster.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.VideoView;

import androidx.core.content.FileProvider;

import java.io.File;
import java.util.Locale;

/**
 * A small video studio that works on the phone alone: record a clip with the camera, keep it in the
 * app, watch it back and share it. No server, nothing uploaded.
 */
public class VideoStudioActivity extends BaseActivity {

    private static final int RECORD = 4301;
    private LinearLayout list;
    private VideoView player;
    private File pending;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = (LinearLayout) findViewById(R.id.host);
        Ui.header(this, S.t(this, "استوديو الفيديو", "Video studio"),
                S.t(this, "تصوير وتشغيل على الجهاز", "record and play on the phone"), true);
        host.addView(Blocks.p(this, S.t(this,
                "صوّر فيديو بكاميرا الموبايل، والتطبيق بيحفظه جوّاه ويشغّله ويبعته. كل حاجة على الجهاز، مفيش رفع لأي سيرفر.",
                "Record with the phone camera; the app keeps the clip, plays it back and shares it. Everything stays on the device.")));
        host.addView(Blocks.btn(this, S.t(this, "صوّر فيديو", "Record a clip"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { record(); }
        }));

        player = new VideoView(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 200));
        plp.topMargin = Ui.dp(this, 10);
        player.setLayoutParams(plp);
        player.setVisibility(View.GONE);
        host.addView(player);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        host.addView(list);
        draw();
    }

    private File dir() {
        File d = new File(getFilesDir(), "videos");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private void record() {
        try {
            pending = new File(dir(), "clip-" + System.currentTimeMillis() + ".mp4");
            Uri out = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", pending);
            Intent i = new Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE);
            i.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, out);
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i, RECORD);
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, S.t(this, "مفيش كاميرا متاحة.", "No camera available."), android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != RECORD) return;
        if (res != Activity.RESULT_OK) {
            if (pending != null && pending.exists() && pending.length() == 0) pending.delete();
            return;
        }
        draw();
    }

    private void draw() {
        list.removeAllViews();
        File[] files = dir().listFiles();
        if (files == null || files.length == 0) {
            list.addView(Blocks.p(this, S.t(this, "لسه مفيش فيديوهات.", "No clips yet.")));
            return;
        }
        java.util.Arrays.sort(files, new java.util.Comparator<File>() {
            @Override public int compare(File a, File b) { return Long.compare(b.lastModified(), a.lastModified()); }
        });
        list.addView(Blocks.h2(this, S.t(this, "فيديوهاتك", "Your clips")));
        for (int i = 0; i < files.length; i++) {
            final File f = files[i];
            LinearLayout card = Blocks.card(this);
            TextView t = new TextView(this);
            t.setText(f.getName());
            t.setTextColor(Theme.text(this));
            t.setTextSize(13);
            card.addView(t);
            TextView meta = Blocks.p(this, String.format(Locale.US, "%.1f MB", f.length() / 1048576.0));
            meta.setTextColor(Theme.faint(this));
            card.addView(meta);
            LinearLayout row = Blocks.row(this);
            TextView play = Blocks.btn(this, S.t(this, "شغّل", "Play"), true, new View.OnClickListener() {
                @Override public void onClick(View v) { play(f); }
            });
            TextView share = Blocks.btn(this, S.t(this, "ابعت", "Share"), false, new View.OnClickListener() {
                @Override public void onClick(View v) { share(f); }
            });
            TextView del = Blocks.btn(this, S.t(this, "امسح", "Delete"), false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (player.isPlaying()) player.stopPlayback();
                    player.setVisibility(View.GONE);
                    f.delete();
                    draw();
                }
            });
            play.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            share.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            del.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(play);
            row.addView(share);
            row.addView(del);
            card.addView(row);
            list.addView(card);
        }
    }

    private void play(File f) {
        try {
            player.setVisibility(View.VISIBLE);
            player.setVideoPath(f.getAbsolutePath());
            android.widget.MediaController mc = new android.widget.MediaController(this);
            mc.setAnchorView(player);
            player.setMediaController(mc);
            player.start();
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, S.t(this, "مش قادر يشغّل الفيديو.", "Cannot play the clip."), android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void share(File f) {
        try {
            Uri u = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("video/mp4");
            i.putExtra(Intent.EXTRA_STREAM, u);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, S.t(this, "ابعت عن طريق", "Send with")));
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, S.t(this, "مش قادر يبعت الملف.", "Cannot share the file."), android.widget.Toast.LENGTH_SHORT).show();
        }
    }
}
