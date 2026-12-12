package com.medmaster.app;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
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

/**
 * Plays one video or audio item from a catalog, with its own play control, seek bar and time.
 * An audio episode has no picture, so it plays through a plain MediaPlayer and shows the cover
 * of its series in the stage instead of an empty black surface.
 */
public class CatalogPlayerActivity extends BaseActivity {

    private VideoView player;
    private MediaPlayer audio;
    private TextView toggle;
    private TextView time;
    private TextView status;
    private SeekBar seek;
    private FrameLayout stage;
    private ImageView poster;
    private ImageView posterBack;
    private final Handler tick = new Handler(Looper.getMainLooper());
    private boolean dragging;

    private final Runnable progress = new Runnable() {
        @Override public void run() {
            int pos = position();
            int dur = duration();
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

    private int position() {
        try {
            return audio != null ? audio.getCurrentPosition() : (player == null ? 0 : player.getCurrentPosition());
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "CatalogPlayerActivity.java:57: " + t);
            return 0;
        }
    }

    private int duration() {
        try {
            return audio != null ? audio.getDuration() : (player == null ? 0 : player.getDuration());
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "CatalogPlayerActivity.java:65: " + t);
            return 0;
        }
    }

    private boolean playing() {
        try {
            return audio != null ? audio.isPlaying() : (player != null && player.isPlaying());
        } catch (Throwable t) {
            android.util.Log.w("MYE_ERR", "CatalogPlayerActivity.java:73: " + t);
            return false;
        }
    }

    private void seekTo(int ms) {
        try {
            if (audio != null) audio.seekTo(ms); else if (player != null) player.seekTo(ms);
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "CatalogPlayerActivity.java:81: " + swallowed);
        }
    }

    private void play() {
        try {
            if (audio != null) audio.start(); else if (player != null) player.start();
            toggle.setText(S.t(this, "إيقاف", "Pause"));
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "CatalogPlayerActivity.java:89: " + swallowed);
            android.widget.Toast.makeText(this, S.t(this, "مش قادر أشغّل المقطع ده.", "Could not play this track."),
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void pause() {
        try {
            if (audio != null) audio.pause(); else if (player != null) player.pause();
            toggle.setText(S.t(this, "تشغيل", "Play"));
        } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "CatalogPlayerActivity.java:97: " + swallowed);
            android.widget.Toast.makeText(this, S.t(this, "مش قادر أوقف التشغيل.", "Could not pause playback."),
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        // defence in depth: the activity is not exported, but the address is checked here too
        if (!Links.media(getIntent().getStringExtra("url"))) {
            android.util.Log.w("MYE_ERR", "CatalogPlayerActivity: refused an address it will not stream");
            finish();
            return;
        }
        Theme.apply(this);
        setContentView(R.layout.activity_player);
        String title = getIntent().getStringExtra("title");
        String sub = getIntent().getStringExtra("sub");
        boolean audioOnly = getIntent().getBooleanExtra("audio", false);
        // the line under the title carries the series name, and stays empty when the item has none
        Ui.header(this, title == null ? "" : title, sub == null ? "" : sub, true);
        stage = (FrameLayout) findViewById(R.id.stage);
        poster = (ImageView) findViewById(R.id.poster);
        posterBack = (ImageView) findViewById(R.id.posterBack);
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
        seek.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (playing()) pause(); else play();
            }
        });
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int p, boolean fromUser) {
                if (fromUser && duration() > 0) seekTo((int) (duration() * (p / 1000f)));
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar bar) { dragging = false; }
        });
        final String cover = getIntent().getStringExtra("poster");
        if (cover != null && cover.length() > 0) {
            Images.load(this, poster, cover);
            Images.load(this, posterBack, cover);
        }
        String url = getIntent().getStringExtra("url");
        if (url == null) return;
        status.setText(S.t(this, "بيحمّل…", "Loading…"));
        if (audioOnly) {
            player.setVisibility(View.GONE);
            poster.setVisibility(View.VISIBLE);
            posterBack.setVisibility(View.VISIBLE);
            startAudio(url);
        } else {
            player.setVisibility(View.VISIBLE);
            poster.setVisibility(View.GONE);
            posterBack.setVisibility(View.GONE);
            startVideo(url);
        }
    }

    private void startAudio(String url) {
        try {
            audio = new MediaPlayer();
            audio.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            audio.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    // an item flagged audio that turns out to carry a picture is played as video,
                    // so a wrong flag in the catalog never hides the picture behind the poster
                    if (mp.getVideoWidth() > 0 && mp.getVideoHeight() > 0) {
                        android.util.Log.i("MYE", "CatalogPlayerActivity: audio-flagged item carries video "
                                + mp.getVideoWidth() + "x" + mp.getVideoHeight() + ", switching to the video stage");
                        try { mp.release(); } catch (Throwable released) {
                            android.util.Log.w("MYE_ERR", "CatalogPlayerActivity.java:onPrepared: " + released); }
                        audio = null;
                        poster.setVisibility(View.GONE);
                        posterBack.setVisibility(View.GONE);
                        player.setVisibility(View.VISIBLE);
                        startVideo(url);
                        return;
                    }
                    status.setText("");
                    play();
                    tick.post(progress);
                }
            });
            audio.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                    status.setText(S.t(CatalogPlayerActivity.this,
                            "التشغيل فشل. اتأكد إن النت شغال وجرب تاني.",
                            "Playback failed. Check your connection and retry."));
                    return true;
                }
            });
            audio.setDataSource(this, Uri.parse(url));
            audio.prepareAsync();
        } catch (Throwable t) {
            status.setText(S.t(this, "تعذّر فتح الملف: ", "Could not open the file: ") + t);
        }
    }

    private void startVideo(String url) {
        player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer mp) {
                status.setText("");
                final int vw = mp.getVideoWidth();
                final int vh = mp.getVideoHeight();
                if (vw > 0 && vh > 0) {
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
                play();
                tick.post(progress);
            }
        });
        player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                status.setText(S.t(CatalogPlayerActivity.this,
                        "التشغيل فشل. اتأكد إن النت شغال وجرب تاني.",
                        "Playback failed. Check your connection and retry."));
                return true;
            }
        });
        player.setVideoURI(Uri.parse(url));
    }

    @Override protected void onStop() {
        if (playing()) pause();
        super.onStop();
    }

    @Override protected void onDestroy() {
        tick.removeCallbacks(progress);
        if (audio != null) {
            try { audio.release(); } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "CatalogPlayerActivity.java:235: " + swallowed); }
            audio = null;
        }
        super.onDestroy();
    }
}
