package com.oso.gameconsolehome.themes.wii;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PointF;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.IntroTime;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The Wii's screen: the health notice, then the menu with the Message Board under it, a channel's banner grown out of
 * its tile, and the black pages. Drawn in a 1920 x 1080 layout (where every measurement was taken) and scaled to the
 * view.
 */
final class WiiView extends View {
    /** How far the menu lifts to show the Message Board. */
    private static final float LIFT = 905;
    /** The menu goes dark, and then the pages' stripes, heads and feet come in. */
    private static final long PAGES_MS = 600, PAGE_MS = 233;
    private static final float DARK = 0.55f;
    /** The clock's colon goes on and off with each half second, and nothing else moves by itself. */
    private static final long COLON_MS = 500;
    private static final Interpolator LINEAR = new LinearInterpolator();

    private enum Place { MENU, BANNER, BOARD, PAGES }

    private final Runnable introDone;
    private final Nav nav;
    private final Ui ui;
    private final Bar bar;
    private final Home home;
    private final Board board;
    private final Banner banner;
    private final Dialog dialog;
    private final HomeMenu homeMenu;
    private final Pointer pointer;
    private final Boot boot;
    /** Decodes art off the main thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    /** How far a banner has opened, the board has been uncovered and the pages have come up, each 0 to 1 in time. */
    private final Tween zoom = new Tween(), lift = new Tween(), pages = new Tween();
    /** The pages open, the one showing first, and the one it took over from as change runs 0 to 1. */
    private final Deque<Page> open = new ArrayDeque<>();
    private Page leaving;
    private final Tween change = new Tween();
    private final Tween[] moves = {zoom, lift, pages, change};
    private final RectF tile = new RectF(), frame = new RectF();
    private final PointF spot = new PointF();
    private Place place = Place.MENU;
    private Model model;
    private long bootAt = -1, pressedAt = -1;

    /** Black over everything: launching, coming back from an app, the screen saver. */
    final Tween curtain = new Tween();

    WiiView(Context c, Nav nav, Runnable introDone) {
        super(c);
        this.nav = nav;
        this.introDone = introDone;
        ui = new Ui(c.getAssets());
        Channels channels = new Channels(ui, c.getAssets(), worker, this::invalidate);
        bar = new Bar(ui);
        home = new Home(c, ui, channels, bar, nav);
        board = new Board(c, ui, nav);
        banner = new Banner(ui, channels, nav);
        dialog = new Dialog(ui, nav);
        homeMenu = new HomeMenu(ui, nav, this::toMenu);
        pointer = new Pointer(ui);
        boot = new Boot(ui);
        change.set(1);
        setFocusable(true);
    }

    /** Which way a key turns the page, as + and - do: -1, 1, or 0 for any other key. */
    static int pageKey(int k) {
        if (k == KeyEvent.KEYCODE_PAGE_DOWN || k == KeyEvent.KEYCODE_CHANNEL_UP || k == KeyEvent.KEYCODE_BUTTON_R1) return 1;
        return k == KeyEvent.KEYCODE_PAGE_UP || k == KeyEvent.KEYCODE_CHANNEL_DOWN || k == KeyEvent.KEYCODE_BUTTON_L1 ? -1 : 0;
    }

    void setModel(Model m) {
        model = m;
        home.set(m.channels);
        banner.set(m.channels);
        board.set(m);
        for (Page p : open) p.refresh(m);
        // the channel that was open has gone
        if (place == Place.BANNER && banner.index() < 0) toMenu();
        invalidate();
    }

    void ask(Dialog.Question q) {
        dialog.ask(q);
        invalidate();
    }

    void release() { worker.shutdownNow(); }

    // ---------------------------------------------------------------- getting about

    void openChannel(int index) {
        banner.show(index);
        go(Place.BANNER, zoom, Frames.ZOOM.ms);
        nav.sound(Nav.Sound.OPEN);
    }

    void openBoard() {
        board.open();
        go(Place.BOARD, lift, Frames.LID.ms);
        nav.sound(Nav.Sound.PAGE);
    }

    void openPage(Page p) {
        p.refresh(model);
        if (open.isEmpty()) go(Place.PAGES, pages, PAGES_MS);
        else change(open.peek());
        open.push(p);
    }

    private void go(Place to, Tween by, long ms) {
        place = to;
        by.to(1, ms, LINEAR);
        invalidate();
    }

    private void change(Page from) {
        leaving = from;
        change.set(0);
        change.to(1, PAGE_MS, LINEAR);
    }

    void back() {
        if (place == Place.BANNER) {
            home.settle(banner.index());
            nav.sound(Nav.Sound.CLOSE);
            zoom.to(0, Frames.ZOOM.ms, LINEAR);
        } else if (place == Place.BOARD) {
            nav.sound(Nav.Sound.PAGE);
            lift.to(0, Frames.LID.ms, LINEAR);
        } else if (place == Place.PAGES) {
            nav.sound(Nav.Sound.BACK);
            Page from = open.pop();
            if (!open.isEmpty()) {
                change(from);
                open.peek().refresh(model);
                return;
            }
            change.set(1);
            leaving = from;
            pages.to(0, PAGES_MS, LINEAR);
        }
        place = Place.MENU;
        home.rest();
    }

    /** The HOME Menu's way out: back to the Wii Menu from wherever this is. */
    private void toMenu() {
        while (open.size() > 1) open.pop();
        if (place != Place.MENU) back();
    }

    /** Straight to the menu as it starts, whatever was open. */
    private void reset() {
        dialog.close();
        homeMenu.hide();
        open.clear();
        leaving = null;
        place = Place.MENU;
        for (Tween move : moves) move.set(0);
        change.set(1);
        pointer.hide();
        home.start();
    }

    /** One place is still turning into another. */
    private boolean moving() {
        for (Tween move : moves) if (move.value != move.to) return true;
        return false;
    }

    // ---------------------------------------------------------------- the start

    void playIntro() {
        reset();
        bootAt = SystemClock.uptimeMillis();
        pressedAt = -1;
        invalidate();
    }

    /** Straight to the menu. */
    void skipIntro() {
        if (bootAt < 0) return;
        bootAt = -1;
        home.start();
        introDone.run();
        invalidate();
    }

    /** On the health notice until a press. */
    boolean waiting() { return bootAt >= 0 && pressedAt < 0 && bootTime(SystemClock.uptimeMillis()) >= Boot.WAITS; }

    /** Seconds into the start, which stops at the notice until the press. A held snapshot may go past it. */
    private float bootTime(long now) {
        return IntroTime.at(pressedAt < 0 ? Math.min(Boot.WAITS, (now - bootAt) / 1000f) : Boot.WAITS + (now - pressedAt) / 1000f);
    }

    private void press() {
        if (pressedAt >= 0) return;
        pressedAt = SystemClock.uptimeMillis();
        nav.sound(Nav.Sound.SELECT);
        invalidate();
    }

    // ---------------------------------------------------------------- keys

    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        if (bootAt >= 0) {
            if (Keys.pressed(e)) press();
            return true;
        }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        boolean first = e.getRepeatCount() == 0;
        if (moving()) return true;
        if (Keys.guide(k)) {
            if (first && !dialog.isOpen()) homeMenu.toggle();
        } else if (k == KeyEvent.KEYCODE_SETTINGS) {
            if (first && place == Place.MENU && !covered()) nav.openPage(Lists.settings(ui, nav));
        } else screen().key(k, first);
        point();
        invalidate();
        return true;
    }

    private boolean covered() { return dialog.isOpen() || homeMenu.isOpen(); }

    private Screen screen() {
        if (dialog.isOpen()) return dialog;
        if (homeMenu.isOpen()) return homeMenu;
        switch (place) {
            case BANNER: return banner;
            case BOARD: return board;
            case PAGES: return open.peek();
            default: return home;
        }
    }

    private void point() {
        screen().point(spot);
        pointer.to(spot, SystemClock.uptimeMillis());
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        boolean booting = bootAt >= 0;
        for (Tween move : moves) move.step(now);
        c.save();
        c.scale(getWidth() / Ui.W, getHeight() / Ui.H);
        float t = booting ? bootTime(now) : 0;
        if (booting) boot.draw(c, t, (now - bootAt) / 1000f - Boot.WAITS);
        else {
            if (pages.value < DARK) console(c, now);
            if (pages.value > 0) pages(c, now);
            dialog(c, now);
        }
        boolean curtainMoving = curtain.step(now);
        ui.box(c, 0, 0, Ui.W, Ui.H, 0, Ui.BLACK, curtain.value);
        c.restore();
        if (booting && t >= Boot.WAITS + Boot.LEAVES && !IntroTime.held()) skipIntro();
        // nothing shows through a closed curtain, so there's nothing to keep moving
        if (curtain.value >= 1 && !curtainMoving) return;
        if (booting || curtainMoving || moving() || animating(now)) postInvalidateOnAnimation();
        else postInvalidateDelayed(COLON_MS - System.currentTimeMillis() % COLON_MS);
    }

    private boolean animating(long now) {
        if (dialog.animating() || homeMenu.animating() || pointer.animating(now)) return true;
        switch (place) {
            case BANNER: return banner.animating(now);
            case BOARD: return board.animating(now);
            case PAGES: return open.peek().animating(now);
            default: return home.animating(now);
        }
    }

    private void dialog(Canvas c, long now) {
        homeMenu.draw(c, now);
        dialog.draw(c, now);
        pointer.draw(c, now);
    }

    /** The menu or the board, or the menu running under a banner as it grows. */
    private void console(Canvas c, long now) {
        if (zoom.value >= 1) {
            c.drawColor(Ui.BLACK);
            banner.draw(c, now, 1);
        } else {
            float p = Frames.ZOOM.at(zoom.value);
            c.save();
            if (zoom.value > 0) {
                home.tile(Math.max(0, banner.index()), tile);
                frame.set(Ui.lerp(tile.left, Banner.BOUNDS.left, p), Ui.lerp(tile.top, Banner.BOUNDS.top, p),
                        Ui.lerp(tile.right, Banner.BOUNDS.right, p), Ui.lerp(tile.bottom, Banner.BOUNDS.bottom, p));
                onto(c, tile, frame);
            }
            menu(c, now);
            c.restore();
            if (zoom.value > 0) {
                ui.box(c, 0, 0, Ui.W, Ui.H, 0, Ui.BLACK, 1 - Frames.DIM.at(zoom.value));
                c.save();
                onto(c, Banner.BOUNDS, frame);
                banner.draw(c, now, Ui.clamp((zoom.value * 24 - 6) / 7));
                c.restore();
            }
        }
        ui.box(c, 0, 0, Ui.W, Ui.H, 0, Ui.BLACK, pages.value / DARK);
    }

    /** Draws from here on as if this part of the layout were in that part of the screen. */
    private static void onto(Canvas c, RectF from, RectF to) {
        c.translate(to.left, to.top);
        c.scale(to.width() / from.width(), to.height() / from.height());
        c.translate(-from.left, -from.top);
    }

    private void menu(Canvas c, long now) {
        bar.background(c);
        float raised = Frames.LID.at(lift.value);
        if (raised > 0) board.draw(c, now, Ui.clamp(raised * 2 - 1));
        if (raised < 1) home.draw(c, now, LIFT * raised);
        bar.draw(c, now, lift.value, home, board, board.unread());
        if (lift.value <= 0) home.front(c, now, 1 - Ui.clamp(zoom.value * 8));
        board.letter(c, now);
    }

    private void pages(Canvas c, long now) {
        float in = Ui.smooth(Ui.clamp((pages.value - DARK) / (1 - DARK)));
        if (in <= 0) return;
        Page top = open.isEmpty() ? leaving : open.peek();
        if (change.value < 1 && leaving != top) leaving.draw(c, now, in, 1);
        top.draw(c, now, in, change.value);
    }
}
