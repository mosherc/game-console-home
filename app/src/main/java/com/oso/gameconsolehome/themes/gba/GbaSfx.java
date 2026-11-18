package com.oso.gameconsolehome.themes.gba;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import com.oso.gameconsolehome.R;

/**
 * Loads authentic Pokemon Emerald UI and overworld sound effects from res/raw into
 * SoundPool for zero-latency playback across Slateport navigation and menus.
 */
final class GbaSfx {
    private final SoundPool pool;
    private final int selectId, winOpenId, bumpId, doorId, exitId, pcOnId, escalatorId, shopId;

    GbaSfx(Context ctx) {
        pool = new SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        selectId    = pool.load(ctx, R.raw.gba_select, 1);
        winOpenId   = pool.load(ctx, R.raw.gba_win_open, 1);
        bumpId      = pool.load(ctx, R.raw.gba_bump, 1);
        doorId      = pool.load(ctx, R.raw.gba_door, 1);
        exitId      = pool.load(ctx, R.raw.gba_exit, 1);
        pcOnId      = pool.load(ctx, R.raw.gba_pc_on, 1);
        escalatorId = pool.load(ctx, R.raw.gba_escalator, 1);
        shopId      = pool.load(ctx, R.raw.gba_shop, 1);
    }

    private void play(int id, float vol) {
        if (id != 0) pool.play(id, vol, vol, 1, 0, 1f);
    }

    void blip()      { play(selectId, 0.40f); }

    void confirm()   { play(selectId, 0.58f); }

    void winOpen()   { play(winOpenId, 0.55f); }

    void bump()      { play(bumpId, 0.52f); }

    void door()      { play(doorId, 0.62f); }

    void exit()      { play(exitId, 0.62f); }

    void pcOn()      { play(pcOnId, 0.60f); }

    void escalator() { play(escalatorId, 0.58f); }

    void shop()      { play(shopId, 0.58f); }

    void release() { pool.release(); }
}
