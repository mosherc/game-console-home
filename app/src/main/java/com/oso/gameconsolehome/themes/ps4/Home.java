package com.oso.gameconsolehome.themes.ps4;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.Tween;

import java.util.Date;

/**
 * The PS4's home: the row of tiles with the selected one's name beside it and its content below, the function area
 * above. Plays its own entrance after the welcome screen.
 */
final class Home {
    /** The entrance, in seconds from the PS button (the console's own pace, without its choice of user). */
    private static final float ICONS_IN = 0.68f, TILES_IN = 0.80f, FADE = 0.15f, LOADED_FROM = 1.2f, LOADED_EACH = 0.13f;
    private static final float ZOOM_FROM = 1.88f, ZOOM = 0.3f, GROW_FROM = 2.55f, GROW = 0.25f, NAME_FROM = 2.7f;
    /** When its chord sounds, and when it's over: the sign-in notice has gone. */
    static final float SOUND = 1.4f, ENTRANCE = 4;
    /** The welcome music leaves as the icons come in; the home's own starts this long after the chord on the console. */
    static final float HUSH = ICONS_IN, MUSIC = SOUND + 6.01f;

    private static final float CLOCK_RIGHT = 1822, CLOCK_BASELINE = 114, NAME_X = 640, NAME_BASELINE = 597, NAME_W = 1180;
    /** The old name stays as the row starts to move; the new one comes up into place once it's nearly there (ms). */
    private static final long NAME_LEAVES = 100, NAME_WAIT = 130, NAME_FADE = 110;
    private static final float NAME_RISE = 20;
    /** Opening the function area: away gently, then quick, then settling. */
    private static final Interpolator SWING = new PathInterpolator(0.45f, 0, 0.15f, 1);
    private static final long SWING_MS = 340;
    /** The feed's focused card stays this far from the top. */
    private static final float FEED_TOP = 150;
    /** The button hints show once nothing has been pressed for a while (ms). */
    private static final long HINT_WAIT = 2500, HINT_FADE = 400;

    private enum Focus { ROW, FUNCTIONS, FEED }

    private final Context context;
    private final Ps4Ui ui;
    private final Nav nav;
    private final Pages pages;
    private final TileRow row;
    private final FunctionArea functions;
    private final Feed feed;
    private final OptionsMenu menu;
    private final TileRow.Pose pose = new TileRow.Pose();
    private final Tween open = new Tween();
    private final Spring scroll = new Spring(16);
    private final Paint clock, name;
    private Ps4Model model;
    private Focus focus = Focus.ROW;
    private int selected;
    private String selectedKey, lastName = "";
    private long movedAt, pressedAt;

    Home(Context context, Ps4Ui ui, Tiles tiles, Nav nav, Pages pages, OptionsMenu menu) {
        this.context = context;
        this.ui = ui;
        this.nav = nav;
        this.pages = pages;
        this.menu = menu;
        row = new TileRow(ui, tiles);
        functions = new FunctionArea(ui, nav.watchNext());
        feed = new Feed(ui, tiles, nav);
        clock = Lettering.style(ui.type.light, 36, Ps4Ui.TEXT);
        clock.setTextAlign(Paint.Align.RIGHT);
        name = Lettering.style(ui.type.light, 62, Ps4Ui.TEXT);
    }

    /** New contents (start, or the apps changed): the same tile stays selected where it can. */
    void set(Ps4Model m) {
        model = m;
        int i = HomeItem.indexOf(m.row, selectedKey);
        selected = i >= 0 ? i : Math.min(selected, m.row.size() - 1);
        selectedKey = item().key;
        row.set(m.row, selected);
        feed.show(item(), m);
        if (focus == Focus.FEED) toRow();
    }

    /** Back on the first tile, closed up: a new session. */
    void reset() {
        selected = 0;
        selectedKey = item().key;
        row.set(model.row, 0);
        feed.show(item(), model);
        toRow();
        open.set(0);
        scroll.set(0);
        pressedAt = SystemClock.uptimeMillis();
    }

    private void toRow() {
        focus = Focus.ROW;
        open.to(0, SWING_MS, SWING);
        scroll.to(0);
    }

    private HomeItem item() { return model.row.get(selected); }

    boolean animating(long now) {
        long idle = now - pressedAt;
        return row.animating() || feed.animating() || open.value != open.to || scroll.moving() || now < movedAt + NAME_WAIT + NAME_FADE
                || (focus == Focus.FUNCTIONS && functions.animating(now)) || (idle > HINT_WAIT && idle < HINT_WAIT + HINT_FADE);
    }

    // ---------------------------------------------------------------- drawing

    /** Draws the home; entered is how long ago the entrance began, or negative once it's over. */
    void draw(Canvas c, long now, float entered, float alpha) {
        if (model == null || alpha <= 0) return;
        open.step(now);
        scroll.step(now);
        boolean entering = entered >= 0;
        float zoom = entering ? Ps4Ui.phase(entered, ZOOM_FROM, ZOOM) : 1, named = entering ? Ps4Ui.phase(entered, NAME_FROM, 0.2f) : 1;
        // behind the options menu everything dims but the tile it's for
        float others = Ps4Ui.lerp(1, Ps4Ui.DIMMED, menu.shown()), a = alpha * others;
        pose.zoom = zoom;
        pose.grown = entering ? Ps4Ui.phase(entered, GROW_FROM, GROW) : 1;
        pose.loaded = entering ? Math.max(0, (int) Math.floor((entered - LOADED_FROM) / LOADED_EACH) + 1) : Integer.MAX_VALUE;
        if (zoom >= 1 && entered > GROW_FROM) pose.loaded = Integer.MAX_VALUE;
        pose.alpha = alpha * (entering ? Ps4Ui.phase(entered, TILES_IN, FADE) : 1);
        pose.others = others;
        pose.sunk = open.value;

        c.save();
        c.translate(0, -scroll.value);
        functions.draw(c, now, open.value, zoom, a * (entering ? Ps4Ui.phase(entered, ICONS_IN, FADE) : 1));
        clock(c, a * zoom);
        float below = Ps4Ui.clamp(1 - open.value * 3);
        feed.draw(c, now, scroll.value, focus == Focus.FEED, a * named * below * settled(now));
        row.draw(c, now, pose, focus == Focus.ROW && menu.shown() == 0);
        name(c, now, a * named * Ps4Ui.clamp(1 - open.value * 1.6f));
        c.restore();
        if (!entering && focus == Focus.ROW) hints(c, a * Ps4Ui.clamp((now - pressedAt - HINT_WAIT) / (float) HINT_FADE));
    }

    void clock(Canvas c, float alpha) {
        Lettering.text(c, DateFormat.getTimeFormat(context).format(new Date()), CLOCK_RIGHT, CLOCK_BASELINE, clock, alpha);
    }

    /** How far what belongs to the selected tile has come in since the last move. */
    private float settled(long now) { return Ps4Ui.clamp((now - movedAt - NAME_WAIT) / (float) NAME_FADE); }

    private void name(Canvas c, long now, float alpha) {
        if (now < movedAt + NAME_LEAVES) {
            Lettering.text(c, lastName, NAME_X, NAME_BASELINE, name, alpha);
            return;
        }
        float in = settled(now);
        // it sinks with the tile as the function area opens
        float y = NAME_BASELINE + NAME_RISE * (1 - in) + (1100 - NAME_BASELINE) * open.value;
        Lettering.text(c, Lettering.fit(item().label, name, NAME_W), NAME_X, y, name, alpha * in);
    }

    private void hints(Canvas c, float alpha) {
        if (alpha <= 0 || !feed.isBlank()) return;
        ui.hairline(c, 0, Ps4View.W, Ps4Ui.FOOT_LINE, alpha);
        float x = 110;
        if (OptionsMenu.has(item())) x = ui.keyHint(c, x, "OPTIONS", "Options Menu", alpha);
        if (selected > 0) x = ui.keyHint(c, x, "L1", "To the Left End", alpha);
        if (selected < model.row.size() - 1) ui.keyHint(c, x, "R1", "To the Right End", alpha);
    }

    // ---------------------------------------------------------------- keys

    boolean key(KeyEvent e) {
        if (model == null) return false;
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        long now = SystemClock.uptimeMillis();
        pressedAt = now;
        int k = e.getKeyCode();
        boolean first = e.getRepeatCount() == 0;
        switch (focus) {
            case FUNCTIONS: return functionKey(k, first, now);
            case FEED:
                if (Keys.back(k) || !feed.key(k, first)) {
                    toRow();
                    nav.sound(Keys.back(k) ? Nav.Sound.BACK : Nav.Sound.MOVE);
                } else scroll.to(Feed.TOP + feed.index() * Feed.PITCH - FEED_TOP);
                return true;
            default: return rowKey(k, first, now);
        }
    }

    private boolean rowKey(int k, boolean first, long now) {
        int last = model.row.size() - 1;
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (selected > 0) select(selected - 1, now);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (selected < last) select(selected + 1, now);
        } else if (k == KeyEvent.KEYCODE_BUTTON_L1 || k == KeyEvent.KEYCODE_PAGE_UP) {
            if (selected > 0) select(0, now);
        } else if (k == KeyEvent.KEYCODE_BUTTON_R1 || k == KeyEvent.KEYCODE_PAGE_DOWN) {
            if (selected < last) select(last, now);
        } else if (k == KeyEvent.KEYCODE_DPAD_UP) {
            focus = Focus.FUNCTIONS;
            functions.focus(0, now);
            open.to(1, SWING_MS, SWING);
            nav.sound(Nav.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            enterFeed(Nav.Sound.MOVE);
        } else if (Keys.ok(k)) {
            if (first) choose();
        } else if (Keys.options(k)) {
            HomeItem it = item();
            if (first && OptionsMenu.has(it)) menu.openFor(it);
        } else {
            return Keys.back(k);
        }
        return true;
    }

    private boolean functionKey(int k, boolean first, long now) {
        if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (functions.move(k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1, now)) nav.sound(Nav.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN || Keys.back(k)) {
            toRow();
            nav.sound(Keys.back(k) ? Nav.Sound.BACK : Nav.Sound.MOVE);
        } else if (Keys.ok(k)) {
            if (first) {
                nav.sound(Nav.Sound.SELECT);
                nav.open(pages.of(functions.item()));
            }
        } else {
            return k == KeyEvent.KEYCODE_DPAD_UP;
        }
        return true;
    }

    private void select(int i, long now) {
        // held down, the name that was last readable stays until the row rests
        if (now >= movedAt + NAME_LEAVES) lastName = Lettering.fit(item().label, name, NAME_W);
        selected = i;
        selectedKey = item().key;
        movedAt = now;
        row.select(i);
        feed.show(item(), model);
        nav.sound(Nav.Sound.MOVE);
    }

    private void enterFeed(Nav.Sound sound) {
        if (feed.isEmpty()) return;
        focus = Focus.FEED;
        feed.enter();
        scroll.to(Feed.TOP - FEED_TOP);
        nav.sound(sound);
    }

    private void choose() {
        HomeItem it = item();
        if (it.kind == HomeItem.Kind.HUB) {
            enterFeed(Nav.Sound.SELECT);
            return;
        }
        nav.sound(Nav.Sound.SELECT);
        if (it.opens()) nav.launch(it);
        else nav.open(pages.library());
    }
}
