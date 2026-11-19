package com.oso.gameconsolehome.themes.gbc;

import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.themes.gbc.GoldenrodMap.MapId;

/**
 * The Game Boy Color theme: Grape Game Boy Color hardware shell framing the GBC BIOS boot, full
 * Pokemon Crystal opening movie & interactive title screen, and Goldenrod City with real-world
 * Day & Night lighting, periodic Magnet Train runs, original Crystal music, and toggleable GBC
 * shell / widescreen play.
 */
public final class GbcTheme implements Theme {
    public static final String ID = "gbc";
    public static final String TITLE = "Game Boy Color";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Idle idle = new Idle(10 * 60_000);

    private FrameLayout root;
    private GbcSfx sfx;
    private GbcBgm bgm;
    private GbcTimeOfDay timeOfDay;
    private GbcIntroView introView;
    private CrystalView worldView;

    private boolean shown;
    private boolean playedOnce;
    private boolean inIntro;

    @Override
    public String id() { return ID; }

    @Override
    public String title() { return TITLE; }

    @Override
    public View createView(Host host) {
        sfx = new GbcSfx(host.context());
        bgm = new GbcBgm(host.context());
        timeOfDay = new GbcTimeOfDay(host.context());

        root = new FrameLayout(host.context());
        root.setBackgroundColor(0xFF000000);

        worldView = new CrystalView(host.context(), host, sfx, timeOfDay, new CrystalView.Callbacks() {
            @Override
            public void replayBootIntro() {
                playIntro();
            }

            @Override
            public void refreshCatalog() {
                if (worldView != null) worldView.onCatalogChanged();
            }

            @Override
            public void onMusicStateChanged(MapId map, boolean onBike, boolean ridingTrain) {
                if (!inIntro && bgm != null) bgm.setWorldState(map, onBike, ridingTrain);
            }
        });
        worldView.setVisibility(View.GONE);

        introView = new GbcIntroView(host.context(), sfx, bgm, timeOfDay);
        introView.setOnEnterWorld(this::enterWorldFromIntro);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        root.addView(worldView, lp);
        root.addView(introView, lp);
        return root;
    }

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        bgm.setDucked(false);
        bgm.setActive(true);
        if (!fromApp && !playedOnce) {
            playIntro();
        } else if (inIntro) {
            introView.setVisibility(View.VISIBLE);
            worldView.setVisibility(View.GONE);
            introView.invalidate();
        } else {
            introView.animate().cancel();
            introView.setVisibility(View.GONE);
            worldView.setVisibility(View.VISIBLE);
            worldView.resetBanner();
            bgm.setWorldState(worldView.currentMap(), worldView.isOnBike(), worldView.isRidingTrain());
            if (fromApp || worldView.curtain.to > 0) {
                worldView.curtain.set(1);
                worldView.curtain.to(0, 400, Tween.EASE);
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
        introView.animate().cancel();
        if (bgm != null) bgm.setActive(false);
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        if (worldView != null) worldView.release();
        if (bgm != null) bgm.release();
        if (sfx != null) sfx.release();
    }

    @Override
    public void playIntro() {
        playedOnce = true;
        inIntro = true;
        idle.reset();
        if (bgm != null) {
            bgm.setDucked(false);
            bgm.setActive(shown);
        }
        worldView.setVisibility(View.GONE);
        introView.animate().cancel();
        introView.setAlpha(1f);
        introView.setVisibility(View.VISIBLE);
        introView.curtain.set(0);
        introView.playIntro();
    }

    private void enterWorldFromIntro() {
        if (!inIntro) return;
        inIntro = false;
        idle.reset();
        introView.setVisibility(View.GONE);
        worldView.setVisibility(View.VISIBLE);
        worldView.curtain.set(1f);
        worldView.curtain.to(0f, 360, Tween.EASE);
        worldView.resetBanner();
        worldView.invalidate();
        if (bgm != null) {
            bgm.setDucked(false);
            bgm.setActive(shown);
            bgm.setWorldState(worldView.currentMap(), worldView.isOnBike(), worldView.isRidingTrain());
        }
    }

    @Override
    public void onScreenOn() {
        if (!shown) return;
        if (inIntro) {
            introView.curtain.set(1);
            introView.curtain.to(0, 600, new LinearInterpolator());
            introView.invalidate();
        } else {
            worldView.curtain.set(1);
            worldView.curtain.to(0, 600, new LinearInterpolator());
            worldView.invalidate();
        }
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> {
            if (bgm != null) bgm.setDucked(false);
            if (inIntro) {
                introView.curtain.to(0, 400, new LinearInterpolator());
                introView.invalidate();
            } else {
                worldView.curtain.to(0, 400, new LinearInterpolator());
                worldView.invalidate();
            }
        })) return true;

        return inIntro ? introView.handleKey(e) : worldView.handleKey(e);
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
                if (bgm != null) bgm.setDucked(true);
                if (inIntro) {
                    introView.curtain.to(0.7f, 2000, new LinearInterpolator());
                    introView.invalidate();
                } else {
                    worldView.curtain.to(0.7f, 2000, new LinearInterpolator());
                    worldView.invalidate();
                }
            }
            main.postDelayed(this, 250);
        }
    };
}
