package com.oso.gameconsolehome.themes.nxe;

import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.List;

/** A channel: a name in the list on the left and a row of panes receding to the right. */
final class Channel {
    final String id, title;
    final List<Pane> panes = new ArrayList<>();
    int focus;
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

    Pane focused() { return panes.isEmpty() ? null : panes.get(Math.min(focus, panes.size() - 1)); }
}
