package com.medmaster.app;

import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;

public class CatalogPlayerActivity extends BaseActivity {
    private VideoView player;
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = findViewById(R.id.host);
        Ui.header(this, getIntent().getStringExtra("title"), "", true);
        TextView status = Blocks.p(this, S.t(this, "بيحمّل…", "Loading…"));
        host.addView(status);
        player = new VideoView(this);
        host.addView(player, new LinearLayout.LayoutParams(-1, Ui.dp(this, 240)));
        MediaController controls = new MediaController(this);
        controls.setAnchorView(player);
        player.setMediaController(controls);
        player.setOnPreparedListener(mp -> { status.setText(""); player.start(); controls.show(); });
        player.setOnErrorListener((mp, what, extra) -> {
            status.setText(S.t(this, "التشغيل فشل. اتأكد إن النت شغال وجرب تاني.", "Playback failed. Check your connection and retry."));
            return true;
        });
        String url = getIntent().getStringExtra("url");
        if (url != null) player.setVideoURI(Uri.parse(url));
    }
    @Override protected void onStop() {
        if (player != null && player.isPlaying()) player.pause();
        super.onStop();
    }
}
