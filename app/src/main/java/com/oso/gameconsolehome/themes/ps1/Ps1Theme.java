package com.oso.gameconsolehome.themes.ps1;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.Crt;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;

/**
 * PlayStation: the console's boot, then Gran Turismo (1997) as the menu. The TV's apps, inputs and settings
 * take the places of GT1's screens: Quick Arcade opens apps fast, the Gran Turismo mode city map holds the
 * rest.
 */
public final class Ps1Theme implements Theme {
    public static final String ID = "ps1", TITLE = "PlayStation";

    private Host host;
    private Ps1View view;
    private Crt crt;
    private Sfx sfx;
    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown, inIntro;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        Context c = h.context();
        sfx = new Sfx(c, R.raw.gt_cursor, R.raw.gt_confirm, R.raw.gt_back, R.raw.ps1_boot);
        view = new Ps1View(c, new Ps1View.Listener() {
            @Override public void introDone() { endIntro(); }

            @Override public void rows(int rows) { if (crt != null) crt.setRows(rows); }
        });
        crt = new Crt(c, view, Ps1View.GAME_ROWS);
        return crt;
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        if (fromApp || view.curtain.to > 0) {
            view.curtain.set(1);
            view.curtain.to(0, 600, new LinearInterpolator());
        }
        main.removeCallbacks(tick);
        main.post(tick);
    }

    @Override
    public void onHidden() {
        shown = false;
        main.removeCallbacks(tick);
        if (inIntro) {
            sfx.stopBoot();
            view.skipIntro();
        }
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        sfx.release();
    }

    @Override
    public void playIntro() {
        inIntro = true;
        view.curtain.set(0);
        sfx.boot(1f);
        view.playIntro();
    }

    private void endIntro() {
        inIntro = false;
        sfx.stopBoot();
        idle.reset();
    }

    @Override
    public void onScreenOn() {
        if (shown && !inIntro) {
            view.curtain.set(1);
            view.curtain.to(0, 700, new LinearInterpolator());
        }
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (inIntro) return view.key(e);
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> view.curtain.to(0, 400, new LinearInterpolator()))) return true;
        return view.key(e);
    }

    @Override
    public void onCatalogChanged() { }

    /** The screen saver: the picture dims after a while untouched. */
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!shown) return;
            if (!inIntro && idle.tick()) view.curtain.to(0.7f, 2000, new LinearInterpolator());
            main.postDelayed(this, 250);
        }
    };
}
