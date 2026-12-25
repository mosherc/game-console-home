package com.oso.gameconsolehome.themes.switch2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.Date;
import java.util.Locale;

/** The home: the player at the top, the row of software, and the dock. Comes in piece by piece after the startup. */
final class Home {
    /** The entrance, in seconds into the startup as the reference video has it. */
    private static final float USER_IN = 6.7f, FILLED = 10.9f, FOCUSED = 11.35f, PRESS_FROM = 10.3f, PRESSED = 0.985f;
    static final float DONE = 11.7f;
    private static final float USER_X = 120, USER_Y = 114, USER_R = 41, CLOCK_R = 1846, CLOCK_BASELINE = 130;

    private enum Focus { USER, ROW, DOCK }

    private final Context context;
    private final Ui ui;
    private final Nav nav;
    private final Pages pages;
    private final Row row;
    private final Dock dock;
    private final Paint clock, half, name;
    private Focus focus = Focus.ROW;
    private Model model;

    Home(Context context, Ui ui, Logo logo, Tiles tiles, Nav nav, Pages pages) {
        this.context = context;
        this.ui = ui;
        this.nav = nav;
        this.pages = pages;
        row = new Row(ui, tiles);
        dock = new Dock(ui, logo);
        clock = ui.style(47);
        clock.setTextAlign(Paint.Align.RIGHT);
        half = ui.style(30);
        half.setTextAlign(Paint.Align.RIGHT);
        name = ui.style(37.5f);
    }

    void set(Model m) {
        model = m;
        row.set(m.row);
    }

    /** Back on the first tile: a new session. */
    void reset() {
        focus = Focus.ROW;
        row.first();
        dock.first();
    }

    boolean animating(long now) { return row.animating() || dock.animating(now); }

    // ---------------------------------------------------------------- drawing

    /** t: seconds into the startup, or negative once it's over. */
    void draw(Canvas c, long now, float t, float alpha) {
        if (model == null || alpha <= 0) return;
        boolean entering = t >= 0;
        float ready = entering ? Ui.clamp((t - FOCUSED) / 0.1f) : 1, filled = entering ? Ui.clamp((t - FILLED) / 0.12f) : 1;
        c.save();
        if (entering && t > PRESS_FROM && filled < 1) {
            // the whole screen gives a little just before the pictures land
            float s = Ui.lerp(1, PRESSED, Ui.clamp((t - PRESS_FROM) / 0.5f) * (1 - filled));
            c.scale(s, s, Switch2View.W / 2, Switch2View.H / 2);
        }
        user(c, entering ? t - USER_IN : 1, alpha, ready);
        clock(c, alpha * filled);
        row.draw(c, now, t, filled, focus == Focus.ROW && ready > 0, alpha);
        dock.draw(c, now, t, focus == Focus.DOCK, alpha);
        c.restore();
        ui.footer(c, alpha * filled, hints(ready > 0));
    }

    /** Something dropping into place with a little bounce: how far above it still is (1 at the start, 0 at rest), t seconds in. */
    static float drop(float t) {
        if (t >= 0.45f) return 0;
        return (float) (Math.exp(-11 * t) * Math.cos(13 * t));
    }

    private void user(Canvas c, float t, float alpha, float ready) {
        if (t <= 0) return;
        float a = alpha * Ui.clamp(t / 0.1f), y = USER_Y - 36 * drop(t), on = focus == Focus.USER ? ready : 0;
        ui.dot(c, USER_X, y, USER_R + 4, ui.palette.tileEdge, a);
        ui.portrait(c, Gamer.picture(), USER_X, y, USER_R, a);
        if (on <= 0) return;
        float r = USER_R + 13;
        ui.ring(c, USER_X - r, y - r, USER_X + r, y + r, r, a * on);
        Ui.text(c, Gamer.tag() + "'s Page", USER_X + 74, USER_Y + 13, name, ui.palette.accent, a * on);
    }

    private void clock(Canvas c, float alpha) {
        Date now = new Date();
        float x = CLOCK_R;
        if (!DateFormat.is24HourFormat(context)) {
            String s = DateFormat.format("a", now).toString().toUpperCase(Locale.getDefault());
            Ui.text(c, s, x, CLOCK_BASELINE, half, ui.palette.text, alpha);
            x -= half.measureText(s) + 5;
        }
        Ui.text(c, DateFormat.format(x < CLOCK_R ? "h:mm" : "H:mm", now).toString(), x, CLOCK_BASELINE, clock, ui.palette.text, alpha);
    }

    private String[][] hints(boolean ready) {
        if (!ready || focus != Focus.ROW || row.onMore()) return new String[][] {Ui.OK};
        return row.item() != null && Pages.hasOptions(row.item()) ? new String[][] {Ui.START, Ui.OPTIONS} : new String[][] {Ui.START};
    }

    // ---------------------------------------------------------------- keys

    boolean key(KeyEvent e) {
        if (model == null) return false;
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode();
        boolean first = e.getRepeatCount() == 0;
        if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) along(k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1, first);
        else if (k == KeyEvent.KEYCODE_DPAD_UP) to(focus == Focus.DOCK ? Focus.ROW : Focus.USER, first);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN) to(focus == Focus.USER ? Focus.ROW : Focus.DOCK, first);
        else if (Keys.ok(k)) {
            if (first) choose();
        } else if (Keys.back(k)) {
            if (first && focus != Focus.ROW) {
                focus = Focus.ROW;
                nav.sound(Nav.Sound.BACK);
            }
        } else if (Keys.options(k)) {
            if (first && focus == Focus.ROW && row.item() != null && Pages.hasOptions(row.item())) pages.options(row.item());
        } else return false;
        return true;
    }

    private void along(int by, boolean first) {
        boolean moved = focus == Focus.ROW ? row.move(by) : focus == Focus.DOCK && dock.move(by);
        if (moved) nav.sound(Nav.Sound.MOVE);
        else if (first) nav.sound(Nav.Sound.LIMIT);
    }

    private void to(Focus f, boolean first) {
        if (f == focus) {
            if (first) nav.sound(Nav.Sound.LIMIT);
            return;
        }
        focus = f;
        nav.sound(Nav.Sound.MOVE);
    }

    private void choose() {
        if (focus == Focus.USER) {
            nav.sound(Nav.Sound.USER);
            nav.open(pages.user(0));
        } else if (focus == Focus.DOCK) {
            dock.pressed(SystemClock.uptimeMillis());
            pages.choose(dock.item());
        } else if (row.onMore()) {
            nav.sound(Nav.Sound.SELECT);
            nav.open(pages.software(AllSoftware.Tab.ALL));
        } else if (row.item() != null) {
            nav.sound(Nav.Sound.LAUNCH);
            nav.launch(row.item());
        }
    }
}
