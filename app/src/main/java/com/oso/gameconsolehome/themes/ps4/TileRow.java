package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Canvas;
import android.graphics.Paint;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.Trail;

import java.util.ArrayList;
import java.util.List;

/**
 * The home's row of tiles: the selected one large in its fixed place with its button below, the rest passing by at
 * either side. With the function area open they sink to the foot of the screen, all one size. Measured at 1080p.
 */
final class TileRow {
    static final float TOP = 209, SELECTED_L = 288, SELECTED = 330, BUTTON_H = 70;
    private static final float SIZE = 200, PITCH = 204, GAP = 14.5f, REST_L = 354;
    private static final float SUNK_TOP = 912, SUNK = 182, SUNK_PITCH = 185.5f, SUNK_L = 408, SUNK_GAP = 3.5f;
    /** As the row first shows, small and in from the edges. */
    private static final float SMALL_TOP = 331, SMALL = 125, SMALL_PITCH = 129, SMALL_L = 286;
    private static final int SMALL_COUNT = 10;
    private static final float FRAME_OUT = 7, BUTTON_BASELINE = 44;
    /** How the console's row moves: there within a fifth of a second. */
    private static final float QUICK = 26;

    /** Where the row is between its arrangements, each 0 to 1. */
    static final class Pose {
        /** From the entrance's small row to its full size; the selected tile's growth; sunk under the function area. */
        float zoom = 1, grown = 1, sunk;
        /** How many tiles have their art yet; the row's opacity; and of all but the selected tile's. */
        int loaded = Integer.MAX_VALUE;
        float alpha = 1, others = 1;
    }

    private final Ps4Ui ui;
    private final Tiles tiles;
    private final Paint button;
    private final Spring place = new Spring(QUICK);
    private final Trail trail = Ps4Ui.trail();
    private List<HomeItem> items = new ArrayList<>();
    /** The last tile laid out: its left, top and side. */
    private float left, top, side;

    TileRow(Ps4Ui ui, Tiles tiles) {
        this.ui = ui;
        this.tiles = tiles;
        button = Lettering.style(ui.type.light, 31, Ps4Ui.TEXT);
        button.setTextAlign(Paint.Align.CENTER);
    }

    void set(List<HomeItem> items, int selected) {
        this.items = items;
        for (HomeItem it : items) tiles.load(it);
        place.set(selected);
        trail.set(selected);
    }

    void select(int i) {
        place.to(i);
        trail.to(i);
    }

    boolean animating() { return place.moving() || trail.fading(); }

    void draw(Canvas c, long now, Pose p, boolean focused) {
        place.step(now);
        if (p.alpha <= 0) return;
        int selected = trail.index();
        // the selected tile last, over its neighbours as they pass
        for (int i = 0; i < items.size(); i++) if (i != selected) tile(c, i, now, p, focused);
        if (selected < items.size()) tile(c, selected, now, p, focused);
    }

    private void tile(Canvas c, int i, long now, Pose p, boolean focused) {
        int k = (int) Math.floor(place.value);
        float part = place.value - k;
        layout(i - k, i, p);
        float l = left, t = top, s = side;
        if (part > 0) {
            layout(i - k - 1, i, p);
            l = Ps4Ui.lerp(l, left, part);
            t = Ps4Ui.lerp(t, top, part);
            s = Ps4Ui.lerp(s, side, part);
        }
        if (l > Ps4View.W || l + s < 0 || t > Ps4View.H) return;
        HomeItem it = items.get(i);
        boolean on = i == trail.index();
        // fades with the entrance's small row where it runs past its end
        float a = p.alpha * (on ? 1 : p.others) * (i < SMALL_COUNT ? 1 : p.zoom);
        float dim = a * Ps4Ui.lerp(1, Ps4Ui.RESTING, p.sunk);
        if (i >= p.loaded) tiles.empty(c, l, t, s, a);
        else tiles.draw(c, it, l, t, s, dim);
        float near = Math.max(0, 1 - Math.abs(i - place.value)) * p.grown * (1 - p.sunk) * p.zoom;
        float foot = BUTTON_H * near;
        if (near > 0.01f) {
            ui.box(c, l, t + s, l + s, t + s + foot, Ps4Ui.START, a);
            float ink = a * Ps4Ui.clamp(near * 3 - 2);
            if (it.kind == HomeItem.Kind.HUB) ui.glyph(c, Glyph.DOWN, l + s / 2, t + s + foot / 2, 30, Ps4Ui.TEXT, ink);
            else Lettering.text(c, "Start", l + s / 2, t + s + BUTTON_BASELINE, button, ink);
        }
        ui.frame(c, l - FRAME_OUT, t - FRAME_OUT, l + s + FRAME_OUT, t + s + foot + FRAME_OUT,
                a * trail.at(i, now, focused) * (1 - p.sunk) * p.grown);
    }

    /** Lays out the tile that's `from` places along from a selected one, into left, top and side. */
    private void layout(int from, int i, Pose p) {
        float rest = REST_L + from * PITCH;
        float full = from == 0 ? SELECTED_L : from < 0 ? SELECTED_L - GAP - SIZE + (from + 1) * PITCH
                : SELECTED_L + SELECTED + GAP + (from - 1) * PITCH;
        left = Ps4Ui.lerp(rest, full, p.grown);
        side = Ps4Ui.lerp(SIZE, from == 0 ? SELECTED : SIZE, p.grown);
        top = TOP;
        if (p.sunk > 0) {
            left = Ps4Ui.lerp(left, SUNK_L + from * SUNK_PITCH + Integer.signum(from) * SUNK_GAP, p.sunk);
            side = Ps4Ui.lerp(side, SUNK, p.sunk);
            top = Ps4Ui.lerp(top, SUNK_TOP, p.sunk);
        }
        if (p.zoom < 1) {
            left = Ps4Ui.lerp(SMALL_L + i * SMALL_PITCH, left, p.zoom);
            side = Ps4Ui.lerp(SMALL, side, p.zoom);
            top = Ps4Ui.lerp(SMALL_TOP, top, p.zoom);
        }
    }
}
