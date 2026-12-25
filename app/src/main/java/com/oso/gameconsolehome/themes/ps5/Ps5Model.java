package com.oso.gameconsolehome.themes.ps5;

import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HiddenApps;
import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.WatchNext;

import java.util.ArrayList;
import java.util.List;

/** What the PS5 home shows: the Games row and the Media row, each a list of tiles. */
final class Ps5Model {
    static final String EXPLORE_KEY = "explore", GAME_LIBRARY = "game_library", MEDIA_LIBRARY = "media_library";

    final List<HomeItem> games = new ArrayList<>(), media = new ArrayList<>();
    /** Every app and input, for the libraries. */
    final List<HomeItem> all;
    /** The games played on this TV, the most recent first: the profile's and Explore's own play history. */
    final List<HomeItem> played = new ArrayList<>();

    private Ps5Model(List<HomeItem> all) { this.all = all; }

    /**
     * Games: Explore, then the games and the HDMI inputs (usually consoles), then the Game Library. Media:
     * everything else and Live TV, then the Media Library. Each in the shared sort's order.
     */
    static Ps5Model build(Catalog cat, HiddenApps hidden, AppHistory history, AppHistory.SortMode sort, WatchNext watchNext) {
        Ps5Model m = new Ps5Model(HomeItem.installed(cat, hidden, history, sort));
        m.games.add(new HomeItem(HomeItem.Kind.HUB, EXPLORE_KEY, "Explore"));
        if (watchNext != null && !watchNext.isEmpty()) {
            HomeItem wn = new HomeItem(HomeItem.Kind.WATCH_NEXT, HomeItem.WATCH_NEXT_KEY, "Watch Next");
            wn.badge = "UP NEXT";
            m.media.add(wn);
        }
        for (HomeItem it : m.all) (it.game || it.kind == HomeItem.Kind.INPUT ? m.games : m.media).add(it);
        for (HomeItem it : HomeItem.recent(m.games)) if (it.game) m.played.add(it);
        m.games.add(new HomeItem(HomeItem.Kind.LIBRARY, GAME_LIBRARY, "Game Library"));
        m.media.add(new HomeItem(HomeItem.Kind.LIBRARY, MEDIA_LIBRARY, "Media Library"));
        return m;
    }
}
