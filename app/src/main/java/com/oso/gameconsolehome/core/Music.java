package com.oso.gameconsolehome.core;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

import java.util.HashSet;
import java.util.Set;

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
    private final Runnable start = this::start;
    /** Tracks on their way out: still playing, so release() has to stop them too. */
    private final Set<MediaPlayer> fading = new HashSet<>();
    private int playing, startMs;
    private final float volume;
    private final long fadeInMs;
    /** How loud the current track is now: below volume while it fades in. */
    private float level;
    private boolean enabled = true, paused;

    public Music(Context c) { this(c, 0.6f, 0); }

    /** volume: how loud the tracks play (0 to 1); fadeInMs: how long a new track takes to come up. */
    public Music(Context c, float volume, long fadeInMs) {
        context = c;
        this.volume = volume;
        this.fadeInMs = fadeInMs;
    }

    /** Plays res (0 for silence); the same track keeps playing. */
    public void play(int res) { play(res, 0); }

    /** Plays res from a moment in it, for a track that keeps time with the picture. */
    public void play(int res, int fromMs) {
        if (res == playing && (player != null || res == 0)) return;
        playing = res;
        startMs = fromMs;
        fadeOut(player);
        player = null;
        main.removeCallbacks(start);
        // a theme is shown, asking for its menu's music, just before its intro asks for silence: start only what's
        // still wanted after both, or a moment of the menu's music sounds first
        if (res != 0 && enabled && !paused) main.post(start);
    }

    private void start() {
        MediaPlayer p = MediaPlayer.create(context, playing, ATTRS, AudioManager.AUDIO_SESSION_ID_GENERATE);
        if (p == null) return;
        p.setLooping(true);
        if (startMs > 0) p.seekTo(startMs);
        level = fadeInMs > 0 ? 0 : volume;
        p.setVolume(level, level);
        p.start();
        player = p;
        if (fadeInMs > 0) fadeIn(p);
    }

    private void fadeIn(MediaPlayer p) {
        Runnable step = new Runnable() {
            @Override
            public void run() {
                if (p != player) return;
                level = Math.min(volume, level + volume * STEP_MS / fadeInMs);
                p.setVolume(level, level);
                if (level < volume) main.postDelayed(this, STEP_MS);
            }
        };
        main.post(step);
    }

    private void fadeOut(MediaPlayer p) {
        if (p == null) return;
        fading.add(p);
        float from = level;
        Runnable step = new Runnable() {
            float v = from;

            @Override
            public void run() {
                v -= volume * STEP_MS / FADE_MS;
                if (v <= 0) {
                    fading.remove(p);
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
            main.removeCallbacks(start);
            fadeOut(player);
            player = null;
            playing = res;
        }
    }

    public boolean enabled() { return enabled; }

    /** The menu left the screen (an app opened). */
    public void pause() {
        paused = true;
        main.removeCallbacks(start);
        if (player != null) {
            player.release();
            player = null;
        }
    }

    public void resume() {
        if (!paused) return;
        paused = false;
        int res = playing;
        playing = -1;
        play(res);
    }

    public void release() {
        main.removeCallbacksAndMessages(null);
        for (MediaPlayer p : fading) p.release();
        fading.clear();
        if (player != null) player.release();
        player = null;
    }
}
