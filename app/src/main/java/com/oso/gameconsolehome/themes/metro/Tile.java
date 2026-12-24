package com.oso.gameconsolehome.themes.metro;

import android.graphics.Bitmap;

import com.oso.gameconsolehome.core.WatchNext;

import java.util.Objects;

/** One tile on a Metro tab or page, placed in that tab's own space (left of its content = 0, tile row top = 0). */
final class Tile {
    enum Kind {
        /** A flat green tile: an icon and a title. */
        GREEN,
        /** Artwork (an app's banner, an input's picture), letterboxed in the colour of its edges. */
        ART,
        /** Social's avatars, standing on the floor: not focusable. */
        AVATARS,
        /** Social's gamertag and gamerscore beside the avatars: not focusable. */
        PROFILE,
        /** Bing's logo, left of its search box: not focusable. */
        BING_LOGO,
        /** Bing's search box. */
        SEARCH
    }

    final Kind kind;
    final String title;
    /** An icon in assets/metro/icons, or null. */
    String icon;
    Bitmap art;
    /** Its name on a shelf, under its case, when the title isn't shown (an app's banner already says it). */
    String name;
    /** A real game played or a friend, whose picture is read when first drawn; null for anything else. */
    com.oso.gameconsolehome.xbox.Gamer.Game game;
    com.oso.gameconsolehome.xbox.Gamer.Friend friend;
    /** Non-null when this tile represents a Watch Next item. */
    WatchNext.Item watchNext;
    /** Optional small top badge / subtitle (e.g. "UP NEXT · Max"). */
    String badge;
    /** Greyed out (Account and Privacy, signed out): still focusable, as on the console. */
    boolean dim;
    Runnable action;
    /** An app's package, for the options (Information, Delete, Hide); null for anything else. */
    String pkg;
    boolean removable;
    float x, y, w, h;
    /** ART: the colour its banner is letterboxed in, worked out once. */
    int fill;
    boolean fillKnown;
    /** 0 at rest, 1 selected: the tile rises out of the grid (larger, a shadow, a sheen). Animated. */
    float lift;

    Tile(Kind kind, String title) {
        this.kind = kind;
        this.title = title;
    }

    /** The same tile, before and after its pivot or page is built again. */
    boolean same(Tile o) {
        if (watchNext != null || o.watchNext != null) return WatchNext.same(watchNext, o.watchNext);
        return kind == o.kind && Objects.equals(title, o.title) && Objects.equals(name, o.name) && Objects.equals(pkg, o.pkg);
    }

    boolean focusable() { return kind == Kind.GREEN || kind == Kind.ART || kind == Kind.SEARCH; }

    Tile at(float x, float y, float w, float h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        return this;
    }

    float cx() { return x + w / 2; }

    float cy() { return y + h / 2; }
}
