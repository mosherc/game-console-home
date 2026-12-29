package com.oso.gameconsolehome.themes.n64;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.ArtPack;
import com.oso.gameconsolehome.core.Crt;
import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Music;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Nintendo 64 theme: plays the spinning 3D Nintendo 64 "N" logo and 3D SUPER MARIO 64 title beat
 * ("It's-a me, Mario!"), opens into the interactive stretchable 3D Mario Head title screen (Giles
 * Goddard's libgoddard model with spring physics and the SM64 Title Theme), and enters 3D Peach's
 * Castle where every app hangs on the castle walls as a painting Mario can jump into. Pressing
 * Back or Menu opens an authentic Super Mario 64 Pause Menu (floating Course-style main pause with
 * Respawn at Start + compact centered Castle-style translucent box for All Apps, Watch Next,
 * Consoles, and Options).
 */
public final class N64Theme implements Theme {
    public static final String ID = "n64", TITLE = "Nintendo 64";
    private static final String PREFS = "n64_theme", PREF_SCANLINES = "scanlines";

    private enum MenuMode { NONE, MAIN, ALL_APPS, WATCH_NEXT, CONSOLES, OPTIONS, SORT, HIDDEN, APP_OPTIONS }

    private static final int[] ACCENTS = {
        0xFF2A62D4, 0xFFC83232, 0xFF28964A, 0xFFD4921A, 0xFF7A38C4, 0xFF1A8EA8
    };

    private Host host;
    private Context ctx;
    private Crt crt;
    private N64WorldView worldView;
    private N64OverlayView overlay;
    private ArtPack artPack;
    private ExecutorService artWorker;
    private AppHistory history;
    private Music music;
    private Sfx sfx;
    private int sfxItsAMe, sfxLetsAGo, sfxHello, sfxPressStart, sfxBoing;
    private int sfxJump1, sfxJump2, sfxJump3;
    private int sfxPaintEnter, sfxPaintExit, sfxStep, sfxCamera, sfxPause;

    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown;
    private boolean scanlines;

    private List<HomeItem> items = new ArrayList<>();
    private List<HomeItem> paintingItems = new ArrayList<>();
    private boolean hasOverflowPortal;
    private int focusedSlot = -1;
    private boolean nearToad;
    private int lastLaunchedSlot = -1;

    private MenuMode menuMode = MenuMode.NONE;
    private int menuSel = 0;
    private HomeItem optionsItem;
    private final List<N64OverlayView.MenuRow> menuRows = new ArrayList<>();

    @Override public String id() { return ID; }
    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        ctx = h.context();
        history = new AppHistory(ctx);
        artWorker = Executors.newSingleThreadExecutor();
        artPack = new ArtPack(ctx.getAssets(), artWorker, this::rebuildPaintings);

        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        scanlines = p.getBoolean(PREF_SCANLINES, false);

        music = new Music(ctx, 0.42f, 400);
        sfx = new Sfx(ctx, R.raw.n64_cursor, R.raw.n64_select, R.raw.n64_back, R.raw.n64_boot);
        sfxItsAMe = sfx.load(R.raw.n64_its_a_me);
        sfxLetsAGo = sfx.load(R.raw.n64_lets_a_go);
        sfxHello = sfx.load(R.raw.n64_hello);
        sfxPressStart = sfx.load(R.raw.n64_press_start);
        sfxBoing = sfx.load(R.raw.n64_boing);
        sfxJump1 = sfx.load(R.raw.n64_jump1);
        sfxJump2 = sfx.load(R.raw.n64_jump2);
        sfxJump3 = sfx.load(R.raw.n64_jump3);
        sfxPaintEnter = sfx.load(R.raw.n64_painting_enter);
        sfxPaintExit = sfx.load(R.raw.n64_painting_exit);
        sfxStep = sfx.load(R.raw.n64_step);
        sfxCamera = sfx.load(R.raw.n64_camera);
        sfxPause = sfx.load(R.raw.n64_pause);

        FrameLayout stage = new FrameLayout(ctx);
        stage.setBackgroundColor(0xFF000000);

        worldView = new N64WorldView(ctx, worldListener);
        overlay = new N64OverlayView(ctx);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        stage.addView(worldView, lp);
        stage.addView(overlay, lp);

        crt = new Crt(ctx, stage, 240);
        crt.setScanlines(scanlines);

        refreshCatalog();
        return crt;
    }

    private final N64WorldView.Listener worldListener = new N64WorldView.Listener() {
        @Override
        public void onBootAudioCue(int cue) {
            if (!shown) return;
            if (cue == 0) sfx.boot(0.95f);
            else if (cue == 1) sfx.play(sfxItsAMe);
        }

        @Override
        public void onStageChanged(int stage) {
            overlay.setStage(stage);
            if (!shown) return;
            if (stage == N64WorldView.STAGE_BOOT) {
                music.play(0);
            } else if (stage == N64WorldView.STAGE_MARIO_HEAD) {
                sfx.stopBoot();
                sfx.play(sfxHello);
                music.play(R.raw.n64_bgm_title);
                main.postDelayed(() -> {
                    if (shown && worldView.stage() == N64WorldView.STAGE_MARIO_HEAD) {
                        sfx.play(sfxPressStart);
                    }
                }, 900);
            } else {
                music.play(R.raw.n64_bgm_castle);
            }
        }

        @Override
        public void onBootProgress(float elapsedSec) {
            overlay.setBootProgress(elapsedSec);
        }

        @Override
        public void onHeadHudChanged(float handX, float handY, boolean grabbing, boolean overFace,
                boolean overStart, float irisOpen, float timeSec) {
            overlay.setHeadState(handX, handY, grabbing, overFace, overStart, irisOpen, timeSec);
        }

        @Override public void onHeadBoingSfx() { sfx.play(sfxBoing); }

        @Override
        public void onEnterCastleFromHead() {
            music.play(0);
            sfx.play(sfxLetsAGo);
        }

        @Override
        public void onWorldHudChanged(int slot, boolean toad, float irisOpen, float whiteFlash) {
            focusedSlot = slot;
            nearToad = toad;
            updateOverlayFocus(irisOpen, whiteFlash);
        }

        @Override
        public void onJumpSfx(int combo) {
            sfx.play(combo == 2 ? sfxJump3 : combo == 1 ? sfxJump2 : sfxJump1);
        }

        @Override public void onStepSfx() { sfx.play(sfxStep); }
        @Override public void onCameraSfx() { sfx.play(sfxCamera); }

        @Override
        public void onTalkToad() {
            sfx.play(sfxHello);
            openMenu(MenuMode.ALL_APPS, 0);
        }

        @Override
        public void onPaintingDiveStarted(int slotIdx) {
            music.play(0);
            sfx.play(sfxPaintEnter);
            main.postDelayed(() -> {
                if (shown) sfx.play(sfxLetsAGo);
            }, 140);
        }

        @Override
        public void onPaintingLaunchReady(int slotIdx) {
            if (hasOverflowPortal && slotIdx == CastleLayout.SLOTS.length - 1) {
                worldView.warpInFrontOfSlot(slotIdx, true);
                if (shown) music.play(R.raw.n64_bgm_castle);
                openMenu(MenuMode.ALL_APPS, 0);
                return;
            }
            if (slotIdx >= 0 && slotIdx < paintingItems.size()) {
                lastLaunchedSlot = slotIdx;
                launchItem(paintingItems.get(slotIdx));
            }
        }
    };

    private void updateOverlayFocus(float irisOpen, float whiteFlash) {
        String title = null, badge = null, wing = null, hint = null;
        if (focusedSlot >= 0 && focusedSlot < CastleLayout.SLOTS.length) {
            CastleLayout.Slot sl = CastleLayout.SLOTS[focusedSlot];
            wing = sl.wing;
            if (hasOverflowPortal && focusedSlot == CastleLayout.SLOTS.length - 1) {
                title = "All Apps & Inputs";
                badge = "GALLERY";
                hint = "OK: Jump In   •   Browse All " + items.size();
            } else if (focusedSlot < paintingItems.size()) {
                HomeItem it = paintingItems.get(focusedSlot);
                title = it.label;
                badge = it.badge;
                hint = it.kind == HomeItem.Kind.APP
                        ? "OK: Jump Into Painting   •   Menu: App Options"
                        : "OK: Jump Into Painting";
            }
        } else if (nearToad) {
            title = "Toad's Castle Guide";
            badge = "TOAD";
            wing = "Main Hall";
            hint = "OK: Talk to Toad (All Apps & Options)";
        }
        overlay.setWorldState(title, badge, wing, hint, irisOpen, whiteFlash);
    }

    private void refreshCatalog() {
        items = HomeItem.installed(host.catalog(), host.hiddenApps(), history, host.appSort());
        int maxSlots = CastleLayout.SLOTS.length;
        hasOverflowPortal = items.size() > maxSlots;
        int directCount = hasOverflowPortal ? maxSlots - 1 : Math.min(items.size(), maxSlots);
        paintingItems = new ArrayList<>(items.subList(0, directCount));
        worldView.setActivePaintingCount(hasOverflowPortal ? maxSlots : directCount);

        int wnCount = host.watchNext() != null ? host.watchNext().all().size() : 0;
        overlay.setCounts(items.size(), wnCount);
        rebuildPaintings();
        if (menuMode != MenuMode.NONE) rebuildMenuRows();
    }

    private void rebuildPaintings() {
        for (int i = 0; i < paintingItems.size(); i++) {
            HomeItem it = paintingItems.get(i);
            Bitmap tile = artPack.tile(it.key);
            int accent = ACCENTS[Math.abs(it.key.hashCode()) % ACCENTS.length];
            Bitmap bmp = PaintingRenderer.composeCanvas(ctx, it.label, it.badge, tile, it.banner, it.icon, accent);
            worldView.queuePaintingBitmap(i, bmp);
        }
        if (hasOverflowPortal) {
            Bitmap portal = PaintingRenderer.composeCanvas(
                    ctx, "All " + items.size() + " Apps", "★", null, null, null, 0xFF3454C8);
            worldView.queuePaintingBitmap(CastleLayout.SLOTS.length - 1, portal);
        }
    }

    private void launchItem(HomeItem it) {
        if (it.ownHistory()) history.opened(it.key);
        boolean ok = host.launch(it.intent, it.pkg);
        if (!ok) {
            overlay.showBanner("Couldn't open " + it.label);
            worldView.warpInFrontOfSlot(Math.max(0, lastLaunchedSlot), true);
            if (shown) music.play(R.raw.n64_bgm_castle);
        }
    }

    // ---------------------------------------------------------------- Theme lifecycle

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        worldView.setActive(true);
        music.resume();
        int st = worldView.stage();
        overlay.setStage(st);
        if (fromApp) {
            closeMenu();
            if (lastLaunchedSlot >= 0) worldView.warpInFrontOfSlot(lastLaunchedSlot, true);
            else worldView.warpToSpawn(true);
            sfx.play(sfxPaintExit);
            music.play(R.raw.n64_bgm_castle);
        } else if (st == N64WorldView.STAGE_MARIO_HEAD) {
            music.play(R.raw.n64_bgm_title);
        } else if (st == N64WorldView.STAGE_WORLD) {
            music.play(R.raw.n64_bgm_castle);
        }
        overlay.curtain.set(0);
        main.removeCallbacks(idleTick);
        main.postDelayed(idleTick, 250);
    }

    @Override
    public void onHidden() {
        shown = false;
        main.removeCallbacks(idleTick);
        sfx.stopBoot();
        music.pause();
        worldView.setActive(false);
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        if (worldView != null) worldView.setActive(false);
        if (music != null) music.release();
        if (sfx != null) sfx.release();
        if (artWorker != null) artWorker.shutdownNow();
    }

    @Override
    public void playIntro() {
        idle.reset();
        closeMenu();
        music.play(0);
        sfx.stopBoot();
        overlay.curtain.set(0);
        overlay.setStage(N64WorldView.STAGE_BOOT);
        overlay.setBootProgress(0f);
        worldView.startFullIntro();
    }

    @Override
    public void onScreenOn() {
        if (!shown) return;
        overlay.curtain.set(1f);
        overlay.curtain.to(0f, 650, Tween.EASE);
        overlay.invalidate();
    }

    @Override
    public void onCatalogChanged() {
        refreshCatalog();
    }

    // ---------------------------------------------------------------- Input & Authentic SM64 Pause Menu

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> {
            overlay.curtain.to(0f, 350, new LinearInterpolator());
            overlay.invalidate();
        })) return true;

        int k = e.getKeyCode();
        boolean first = Keys.pressed(e);
        int st = worldView.stage();

        if (st == N64WorldView.STAGE_BOOT) {
            if (first && (Keys.ok(k) || Keys.back(k) || Keys.options(k)
                    || k == KeyEvent.KEYCODE_SPACE || k == KeyEvent.KEYCODE_TAB)) {
                sfx.stopBoot();
                worldView.skipBootToMarioHead();
                return true;
            }
            return e.getAction() == KeyEvent.ACTION_DOWN;
        }

        if (st == N64WorldView.STAGE_MARIO_HEAD) {
            return worldView.handleMarioHeadKey(e);
        }

        if (menuMode != MenuMode.NONE) {
            return handleMenuKey(e);
        }

        // Open authentic SM64 Main Pause Menu on Start / Back / Guide
        if (first && (Keys.back(k) || Keys.guide(k) || k == KeyEvent.KEYCODE_BUTTON_START)) {
            sfx.play(sfxPause);
            openMenu(MenuMode.MAIN, 0);
            return true;
        }

        // Menu / X opens App Options when standing in front of an app painting, else Pause Menu
        if (first && (k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_BUTTON_X)) {
            if (focusedSlot >= 0 && focusedSlot < paintingItems.size()
                    && paintingItems.get(focusedSlot).kind == HomeItem.Kind.APP) {
                optionsItem = paintingItems.get(focusedSlot);
                sfx.play(sfxPause);
                openMenu(MenuMode.APP_OPTIONS, 0);
            } else {
                sfx.play(sfxPause);
                openMenu(MenuMode.MAIN, 0);
            }
            return true;
        }

        return worldView.handleWorldKey(e);
    }

    private void openMenu(MenuMode mode, int sel) {
        menuMode = mode;
        menuSel = sel;
        worldView.setPausedForMenu(true);
        rebuildMenuRows();
    }

    private void closeMenu() {
        menuMode = MenuMode.NONE;
        optionsItem = null;
        if (worldView != null) worldView.setPausedForMenu(false);
        if (overlay != null) {
            overlay.setMenu(false, N64OverlayView.MENU_STYLE_COURSE, "", null, null, false, null, null, 0);
        }
    }

    private void rebuildMenuRows() {
        menuRows.clear();
        int style = N64OverlayView.MENU_STYLE_CASTLE_BOX;
        String title = "PAUSE";
        String headerLine = null;
        String subLine = null;
        boolean hasTabs = false;
        String footer = "UP/DOWN: MOVE   •   OK: SELECT   •   BACK: RETURN";

        switch (menuMode) {
            case MAIN: {
                style = N64OverlayView.MENU_STYLE_COURSE;
                headerLine = "PEACH'S CASTLE   MAIN HALL";
                subLine = items.size() + " PAINTINGS IN CASTLE";
                footer = "UP/DOWN: MOVE   •   OK: SELECT   •   BACK: CONTINUE";
                menuRows.add(new N64OverlayView.MenuRow("CONTINUE", "", false, 0));
                menuRows.add(new N64OverlayView.MenuRow("ALL APPS", "(" + items.size() + ")", false, 1));
                menuRows.add(new N64OverlayView.MenuRow("RESPAWN AT START", "", false, 2));
                menuRows.add(new N64OverlayView.MenuRow("SET CAMERA ANGLE",
                        worldView.isCloseCameraMode() ? "MARIO" : "LAKITU", false, 3));
                int wn = host.watchNext() != null ? host.watchNext().all().size() : 0;
                if (wn > 0) {
                    menuRows.add(new N64OverlayView.MenuRow("WATCH NEXT", "(" + wn + ")", false, 4));
                }
                menuRows.add(new N64OverlayView.MenuRow("SWITCH CONSOLE", "", false, 5));
                menuRows.add(new N64OverlayView.MenuRow("OPTIONS", "", false, 6));
                break;
            }

            case ALL_APPS: {
                headerLine = "ALL APPS";
                hasTabs = true;
                footer = "OK: LAUNCH   •   MENU: WARP TO PAINTING   •   LEFT/RIGHT: SECTION   •   BACK: PAUSE";
                for (int i = 0; i < items.size(); i++) {
                    HomeItem it = items.get(i);
                    boolean hasSlot = (!hasOverflowPortal && i < CastleLayout.SLOTS.length)
                            || (hasOverflowPortal && i < CastleLayout.SLOTS.length - 1);
                    String where = hasSlot ? CastleLayout.SLOTS[i].wing.toUpperCase() : "GALLERY";
                    menuRows.add(new N64OverlayView.MenuRow(it.label, where, it.lastOpened > 0, i));
                }
                break;
            }

            case WATCH_NEXT: {
                headerLine = "WATCH NEXT";
                hasTabs = true;
                footer = "OK: PLAY SHOW   •   LEFT/RIGHT: SECTION   •   BACK: PAUSE";
                List<WatchNext.Item> shows = host.watchNext() != null ? host.watchNext().all() : new ArrayList<>();
                for (int i = 0; i < shows.size(); i++) {
                    WatchNext.Item s = shows.get(i);
                    menuRows.add(new N64OverlayView.MenuRow(s.title, s.appLabel.toUpperCase(), true, i));
                }
                break;
            }

            case CONSOLES: {
                headerLine = "SWITCH CONSOLE";
                hasTabs = true;
                footer = "OK: SWITCH   •   LEFT/RIGHT: SECTION   •   BACK: PAUSE";
                List<String[]> themes = host.themes();
                for (int i = 0; i < themes.size(); i++) {
                    String[] t = themes.get(i);
                    boolean cur = t[0].equals(ID);
                    menuRows.add(new N64OverlayView.MenuRow(t[1], cur ? "CURRENT" : "", cur, i));
                }
                break;
            }

            case OPTIONS: {
                headerLine = "OPTIONS";
                hasTabs = true;
                footer = "OK: SELECT   •   LEFT/RIGHT: SECTION   •   BACK: PAUSE";
                menuRows.add(new N64OverlayView.MenuRow("SOUND",
                        music.enabled() ? "STEREO" : "SFX ONLY", false, 0));
                menuRows.add(new N64OverlayView.MenuRow("SORT PAINTINGS", sortLabel(host.appSort()), false, 1));
                int hid = HomeItem.hidden(host.catalog(), host.hiddenApps(), host.appSort()).size();
                menuRows.add(new N64OverlayView.MenuRow("HIDDEN APPS", hid > 0 ? hid + " HIDDEN" : "NONE", false, 2));
                menuRows.add(new N64OverlayView.MenuRow("CRT SCANLINES (240P)", scanlines ? "ON" : "OFF", false, 3));
                menuRows.add(new N64OverlayView.MenuRow("MARIO FACE TITLE SCREEN", "", false, 4));
                menuRows.add(new N64OverlayView.MenuRow("REPLAY N64 INTRO", "", false, 5));
                menuRows.add(new N64OverlayView.MenuRow("TV SETTINGS", "", false, 6));
                break;
            }

            case SORT: {
                headerLine = "SORT PAINTINGS";
                footer = "OK: APPLY   •   BACK: OPTIONS";
                AppHistory.SortMode cur = host.appSort();
                menuRows.add(new N64OverlayView.MenuRow("LAST OPENED", cur == AppHistory.SortMode.LAST_OPENED ? "ACTIVE" : "",
                        cur == AppHistory.SortMode.LAST_OPENED, 0));
                menuRows.add(new N64OverlayView.MenuRow("MOST OPENED", cur == AppHistory.SortMode.MOST_OPENED ? "ACTIVE" : "",
                        cur == AppHistory.SortMode.MOST_OPENED, 1));
                menuRows.add(new N64OverlayView.MenuRow("ALPHABETICAL", cur == AppHistory.SortMode.ALPHABETICAL ? "ACTIVE" : "",
                        cur == AppHistory.SortMode.ALPHABETICAL, 2));
                break;
            }

            case HIDDEN: {
                headerLine = "HIDDEN APPS";
                footer = "OK: RESTORE PAINTING   •   BACK: OPTIONS";
                List<HomeItem> hidden = HomeItem.hidden(host.catalog(), host.hiddenApps(), host.appSort());
                for (int i = 0; i < hidden.size(); i++) {
                    menuRows.add(new N64OverlayView.MenuRow(hidden.get(i).label, "RESTORE", false, i));
                }
                break;
            }

            case APP_OPTIONS: {
                title = "OPTIONS";
                headerLine = optionsItem != null ? optionsItem.label.toUpperCase() : "APP OPTIONS";
                footer = "OK: SELECT   •   BACK: CLOSE";
                if (optionsItem != null) {
                    String[] choices = AppActions.choices(optionsItem.removable);
                    for (int i = 0; i < choices.length; i++) {
                        menuRows.add(new N64OverlayView.MenuRow(choices[i].toUpperCase(), "", false, i));
                    }
                }
                break;
            }

            default:
                break;
        }

        if (menuRows.isEmpty()) menuSel = 0;
        else menuSel = Math.max(0, Math.min(menuSel, menuRows.size() - 1));
        overlay.setMenu(true, style, title, headerLine, subLine, hasTabs, footer, menuRows, menuSel);
    }

    private boolean handleMenuKey(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode();
        boolean first = e.getRepeatCount() == 0;

        if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_W) {
            if (!menuRows.isEmpty()) {
                menuSel = (menuSel - 1 + menuRows.size()) % menuRows.size();
                sfx.move();
                rebuildMenuRows();
            }
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_DOWN || k == KeyEvent.KEYCODE_S) {
            if (!menuRows.isEmpty()) {
                menuSel = (menuSel + 1) % menuRows.size();
                sfx.move();
                rebuildMenuRows();
            }
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_A
                || k == KeyEvent.KEYCODE_BUTTON_L1 || k == KeyEvent.KEYCODE_Q) {
            if (menuMode == MenuMode.MAIN && !menuRows.isEmpty() && menuRows.get(menuSel).tag == 3) {
                toggleCameraMode();
                return true;
            }
            if (isBoxTab(menuMode)) {
                sfx.move();
                openMenu(cycleBoxTab(menuMode, -1), 0);
                return true;
            }
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_D
                || k == KeyEvent.KEYCODE_BUTTON_R1 || k == KeyEvent.KEYCODE_E) {
            if (menuMode == MenuMode.MAIN && !menuRows.isEmpty() && menuRows.get(menuSel).tag == 3) {
                toggleCameraMode();
                return true;
            }
            if (isBoxTab(menuMode)) {
                sfx.move();
                openMenu(cycleBoxTab(menuMode, 1), 0);
                return true;
            }
            return true;
        }
        if (first && (Keys.back(k) || k == KeyEvent.KEYCODE_BUTTON_START || Keys.guide(k))) {
            sfx.back();
            if (menuMode == MenuMode.MAIN || menuMode == MenuMode.APP_OPTIONS) closeMenu();
            else if (menuMode == MenuMode.SORT || menuMode == MenuMode.HIDDEN) openMenu(MenuMode.OPTIONS, 0);
            else openMenu(MenuMode.MAIN, 0);
            return true;
        }
        // In ALL APPS, Menu / X warps Mario straight in front of that app's painting!
        if (first && menuMode == MenuMode.ALL_APPS
                && (k == KeyEvent.KEYCODE_BUTTON_X || k == KeyEvent.KEYCODE_MENU)) {
            if (menuSel >= 0 && menuSel < items.size()) {
                int maxDirect = hasOverflowPortal ? CastleLayout.SLOTS.length - 1 : CastleLayout.SLOTS.length;
                if (menuSel < maxDirect) {
                    sfx.select();
                    String label = items.get(menuSel).label;
                    closeMenu();
                    worldView.warpInFrontOfSlot(menuSel, true);
                    overlay.showBanner("Warped to " + label + ": press OK to jump in!");
                } else {
                    overlay.showBanner("Press OK to launch " + items.get(menuSel).label);
                }
            }
            return true;
        }
        if (first && Keys.ok(k)) {
            confirmMenuRow();
            return true;
        }
        return true;
    }

    private void toggleCameraMode() {
        boolean next = !worldView.isCloseCameraMode();
        worldView.setCloseCameraMode(next);
        overlay.setCloseCameraMode(next);
        sfx.play(sfxCamera);
        rebuildMenuRows();
    }

    private static boolean isBoxTab(MenuMode m) {
        return m == MenuMode.ALL_APPS || m == MenuMode.WATCH_NEXT
                || m == MenuMode.CONSOLES || m == MenuMode.OPTIONS;
    }

    private static MenuMode cycleBoxTab(MenuMode cur, int delta) {
        MenuMode[] order = {MenuMode.ALL_APPS, MenuMode.WATCH_NEXT, MenuMode.CONSOLES, MenuMode.OPTIONS};
        int idx = 0;
        for (int i = 0; i < order.length; i++) if (order[i] == cur) idx = i;
        return order[(idx + delta + order.length) % order.length];
    }

    private void confirmMenuRow() {
        if (menuRows.isEmpty()) return;
        int tag = menuRows.get(menuSel).tag;

        switch (menuMode) {
            case MAIN:
                switch (tag) {
                    case 0: // CONTINUE
                        sfx.select();
                        closeMenu();
                        break;
                    case 1: // ALL APPS
                        sfx.select();
                        openMenu(MenuMode.ALL_APPS, 0);
                        break;
                    case 2: // RESPAWN AT START
                        sfx.play(sfxLetsAGo);
                        closeMenu();
                        worldView.warpToSpawn(true);
                        overlay.showBanner("Respawned at Castle Entrance!");
                        break;
                    case 3: // SET CAMERA ANGLE
                        toggleCameraMode();
                        break;
                    case 4: // WATCH NEXT
                        sfx.select();
                        openMenu(MenuMode.WATCH_NEXT, 0);
                        break;
                    case 5: // SWITCH CONSOLE
                        sfx.select();
                        openMenu(MenuMode.CONSOLES, 0);
                        break;
                    case 6: // OPTIONS
                        sfx.select();
                        openMenu(MenuMode.OPTIONS, 0);
                        break;
                }
                break;

            case ALL_APPS:
                sfx.select();
                if (tag >= 0 && tag < items.size()) {
                    HomeItem it = items.get(tag);
                    closeMenu();
                    launchItem(it);
                }
                break;

            case WATCH_NEXT: {
                sfx.select();
                List<WatchNext.Item> shows = host.watchNext() != null ? host.watchNext().all() : new ArrayList<>();
                if (tag >= 0 && tag < shows.size()) {
                    WatchNext.Item s = shows.get(tag);
                    closeMenu();
                    if (!host.launch(s.launchIntent(host.catalog()), s.packageName)) {
                        overlay.showBanner("Couldn't open " + s.title);
                    }
                }
                break;
            }

            case CONSOLES: {
                sfx.select();
                List<String[]> themes = host.themes();
                if (tag >= 0 && tag < themes.size()) {
                    String tid = themes.get(tag)[0];
                    closeMenu();
                    host.switchTheme(tid);
                }
                break;
            }

            case OPTIONS:
                sfx.select();
                switch (tag) {
                    case 0:
                        music.setEnabled(!music.enabled());
                        rebuildMenuRows();
                        break;
                    case 1:
                        openMenu(MenuMode.SORT, 0);
                        break;
                    case 2:
                        openMenu(MenuMode.HIDDEN, 0);
                        break;
                    case 3:
                        scanlines = !scanlines;
                        crt.setScanlines(scanlines);
                        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                                .edit().putBoolean(PREF_SCANLINES, scanlines).apply();
                        rebuildMenuRows();
                        break;
                    case 4:
                        closeMenu();
                        worldView.openMarioHeadScreen();
                        break;
                    case 5:
                        playIntro();
                        break;
                    case 6:
                        closeMenu();
                        Intent settings = host.catalog().setting(Settings.ACTION_SETTINGS, null);
                        if (settings == null || !host.launch(settings, null)) {
                            overlay.showBanner("TV Settings not available");
                        }
                        break;
                }
                break;

            case SORT: {
                sfx.select();
                AppHistory.SortMode m = tag == 1 ? AppHistory.SortMode.MOST_OPENED
                        : tag == 2 ? AppHistory.SortMode.ALPHABETICAL
                        : AppHistory.SortMode.LAST_OPENED;
                host.setAppSort(m);
                rebuildMenuRows();
                break;
            }

            case HIDDEN: {
                sfx.select();
                List<HomeItem> hidden = HomeItem.hidden(host.catalog(), host.hiddenApps(), host.appSort());
                if (tag >= 0 && tag < hidden.size()) {
                    HomeItem it = hidden.get(tag);
                    host.hiddenApps().show(it.pkg);
                    refreshCatalog();
                    overlay.showBanner(it.label + " restored to Peach's Castle");
                }
                break;
            }

            case APP_OPTIONS:
                sfx.select();
                if (optionsItem != null) {
                    String[] choices = AppActions.choices(optionsItem.removable);
                    if (tag >= 0 && tag < choices.length) {
                        HomeItem target = optionsItem;
                        closeMenu();
                        AppActions.run(choices[tag], target.pkg, target.label, host, new AppActions.Feedback() {
                            @Override public void say(String text) { overlay.showBanner(text); }
                            @Override public void changed() { refreshCatalog(); }
                        });
                    }
                }
                break;

            default:
                break;
        }
    }

    private static String sortLabel(AppHistory.SortMode m) {
        if (m == AppHistory.SortMode.MOST_OPENED) return "MOST OPENED";
        if (m == AppHistory.SortMode.ALPHABETICAL) return "ALPHABETICAL";
        return "LAST OPENED";
    }

    private final Runnable idleTick = new Runnable() {
        @Override
        public void run() {
            if (!shown) return;
            if (idle.tick()) {
                overlay.curtain.to(0.7f, 2000, new LinearInterpolator());
                overlay.invalidate();
            }
            main.postDelayed(this, 250);
        }
    };
}
