package com.oso.gameconsolehome.core;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.SoundPool;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * A theme's menu sounds: short ones (move, select, back and any extras) through a SoundPool, decoded once and played at
 * once; the long startup sound through a MediaPlayer. A short sound that hasn't finished loading is
 * skipped rather than waited for.
 */
public final class Sfx {
    private static final AudioAttributes ATTRS = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();

    private final Context context;
    private final SoundPool pool;
    private final Set<Integer> ready = Collections.synchronizedSet(new HashSet<>());
    private final int move, select, back, bootRes;
    private MediaPlayer bootPlayer;

    /** Raw resource ids; 0 for a sound the theme doesn't have. */
    public Sfx(Context c, int moveRes, int selectRes, int backRes, int bootRes) {
        context = c;
        this.bootRes = bootRes;
        pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(ATTRS).build();
        pool.setOnLoadCompleteListener((p, id, status) -> { if (status == 0) ready.add(id); });
        move = load(moveRes);
        select = load(selectRes);
        back = load(backRes);
    }

    /** Load one of a theme's extra sounds; play it with {@link #play(int)}. */
    public int load(int res) { return res != 0 ? pool.load(context, res, 1) : 0; }

    public void move() { play(move); }
    public void select() { play(select); }
    public void back() { play(back); }

    public void play(int id) {
        if (id != 0 && ready.contains(id)) pool.play(id, 1f, 1f, 1, 0, 1f);
    }

    public void boot(float volume) {
        stopBoot();
        if (bootRes == 0) return;
        MediaPlayer p = MediaPlayer.create(context, bootRes, ATTRS, AudioManager.AUDIO_SESSION_ID_GENERATE);
        if (p == null) return;
        p.setVolume(volume, volume);
        p.setOnCompletionListener(mp -> { if (bootPlayer == mp) bootPlayer = null; mp.release(); });
        bootPlayer = p;
        p.start();
    }

    /** Fade the startup sound out over a moment (a skipped intro), or cut it when ms is 0. */
    public void stopBoot() {
        MediaPlayer p = bootPlayer;
        bootPlayer = null;
        if (p != null) p.release();
    }

    public void release() {
        stopBoot();
        pool.release();
    }
}
