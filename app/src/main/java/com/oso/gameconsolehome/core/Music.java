package com.oso.gameconsolehome.core;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

/**
 * A theme's background music: one looping track at a time (Gran Turismo's places, the PS5's home). Changing
 * track fades the old one out quickly and starts the new one, fading it in if the theme asks.
 */
public final class Music {
    private static final long FADE_MS = 250, STEP_MS = 25;
    private static final AudioAttributes ATTRS = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private int playing;
    private final float volume;
    private final long fadeInMs;
    private boolean enabled = true, paused;

    public Music(Context c) { this(c, 0.6f, 0); }

    /** volume: how loud the tracks play (0 to 1); fadeInMs: how long a new track takes to come up. */
    public Music(Context c, float volume, long fadeInMs) {
        context = c;
        this.volume = volume;
        this.fadeInMs = fadeInMs;
    }

    /** Plays res (0 for silence); the same track keeps playing. */
    public void play(int res) {
        if (res == playing && (player != null || res == 0)) return;
        playing = res;
        fadeOut(player);
        player = null;
        if (res == 0 || !enabled || paused) return;
        MediaPlayer p = MediaPlayer.create(context, res, ATTRS, AudioManager.AUDIO_SESSION_ID_GENERATE);
        if (p == null) return;
        p.setLooping(true);
        p.setVolume(fadeInMs > 0 ? 0 : volume, fadeInMs > 0 ? 0 : volume);
        p.start();
        player = p;
        if (fadeInMs > 0) fadeIn(p);
    }

    private void fadeIn(MediaPlayer p) {
        Runnable step = new Runnable() {
            float v;

            @Override
            public void run() {
                if (p != player) return;
                v = Math.min(volume, v + volume * STEP_MS / fadeInMs);
                p.setVolume(v, v);
                if (v < volume) main.postDelayed(this, STEP_MS);
            }
        };
        main.post(step);
    }

    private void fadeOut(MediaPlayer p) {
        if (p == null) return;
        Runnable step = new Runnable() {
            float v = volume;

            @Override
            public void run() {
                v -= volume * STEP_MS / FADE_MS;
                if (v <= 0) {
                    p.release();
                    return;
                }
                p.setVolume(v, v);
                main.postDelayed(this, STEP_MS);
            }
        };
        main.post(step);
    }

    public void setEnabled(boolean on) {
        if (on == enabled) return;
        enabled = on;
        int res = playing;
        playing = -1;
        if (on) play(res);
        else {
            fadeOut(player);
            player = null;
            playing = res;
        }
    }

    public boolean enabled() { return enabled; }

    /** The menu left the screen (an app opened). */
    public void pause() {
        paused = true;
        if (player != null) {
            player.release();
            player = null;
        }
    }

    public void resume() {
        paused = false;
        int res = playing;
        playing = -1;
        play(res);
    }

    public void release() {
        main.removeCallbacksAndMessages(null);
        if (player != null) player.release();
        player = null;
    }
}
