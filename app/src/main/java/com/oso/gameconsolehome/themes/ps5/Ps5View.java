package com.oso.gameconsolehome.themes.ps5;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The PS5's screen: the boot, then the home. Everything is drawn in a 1920 x 1080 layout (the console's own
 * 1080p picture, where every measurement was taken) and scaled to the view. Draws only while something
 * moves (a focus ring's drifting light included), and once a minute for the clock.
 */
final class Ps5View extends View {
    static final float W = 1920, H = 1080;
    /** Debug only: freezes the boot at a moment, in seconds (set by DebugSnapshot). */
    private static final String INTRO_AT = "gch.introAt";
    private static final long DRIFT_FRAME_MS = 33;

    interface Listener {
        /** The boot finished or was skipped. */
        void introDone();
    }

    private final Listener listener;
    private final Boot boot;
    private final Home home;
    private final Settings settings;
    private final Library library;
    private final ControlCenter controlCenter;
    private final Search search;
    private final Profile profile;
    private final Rest rest;
    /** The shared look; its focus rings keep their light moving, so it knows the frame's time. */
    private final Ps5Ui ui = new Ps5Ui();
    /** Which library is open: the games', else the media's. */
    private boolean gameLibrary;
    private Ps5Model model;
    private String sortLabel = "";
    /** Decodes art off the main thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Paint shade = new Paint();
    private boolean booting;
    /** When the boot began, while its clock still drives the home's entrance; -1 after. */
    private long introAt = -1;
    private final Runnable minute = this::invalidate;

    /** Black over everything: launching, coming back from an app, the screen saver. */
    final Tween curtain = new Tween();

    Ps5View(Context c, Listener l, Home.Listener homeListener, Settings.Listener settingsListener, Library.Listener libraryListener,
            ControlCenter.Listener controlListener, WatchNext watchNext) {
        super(c);
        listener = l;
        Ps5Type type = new Ps5Type(c.getAssets());
        boot = new Boot(c.getAssets(), type);
        home = new Home(c, type, ui, worker, this::invalidate, homeListener, watchNext);
        settings = new Settings(type, ui, settingsListener);
        library = new Library(type, ui, home.tiles(), libraryListener);
        controlCenter = new ControlCenter(type, ui, home.tiles(), controlListener);
        search = new Search(type, ui, home.tiles(), homeListener);
        profile = new Profile(type, ui, home.tiles(), homeListener);
        rest = new Rest(c.getAssets(), type, worker);
        setFocusable(true);
    }

    Home home() { return home; }

    /** New contents: the home's rows, and the library if one is open. */
    void setModel(Ps5Model m, String sortLabel) {
        model = m;
        this.sortLabel = sortLabel;
        home.set(m);
        if (library.isOpen()) library.set(libraryItems(), sortLabel);
        if (search.isOpen()) search.set(searchable());
        if (profile.isOpen()) profile.set(m.played);
        invalidate();
    }

    void openLibrary(boolean games) {
        gameLibrary = games;
        library.open(games ? "Game Library" : "Media Library", libraryItems(), sortLabel);
        invalidate();
    }

    /** The row's own tiles without Explore and the library itself. */
    private List<Ps5Model.Item> libraryItems() {
        List<Ps5Model.Item> out = new ArrayList<>();
        for (Ps5Model.Item it : gameLibrary ? model.games : model.media) if (it.opens()) out.add(it);
        return out;
    }

    /** What was opened, the most recent first, for the Control Center's cards. */
    private List<Ps5Model.Item> recent() {
        List<Ps5Model.Item> out = new ArrayList<>();
        for (Ps5Model.Item it : model.all) if (it.lastOpened > 0) out.add(it);
        out.sort((a, b) -> Long.compare(b.lastOpened, a.lastOpened));
        return out;
    }

    /** Everything that opens, the most recently opened first (the sort is stable, so the rest keep their order). */
    private List<Ps5Model.Item> searchable() {
        List<Ps5Model.Item> out = new ArrayList<>();
        for (Ps5Model.Item it : model.all) if (it.opens()) out.add(it);
        out.sort((a, b) -> Long.compare(b.lastOpened, a.lastOpened));
        return out;
    }

    void openSearch() {
        if (model == null) return;
        search.open(searchable());
        invalidate();
    }

    void openProfile() {
        if (model == null) return;
        profile.open(model.played);
        invalidate();
    }

    /** Back to the home from whatever page is open, as the Control Center's Home does. */
    void goHome() {
        settings.hide();
        search.hide();
        profile.hide();
        library.hide();
        home.toRow();
        invalidate();
    }

    /** The rest mode screen; done runs once it has faded to black. */
    void rest(Runnable done) {
        controlCenter.close(false);
        rest.start(SystemClock.uptimeMillis(), done);
        invalidate();
    }

    void release() { worker.shutdownNow(); }

    void openSettings() {
        settings.open();
        invalidate();
    }

    void playIntro() {
        booting = true;
        introAt = SystemClock.uptimeMillis();
        home.startIntro();
        invalidate();
    }

    /** Straight to the home, as it rests. */
    void skipIntro() {
        introAt = -1;
        if (booting) endBoot();
        invalidate();
    }

    private void endBoot() {
        booting = false;
        listener.introDone();
    }

    boolean key(KeyEvent e) {
        if (booting) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) skipIntro();
            return true;
        }
        if (rest.active()) return true;
        int k = e.getKeyCode();
        boolean used;
        if (ControlCenter.guide(k)) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && model != null) {
                if (controlCenter.isOpen()) controlCenter.close(true);
                else controlCenter.open(recent());
            }
            used = true;
        } else if (controlCenter.isOpen()) used = controlCenter.key(e);
        else if (settings.isOpen()) used = settings.key(e);
        else if (search.isOpen()) used = search.key(e);
        else if (profile.isOpen()) used = profile.key(e);
        else if (library.isOpen()) used = library.key(e);
        else if (k == KeyEvent.KEYCODE_SETTINGS) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) settings.open();
            used = true;
        } else used = home.key(e);
        invalidate();
        return used;
    }

    /** The boot's clock in seconds while it or the home's entrance plays, else -1. */
    private float introTime(long now) {
        if (introAt < 0) return -1;
        float t = (now - introAt) / 1000f;
        String at = System.getProperty(INTRO_AT);
        if (at != null) t = Float.parseFloat(at);
        if (t >= Home.INTRO_END) {
            introAt = -1;
            return -1;
        }
        return t;
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float t = introTime(now);
        ui.frame(now);
        if (booting && (t < 0 || t >= Boot.LENGTH)) endBoot();
        c.save();
        c.scale(getWidth() / W, getHeight() / H);
        boolean showBoot = booting && t >= 0;
        if (!showBoot || t >= Boot.HOME_FROM) home.draw(c, now, t);
        if (showBoot) {
            if (t < Boot.HOME_FROM) boot.draw(c, t);
            else {
                float fade = 1 - (t - Boot.HOME_FROM) / (Boot.LENGTH - Boot.HOME_FROM);
                int saved = c.saveLayerAlpha(0, 0, W, H, Math.round(255 * fade));
                boot.draw(c, t);
                c.restoreToCount(saved);
            }
        }
        library.draw(c, now);
        profile.draw(c, now);
        search.draw(c, now);
        settings.draw(c, now);
        controlCenter.draw(c, now);
        // the clock stays bright over the Control Center's dimming
        if (controlCenter.shown() > 0) home.drawClock(c, controlCenter.shown());
        home.drawToast(c, now, t);
        rest.draw(c, now);
        boolean curtainMoving = curtain.step(now);
        if (curtain.value > 0) {
            shade.setColor(Color.argb(Math.round(255 * curtain.value), 0, 0, 0));
            c.drawRect(0, 0, W, H, shade);
        }
        c.restore();
        removeCallbacks(minute);
        if (t >= 0 || curtainMoving || home.animating(now) || library.animating() || settings.animating()
                || search.animating() || profile.animating()
                || controlCenter.animating() || rest.active() || ui.sweeping()) postInvalidateOnAnimation();
        // the ring's slow drift alone is smooth enough at half the rate, which spares the TV a full redraw a frame
        else if (ui.glowing()) postInvalidateDelayed(DRIFT_FRAME_MS);
        else postDelayed(minute, 60_000 - System.currentTimeMillis() % 60_000 + 50);
    }
}
