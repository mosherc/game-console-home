package com.oso.gameconsolehome.themes.nxe;

import com.oso.gameconsolehome.core.Selection;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.List;

/** A channel: a name in the list on the left and a row of panes receding to the right. */
final class Channel {
    final String id, title;
    final List<Pane> panes = new ArrayList<>();
    int focus;
    /** A shelf of game cases (as Marketplace's game lists) instead of panes. */
    boolean boxes;
    /** At the top right of a shelf, in place of the gamer: what it is ("Most Popular") and a line on it. */
    String heading, subheading;
    /** The row's position: the focused pane's index, animated as it slides. */
    final Tween scroll = new Tween();

    Channel(String id, String title) {
        this.id = id;
        this.title = title;
        scroll.set(0);
    }

    Channel add(Pane p) {
        panes.add(p);
        return this;
    }

    /** Rest where this channel's old self did. */
    void keepFocus(Channel old) { focus = Selection.keep(panes, Selection.at(old.panes, old.focus), old.focus, Pane::same); }

    Pane focused() { return panes.isEmpty() ? null : panes.get(Math.min(focus, panes.size() - 1)); }
}
