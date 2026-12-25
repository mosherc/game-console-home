package com.oso.gameconsolehome.themes.ps4;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.IntroTime;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The PS4's screen: the drifting blue behind everything, the boot, then the home with its pages and menus over it.
 * Drawn in a 1920 x 1080 layout (where every measurement was taken) and scaled to the view.
 */
final class Ps4View extends View {
    static final float W = 1920, H = 1080;
    /** The background alone is smooth enough at half the rate, which spares the TV. */
    private static final long DRIFT_FRAME_MS = 33;
    /** One page giving way to another: the one going in is seen from nearer, the one it covers sinks away. */
    private static final long CHANGE_MS = 300;
    private static final float NEARER = 1.13f, FARTHER = 0.6f;

    interface Listener {
        /** The welcome screen's music is due, or was due lateMs ago when a key has hurried the boot past it. */
        void welcome(int lateMs);

        /** The PS button, on the welcome screen. */
        void pressed();

        /** The welcome screen has gone, and its music goes with it. */
        void leftWelcome();

        /** The home's tiles are coming in. */
        void entering();

        /** The home is up. */
        void introDone();
    }

    private final Listener listener;
    private final Nav nav;
    private final Waves waves = new Waves();
    private final Ps4Ui ui;
    private final Boot boot;
    private final Home home;
    private final Pages pages;
    private final OptionsMenu menu;
    private final QuickMenu quick;
    private final Toast toast;
    private final Rest rest;
    private final Paint title, shade = new Paint();
    /** Decodes art off the main thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    /** The pages open, the one showing first; then the one leaving (null for the home) as `change` runs 0 to 1. */
    private final Deque<Page> open = new ArrayDeque<>();
    private Page leaving;
    private boolean deeper;
    private final Tween change = new Tween();
    private Ps4Model model;
    private final long shownAt = SystemClock.uptimeMillis();
    /** When the boot began, and when the PS button was pressed on the welcome screen; -1 when not. */
    private long bootAt = -1, pressedAt = -1;
    private boolean welcomed, hushed, entered;

    /** Black over everything: launching, coming back from an app, the screen saver. */
    final Tween curtain = new Tween();

    Ps4View(Context c, Listener listener, Nav nav) {
        super(c);
        this.listener = listener;
        this.nav = nav;
        ui = new Ps4Ui(new SstType(c.getAssets()));
        Tiles tiles = new Tiles(ui, c.getAssets(), worker, this::invalidate);
        menu = new OptionsMenu(ui, nav);
        pages = new Pages(ui, tiles, nav, menu);
        home = new Home(c, ui, tiles, nav, pages, menu);
        quick = new QuickMenu(ui, nav, pages);
        boot = new Boot(c, ui);
        toast = new Toast(ui);
        rest = new Rest(ui);
        title = Lettering.style(ui.type.light, 60, Ps4Ui.TEXT);
        change.set(1);
        setFocusable(true);
    }

    void setModel(Ps4Model m) {
        model = m;
        home.set(m);
        for (Page p : open) p.refresh(m);
        invalidate();
    }

    void say(String text) {
        toast.say(text, SystemClock.uptimeMillis());
        invalidate();
    }

    void release() { worker.shutdownNow(); }

    // ---------------------------------------------------------------- pages

    void open(Page p) {
        p.refresh(model);
        turn(open.peek(), true);
        open.push(p);
    }

    void back() {
        if (open.isEmpty()) return;
        turn(open.pop(), false);
        if (!open.isEmpty()) open.peek().refresh(model);
    }

    private void turn(Page from, boolean deeper) {
        leaving = from;
        this.deeper = deeper;
        change.set(0);
        change.to(1, CHANGE_MS, new LinearInterpolator());
        invalidate();
    }

    /** Straight to the home as it starts, whatever was open. */
    void goHome() {
        menu.close(false);
        quick.close(false);
        open.clear();
        leaving = null;
        change.set(1);
        if (model != null) home.reset();
        invalidate();
    }

    void rest(Runnable done) {
        goHome();
        rest.start(SystemClock.uptimeMillis(), done);
    }

    // ---------------------------------------------------------------- the boot

    void playIntro() {
        goHome();
        bootAt = SystemClock.uptimeMillis();
        pressedAt = -1;
        welcomed = hushed = entered = false;
        invalidate();
    }

    /** Straight to the home, as it rests. */
    void skipIntro() {
        if (bootAt < 0) return;
        bootAt = pressedAt = -1;
        listener.introDone();
        invalidate();
    }

    /** The welcome screen is up, waiting for the PS button. */
    boolean waiting() { return bootAt >= 0 && pressedAt < 0 && bootTime(SystemClock.uptimeMillis()) >= Boot.WAITS; }

    /** Seconds into the boot, which stops at the welcome screen until the press. A held snapshot may go past it. */
    private float bootTime(long now) { return IntroTime.at(Math.min(Boot.WAITS, (now - bootAt) / 1000f)); }

    /** Seconds since the press, or negative before it. A snapshot held past the welcome screen counts on from it. */
    private float enteredTime(long now) {
        if (bootAt < 0) return -1;
        float over = bootTime(now) - Boot.WAITS;
        return over > 0 ? over : pressedAt < 0 ? -1 : (now - pressedAt) / 1000f;
    }

    private void bootKey(KeyEvent e) {
        if (!Keys.pressed(e) || pressedAt >= 0) return;
        long now = SystemClock.uptimeMillis();
        if (bootTime(now) < Boot.WELCOME) {
            // any key hurries the console along to its welcome
            bootAt = now - Math.round(Boot.WELCOME * 1000);
        } else if (Keys.ok(e.getKeyCode()) || Keys.guide(e.getKeyCode()) || Keys.back(e.getKeyCode())) {
            pressedAt = now;
            listener.pressed();
        }
    }

    // ---------------------------------------------------------------- keys

    boolean key(KeyEvent e) {
        if (bootAt >= 0) {
            bootKey(e);
            invalidate();
            return true;
        }
        if (rest.active()) return true;
        int k = e.getKeyCode();
        boolean used = true;
        if (Keys.guide(k)) {
            if (Keys.pressed(e) && model != null) {
                if (quick.isOpen()) quick.close(true);
                else {
                    menu.close(false);
                    quick.open();
                }
            }
        } else if (quick.isOpen()) quick.key(e);
        else if (menu.isOpen()) menu.key(e);
        else if (!open.isEmpty()) pageKey(open.peek(), k, e);
        else if (k == KeyEvent.KEYCODE_SETTINGS) {
            if (Keys.pressed(e)) {
                nav.sound(Nav.Sound.SELECT);
                open(pages.of(FunctionArea.Item.SETTINGS));
            }
        } else used = home.key(e);
        invalidate();
        return used;
    }

    private void pageKey(Page p, int k, KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return;
        if (!Keys.back(k)) p.key(k, e);
        else if (e.getRepeatCount() == 0) {
            nav.sound(Nav.Sound.BACK);
            if (!p.back()) back();
        }
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        c.save();
        c.scale(getWidth() / W, getHeight() / H);
        boolean booting = bootAt >= 0;
        float t = booting ? bootTime(now) : 0, in = enteredTime(now);
        if (booting) cues(t, in);
        waves.draw(c, (now - shownAt) / 1000f, booting ? Boot.light(t) : 1, booting ? Boot.hello(t, in) : 0);
        change.step(now);
        if (rest.active()) rest.draw(c, now);
        else {
            if (!booting || in >= 0) screens(c, now, in);
            if (booting) boot.draw(c, t, in);
            menu.draw(c, now);
            quick.draw(c, now, home);
        }
        toast.draw(c, now, in);
        boolean curtainMoving = curtain.step(now);
        if (curtain.value > 0) {
            shade.setColor(Color.argb(Ps4Ui.alpha(curtain.value), 0, 0, 0));
            c.drawRect(0, 0, W, H, shade);
        }
        c.restore();
        // nothing shows through a closed curtain, so there's nothing to keep moving
        if (curtain.value >= 1 && !curtainMoving) return;
        if (booting || curtainMoving || change.value < 1 || rest.active() || toast.showing() || home.animating(now)
                || menu.animating() || quick.animating() || (!open.isEmpty() && open.peek().animating())) postInvalidateOnAnimation();
        else postInvalidateDelayed(DRIFT_FRAME_MS);
    }

    /** Tells the theme as the boot reaches its sounds, and its end. */
    private void cues(float t, float in) {
        if (!welcomed && t >= Boot.MUSIC && in < 0) {
            welcomed = true;
            listener.welcome(Math.round((t - Boot.MUSIC) * 1000));
        }
        if (!hushed && in >= Home.HUSH) {
            hushed = true;
            listener.leftWelcome();
        }
        if (!entered && in >= Home.SOUND) {
            entered = true;
            listener.entering();
        }
        if (in >= Home.ENTRANCE && !IntroTime.held()) skipIntro();
    }

    /** The home or the page that's open, and while they change, the one leaving. */
    private void screens(Canvas c, long now, float in) {
        float p = change.value;
        if (p >= 1) {
            screen(c, now, open.peek(), in, 1, 1);
            return;
        }
        // the old one is gone before the new one has settled
        float out = Ps4Ui.clamp(p / 0.6f), come = Ps4Ui.clamp((p - 0.2f) / 0.6f), settle = 1 - (1 - p) * (1 - p) * (1 - p);
        screen(c, now, leaving, in, Ps4Ui.lerp(1, deeper ? FARTHER : NEARER, p * p), 1 - out);
        screen(c, now, open.peek(), in, Ps4Ui.lerp(deeper ? NEARER : FARTHER, 1, settle), come);
    }

    private void screen(Canvas c, long now, Page page, float in, float scale, float alpha) {
        if (alpha <= 0) return;
        c.save();
        c.scale(scale, scale, W / 2, H / 2);
        if (page == null) home.draw(c, now, in, alpha);
        else {
            float a = alpha * Ps4Ui.lerp(1, Ps4Ui.DIMMED, menu.shown());
            Lettering.text(c, page.title, 108, 114, title, a);
            ui.hairline(c, 0, W, 136, a);
            page.draw(c, now, alpha);
            if (page.hasFooter()) ui.footer(c, a);
        }
        c.restore();
    }
}
