package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.ArrayList;
import java.util.List;

/**
 * The Library: kinds of thing down the left with how many there are of each, and those of the one in focus as a grid.
 * Going into the grid shrinks the list to its icons and enlarges the grid over where it was. Measured at 1080p.
 */
final class Library extends Page {
    private enum Kind {
        ALL("All", Glyph.ALL, 366), GAMES("Games", Glyph.CONTROLLER, 450), APPLICATIONS("Applications", Glyph.APPS, 534),
        INPUTS("Inputs", Glyph.INPUT, 618), RECENT("Recently Used", Glyph.CLOCK, 772);

        final String label;
        final Glyph glyph;
        final float y;

        Kind(String label, Glyph glyph, float y) {
            this.label = label;
            this.glyph = glyph;
            this.y = y;
        }
    }

    private enum Focus { LIST, GRID, SORT }

    private static final Kind[] KINDS = Kind.values();
    private static final int COLUMNS = 3;
    private static final float LIST_L = 135, LIST_R = 485, LIST_ICON_X = 182, LIST_TEXT_X = 224, LIST_COUNT_R = 469, LIST_HALF = 46;
    private static final float HEADING_X = 158, HEADING_R = 462, FIRST_HEADING = 290, SECOND_HEADING = 696, HEADING_LINE = 22;
    private static final float SORT_L = 1040, SORT_R = 1779, SORT_T = 147, SORT_B = 209;
    /** The grid beside the list, then with the focus in it: its left, its cells' pitch, their art's side and text's width. */
    private static final float[] SMALL = {590, 400, 200, 192, 200}, LARGE = {290, 500, 250, 240, 250};
    private static final float GRID_TOP = 250, FADE = 60, BAR_X = 1802, FRAME_OUT = 5;

    private final Ps4Ui ui;
    private final Tiles tiles;
    private final Nav nav;
    private final OptionsMenu menu;
    private final Paint entry, entryOn, count, heading, sort, name, centre;
    private final Tween large = new Tween(), change = new Tween();
    private final Trail list = Ps4Ui.trail(), grid = Ps4Ui.trail();
    /** The grid's scroll, in rows. */
    private final Spring scroll = new Spring(16);
    private final List<List<HomeItem>> kinds = new ArrayList<>();
    private Focus focus = Focus.LIST;
    private String sortLabel = "";

    Library(Ps4Ui ui, Tiles tiles, Nav nav, OptionsMenu menu) {
        super("Library");
        this.ui = ui;
        this.tiles = tiles;
        this.nav = nav;
        this.menu = menu;
        entry = Lettering.style(ui.type.light, 27, Ps4Ui.SOFT);
        entryOn = Lettering.style(ui.type.roman, 32, Ps4Ui.TEXT);
        count = Lettering.style(ui.type.medium, 23, Ps4Ui.TEXT);
        count.setTextAlign(Paint.Align.RIGHT);
        heading = Lettering.style(ui.type.light, 27, Ps4Ui.SOFT);
        sort = Lettering.style(ui.type.light, 31, Ps4Ui.TEXT);
        name = Lettering.style(ui.type.light, 30, Ps4Ui.TEXT);
        centre = Lettering.style(ui.type.light, 32, Ps4Ui.TEXT);
        centre.setTextAlign(Paint.Align.CENTER);
        change.set(1);
    }

    @Override
    void refresh(Ps4Model model) {
        String key = grid.index() < items().size() ? items().get(grid.index()).key : null;
        kinds.clear();
        for (int i = 0; i < KINDS.length; i++) kinds.add(new ArrayList<>());
        for (HomeItem it : model.all) {
            kinds.get(Kind.ALL.ordinal()).add(it);
            kinds.get((it.kind != HomeItem.Kind.APP ? Kind.INPUTS : it.game ? Kind.GAMES : Kind.APPLICATIONS).ordinal()).add(it);
        }
        kinds.get(Kind.RECENT.ordinal()).addAll(model.recent);
        sortLabel = model.sortLabel;
        // the same tile stays in focus as the contents or their order change
        int at = HomeItem.indexOf(items(), key);
        grid.set(Math.max(0, at >= 0 ? at : Math.min(grid.index(), items().size() - 1)));
        scroll.to(target());
        if (focus == Focus.GRID && items().isEmpty()) toList();
    }

    private List<HomeItem> items() { return kinds.isEmpty() ? new ArrayList<>() : kinds.get(list.index()); }

    /** Keeps a row above the one in focus in view. */
    private float target() { return Math.max(0, grid.index() / COLUMNS - 1); }

    @Override
    boolean animating() {
        return large.value != large.to || change.value != change.to || scroll.moving() || list.fading() || grid.fading();
    }

    /** The grid runs on to the foot of the screen, as the console's does. */
    @Override boolean hasFooter() { return false; }

    // ---------------------------------------------------------------- drawing

    @Override
    void draw(Canvas c, long now, float alpha) {
        large.step(now);
        change.step(now);
        scroll.step(now);
        float others = alpha * Ps4Ui.lerp(1, Ps4Ui.DIMMED, menu.shown());
        list(c, now, others);
        sort(c, others);
        grid(c, now, alpha, others);
    }

    private void list(Canvas c, long now, float a) {
        float words = a * (1 - large.value);
        heading(c, "This PS4", HEADING_X, FIRST_HEADING, a, words);
        ui.picture(c, Gamer.picture(), HEADING_X, SECOND_HEADING - 24, HEADING_X + 28, SECOND_HEADING + 4, words);
        heading(c, Lettering.fit(Gamer.tag(), heading, 250), HEADING_X + 42, SECOND_HEADING, a, words);
        for (int i = 0; i < KINDS.length; i++) {
            Kind k = KINDS[i];
            boolean on = i == list.index();
            float strength = on ? a : a * Ps4Ui.RESTING;
            ui.glyph(c, k.glyph, LIST_ICON_X, k.y, on ? 62 : 48, Ps4Ui.TEXT, strength);
            Lettering.text(c, k.label, LIST_TEXT_X, k.y + 10, on ? entryOn : entry, words);
            Lettering.text(c, String.valueOf(kinds.get(i).size()), LIST_COUNT_R, k.y + 8, count, words);
            ui.frame(c, LIST_L, k.y - LIST_HALF, LIST_R, k.y + LIST_HALF, words * list.at(i, now, focus == Focus.LIST));
        }
    }

    /** A heading and the line under it, which shortens as the list becomes icons. */
    private void heading(Canvas c, String text, float x, float baseline, float a, float words) {
        Lettering.text(c, text, x, baseline, heading, words);
        ui.hairline(c, HEADING_X, Ps4Ui.lerp(HEADING_R, HEADING_X + 48, large.value), baseline + HEADING_LINE, a);
    }

    private void sort(Canvas c, float a) {
        ui.box(c, SORT_L, SORT_T, SORT_R, SORT_B, 0x66000A60, a);
        ui.outline(c, SORT_L, SORT_T, SORT_R, SORT_B, 2, Ps4Ui.SOFT, a);
        Lettering.text(c, sortLabel, SORT_L + 20, SORT_T + 41, sort, a);
        ui.glyph(c, Glyph.CHEVRON, SORT_R - 32, (SORT_T + SORT_B) / 2, 24, Ps4Ui.TEXT, a);
        if (focus == Focus.SORT) ui.frame(c, SORT_L - FRAME_OUT, SORT_T - FRAME_OUT, SORT_R + FRAME_OUT, SORT_B + FRAME_OUT, a);
    }

    private float at(int part) { return Ps4Ui.lerp(SMALL[part], LARGE[part], large.value); }

    private void grid(Canvas c, long now, float alpha, float others) {
        List<HomeItem> items = items();
        float left = at(0), across = at(1), down = at(2), art = at(3), panel = at(4), shown = change.value;
        if (items.isEmpty()) {
            Lettering.text(c, "There are no items.", (left + SORT_R) / 2, 553, centre, others * shown);
            return;
        }
        float size = Ps4Ui.lerp(25, 30, large.value), leading = size * 1.2f, pad = 10;
        name.setTextSize(size);
        for (int i = 0; i < items.size(); i++) {
            float l = left + i % COLUMNS * across, t = GRID_TOP + (i / COLUMNS - scroll.value) * down;
            if (t > Ps4View.H || t + art < GRID_TOP - FADE) continue;
            boolean on = i == grid.index() && focus == Focus.GRID;
            // rows fade as they go up under the header
            float a = (on ? alpha : others) * shown * Ps4Ui.clamp((t + art - GRID_TOP + FADE) / down);
            ui.box(c, l + art, t, l + art + panel, t + art, Ps4Ui.PANEL, a);
            tiles.draw(c, items.get(i), l, t, art, a);
            Lettering.lines(c, Lettering.wrap(items.get(i).label, name, panel - 2 * pad, 3), l + art + pad, t + size * 1.35f, leading, name, a, false);
            ui.frame(c, l - FRAME_OUT, t - FRAME_OUT, l + art + panel + FRAME_OUT, t + art + FRAME_OUT,
                    a * grid.at(i, now, focus == Focus.GRID && menu.shown() == 0));
        }
        int rows = (items.size() + COLUMNS - 1) / COLUMNS;
        float room = Ps4View.H - GRID_TOP - 140, fit = room / down;
        if (rows > fit + 1) {
            ui.box(c, BAR_X - 2, GRID_TOP, BAR_X + 2, GRID_TOP + room, Ps4Ui.HAIRLINE, others * 0.7f);
            float from = GRID_TOP + room * scroll.value / rows;
            ui.box(c, BAR_X - 2, from, BAR_X + 2, from + room * fit / rows, Ps4Ui.TEXT, others);
        }
    }

    // ---------------------------------------------------------------- keys

    @Override
    boolean back() {
        if (focus == Focus.LIST) return false;
        toList();
        return true;
    }

    private void toList() {
        focus = Focus.LIST;
        large.to(0, 250, Tween.EASE);
        grid.set(0);
        scroll.to(0);
    }

    @Override
    void key(int k, KeyEvent e) {
        boolean first = e.getRepeatCount() == 0;
        switch (focus) {
            case LIST: listKey(k); break;
            case SORT:
                if (k == KeyEvent.KEYCODE_DPAD_DOWN && !items().isEmpty()) toGrid();
                else if (k == KeyEvent.KEYCODE_DPAD_LEFT) move(this::toList);
                else if (Keys.ok(k) && first) {
                    nav.sound(Nav.Sound.SELECT);
                    nav.launcher().cycleSort();
                }
                break;
            default: gridKey(k, first);
        }
    }

    private void listKey(int k) {
        int i = list.index();
        if (k == KeyEvent.KEYCODE_DPAD_UP && i > 0) show(i - 1);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN && i < KINDS.length - 1) show(i + 1);
        else if ((k == KeyEvent.KEYCODE_DPAD_RIGHT || Keys.ok(k)) && !items().isEmpty()) toGrid();
    }

    private void show(int kind) {
        list.to(kind);
        grid.set(0);
        change.set(0);
        change.to(1, 200, Tween.EASE);
        nav.sound(Nav.Sound.MOVE);
    }

    private void toGrid() {
        focus = Focus.GRID;
        large.to(1, 250, Tween.EASE);
        nav.sound(Nav.Sound.MOVE);
    }

    private void gridKey(int k, boolean first) {
        int i = grid.index(), n = items().size();
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (i % COLUMNS > 0) select(i - 1);
            else move(this::toList);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (i % COLUMNS < COLUMNS - 1 && i < n - 1) select(i + 1);
        } else if (k == KeyEvent.KEYCODE_DPAD_UP) {
            if (i >= COLUMNS) select(i - COLUMNS);
            else move(() -> focus = Focus.SORT);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            // down from a row with fewer below lands on the last
            if (i / COLUMNS < (n - 1) / COLUMNS) select(Math.min(n - 1, i + COLUMNS));
        } else if (Keys.ok(k) && first) {
            nav.sound(Nav.Sound.SELECT);
            nav.launch(items().get(i));
        } else if (Keys.options(k) && first && OptionsMenu.has(items().get(i))) {
            menu.openFor(items().get(i));
        }
    }

    private void select(int i) {
        move(() -> grid.to(i));
        scroll.to(target());
    }

    private void move(Runnable change) {
        change.run();
        nav.sound(Nav.Sound.MOVE);
    }
}
