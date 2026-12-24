package com.oso.gameconsolehome.themes.gbc;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.PokeKeys;
import com.oso.gameconsolehome.core.PokeMenu;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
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
        void onMusicStateChanged(MapId map, boolean onBike, boolean ridingTrain);
    }

    private enum UiMode { WORLD, DIALOGUE, MENU, TRAIN_RIDE }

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

    private final PokeMenu menu;

    private static final String PLAY_STORE = "com.android.vending";
    private static final long ANIM_PULSE_MS = 180;

    final Tween curtain = new Tween();
    private final List<Object> drawSorted = new ArrayList<>();
    /** The water, the people and the sky move on this between frames that something else asks for. */
    private final Runnable animPulse = this::invalidate;

    CrystalView(Context ctx, Theme.Host host, GbcSfx sfx, GbcTimeOfDay timeOfDay, Callbacks callbacks) {
        super(ctx);
        this.host = host;
        this.sfx = sfx;
        this.timeOfDay = timeOfDay;
        this.callbacks = callbacks;
        this.ui = new CrystalUi(ctx);
        this.prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.menu = new PokeMenu(host, new MenuWorld());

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
        menu.refresh();
        invalidate();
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
        } else {
            removeCallbacks(animPulse);
            postDelayed(animPulse, ANIM_PULSE_MS);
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
        } else if (uiMode == UiMode.MENU && menu.watch() != null) {
            ui.drawPokeGear(c, sw, sh, menu.watch(), host.watchNext());
        } else if (uiMode == UiMode.MENU) {
            ui.drawMenu(c, sw, sh, menu.page(), menu.selected(), menu.scroll());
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
            int dir = PokeKeys.direction(k);
            if (dir != -1 && dir == heldDir) heldDir = -1;
            if (PokeKeys.isOk(k) && uiMode == UiMode.MENU) menu.okReleased();
            invalidate();
            return dir != -1 || PokeKeys.isOk(k) || PokeKeys.isBack(k) || PokeKeys.isMenu(k) || k == KeyEvent.KEYCODE_BUTTON_L1;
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
            if (e.getRepeatCount() == 0 && (PokeKeys.isOk(k) || PokeKeys.isBack(k))) {
                advanceDialogue(PokeKeys.isBack(k));
            }
            return true;
        }

        if (uiMode == UiMode.MENU) {
            menu.key(e);
            invalidate();
            return true;
        }

        // WORLD mode
        int dir = PokeKeys.direction(k);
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

        if (PokeKeys.isOk(k)) {
            interactFacing();
            return true;
        }

        if (PokeKeys.isMenu(k) || PokeKeys.isBack(k)) {
            openStartMenu();
            return true;
        }

        return false;
    }

    private void updateShellButtons(int k, boolean down) {
        int d = PokeKeys.direction(k);
        if (d != -1) {
            if (down) shell.pressedDir = d;
            else if (shell.pressedDir == d) shell.pressedDir = -1;
        } else if (PokeKeys.isOk(k)) {
            shell.pressedA = down;
        } else if (PokeKeys.isBack(k)) {
            shell.pressedB = down;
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
            prefs.edit().putBoolean(KEY_BIKE, false).apply();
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
                npc.dir = PokeKeys.opposite(playerDir);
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
            menu.open(() -> rolePage(nextRole));
        } else {
            uiMode = UiMode.WORLD;
            invalidate();
        }
    }

    // ------------------------------------------------------------------------- Menus

    /** The menus' side of the world: its sounds, its message box, and how much of a menu it can show. */
    private final class MenuWorld implements PokeMenu.World {
        @Override public void menuOpened() {
            heldDir = -1;
            uiMode = UiMode.MENU;
            invalidate();
        }

        @Override public void menuClosed() {
            uiMode = UiMode.WORLD;
            invalidate();
        }

        @Override public void launched() { menu.close(); }

        @Override public void say(String text) { startDialogue(text, null); }

        @Override public void moveSound() { sfx.blip(); }

        @Override public void selectSound() { sfx.confirm(); }

        @Override public void launchSound() { sfx.shop(); }

        @Override public void openSound() { sfx.start(); }

        @Override public int rows(boolean wide) { return wide ? 7 : useShell ? 8 : 10; }

        @Override public int watchRows() { return useShell ? 4 : 8; }

        @Override public void options(PokeMenu.Page page, Catalog.App app) {
            page.items.add(0, page.appItem(app, "OPEN", ""));
            page.footer = "OK:Run  B:Back";
        }
    }

    private void openStartMenu() {
        sfx.start();
        menu.open(this::startPage);
    }

    private PokeMenu.Page startPage() {
        PokeMenu.Page p = menu.newPage(curMap == MapId.EXT ? "GOLDENROD" : curMap.bannerTitle, false);
        p.footer = "OK:Open B:Close";
        p.watchNext("POKEGEAR");
        role(p, "THEMES", Role.THEMES);
        role(p, "APPS", Role.APPS);
        role(p, "GAMES", Role.GAMES);
        role(p, "MEDIA & TV", Role.MEDIA);
        role(p, "INPUTS", Role.INPUTS);
        role(p, "SETTINGS", Role.SETTINGS);
        choice(p, "SHELL", useShell ? "GBC" : "WIDE", this::toggleShellFraming);
        choice(p, "BIKE", onBike ? "ON" : "OFF", this::toggleBike);
        choice(p, "TIME", timeMode.label, this::cycleTimeMode);
        choice(p, "TRAINER", useEthan ? "ETHAN" : "KRIS", this::toggleTrainer);
        p.add("SORT", host.appSort().shortLabel, menu::nextSort);
        warp(p, "POKECENTER", MapId.PC, 3, 6, GoldenrodMap.DIR_UP);
        warp(p, "DEPT STORE", MapId.DEPT, 7, 6, GoldenrodMap.DIR_UP);
        warp(p, "RADIO", MapId.RADIO, 2, 6, GoldenrodMap.DIR_UP);
        warp(p, "GYM", MapId.GYM, 2, 16, GoldenrodMap.DIR_UP);
        warp(p, "STATION", MapId.STATION, 8, 16, GoldenrodMap.DIR_UP);
        if (curMap != MapId.EXT) warp(p, "GOLDENROD", MapId.EXT, 19, 27, GoldenrodMap.DIR_DOWN);
        return p.add("REPLAY INTRO", "", () -> {
            sfx.confirm();
            menu.close();
            callbacks.replayBootIntro();
        });
    }

    private PokeMenu.Page rolePage(Role role) {
        PokeMenu.Page p;
        switch (role) {
            case APPS:
                p = menu.newPage("TV APPS", true).apps(a -> true, a -> a.kind == Catalog.Kind.GAME ? "GAME" : "");
                p.footer = p.items.isEmpty() ? "" : "OK: Open   Menu: Options";
                return unhide(p);
            case GAMES:
                p = menu.newPage("GAMES", true).apps(a -> a.kind == Catalog.Kind.GAME, a -> "GAME");
                if (p.items.isEmpty()) p.apps(a -> PLAY_STORE.equals(a.pkg), a -> "SHOP");
                p.footer = p.items.isEmpty() ? "Open Play Store for games" : "OK: Launch   Menu: Options";
                return unhide(p);
            case MEDIA:
                p = menu.newPage("MEDIA & TV", true).media("Pokegear: Watch", "VID", "MUS");
                p.footer = p.items.isEmpty() ? "" : "OK: Open   Menu: Options";
                return unhide(p);
            case INPUTS:
                p = menu.newPage("TV INPUTS", true).inputs("TV");
                p.footer = p.items.isEmpty() ? "No external TV inputs" : "OK: Switch Input";
                return p;
            case THEMES:
                p = menu.newPage("THEMES", true).themes(GbcTheme.ID, "ON");
                p.footer = "OK: Switch Theme";
                return p;
            case SETTINGS:
                p = menu.newPage("SETTINGS", true).settings();
                p.footer = "OK: Open Setting";
                return p;
            default:
                throw new IllegalArgumentException(role + " has no menu");
        }
    }

    private PokeMenu.Page unhide(PokeMenu.Page p) {
        int hidden = host.hiddenApps().count();
        return hidden == 0 ? p : p.add("Show Hidden (" + hidden + ")", "", menu::showHidden);
    }

    private void role(PokeMenu.Page p, String label, Role role) { p.open(label, "", () -> rolePage(role)); }

    /** A setting that changes where it is; indoors, the bike answers with a message instead. */
    private void choice(PokeMenu.Page p, String label, String value, Runnable next) {
        p.add(label, value, () -> {
            next.run();
            menu.refresh();
        });
    }

    private void warp(PokeMenu.Page p, String label, MapId map, int x, int y, int dir) {
        p.add(label, "", () -> {
            menu.close();
            startWarp(new Warp(map, x, y, dir), SystemClock.uptimeMillis());
        });
    }
}
