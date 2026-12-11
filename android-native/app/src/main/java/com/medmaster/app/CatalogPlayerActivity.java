package com.medmaster.app;

import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;

import java.util.Locale;

/** Plays one video or audio item from a catalog, with its own play control, seek bar and time. */
public class CatalogPlayerActivity extends BaseActivity {

    private VideoView player;
    private TextView toggle;
    private TextView time;
    private TextView status;
    private SeekBar seek;
    private FrameLayout stage;
    private ImageView poster;
    private final Handler tick = new Handler(Looper.getMainLooper());
    private boolean dragging;

    private final Runnable progress = new Runnable() {
        @Override public void run() {
            if (player == null) return;
            int pos = player.getCurrentPosition();
            int dur = player.getDuration();
            if (dur > 0 && !dragging) {
                seek.setProgress((int) (1000L * pos / dur));
                time.setText(fmt(pos) + " / " + fmt(dur));
            }
            tick.postDelayed(this, 500);
        }
    };

    static String fmt(int ms) {
        int s = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Theme.apply(this);
        setContentView(R.layout.activity_player);
        String title = getIntent().getStringExtra("title");
        String sub = getIntent().getStringExtra("sub");
        Ui.header(this, title == null ? "" : title,
                sub == null || sub.length() == 0 ? S.t(this, "تشغيل", "Now playing") : sub, true);
        stage = (FrameLayout) findViewById(R.id.stage);
        poster = (ImageView) findViewById(R.id.poster);
        player = (VideoView) findViewById(R.id.video);
        toggle = (TextView) findViewById(R.id.toggle);
        time = (TextView) findViewById(R.id.time);
        seek = (SeekBar) findViewById(R.id.seek);
        status = (TextView) findViewById(R.id.status);
        // the video surface must not inherit the RTL layout, or it sits against the right edge
        stage.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        toggle.setText(S.t(this, "تشغيل", "Play"));
        toggle.setTextSize(13);
        time.setTextDirection(View.TEXT_DIRECTION_LTR);
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (player.isPlaying()) {
                    player.pause();
                    toggle.setText(S.t(CatalogPlayerActivity.this, "تشغيل", "Play"));
                } else {
                    player.start();
                    toggle.setText(S.t(CatalogPlayerActivity.this, "إيقاف", "Pause"));
                }
            }
        });
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int p, boolean fromUser) {
                if (fromUser && player.getDuration() > 0) {
                    player.seekTo((int) (player.getDuration() * (p / 1000f)));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar bar) { dragging = false; }
        });
        player.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(android.media.MediaPlayer mp) {
                status.setText("");
                final int vw = mp.getVideoWidth();
                final int vh = mp.getVideoHeight();
                if (vw <= 0 || vh <= 0) {
                    // an audio episode has no picture: the cover stands in for the video
                    player.setVisibility(View.INVISIBLE);
                    poster.setVisibility(View.VISIBLE);
                } else {
                    poster.setVisibility(View.GONE);
                    // the stage owns whatever height the controls leave; fit the video inside it
                    stage.post(new Runnable() {
                        @Override public void run() {
                            int sh = stage.getHeight();
                            int sw = stage.getWidth();
                            if (sh <= 0 || sw <= 0) return;
                            int w = sw;
                            int h = (int) ((float) w * vh / vw);
                            if (h > sh) {
                                h = sh;
                                w = (int) ((float) h * vw / vh);
                            }
                            android.view.ViewGroup.LayoutParams lp = player.getLayoutParams();
                            lp.width = w;
                            lp.height = h;
                            player.setLayoutParams(lp);
                        }
                    });
                }
                player.start();
                toggle.setText(S.t(CatalogPlayerActivity.this, "إيقاف", "Pause"));
                tick.post(progress);
            }
        });
        player.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
            @Override public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                status.setText(S.t(CatalogPlayerActivity.this,
                        "التشغيل فشل. اتأكد إن النت شغال وجرب تاني.",
                        "Playback failed. Check your connection and retry."));
                return true;
            }
        });
        final String cover = getIntent().getStringExtra("poster");
        if (cover != null && cover.length() > 0) {
            poster.setVisibility(View.VISIBLE);
            Images.load(this, poster, cover);
        }
        String url = getIntent().getStringExtra("url");
        if (url != null) {
            status.setText(S.t(this, "بيحمّل…", "Loading…"));
            player.setVideoURI(Uri.parse(url));
        }
    }

    @Override protected void onStop() {
        if (player != null && player.isPlaying()) player.pause();
        super.onStop();
    }

    @Override protected void onDestroy() {
        tick.removeCallbacks(progress);
        super.onDestroy();
    }
}
