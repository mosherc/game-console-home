package com.oso.gameconsolehome.core;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;

import java.util.function.BooleanSupplier;

/**
 * Black over a theme's picture: it falls while an app starts, lifts on the way back, and half falls as the
 * screen saver when nobody has touched the remote for a while.
 */
public final class Curtain {
    private static final long IDLE_MS = 10 * 60_000, TICK_MS = 250, SETTLE_MS = 20;
    private static final float DIM = 0.7f;
    private static final Interpolator LINEAR = new LinearInterpolator();

    private final Theme.Host host;
    private final View view;
    private final Tween tween;
    private final long fallMs, missedMs;
    private final BooleanSupplier busy;
    private final Idle idle = new Idle(IDLE_MS);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean launching;

    /**
     * fallMs: how long it takes to fall before an app starts; missedMs: to lift again if the app didn't.
     * busy: while true (an intro, rest mode) the screen doesn't dim.
     */
    public Curtain(Theme.Host host, View view, Tween tween, long fallMs, long missedMs, BooleanSupplier busy) {
        this.host = host;
        this.view = view;
        this.tween = tween;
        this.fallMs = fallMs;
        this.missedMs = missedMs;
        this.busy = busy;
    }

    public void to(float amount, long ms, Interpolator i) {
        tween.to(amount, ms, i);
        view.invalidate();
    }

    /** From black to the picture. */
    public void lift(long ms, Interpolator i) {
        tween.set(1);
        to(0, ms, i);
    }

    /** Down at once. */
    public void drop() { to(1, 0, LINEAR); }

    /** Falls, then starts it; if it can't be opened, lifts again and runs missed. */
    public void launch(Intent intent, String fallbackPkg, Runnable missed) {
        if (launching) return;
        launching = true;
        to(1, fallMs, Tween.EASE);
        main.postDelayed(() -> {
            launching = false;
            if (host.launch(intent, fallbackPkg)) return;
            to(0, missedMs, LINEAR);
            missed.run();
        }, fallMs + SETTLE_MS);
    }

    public boolean launching() { return launching; }

    public boolean dimmed() { return idle.dimmed(); }

    /** Counts from now as if a key had been pressed. */
    public void touch() { idle.reset(); }

    /** The menu is on screen: lifts if an app was, or if it was left down. */
    public void shown(boolean fromApp, long ms, Interpolator i) {
        idle.reset();
        if (fromApp || tween.to > 0) lift(ms, i);
        main.removeCallbacks(tick);
        main.post(tick);
    }

    public void hidden() { main.removeCallbacks(tick); }

    public void destroy() { main.removeCallbacksAndMessages(null); }

    /** True for a key the menu mustn't see: an app is starting, or it only woke the screen. */
    public boolean takes(KeyEvent e) {
        return launching || idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> to(0, 400, LINEAR));
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!launching && !busy.getAsBoolean() && idle.tick()) to(DIM, 2000, LINEAR);
            main.postDelayed(this, TICK_MS);
        }
    };
}
