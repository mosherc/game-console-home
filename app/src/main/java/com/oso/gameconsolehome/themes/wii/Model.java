package com.oso.gameconsolehome.themes.wii;

import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HiddenApps;
import com.oso.gameconsolehome.core.HomeItem;

import java.util.List;
import java.util.stream.Collectors;

/** What the menu shows: a channel for everything on the TV, in the shared sort's order, and the hidden apps on its SD card. */
final class Model {
    final List<HomeItem> channels, apps, card, recent;

    Model(Catalog cat, HiddenApps hidden, AppHistory history, AppHistory.SortMode sort) {
        channels = HomeItem.installed(cat, hidden, history, sort);
        apps = channels.stream().filter(it -> it.kind == HomeItem.Kind.APP).collect(Collectors.toList());
        card = HomeItem.hidden(cat, hidden, sort);
        recent = HomeItem.recent(channels);
    }
}
