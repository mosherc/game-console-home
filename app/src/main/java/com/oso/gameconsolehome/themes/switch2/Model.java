package com.oso.gameconsolehome.themes.switch2;

import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HiddenApps;
import com.oso.gameconsolehome.core.HomeItem;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** What the home shows: the first of everything on the TV in the shared sort's order, as the console's row holds twelve. */
final class Model {
    private static final int ROW = 12;

    final List<HomeItem> all, row, games, inputs, recent;
    final String sortLabel;

    Model(Catalog cat, HiddenApps hidden, AppHistory history, AppHistory.SortMode sort) {
        all = HomeItem.installed(cat, hidden, history, sort);
        row = all.subList(0, Math.min(ROW, all.size()));
        games = only(it -> it.game);
        inputs = only(HomeItem::ownHistory);
        recent = HomeItem.recent(all);
        sortLabel = sort.label;
    }

    private List<HomeItem> only(Predicate<HomeItem> wanted) {
        List<HomeItem> out = new ArrayList<>();
        for (HomeItem it : all) if (wanted.test(it)) out.add(it);
        return out;
    }
}
