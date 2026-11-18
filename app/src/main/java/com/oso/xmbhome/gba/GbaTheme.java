package com.oso.xmbhome.gba;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.oso.xmbhome.R;
import com.oso.xmbhome.core.Idle;
import com.oso.xmbhome.core.Sfx;
import com.oso.xmbhome.core.Theme;
import com.oso.xmbhome.core.Tween;

/**
 * Game Boy Advance: the BIOS startup screen (matched frame-by-frame to
 * youtube.com/watch?v=g8Z3zrNQjkY), with a simple theme-switcher bar underneath once settled.
 */
public final class GbaTheme implements Theme {
    public static final String ID = "gba", TITLE = "Game Boy Advance";

    private Host host;
    private GbaView view;
    private Sfx sfx;
    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown, playedOnce;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        Context ctx = h.context();
        sfx = new Sfx(ctx, 0, 0, 0, R.raw.gba_boot);
        view = new GbaView(ctx, id -> {
            if (ID.equals(id)) playIntro();
            else host.switchTheme(id);
        });
        view.setThemes(host.themes(), ID);
        playedOnce = false;
        return view;
    }

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        if (!fromApp && !playedOnce) {
            playIntro();
        } else if (fromApp || view.curtain.to > 0) {
            view.curtain.set(1);
            view.curtain.to(0, 450, Tween.EASE);
        }
        view.invalidate();
        main.removeCallbacks(tick);
        main.post(tick);
    }

    @Override
    public void onHidden() {
        shown = false;
        main.removeCallbacks(tick);
        sfx.stopBoot();
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        sfx.release();
    }

    @Override
    public void playIntro() {
        playedOnce = true;
        idle.reset();
        view.curtain.set(0);
        view.playIntro();
        sfx.boot(1f);
    }

    @Override
    public void onScreenOn() {
        if (shown) {
            view.curtain.set(1);
            view.curtain.to(0, 700, new LinearInterpolator());
            view.invalidate();
        }
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> {
            view.curtain.to(0, 400, new LinearInterpolator());
            view.invalidate();
        })) return true;
        return view.key(e);
    }

    @Override
    public void onCatalogChanged() { }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!shown) return;
            if (idle.tick()) {
                view.curtain.to(0.7f, 2000, new LinearInterpolator());
                view.invalidate();
            }
            main.postDelayed(this, 250);
        }
    };
}
