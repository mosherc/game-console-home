package com.oso.gameconsolehome.themes.gbc;

import android.content.Context;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.LoopPlayer;
import com.oso.gameconsolehome.themes.gbc.GoldenrodMap.MapId;

/** Pokémon Crystal's music: the intro's two pieces, the title's, and one for each part of the world. */
final class GbcBgm extends LoopPlayer {
    enum Song {
        INTRO_1(Track.once(R.raw.gbc_bgm_intro1, 723992)),
        INTRO_2(Track.once(R.raw.gbc_bgm_intro2, 926318)),
        TITLE(Track.loop(R.raw.gbc_bgm_title, 0, 3468620, 3471020)),
        GOLDENROD(Track.loop(R.raw.gbc_bgm_goldenrod, 42240, 1737569, 1739969)),
        BICYCLE(Track.loop(R.raw.gbc_bgm_bicycle, 157440, 1507644, 1510044)),
        POKECENTER(Track.loop(R.raw.gbc_bgm_pokecenter, 24000, 1487992, 1490392)),
        GYM(Track.loop(R.raw.gbc_bgm_gym, 24000, 1716702, 1719102)),
        MAGNET_TRAIN(Track.loop(R.raw.gbc_bgm_magnet_train, 0, 328820, 331220));

        final Track track;

        Song(Track track) { this.track = track; }
    }

    GbcBgm(Context ctx) { super(ctx, 0.42f, 0.30f, 0.26f); }

    private static Song songFor(MapId map, boolean onBike, boolean ridingTrain) {
        if (ridingTrain) return Song.MAGNET_TRAIN;
        if (map == MapId.PC) return Song.POKECENTER;
        if (map == MapId.GYM) return Song.GYM;
        if (map == MapId.EXT && onBike) return Song.BICYCLE;
        return Song.GOLDENROD;
    }

    void preloadIntro() { preload(Song.INTRO_1.track, Song.INTRO_2.track); }

    /** Cuts to a song from its first frame, in step with the intro's pictures. */
    void playNow(Song song) { play(song.track, true); }

    void setWorldState(MapId map, boolean onBike, boolean ridingTrain) {
        play(songFor(map, onBike, ridingTrain).track, false);
    }
}
