package com.oso.gameconsolehome.themes.ps5;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.List;

/**
 * The Game Library and the Media Library: every game (or every app) as a grid of large tiles under the page's
 * header, with Search and Sort down the left. Laid out from 2024 footage of the console's Game Library.
 */
final class Library {
    interface Listener extends Options.Actor {
        void open(HomeItem it);

        void search();

        void cycleSort();
    }

    private static final int COLUMNS = 5;
    private static final float GRID_LEFT = 188, GRID_TOP = 323, TILE = 290, PITCH = 313, GROW = 5;
    private static final float ICON_L = 60, ICON_T = 69, ICON_SIZE = 77, ICON_RADIUS = 12;
    private static final float TITLE_X = 178, TITLE_BASELINE = 117, TAB_BASELINE = 192, COUNT_BASELINE = 299, RIGHT = 1747;
    /** The round buttons down the left: Search, then Sort. */
    private static final float SIDE_X = 104, SIDE_Y = 367, SIDE_PITCH = 100, SIDE_R = 35;
    private static final int SEARCH = 0, SORT = 1, SIDE = 2;
    private static final float NAME_INSET = 20, NAME_UP = 52, STATE_UP = 22;
    private static final int BACKDROP = Color.rgb(16, 17, 21), BUTTON = Color.rgb(44, 46, 52);
    private static final String INSTALLED = "Installed";

    private final Ps5Ui ui;
    private final Tiles tiles;
    private final Panel menu;
    private final Listener listener;
    private final Paint title, tab, count, name, state, shade = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint();
    private final RectF r = new RectF();
    private final Tween fade = new Tween();
    /** The grid's scroll, in rows. */
    private final Spring scroll = new Spring(Spring.ROW);
    private List<HomeItem> items = new ArrayList<>();
    private String heading = "";
    private String sortLabel = "";
    private boolean open, side;
    private int index, sideIndex;

    Library(SstType type, Ps5Ui ui, Tiles tiles, Listener listener) {
        this.ui = ui;
        this.tiles = tiles;
        this.listener = listener;
        menu = new Panel(type, ui);
        title = Lettering.style(type.medium, 36, Color.WHITE);
        tab = Lettering.style(type.medium, 33, Color.WHITE);
        count = Lettering.style(type.medium, 24, Color.WHITE);
        name = Lettering.style(type.medium, 25, Color.WHITE);
        state = Lettering.style(type.medium, 20, Color.WHITE);
        state.setShadowLayer(4, 0, 1, Color.argb(160, 0, 0, 0));
        glow.setShader(new RadialGradient(1500, 120, 1000, Color.argb(46, 120, 132, 165), Color.TRANSPARENT, Shader.TileMode.CLAMP));
    }

    boolean isOpen() { return open; }

    boolean animating() { return fade.value != fade.to || scroll.moving() || menu.animating(); }

    /** Opens on its first tile, or on Sort when it's empty. */
    void open(String heading, List<HomeItem> items, String sortLabel) {
        this.heading = heading;
        open = true;
        index = 0;
        scroll.set(0);
        set(items, sortLabel);
        // with nothing to show, the focus starts on the buttons at the left
        side = items.isEmpty();
        sideIndex = SORT;
        fade.to(1, 200, new LinearInterpolator());
    }

    /** New contents while open (an app came or went, or the sort changed): the same tile stays selected. */
    void set(List<HomeItem> items, String sortLabel) {
        String key = index < this.items.size() ? this.items.get(index).key : null;
        this.items = items;
        this.sortLabel = sortLabel;
        index = 0;
        for (int i = 0; i < items.size(); i++) if (items.get(i).key.equals(key)) index = i;
        scroll.to(target());
    }

    void hide() {
        if (menu.isOpen()) menu.close();
        open = false;
        fade.to(0, 200, new LinearInterpolator());
    }

    /** Keeps the selected row second from the top once past the first. */
    private float target() { return Math.max(0, index / COLUMNS - 1); }

    void draw(Canvas c, long now) {
        fade.step(now);
        float a = fade.value;
        if (a <= 0) return;
        scroll.step(now);
        float dy = -scroll.value * PITCH;
        ui.box(c, 0, 0, Ps5View.W, Ps5View.H, 0, BACKDROP, a);
        glow.setAlpha(Math.round(255 * a));
        c.drawRect(0, 0, Ps5View.W, Ps5View.H, glow);
        c.save();
        c.translate(0, dy);
        header(c, a);
        for (int i = 0; i < items.size(); i++) {
            float left = GRID_LEFT + (i % COLUMNS) * PITCH, top = GRID_TOP + (i / COLUMNS) * PITCH;
            if (top + dy > Ps5View.H || top + TILE + dy < 0) continue;
            tile(c, items.get(i), left, top, i == index && !side, a);
        }
        c.restore();
        menu.draw(c, now);
    }

    private void header(Canvas c, float a) {
        ui.box(c, ICON_L, ICON_T, ICON_L + ICON_SIZE, ICON_T + ICON_SIZE, ICON_RADIUS, BUTTON, a);
        ui.library(c, ICON_L + ICON_SIZE / 2, ICON_T + ICON_SIZE / 2, 0.82f, Color.WHITE, a);
        Lettering.text(c, heading, TITLE_X, TITLE_BASELINE, title, a);
        Lettering.text(c, INSTALLED, TITLE_X + 3, TAB_BASELINE, tab, a);
        Lettering.text(c, "All: " + items.size(), TITLE_X + 5, COUNT_BASELINE, count, a);
        String sort = "Sort by: " + sortLabel;
        Lettering.text(c, sort, RIGHT - count.measureText(sort), COUNT_BASELINE, count, a);
        for (int i = 0; i < SIDE; i++) {
            float y = SIDE_Y + i * SIDE_PITCH;
            boolean f = side && sideIndex == i;
            ui.box(c, SIDE_X - SIDE_R, y - SIDE_R, SIDE_X + SIDE_R, y + SIDE_R, SIDE_R, f ? Ps5Ui.GLASS_FOCUS : BUTTON, a);
            int ink = f ? Color.BLACK : Color.WHITE;
            if (i == SEARCH) ui.search(c, SIDE_X, y, ink, a);
            else ui.sort(c, SIDE_X, y, ink, a);
        }
    }

    private void tile(Canvas c, HomeItem it, float left, float top, boolean selected, float a) {
        float s = TILE;
        if (selected) {
            left -= GROW;
            top -= GROW;
            s += 2 * GROW;
        }
        tiles.draw(c, it, left, top, s, a);
        float bottom = top + s;
        String what = it.kind == HomeItem.Kind.APP ? INSTALLED : it.badge;
        if (selected) {
            // the selected tile names itself over a shade rising from its foot
            shade.setShader(new LinearGradient(0, bottom - s * 0.45f, 0, bottom, Color.TRANSPARENT, Color.argb(200, 0, 0, 0), Shader.TileMode.CLAMP));
            shade.setAlpha(Math.round(255 * a));
            r.set(left, top, left + s, bottom);
            c.drawRoundRect(r, s * Tiles.RADIUS, s * Tiles.RADIUS, shade);
            Lettering.text(c, Lettering.fit(it.label, name, s - 2 * NAME_INSET), left + NAME_INSET, bottom - NAME_UP, name, a);
            ui.ring(c, left, top, left + s, bottom, s * Tiles.RADIUS, a);
        }
        if (what != null) Lettering.text(c, what, left + NAME_INSET, bottom - STATE_UP, state, a);
    }

    boolean key(KeyEvent e) {
        if (menu.isOpen()) return menu.key(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode();
        if (Keys.back(k)) {
            if (e.getRepeatCount() == 0) {
                listener.sound(Home.Sound.BACK);
                hide();
            }
            return true;
        }
        if (side) sideKey(k, e.getRepeatCount() == 0);
        else gridKey(k);
        return true;
    }

    private void sideKey(int k, boolean first) {
        if (k == KeyEvent.KEYCODE_DPAD_UP && sideIndex > 0) move(() -> sideIndex--);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN && sideIndex < SIDE - 1) move(() -> sideIndex++);
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && !items.isEmpty()) move(() -> side = false);
        else if (Keys.ok(k) && first) {
            listener.sound(Home.Sound.SELECT);
            if (sideIndex == SEARCH) listener.search();
            else listener.cycleSort();
        }
    }

    private void gridKey(int k) {
        int col = index % COLUMNS, n = items.size();
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (col > 0) select(index - 1);
            else move(() -> side = true);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (col < COLUMNS - 1 && index < n - 1) select(index + 1);
        } else if (k == KeyEvent.KEYCODE_DPAD_UP) {
            if (index >= COLUMNS) select(index - COLUMNS);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            // down from a row with fewer below lands on the last tile, as the console's grid does
            if (index / COLUMNS < (n - 1) / COLUMNS) select(Math.min(n - 1, index + COLUMNS));
        } else if (Keys.ok(k) && n > 0) {
            listener.sound(Home.Sound.SELECT);
            listener.open(items.get(index));
        } else if (Keys.options(k) && n > 0 && Options.has(items.get(index))) {
            openMenu(items.get(index));
        }
    }

    /** The menu beside the tile, on its right unless that runs off the screen. */
    private void openMenu(HomeItem it) {
        float left = GRID_LEFT + (index % COLUMNS) * PITCH, top = GRID_TOP + (index / COLUMNS) * PITCH - scroll.target * PITCH;
        float x = left + TILE + 26;
        if (x + Panel.WIDTH_PLAIN > Ps5View.W - 40) x = left - 26 - Panel.WIDTH_PLAIN;
        Options.open(menu, it, listener, x, top, false);
    }

    private void select(int i) {
        index = i;
        scroll.to(target());
        listener.sound(Home.Sound.MOVE);
    }

    private void move(Runnable change) {
        change.run();
        listener.sound(Home.Sound.MOVE);
    }
}
