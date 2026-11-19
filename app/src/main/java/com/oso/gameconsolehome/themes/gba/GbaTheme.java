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
 * Game Boy Advance theme: plays the authentic GBA BIOS startup screen inside the Indigo GBA shell,
 * transitions into the full 59.7275 Hz Pokemon Emerald Opening Movie (Copyright, forest leaf &amp;
 * water drops with GAME FREAK logo, Brendan/May cycling with Manectric/Torchic/Volbeat/Flygon,
 * Pokeball, Groudon, Kyogre, storm clouds &amp; lightning, and Rayquaza Hyper Beam blast), then
 * reveals the interactive Pokemon Emerald Rayquaza Title Screen (waiting for a button press), and
 * opens into ROM-accurate Slateport City &amp; Route 109.
 */
public final class GbaTheme implements Theme {
    public static final String ID = "gba", TITLE = "Game Boy Advance";

    private enum Stage { BOOT, INTRO, TITLE, WORLD }

    private Host host;
    private FrameLayout root;
    private GbaView bootView;
    private EmeraldIntroView introView;
    private EmeraldTitleView titleView;
    private EmeraldView worldView;
    private Sfx bootSfx;
    private GbaSfx sfx;
    private GbaBgm bgm;
    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown, playedOnce;
    private Stage stage = Stage.WORLD;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        Context ctx = h.context();
        bootSfx = new Sfx(ctx, 0, 0, 0, R.raw.gba_boot);
        sfx = new GbaSfx(ctx);
        bgm = new GbaBgm(ctx);

        root = new FrameLayout(ctx);
        root.setBackgroundColor(0xFF000000);

        worldView = new EmeraldView(ctx, host, sfx, bgm, new EmeraldView.Callbacks() {
            @Override public void replayBootIntro() { playIntro(); }
            @Override public void refreshCatalog() {
                if (worldView != null) worldView.onCatalogChanged();
            }
        });
        titleView = new EmeraldTitleView(ctx, sfx);
        titleView.setOnEnterWorld(this::enterWorldFromTitle);

        introView = new EmeraldIntroView(ctx);
        introView.setListener(new EmeraldIntroView.Listener() {
            @Override public void onIntroAudioCue(GbaBgm.Zone zone) {
                if (stage == Stage.INTRO && shown && bgm != null) {
                    bgm.setDucked(false);
                    bgm.playImmediateZone(zone);
                }
            }
            @Override public void onIntroFinished(boolean skipped) {
                enterTitle(skipped);
            }
        });

        bootView = new GbaView(ctx, host::switchTheme);
        bootView.setThemes(host.themes(), ID);
        bootView.setOnIntroDone(skipped -> {
            if (skipped) {
                enterTitle(true);
            } else {
                enterOpeningMovie();
            }
        });

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        root.addView(worldView, lp);
        root.addView(titleView, lp);
        root.addView(introView, lp);
        root.addView(bootView, lp);

        playedOnce = false;
        stage = Stage.WORLD;
        bootView.setVisibility(View.GONE);
        introView.setVisibility(View.GONE);
        titleView.setVisibility(View.GONE);
        return root;
    }

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        bgm.setDucked(false);
        if (!fromApp && !playedOnce) {
            playIntro();
        } else if (stage == Stage.BOOT) {
            bootView.setVisibility(View.VISIBLE);
            introView.setVisibility(View.GONE);
            titleView.setVisibility(View.GONE);
            worldView.setVisibility(View.GONE);
            bgm.setActive(false);
        } else if (stage == Stage.INTRO) {
            bootView.setVisibility(View.GONE);
            introView.setVisibility(View.VISIBLE);
            titleView.setVisibility(View.GONE);
            worldView.setVisibility(View.GONE);
            bgm.setActive(true);
            introView.invalidate();
        } else if (stage == Stage.TITLE) {
            bootView.setVisibility(View.GONE);
            introView.setVisibility(View.GONE);
            titleView.setVisibility(View.VISIBLE);
            worldView.setVisibility(View.GONE);
            bgm.setDirectZone(GbaBgm.Zone.TITLE);
            bgm.setActive(true);
            titleView.invalidate();
        } else {
            bootView.animate().cancel();
            bootView.setVisibility(View.GONE);
            introView.setVisibility(View.GONE);
            titleView.setVisibility(View.GONE);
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
        if (introView != null) introView.stopMovie();
        if (bgm != null) bgm.setActive(false);
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        bootSfx.release();
        if (introView != null) introView.stopMovie();
        if (worldView != null) worldView.release();
        if (bgm != null) bgm.release();
        if (sfx != null) sfx.release();
    }

    @Override
    public void playIntro() {
        playedOnce = true;
        stage = Stage.BOOT;
        idle.reset();
        if (bgm != null) bgm.setActive(false);
        if (introView != null) {
            introView.stopMovie();
            introView.setVisibility(View.GONE);
        }
        worldView.setVisibility(View.GONE);
        titleView.setVisibility(View.GONE);
        bootView.animate().cancel();
        bootView.setAlpha(1f);
        bootView.setVisibility(View.VISIBLE);
        bootView.curtain.set(0);
        bootView.playIntro();
        bootSfx.boot(1f);
    }

    private void enterOpeningMovie() {
        if (stage != Stage.BOOT) return;
        stage = Stage.INTRO;
        bootSfx.stopBoot();
        idle.reset();
        bootView.setVisibility(View.GONE);
        titleView.setVisibility(View.GONE);
        worldView.setVisibility(View.GONE);
        introView.setVisibility(View.VISIBLE);
        introView.startMovie();
    }

    private void enterTitle(boolean skipReveal) {
        if (stage != Stage.BOOT && stage != Stage.INTRO) return;
        stage = Stage.TITLE;
        bootSfx.stopBoot();
        introView.stopMovie();
        idle.reset();
        bootView.setVisibility(View.GONE);
        introView.setVisibility(View.GONE);
        worldView.setVisibility(View.GONE);
        titleView.setVisibility(View.VISIBLE);
        titleView.showTitle(skipReveal);
        if (bgm != null) {
            bgm.setDucked(false);
            if (shown) {
                bgm.playImmediateZone(GbaBgm.Zone.TITLE);
            } else {
                bgm.setDirectZone(GbaBgm.Zone.TITLE);
            }
        }
    }

    private void enterWorldFromTitle() {
        if (stage != Stage.TITLE) return;
        stage = Stage.WORLD;
        idle.reset();
        titleView.setVisibility(View.GONE);
        worldView.setVisibility(View.VISIBLE);
        worldView.curtain.set(1f);
        worldView.curtain.to(0f, 320, Tween.EASE);
        worldView.resetBanner();
        worldView.setBgmDucked(false);
        worldView.setBgmActive(shown);
        worldView.invalidate();
    }

    @Override
    public void onScreenOn() {
        if (!shown) return;
        if (stage == Stage.BOOT) {
            bootView.curtain.set(1);
            bootView.curtain.to(0, 700, new LinearInterpolator());
            bootView.invalidate();
        } else if (stage == Stage.INTRO) {
            introView.curtain.set(1);
            introView.curtain.to(0, 700, new LinearInterpolator());
            introView.invalidate();
        } else if (stage == Stage.TITLE) {
            titleView.curtain.set(1);
            titleView.curtain.to(0, 700, new LinearInterpolator());
            titleView.invalidate();
        } else {
            worldView.curtain.set(1);
            worldView.curtain.to(0, 700, new LinearInterpolator());
            worldView.invalidate();
        }
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> {
            if (bgm != null) bgm.setDucked(false);
            if (stage == Stage.BOOT) {
                bootView.curtain.to(0, 400, new LinearInterpolator());
                bootView.invalidate();
            } else if (stage == Stage.INTRO) {
                introView.curtain.to(0, 400, new LinearInterpolator());
                introView.invalidate();
            } else if (stage == Stage.TITLE) {
                titleView.curtain.to(0, 400, new LinearInterpolator());
                titleView.invalidate();
            } else {
                worldView.curtain.to(0, 400, new LinearInterpolator());
                worldView.invalidate();
            }
        })) return true;

        if (stage == Stage.BOOT) return bootView.key(e);
        if (stage == Stage.INTRO) return introView.handleKey(e);
        if (stage == Stage.TITLE) return titleView.handleKey(e);
        return worldView.handleKey(e);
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
                if (stage == Stage.BOOT) {
                    bootView.curtain.to(0.7f, 2000, new LinearInterpolator());
                    bootView.invalidate();
                } else if (stage == Stage.INTRO) {
                    introView.curtain.to(0.7f, 2000, new LinearInterpolator());
                    introView.invalidate();
                } else if (stage == Stage.TITLE) {
                    titleView.curtain.to(0.7f, 2000, new LinearInterpolator());
                    titleView.invalidate();
                } else {
                    worldView.curtain.to(0.7f, 2000, new LinearInterpolator());
                    worldView.invalidate();
                }
            }
            main.postDelayed(this, 250);
        }
    };
}
