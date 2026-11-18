package com.oso.gameconsolehome.themes.gbc;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import com.oso.gameconsolehome.R;

/**
 * Game Boy Color & Pokemon Crystal sound effects backed by authentic Game Boy PSG WAV samples.
 */
final class GbcSfx {
    private final SoundPool pool;
    private final int sBoot;
    private final int sStar;
    private final int sSelect;
    private final int sStart;
    private final int sBump;
    private final int sDoor;
    private final int sExit;
    private final int sPcOn;
    private final int sHeal;
    private final int sShop;
    private final int sTrain;

    GbcSfx(Context ctx) {
        pool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        sBoot   = pool.load(ctx, R.raw.gbc_boot, 1);
        sStar   = pool.load(ctx, R.raw.gbc_star, 1);
        sSelect = pool.load(ctx, R.raw.gbc_select, 1);
        sStart  = pool.load(ctx, R.raw.gbc_start, 1);
        sBump   = pool.load(ctx, R.raw.gbc_bump, 1);
        sDoor   = pool.load(ctx, R.raw.gbc_door, 1);
        sExit   = pool.load(ctx, R.raw.gbc_exit, 1);
        sPcOn   = pool.load(ctx, R.raw.gbc_pc_on, 1);
        sHeal   = pool.load(ctx, R.raw.gbc_heal, 1);
        sShop   = pool.load(ctx, R.raw.gbc_shop, 1);
        sTrain  = pool.load(ctx, R.raw.gbc_train, 1);
    }

    private void play(int id, float vol) {
        if (id != 0) pool.play(id, vol, vol, 1, 0, 1f);
    }

    void boot()   { play(sBoot, 0.72f); }
    void star()   { play(sStar, 0.58f); }
    void blip()   { play(sSelect, 0.42f); }
    void confirm(){ play(sSelect, 0.56f); }
    void start()  { play(sStart, 0.56f); }
    void bump()   { play(sBump, 0.44f); }
    void door()   { play(sDoor, 0.56f); }
    void exit()   { play(sExit, 0.56f); }
    void pcOn()   { play(sPcOn, 0.58f); }
    void heal()   { play(sHeal, 0.65f); }
    void shop()   { play(sShop, 0.58f); }
    void train()  { play(sTrain, 0.34f); }

    void release() { pool.release(); }
}
