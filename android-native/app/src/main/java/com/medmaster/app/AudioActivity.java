package com.medmaster.app;

import android.app.Activity;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Offline audio player. The mp3 files ship inside assets/audio, played with MediaPlayer. */
public class AudioActivity extends BaseActivity {

    private static final String TAG = "MYE_AUDIO";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private MediaPlayer mp;
    private int current = -1;
    private List<Repo.Track> tracks = new ArrayList<Repo.Track>();

    private SeekBar seek;
    private TextView play, nowPlaying, time;
    private Adapter ad;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (mp != null) {
                try {
                    int pos = mp.getCurrentPosition();
                    int dur = mp.getDuration();
                    if (dur > 0) seek.setProgress((int) (100L * pos / dur));
                    time.setText(fmt(pos) + " / " + fmt(dur));
                } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "AudioActivity.java:45: " + swallowed); }
            }
            ui.postDelayed(this, 500);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.apply(this);
        setContentView(R.layout.activity_audio);

        seek = (SeekBar) findViewById(R.id.seek);
        play = (TextView) findViewById(R.id.play);
        nowPlaying = (TextView) findViewById(R.id.now_playing);
        time = (TextView) findViewById(R.id.time);
        Theme.primary(play);

        RecyclerView list = (RecyclerView) findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        ad = new Adapter();
        list.setAdapter(ad);

        play.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggle(); }
        });
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser && mp != null) {
                    try { mp.seekTo((int) (mp.getDuration() * p / 100L)); } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "AudioActivity.java:73: " + swallowed); }
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });

        final Repo repo = Repo.get(this);
        repo.start();
        tracks = repo.tracks();
        Ui.header(this, getString(R.string.audio_title),
                tracks.isEmpty() ? getString(R.string.no_tracks) : S.f(AudioActivity.this, R.string.audio_sub, tracks.size()), true);
        ad.set(tracks);
        ui.post(tick);

        int auto = getIntent().getIntExtra("track", -1);
        if (auto >= 0 && auto < tracks.size()) playIndex(auto);
    }

    private void toggle() {
        if (mp == null) {
            if (!tracks.isEmpty()) playIndex(current < 0 ? 0 : current);
            return;
        }
        try {
            if (mp.isPlaying()) { mp.pause(); play.setText(R.string.play); }
            else { mp.start(); play.setText(R.string.pause); }
        } catch (Throwable t) { Log.w(TAG, "toggle: " + t); }
    }

    private void playIndex(int i) {
        if (i < 0 || i >= tracks.size()) return;
        try {
            if (mp != null) { mp.release(); mp = null; }
            Repo.Track tr = tracks.get(i);
            mp = new MediaPlayer();
            String path = tr.file.startsWith("audio/") ? tr.file : ("audio/" + tr.file);
            AssetFileDescriptor afd = getAssets().openFd(path);
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            mp.prepare();
            mp.start();
            current = i;
            play.setText(R.string.pause);
            nowPlaying.setText(tr.ar == null || tr.ar.isEmpty() ? tr.en : tr.ar);
            ad.setCurrent(i);
        } catch (Throwable t) {
            Log.w(TAG, "play failed: " + t);
            nowPlaying.setText(R.string.audio_fail);
        }
    }

    private static String fmt(int ms) {
        int s = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    @Override protected void onDestroy() {
        ui.removeCallbacks(tick);
        if (mp != null) { try { mp.release(); } catch (Throwable swallowed) {
            android.util.Log.w("MYE_ERR", "AudioActivity.java:132: " + swallowed); } mp = null; }
        super.onDestroy();
    }

    private final class Adapter extends RecyclerView.Adapter<Adapter.VH> {

        private final List<Repo.Track> items = new ArrayList<Repo.Track>();

        void set(List<Repo.Track> l) {
            items.clear();
            items.addAll(l);
            notifyDataSetChanged();
        }

        void setCurrent(int i) {
            int old = current == i ? -1 : i;
            notifyDataSetChanged();
        }

        @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_track, parent, false));
        }

        @Override public void onBindViewHolder(VH h, final int pos) { h.bind(items.get(pos), pos); }

        @Override public int getItemCount() { return items.size(); }

        final class VH extends RecyclerView.ViewHolder {
            final TextView now, t, sub;

            VH(View v) {
                super(v);
                now = (TextView) v.findViewById(R.id.now);
                t = (TextView) v.findViewById(R.id.t);
                sub = (TextView) v.findViewById(R.id.sub);
            }

            void bind(final Repo.Track tr, final int pos) {
                now.setText(pos == current ? "▶" : "");
                t.setText(tr.ar == null || tr.ar.isEmpty() ? tr.en : tr.ar);
                sub.setText(tr.en == null || tr.en.isEmpty() ? "" : tr.en);
                itemView.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { playIndex(pos); }
                });
            }
        }
    }
}
