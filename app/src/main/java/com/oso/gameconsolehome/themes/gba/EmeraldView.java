package com.oso.gameconsolehome.themes.gba;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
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
import com.oso.gameconsolehome.themes.gba.EmeraldUi.MenuItem;
import com.oso.gameconsolehome.themes.gba.SlateportMap.MapId;
import com.oso.gameconsolehome.themes.gba.SlateportMap.Npc;
import com.oso.gameconsolehome.themes.gba.SlateportMap.Role;
import com.oso.gameconsolehome.themes.gba.SlateportMap.Sign;
import com.oso.gameconsolehome.themes.gba.SlateportMap.Warp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

/**
 * Interactive Pokemon Emerald Slateport City launcher world (384 x 216 logical pixels,
 * integer-scaled on 1080p TV). Supports free walking inside Slateport City, enterable
 * Pokemon Center and PokeMart interiors, Market vendors, Emerald dialogue boxes,
 * scrollable Catalog menus, AppActions, and a quick Emerald Start Menu.
 */
final class EmeraldView extends View {
    private static final int TILE = 16;
    private static final long STEP_MS = 135L;
    private static final long NPC_STEP_MS = 230L;
    private static final long PATROL_TICK_MS = 120L;
    private static final long WARP_FADE_MS = 180L;
    private static final long TYPEWRITER_CHAR_MS = 22L;
    private static final long BANNER_SHOW_MS = 2200L;

    interface Callbacks {
        void replayBootIntro();
        void refreshCatalog();
    }

    private enum UiMode { WORLD, DIALOGUE, MENU }

    private enum MenuKind {
        START, CATALOG, ACTION_SUBMENU
    }

    private static final class IntentPayload {
        final Intent intent;
        final String fallbackPkg;
        IntentPayload(Intent intent, String fallbackPkg) {
            this.intent = intent;
            this.fallbackPkg = fallbackPkg;
        }
    }

    private static final class ActionPayload {
        final String choice;
        final Catalog.App app;
        ActionPayload(String choice, Catalog.App app) {
            this.choice = choice;
            this.app = app;
        }
    }

    private static final class SpecialPayload {
        final String key;
        SpecialPayload(String key) { this.key = key; }
    }

    private final Theme.Host host;
    private final Callbacks callbacks;
    private final EmeraldUi ui;
    private final GbaSfx sfx;
    private final GbaBgm bgm;
    private GbaBgm.Zone curMusicZone;
    private final SlateportMap world = new SlateportMap();

    private final EnumMap<MapId, Bitmap> mapBmps = new EnumMap<>(MapId.class);
    private final Bitmap mayBmp;
    private final Bitmap npcsBmp;
    private final Bitmap umbrellasBmp;
    private final Bitmap roofsBmp;

    private static final int[][] UMBRELLAS = {
        {18, 62, 0}, {24, 62, 0}, {12, 66, 0},
        {9,  64, 1}, {15, 64, 1}, {21, 64, 1}, {27, 64, 1}, {16, 70, 1}, {24, 70, 1},
        {13, 72, 2}, {20, 72, 2}, {27, 72, 2},
    };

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

    private MenuKind menuKind = MenuKind.START;
    private Role activeRole;
    private String menuTitle = "";
    private boolean menuWide;
    private String menuFooter = "";
    private List<MenuItem> menuItems = Collections.emptyList();
    private int menuSel;
    private int menuScroll;
    // Saved parent catalog menu so backing out of AppActions returns seamlessly
    private Role savedRole;
    private int savedSel, savedScroll;
    private boolean catalogFromStart;
    private int savedStartSel;
    private boolean longPressHandled;

    EmeraldView(Context ctx, Theme.Host host, Callbacks callbacks) {
        super(ctx);
        this.host = host;
        this.callbacks = callbacks;
        this.ui = new EmeraldUi(ctx);
        this.sfx = new GbaSfx(ctx);
        this.bgm = new GbaBgm(ctx);
        this.curMusicZone = GbaBgm.zoneFor(curMap, playerY);
        this.bgm.setZone(curMap, playerY);

        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bmpPaint.setDither(false);
        overlayPaint.setAntiAlias(false);
        overlayPaint.setStyle(Paint.Style.FILL);

        for (MapId id : MapId.values()) {
            mapBmps.put(id, EmeraldUi.loadAssetBitmap(ctx.getAssets(), id.assetPath));
        }
        mayBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/may.png");
        npcsBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/npcs.png");
        umbrellasBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/umbrellas.png");
        roofsBmp = EmeraldUi.loadAssetBitmap(ctx.getAssets(), "gba/emerald/roofs.png");

        curtain.set(0);
        bannerStartMs = SystemClock.uptimeMillis();
        setFocusable(true);
    }

    void release() {
        removeCallbacks(patrolPulse);
        sfx.release();
        bgm.release();
    }

    void setBgmActive(boolean active) {
        if (active) {
            bgm.setZone(curMap, playerY);
        }
        bgm.setActive(active);
    }

    void setBgmDucked(boolean ducked) {
        bgm.setDucked(ducked);
    }

    private void syncZoneMusic(boolean fromStep) {
        GbaBgm.Zone next = GbaBgm.zoneFor(curMap, playerY);
        if (next != curMusicZone) {
            curMusicZone = next;
            bgm.setZone(curMap, playerY);
            if (fromStep && curMap == MapId.EXT) {
                resetBanner();
            }
        }
    }

    void resetBanner() {
        bannerText = (curMap == MapId.EXT && playerY >= 58) ? "ROUTE 109" : curMap.bannerTitle;
        bannerStartMs = SystemClock.uptimeMillis();
        invalidate();
    }

    void onCatalogChanged() {
        if (uiMode == UiMode.MENU && menuKind == MenuKind.CATALOG && activeRole != null) {
            int prevSel = menuSel;
            openRoleMenu(activeRole);
            menuSel = Math.max(0, Math.min(prevSel, menuItems.size() - 1));
            clampScroll();
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = SystemClock.uptimeMillis();
        boolean needsAnim = false;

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
            if (now - moveStartMs >= STEP_MS) {
                finishStep(now);
            }
        }

        boolean npcMoving = world.stepNpcs(
                curMap, playerX, playerY, moveFromX, moveFromY, moving,
                now, NPC_STEP_MS, uiMode != UiMode.WORLD || pendingWarp != null);
        if (npcMoving) needsAnim = true;

        c.drawColor(Color.BLACK);

        float scale = Math.min((float) w / EmeraldUi.SCREEN_W, (float) h / EmeraldUi.SCREEN_H);
        float ox = (w - EmeraldUi.SCREEN_W * scale) * 0.5f;
        float oy = (h - EmeraldUi.SCREEN_H * scale) * 0.5f;

        c.save();
        c.translate(ox, oy);
        c.scale(scale, scale);
        c.clipRect(0, 0, EmeraldUi.SCREEN_W, EmeraldUi.SCREEN_H);

        drawWorld(c, now);

        if (uiMode == UiMode.DIALOGUE) {
            List<String> page = dialogPages.get(dialogPageIdx);
            int totalChars = 0;
            for (String s : page) totalChars += s.length();
            int revealed = (int) Math.min(totalChars, (now - dialogPageStartMs) / TYPEWRITER_CHAR_MS);
            boolean complete = revealed >= totalChars;
            ui.drawDialogue(c, page, revealed, complete, now);
            needsAnim = true;
        } else if (uiMode == UiMode.MENU) {
            ui.drawMenu(c, menuTitle, menuItems, menuSel, menuScroll, menuWide, menuFooter);
        } else {
            String hint = computeContextHint();
            ui.drawHintPill(c, hint);
        }

        // Location slide-in banner
        long bDt = now - bannerStartMs;
        if (bDt < BANNER_SHOW_MS && uiMode == UiMode.WORLD) {
            needsAnim = true;
            float alpha = bDt < 200L ? bDt / 200f
                    : (bDt > BANNER_SHOW_MS - 280L ? Math.max(0f, (BANNER_SHOW_MS - bDt) / 280f) : 1f);
            ui.drawLocationBanner(c, bannerText, alpha);
        }

        // Warp fade curtain
        if (pendingWarp != null) {
            float t = Math.min(1f, (float) (now - warpPhaseStartMs) / WARP_FADE_MS);
            float a = warpOut ? t : (1f - t);
            overlayPaint.setColor(Color.argb(Math.round(a * 255f), 0, 0, 0));
            c.drawRect(0, 0, EmeraldUi.SCREEN_W, EmeraldUi.SCREEN_H, overlayPaint);
        }

        c.restore();

        boolean curtainMoving = curtain.step(now);
        if (curtain.value > 0.001f) {
            overlayPaint.setColor(Color.argb(Math.round(curtain.value * 255f), 0, 0, 0));
            c.drawRect(0, 0, w, h, overlayPaint);
        }

        if (needsAnim || curtainMoving) {
            postInvalidateOnAnimation();
        } else if (uiMode == UiMode.WORLD && pendingWarp == null) {
            removeCallbacks(patrolPulse);
            postDelayed(patrolPulse, PATROL_TICK_MS);
        }
    }

    private void drawWorld(Canvas c, long now) {
        Bitmap mapBmp = mapBmps.get(curMap);
        int mapW = curMap.cols * TILE;
        int mapH = curMap.rows * TILE;

        float frac = moving ? Math.min(1f, (float) (now - moveStartMs) / STEP_MS) : 1f;
        float pxPx = moving ? (moveFromX + (playerX - moveFromX) * frac) * TILE : playerX * TILE;
        float pyPx = moving ? (moveFromY + (playerY - moveFromY) * frac) * TILE : playerY * TILE;

        int camX, camY;
        if (mapW <= EmeraldUi.SCREEN_W) {
            camX = -(EmeraldUi.SCREEN_W - mapW) / 2;
        } else {
            camX = Math.round(pxPx + 8f - EmeraldUi.SCREEN_W * 0.5f);
            camX = Math.max(0, Math.min(mapW - EmeraldUi.SCREEN_W, camX));
        }
        if (mapH <= EmeraldUi.SCREEN_H) {
            camY = -(EmeraldUi.SCREEN_H - mapH) / 2;
        } else {
            camY = Math.round(pyPx + 8f - EmeraldUi.SCREEN_H * 0.5f);
            camY = Math.max(0, Math.min(mapH - EmeraldUi.SCREEN_H, camY));
        }

        c.save();
        c.translate(-camX, -camY);
        c.drawColor(Color.BLACK);
        c.drawBitmap(mapBmp, 0, 0, bmpPaint);

        // Y-sort NPCs + Player smoothly by feet Y for authentic 2.5D depth
        drawSorted.clear();
        for (int i = 0; i < world.npcs.size(); i++) {
            Npc n = world.npcs.get(i);
            if (n.map == curMap) drawSorted.add(n);
        }
        Collections.sort(drawSorted, Comparator.comparingInt(n -> Math.round(npcWorldY(n, now))));

        int pFeetY = Math.round(pyPx) + 15;
        boolean playerDrawn = false;
        for (int i = 0; i < drawSorted.size(); i++) {
            Npc n = drawSorted.get(i);
            int nFeetY = Math.round(npcWorldY(n, now)) + 15;
            if (!playerDrawn && pFeetY <= nFeetY) {
                drawMay(c, Math.round(pxPx), Math.round(pyPx), frac);
                playerDrawn = true;
            }
            drawNpc(c, n, now);
        }
        if (!playerDrawn) {
            drawMay(c, Math.round(pxPx), Math.round(pyPx), frac);
        }

        // Foreground canopy overhangs (peach archways) & interior counter fronts above Nurse Joy / Clerks
        drawForegroundOverlays(c, mapBmp);

        // Stall signboard tags for Market NPCs in view
        if (uiMode == UiMode.WORLD || uiMode == UiMode.DIALOGUE) {
            for (int i = 0; i < drawSorted.size(); i++) {
                Npc n = drawSorted.get(i);
                if (n.tag != null) {
                    int nx = Math.round(npcWorldX(n, now)) + 8;
                    int ny = Math.round(npcWorldY(n, now)) - 20;
                    if (nx >= camX - 24 && nx <= camX + EmeraldUi.SCREEN_W + 24
                            && ny >= camY - 14 && ny <= camY + EmeraldUi.SCREEN_H) {
                        ui.drawStallTag(c, n.tag, nx, ny);
                    }
                }
            }
        }

        c.restore();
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

    private void drawMay(Canvas c, int px, int py, float frac) {
        int frame = 0;
        if (moving) {
            // Symmetric pass -> extended stride -> pass across each 135 ms tile step
            if (frac < 0.25f || frac >= 0.75f) {
                frame = 3;
            } else {
                frame = ((stepCount & 1) == 0) ? 4 : 5;
            }
        }
        srcR.set(frame * 16, playerDir * 24, (frame + 1) * 16, (playerDir + 1) * 24);
        dstR.set(px, py - 8, px + 16, py + 16);
        c.drawBitmap(mayBmp, srcR, dstR, bmpPaint);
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

    private void drawForegroundOverlays(Canvas c, Bitmap mapBmp) {
        if (curMap == MapId.EXT) {
            // Route 110 North Gatehouse peach canopy roof
            blitMapPatch(c, mapBmp, 17 * TILE, 7 * TILE, 21 * TILE, 8 * TILE + 13);
            // Slateport Market North Gatehouse peach canopy roof
            blitMapPatch(c, mapBmp, 8 * TILE, 30 * TILE, 13 * TILE, 31 * TILE + 13);
            // Sloped building roof overhangs (walk smoothly behind Fan Club, PokeMart, Lighthouse)
            blitAtlasPatch(c, roofsBmp, 0, 0, 80, 16, 2 * TILE, 22 * TILE);
            blitAtlasPatch(c, roofsBmp, 0, 16, 64, 32, 12 * TILE, 23 * TILE);
            blitAtlasPatch(c, roofsBmp, 0, 32, 32, 48, 32 * TILE, 51 * TILE);
            // Route 109 beach umbrella canopies drawn above May and strolling beachgoers
            for (int[] u : UMBRELLAS) {
                int sx = u[2] * 32;
                srcR.set(sx, 0, sx + 32, 29);
                dstR.set(u[0] * TILE, u[1] * TILE, u[0] * TILE + 32, u[1] * TILE + 29);
                c.drawBitmap(umbrellasBmp, srcR, dstR, bmpPaint);
            }
        } else if (curMap == MapId.PC) {
            // Nurse Joy's counter rim (y=46..64) so her upper body & hands show cleanly behind it
            blitMapPatch(c, mapBmp, 4 * TILE, 46, 10 * TILE, 64);
        } else if (curMap == MapId.PC2) {
            // Wireless Union Room counters
            blitMapPatch(c, mapBmp, 3 * TILE, 47, 13 * TILE, 68);
        } else if (curMap == MapId.MART) {
            // Official PokeMart vertical and horizontal L-counter fronts
            blitMapPatch(c, mapBmp, 2 * TILE, 28, 3 * TILE, 80);
            blitMapPatch(c, mapBmp, 0, 62, 3 * TILE, 80);
        }
    }

    private void blitMapPatch(Canvas c, Bitmap mapBmp, int l, int t, int r, int b) {
        srcR.set(l, t, r, b);
        dstR.set(l, t, r, b);
        c.drawBitmap(mapBmp, srcR, dstR, bmpPaint);
    }

    private void blitAtlasPatch(Canvas c, Bitmap atlas, int sl, int st, int sr, int sb, int dl, int dt) {
        srcR.set(sl, st, sr, sb);
        dstR.set(dl, dt, dl + (sr - sl), dt + (sb - st));
        c.drawBitmap(atlas, srcR, dstR, bmpPaint);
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

        if (action == KeyEvent.ACTION_UP) {
            int dir = dirFromKey(k);
            if (dir != -1 && dir == heldDir) heldDir = -1;
            if (isOkKey(k)) longPressHandled = false;
            return dir != -1 || isOkKey(k) || isBackKey(k) || isMenuKey(k);
        }
        if (action != KeyEvent.ACTION_DOWN) return false;

        if (pendingWarp != null) return true;

        if (uiMode == UiMode.DIALOGUE) {
            if (e.getRepeatCount() == 0 && (isOkKey(k) || isBackKey(k))) {
                advanceDialogue(isBackKey(k));
            }
            return true;
        }

        if (uiMode == UiMode.MENU) {
            return handleMenuKey(e);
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

    private void tryStartStep(int dir, long now) {
        playerDir = dir;
        int nx = playerX + SlateportMap.DX[dir];
        int ny = playerY + SlateportMap.DY[dir];

        Warp directWarp = world.warpAt(curMap, nx, ny);
        if (directWarp != null || world.isWalkable(curMap, nx, ny)) {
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
            npc.dir = oppositeDir(playerDir);
            sfx.confirm();
            startDialogue(npc.greeting, npc.role);
            return;
        }
        int tx = playerX + SlateportMap.DX[playerDir];
        int ty = playerY + SlateportMap.DY[playerDir];
        Sign sign = world.signAt(curMap, tx, ty);
        if (sign != null) {
            if ((curMap == MapId.PC && tx == 10 && ty == 2) || (curMap == MapId.PC2 && tx == 2 && ty == 2)) {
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
        if (nextRole != null) {
            sfx.confirm();
            catalogFromStart = false;
            openRoleMenu(nextRole);
        } else {
            uiMode = UiMode.WORLD;
            invalidate();
        }
    }

    private void openStartMenu() {
        heldDir = -1;
        sfx.winOpen();
        menuKind = MenuKind.START;
        activeRole = null;
        catalogFromStart = false;
        menuTitle = (curMap == MapId.EXT && playerY >= 58) ? "ROUTE 109" : curMap.bannerTitle;
        menuWide = false;
        menuFooter = "OK: Open   Back: Close";
        List<MenuItem> items = new ArrayList<>();
        items.add(new MenuItem("APPS", "", null, Role.APPS));
        items.add(new MenuItem("GAMES", "", null, Role.GAMES));
        items.add(new MenuItem("MEDIA & TV", "", null, Role.MEDIA));
        items.add(new MenuItem("INPUTS", "", null, Role.INPUTS));
        items.add(new MenuItem("THEMES", "", null, Role.THEMES));
        items.add(new MenuItem("SETTINGS", "", null, Role.SETTINGS));
        items.add(new MenuItem("POKECENTER", "", null, new SpecialPayload("warp_pc")));
        items.add(new MenuItem("POKE MART", "", null, new SpecialPayload("warp_mart")));
        if (curMap != MapId.EXT || playerY >= 58) {
            items.add(new MenuItem("SLATEPORT", "", null, new SpecialPayload("warp_slateport")));
        } else {
            items.add(new MenuItem("ROUTE 109", "", null, new SpecialPayload("warp_beach")));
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
                menuFooter = items.isEmpty() ? "" : "OK: Open   Menu/Hold: Options";
                break;
            case GAMES:
                menuTitle = "GAMES & CONSOLES";
                addAppsToList(items, cat.apps, Catalog.Kind.GAME, true);
                if (items.isEmpty()) {
                    menuFooter = "Install games or open Play Store";
                } else {
                    menuFooter = "OK: Launch   Menu/Hold: Options";
                }
                break;
            case MEDIA:
                menuTitle = "MEDIA & LIVE TV";
                if (cat.liveTv != null) {
                    items.add(new MenuItem("Live TV", "LIVE", null, new IntentPayload(cat.liveTv, cat.liveTvFallbackPkg)));
                }
                for (Catalog.App app : cat.apps) {
                    if (host.hiddenApps().contains(app.pkg)) continue;
                    if (app.kind == Catalog.Kind.VIDEO || app.kind == Catalog.Kind.MUSIC) {
                        String tag = app.kind == Catalog.Kind.MUSIC ? "MUSIC" : "VIDEO";
                        items.add(new MenuItem(app.label, tag, app.icon, app));
                    }
                }
                menuFooter = items.isEmpty() ? "" : "OK: Open   Menu/Hold: Options";
                break;
            case INPUTS:
                menuTitle = "TV INPUTS";
                for (Catalog.Input in : cat.inputs) {
                    items.add(new MenuItem(in.title, "HDMI/TV", null, in));
                }
                menuFooter = items.isEmpty() ? "No external TV inputs detected" : "OK: Switch Input";
                break;
            case THEMES:
                menuTitle = "SWITCH THEME";
                for (String[] t : host.themes()) {
                    String marker = GbaTheme.ID.equals(t[0]) ? "ACTIVE" : "";
                    items.add(new MenuItem(t[1], marker, null, t[0]));
                }
                menuFooter = "OK: Switch Theme";
                break;
            case SETTINGS:
                menuTitle = "TV SETTINGS";
                addSettingItem(items, cat, "Display", Settings.ACTION_DISPLAY_SETTINGS, null);
                addSettingItem(items, cat, "Audio", Settings.ACTION_SOUND_SETTINGS, ".SoundActivity");
                addSettingItem(items, cat, "Network Settings", Settings.ACTION_WIFI_SETTINGS, null);
                addSettingItem(items, cat, "Storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, null);
                addSettingItem(items, cat, "Apps Manager", Settings.ACTION_APPLICATION_SETTINGS, ".AppsActivity");
                addSettingItem(items, cat, "System Info", Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity");
                addSettingItem(items, cat, "All Settings", Settings.ACTION_SETTINGS, ".MainSettings");
                items.add(new MenuItem("Refresh App Catalog", "RELOAD", null, new SpecialPayload("refresh")));
                menuFooter = "OK: Open Setting";
                break;
            case CENTER_NURSE:
                menuTitle = "POKEMON CENTER";
                menuWide = false;
                items.add(new MenuItem("SWITCH THEME", "", null, Role.THEMES));
                items.add(new MenuItem("UNHIDE (" + host.hiddenApps().count() + ")", "", null, new SpecialPayload("unhide")));
                items.add(new MenuItem("REPLAY INTRO", "", null, new SpecialPayload("replay_intro")));
                items.add(new MenuItem("REFRESH APPS", "", null, new SpecialPayload("refresh")));
                items.add(new MenuItem("CANCEL", "", null, new SpecialPayload("close")));
                break;
            case MART_CLERK:
                menuTitle = "POKE MART";
                menuWide = false;
                items.add(new MenuItem("ALL APPS", "", null, Role.APPS));
                items.add(new MenuItem("GAMES", "", null, Role.GAMES));
                items.add(new MenuItem("MEDIA & TV", "", null, Role.MEDIA));
                items.add(new MenuItem("TV INPUTS", "", null, Role.INPUTS));
                items.add(new MenuItem("CANCEL", "", null, new SpecialPayload("close")));
                break;
            case UTILITIES:
                menuTitle = "ARCHIVE KEEPER";
                menuWide = false;
                items.add(new MenuItem("UNHIDE (" + host.hiddenApps().count() + ")", "", null, new SpecialPayload("unhide")));
                items.add(new MenuItem("THEMES", "", null, Role.THEMES));
                items.add(new MenuItem("REPLAY INTRO", "", null, new SpecialPayload("replay_intro")));
                items.add(new MenuItem("TV SETTINGS", "", null, Role.SETTINGS));
                items.add(new MenuItem("CANCEL", "", null, new SpecialPayload("close")));
                break;
            default:
                uiMode = UiMode.WORLD;
                invalidate();
                return;
        }

        menuItems = items;
        menuSel = 0;
        menuScroll = 0;
        uiMode = UiMode.MENU;
        invalidate();
    }

    private void addAppsToList(List<MenuItem> items, List<Catalog.App> apps, Catalog.Kind filterKind, boolean includeEmulators) {
        for (Catalog.App app : apps) {
            if (host.hiddenApps().contains(app.pkg)) continue;
            if (filterKind == null) {
                String tag = (app.game || app.kind == Catalog.Kind.GAME) ? "GAME" : "";
                items.add(new MenuItem(app.label, tag, app.icon, app));
            } else if (app.game || app.kind == filterKind || (includeEmulators && looksLikeGameTool(app))) {
                items.add(new MenuItem(app.label, "GAME", app.icon, app));
            }
        }
    }

    private static boolean looksLikeGameTool(Catalog.App app) {
        String s = (app.label + " " + app.pkg).toLowerCase(Locale.US);
        return s.contains("retroarch") || s.contains("dolphin") || s.contains("ppsspp")
                || s.contains("mupen") || s.contains("aethersx") || s.contains("nethersx")
                || s.contains("duckstation") || s.contains("moonlight") || s.contains("steam");
    }

    private static void addSettingItem(List<MenuItem> items, Catalog cat, String title, String action, String cls) {
        Intent in = cat.setting(action, cls);
        if (in != null) items.add(new MenuItem(title, "", null, new IntentPayload(in, null)));
    }

    private void openAppOptions(Catalog.App app) {
        savedRole = activeRole;
        savedSel = menuSel;
        savedScroll = menuScroll;

        menuKind = MenuKind.ACTION_SUBMENU;
        menuWide = false;
        menuTitle = clipTitle(app.label);
        menuFooter = "";
        List<MenuItem> opts = new ArrayList<>();
        for (String ch : AppActions.choices(app.removable)) {
            opts.add(new MenuItem(ch.toUpperCase(Locale.US), "", null, new ActionPayload(ch, app)));
        }
        opts.add(new MenuItem("CANCEL", "", null, new SpecialPayload("back_sub")));
        menuItems = opts;
        menuSel = 0;
        menuScroll = 0;
        sfx.confirm();
        invalidate();
    }

    private static String clipTitle(String s) {
        return s.length() <= 14 ? s : s.substring(0, 12) + "..";
    }

    private boolean handleMenuKey(KeyEvent e) {
        int k = e.getKeyCode();

        // Long-press OK or Menu/Info button on a Catalog app opens Info/Delete/Hide
        if (menuKind == MenuKind.CATALOG && !menuItems.isEmpty()) {
            Object payload = menuItems.get(menuSel).payload;
            boolean optionsKey = (k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_INFO
                    || k == KeyEvent.KEYCODE_BUTTON_X || k == KeyEvent.KEYCODE_BUTTON_Y);
            if (payload instanceof Catalog.App && ((isOkKey(k) && e.getRepeatCount() > 0 && !longPressHandled) || (optionsKey && e.getRepeatCount() == 0))) {
                longPressHandled = true;
                openAppOptions((Catalog.App) payload);
                return true;
            }
        }

        int dir = dirFromKey(k);
        if (dir == SlateportMap.DIR_UP && !menuItems.isEmpty()) {
            menuSel = (menuSel - 1 + menuItems.size()) % menuItems.size();
            clampScroll();
            sfx.blip();
            invalidate();
            return true;
        }
        if (dir == SlateportMap.DIR_DOWN && !menuItems.isEmpty()) {
            menuSel = (menuSel + 1) % menuItems.size();
            clampScroll();
            sfx.blip();
            invalidate();
            return true;
        }
        if (dir == SlateportMap.DIR_LEFT && menuWide && !menuItems.isEmpty()) {
            menuSel = Math.max(0, menuSel - 5);
            clampScroll();
            sfx.blip();
            invalidate();
            return true;
        }
        if (dir == SlateportMap.DIR_RIGHT && menuWide && !menuItems.isEmpty()) {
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
        int maxRows = menuWide ? 6 : 10;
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
                PackageManager pm = getContext().getPackageManager();
                Intent fallback = pm.getLeanbackLaunchIntentForPackage(app.pkg);
                if (fallback == null) fallback = pm.getLaunchIntentForPackage(app.pkg);
                if (fallback == null || !host.launch(fallback, app.pkg)) {
                    startDialogue("Couldn't open " + app.label + ".", null);
                }
            }
        } else if (p instanceof Catalog.Input) {
            Catalog.Input in = (Catalog.Input) p;
            sfx.confirm();
            if (!host.launch(in.intent, null)) {
                startDialogue("Couldn't switch to " + in.title + ".", null);
            }
        } else if (p instanceof IntentPayload) {
            IntentPayload ip = (IntentPayload) p;
            sfx.confirm();
            if (!host.launch(ip.intent, ip.fallbackPkg)) {
                startDialogue(item.label + " is unavailable on this TV.", null);
            }
        } else if (p instanceof String) {
            String themeId = (String) p;
            sfx.confirm();
            uiMode = UiMode.WORLD;
            invalidate();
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
            handleSpecial(((SpecialPayload) p).key);
        }
    }

    private void handleSpecial(String key) {
        switch (key) {
            case "close":
                sfx.blip();
                uiMode = UiMode.WORLD;
                invalidate();
                break;
            case "back_sub":
                sfx.blip();
                if (savedRole != null) {
                    openRoleMenu(savedRole);
                    menuSel = Math.min(savedSel, Math.max(0, menuItems.size() - 1));
                    menuScroll = savedScroll;
                    clampScroll();
                } else {
                    uiMode = UiMode.WORLD;
                }
                invalidate();
                break;
            case "unhide":
                sfx.confirm();
                int count = host.hiddenApps().count();
                host.hiddenApps().showAll();
                startDialogue(count == 0 ? "No apps are currently hidden."
                        : "Restored " + count + " hidden app" + (count == 1 ? "" : "s") + "!", null);
                break;
            case "refresh":
                sfx.confirm();
                callbacks.refreshCatalog();
                startDialogue("Catalog refreshed!", null);
                break;
            case "replay_intro":
                sfx.confirm();
                uiMode = UiMode.WORLD;
                callbacks.replayBootIntro();
                break;
            case "warp_pc":
                uiMode = UiMode.WORLD;
                startWarp(new Warp(MapId.PC, 7, 7, SlateportMap.DIR_UP), SystemClock.uptimeMillis());
                break;
            case "warp_mart":
                uiMode = UiMode.WORLD;
                startWarp(new Warp(MapId.MART, 3, 6, SlateportMap.DIR_UP), SystemClock.uptimeMillis());
                break;
            case "warp_beach":
                uiMode = UiMode.WORLD;
                startWarp(new Warp(MapId.EXT, 19, 64, SlateportMap.DIR_DOWN), SystemClock.uptimeMillis());
                break;
            case "warp_slateport":
                uiMode = UiMode.WORLD;
                startWarp(new Warp(MapId.EXT, 13, 28, SlateportMap.DIR_DOWN), SystemClock.uptimeMillis());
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
                return SlateportMap.DIR_DOWN;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_W:
                return SlateportMap.DIR_UP;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_A:
                return SlateportMap.DIR_LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_D:
                return SlateportMap.DIR_RIGHT;
            default: return -1;
        }
    }

    private static int oppositeDir(int d) {
        switch (d) {
            case SlateportMap.DIR_DOWN: return SlateportMap.DIR_UP;
            case SlateportMap.DIR_UP: return SlateportMap.DIR_DOWN;
            case SlateportMap.DIR_LEFT: return SlateportMap.DIR_RIGHT;
            default: return SlateportMap.DIR_LEFT;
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
