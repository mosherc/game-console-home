package com.oso.gameconsolehome.themes.ps1;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

/**
 * Gran Turismo's background music: each place has its own track, looping. Changing place fades the old
 * track out quickly and starts the new one, as the game does across its screen changes.
 */
final class Music {
    private static final float VOLUME = 0.6f;
    private static final long FADE_MS = 250, STEP_MS = 25;
    private static final AudioAttributes ATTRS = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private int playing;
    private boolean enabled = true, paused;

    Music(Context c) { context = c; }

    /** Plays res (0 for silence); the same track keeps playing. */
    void play(int res) {
        if (res == playing && (player != null || res == 0)) return;
        playing = res;
        fadeOut(player);
        player = null;
        if (res == 0 || !enabled || paused) return;
        MediaPlayer p = MediaPlayer.create(context, res, ATTRS, AudioManager.AUDIO_SESSION_ID_GENERATE);
        if (p == null) return;
        p.setLooping(true);
        p.setVolume(VOLUME, VOLUME);
        p.start();
        player = p;
    }

    private void fadeOut(MediaPlayer p) {
        if (p == null) return;
        Runnable step = new Runnable() {
            float v = VOLUME;

            @Override
            public void run() {
                v -= VOLUME * STEP_MS / FADE_MS;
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

    void setEnabled(boolean on) {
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

    boolean enabled() { return enabled; }

    /** The menu left the screen (an app opened). */
    void pause() {
        paused = true;
        if (player != null) {
            player.release();
            player = null;
        }
    }

    void resume() {
        paused = false;
        int res = playing;
        playing = -1;
        play(res);
    }

    void release() {
        main.removeCallbacksAndMessages(null);
        if (player != null) player.release();
        player = null;
    }
}
