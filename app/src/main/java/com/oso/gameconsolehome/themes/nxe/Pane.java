package com.oso.gameconsolehome.themes.nxe;

import android.graphics.Bitmap;

import com.oso.gameconsolehome.core.WatchNext;

import java.util.Objects;

/** One pane in an NXE channel: a green pane with a glass icon, an app's art, or the gamer card. */
final class Pane {
    enum Kind { GREEN, ART, GAMER_CARD, FRIEND }

    final Kind kind;
    final String title;
    /** On a shelf, what it is ("Xbox 360 Game", "Arcade Game"), in the line under the front case. */
    String type;
    /** A second line under the title ("13.9 GB free", "Xbox LIVE"), or null. */
    String subtitle;
    /** An icon in assets/metro/icons, or null. */
    String icon;
    Bitmap art;
    /** A real game played (its box art, read when first drawn), or a friend; null for anything else. */
    com.oso.gameconsolehome.xbox.Gamer.Game game;
    com.oso.gameconsolehome.xbox.Gamer.Friend friend;
    /** Non-null when this pane represents a Watch Next item. */
    WatchNext.Item watchNext;
    Runnable action;
    /** An app's package, for the options (Information, Delete, Hide); null for anything else. */
    String pkg;
    boolean removable;
    /** Kept for the look, with nothing behind it on a TV: selecting it gets the console's "inactive" sound. */
    boolean dead;
    /** ART: the colour its banner is letterboxed in, worked out once. */
    int fill;
    boolean fillKnown;

    Pane(Kind kind, String title) {
        this.kind = kind;
        this.title = title;
    }

    /** The same pane, before and after its channel is built again. */
    boolean same(Pane o) {
        if (watchNext != null || o.watchNext != null) return WatchNext.same(watchNext, o.watchNext);
        return kind == o.kind && Objects.equals(title, o.title) && Objects.equals(pkg, o.pkg);
    }

    Pane sub(String s) {
        subtitle = s;
        return this;
    }
}
