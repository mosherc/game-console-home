package com.oso.gameconsolehome.themes.ps4;

import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HiddenApps;
import com.oso.gameconsolehome.core.HomeItem;

import java.util.ArrayList;
import java.util.List;

/** What the PS4 home shows: one row of What's New, everything on the TV in the shared sort's order, and the Library. */
final class Ps4Model {
    private static final String WHATS_NEW = "whats_new", LIBRARY = "library";

    final List<HomeItem> row = new ArrayList<>();
    /** Every app and input. */
    final List<HomeItem> all;
    /** What was opened, the most recent first. */
    final List<HomeItem> recent;
    final String sortLabel;

    Ps4Model(Catalog cat, HiddenApps hidden, AppHistory history, AppHistory.SortMode sort) {
        all = HomeItem.installed(cat, hidden, history, sort);
        recent = HomeItem.recent(all);
        sortLabel = sort.label;
        row.add(new HomeItem(HomeItem.Kind.HUB, WHATS_NEW, "What's New"));
        row.addAll(all);
        row.add(new HomeItem(HomeItem.Kind.LIBRARY, LIBRARY, "Library"));
    }
}
