package com.oso.gameconsolehome.themes.switch2;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.IntroTime;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The Switch 2's screen: the startup, then the home with its pages and sheets over it. Drawn in a 1920 x 1080 layout
 * (where every measurement was taken) and scaled to the view.
 */
final class Switch2View extends View {
    static final float W = 1920, H = 1080;
    /** The focus ring turns slowly enough for half the rate when nothing else moves, which spares the TV. */
    private static final long RING_FRAME_MS = 33;
    /** One page fades out, then the next fades in. */
    private static final long CHANGE_MS = 230;
    private static final float OUT = 0.4f;

    private final Runnable introDone;
    private final Nav nav;
    private final Ui ui;
    private final Boot boot;
    private final Home home;
    private final Pages pages;
    private final Sheet sheet;
    private final Toast toast;
    /** Decodes art off the main thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    /** The pages open, the one showing first; then the one leaving (null for the home) as `change` runs 0 to 1. */
    private final Deque<Page> open = new ArrayDeque<>();
    private Page leaving;
    private final Tween change = new Tween();
    private Model model;
    private long bootAt = -1;

    /** Black over everything: launching, coming back from an app, the screen saver. */
    final Tween curtain = new Tween();

    Switch2View(Context c, Nav nav, Runnable introDone) {
        super(c);
        this.nav = nav;
        this.introDone = introDone;
        ui = new Ui(c.getAssets());
        Logo logo = new Logo();
        Tiles tiles = new Tiles(ui, c.getAssets(), worker, this::invalidate);
        pages = new Pages(ui, tiles, nav, () -> model);
        home = new Home(c, ui, logo, tiles, nav, pages);
        boot = new Boot(c.getAssets(), ui, logo);
        sheet = new Sheet(ui, nav);
        toast = new Toast(ui);
        change.set(1);
        setFocusable(true);
    }

    void setModel(Model m) {
        model = m;
        home.set(m);
        for (Page p : open) p.refresh(m);
        invalidate();
    }

    void wear(Palette p) {
        ui.palette = p;
        invalidate();
    }

    void say(String text) {
        toast.say(text, SystemClock.uptimeMillis());
        invalidate();
    }

    void ask(Sheet.Question q) {
        sheet.ask(q);
        invalidate();
    }

    void release() { worker.shutdownNow(); }

    // ---------------------------------------------------------------- pages

    void open(Page p) {
        p.refresh(model);
        turn(open.peek());
        open.push(p);
    }

    void back() {
        if (open.isEmpty()) return;
        turn(open.pop());
        if (!open.isEmpty()) open.peek().refresh(model);
    }

    private void turn(Page from) {
        leaving = from;
        change.set(0);
        change.to(1, CHANGE_MS, new LinearInterpolator());
        invalidate();
    }

    /** Straight to the home as it starts, whatever was open. */
    void goHome() {
        sheet.close();
        open.clear();
        leaving = null;
        change.set(1);
        if (model != null) home.reset();
        invalidate();
    }

    /** The HOME Button: back from wherever this is. */
    private void homeButton() {
        if (open.isEmpty() && !sheet.isOpen()) return;
        nav.sound(Nav.Sound.HOME);
        if (sheet.isOpen()) sheet.close();
        if (open.isEmpty()) return;
        turn(open.peek());
        open.clear();
    }

    // ---------------------------------------------------------------- the startup

    void playIntro() {
        goHome();
        bootAt = SystemClock.uptimeMillis();
        invalidate();
    }

    /** Straight to the home, as it rests. */
    void skipIntro() {
        if (bootAt < 0) return;
        bootAt = -1;
        introDone.run();
        invalidate();
    }

    // ---------------------------------------------------------------- keys

    boolean key(KeyEvent e) {
        if (bootAt >= 0) {
            if (Keys.pressed(e)) skipIntro();
            return true;
        }
        int k = e.getKeyCode();
        boolean used = true;
        if (Keys.guide(k)) {
            if (Keys.pressed(e)) homeButton();
        } else if (sheet.isOpen()) sheet.key(e);
        else if (!open.isEmpty()) pageKey(open.peek(), k, e);
        else if (k == KeyEvent.KEYCODE_SETTINGS) {
            if (Keys.pressed(e)) pages.choose(Dock.Item.SETTINGS);
        } else used = home.key(e);
        invalidate();
        return used;
    }

    private void pageKey(Page p, int k, KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return;
        boolean first = e.getRepeatCount() == 0;
        if (!Keys.back(k)) p.key(k, first);
        else if (first) {
            nav.sound(Nav.Sound.BACK);
            if (!p.back()) back();
        }
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        ui.tick(now);
        boolean booting = bootAt >= 0;
        float t = booting ? IntroTime.at((now - bootAt) / 1000f) : -1;
        c.drawColor(ui.palette.background);
        c.save();
        c.scale(getWidth() / W, getHeight() / H);
        change.step(now);
        screens(c, now, t);
        if (booting) boot.draw(c, t);
        sheet.draw(c, now);
        toast.draw(c, now);
        boolean curtainMoving = curtain.step(now);
        ui.box(c, 0, 0, W, H, 0, 0xff000000, curtain.value);
        c.restore();
        if (booting && t >= Home.DONE && !IntroTime.held()) skipIntro();
        // nothing shows through a closed curtain, so there's nothing to keep moving
        if (curtain.value >= 1 && !curtainMoving) return;
        if (booting || curtainMoving || change.value < 1 || toast.showing() || sheet.animating() || home.animating(now)
                || (!open.isEmpty() && open.peek().animating())) postInvalidateOnAnimation();
        else postInvalidateDelayed(RING_FRAME_MS);
    }

    private void screens(Canvas c, long now, float t) {
        float p = change.value;
        if (p < OUT) screen(c, now, leaving, t, 1 - p / OUT);
        else screen(c, now, open.peek(), t, (p - OUT) / (1 - OUT));
    }

    private void screen(Canvas c, long now, Page page, float t, float alpha) {
        if (page == null) {
            home.draw(c, now, t, alpha);
            return;
        }
        ui.box(c, 0, 0, W, H, 0, ui.palette.page, alpha);
        page.draw(c, now, alpha);
        ui.rule(c, Ui.LINE_L, Ui.LINE_R, Ui.FOOT_LINE, alpha);
        ui.footer(c, alpha, page.hints());
    }
}
