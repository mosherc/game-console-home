package com.oso.gameconsolehome.themes.ps5;

import android.content.Intent;
import android.graphics.Bitmap;

import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HiddenApps;
import com.oso.gameconsolehome.core.WatchNext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** What the PS5 home shows: the Games row and the Media row, each a list of tiles. */
final class Ps5Model {
    /** What a tile is: Explore, Watch Next, an app, an HDMI input, Live TV, or the row's library at its end. */
    enum Kind { EXPLORE, WATCH_NEXT, APP, INPUT, LIVE_TV, LIBRARY }

    static final class Item {
        final Kind kind;
        /** The app's package, or the input's id: what its art and history are keyed by. */
        final String key;
        final String label;
        /** What it is, on the badge beside its name ("APP", "HDMI 2"), or null for none. */
        String badge;
        boolean game;
        Bitmap icon, banner;
        Intent intent;
        /** The package to try when the intent can't be opened (an app), else null. */
        String pkg;
        boolean removable;
        long lastOpened;
        int opens;

        Item(Kind kind, String key, String label) {
            this.kind = kind;
            this.key = key;
            this.label = label;
        }

        /** Something that opens (an app, input or Live TV), as against a page of this theme. */
        boolean opens() { return kind == Kind.APP || kind == Kind.INPUT || kind == Kind.LIVE_TV; }
    }

    static final String EXPLORE_KEY = "explore", WATCH_NEXT_KEY = "watch_next",
            LIVE_TV_KEY = "live_tv", GAME_LIBRARY = "game_library", MEDIA_LIBRARY = "media_library";

    final List<Item> games = new ArrayList<>(), media = new ArrayList<>();
    /** Every app and input, for the libraries. */
    final List<Item> all = new ArrayList<>();
    /** The games played on this TV, the most recent first: the profile's and Explore's own play history. */
    final List<Item> played = new ArrayList<>();

    /**
     * Games: Explore, then the games and the HDMI inputs (usually consoles), then the Game Library. Media:
     * everything else and Live TV, then the Media Library. Each in the shared sort's order.
     */
    static Ps5Model build(Catalog cat, HiddenApps hidden, AppHistory history, AppHistory.SortMode sort, WatchNext watchNext) {
        Ps5Model m = new Ps5Model();
        List<Item> games = new ArrayList<>(), media = new ArrayList<>();
        for (Catalog.App a : cat.apps) {
            if (hidden.contains(a.pkg)) continue;
            Item it = new Item(Kind.APP, a.pkg, a.label);
            it.game = a.game || a.kind == Catalog.Kind.GAME;
            it.badge = it.game ? "GAME" : "APP";
            it.icon = a.icon;
            it.banner = a.banner;
            it.intent = a.intent;
            it.pkg = a.pkg;
            it.removable = a.removable;
            it.lastOpened = a.lastOpened;
            it.opens = a.openCount;
            (it.game ? games : media).add(it);
        }
        for (Catalog.Input in : cat.inputs) {
            Item it = new Item(Kind.INPUT, in.id, in.title);
            it.badge = in.portLabel;
            it.game = in.game;
            it.intent = in.intent;
            it.lastOpened = history.lastOpened(in.id);
            it.opens = history.openCount(in.id);
            games.add(it);
        }
        if (cat.liveTv != null) {
            Item it = new Item(Kind.LIVE_TV, LIVE_TV_KEY, "Live TV");
            it.badge = "TV";
            it.intent = cat.liveTv;
            it.pkg = cat.liveTvFallbackPkg;
            it.lastOpened = history.lastOpened(LIVE_TV_KEY);
            it.opens = history.openCount(LIVE_TV_KEY);
            media.add(it);
        }
        Comparator<Item> order = order(sort);
        games.sort(order);
        media.sort(order);
        m.all.addAll(games);
        m.all.addAll(media);
        m.all.sort(order);
        for (Item it : games) if (it.game && it.lastOpened > 0) m.played.add(it);
        m.played.sort((a, b) -> Long.compare(b.lastOpened, a.lastOpened));
        m.games.add(new Item(Kind.EXPLORE, EXPLORE_KEY, "Explore"));
        m.games.addAll(games);
        m.games.add(new Item(Kind.LIBRARY, GAME_LIBRARY, "Game Library"));
        if (watchNext != null && !watchNext.isEmpty()) {
            Item wn = new Item(Kind.WATCH_NEXT, WATCH_NEXT_KEY, "Watch Next");
            wn.badge = "UP NEXT";
            m.media.add(wn);
        }
        m.media.addAll(media);
        m.media.add(new Item(Kind.LIBRARY, MEDIA_LIBRARY, "Media Library"));
        return m;
    }

    private static Comparator<Item> order(AppHistory.SortMode sort) {
        Comparator<Item> byName = (a, b) -> a.label.compareToIgnoreCase(b.label);
        switch (sort) {
            case MOST_OPENED:
                return Comparator.<Item>comparingInt(i -> -i.opens)
                        .thenComparingLong(i -> -i.lastOpened)
                        .thenComparing(byName);
            case ALPHABETICAL:
                return byName;
            default:
                return Comparator.<Item>comparingLong(i -> -i.lastOpened).thenComparing(byName);
        }
    }
}
