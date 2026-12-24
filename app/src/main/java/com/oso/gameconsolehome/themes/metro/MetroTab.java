package com.oso.gameconsolehome.themes.metro;

import com.oso.gameconsolehome.core.Selection;

import java.util.ArrayList;
import java.util.List;

/** A pivot across the top ("home", "games"...) and its tiles, or a page opened from a tile. */
final class MetroTab {
    final String id, label;
    final List<Tile> tiles = new ArrayList<>();
    /** A full-screen photo behind this tab (Bing's), an asset path; null for the dashboard's grey. */
    String background;
    int focus = -1;
    /** Pages only: the first tile row on screen (on a shelf, the first case). */
    int scroll;
    /** A page shown as My Games' shelf of game cases, one row, instead of a grid of tiles. */
    boolean shelf;

    MetroTab(String id, String label) {
        this.id = id;
        this.label = label;
    }

    Tile add(Tile t) {
        tiles.add(t);
        if (focus < 0 && t.focusable()) focus = tiles.size() - 1;
        return t;
    }

    /** How wide its tiles reach. */
    float width() {
        float r = 0;
        for (Tile t : tiles) r = Math.max(r, t.x + t.w);
        return r;
    }

    /** Rest where this tab's or page's old self did. */
    void keepFocus(MetroTab old) {
        int i = Selection.keep(tiles, old.focused(), old.focus, Tile::same);
        if (i < tiles.size() && tiles.get(i).focusable()) focus = i;
    }

    Tile focused() { return focus >= 0 && focus < tiles.size() ? tiles.get(focus) : null; }

    /**
     * The nearest focusable tile from the focused one in a direction (dx, dy one of -1, 0, 1), by the
     * tiles' edges: it must lie wholly past the focused tile's edge that way. -1 if none.
     */
    int neighbour(int dx, int dy) {
        Tile f = focused();
        if (f == null) return -1;
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < tiles.size(); i++) {
            Tile t = tiles.get(i);
            if (i == focus || !t.focusable()) continue;
            float along, across;
            if (dx != 0) {
                if (dx > 0 ? t.x < f.x + f.w - 1 : t.x + t.w > f.x + 1) continue;
                along = dx > 0 ? t.x - (f.x + f.w) : f.x - (t.x + t.w);
                across = overlap(t.y, t.y + t.h, f.y, f.y + f.h) ? 0 : Math.abs(t.cy() - f.cy());
            } else {
                if (dy > 0 ? t.y < f.y + f.h - 1 : t.y + t.h > f.y + 1) continue;
                along = dy > 0 ? t.y - (f.y + f.h) : f.y - (t.y + t.h);
                across = overlap(t.x, t.x + t.w, f.x, f.x + f.w) ? Math.abs(t.x - f.x) * 0.25f : Math.abs(t.cx() - f.cx());
            }
            float d = along + across * 2;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** The focusable tile nearest a tab's edge, at about this height: arriving from a neighbouring tab. */
    int entry(boolean fromLeft, float y) {
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < tiles.size(); i++) {
            Tile t = tiles.get(i);
            if (!t.focusable()) continue;
            float d = (fromLeft ? t.x : width() - (t.x + t.w)) * 4 + Math.abs(t.cy() - y);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private static boolean overlap(float a0, float a1, float b0, float b1) { return a0 < b1 - 1 && b0 < a1 - 1; }
}
