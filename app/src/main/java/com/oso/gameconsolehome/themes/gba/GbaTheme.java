package com.oso.gameconsolehome.themes.gba;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;

/**
 * Game Boy Advance theme: plays the authentic GBA BIOS startup screen and transitions
 * into Pokemon Emerald's Slateport City (Market Vendors, enterable Pokemon Center and
 * PokeMart, dynamic Catalog menus, AppActions, and quick Start Menu).
 */
public final class GbaTheme implements Theme {
    public static final String ID = "gba", TITLE = "Game Boy Advance";

    private Host host;
    private FrameLayout root;
    private GbaView bootView;
    private EmeraldView worldView;
    private Sfx bootSfx;
    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown, playedOnce, inBoot;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        Context ctx = h.context();
        bootSfx = new Sfx(ctx, 0, 0, 0, R.raw.gba_boot);

        root = new FrameLayout(ctx);
        worldView = new EmeraldView(ctx, host, new EmeraldView.Callbacks() {
            @Override public void replayBootIntro() { playIntro(); }
            @Override public void refreshCatalog() {
                if (worldView != null) worldView.onCatalogChanged();
            }
        });
        bootView = new GbaView(ctx, id -> {
            if (ID.equals(id)) playIntro();
            else host.switchTheme(id);
        });
        bootView.setThemes(host.themes(), ID);
        bootView.setOnIntroDone(this::enterWorldFromBoot);

        root.addView(worldView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(bootView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        playedOnce = false;
        inBoot = false;
        bootView.setVisibility(View.GONE);
        return root;
    }

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        if (!fromApp && !playedOnce) {
            playIntro();
        } else {
            inBoot = false;
            bootView.animate().cancel();
            bootView.setVisibility(View.GONE);
            worldView.setVisibility(View.VISIBLE);
            worldView.resetBanner();
            worldView.setBgmDucked(false);
            worldView.setBgmActive(true);
            if (fromApp || worldView.curtain.to > 0) {
                worldView.curtain.set(1);
                worldView.curtain.to(0, 450, Tween.EASE);
            }
            worldView.invalidate();
        }
        main.removeCallbacks(tick);
        main.post(tick);
    }

    @Override
    public void onHidden() {
        shown = false;
        main.removeCallbacks(tick);
        bootSfx.stopBoot();
        bootView.animate().cancel();
        if (worldView != null) worldView.setBgmActive(false);
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        bootSfx.release();
        if (worldView != null) worldView.release();
    }

    @Override
    public void playIntro() {
        playedOnce = true;
        inBoot = true;
        idle.reset();
        if (worldView != null) worldView.setBgmActive(false);
        bootView.animate().cancel();
        bootView.setAlpha(1f);
        bootView.setVisibility(View.VISIBLE);
        bootView.curtain.set(0);
        bootView.playIntro();
        bootSfx.boot(1f);
    }

    private void enterWorldFromBoot() {
        if (!inBoot) return;
        inBoot = false;
        bootSfx.stopBoot();
        idle.reset();
        bootView.setVisibility(View.GONE);
        worldView.setVisibility(View.VISIBLE);
        worldView.curtain.set(1f);
        worldView.curtain.to(0f, 300, Tween.EASE);
        worldView.resetBanner();
        worldView.setBgmDucked(false);
        worldView.setBgmActive(true);
        worldView.invalidate();
    }

    @Override
    public void onScreenOn() {
        if (!shown) return;
        if (inBoot) {
            bootView.curtain.set(1);
            bootView.curtain.to(0, 700, new LinearInterpolator());
            bootView.invalidate();
        } else {
            worldView.curtain.set(1);
            worldView.curtain.to(0, 700, new LinearInterpolator());
            worldView.invalidate();
        }
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> {
            if (inBoot) {
                bootView.curtain.to(0, 400, new LinearInterpolator());
                bootView.invalidate();
            } else {
                worldView.curtain.to(0, 400, new LinearInterpolator());
                worldView.setBgmDucked(false);
                worldView.invalidate();
            }
        })) return true;

        return inBoot ? bootView.key(e) : worldView.handleKey(e);
    }

    @Override
    public void onCatalogChanged() {
        if (worldView != null) worldView.onCatalogChanged();
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!shown) return;
            if (idle.tick()) {
                if (inBoot) {
                    bootView.curtain.to(0.7f, 2000, new LinearInterpolator());
                    bootView.invalidate();
                } else {
                    worldView.curtain.to(0.7f, 2000, new LinearInterpolator());
                    worldView.setBgmDucked(true);
                    worldView.invalidate();
                }
            }
            main.postDelayed(this, 250);
        }
    };
}
