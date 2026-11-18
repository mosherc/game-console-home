package com.oso.gameconsolehome.core;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

/**
 * Background music for whatever the menu rests on, as the PS3 plays a game's music while it's selected:
 * after the selection has stayed put for a moment it fades in and loops; moving away fades it out.
 * One track at a time, from assets (stored uncompressed so it can be played straight from the APK).
 */
public final class HoverMusic {
    private static final String TAG = "HoverMusic";
    /** How long the selection rests before music starts (MaXMB's DWELL_MS). */
    public static final long DWELL_MS = 1200;
    private static final long FADE_IN_MS = 1500, FADE_OUT_MS = 600;
    /** Background level, like a PS3 game's music under the menu (0.8 was too loud on the TV). */
    private static final float VOLUME = 0.3f;

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private String playing;
    private float level;
    private long fadeStart;
    private float fadeFrom, fadeTo;
    private long fadeMs;

    public HoverMusic(Context c) { context = c.getApplicationContext(); }

    /** Whether an asset is there to play (stored uncompressed, so it can be opened as a file). */
    public static boolean exists(Context c, String asset) {
        try (AssetFileDescriptor fd = c.getAssets().openFd(asset)) {
            return fd.getLength() > 0;
        } catch (java.io.IOException e) {
            return false;
        }
    }

    private Object focus, musicFor;
    private long focusSince;

    /**
     * Called each frame with what the menu rests on (null when nothing should play: an intro, a launch)
     * and its music asset, if any. Music starts once the selection has rested for DWELL_MS and fades out
     * when the selection leaves.
     */
    public void follow(Object item, String asset) {
        long now = SystemClock.uptimeMillis();
        if (item != focus) {
            focus = item;
            focusSince = now;
            if (musicFor != null && musicFor != item) {
                stop(false);
                musicFor = null;
            }
        }
        if (item != null && asset != null && musicFor != item && now - focusSince >= DWELL_MS) {
            play(asset);
            musicFor = item;
        }
    }

    /** Start (or keep) this asset playing; null fades out whatever plays. */
    public void play(String asset) {
        if (asset == null) { stop(false); return; }
        if (asset.equals(playing) && player != null) { fade(1f, FADE_IN_MS); return; }
        release();
        try (AssetFileDescriptor fd = context.getAssets().openFd(asset)) {
            MediaPlayer p = new MediaPlayer();
            p.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            p.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            p.setLooping(true);
            p.setVolume(0, 0);
            p.prepare();
            p.start();
            player = p;
            playing = asset;
            level = 0;
            fade(1f, FADE_IN_MS);
        } catch (Exception e) {
            Log.w(TAG, "can't play " + asset, e);
            release();
        }
    }

    /** Fade out (or cut, when leaving Home) and release. */
    public void stop(boolean now) {
        if (now) musicFor = focus = null;
        if (player == null) return;
        if (now) { release(); return; }
        fade(0f, FADE_OUT_MS);
    }

    private void fade(float to, long ms) {
        fadeFrom = level;
        fadeTo = to;
        fadeStart = SystemClock.uptimeMillis();
        fadeMs = ms;
        main.removeCallbacks(step);
        main.post(step);
    }

    private final Runnable step = new Runnable() {
        @Override
        public void run() {
            if (player == null) return;
            float t = Math.min(1f, (SystemClock.uptimeMillis() - fadeStart) / (float) fadeMs);
            level = fadeFrom + (fadeTo - fadeFrom) * t;
            float v = level * level * VOLUME;   // a gentle, ear-shaped curve
            player.setVolume(v, v);
            if (t < 1f) main.postDelayed(this, 30);
            else if (fadeTo == 0f) release();
        }
    };

    private void release() {
        main.removeCallbacks(step);
        if (player != null) {
            try { player.release(); } catch (RuntimeException ignored) { }
        }
        player = null;
        playing = null;
        level = 0;
    }
}
