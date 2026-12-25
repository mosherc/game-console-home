package com.oso.gameconsolehome.themes.switch2;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.Trail;

import java.util.ArrayList;
import java.util.List;

/** View More: everything on the TV in a grid, under tabs, with the sort beside it. */
final class AllSoftware extends Page {
    enum Tab {
        ALL("Software"), GAMES("Games"), INPUTS("Inputs");

        final String label;

        Tab(String label) { this.label = label; }

        List<HomeItem> of(Model m) { return this == ALL ? m.all : this == GAMES ? m.games : m.inputs; }
    }

    private static final Tab[] TABS = Tab.values();
    private static final int COLUMNS = 6;
    private static final float LEFT = 254, TOP = 196, SIZE = 239, PITCH = 254, RADIUS = 14, OUT = 10, HEAD = 112;
    private static final float TAB_BASELINE = 80, TAB_Y = 66, TAB_LINE = 90, TAB_PITCH = 433, TAB_W = 335, SORT_X = 144, SORT_Y = 228, SORT_R = 44;

    private enum Focus { TABS, SORT, GRID }

    private final Ui ui;
    private final Tiles tiles;
    private final Nav nav;
    private final Pages pages;
    private final Paint tab, note, bubble;
    private final Trail trail = Ui.trail();
    private final Spring scroll = new Spring(24);
    private Focus focus = Focus.GRID;
    private Tab shown;
    private Model model;
    private List<HomeItem> items = new ArrayList<>();

    AllSoftware(Ui ui, Tiles tiles, Nav nav, Pages pages, Tab shown) {
        this.ui = ui;
        this.tiles = tiles;
        this.nav = nav;
        this.pages = pages;
        this.shown = shown;
        tab = ui.centred(37.5f);
        note = ui.style(32);
        note.setTextAlign(Paint.Align.RIGHT);
        bubble = ui.centred(33);
    }

    @Override
    void refresh(Model m) {
        if (m == null) return;
        String key = trail.index() < items.size() ? items.get(trail.index()).key : null;
        model = m;
        items = shown.of(m);
        int i = HomeItem.indexOf(items, key);
        trail.set(i >= 0 ? i : Math.max(0, Math.min(trail.index(), items.size() - 1)));
        if (items.isEmpty() && focus == Focus.GRID) focus = Focus.TABS;
        scroll.to(target());
    }

    /** The grid moves a row at a time, keeping the cursor's row and its name clear of the foot. */
    private float target() {
        int row = trail.index() / COLUMNS, last = (items.size() - 1) / COLUMNS;
        return Math.max(0, Math.min(row - 1, last - 2)) * PITCH + (row > 1 && row == last ? 70 : 0);
    }

    @Override boolean animating() { return trail.fading() || scroll.moving(); }

    @Override
    String[][] hints() {
        HomeItem it = focus == Focus.GRID ? items.get(trail.index()) : null;
        if (it == null) return super.hints();
        return Pages.hasOptions(it) ? new String[][] {Ui.START, Ui.BACK, Ui.OPTIONS} : new String[][] {Ui.START, Ui.BACK};
    }

    @Override
    void draw(Canvas c, long now, float alpha) {
        scroll.step(now);
        c.save();
        c.clipRect(0, HEAD, Switch2View.W, Ui.FOOT_LINE);
        c.translate(0, -scroll.value);
        Ui.text(c, "By " + model.sortLabel, 1764, 166, note, ui.palette.soft, alpha);
        for (int i = 0; i < items.size(); i++) tile(c, i, now, alpha);
        if (items.isEmpty()) Ui.text(c, "There is nothing here.", Switch2View.W / 2, 560, tab, ui.palette.soft, alpha);
        if (focus == Focus.GRID) bubble(c, alpha);
        c.restore();
        ui.glyph(c, Glyph.SORT, SORT_X, SORT_Y, 42, ui.palette.text, alpha);
        if (focus == Focus.SORT) ui.ring(c, SORT_X - SORT_R, SORT_Y - SORT_R, SORT_X + SORT_R, SORT_Y + SORT_R, SORT_R, alpha);
        tabs(c, alpha);
        ui.rule(c, Ui.LINE_L, Ui.LINE_R, HEAD, alpha);
    }

    private void tile(Canvas c, int i, long now, float alpha) {
        float x = LEFT + i % COLUMNS * PITCH, y = TOP + i / COLUMNS * PITCH;
        if (y - scroll.value > Ui.FOOT_LINE || y + SIZE - scroll.value < HEAD) return;
        float on = alpha * trail.at(i, now, focus == Focus.GRID);
        if (on > 0) ui.box(c, x - OUT + 2, y - OUT + 2, x + SIZE + OUT - 2, y + SIZE + OUT - 2, RADIUS + OUT, ui.palette.gap, on);
        tiles.draw(c, items.get(i), x, y, SIZE, RADIUS, alpha);
        ui.ring(c, x - OUT, y - OUT, x + SIZE + OUT, y + SIZE + OUT, RADIUS + OUT, on);
    }

    /** The name of the software in focus, under it. */
    private void bubble(Canvas c, float alpha) {
        int i = trail.index();
        String s = Lettering.fit(items.get(i).label, bubble, 700);
        float half = bubble.measureText(s) / 2 + 32, y = TOP + i / COLUMNS * PITCH + SIZE + 24;
        float x = Math.max(LEFT + half - 20, Math.min(Ui.LINE_R - half, LEFT + i % COLUMNS * PITCH + SIZE / 2));
        ui.box(c, x - half, y, x + half, y + 68, 12, ui.palette.focused, alpha);
        Ui.text(c, s, x, y + 46, bubble, ui.palette.accent, alpha);
    }

    private void tabs(Canvas c, float alpha) {
        for (int i = 0; i < TABS.length; i++) {
            float x = Switch2View.W / 2 + (i - (TABS.length - 1) / 2f) * TAB_PITCH;
            boolean on = TABS[i] == shown;
            Ui.text(c, TABS[i].label, x, TAB_BASELINE, tab, on ? ui.palette.accent : ui.palette.text, alpha);
            if (!on) continue;
            ui.box(c, x - TAB_W / 2, TAB_LINE - 2, x + TAB_W / 2, TAB_LINE + 2, 2, ui.palette.accent, alpha);
            if (focus == Focus.TABS) ui.ring(c, x - TAB_W / 2, TAB_Y - 44, x + TAB_W / 2, TAB_Y + 36, 14, alpha);
        }
    }

    @Override
    void key(int k, boolean first) {
        if (k == KeyEvent.KEYCODE_BUTTON_L1 || k == KeyEvent.KEYCODE_PAGE_UP) turn(-1, first);
        else if (k == KeyEvent.KEYCODE_BUTTON_R1 || k == KeyEvent.KEYCODE_PAGE_DOWN) turn(1, first);
        else if (focus == Focus.TABS) tabKey(k, first);
        else if (focus == Focus.SORT) sortKey(k, first);
        else gridKey(k, first);
    }

    private void tabKey(int k, boolean first) {
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) turn(-1, first);
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) turn(1, first);
        else if (!items.isEmpty() && (k == KeyEvent.KEYCODE_DPAD_DOWN || (Keys.ok(k) && first))) to(Focus.GRID);
    }

    private void sortKey(int k, boolean first) {
        if (k == KeyEvent.KEYCODE_DPAD_RIGHT && !items.isEmpty()) to(Focus.GRID);
        else if (k == KeyEvent.KEYCODE_DPAD_UP) to(Focus.TABS);
        else if (Keys.ok(k) && first) {
            nav.sound(Nav.Sound.SELECT);
            nav.launcher().cycleSort();
        }
    }

    private void gridKey(int k, boolean first) {
        int i = trail.index(), last = items.size() - 1;
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (i % COLUMNS == 0) to(Focus.SORT);
            else move(i - 1);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (i % COLUMNS < COLUMNS - 1 && i < last) move(i + 1);
            else if (first) nav.sound(Nav.Sound.LIMIT);
        } else if (k == KeyEvent.KEYCODE_DPAD_UP) {
            if (i < COLUMNS) to(Focus.TABS);
            else move(i - COLUMNS);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (i / COLUMNS < last / COLUMNS) move(Math.min(last, i + COLUMNS));
            else if (first) nav.sound(Nav.Sound.LIMIT);
        } else if (first && Keys.ok(k)) {
            nav.sound(Nav.Sound.LAUNCH);
            nav.launch(items.get(i));
        } else if (first && Keys.options(k) && Pages.hasOptions(items.get(i))) pages.options(items.get(i));
    }

    private void move(int i) {
        trail.to(i);
        scroll.to(target());
        nav.sound(Nav.Sound.MOVE);
    }

    private void to(Focus f) {
        focus = f;
        nav.sound(Nav.Sound.MOVE);
    }

    private void turn(int by, boolean first) {
        int i = shown.ordinal() + by;
        if (i < 0 || i >= TABS.length) {
            if (first) nav.sound(Nav.Sound.LIMIT);
            return;
        }
        shown = TABS[i];
        trail.set(0);
        items = new ArrayList<>();
        refresh(model);
        scroll.set(0);
        nav.sound(Nav.Sound.MOVE);
    }
}
