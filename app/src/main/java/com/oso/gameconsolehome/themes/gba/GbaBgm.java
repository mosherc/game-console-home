package com.oso.gameconsolehome.themes.gba;

import android.content.Context;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.LoopPlayer;
import com.oso.gameconsolehome.themes.gba.SlateportMap.MapId;

/** Pokémon Emerald's music: the intro's two pieces, the title's, and one for each part of the world. */
final class GbaBgm extends LoopPlayer {
    enum Zone {
        INTRO_1(Track.once(R.raw.gba_bgm_intro1, 1767744)),
        INTRO_2(Track.once(R.raw.gba_bgm_intro2, 763200)),
        TITLE(Track.loop(R.raw.gba_bgm_title, 0, 4831250, 4833650)),
        SLATEPORT(Track.loop(R.raw.gba_bgm_slateport, 168771, 4089879, 4092279)),
        ROUTE_109(Track.loop(R.raw.gba_bgm_route104, 270997, 2088037, 2090437)),
        CYCLING(Track.loop(R.raw.gba_bgm_cycling, 94080, 2442272, 2444672)),
        POKECENTER(Track.loop(R.raw.gba_bgm_pokecenter, 218265, 1999129, 2001529)),
        POKEMART(Track.loop(R.raw.gba_bgm_pokemart, 310511, 2195087, 2197487));

        final Track track;

        Zone(Track track) { this.track = track; }
    }

    GbaBgm(Context ctx) { super(ctx, 0.36f, 0.32f, 0.28f); }

    static Zone zoneFor(MapId map, int playerY, boolean onBike) {
        if (map == MapId.PC || map == MapId.PC2) return Zone.POKECENTER;
        if (map == MapId.MART) return Zone.POKEMART;
        if (map == MapId.SHOUSE) return Zone.ROUTE_109;
        if (map == MapId.EXT && onBike) return Zone.CYCLING;
        if (map == MapId.MUSEUM || map == MapId.HARBOR) return Zone.SLATEPORT;
        return playerY >= 60 ? Zone.ROUTE_109 : Zone.SLATEPORT;
    }

    void setZone(MapId map, int playerY, boolean onBike) { setDirectZone(zoneFor(map, playerY, onBike)); }

    void setDirectZone(Zone zone) { play(zone.track, false); }

    /** Cuts to a zone from its first frame, in step with the intro's and title's pictures. */
    void playImmediateZone(Zone zone) {
        play(zone.track, true);
        setActive(true);
    }
}
