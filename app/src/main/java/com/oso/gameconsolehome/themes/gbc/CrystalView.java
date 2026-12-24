package com.oso.gameconsolehome.themes.gbc;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.themes.gbc.CrystalUi.MenuItem;
import com.oso.gameconsolehome.themes.gbc.GoldenrodMap.MapId;
import com.oso.gameconsolehome.themes.gbc.GoldenrodMap.Npc;
import com.oso.gameconsolehome.themes.gbc.GoldenrodMap.Role;
import com.oso.gameconsolehome.themes.gbc.GoldenrodMap.Sign;
import com.oso.gameconsolehome.themes.gbc.GoldenrodMap.Warp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

/**
 * Interactive Pokemon Crystal Goldenrod City world and Android TV launcher UI.
 *
 * <p>Features toggleable Grape Game Boy Color shell framing (persisted in SharedPreferences),
 * real-world sunrise/sunset Day & Night transitions, periodic Magnet Train runs across the north
 * viaduct, Bicycle riding, Kris/Ethan trainer toggle, 5 enterable landmarks, and full Android TV
 * launcher menus.
 */
final class CrystalView extends View {
    interface Callbacks {
        void replayBootIntro();
        void refreshCatalog();
        void onMusicStateChanged(MapId map, boolean onBike, boolean ridingTrain);
    }

    private enum UiMode { WORLD, DIALOGUE, MENU, TRAIN_RIDE, POKEGEAR }
    private enum MenuKind { START, CATALOG, ACTION_SUBMENU }

    private static final class IntentPayload {
        final Intent intent;
        final String fallbackPkg;
        IntentPayload(Intent intent, String fallbackPkg) {
            this.intent = intent;
            this.fallbackPkg = fallbackPkg;
        }
    }

    private static final class SpecialPayload {
        final String key;
        SpecialPayload(String key) { this.key = key; }
    }

    private static final class ActionPayload {
        final String choice;
        final Catalog.App app;
        ActionPayload(String choice, Catalog.App app) {
            this.choice = choice;
            this.app = app;
        }
    }

    private static final String PREFS = "gbc_prefs";
    private static final String KEY_SHELL = "use_shell";
    private static final String KEY_ETHAN = "trainer_ethan";
    private static final String KEY_BIKE = "on_bike";
    private static final String KEY_TIME_MODE = "time_mode";

    private static final int TILE = 16;
    private static final int WIDE_W = 320;
    private static final int WIDE_H = 180;
    private static final long WALK_STEP_MS = 185L;
    private static final long BIKE_STEP_MS = 100L;
    private static final long NPC_STEP_MS = 270L;
    private static final long WARP_FADE_MS = 190L;
    private static final long TYPEWRITER_CHAR_MS = 14L;

    // Periodic Magnet Train schedule (runs eastbound, pauses, runs westbound, pauses)
    private static final long TRAIN_RUN_MS = 4600L;
    private static final long TRAIN_PAUSE_MS = 3200L;
    private static final long TRAIN_HALF_CYCLE = TRAIN_RUN_MS + TRAIN_PAUSE_MS;

    private final Theme.Host host;
    private final Callbacks callbacks;
    private final SharedPreferences prefs;
    private final GbcSfx sfx;
    private final GbcTimeOfDay timeOfDay;
    private final CrystalUi ui;
    private final GbcShell shell = new GbcShell();
    private final GoldenrodMap world = new GoldenrodMap();

    private final Bitmap lcdBitmap = Bitmap.createBitmap(GbcShell.LCD_W, GbcShell.LCD_H, Bitmap.Config.ARGB_8888);
    private final Canvas lcdCanvas = new Canvas(lcdBitmap);

    private final EnumMap<MapId, Bitmap> mapBmps = new EnumMap<>(MapId.class);
    private final Bitmap extNightBmp;
    private final Bitmap overDayBmp;
    private final Bitmap overNightBmp;
    private final Bitmap waterDayBmp;
    private final Bitmap waterNightBmp;
    private final Bitmap trainBmp;
    private final Bitmap mtRideBgBmp;
    private final Bitmap mtRideTrainBmp;
    private final Bitmap mtWinKrisBmp;
    private final Bitmap mtWinEthanBmp;
    private final Bitmap krisBmp;
    private final Bitmap ethanBmp;
    private final Bitmap npcsBmp;

    private final Paint bmpPaint = new Paint();
    private final Paint blendPaint = new Paint();
    private final Paint fillPaint = new Paint();
    private final Rect srcR = new Rect();
    private final Rect dstR = new Rect();
    private final ColorFilter nightSpriteFilter;

    // Persistent user choices
    private boolean useShell;
    private boolean useEthan;
    private boolean onBike;
    private GbcTimeOfDay.Mode timeMode;

    // Player & overworld state (spawn on Grand Boulevard between Pokemon Center & Dept. Store)
    private MapId curMap = MapId.EXT;
    private int playerX = 19, playerY = 27;
    private int playerDir = GoldenrodMap.DIR_DOWN;
    private int heldDir = -1;
    private boolean moving;
    private int moveFromX = 19, moveFromY = 27;
    private long moveStartMs;
    private boolean stepParity;
    private long lastBumpMs;

    private Warp pendingWarp;
    private boolean warpOut;
    private long warpPhaseStartMs;

    // Magnet Train state & playful track-bounce physics
    private static final long BOUNCE_MS = 380L;
    private final long trainEpochMs = SystemClock.uptimeMillis() - 1000L;
    private long lastTrainCycleSound = -1L;
    private boolean bouncing;
    private long bounceStartMs;
    private float bounceFromPxX, bounceFromPxY;
    private int bounceToX, bounceToY;

    // Endless Magnet Train Ride cutscene state (from Magnet Train Station)
    private static final long RIDE_ENTER_MS = 850L;
    private static final long RIDE_EXIT_MS = 720L;
    private long rideStartMs;
    private boolean rideExiting;
    private long rideExitStartMs;

    // Heal sparkle flash
    private long healFlashEndMs;

    // Location banner
    private String bannerText = "GOLDENROD CITY";
    private long bannerStartMs;

    // UI state
    private UiMode uiMode = UiMode.WORLD;
    private final List<List<String>> dialogPages = new ArrayList<>();
    private int dialogPageIdx;
    private long dialogPageStartMs;
    private Role postDialogRole;

    private MenuKind menuKind = MenuKind.START;
    private Role activeRole;
    private String menuTitle = "";
    private boolean menuWide;
    private String menuFooter = "";
    private List<MenuItem> menuItems = Collections.emptyList();
    private int menuSel;
    private int menuScroll;
    private Role savedRole;
    private int savedSel, savedScroll;
    private boolean catalogFromStart;
    private int savedStartSel;
    private boolean longPressHandled;

    // Pokégear WATCH radio screen state
    private final List<String> gearFilterPkgs = new ArrayList<>();
    private final List<String> gearFilterLabels = new ArrayList<>();
    private List<WatchNext.Item> gearItems = new ArrayList<>();
    private int gearFilterIdx = 0;
    private int gearSel = 0;
    private int gearScroll = 0;
    private boolean gearFromStart = false;

    final Tween curtain = new Tween();
    private final List<Object> drawSorted = new ArrayList<>();
    private final Runnable animPulse = new Runnable() {
        @Override
        public void run() {
            if (getVisibility() == VISIBLE && isAttachedToWindow()) {
                invalidate();
                postDelayed(this, 180L);
            }
        }
    };

    CrystalView(Context ctx, Theme.Host host, GbcSfx sfx, GbcTimeOfDay timeOfDay, Callbacks callbacks) {
        super(ctx);
        this.host = host;
        this.sfx = sfx;
        this.timeOfDay = timeOfDay;
        this.callbacks = callbacks;
        this.ui = new CrystalUi(ctx);
        this.prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        this.useShell = prefs.getBoolean(KEY_SHELL, true);
        this.useEthan = prefs.getBoolean(KEY_ETHAN, false);
        this.onBike = prefs.getBoolean(KEY_BIKE, false);
        this.timeMode = parseTimeMode(prefs.getString(KEY_TIME_MODE, GbcTimeOfDay.Mode.AUTO.name()));

        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bmpPaint.setDither(false);
        blendPaint.setFilterBitmap(false);
        blendPaint.setAntiAlias(false);
        blendPaint.setDither(false);
        fillPaint.setAntiAlias(false);
        fillPaint.setStyle(Paint.Style.FILL);

        ColorMatrix cm = new ColorMatrix(new float[]{
                0.76f, 0f, 0f, 0f, 0f,
                0f, 0.80f, 0f, 0f, 0f,
                0f, 0f, 0.96f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
        });
        nightSpriteFilter = new ColorMatrixColorFilter(cm);

        AssetManager am = ctx.getAssets();
        for (MapId id : MapId.values()) {
            mapBmps.put(id, CrystalUi.loadAssetBitmap(am, id.assetPath));
        }
        extNightBmp   = CrystalUi.loadAssetBitmap(am, "gbc/goldenrod_night.png");
        overDayBmp    = CrystalUi.loadAssetBitmap(am, "gbc/goldenrod_over_day.png");
        overNightBmp  = CrystalUi.loadAssetBitmap(am, "gbc/goldenrod_over_night.png");
        waterDayBmp   = CrystalUi.loadAssetBitmap(am, "gbc/water_day.png");
        waterNightBmp = CrystalUi.loadAssetBitmap(am, "gbc/water_night.png");
        trainBmp      = CrystalUi.loadAssetBitmap(am, "gbc/magnet_train.png");
        mtRideBgBmp   = CrystalUi.loadAssetBitmap(am, "gbc/mt_ride_bg.png");
        mtRideTrainBmp = CrystalUi.loadAssetBitmap(am, "gbc/mt_ride_train.png");
        mtWinKrisBmp  = CrystalUi.loadAssetBitmap(am, "gbc/mt_win_kris.png");
        mtWinEthanBmp = CrystalUi.loadAssetBitmap(am, "gbc/mt_win_ethan.png");
        krisBmp       = CrystalUi.loadAssetBitmap(am, "gbc/kris.png");
        ethanBmp      = CrystalUi.loadAssetBitmap(am, "gbc/ethan.png");
        npcsBmp       = CrystalUi.loadAssetBitmap(am, "gbc/npcs.png");

        curtain.set(0);
        bannerStartMs = SystemClock.uptimeMillis();
        setFocusable(true);
    }

    private static GbcTimeOfDay.Mode parseTimeMode(String raw) {
        try {
            return GbcTimeOfDay.Mode.valueOf(raw);
        } catch (Exception ignored) {
            return GbcTimeOfDay.Mode.AUTO;
        }
    }

    void release() {
        removeCallbacks(animPulse);
    }

    void resetBanner() {
        bannerText = curMap.bannerTitle;
        bannerStartMs = SystemClock.uptimeMillis();
        invalidate();
    }

    void onCatalogChanged() {
        if (uiMode == UiMode.MENU && menuKind == MenuKind.CATALOG && activeRole != null) {
            int prevSel = menuSel;
            openRoleMenu(activeRole);
            menuSel = Math.max(0, Math.min(prevSel, Math.max(0, menuItems.size() - 1)));
            clampScroll();
            invalidate();
        }
    }

    private void toggleShellFraming() {
        useShell = !useShell;
        prefs.edit().putBoolean(KEY_SHELL, useShell).apply();
        sfx.confirm();
        invalidate();
    }

    private void toggleBike() {
        if (curMap != MapId.EXT && !onBike) {
            startDialogue("Prof. Oak's words echoed... There's a time and place for everything! Step outside to ride.", null);
            return;
        }
        onBike = !onBike;
        prefs.edit().putBoolean(KEY_BIKE, onBike).apply();
        sfx.confirm();
        if (callbacks != null) callbacks.onMusicStateChanged(curMap, onBike, uiMode == UiMode.TRAIN_RIDE);
        if (uiMode == UiMode.WORLD) {
            startDialogue(onBike ? "Hopped onto the BICYCLE! Zoom around Goldenrod at 2x speed!"
                    : "Got off the BICYCLE and folded it neatly into the Bag.", null);
        } else {
            invalidate();
        }
    }

    private void cycleTimeMode() {
        timeMode = timeMode.next();
        prefs.edit().putString(KEY_TIME_MODE, timeMode.name()).apply();
        sfx.confirm();
        invalidate();
    }

    private void toggleTrainer() {
        useEthan = !useEthan;
        prefs.edit().putBoolean(KEY_ETHAN, useEthan).apply();
        sfx.confirm();
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(animPulse);
        postDelayed(animPulse, 180L);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(animPulse);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = SystemClock.uptimeMillis();
        boolean needsFastAnim = false;
        long stepDuration = (curMap == MapId.EXT && onBike) ? BIKE_STEP_MS : WALK_STEP_MS;

        if (pendingWarp != null) {
            needsFastAnim = true;
            long dt = now - warpPhaseStartMs;
            if (warpOut && dt >= WARP_FADE_MS) {
                executeWarp(pendingWarp);
                warpOut = false;
                warpPhaseStartMs = now;
            } else if (!warpOut && dt >= WARP_FADE_MS) {
                pendingWarp = null;
            }
        } else if (bouncing) {
            needsFastAnim = true;
            if (now - bounceStartMs >= BOUNCE_MS) {
                bouncing = false;
                playerX = bounceToX;
                playerY = bounceToY;
                moveFromX = playerX;
                moveFromY = playerY;
                playerDir = playerY < 12 ? GoldenrodMap.DIR_DOWN : GoldenrodMap.DIR_UP;
            }
        } else if (moving) {
            needsFastAnim = true;
            if (now - moveStartMs >= stepDuration) {
                finishStep(now);
            }
        }

        if (world.stepNpcs(curMap, playerX, playerY, moveFromX, moveFromY, moving,
                now, NPC_STEP_MS, uiMode != UiMode.WORLD || pendingWarp != null)) {
            needsFastAnim = true;
        }

        // Check Magnet Train animation & playful collision bounce off the tracks!
        boolean trainRunning = false;
        if (uiMode == UiMode.TRAIN_RIDE) {
            needsFastAnim = true;
            if (rideExiting && now - rideExitStartMs >= RIDE_EXIT_MS) {
                finishTrainRide(now);
            }
        } else if (curMap == MapId.EXT) {
            long cyc = (now - trainEpochMs) % (TRAIN_HALF_CYCLE * 2L);
            long phaseDt = cyc % TRAIN_HALF_CYCLE;
            if (phaseDt < TRAIN_RUN_MS) {
                trainRunning = true;
                needsFastAnim = true;
                if (!bouncing && pendingWarp == null) {
                    checkTrainBounce(now, stepDuration);
                }
            }
        }

        GbcTimeOfDay.Snapshot tod = timeOfDay.evaluate(timeMode);
        if (now < healFlashEndMs) needsFastAnim = true;

        if (useShell) {
            renderGameFrame(lcdCanvas, GbcShell.LCD_W, GbcShell.LCD_H, now, stepDuration, tod, trainRunning);
            shell.draw(canvas, w, h, lcdBitmap, tod.nightBlend);
        } else {
            canvas.drawColor(Color.BLACK);
            float scale = Math.min((float) w / WIDE_W, (float) h / WIDE_H);
            float ox = (w - WIDE_W * scale) * 0.5f;
            float oy = (h - WIDE_H * scale) * 0.5f;
            canvas.save();
            canvas.translate(ox, oy);
            canvas.scale(scale, scale);
            canvas.clipRect(0, 0, WIDE_W, WIDE_H);
            renderGameFrame(canvas, WIDE_W, WIDE_H, now, stepDuration, tod, trainRunning);
            canvas.restore();
        }

        boolean curtainMoving = curtain.step(now);
        if (curtain.value > 0.004f) {
            fillPaint.setColor(Color.argb(Math.round(curtain.value * 255f), 0, 0, 0));
            canvas.drawRect(0, 0, w, h, fillPaint);
        }

        if (uiMode == UiMode.DIALOGUE || needsFastAnim || curtainMoving || now - bannerStartMs < 3200L) {
            postInvalidateOnAnimation();
        }
    }

    private void renderGameFrame(Canvas c, int sw, int sh, long now, long stepDuration,
                                 GbcTimeOfDay.Snapshot tod, boolean trainRunning) {
        if (uiMode == UiMode.TRAIN_RIDE) {
            renderTrainRideFrame(c, sw, sh, now, tod);
            return;
        }
        c.drawColor(Color.BLACK);

        Bitmap mapBmp = mapBmps.get(curMap);
        int mapW = curMap.cols * TILE;
        int mapH = curMap.rows * TILE;

        float frac = moving ? Math.min(1f, (now - moveStartMs) / (float) stepDuration) : 1f;
        float pxPx;
        float pyPx;
        float bounceT = 0f;
        if (bouncing) {
            bounceT = Math.min(1f, (now - bounceStartMs) / (float) BOUNCE_MS);
            pxPx = bounceFromPxX + (bounceToX * TILE - bounceFromPxX) * bounceT;
            pyPx = bounceFromPxY + (bounceToY * TILE - bounceFromPxY) * bounceT;
        } else {
            pxPx = moving ? (moveFromX + (playerX - moveFromX) * frac) * TILE : playerX * TILE;
            pyPx = moving ? (moveFromY + (playerY - moveFromY) * frac) * TILE : playerY * TILE;
        }

        int camX = Math.round(pxPx + TILE * 0.5f - sw * 0.5f);
        int camY = Math.round(pyPx + TILE * 0.5f - sh * 0.5f);
        if (mapW <= sw) camX = -(sw - mapW) / 2;
        else camX = Math.max(0, Math.min(mapW - sw, camX));
        if (mapH <= sh) camY = -(sh - mapH) / 2;
        else camY = Math.max(0, Math.min(mapH - sh, camY));

        c.save();
        c.translate(-camX, -camY);

        // 1. Base map (Day + smooth Night crossfade on EXT)
        c.drawBitmap(mapBmp, 0, 0, bmpPaint);
        if (curMap == MapId.EXT && tod.nightBlend > 0.01f) {
            blendPaint.setAlpha(Math.round(tod.nightBlend * 255f));
            c.drawBitmap(extNightBmp, 0, 0, blendPaint);
            blendPaint.setAlpha(255);
        }

        // 2. Animated Goldenrod Harbor water tiles (only pure '~' water cells from ROM collision)
        if (curMap == MapId.EXT) {
            int wf = (int) ((now / 420L) & 3);
            srcR.set(wf * TILE, 0, (wf + 1) * TILE, TILE);
            for (int y = 0; y < curMap.rows; y++) {
                int py = y * TILE;
                if (py + TILE < camY || py > camY + sh) continue;
                for (int x = 0; x < 7; x++) {
                    if (!world.isWater(curMap, x, y)) continue;
                    int px = x * TILE;
                    if (px + TILE < camX || px > camX + sw) continue;
                    dstR.set(px, py, px + TILE, py + TILE);
                    c.drawBitmap(waterDayBmp, srcR, dstR, bmpPaint);
                    if (tod.nightBlend > 0.01f) {
                        blendPaint.setAlpha(Math.round(tod.nightBlend * 255f));
                        c.drawBitmap(waterNightBmp, srcR, dstR, blendPaint);
                        blendPaint.setAlpha(255);
                    }
                }
            }
        }

        // 3. Y-sorted NPCs & Player (subtle cool night tint on EXT when dark)
        boolean tintActors = (curMap == MapId.EXT && tod.nightBlend > 0.55f);
        bmpPaint.setColorFilter(tintActors ? nightSpriteFilter : null);

        drawSorted.clear();
        if (!bouncing) drawSorted.add(this);
        for (Npc n : world.npcs) {
            if (n.map == curMap) drawSorted.add(n);
        }
        Collections.sort(drawSorted, Comparator.comparingDouble(o -> {
            if (o == this) return pyPx;
            Npc n = (Npc) o;
            if (!n.moving) return n.y * TILE;
            float nf = Math.min(1f, (now - n.moveStartMs) / (float) NPC_STEP_MS);
            return (n.fromY + (n.y - n.fromY) * nf) * TILE;
        }));

        for (Object o : drawSorted) {
            if (o == this) {
                drawPlayer(c, Math.round(pxPx), Math.round(pyPx), frac, 0f, false);
            } else {
                drawNpc(c, (Npc) o, now);
            }
        }
        bmpPaint.setColorFilter(null);

        // 4. Periodic Bullet / Magnet Train gliding out of Magnet Train Station across Goldenrod!
        if (curMap == MapId.EXT && trainRunning) {
            drawMagnetTrain(c, now, camX, sw, tod.nightBlend);
        }

        // 4b. When bounced off the tracks by the train, draw airborne spinning trainer on top!
        if (bouncing) {
            bmpPaint.setColorFilter(tintActors ? nightSpriteFilter : null);
            drawPlayer(c, Math.round(pxPx), Math.round(pyPx), 0f, bounceT, true);
            bmpPaint.setColorFilter(null);
        }

        // 5. Train occlusion mask (Magnet Train Station facade & foreground house roof south of tracks)
        if (curMap == MapId.EXT) {
            c.drawBitmap(overDayBmp, 0, 0, bmpPaint);
            if (tod.nightBlend > 0.01f) {
                blendPaint.setAlpha(Math.round(tod.nightBlend * 255f));
                c.drawBitmap(overNightBmp, 0, 0, blendPaint);
                blendPaint.setAlpha(255);
            }
        }

        c.restore();

        // 6. Dawn / Dusk warm atmospheric tint (EXT only)
        if (curMap == MapId.EXT && tod.tintColor != 0) {
            fillPaint.setColor(tod.tintColor);
            c.drawRect(0, 0, sw, sh, fillPaint);
        }

        // Heal sparkle flash inside Pokemon Center
        if (now < healFlashEndMs) {
            float ft = (healFlashEndMs - now) / 650f;
            float pulse = (float) Math.abs(Math.sin(ft * Math.PI * 3.0));
            fillPaint.setColor(Color.argb(Math.round(pulse * 120f), 255, 255, 220));
            c.drawRect(0, 0, sw, sh, fillPaint);
        }

        // 7. Crystal UI overlays
        if (uiMode == UiMode.DIALOGUE) {
            List<String> page = dialogPages.get(dialogPageIdx);
            int totalChars = 0;
            for (String s : page) totalChars += s.length();
            int revealed = (int) Math.min(totalChars, (now - dialogPageStartMs) / TYPEWRITER_CHAR_MS);
            ui.drawDialogue(c, sw, sh, page, revealed, revealed >= totalChars, now);
        } else if (uiMode == UiMode.MENU) {
            ui.drawMenu(c, sw, sh, menuTitle, menuItems, menuSel, menuScroll, menuWide, menuFooter);
        } else if (uiMode == UiMode.POKEGEAR) {
            String filt = gearFilterIdx >= 0 && gearFilterIdx < gearFilterLabels.size()
                    ? gearFilterLabels.get(gearFilterIdx) : "ALL";
            ui.drawPokeGear(c, sw, sh, gearItems, gearSel, gearScroll, filt, host.watchNext());
        } else {
            ui.drawHintPill(c, sw, sh, computeContextHint(sw));
        }

        // Slide-in area banner
        long bAge = now - bannerStartMs;
        if (bAge < 2900L && uiMode != UiMode.MENU) {
            float alpha = bAge < 260L ? (bAge / 260f)
                    : (bAge > 2400L ? Math.max(0f, 1f - (bAge - 2400L) / 500f) : 1f);
            String tag = curMap == MapId.EXT ? ("[" + tod.phase.shortName + "]") : "";
            ui.drawLocationBanner(c, sw, bannerText, tag, alpha);
        }

        // Warp fade curtain
        if (pendingWarp != null) {
            float wt = Math.min(1f, (now - warpPhaseStartMs) / (float) WARP_FADE_MS);
            float wa = warpOut ? wt : (1f - wt);
            fillPaint.setColor(Color.argb(Math.round(wa * 255f), 0, 0, 0));
            c.drawRect(0, 0, sw, sh, fillPaint);
        }
    }

    private int getTrainLeftX(long now) {
        long elapsed = now - trainEpochMs;
        long halfIdx = elapsed / TRAIN_HALF_CYCLE;
        long phaseDt = elapsed % TRAIN_HALF_CYCLE;
        if (phaseDt >= TRAIN_RUN_MS) return Integer.MIN_VALUE;
        float t = phaseDt / (float) TRAIN_RUN_MS;
        boolean eastbound = (halfIdx % 2L) == 0L;
        int mapW = curMap.cols * TILE;
        int tw = trainBmp.getWidth();
        int startX = 14 * TILE - tw;
        int endX = mapW + 24;
        return eastbound
                ? Math.round(startX + t * (endX - startX))
                : Math.round(endX - t * (endX - startX));
    }

    private boolean isBlockedByTrain(int tileX, int tileY, long now) {
        if (curMap != MapId.EXT || (tileY != 12 && tileY != 13)) return false;
        int tx = getTrainLeftX(now);
        if (tx == Integer.MIN_VALUE) return false;
        int tw = trainBmp.getWidth();
        int px = tileX * TILE;
        return px + TILE > tx + 4 && px < tx + tw - 4;
    }

    private void checkTrainBounce(long now, long stepDuration) {
        int tx = getTrainLeftX(now);
        if (tx == Integer.MIN_VALUE) return;
        int tw = trainBmp.getWidth();

        float frac = moving ? Math.min(1f, (now - moveStartMs) / (float) stepDuration) : 1f;
        float pxPx = moving ? (moveFromX + (playerX - moveFromX) * frac) * TILE : playerX * TILE;
        float pyPx = moving ? (moveFromY + (playerY - moveFromY) * frac) * TILE : playerY * TILE;

        // Track footprint is rows 12..13 (pyPx + 14 > 12*16 && pyPx + 2 < 14*16)
        boolean onTrackY = (pyPx + TILE - 2 > 12 * TILE) && (pyPx + 2 < 14 * TILE);
        boolean hitsTrainX = (pxPx + TILE > tx - 2) && (pxPx < tx + tw + 2);
        if (!onTrackY || !hitsTrainX) return;

        // Choose safe landing tile clear of the tracks (north if on row 12, south if on row 13)
        int curTileX = Math.max(18, Math.min(21, Math.round(pxPx / TILE)));
        boolean bounceNorth = (pyPx + TILE * 0.5f) < (13 * TILE);
        int[] yPrefs = bounceNorth ? new int[]{10, 11, 14, 15} : new int[]{15, 14, 10, 11};
        int[] xOffsets = {0, -1, 1, -2, 2};
        int landX = curTileX;
        int landY = bounceNorth ? 10 : 15;
        outer:
        for (int ty : yPrefs) {
            for (int dx : xOffsets) {
                int candX = curTileX + dx;
                if (world.isWalkable(MapId.EXT, candX, ty)) {
                    landX = candX;
                    landY = ty;
                    break outer;
                }
            }
        }

        moving = false;
        heldDir = -1;
        bouncing = true;
        bounceStartMs = now;
        bounceFromPxX = pxPx;
        bounceFromPxY = pyPx;
        bounceToX = landX;
        bounceToY = landY;
        playerX = landX;
        playerY = landY;
        moveFromX = landX;
        moveFromY = landY;
        sfx.bump();
    }

    private void drawMagnetTrain(Canvas c, long now, int camX, int sw, float nightBlend) {
        long elapsed = now - trainEpochMs;
        long halfIdx = elapsed / TRAIN_HALF_CYCLE;
        long phaseDt = elapsed % TRAIN_HALF_CYCLE;
        if (phaseDt >= TRAIN_RUN_MS) return;

        boolean eastbound = (halfIdx % 2L) == 0L;
        int tw = trainBmp.getWidth();
        int th = trainBmp.getHeight();
        int tx = getTrainLeftX(now);
        if (tx == Integer.MIN_VALUE) return;
        int ty = 12 * TILE - 4;

        // Play subtle train whoosh once per pass when train enters camera view
        if (lastTrainCycleSound != halfIdx && tx + tw > Math.max(camX, 14 * TILE) && tx < camX + sw) {
            lastTrainCycleSound = halfIdx;
            sfx.train();
        }

        // Soft shadow right under the Magnet Train on the rail bed
        fillPaint.setColor(Color.argb(95, 0, 0, 0));
        c.drawRect(tx + 8, ty + th - 3, tx + tw - 8, ty + th + 2, fillPaint);

        c.save();
        if (!eastbound) {
            c.scale(-1f, 1f, tx + tw * 0.5f, ty + th * 0.5f);
        }
        bmpPaint.setColorFilter(nightBlend > 0.55f ? nightSpriteFilter : null);
        c.drawBitmap(trainBmp, tx, ty, bmpPaint);
        bmpPaint.setColorFilter(null);

        // Glowing warm passenger window bar at night!
        if (nightBlend > 0.35f) {
            fillPaint.setColor(Color.argb(Math.round(nightBlend * 185f), 255, 232, 120));
            c.drawRect(tx + 56, ty + 18, tx + 104, ty + 22, fillPaint);
        }
        c.restore();
    }

    private void drawPlayer(Canvas c, int px, int py, float moveFrac, float bounceT, boolean isAirborne) {
        Bitmap sheet = useEthan ? ethanBmp : krisBmp;
        int row = (curMap == MapId.EXT && onBike) ? 1 : 0;
        int hopY = 0;
        int dir = playerDir;
        boolean stepping = moving && moveFrac >= 0.16f && moveFrac <= 0.84f;
        if (isAirborne) {
            hopY = -Math.round((float) Math.sin(bounceT * Math.PI) * 18f);
            int[] spinDirs = {GoldenrodMap.DIR_DOWN, GoldenrodMap.DIR_LEFT, GoldenrodMap.DIR_UP, GoldenrodMap.DIR_RIGHT};
            dir = spinDirs[((int) (bounceT * 7f)) & 3];
            stepping = false;
            // Ground shadow directly beneath airborne trainer
            fillPaint.setColor(0x88000000);
            c.drawOval(px + 2, py + TILE - 5, px + TILE - 2, py + TILE - 1, fillPaint);
        }
        int col = spriteCol(dir, stepping, stepParity);
        srcR.set(col * TILE, row * TILE, (col + 1) * TILE, (row + 1) * TILE);
        dstR.set(px, py - 2 + hopY, px + TILE, py + TILE - 2 + hopY);
        c.drawBitmap(sheet, srcR, dstR, bmpPaint);

        // Classic Pokemon [!] surprise box popping above trainer while bounced off the tracks!
        if (isAirborne && bounceT < 0.85f) {
            int bx = px + 3;
            int by = py - 14 + hopY;
            fillPaint.setColor(0xFF181818);
            c.drawRect(bx, by, bx + 10, by + 11, fillPaint);
            fillPaint.setColor(0xFFF8F8F8);
            c.drawRect(bx + 1, by + 1, bx + 9, by + 10, fillPaint);
            fillPaint.setColor(0xFFE02020);
            c.drawRect(bx + 4, by + 2, bx + 6, by + 6, fillPaint);
            c.drawRect(bx + 4, by + 7, bx + 6, by + 9, fillPaint);
        }
    }

    private void drawNpc(Canvas c, Npc n, long now) {
        float nf = n.moving ? Math.min(1f, (now - n.moveStartMs) / (float) NPC_STEP_MS) : 1f;
        int nx = Math.round(n.moving ? (n.fromX + (n.x - n.fromX) * nf) * TILE : n.x * TILE);
        int ny = Math.round(n.moving ? (n.fromY + (n.y - n.fromY) * nf) * TILE : n.y * TILE);
        int col = spriteCol(n.dir, n.moving && nf >= 0.16f && nf <= 0.84f, n.stepParity);
        srcR.set(col * TILE, n.spriteRow * TILE, (col + 1) * TILE, (n.spriteRow + 1) * TILE);
        dstR.set(nx, ny - 2, nx + TILE, ny + TILE - 2);
        c.drawBitmap(npcsBmp, srcR, dstR, bmpPaint);
    }

    private static int spriteCol(int dir, boolean stepping, boolean parity) {
        // Crystal Characters (Overworld).png: 1 = Down stand, 0/2 = Down walk; 4 = Up stand, 3/5 = Up walk;
        // 6 = Left stand, 7 = Left walk; 8 = Right stand, 9 = Right walk.
        if (dir == GoldenrodMap.DIR_DOWN) return stepping ? (parity ? 0 : 2) : 1;
        if (dir == GoldenrodMap.DIR_UP) return stepping ? (parity ? 3 : 5) : 4;
        if (dir == GoldenrodMap.DIR_LEFT) return stepping ? 7 : 6;
        return stepping ? 9 : 8;
    }

    private String computeContextHint(int sw) {
        Npc npc = world.interactNpc(curMap, playerX, playerY, playerDir);
        if (npc != null) {
            return sw <= 160 ? ("A:" + npc.name) : ("OK: Talk to " + npc.name + "  Menu: Start");
        }
        int tx = playerX + GoldenrodMap.DX[playerDir];
        int ty = playerY + GoldenrodMap.DY[playerDir];
        Sign sign = world.signAt(curMap, tx, ty);
        if (sign != null) {
            return sw <= 160 ? "A:Read  B:Menu" : "OK: Read   Menu/Back: Start";
        }
        return sw <= 160 ? "B/Menu: Start" : "Walk: D-Pad  Menu: Start  LB/Q: Shell";
    }

    // ------------------------------------------------------------------------- Input handling

    boolean handleKey(KeyEvent e) {
        int k = e.getKeyCode();
        int action = e.getAction();
        updateShellButtons(k, action == KeyEvent.ACTION_DOWN);

        if (action == KeyEvent.ACTION_UP) {
            int dir = dirFromKey(k);
            if (dir != -1 && dir == heldDir) heldDir = -1;
            if (isOkKey(k)) longPressHandled = false;
            invalidate();
            return dir != -1 || isOkKey(k) || isBackKey(k) || isMenuKey(k) || k == KeyEvent.KEYCODE_BUTTON_L1;
        }
        if (action != KeyEvent.ACTION_DOWN) return false;

        if (pendingWarp != null || bouncing) return true;

        // Quick gameplay shell framing toggle via LB / Q (persisted!)
        if (k == KeyEvent.KEYCODE_BUTTON_L1 && e.getRepeatCount() == 0 && uiMode == UiMode.WORLD) {
            toggleShellFraming();
            return true;
        }

        if (uiMode == UiMode.TRAIN_RIDE) {
            if (!rideExiting && e.getRepeatCount() == 0) {
                rideExiting = true;
                rideExitStartMs = SystemClock.uptimeMillis();
                sfx.train();
                invalidate();
            }
            return true;
        }

        if (uiMode == UiMode.DIALOGUE) {
            if (e.getRepeatCount() == 0 && (isOkKey(k) || isBackKey(k))) {
                advanceDialogue(isBackKey(k));
            }
            return true;
        }

        if (uiMode == UiMode.MENU) {
            return handleMenuKey(e);
        }

        if (uiMode == UiMode.POKEGEAR) {
            return handlePokeGearKey(e);
        }

        // WORLD mode
        int dir = dirFromKey(k);
        if (dir != -1) {
            heldDir = dir;
            if (!moving && e.getRepeatCount() == 0) {
                tryStartStep(dir, SystemClock.uptimeMillis());
            } else {
                invalidate();
            }
            return true;
        }

        if (e.getRepeatCount() > 0) return true;

        if (isOkKey(k)) {
            interactFacing();
            return true;
        }

        if (isMenuKey(k) || isBackKey(k)) {
            openStartMenu();
            return true;
        }

        return false;
    }

    private void updateShellButtons(int k, boolean down) {
        int d = dirFromKey(k);
        if (d != -1) {
            if (down) shell.pressedDir = d;
            else if (shell.pressedDir == d) shell.pressedDir = -1;
        } else if (isOkKey(k)) {
            shell.pressedA = down;
        } else if (isBackKey(k)) {
            shell.pressedB = down;
        } else if (isMenuKey(k)) {
            shell.pressedStart = down;
        }
    }

    private void tryStartStep(int dir, long now) {
        if (bouncing) return;
        playerDir = dir;
        int nx = playerX + GoldenrodMap.DX[dir];
        int ny = playerY + GoldenrodMap.DY[dir];

        if (isBlockedByTrain(nx, ny, now)) {
            if (now - lastBumpMs > 340L) {
                lastBumpMs = now;
                sfx.bump();
            }
            invalidate();
            return;
        }

        Warp directWarp = world.warpAt(curMap, nx, ny);
        Sign doorSign = (directWarp == null) ? world.signAt(curMap, nx, ny) : null;
        if (doorSign != null && !world.isTileSolid(curMap, nx, ny)) {
            // Specialty walkable door (Bike Shop, Game Corner, Flower Shop, Name Rater, Bill's House)
            sfx.door();
            startDialogue(doorSign.text, doorSign.role);
            return;
        }
        if (directWarp != null || world.isWalkable(curMap, nx, ny)) {
            moveFromX = playerX;
            moveFromY = playerY;
            playerX = nx;
            playerY = ny;
            moving = true;
            moveStartMs = now;
            stepParity = !stepParity;
            invalidate();
        } else {
            if (now - lastBumpMs > 380L) {
                lastBumpMs = now;
                sfx.bump();
            }
            invalidate();
        }
    }

    private void finishStep(long now) {
        moving = false;
        Warp w = world.warpAt(curMap, playerX, playerY);
        if (w != null) {
            startWarp(w, now);
            return;
        }
        if (heldDir != -1 && uiMode == UiMode.WORLD) {
            tryStartStep(heldDir, now);
        }
    }

    private void startWarp(Warp w, long now) {
        heldDir = -1;
        moving = false;
        pendingWarp = w;
        warpOut = true;
        warpPhaseStartMs = now;
        if (w.dstMap == MapId.EXT && curMap != MapId.EXT) {
            sfx.exit();
        } else {
            sfx.door();
        }
        invalidate();
    }

    private void executeWarp(Warp w) {
        curMap = w.dstMap;
        playerX = w.dstX;
        playerY = w.dstY;
        moveFromX = w.dstX;
        moveFromY = w.dstY;
        playerDir = w.dstDir;
        if (curMap != MapId.EXT && onBike) {
            onBike = false;
        }
        resetBanner();
        if (callbacks != null) callbacks.onMusicStateChanged(curMap, onBike, uiMode == UiMode.TRAIN_RIDE);
    }

    MapId currentMap() {
        return curMap;
    }

    boolean isOnBike() {
        return onBike;
    }

    boolean isRidingTrain() {
        return uiMode == UiMode.TRAIN_RIDE;
    }

    private void startTrainRide(long now) {
        heldDir = -1;
        moving = false;
        bouncing = false;
        uiMode = UiMode.TRAIN_RIDE;
        rideStartMs = now;
        rideExiting = false;
        sfx.train();
        if (callbacks != null) callbacks.onMusicStateChanged(curMap, onBike, true);
        invalidate();
    }

    private void finishTrainRide(long now) {
        rideExiting = false;
        uiMode = UiMode.WORLD;
        curMap = MapId.STATION;
        playerX = 8;
        playerY = 6;
        moveFromX = 8;
        moveFromY = 6;
        playerDir = GoldenrodMap.DIR_DOWN;
        resetBanner();
        if (callbacks != null) callbacks.onMusicStateChanged(curMap, onBike, false);
        invalidate();
    }

    private void renderTrainRideFrame(Canvas c, int sw, int sh, long now, GbcTimeOfDay.Snapshot tod) {
        c.drawColor(Color.BLACK);
        long dt = Math.max(0L, now - rideStartMs);
        int bgW = mtRideBgBmp.getWidth();
        int bgH = mtRideBgBmp.getHeight();
        int oy = (sh - bgH) / 2;

        // Scroll trees & fences right-to-left at authentic GBC Magnet Train speed (4px per 60Hz frame = 240 px/s)
        int scrollX = (int) ((dt * 240L) / 1000L) % 16;

        // Draw scrolling top trees/fence (y=0..48), static rail bed (y=48..96), scrolling bottom fence/trees (y=96..144)
        for (int x = -scrollX; x < sw; x += bgW) {
            srcR.set(0, 0, bgW, 48);
            dstR.set(x, oy, x + bgW, oy + 48);
            c.drawBitmap(mtRideBgBmp, srcR, dstR, bmpPaint);

            srcR.set(0, 96, bgW, 144);
            dstR.set(x, oy + 96, x + bgW, oy + 144);
            c.drawBitmap(mtRideBgBmp, srcR, dstR, bmpPaint);
        }
        // Static middle track bed tiled cleanly across sw
        for (int x = 0; x < sw; x += bgW) {
            srcR.set(0, 48, bgW, 96);
            dstR.set(x, oy + 48, x + bgW, oy + 96);
            c.drawBitmap(mtRideBgBmp, srcR, dstR, bmpPaint);
        }
        // Fill any top/bottom margin in widescreen (180px tall vs 144px scene) with scrolling foliage rows
        if (oy > 0) {
            for (int x = -scrollX; x < sw; x += bgW) {
                srcR.set(0, 0, bgW, Math.min(32, oy));
                dstR.set(x, 0, x + bgW, oy);
                c.drawBitmap(mtRideBgBmp, srcR, dstR, bmpPaint);

                srcR.set(0, 144 - Math.min(32, sh - oy - bgH), bgW, 144);
                dstR.set(x, oy + bgH, x + bgW, sh);
                c.drawBitmap(mtRideBgBmp, srcR, dstR, bmpPaint);
            }
        }

        // Train position: glides smoothly in from left -> rides smoothly at center forever -> exits right when button pressed
        int tw = mtRideTrainBmp.getWidth();
        int th = mtRideTrainBmp.getHeight();
        int centerX = (sw - tw) / 2;
        int tx;
        if (rideExiting) {
            float et = Math.min(1f, (now - rideExitStartMs) / (float) RIDE_EXIT_MS);
            float ease = et * et;
            tx = Math.round(centerX + ease * (sw + 32 - centerX));
        } else if (dt < RIDE_ENTER_MS) {
            float it = dt / (float) RIDE_ENTER_MS;
            float ease = 1f - (1f - it) * (1f - it);
            tx = Math.round(-tw + ease * (centerX + tw));
        } else {
            tx = centerX;
        }
        // Subtle 1px rhythmic rail rumble
        int rumbleY = ((dt / 140L) % 2L == 0L) ? 0 : 1;
        int ty = oy + 48 + rumbleY;

        c.drawBitmap(mtRideTrainBmp, tx, ty, bmpPaint);

        // Draw Kris or Ethan peeking out the center passenger window (2-frame gentle head bob!)
        Bitmap winBmp = useEthan ? mtWinEthanBmp : mtWinKrisBmp;
        int wf = (int) ((dt / 240L) & 1);
        srcR.set(0, wf * 8, 48, wf * 8 + 8);
        dstR.set(tx + 56, ty + 15, tx + 104, ty + 23);
        c.drawBitmap(winBmp, srcR, dstR, bmpPaint);

        // Subtle atmospheric dusk/night tint if riding at night
        if (tod.tintColor != 0) {
            fillPaint.setColor(tod.tintColor);
            c.drawRect(0, 0, sw, sh, fillPaint);
        }

        // Subtle hint pill for the first 4 seconds so the user knows any button returns to Goldenrod
        if (!rideExiting && dt > 600L && dt < 4800L) {
            ui.drawHintPill(c, sw, sh, sw <= 160 ? "Any key: Return" : "Press any button to return to Goldenrod");
        }

        // Smooth fade-in on departure & fade-out on return to station
        float fadeA = 0f;
        if (dt < 220L) {
            fadeA = 1f - dt / 220f;
        } else if (rideExiting && now - rideExitStartMs > RIDE_EXIT_MS - 240L) {
            fadeA = Math.min(1f, (now - rideExitStartMs - (RIDE_EXIT_MS - 240L)) / 240f);
        }
        if (fadeA > 0.01f) {
            fillPaint.setColor(Color.argb(Math.round(fadeA * 255f), 0, 0, 0));
            c.drawRect(0, 0, sw, sh, fillPaint);
        }
    }

    private void interactFacing() {
        Npc npc = world.interactNpc(curMap, playerX, playerY, playerDir);
        if (npc != null) {
            if (npc.moving) {
                npc.moving = false;
                npc.fromX = npc.x;
                npc.fromY = npc.y;
            }
            if (!npc.talksOverCounter) {
                npc.dir = oppositeDir(playerDir);
            }
            sfx.confirm();
            startDialogue(npc.name + ": " + npc.dialogue, npc.role);
            return;
        }
        int tx = playerX + GoldenrodMap.DX[playerDir];
        int ty = playerY + GoldenrodMap.DY[playerDir];
        Sign sign = world.signAt(curMap, tx, ty);
        if (sign != null) {
            if (curMap == MapId.PC && sign.role == Role.APPS) {
                sfx.pcOn();
            } else {
                sfx.confirm();
            }
            startDialogue(sign.text, sign.role);
            return;
        }
        Warp w = world.warpAt(curMap, tx, ty);
        if (w != null) {
            startWarp(w, SystemClock.uptimeMillis());
        }
    }

    // ------------------------------------------------------------------------- Dialogue

    private void startDialogue(String text, Role followUpRole) {
        heldDir = -1;
        postDialogRole = followUpRole;
        dialogPages.clear();
        int maxCols = useShell ? 18 : 36;
        List<String> wrapped = ui.wrapText(text, maxCols);
        for (int i = 0; i < wrapped.size(); i += 2) {
            List<String> page = new ArrayList<>(2);
            page.add(wrapped.get(i));
            if (i + 1 < wrapped.size()) page.add(wrapped.get(i + 1));
            dialogPages.add(page);
        }
        if (dialogPages.isEmpty()) dialogPages.add(Collections.singletonList(""));
        dialogPageIdx = 0;
        dialogPageStartMs = SystemClock.uptimeMillis();
        uiMode = UiMode.DIALOGUE;
        invalidate();
    }

    private void advanceDialogue(boolean cancelEarly) {
        List<String> page = dialogPages.get(dialogPageIdx);
        int totalChars = 0;
        for (String s : page) totalChars += s.length();
        long now = SystemClock.uptimeMillis();
        int revealed = (int) ((now - dialogPageStartMs) / TYPEWRITER_CHAR_MS);

        if (!cancelEarly && revealed < totalChars) {
            dialogPageStartMs = now - totalChars * TYPEWRITER_CHAR_MS - 10L;
            invalidate();
            return;
        }

        if (!cancelEarly && dialogPageIdx + 1 < dialogPages.size()) {
            dialogPageIdx++;
            dialogPageStartMs = now;
            sfx.blip();
            invalidate();
            return;
        }

        Role nextRole = cancelEarly ? null : postDialogRole;
        postDialogRole = null;
        if (nextRole == Role.HEAL) {
            sfx.heal();
            healFlashEndMs = SystemClock.uptimeMillis() + 650L;
            uiMode = UiMode.WORLD;
            startDialogue("Your team is fighting fit! We hope to see you again!", null);
        } else if (nextRole == Role.BIKE) {
            uiMode = UiMode.WORLD;
            toggleBike();
        } else if (nextRole == Role.CYCLE_TIME) {
            uiMode = UiMode.WORLD;
            cycleTimeMode();
        } else if (nextRole == Role.TOGGLE_TRAINER) {
            uiMode = UiMode.WORLD;
            toggleTrainer();
        } else if (nextRole == Role.TOGGLE_SHELL) {
            uiMode = UiMode.WORLD;
            toggleShellFraming();
        } else if (nextRole == Role.TRAIN_RIDE) {
            startTrainRide(SystemClock.uptimeMillis());
        } else if (nextRole != null) {
            sfx.confirm();
            catalogFromStart = false;
            openRoleMenu(nextRole);
        } else {
            uiMode = UiMode.WORLD;
            invalidate();
        }
    }

    // ------------------------------------------------------------------------- Menus

    private void openStartMenu() {
        heldDir = -1;
        sfx.start();
        menuKind = MenuKind.START;
        activeRole = null;
        catalogFromStart = false;
        menuTitle = curMap == MapId.EXT ? "GOLDENROD" : curMap.bannerTitle;
        menuWide = false;
        menuFooter = "OK: Open   Back: Close";
        List<MenuItem> items = new ArrayList<>();
        WatchNext wn = host.watchNext();
        if (wn != null && !wn.isEmpty()) {
            items.add(new MenuItem("POKEGEAR", String.valueOf(wn.all().size()), null, new SpecialPayload("open_pokegear")));
        }
        items.add(new MenuItem("THEMES", "", null, Role.THEMES));
        items.add(new MenuItem("APPS", "", null, Role.APPS));
        items.add(new MenuItem("GAMES", "", null, Role.GAMES));
        items.add(new MenuItem("MEDIA & TV", "", null, Role.MEDIA));
        items.add(new MenuItem("INPUTS", "", null, Role.INPUTS));
        items.add(new MenuItem("SETTINGS", "", null, Role.SETTINGS));
        items.add(new MenuItem("SHELL", useShell ? "GBC" : "WIDE", null, new SpecialPayload("toggle_shell")));
        items.add(new MenuItem("BIKE", onBike ? "ON" : "OFF", null, new SpecialPayload("toggle_bike")));
        items.add(new MenuItem("TIME", timeMode.label, null, new SpecialPayload("cycle_time")));
        items.add(new MenuItem("TRAINER", useEthan ? "ETHAN" : "KRIS", null, new SpecialPayload("toggle_trainer")));
        items.add(new MenuItem("SORT", host.appSort().shortLabel, null, new SpecialPayload("cycle_sort")));
        items.add(new MenuItem("POKECENTER", "", null, new SpecialPayload("warp_pc")));
        items.add(new MenuItem("DEPT STORE", "", null, new SpecialPayload("warp_dept")));
        items.add(new MenuItem("RADIO", "", null, new SpecialPayload("warp_radio")));
        items.add(new MenuItem("GYM", "", null, new SpecialPayload("warp_gym")));
        items.add(new MenuItem("STATION", "", null, new SpecialPayload("warp_station")));
        if (curMap != MapId.EXT) {
            items.add(new MenuItem("GOLDENROD", "", null, new SpecialPayload("warp_city")));
        }
        items.add(new MenuItem("REPLAY INTRO", "", null, new SpecialPayload("replay_intro")));
        menuItems = items;
        menuSel = 0;
        menuScroll = 0;
        uiMode = UiMode.MENU;
        invalidate();
    }

    private void openRoleMenu(Role role) {
        heldDir = -1;
        menuKind = MenuKind.CATALOG;
        activeRole = role;
        menuWide = true;
        menuFooter = "";
        List<MenuItem> items = new ArrayList<>();
        Catalog cat = host.catalog();

        switch (role) {
            case APPS:
                menuTitle = "TV APPS";
                addAppsToList(items, cat.apps, null, false);
                menuFooter = items.isEmpty() ? "" : "OK: Open   Menu: Options";
                break;
            case GAMES:
                menuTitle = "GAMES";
                addAppsToList(items, cat.apps, Catalog.Kind.GAME, true);
                menuFooter = items.isEmpty() ? "Open Play Store for games" : "OK: Launch   Menu: Options";
                break;
            case MEDIA:
                menuTitle = "MEDIA & TV";
                if (host.watchNext() != null && !host.watchNext().isEmpty()) {
                    items.add(new MenuItem("Pokegear: Watch", String.valueOf(host.watchNext().all().size()), null, new SpecialPayload("open_pokegear")));
                }
                if (cat.liveTv != null) {
                    items.add(new MenuItem("Live TV", "LIVE", null, new IntentPayload(cat.liveTv, cat.liveTvFallbackPkg)));
                }
                for (Catalog.App app : cat.apps) {
                    if (host.hiddenApps().contains(app.pkg)) continue;
                    if (app.kind == Catalog.Kind.VIDEO || app.kind == Catalog.Kind.MUSIC) {
                        items.add(new MenuItem(app.label, app.kind == Catalog.Kind.MUSIC ? "MUS" : "VID", app.icon, app));
                    }
                }
                menuFooter = items.isEmpty() ? "" : "OK: Open   Menu: Options";
                break;
            case INPUTS:
                menuTitle = "TV INPUTS";
                for (Catalog.Input in : cat.inputs) {
                    items.add(new MenuItem(in.title, "TV", null, in));
                }
                menuFooter = items.isEmpty() ? "No external TV inputs" : "OK: Switch Input";
                break;
            case THEMES:
                menuTitle = "THEMES";
                for (String[] t : host.themes()) {
                    String marker = GbcTheme.ID.equals(t[0]) ? "ON" : "";
                    items.add(new MenuItem(t[1], marker, null, t[0]));
                }
                menuFooter = "OK: Switch Theme";
                break;
            case SETTINGS:
                menuTitle = "SETTINGS";
                items.add(new MenuItem("App Sort", host.appSort().label, null, new SpecialPayload("cycle_sort_settings")));
                addSettingItem(items, cat, "Display", Settings.ACTION_DISPLAY_SETTINGS, null);
                addSettingItem(items, cat, "Audio", Settings.ACTION_SOUND_SETTINGS, ".SoundActivity");
                addSettingItem(items, cat, "Network", Settings.ACTION_WIFI_SETTINGS, null);
                addSettingItem(items, cat, "Storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, null);
                addSettingItem(items, cat, "Apps Manager", Settings.ACTION_APPLICATION_SETTINGS, ".AppsActivity");
                addSettingItem(items, cat, "System Info", Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity");
                addSettingItem(items, cat, "All Settings", Settings.ACTION_SETTINGS, ".MainSettings");
                items.add(new MenuItem("Refresh Apps", "", null, new SpecialPayload("refresh")));
                menuFooter = "OK: Open Setting";
                break;
            default:
                break;
        }

        if (role == Role.APPS || role == Role.GAMES || role == Role.MEDIA) {
            int hiddenCount = host.hiddenApps().count();
            if (hiddenCount > 0) {
                items.add(new MenuItem("Show Hidden (" + hiddenCount + ")", "", null, new SpecialPayload("unhide_all")));
            }
        }

        menuItems = items;
        menuSel = 0;
        menuScroll = 0;
        uiMode = UiMode.MENU;
        invalidate();
    }

    private void addAppsToList(List<MenuItem> items, List<Catalog.App> apps, Catalog.Kind onlyKind, boolean includePlayStore) {
        Catalog.App storeFallback = null;
        for (Catalog.App app : apps) {
            if (host.hiddenApps().contains(app.pkg)) continue;
            if (onlyKind == null || app.kind == onlyKind) {
                String badge = app.kind == Catalog.Kind.GAME ? "GAME" : "";
                items.add(new MenuItem(app.label, badge, app.icon, app));
            } else if (includePlayStore && "com.android.vending".equals(app.pkg)) {
                storeFallback = app;
            }
        }
        if (includePlayStore && items.isEmpty() && storeFallback != null) {
            items.add(new MenuItem(storeFallback.label, "SHOP", storeFallback.icon, storeFallback));
        }
    }

    private void addSettingItem(List<MenuItem> items, Catalog cat, String title, String action, String activity) {
        Intent in = cat.setting(action, activity);
        if (in != null) items.add(new MenuItem(title, "", null, new IntentPayload(in, null)));
    }

    private void openAppOptions(Catalog.App app) {
        sfx.start();
        savedRole = activeRole;
        savedSel = menuSel;
        savedScroll = menuScroll;
        menuKind = MenuKind.ACTION_SUBMENU;
        menuTitle = app.label;
        menuWide = false;
        menuFooter = "OK: Run   Back: Return";

        List<MenuItem> items = new ArrayList<>();
        items.add(new MenuItem("OPEN", "", app.icon, app));
        WatchNext wn = host.watchNext();
        if (wn != null) {
            List<WatchNext.Item> q = wn.forPackage(app.pkg);
            if (!q.isEmpty()) {
                items.add(new MenuItem("UP NEXT (" + q.size() + ")", "", null, new SpecialPayload("pokegear_pkg:" + app.pkg)));
            }
        }
        for (String ch : AppActions.choices(app.removable)) {
            items.add(new MenuItem(ch.toUpperCase(Locale.US), "", null, new ActionPayload(ch, app)));
        }
        menuItems = items;
        menuSel = 0;
        menuScroll = 0;
        uiMode = UiMode.MENU;
        invalidate();
    }

    private boolean handleMenuKey(KeyEvent e) {
        int k = e.getKeyCode();

        if (menuKind == MenuKind.CATALOG && !menuItems.isEmpty()) {
            Object payload = menuItems.get(menuSel).payload;
            boolean optionsKey = (k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_INFO
                    || k == KeyEvent.KEYCODE_BUTTON_X || k == KeyEvent.KEYCODE_BUTTON_Y);
            if (payload instanceof Catalog.App && ((isOkKey(k) && e.getRepeatCount() > 0 && !longPressHandled)
                    || (optionsKey && e.getRepeatCount() == 0))) {
                longPressHandled = true;
                openAppOptions((Catalog.App) payload);
                return true;
            }
        }

        int dir = dirFromKey(k);
        if (dir == GoldenrodMap.DIR_UP && !menuItems.isEmpty()) {
            menuSel = (menuSel - 1 + menuItems.size()) % menuItems.size();
            clampScroll();
            sfx.blip();
            invalidate();
            return true;
        }
        if (dir == GoldenrodMap.DIR_DOWN && !menuItems.isEmpty()) {
            menuSel = (menuSel + 1) % menuItems.size();
            clampScroll();
            sfx.blip();
            invalidate();
            return true;
        }
        if (dir == GoldenrodMap.DIR_LEFT && menuWide && !menuItems.isEmpty()) {
            menuSel = Math.max(0, menuSel - 5);
            clampScroll();
            sfx.blip();
            invalidate();
            return true;
        }
        if (dir == GoldenrodMap.DIR_RIGHT && menuWide && !menuItems.isEmpty()) {
            menuSel = Math.min(menuItems.size() - 1, menuSel + 5);
            clampScroll();
            sfx.blip();
            invalidate();
            return true;
        }

        if (e.getRepeatCount() > 0) return true;

        if (isBackKey(k) || isMenuKey(k)) {
            sfx.blip();
            if (isBackKey(k) && menuKind == MenuKind.ACTION_SUBMENU && savedRole != null) {
                openRoleMenu(savedRole);
                menuSel = Math.min(savedSel, Math.max(0, menuItems.size() - 1));
                menuScroll = savedScroll;
                clampScroll();
            } else if (isBackKey(k) && menuKind == MenuKind.CATALOG && catalogFromStart) {
                int restore = savedStartSel;
                openStartMenu();
                menuSel = Math.min(restore, Math.max(0, menuItems.size() - 1));
                clampScroll();
            } else {
                uiMode = UiMode.WORLD;
            }
            invalidate();
            return true;
        }

        if (isOkKey(k) && !menuItems.isEmpty()) {
            activateMenuItem(menuItems.get(menuSel));
            return true;
        }

        return true;
    }

    private void clampScroll() {
        int maxRows = useShell ? (menuWide ? 7 : 8) : (menuWide ? 7 : 10);
        if (menuSel < menuScroll) menuScroll = menuSel;
        if (menuSel >= menuScroll + maxRows) menuScroll = menuSel - maxRows + 1;
        menuScroll = Math.max(0, menuScroll);
    }

    private void activateMenuItem(MenuItem item) {
        Object p = item.payload;
        if (p instanceof Role) {
            sfx.confirm();
            if (menuKind == MenuKind.START) {
                catalogFromStart = true;
                savedStartSel = menuSel;
            }
            openRoleMenu((Role) p);
        } else if (p instanceof Catalog.App) {
            Catalog.App app = (Catalog.App) p;
            sfx.shop();
            if (!host.launch(app.intent, app.pkg)) {
                String realPkg = Catalog.realPackage(app.pkg);
                PackageManager pm = getContext().getPackageManager();
                Intent fallback = pm.getLeanbackLaunchIntentForPackage(realPkg);
                if (fallback == null) fallback = pm.getLaunchIntentForPackage(realPkg);
                if (fallback == null || !host.launch(fallback, app.pkg)) {
                    startDialogue("Couldn't open " + app.label + ".", null);
                    return;
                }
            }
            uiMode = UiMode.WORLD;
            invalidate();
        } else if (p instanceof Catalog.Input) {
            Catalog.Input in = (Catalog.Input) p;
            sfx.confirm();
            if (!host.launch(in.intent, null)) {
                startDialogue("Couldn't switch to " + in.title + ".", null);
                return;
            }
            uiMode = UiMode.WORLD;
            invalidate();
        } else if (p instanceof IntentPayload) {
            IntentPayload ip = (IntentPayload) p;
            sfx.confirm();
            if (!host.launch(ip.intent, ip.fallbackPkg)) {
                startDialogue("That setting isn't available on this device.", null);
                return;
            }
            uiMode = UiMode.WORLD;
            invalidate();
        } else if (p instanceof String) {
            String themeId = (String) p;
            sfx.confirm();
            uiMode = UiMode.WORLD;
            host.switchTheme(themeId);
        } else if (p instanceof ActionPayload) {
            ActionPayload ap = (ActionPayload) p;
            sfx.confirm();
            AppActions.run(ap.choice, ap.app.pkg, ap.app.label, host, new AppActions.Feedback() {
                @Override public void say(String text) { startDialogue(text, null); }
                @Override public void changed() {
                    if (savedRole != null) openRoleMenu(savedRole);
                    else uiMode = UiMode.WORLD;
                }
            });
        } else if (p instanceof SpecialPayload) {
            activateSpecial((SpecialPayload) p);
        }
    }

    private void openPokeGear(String filterPkg, boolean fromStart) {
        WatchNext wn = host.watchNext();
        if (wn == null || wn.isEmpty()) {
            startDialogue("No shows are in Watch Next yet.", null);
            return;
        }
        heldDir = -1;
        gearFromStart = fromStart;
        gearFilterPkgs.clear();
        gearFilterLabels.clear();
        gearFilterPkgs.add("");
        gearFilterLabels.add("ALL");
        Catalog cat = host.catalog();
        for (Catalog.App a : cat.apps) {
            if (host.hiddenApps().contains(a.pkg)) continue;
            if (!wn.forPackage(a.pkg).isEmpty()) {
                gearFilterPkgs.add(a.pkg);
                gearFilterLabels.add(a.label);
            }
        }
        gearFilterIdx = 0;
        if (filterPkg != null && !filterPkg.isEmpty()) {
            String real = Catalog.realPackage(filterPkg);
            for (int i = 1; i < gearFilterPkgs.size(); i++) {
                if (Catalog.realPackage(gearFilterPkgs.get(i)).equals(real)) {
                    gearFilterIdx = i;
                    break;
                }
            }
        }
        refreshPokeGearItems();
        sfx.start();
        uiMode = UiMode.POKEGEAR;
        invalidate();
    }

    private void refreshPokeGearItems() {
        WatchNext wn = host.watchNext();
        if (wn == null) {
            gearItems = new ArrayList<>();
        } else if (gearFilterIdx <= 0 || gearFilterIdx >= gearFilterPkgs.size()) {
            gearItems = new ArrayList<>(wn.all());
        } else {
            gearItems = new ArrayList<>(wn.forPackage(gearFilterPkgs.get(gearFilterIdx)));
        }
        gearSel = 0;
        gearScroll = 0;
    }

    private boolean handlePokeGearKey(KeyEvent e) {
        int k = e.getKeyCode();
        int dir = dirFromKey(k);
        if (dir == GoldenrodMap.DIR_UP && !gearItems.isEmpty()) {
            gearSel = (gearSel - 1 + gearItems.size()) % gearItems.size();
            clampPokeGearScroll();
            sfx.blip();
            invalidate();
            return true;
        }
        if (dir == GoldenrodMap.DIR_DOWN && !gearItems.isEmpty()) {
            gearSel = (gearSel + 1) % gearItems.size();
            clampPokeGearScroll();
            sfx.blip();
            invalidate();
            return true;
        }
        if ((dir == GoldenrodMap.DIR_LEFT || dir == GoldenrodMap.DIR_RIGHT) && gearFilterPkgs.size() > 1) {
            int delta = dir == GoldenrodMap.DIR_RIGHT ? 1 : -1;
            gearFilterIdx = (gearFilterIdx + delta + gearFilterPkgs.size()) % gearFilterPkgs.size();
            refreshPokeGearItems();
            sfx.blip();
            invalidate();
            return true;
        }
        if (e.getRepeatCount() > 0) return true;
        if (isOkKey(k) && !gearItems.isEmpty()) {
            WatchNext.Item target = gearItems.get(gearSel);
            sfx.confirm();
            Intent intent = target.launchIntent(host.catalog());
            if (intent == null || !host.launch(intent, target.packageName)) {
                startDialogue("Couldn't resume " + target.title + ".", null);
            } else {
                uiMode = UiMode.WORLD;
                invalidate();
            }
            return true;
        }
        if (isBackKey(k) || isMenuKey(k)) {
            sfx.blip();
            if (gearFromStart) openStartMenu();
            else {
                uiMode = UiMode.WORLD;
                invalidate();
            }
            return true;
        }
        return true;
    }

    private void clampPokeGearScroll() {
        int maxRows = useShell ? 4 : 8;
        if (gearSel < gearScroll) gearScroll = gearSel;
        if (gearSel >= gearScroll + maxRows) gearScroll = gearSel - maxRows + 1;
        gearScroll = Math.max(0, gearScroll);
    }

    private void activateSpecial(SpecialPayload sp) {
        if ("open_pokegear".equals(sp.key)) {
            openPokeGear(null, menuKind == MenuKind.START);
            return;
        }
        if (sp.key != null && sp.key.startsWith("pokegear_pkg:")) {
            openPokeGear(sp.key.substring("pokegear_pkg:".length()), false);
            return;
        }
        int keepSel = menuSel;
        switch (sp.key) {
            case "toggle_shell":
                toggleShellFraming();
                openStartMenu();
                menuSel = Math.min(keepSel, menuItems.size() - 1);
                clampScroll();
                break;
            case "toggle_bike":
                if (curMap != MapId.EXT && !onBike) {
                    toggleBike();
                } else {
                    onBike = !onBike;
                    prefs.edit().putBoolean(KEY_BIKE, onBike).apply();
                    sfx.confirm();
                    if (callbacks != null) callbacks.onMusicStateChanged(curMap, onBike, uiMode == UiMode.TRAIN_RIDE);
                    openStartMenu();
                    menuSel = Math.min(keepSel, menuItems.size() - 1);
                    clampScroll();
                }
                break;
            case "cycle_time":
                cycleTimeMode();
                openStartMenu();
                menuSel = Math.min(keepSel, menuItems.size() - 1);
                clampScroll();
                break;
            case "toggle_trainer":
                toggleTrainer();
                openStartMenu();
                menuSel = Math.min(keepSel, menuItems.size() - 1);
                clampScroll();
                break;
            case "cycle_sort":
                sfx.confirm();
                host.setAppSort(host.appSort().next());
                openStartMenu();
                menuSel = Math.min(keepSel, menuItems.size() - 1);
                clampScroll();
                break;
            case "cycle_sort_settings":
                sfx.confirm();
                host.setAppSort(host.appSort().next());
                openRoleMenu(Role.SETTINGS);
                menuSel = Math.min(keepSel, menuItems.size() - 1);
                clampScroll();
                break;
            case "unhide_all": {
                sfx.confirm();
                int count = host.hiddenApps().count();
                host.hiddenApps().showAll();
                startDialogue(count == 0 ? "No apps are hidden." : "Restored " + count + " hidden apps!", null);
                break;
            }
            case "refresh":
                sfx.confirm();
                callbacks.refreshCatalog();
                startDialogue("App catalog refreshed!", null);
                break;
            case "replay_intro":
                sfx.confirm();
                uiMode = UiMode.WORLD;
                callbacks.replayBootIntro();
                break;
            case "warp_pc":
                uiMode = UiMode.WORLD;
                startWarp(new Warp(MapId.PC, 3, 6, GoldenrodMap.DIR_UP), SystemClock.uptimeMillis());
                break;
            case "warp_dept":
                uiMode = UiMode.WORLD;
                startWarp(new Warp(MapId.DEPT, 7, 6, GoldenrodMap.DIR_UP), SystemClock.uptimeMillis());
                break;
            case "warp_radio":
                uiMode = UiMode.WORLD;
                startWarp(new Warp(MapId.RADIO, 2, 6, GoldenrodMap.DIR_UP), SystemClock.uptimeMillis());
                break;
            case "warp_gym":
                uiMode = UiMode.WORLD;
                startWarp(new Warp(MapId.GYM, 2, 16, GoldenrodMap.DIR_UP), SystemClock.uptimeMillis());
                break;
            case "warp_station":
                uiMode = UiMode.WORLD;
                startWarp(new Warp(MapId.STATION, 8, 16, GoldenrodMap.DIR_UP), SystemClock.uptimeMillis());
                break;
            case "warp_city":
                uiMode = UiMode.WORLD;
                startWarp(new Warp(MapId.EXT, 19, 27, GoldenrodMap.DIR_DOWN), SystemClock.uptimeMillis());
                break;
            default:
                uiMode = UiMode.WORLD;
                invalidate();
                break;
        }
    }

    private static int dirFromKey(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_S:
                return GoldenrodMap.DIR_DOWN;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_W:
                return GoldenrodMap.DIR_UP;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_A:
                return GoldenrodMap.DIR_LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_D:
                return GoldenrodMap.DIR_RIGHT;
            default:
                return -1;
        }
    }

    private static int oppositeDir(int d) {
        switch (d) {
            case GoldenrodMap.DIR_DOWN: return GoldenrodMap.DIR_UP;
            case GoldenrodMap.DIR_UP: return GoldenrodMap.DIR_DOWN;
            case GoldenrodMap.DIR_LEFT: return GoldenrodMap.DIR_RIGHT;
            default: return GoldenrodMap.DIR_LEFT;
        }
    }

    private static boolean isOkKey(int k) {
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A
                || k == KeyEvent.KEYCODE_SPACE;
    }

    private static boolean isBackKey(int k) {
        return k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE
                || k == KeyEvent.KEYCODE_BUTTON_B;
    }

    private static boolean isMenuKey(int k) {
        return k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_GUIDE
                || k == KeyEvent.KEYCODE_BOOKMARK || k == KeyEvent.KEYCODE_BUTTON_Y
                || k == KeyEvent.KEYCODE_BUTTON_START || k == KeyEvent.KEYCODE_BUTTON_MODE
                || k == KeyEvent.KEYCODE_BUTTON_X || k == KeyEvent.KEYCODE_I
                || k == KeyEvent.KEYCODE_INFO || k == KeyEvent.KEYCODE_SETTINGS
                || k == KeyEvent.KEYCODE_MEDIA_TOP_MENU || k == KeyEvent.KEYCODE_TV_CONTENTS_MENU;
    }
}
