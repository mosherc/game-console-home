package com.oso.gameconsolehome.themes.switch2;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.Trail;

import java.util.ArrayList;
import java.util.List;

/** The home's row of software, ending in View More. It moves only when the cursor would leave its four places. */
final class Row {
    static final float TOP = 300, SIZE = 384, RADIUS = 20;
    private static final float LEFT = 159, PITCH = 406, OUT = 12;
    private static final int PLACES = 4, BLANKS = 5;
    private static final float MORE_GAP = 191, MORE_R = 118, MORE_X = 1580, MORE_BASELINE = 335;
    private static final float NAME_BASELINE = 264, NAME_W = 640, NAME_SPACE = 84;
    /** A name too long for its place waits, then runs past (px a second). */
    private static final float NAME_WAITS = 1.2f, NAME_RUNS = 110;
    private static final float TILES_IN = 7.72f, EACH = 0.1f;
    /** There within a sixth of a second. */
    private static final float QUICK = 30;

    private final Ui ui;
    private final Tiles tiles;
    private final Paint name;
    private final Spring scroll = new Spring(QUICK);
    private final Trail trail = Ui.trail();
    private List<HomeItem> items = new ArrayList<>();
    private String key;
    /** The leftmost of the four places' items. */
    private int from;
    private long movedAt;

    Row(Ui ui, Tiles tiles) {
        this.ui = ui;
        this.tiles = tiles;
        name = ui.style(37.5f);
    }

    /** New contents: the same software stays selected where it can. */
    void set(List<HomeItem> items) {
        boolean more = onMore() && !this.items.isEmpty();
        this.items = items;
        for (HomeItem it : items) tiles.load(it);
        int i = more ? items.size() : HomeItem.indexOf(items, key);
        trail.set(i >= 0 ? i : Math.min(trail.index(), items.size()));
        arrange();
        scroll.set(scroll.target);
    }

    void first() {
        trail.set(0);
        from = 0;
        arrange();
        scroll.set(0);
    }

    boolean onMore() { return trail.index() >= items.size(); }

    HomeItem item() { return onMore() ? null : items.get(trail.index()); }

    boolean move(int by) {
        int i = trail.index() + by;
        if (i < 0 || i > items.size()) return false;
        trail.to(i);
        arrange();
        return true;
    }

    private void arrange() {
        movedAt = SystemClock.uptimeMillis();
        key = onMore() ? null : item().key;
        int i = trail.index();
        from = Math.max(0, Math.min(from, i));
        if (onMore()) {
            from = Math.max(0, i - PLACES + 1);
            scroll.to(Math.max(0, moreX() - MORE_X));
            return;
        }
        from = Math.max(from, i - PLACES + 1);
        scroll.to(from * PITCH);
    }

    /** View More's centre, before scrolling. */
    private float moreX() { return LEFT + (items.size() - 1) * PITCH + SIZE + MORE_GAP; }

    boolean animating() { return scroll.moving() || trail.fading(); }

    /** t: seconds into the startup, or negative after it; filled: whether the tiles have their pictures yet, 0 to 1. */
    void draw(Canvas c, long now, float t, float filled, boolean focused, float alpha) {
        scroll.step(now);
        for (int i = 0; i < (items.isEmpty() ? BLANKS : items.size()); i++) {
            float x = LEFT + i * PITCH - scroll.value;
            if (x > Switch2View.W || x + SIZE < 0) continue;
            float in = t < 0 ? 1 : t - TILES_IN - i * EACH;
            if (in <= 0) continue;
            float y = TOP - 46 * (t < 0 ? 0 : Home.drop(in)), a = alpha * Ui.clamp(in / 0.12f);
            boolean there = i < items.size();
            if (!there || filled < 1) tiles.blank(c, x, y, SIZE, RADIUS, a);
            if (!there) continue;
            float on = a * trail.at(i, now, focused);
            if (on > 0) {
                ui.box(c, x - OUT + 2, y - OUT + 2, x + SIZE + OUT - 2, y + SIZE + OUT - 2, RADIUS + OUT, ui.palette.gap, on);
                ui.ring(c, x - OUT, y - OUT, x + SIZE + OUT, y + SIZE + OUT, RADIUS + OUT, on);
            }
            tiles.draw(c, items.get(i), x, y, SIZE, RADIUS, a * filled);
            if (focused && i == trail.index()) name(c, now, items.get(i).label, x + SIZE / 2, a);
        }
        if (!items.isEmpty()) more(c, now, focused, alpha * filled);
    }

    private void more(Canvas c, long now, boolean focused, float alpha) {
        float x = moreX() - scroll.value, y = TOP + SIZE / 2, r = MORE_R + OUT;
        if (x - r > Switch2View.W) return;
        ui.dot(c, x, y, MORE_R, ui.palette.dock, alpha);
        ui.glyph(c, Glyph.GRID, x, y, 92, ui.palette.grey, alpha);
        float on = alpha * trail.at(items.size(), now, focused);
        ui.ring(c, x - r, y - r, x + r, y + r, r, on);
        if (focused && onMore()) centred(c, "View More", x, MORE_BASELINE, alpha);
    }

    private void centred(Canvas c, String s, float x, float y, float alpha) {
        Ui.text(c, s, x - name.measureText(s) / 2, y, name, ui.palette.accent, alpha);
    }

    private void name(Canvas c, long now, String s, float x, float alpha) {
        float w = name.measureText(s);
        if (w <= NAME_W) {
            // never off the screen's edge
            centred(c, s, Math.max(x, 72 + w / 2), NAME_BASELINE, alpha);
            return;
        }
        float t = (now - movedAt) / 1000f - NAME_WAITS, lap = w + NAME_SPACE;
        float run = t <= 0 ? 0 : (t * NAME_RUNS) % lap;
        c.save();
        c.clipRect(x - NAME_W / 2, NAME_BASELINE - 50, x + NAME_W / 2, NAME_BASELINE + 20);
        for (int i = 0; i < 2; i++) Ui.text(c, s, x - NAME_W / 2 - run + i * lap, NAME_BASELINE, name, ui.palette.accent, alpha);
        c.restore();
    }
}
