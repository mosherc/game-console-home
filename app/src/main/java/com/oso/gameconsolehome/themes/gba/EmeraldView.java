package com.oso.gameconsolehome.themes.gba;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.PokeKeys;
import com.oso.gameconsolehome.core.PokeMenu;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.themes.gba.SlateportMap.MapId;
import com.oso.gameconsolehome.themes.gba.SlateportMap.Npc;
import com.oso.gameconsolehome.themes.gba.SlateportMap.Role;
import com.oso.gameconsolehome.themes.gba.SlateportMap.Sign;
import com.oso.gameconsolehome.themes.gba.SlateportMap.Warp;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

/**
 * Interactive Pokemon Emerald Slateport City & Route 109 launcher world.
 * Features ROM-accurate collisions, 6 enterable interiors (Pokemon Center 1F/2F, PokeMart,
 * Seashore House, Oceanic Museum 1F, Slateport Harbor), animated ocean water, shoreline surf &
 * flowers, Route 109 beach sand footprints, Mr. Briney's Boat, gliding Wingulls, Mach Bike mode
 * with Cycling music, May/Brendan trainer toggle, optional Indigo GBA Shell framing, and optional
 * sunset/night Hoenn lighting.
 */
final class EmeraldView extends View {
    private static final String PREFS = "gba_prefs";
    private static final String KEY_SHELL = "use_shell";
    private static final String KEY_BRENDAN = "use_brendan";
    private static final String KEY_BIKE = "on_bike";
    private static final String KEY_SKY = "sky_mode";

    private static final int TILE = 16;
    private static final long STEP_MS = 135L;
    private static final long BIKE_STEP_MS = 74L;
    private static final long NPC_STEP_MS = 230L;
    private static final long PATROL_TICK_MS = 120L;
    private static final long WARP_FADE_MS = 180L;
    private static final long TYPEWRITER_CHAR_MS = 22L;
    private static final long BANNER_SHOW_MS = 2200L;
    private static final long FOOTPRINT_LIFE_MS = 2600L;

    private enum SkyMode {
        DAY("DAY"),
        AUTO("AUTO"),
        SUNSET("SUNSET"),
        NIGHT("NIGHT");

        final String label;
        SkyMode(String label) { this.label = label; }
        SkyMode next() {
            SkyMode[] v = values();
            return v[(ordinal() + 1) % v.length];
        }
    }

    private static final class Footprint {
        final int tx, ty, dir;
        final boolean bike;
        final long createdMs;
        Footprint(int tx, int ty, int dir, boolean bike, long createdMs) {
            this.tx = tx;
            this.ty = ty;
            this.dir = dir;
            this.bike = bike;
            this.createdMs = createdMs;
        }
    }

    interface Callbacks {
        void replayBootIntro();
    }

    private enum UiMode { WORLD, DIALOGUE, MENU }

    private final Theme.Host host;
    private final Callbacks callbacks;
    private final EmeraldUi ui;
    private final GbaSfx sfx;
    private final GbaBgm bgm;
    private final SharedPreferences prefs;
    private final GbaShell gbaShell = new GbaShell();
    private final Bitmap shellLcd = Bitmap.createBitmap(GbaShell.LCD_W, GbaShell.LCD_H, Bitmap.Config.ARGB_8888);
    private final Canvas shellCanvas = new Canvas(shellLcd);
    private GbaBgm.Zone curMusicZone;
    private final SlateportMap world = new SlateportMap();

    private final EnumMap<MapId, Bitmap> mapBmps = new EnumMap<>(MapId.class);
    private final EnumMap<MapId, Bitmap> overBmps = new EnumMap<>(MapId.class);
    private final Bitmap mayBmp;
    private final Bitmap brendanBmp;
    private final Bitmap mayBikeBmp;
    private final Bitmap brendanBikeBmp;
    private final Bitmap npcsBmp;
    private final Bitmap waterAnimBmp;
    private final Bitmap flowerAnimBmp;
    private final Bitmap wingullBmp;
    private final Bitmap boatBmp;

    private boolean useShell;
    private boolean useBrendan;
    private boolean onBike;
    private SkyMode skyMode;

    private final List<Footprint> footprints = new ArrayList<>();
    private final long ambientEpochMs = SystemClock.uptimeMillis() - 4000L;
    private long healFlashEndMs;
    private final ColorFilter nightSpriteFilter = new LightingColorFilter(0xFFBAC4E8, 0x00040814);

    private final Paint bmpPaint = new Paint();
    private final Paint overlayPaint = new Paint();
    private final Rect srcR = new Rect();
    private final RectF dstR = new RectF();
    private final List<Npc> drawSorted = new ArrayList<>();

    final Tween curtain = new Tween();

    // Player state: start outside PokeMart facing Market archway
    private MapId curMap = MapId.EXT;
    private int playerX = 13, playerY = 28;
    private int playerDir = SlateportMap.DIR_DOWN;
    private int moveFromX = 13, moveFromY = 28;
    private long moveStartMs;
    private boolean moving;
    private int stepCount;
    private int heldDir = -1;
    private long lastBumpMs;

    // Warp transition state
    private Warp pendingWarp;
    private boolean warpOut;
    private long warpPhaseStartMs;

    // Area banner state
    private String bannerText = MapId.EXT.bannerTitle;
    private long bannerStartMs;
    private final Runnable patrolPulse = this::invalidate;

    // UI state (dialogue + menus)
    private UiMode uiMode = UiMode.WORLD;
    private final List<List<String>> dialogPages = new ArrayList<>();
    private int dialogPageIdx;
    private long dialogPageStartMs;
    private Role postDialogRole;

    private final PokeMenu menu;

    EmeraldView(Context ctx, Theme.Host host, GbaSfx sfx, GbaBgm bgm, Callbacks callbacks) {
        super(ctx);
        this.host = host;
        this.callbacks = callbacks;
        this.ui = new EmeraldUi(ctx);
        this.sfx = sfx;
        this.bgm = bgm;
        this.prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.menu = new PokeMenu(host, new MenuWorld());
        this.useShell = prefs.getBoolean(KEY_SHELL, false);
        this.useBrendan = prefs.getBoolean(KEY_BRENDAN, false);
        this.onBike = prefs.getBoolean(KEY_BIKE, false);
        this.skyMode = parseSkyMode(prefs.getString(KEY_SKY, SkyMode.DAY.name()));

        this.curMusicZone = GbaBgm.zoneFor(curMap, playerY, onBike);
        this.bgm.setZone(curMap, playerY, onBike);

        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bmpPaint.setDither(false);
        overlayPaint.setAntiAlias(false);
        overlayPaint.setStyle(Paint.Style.FILL);

        for (MapId id : MapId.values()) {
            mapBmps.put(id, EmeraldUi.loadAssetBitmap(ctx.getAssets(), id.assetPath));
            overBmps.put(id, EmeraldUi.loadAssetBitmap(ctx.getAssets(), id.overAssetPath));
        }
        mayBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/may.png");
        brendanBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/brendan.png");
        mayBikeBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/may_bike.png");
        brendanBikeBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/brendan_bike.png");
        npcsBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/npcs.png");
        waterAnimBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/water_anim.png");
        flowerAnimBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/flower_anim.png");
        wingullBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/wingull.png");
        boatBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/briney_boat.png");

        curtain.set(0);
        bannerStartMs = SystemClock.uptimeMillis();
        setFocusable(true);
    }

    private static SkyMode parseSkyMode(String name) {
        try {
            return SkyMode.valueOf(name);
        } catch (Exception ignored) {
            return SkyMode.DAY;
        }
    }

    void release() {
        removeCallbacks(patrolPulse);
    }

    void setBgmActive(boolean active) {
        if (active) {
            curMusicZone = GbaBgm.zoneFor(curMap, playerY, onBike);
            bgm.setZone(curMap, playerY, onBike);
        }
        bgm.setActive(active);
    }

    void setBgmDucked(boolean ducked) {
        bgm.setDucked(ducked);
    }

    private void syncZoneMusic(boolean fromStep) {
        GbaBgm.Zone next = GbaBgm.zoneFor(curMap, playerY, onBike);
        if (next != curMusicZone) {
            curMusicZone = next;
            bgm.setZone(curMap, playerY, onBike);
            if (fromStep && curMap == MapId.EXT && !onBike) {
                resetBanner();
            }
        }
    }

    private void toggleShellFraming() {
        useShell = !useShell;
        prefs.edit().putBoolean(KEY_SHELL, useShell).apply();
        sfx.confirm();
        invalidate();
    }

    private void toggleTrainer() {
        useBrendan = !useBrendan;
        prefs.edit().putBoolean(KEY_BRENDAN, useBrendan).apply();
        sfx.confirm();
        invalidate();
    }

    private void cycleSkyMode() {
        skyMode = skyMode.next();
        prefs.edit().putString(KEY_SKY, skyMode.name()).apply();
        sfx.confirm();
        invalidate();
    }

    private void toggleBike() {
        if (curMap != MapId.EXT && !onBike) {
            startDialogue("Prof. Birch's words echoed... There's a time and place for everything! Step outside to ride.", null);
            return;
        }
        onBike = !onBike;
        prefs.edit().putBoolean(KEY_BIKE, onBike).apply();
        sfx.confirm();
        syncZoneMusic(false);
        if (uiMode == UiMode.WORLD) {
            startDialogue(onBike ? "Hopped onto the MACH BIKE! Cruising Hoenn at 2x speed!"
                    : "Folded the MACH BIKE neatly back into the Bag.", null);
        } else {
            invalidate();
        }
    }

    private int evaluateSkyTint() {
        if (curMap != MapId.EXT) return 0;
        SkyMode eff = skyMode;
        if (eff == SkyMode.AUTO) {
            Calendar cal = Calendar.getInstance();
            float hr = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f;
            if (hr >= 17.5f && hr < 20.0f) eff = SkyMode.SUNSET;
            else if (hr >= 20.0f || hr < 6.0f) eff = SkyMode.NIGHT;
            else if (hr >= 6.0f && hr < 7.5f) eff = SkyMode.SUNSET;
            else eff = SkyMode.DAY;
        }
        if (eff == SkyMode.SUNSET) return Color.argb(58, 255, 118, 42);
        if (eff == SkyMode.NIGHT) return Color.argb(115, 16, 28, 86);
        return 0;
    }

    private float evaluateNightBlend() {
        int tint = evaluateSkyTint();
        if (tint == 0) return 0f;
        return Color.blue(tint) > Color.red(tint) ? 0.85f : 0.35f;
    }

    void resetBanner() {
        bannerText = (curMap == MapId.EXT && playerY >= 60) ? "ROUTE 109" : curMap.bannerTitle;
        bannerStartMs = SystemClock.uptimeMillis();
        invalidate();
    }

    void onCatalogChanged() {
        menu.refresh();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = SystemClock.uptimeMillis();
        boolean needsAnim = (curMap == MapId.EXT); // Smooth 60fps ocean, surf, flowers, boat & Wingulls!
        long stepDuration = (curMap == MapId.EXT && onBike) ? BIKE_STEP_MS : STEP_MS;

        // Prune faded beach sand footprints
        for (int i = footprints.size() - 1; i >= 0; i--) {
            if (now - footprints.get(i).createdMs >= FOOTPRINT_LIFE_MS) {
                footprints.remove(i);
            }
        }
        if (now < healFlashEndMs) needsAnim = true;

        // Advance warp transition or tile movement
        if (pendingWarp != null) {
            needsAnim = true;
            long dt = now - warpPhaseStartMs;
            if (warpOut && dt >= WARP_FADE_MS) {
                executeWarp(pendingWarp);
                warpOut = false;
                warpPhaseStartMs = now;
            } else if (!warpOut && dt >= WARP_FADE_MS) {
                pendingWarp = null;
            }
        } else if (moving) {
            needsAnim = true;
            if (now - moveStartMs >= stepDuration) {
                finishStep(now);
            }
        }

        boolean npcMoving = world.stepNpcs(
                curMap, playerX, playerY, moveFromX, moveFromY, moving,
                now, NPC_STEP_MS, uiMode != UiMode.WORLD || pendingWarp != null);
        if (npcMoving) needsAnim = true;

        if (useShell) {
            // Render crisp native 240 x 160 GBA viewport into shellLcd and frame with Indigo GBA Shell
            renderWorldAndTint(shellCanvas, GbaShell.LCD_W, GbaShell.LCD_H, now, stepDuration);
            gbaShell.draw(c, w, h, shellLcd, evaluateNightBlend());

            // Draw Emerald UI crisp at full output resolution clipped inside the GBA LCD screen!
            gbaShell.getLcdRect(w, h, dstR);
            c.save();
            c.clipRect(dstR);
            c.translate(dstR.left, dstR.top);
            c.scale(dstR.width() / EmeraldUi.SCREEN_W, dstR.height() / EmeraldUi.SCREEN_H);
            drawUiOverlays(c, now);
            c.restore();
        } else {
            c.drawColor(Color.BLACK);
            float scale = Math.min((float) w / EmeraldUi.SCREEN_W, (float) h / EmeraldUi.SCREEN_H);
            float ox = (w - EmeraldUi.SCREEN_W * scale) * 0.5f;
            float oy = (h - EmeraldUi.SCREEN_H * scale) * 0.5f;

            c.save();
            c.translate(ox, oy);
            c.scale(scale, scale);
            c.clipRect(0, 0, EmeraldUi.SCREEN_W, EmeraldUi.SCREEN_H);
            renderWorldAndTint(c, EmeraldUi.SCREEN_W, EmeraldUi.SCREEN_H, now, stepDuration);
            drawUiOverlays(c, now);
            c.restore();
        }

        boolean curtainMoving = curtain.step(now);
        if (curtain.value > 0.001f) {
            overlayPaint.setColor(Color.argb(Math.round(curtain.value * 255f), 0, 0, 0));
            c.drawRect(0, 0, w, h, overlayPaint);
        }

        if (uiMode == UiMode.DIALOGUE || needsAnim || curtainMoving || now - bannerStartMs < BANNER_SHOW_MS) {
            Idle.nextFrame(this, curtain);
        } else if (uiMode == UiMode.WORLD && pendingWarp == null) {
            removeCallbacks(patrolPulse);
            postDelayed(patrolPulse, PATROL_TICK_MS);
        }
    }

    private void renderWorldAndTint(Canvas c, int sw, int sh, long now, long stepDuration) {
        drawWorld(c, sw, sh, now, stepDuration);

        // Optional Hoenn sunset / night atmospheric tint
        int skyTint = evaluateSkyTint();
        if (skyTint != 0) {
            overlayPaint.setColor(skyTint);
            c.drawRect(0, 0, sw, sh, overlayPaint);
        }

        // Nurse Joy heal sparkle flash
        if (now < healFlashEndMs) {
            float ft = (healFlashEndMs - now) / 650f;
            float pulse = (float) Math.abs(Math.sin(ft * Math.PI * 3.0));
            overlayPaint.setColor(Color.argb(Math.round(pulse * 120f), 255, 255, 220));
            c.drawRect(0, 0, sw, sh, overlayPaint);
        }
    }

    private void drawUiOverlays(Canvas c, long now) {
        if (uiMode == UiMode.DIALOGUE) {
            List<String> page = dialogPages.get(dialogPageIdx);
            int totalChars = 0;
            for (String s : page) totalChars += s.length();
            int revealed = (int) Math.min(totalChars, (now - dialogPageStartMs) / TYPEWRITER_CHAR_MS);
            boolean complete = revealed >= totalChars;
            ui.drawDialogue(c, page, revealed, complete, now);
        } else if (uiMode == UiMode.MENU && menu.watch() != null) {
            ui.drawPokeNav(c, menu.watch(), host.watchNext());
        } else if (uiMode == UiMode.MENU) {
            ui.drawMenu(c, menu.page(), menu.selected(), menu.scroll());
        } else {
            ui.drawHintPill(c, computeContextHint());
        }

        long bDt = now - bannerStartMs;
        if (bDt < BANNER_SHOW_MS && uiMode == UiMode.WORLD) {
            float alpha = bDt < 200L ? bDt / 200f
                    : (bDt > BANNER_SHOW_MS - 280L ? Math.max(0f, (BANNER_SHOW_MS - bDt) / 280f) : 1f);
            ui.drawLocationBanner(c, bannerText, alpha);
        }

        if (pendingWarp != null) {
            float t = Math.min(1f, (float) (now - warpPhaseStartMs) / WARP_FADE_MS);
            float a = warpOut ? t : (1f - t);
            overlayPaint.setColor(Color.argb(Math.round(a * 255f), 0, 0, 0));
            c.drawRect(0, 0, EmeraldUi.SCREEN_W, EmeraldUi.SCREEN_H, overlayPaint);
        }
    }

    private void drawWorld(Canvas c, int sw, int sh, long now, long stepDuration) {
        Bitmap mapBmp = mapBmps.get(curMap);
        int mapW = curMap.cols * TILE;
        int mapH = curMap.rows * TILE;

        float frac = moving ? Math.min(1f, (float) (now - moveStartMs) / stepDuration) : 1f;
        float pxPx = moving ? (moveFromX + (playerX - moveFromX) * frac) * TILE : playerX * TILE;
        float pyPx = moving ? (moveFromY + (playerY - moveFromY) * frac) * TILE : playerY * TILE;

        int camX, camY;
        if (mapW <= sw) {
            camX = -(sw - mapW) / 2;
        } else {
            camX = Math.round(pxPx + 8f - sw * 0.5f);
            camX = Math.max(0, Math.min(mapW - sw, camX));
        }
        if (mapH <= sh) {
            camY = -(sh - mapH) / 2;
        } else {
            camY = Math.round(pyPx + 8f - sh * 0.5f);
            camY = Math.max(0, Math.min(mapH - sh, camY));
        }

        c.save();
        c.translate(-camX, -camY);
        c.drawColor(Color.BLACK);
        c.drawBitmap(mapBmp, 0, 0, bmpPaint);

        // Animated Hoenn ocean water, breaking beach surf, swaying flowers, sand footprints & Mr. Briney's Boat!
        if (curMap == MapId.EXT) {
            drawAnimatedExtTiles(c, camX, camY, sw, sh, now);
            drawFootprints(c, now);
            drawBrineyBoat(c, now);
        }

        // Y-sort NPCs + Player smoothly by feet Y for authentic 2.5D depth
        drawSorted.clear();
        for (int i = 0; i < world.npcs.size(); i++) {
            Npc n = world.npcs.get(i);
            if (n.map == curMap) drawSorted.add(n);
        }
        Collections.sort(drawSorted, Comparator.comparingInt(n -> Math.round(npcWorldY(n, now))));

        boolean nightTint = (curMap == MapId.EXT && evaluateNightBlend() > 0.6f);
        bmpPaint.setColorFilter(nightTint ? nightSpriteFilter : null);

        int pFeetY = Math.round(pyPx) + 15;
        boolean playerDrawn = false;
        for (int i = 0; i < drawSorted.size(); i++) {
            Npc n = drawSorted.get(i);
            int nFeetY = Math.round(npcWorldY(n, now)) + 15;
            if (!playerDrawn && pFeetY <= nFeetY) {
                drawPlayer(c, Math.round(pxPx), Math.round(pyPx), frac);
                playerDrawn = true;
            }
            drawNpc(c, n, now);
        }
        if (!playerDrawn) {
            drawPlayer(c, Math.round(pxPx), Math.round(pyPx), frac);
        }
        bmpPaint.setColorFilter(null);

        // Authentic GBA top-layer overhangs (roofs, canopies, beach umbrellas, museum cases, counters)
        Bitmap overBmp = overBmps.get(curMap);
        if (overBmp != null) {
            c.drawBitmap(overBmp, 0, 0, bmpPaint);
        }

        // Gliding Hoenn Wingulls overhead (above roofs & umbrellas with soft shadows!)
        if (curMap == MapId.EXT) {
            drawWingulls(c, camX, camY, sw, sh, now);
        }

        // Stall signboard tags for Market NPCs in view
        if (uiMode == UiMode.WORLD || uiMode == UiMode.DIALOGUE) {
            for (int i = 0; i < drawSorted.size(); i++) {
                Npc n = drawSorted.get(i);
                if (n.tag != null) {
                    int nx = Math.round(npcWorldX(n, now)) + 8;
                    int ny = Math.round(npcWorldY(n, now)) - 20;
                    if (nx >= camX - 24 && nx <= camX + sw + 24
                            && ny >= camY - 14 && ny <= camY + sh) {
                        ui.drawStallTag(c, n.tag, nx, ny);
                    }
                }
            }
        }

        c.restore();
    }

    private void drawAnimatedExtTiles(Canvas c, int camX, int camY, int sw, int sh, long now) {
        int x0 = Math.max(0, camX / TILE);
        int x1 = Math.min(curMap.cols - 1, (camX + sw) / TILE + 1);
        int y0 = Math.max(0, camY / TILE);
        int y1 = Math.min(curMap.rows - 1, (camY + sh) / TILE + 1);

        int wf = (int) ((now / 260L) & 7);
        int ff = (int) ((now / 280L) & 3);
        float surfWave = 0.5f + 0.5f * (float) Math.sin(now * 0.0036);

        for (int y = y0; y <= y1; y++) {
            int py = y * TILE;
            for (int x = x0; x <= x1; x++) {
                char ch = world.tileAt(MapId.EXT, x, y);
                int px = x * TILE;
                if (ch == '~') {
                    srcR.set(wf * TILE, 0, (wf + 1) * TILE, TILE);
                    dstR.set(px, py, px + TILE, py + TILE);
                    c.drawBitmap(waterAnimBmp, srcR, dstR, bmpPaint);
                } else if (ch == 'f') {
                    srcR.set(ff * TILE, 0, (ff + 1) * TILE, TILE);
                    dstR.set(px, py, px + TILE, py + TILE);
                    c.drawBitmap(flowerAnimBmp, srcR, dstR, bmpPaint);
                } else if (ch == 's' && y >= 60) {
                    // Subtle breaking shoreline sea-foam when beach sand borders water/shoreline directly below
                    char below = world.tileAt(MapId.EXT, x, y + 1);
                    if (below == '#' || below == '~') {
                        int foamAlpha = Math.round(40 + surfWave * 95);
                        int foamY = py + TILE - 1 + Math.round((1f - surfWave) * 3f);
                        overlayPaint.setColor(Color.argb(foamAlpha, 232, 246, 255));
                        c.drawRect(px + 1, foamY, px + TILE - 1, foamY + 2, overlayPaint);
                    }
                }
            }
        }
    }

    private void drawFootprints(Canvas c, long now) {
        for (int i = 0; i < footprints.size(); i++) {
            Footprint fp = footprints.get(i);
            float age = (now - fp.createdMs) / (float) FOOTPRINT_LIFE_MS;
            if (age >= 1f) continue;
            int alpha = Math.round((1f - age) * 145f);
            overlayPaint.setColor(Color.argb(alpha, 168, 138, 86));
            int px = fp.tx * TILE;
            int py = fp.ty * TILE;
            if (fp.bike) {
                // Mach Bike tire tread track across the sand
                if (fp.dir == SlateportMap.DIR_LEFT || fp.dir == SlateportMap.DIR_RIGHT) {
                    c.drawRect(px + 2, py + 11, px + 14, py + 13, overlayPaint);
                } else {
                    c.drawRect(px + 7, py + 2, px + 9, py + 14, overlayPaint);
                }
            } else {
                // Classic Hoenn dual sand footprints
                if (fp.dir == SlateportMap.DIR_LEFT || fp.dir == SlateportMap.DIR_RIGHT) {
                    c.drawRect(px + 4, py + 9, px + 7, py + 11, overlayPaint);
                    c.drawRect(px + 9, py + 12, px + 12, py + 14, overlayPaint);
                } else {
                    c.drawRect(px + 4, py + 6, px + 7, py + 9, overlayPaint);
                    c.drawRect(px + 9, py + 10, px + 12, py + 13, overlayPaint);
                }
            }
        }
    }

    private void drawBrineyBoat(Canvas c, long now) {
        // Mr. Briney's boat sailing periodically east & west along the Route 109 ocean horizon!
        long cyc = (now - ambientEpochMs) % 36000L;
        boolean eastbound = cyc < 18000L;
        long phaseDt = cyc % 18000L;
        if (phaseDt >= 13500L) return;

        float t = phaseDt / 13500f;
        int mapW = curMap.cols * TILE;
        int bx = eastbound
                ? Math.round(-40f + t * (mapW + 80f))
                : Math.round((mapW + 40f) - t * (mapW + 80f));
        int bob = Math.round((float) Math.sin(now * 0.006) * 1.4f);
        int by = 85 * TILE + 2 + bob;

        // Animated white V-wake ripples behind stern
        int wakeX = eastbound ? (bx - 12) : (bx + 32);
        int wa = 110 + (int) (Math.sin(now * 0.015) * 40);
        overlayPaint.setColor(Color.argb(wa, 224, 242, 255));
        c.drawRect(wakeX, by + 20, wakeX + 12, by + 22, overlayPaint);
        c.drawRect(wakeX + (eastbound ? -6 : 6), by + 17, wakeX + (eastbound ? 6 : 18), by + 19, overlayPaint);

        int srcX = eastbound ? 32 : 0; // frame 0 faces left, frame 1 faces right
        srcR.set(srcX, 0, srcX + 32, 32);
        dstR.set(bx, by, bx + 32, by + 32);
        c.drawBitmap(boatBmp, srcR, dstR, bmpPaint);
    }

    private void drawWingulls(Canvas c, int camX, int camY, int sw, int sh, long now) {
        // 3 Wingulls gliding lazily over Route 109 beach & Slateport Harbor
        int[][] specs = {
                {64, 64 * TILE, 18, 0},
                {360, 72 * TILE, 15, 2200},
                {220, 14 * TILE, 14, 5100}
        };
        int mapW = curMap.cols * TILE;
        int wf = (int) ((now / 220L) & 1); // frames 4..5 of wingull.png are side-gliding wings!
        for (int i = 0; i < specs.length; i++) {
            int speed = specs[i][2];
            long dt = now - ambientEpochMs + specs[i][3];
            int gx = (int) (((specs[i][0] - (dt * speed) / 1000L) % (mapW + 80) + (mapW + 80)) % (mapW + 80)) - 40;
            int gy = specs[i][1] + Math.round((float) Math.sin(dt * 0.0022 + i) * 14f);
            if (gx + 20 < camX || gx - 20 > camX + sw || gy + 36 < camY || gy - 20 > camY + sh) continue;

            // Soft ground shadow 20px below Wingull
            overlayPaint.setColor(0x50000000);
            c.drawOval(gx + 3, gy + 20, gx + 13, gy + 24, overlayPaint);

            // Side-flying Wingull frames (index 4 and 5 in 96x16 strip)
            int col = 4 + wf;
            srcR.set(col * 16, 0, (col + 1) * 16, 16);
            dstR.set(gx, gy, gx + 16, gy + 16);
            c.drawBitmap(wingullBmp, srcR, dstR, bmpPaint);
        }
    }

    private float npcWorldX(Npc n, long now) {
        if (!n.moving) return n.x * TILE;
        float f = Math.min(1f, (float) (now - n.moveStartMs) / NPC_STEP_MS);
        return (n.moveFromX + (n.x - n.moveFromX) * f) * TILE;
    }

    private float npcWorldY(Npc n, long now) {
        if (!n.moving) return n.y * TILE;
        float f = Math.min(1f, (float) (now - n.moveStartMs) / NPC_STEP_MS);
        return (n.moveFromY + (n.y - n.moveFromY) * f) * TILE;
    }

    private void drawPlayer(Canvas c, int px, int py, float frac) {
        if (curMap == MapId.EXT && onBike) {
            Bitmap sheet = useBrendan ? brendanBikeBmp : mayBikeBmp;
            int frame = 0;
            if (moving && frac >= 0.15f && frac <= 0.85f) {
                frame = ((stepCount & 1) == 0) ? 1 : 2;
            }
            srcR.set(frame * 32, playerDir * 32, (frame + 1) * 32, (playerDir + 1) * 32);
            dstR.set(px - 8, py - 14, px + 24, py + 18);
            c.drawBitmap(sheet, srcR, dstR, bmpPaint);
            return;
        }
        Bitmap sheet = useBrendan ? brendanBmp : mayBmp;
        int frame = 0;
        if (moving) {
            if (frac < 0.25f || frac >= 0.75f) {
                frame = 3;
            } else {
                frame = ((stepCount & 1) == 0) ? 4 : 5;
            }
        }
        srcR.set(frame * 16, playerDir * 24, (frame + 1) * 16, (playerDir + 1) * 24);
        dstR.set(px, py - 8, px + 16, py + 16);
        c.drawBitmap(sheet, srcR, dstR, bmpPaint);
    }

    private void drawNpc(Canvas c, Npc n, long now) {
        int frame = 0;
        if (n.moving) {
            float f = Math.min(1f, (float) (now - n.moveStartMs) / NPC_STEP_MS);
            frame = (f < 0.25f || f >= 0.75f) ? 0 : (((n.stepCount & 1) == 0) ? 1 : 2);
        }
        int col = n.dir * 3 + frame;
        int sx = col * 16;
        int sy = n.spriteRow * 24;
        int dx = Math.round(npcWorldX(n, now));
        int dy = Math.round(npcWorldY(n, now));
        srcR.set(sx, sy, sx + 16, sy + 24);
        dstR.set(dx, dy - 8, dx + 16, dy + 16);
        c.drawBitmap(npcsBmp, srcR, dstR, bmpPaint);
    }

    private String computeContextHint() {
        Npc npc = world.interactNpc(curMap, playerX, playerY, playerDir);
        if (npc != null) return "OK: Talk to " + npc.name + "   Menu: Start";
        int tx = playerX + SlateportMap.DX[playerDir];
        int ty = playerY + SlateportMap.DY[playerDir];
        Sign sign = world.signAt(curMap, tx, ty);
        if (sign != null) return "OK: Read   Menu: Start";
        return "Walk: D-Pad   Menu/Back: Start Menu";
    }

    boolean handleKey(KeyEvent e) {
        int k = e.getKeyCode();
        int action = e.getAction();
        updateShellButtons(k, action == KeyEvent.ACTION_DOWN);

        if (action == KeyEvent.ACTION_UP) {
            int dir = PokeKeys.direction(k);
            if (dir != -1 && dir == heldDir) heldDir = -1;
            if (PokeKeys.isOk(k) && uiMode == UiMode.MENU) menu.okReleased();
            invalidate();
            return dir != -1 || PokeKeys.isOk(k) || PokeKeys.isBack(k) || PokeKeys.isMenu(k) || k == KeyEvent.KEYCODE_BUTTON_L1 || k == KeyEvent.KEYCODE_Q;
        }
        if (action != KeyEvent.ACTION_DOWN) return false;

        if (pendingWarp != null) return true;

        // Quick GBA Shell / Widescreen toggle via LB / Q
        if ((k == KeyEvent.KEYCODE_BUTTON_L1 || k == KeyEvent.KEYCODE_Q) && e.getRepeatCount() == 0 && uiMode == UiMode.WORLD) {
            toggleShellFraming();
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
            if (down) gbaShell.pressedDir = d;
            else if (gbaShell.pressedDir == d) gbaShell.pressedDir = -1;
        } else if (PokeKeys.isOk(k)) {
            gbaShell.pressedA = down;
        } else if (PokeKeys.isBack(k)) {
            gbaShell.pressedB = down;
        } else if (PokeKeys.isMenu(k)) {
            gbaShell.pressedStart = down;
        }
    }

    private void tryStartStep(int dir, long now) {
        playerDir = dir;
        int nx = playerX + SlateportMap.DX[dir];
        int ny = playerY + SlateportMap.DY[dir];

        Warp directWarp = world.warpAt(curMap, nx, ny);
        if (directWarp != null || world.isWalkable(curMap, nx, ny)) {
            // Leave fading beach sand footprint when stepping off a Route 109 sand tile!
            if (curMap == MapId.EXT && world.isSand(MapId.EXT, playerX, playerY)) {
                if (footprints.size() >= 24) footprints.remove(0);
                footprints.add(new Footprint(playerX, playerY, dir, onBike, now));
            }
            moveFromX = playerX;
            moveFromY = playerY;
            playerX = nx;
            playerY = ny;
            moving = true;
            stepCount++;
            moveStartMs = now;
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
        syncZoneMusic(true);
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
        if ((curMap == MapId.PC && w.dstMap == MapId.PC2) || (curMap == MapId.PC2 && w.dstMap == MapId.PC)) {
            sfx.escalator();
        } else if (w.dstMap == MapId.EXT && curMap != MapId.EXT) {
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
        footprints.clear();
        syncZoneMusic(false);
        resetBanner();
    }

    private void interactFacing() {
        Npc npc = world.interactNpc(curMap, playerX, playerY, playerDir);
        if (npc != null) {
            if (npc.moving) {
                npc.moving = false;
                npc.moveFromX = npc.x;
                npc.moveFromY = npc.y;
            }
            npc.dir = PokeKeys.opposite(playerDir);
            sfx.confirm();
            startDialogue(npc.greeting, npc.role);
            return;
        }
        int tx = playerX + SlateportMap.DX[playerDir];
        int ty = playerY + SlateportMap.DY[playerDir];
        Sign sign = world.signAt(curMap, tx, ty);
        if (sign != null) {
            if (curMap == MapId.PC && tx == 10 && ty == 1) {
                sfx.pcOn();
            } else {
                sfx.confirm();
            }
            startDialogue(sign.text, sign.actionRole);
            return;
        }
        Warp w = world.warpAt(curMap, tx, ty);
        if (w != null) {
            startWarp(w, SystemClock.uptimeMillis());
        }
    }

    private void startDialogue(String text, Role afterRole) {
        heldDir = -1;
        dialogPages.clear();
        List<String> wrapped = ui.wrapText(text, EmeraldUi.SCREEN_W - 44);
        for (int i = 0; i < wrapped.size(); i += 2) {
            List<String> page = new ArrayList<>(2);
            page.add(wrapped.get(i));
            if (i + 1 < wrapped.size()) page.add(wrapped.get(i + 1));
            dialogPages.add(page);
        }
        dialogPageIdx = 0;
        dialogPageStartMs = SystemClock.uptimeMillis();
        postDialogRole = (afterRole == Role.FLAVOR || afterRole == Role.MARKET_GREETER) ? null : afterRole;
        uiMode = UiMode.DIALOGUE;
        invalidate();
    }

    private void advanceDialogue(boolean cancelEarly) {
        long now = SystemClock.uptimeMillis();
        List<String> page = dialogPages.get(dialogPageIdx);
        int totalChars = 0;
        for (String s : page) totalChars += s.length();
        int revealed = (int) ((now - dialogPageStartMs) / TYPEWRITER_CHAR_MS);

        if (!cancelEarly && revealed < totalChars) {
            dialogPageStartMs = now - totalChars * TYPEWRITER_CHAR_MS;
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
        if (nextRole == Role.BIKE) {
            uiMode = UiMode.WORLD;
            toggleBike();
        } else if (nextRole == Role.TOGGLE_TRAINER) {
            uiMode = UiMode.WORLD;
            toggleTrainer();
        } else if (nextRole == Role.TOGGLE_SHELL) {
            uiMode = UiMode.WORLD;
            toggleShellFraming();
        } else if (nextRole == Role.CYCLE_TIME) {
            uiMode = UiMode.WORLD;
            cycleSkyMode();
        } else if (nextRole == Role.CENTER_NURSE) {
            healFlashEndMs = SystemClock.uptimeMillis() + 650L;
            sfx.confirm();
            menu.open(() -> rolePage(nextRole));
        } else if (nextRole != null && nextRole != Role.FLAVOR) {
            sfx.confirm();
            menu.open(() -> rolePage(nextRole));
        } else {
            uiMode = UiMode.WORLD;
            invalidate();
        }
    }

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

        /** The menu stays, to come back to. */
        @Override public void launched() { }

        @Override public void say(String text) { startDialogue(text, null); }

        @Override public void moveSound() { sfx.blip(); }

        @Override public void selectSound() { sfx.confirm(); }

        @Override public void launchSound() { sfx.shop(); }

        @Override public void openSound() { sfx.winOpen(); }

        @Override public int rows(boolean wide) { return wide ? 6 : 10; }

        @Override public int watchRows() { return 6; }

        @Override public void options(PokeMenu.Page page, Catalog.App app) {
            page.title = clipTitle(app.label);
            cancel(page, menu::back);
        }
    }

    private void openStartMenu() {
        sfx.winOpen();
        menu.open(this::startPage);
    }

    private PokeMenu.Page startPage() {
        boolean onRoute = curMap == MapId.EXT && playerY >= 60;
        PokeMenu.Page p = menu.newPage(onRoute ? "ROUTE 109" : curMap.bannerTitle, false);
        p.footer = "OK: Open   Back: Close";
        p.watchNext("POKENAV");
        role(p, "THEMES", Role.THEMES);
        role(p, "APPS", Role.APPS);
        role(p, "GAMES", Role.GAMES);
        role(p, "MEDIA & TV", Role.MEDIA);
        role(p, "INPUTS", Role.INPUTS);
        role(p, "SETTINGS", Role.SETTINGS);
        choice(p, "BIKE", onBike ? "ON" : "OFF", this::toggleBike);
        choice(p, "VIEW", useShell ? "GBA" : "WIDE", this::toggleShellFraming);
        choice(p, "SKY", skyMode.label, this::cycleSkyMode);
        choice(p, "HERO", useBrendan ? "BRENDAN" : "MAY", this::toggleTrainer);
        p.add("SORT", host.appSort().shortLabel, menu::nextSort);
        warp(p, "POKECENTER", MapId.PC, 7, 7, SlateportMap.DIR_UP);
        warp(p, "POKE MART", MapId.MART, 3, 6, SlateportMap.DIR_UP);
        warp(p, "MUSEUM", MapId.MUSEUM, 9, 7, SlateportMap.DIR_UP);
        warp(p, "HARBOR", MapId.HARBOR, 11, 13, SlateportMap.DIR_UP);
        if (curMap != MapId.EXT || onRoute) warp(p, "SLATEPORT", MapId.EXT, 13, 28, SlateportMap.DIR_DOWN);
        else warp(p, "ROUTE 109", MapId.EXT, 19, 66, SlateportMap.DIR_DOWN);
        return p.add("REPLAY INTRO", "", this::replayIntro);
    }

    private PokeMenu.Page rolePage(Role role) {
        PokeMenu.Page p;
        switch (role) {
            case APPS:
                p = menu.newPage("TV APPS", true).apps(a -> true, a -> isGame(a) ? "GAME" : "");
                p.footer = p.items.isEmpty() ? "" : "OK: Open   Menu/Hold: Options";
                return p;
            case GAMES:
                p = menu.newPage("GAMES & CONSOLES", true).apps(a -> isGame(a) || looksLikeGameTool(a), a -> "GAME");
                p.footer = p.items.isEmpty() ? "Install games or open Play Store" : "OK: Launch   Menu/Hold: Options";
                return p;
            case MEDIA:
                p = menu.newPage("MEDIA & LIVE TV", true).media("PokéNav: Up Next", "VIDEO", "MUSIC");
                p.footer = p.items.isEmpty() ? "" : "OK: Open   Menu/Hold: Options";
                return p;
            case INPUTS:
                p = menu.newPage("TV INPUTS", true).inputs("HDMI/TV");
                p.footer = p.items.isEmpty() ? "No external TV inputs detected" : "OK: Switch Input";
                return p;
            case THEMES:
                p = menu.newPage("SWITCH THEME", true).themes(GbaTheme.ID, "ACTIVE");
                p.footer = "OK: Switch Theme";
                return p;
            case SETTINGS:
                p = menu.newPage("TV SETTINGS", true).settings();
                p.footer = "OK: Open Setting";
                return p;
            case CENTER_NURSE:
                p = menu.newPage("POKEMON CENTER", false);
                role(p, "SWITCH THEME", Role.THEMES);
                unhide(p);
                p.add("REPLAY INTRO", "", this::replayIntro);
                break;
            case MART_CLERK:
                p = menu.newPage("POKE MART", false);
                role(p, "ALL APPS", Role.APPS);
                role(p, "GAMES", Role.GAMES);
                role(p, "MEDIA & TV", Role.MEDIA);
                role(p, "TV INPUTS", Role.INPUTS);
                break;
            case UTILITIES:
                p = menu.newPage("ARCHIVE KEEPER", false);
                unhide(p);
                role(p, "THEMES", Role.THEMES);
                p.add("REPLAY INTRO", "", this::replayIntro);
                role(p, "TV SETTINGS", Role.SETTINGS);
                break;
            default:
                throw new IllegalArgumentException(role + " has no menu");
        }
        cancel(p, menu::close);
        return p;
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

    private void unhide(PokeMenu.Page p) { p.add("UNHIDE (" + host.hiddenApps().count() + ")", "", menu::showHidden); }

    private void cancel(PokeMenu.Page p, Runnable leave) {
        p.add("CANCEL", "", () -> {
            sfx.blip();
            leave.run();
        });
    }

    private void replayIntro() {
        sfx.confirm();
        menu.close();
        callbacks.replayBootIntro();
    }

    private static boolean isGame(Catalog.App app) { return app.game || app.kind == Catalog.Kind.GAME; }

    private static boolean looksLikeGameTool(Catalog.App app) {
        String s = (app.label + " " + app.pkg).toLowerCase(Locale.US);
        return s.contains("retroarch") || s.contains("dolphin") || s.contains("ppsspp")
                || s.contains("mupen") || s.contains("aethersx") || s.contains("nethersx")
                || s.contains("duckstation") || s.contains("moonlight") || s.contains("steam");
    }

    private static String clipTitle(String s) {
        return s.length() <= 14 ? s : s.substring(0, 12) + "..";
    }
}
