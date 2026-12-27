package com.oso.gameconsolehome.core;

import android.content.Intent;
import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** One tile on a console's home: an app, an HDMI input, Live TV, or a page of the theme's own. */
public final class HomeItem {
    /** HUB is the console's own page of news (the PS5's Explore, the PS4's What's New); LIBRARY lists everything. */
    public enum Kind { HUB, WATCH_NEXT, APP, INPUT, LIVE_TV, LIBRARY }

    public static final String LIVE_TV_KEY = "live_tv", WATCH_NEXT_KEY = "watch_next";

    public final Kind kind;
    /** The app's package, or the input's id: what its art and history are keyed by. */
    public final String key;
    public final String label;
    /** What it is, in a word ("APP", "HDMI 2"), or null for none. */
    public String badge;
    public boolean game;
    public Bitmap icon, banner;
    public Intent intent;
    /** The package to try when the intent can't be opened (an app), else null. */
    public String pkg;
    public boolean removable;
    public long lastOpened;
    public int opens;

    public HomeItem(Kind kind, String key, String label) {
        this.kind = kind;
        this.key = key;
        this.label = label;
    }

    /** Something that opens (an app, input or Live TV), as against a page of the theme. */
    public boolean opens() { return kind == Kind.APP || kind == Kind.INPUT || kind == Kind.LIVE_TV; }

    /** Something the launcher doesn't record opening itself, so the theme does. */
    public boolean ownHistory() { return kind == Kind.INPUT || kind == Kind.LIVE_TV; }

    /** Everything on the TV that opens and isn't hidden, in the shared sort's order. */
    public static List<HomeItem> installed(Catalog cat, HiddenApps hidden, AppHistory history, AppHistory.SortMode sort) {
        List<HomeItem> out = new ArrayList<>();
        for (Catalog.App a : cat.apps) {
            if (hidden.contains(a.pkg)) continue;
            out.add(app(a));
        }
        for (Catalog.Input in : cat.inputs) {
            HomeItem it = new HomeItem(Kind.INPUT, in.id, in.title);
            it.badge = in.portLabel;
            it.game = in.game;
            it.intent = in.intent;
            it.lastOpened = history.lastOpened(in.id);
            it.opens = history.openCount(in.id);
            out.add(it);
        }
        if (cat.liveTv != null) {
            HomeItem it = new HomeItem(Kind.LIVE_TV, LIVE_TV_KEY, "Live TV");
            it.badge = "TV";
            it.intent = cat.liveTv;
            it.pkg = cat.liveTvFallbackPkg;
            it.lastOpened = history.lastOpened(LIVE_TV_KEY);
            it.opens = history.openCount(LIVE_TV_KEY);
            out.add(it);
        }
        out.sort(order(sort));
        return out;
    }

    private static HomeItem app(Catalog.App a) {
        HomeItem it = new HomeItem(Kind.APP, a.pkg, a.label);
        it.game = a.game || a.kind == Catalog.Kind.GAME;
        it.badge = it.game ? "GAME" : "APP";
        it.icon = a.icon;
        it.banner = a.banner;
        it.intent = a.intent;
        it.pkg = a.pkg;
        it.removable = a.removable;
        it.lastOpened = a.lastOpened;
        it.opens = a.openCount;
        return it;
    }

    /** The apps hidden from Home, for a theme that shows where they went. */
    public static List<HomeItem> hidden(Catalog cat, HiddenApps hidden, AppHistory.SortMode sort) {
        List<HomeItem> out = new ArrayList<>();
        for (Catalog.App a : cat.apps) if (hidden.contains(a.pkg)) out.add(app(a));
        out.sort(order(sort));
        return out;
    }

    /** The ones that have been opened, the most recent first. */
    public static List<HomeItem> recent(List<HomeItem> items) {
        List<HomeItem> out = new ArrayList<>();
        for (HomeItem it : items) if (it.lastOpened > 0) out.add(it);
        out.sort((a, b) -> Long.compare(b.lastOpened, a.lastOpened));
        return out;
    }

    /** Where the item with this key is, or -1. */
    public static int indexOf(List<HomeItem> items, String key) {
        if (key == null) return -1;
        for (int i = 0; i < items.size(); i++) if (items.get(i).key.equals(key)) return i;
        return -1;
    }

    private static Comparator<HomeItem> order(AppHistory.SortMode sort) {
        Comparator<HomeItem> byName = (a, b) -> a.label.compareToIgnoreCase(b.label);
        switch (sort) {
            case MOST_OPENED:
                return Comparator.<HomeItem>comparingInt(i -> -i.opens)
                        .thenComparingLong(i -> -i.lastOpened)
                        .thenComparing(byName);
            case ALPHABETICAL:
                return byName;
            default:
                return Comparator.<HomeItem>comparingLong(i -> -i.lastOpened).thenComparing(byName);
        }
    }
}
