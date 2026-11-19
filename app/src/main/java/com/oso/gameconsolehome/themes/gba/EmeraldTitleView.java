package com.oso.gameconsolehome.themes.gba;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.Tween;

/**
 * Authentic Pokemon Emerald Rayquaza Title Screen (240 x 160 native GBA display framed inside the
 * Indigo Game Boy Advance shell), following pret/pokeemerald {@code src/title_screen.c}:
 *
 * <ol>
 *   <li>Phase 1: POKEMON logo with real {@code logo_shine.png} double &amp; single diagonal sweeps
 *       masked strictly onto the logo letters while brightening the emerald backdrop.</li>
 *   <li>Phase 2: EMERALD VERSION banner descending cleanly underneath ({@code x=66, y=50}).</li>
 *   <li>Phase 3: Crisp white flash revealing Rayquaza with pulsing emerald-gold markings
 *       ({@code UpdateLegendaryMarkingColor}), translucent {@code BLDALPHA(6, 15)} emerald mist
 *       clouds drifting upward, 16-frame blinking PRESS START ({@code y=104}), steady
 *       {@code ©2005 GAMEFREAK inc.} ({@code y=144}), and looping Emerald Title Screen music,
 *       waiting indefinitely for a button press.</li>
 * </ol>
 */
final class EmeraldTitleView extends View {
    private static final int LCD_W = GbaShell.LCD_W;
    private static final int LCD_H = GbaShell.LCD_H;
    private static final long PHASE1_MS = 1800L;
    private static final long PHASE2_END_MS = 2650L;

    private final GbaShell shell = new GbaShell();
    private final GbaSfx sfx;
    private final Bitmap lcd = Bitmap.createBitmap(LCD_W, LCD_H, Bitmap.Config.ARGB_8888);
    private final Canvas lcdCanvas = new Canvas(lcd);

    // Scratch buffer so the diagonal logo shine masks strictly onto the POKEMON letters (zero sky box!)
    private final Bitmap logoScratch = Bitmap.createBitmap(LCD_W, 80, Bitmap.Config.ARGB_8888);
    private final Canvas logoScratchCanvas = new Canvas(logoScratch);

    private final Bitmap bmpRayquaza;
    private final Bitmap bmpRayquazaGlow;
    private final Bitmap bmpClouds;
    private final Bitmap bmpPokemonLogo;
    private final Bitmap bmpEmeraldVersion;
    private final Bitmap bmpLogoShine;
    private final Bitmap bmpPressStart;
    private final Bitmap bmpCopyright;

    private final Paint p = new Paint();
    private final Paint bmpPaint = new Paint();
    private final Paint glowPaint = new Paint();
    private final Paint cloudBlendPaint = new Paint();
    private final Paint shineMaskPaint = new Paint();
    private final Rect srcR = new Rect();
    private final Rect dstR = new Rect();

    final Tween curtain = new Tween();
    private Runnable onEnterWorld;
    private long startMs;
    private boolean immediatePhase3;
    private boolean enteringWorld;

    EmeraldTitleView(Context ctx, GbaSfx sfx) {
        super(ctx);
        this.sfx = sfx;
        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bmpPaint.setDither(false);

        glowPaint.setFilterBitmap(false);
        glowPaint.setAntiAlias(false);
        glowPaint.setDither(false);

        // Exact GBA hardware BLDALPHA(6, 15): translucent additive mist (~37.5% alpha) over Rayquaza
        cloudBlendPaint.setFilterBitmap(false);
        cloudBlendPaint.setAntiAlias(false);
        cloudBlendPaint.setDither(false);
        cloudBlendPaint.setAlpha(96);
        cloudBlendPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));

        shineMaskPaint.setFilterBitmap(false);
        shineMaskPaint.setAntiAlias(false);
        shineMaskPaint.setDither(false);
        shineMaskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));

        AssetManager am = ctx.getAssets();
        bmpRayquaza       = EmeraldUi.loadAssetBitmap(am, "gba/emerald/title_rayquaza.png");
        bmpRayquazaGlow   = EmeraldUi.loadAssetBitmap(am, "gba/emerald/title_rayquaza_glow.png");
        bmpClouds         = EmeraldUi.loadAssetBitmap(am, "gba/emerald/title_clouds.png");
        bmpPokemonLogo    = EmeraldUi.loadAssetBitmap(am, "gba/emerald/title_pokemon_logo.png");
        bmpEmeraldVersion = EmeraldUi.loadAssetBitmap(am, "gba/emerald/title_emerald_version.png");
        bmpLogoShine      = EmeraldUi.loadAssetBitmap(am, "gba/emerald/title_logo_shine.png");
        bmpPressStart     = EmeraldUi.loadAssetBitmap(am, "gba/emerald/title_press_start.png");
        bmpCopyright      = EmeraldUi.loadAssetBitmap(am, "gba/emerald/title_copyright.png");

        curtain.set(0);
        startMs = SystemClock.uptimeMillis();
        setFocusable(true);
    }

    void setOnEnterWorld(Runnable r) {
        onEnterWorld = r;
    }

    void showTitle(boolean skipToPhase3) {
        enteringWorld = false;
        immediatePhase3 = skipToPhase3;
        startMs = SystemClock.uptimeMillis();
        curtain.set(0);
        invalidate();
    }

    boolean handleKey(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
        if (e.getRepeatCount() != 0 || enteringWorld) return true;
        int k = e.getKeyCode();
        boolean isAction = k == KeyEvent.KEYCODE_DPAD_CENTER
                || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_BUTTON_A
                || k == KeyEvent.KEYCODE_SPACE
                || k == KeyEvent.KEYCODE_BUTTON_START
                || k == KeyEvent.KEYCODE_MENU;
        if (!isAction) return true;

        long dt = SystemClock.uptimeMillis() - startMs;
        if (dt < 220L) return true;

        // Pressing A/Start during Phase 1 or Phase 2 skips cleanly to Phase 3 (exact title_screen.c)
        if (!immediatePhase3 && dt < PHASE2_END_MS) {
            immediatePhase3 = true;
            startMs = SystemClock.uptimeMillis();
            invalidate();
            return true;
        }

        enteringWorld = true;
        sfx.confirm();
        if (onEnterWorld != null) post(onEnterWorld);
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = SystemClock.uptimeMillis();
        long dt = Math.max(0L, now - startMs);

        drawTitleLcd(lcdCanvas, dt);
        shell.draw(canvas, w, h, lcd, 0.25f);

        boolean curtainMoving = curtain.step(now);
        if (curtain.value > 0.004f) {
            p.reset();
            p.setColor(Color.argb(Math.round(curtain.value * 255f), 0, 0, 0));
            canvas.drawRect(0, 0, w, h, p);
        }

        if (!enteringWorld || curtainMoving) {
            postInvalidateOnAnimation();
        }
    }

    private void drawTitleLcd(Canvas c, long dt) {
        if (!immediatePhase3 && dt < PHASE2_END_MS) {
            drawLogoRevealPhases(c, dt);
            return;
        }

        long p3Dt = immediatePhase3 ? dt : (dt - PHASE2_END_MS);
        double frame = p3Dt * 59.7275 / 1000.0;

        // 1. Rayquaza emerald silhouette background
        c.drawBitmap(bmpRayquaza, 0, 0, bmpPaint);

        // 2. Authentic title_screen.c UpdateLegendaryMarkingColor pulsing rings on Rayquaza
        double intensity = 0.5 * Math.cos(frame * 2.0 * Math.PI / 256.0) + 0.5;
        int r5 = (int) Math.round(31.0 - intensity * 31.0);
        int g5 = (int) Math.round(31.0 - intensity * 22.0);
        int b5 = 12;
        int markCol = Color.rgb(r5 * 8, g5 * 8, b5 * 8);
        glowPaint.setColorFilter(new PorterDuffColorFilter(markCol, PorterDuff.Mode.SRC_ATOP));
        c.drawBitmap(bmpRayquazaGlow, 0, 0, glowPaint);
        glowPaint.setColorFilter(null);

        // 3. Translucent BLDALPHA(6, 15) emerald mist clouds drifting UPWARD (exact title_screen.c:
        //    tBg1Y increments every 2nd frame, BG1_Y = tBg1Y / 2 -> 0.25 px/frame upward scroll!)
        int ch = bmpClouds.getHeight();
        int scrollY = ((int) (frame * 0.25)) % ch;
        int firstH = Math.min(LCD_H, ch - scrollY);
        srcR.set(0, scrollY, LCD_W, scrollY + firstH);
        dstR.set(0, 0, LCD_W, firstH);
        c.drawBitmap(bmpClouds, srcR, dstR, cloudBlendPaint);
        if (firstH < LCD_H) {
            int rem = LCD_H - firstH;
            srcR.set(0, 0, LCD_W, rem);
            dstR.set(0, firstH, LCD_W, LCD_H);
            c.drawBitmap(bmpClouds, srcR, dstR, cloudBlendPaint);
        }

        // 4. POKEMON logo at exact pret/pokeemerald BG2X = -29 (+29px right) & BG2Y = 0
        long shineCycle = p3Dt % 4600L;
        if (p3Dt > 500L && shineCycle < 560L) {
            drawShinedPokemonLogo(c, shineCycle / 560f, 29, 0);
        } else {
            c.drawBitmap(bmpPokemonLogo, 29, 0, bmpPaint);
        }

        // 5. EMERALD VERSION banner (exact VERSION_BANNER_LEFT_X=98 -> x=66, VERSION_BANNER_Y_GOAL=66 -> y=50)
        c.drawBitmap(bmpEmeraldVersion, 66, 50, bmpPaint);

        // 6. Blinking PRESS START (exact 16-frame toggle at y=104) + steady ©2005 GAMEFREAK inc. (y=144)
        boolean showPress = ((((int) (frame / 16.0)) & 1) == 0);
        if (showPress) {
            c.drawBitmap(bmpPressStart, 40, 104, bmpPaint);
        }
        c.drawBitmap(bmpCopyright, 40, 144, bmpPaint);

        // Crisp white flash revealing Rayquaza
        if (p3Dt < 340L) {
            float fa = 1f - p3Dt / 340f;
            p.reset();
            p.setColor(Color.argb(Math.round(fa * 255f), 255, 255, 255));
            c.drawRect(0, 0, LCD_W, LCD_H, p);
        }
    }

    private void drawLogoRevealPhases(Canvas c, long dt) {
        // Dark emerald backdrop brightening subtly as shine sweeps across POKEMON logo
        float bgGlow = 0f;
        if (dt >= 350L && dt < 900L) {
            bgGlow = (float) Math.sin(((dt - 350L) / 550f) * Math.PI);
        } else if (dt >= 1150L && dt < 1650L) {
            bgGlow = (float) Math.sin(((dt - 1150L) / 500f) * Math.PI) * 0.85f;
        }
        c.drawColor(Color.rgb(
                Math.round(bgGlow * 24f),
                Math.round(14f + bgGlow * 96f),
                Math.round(12f + bgGlow * 48f)));

        // Exact title_screen.c: BG2 starts at y=32 in Phase 1 and slides smoothly up to y=0 in Phase 2!
        int logoY = 32;
        if (dt >= PHASE1_MS) {
            float t = Math.min(1f, (dt - PHASE1_MS) / (float) (PHASE2_END_MS - PHASE1_MS));
            logoY = Math.round(32f * (1f - t));
        }

        // POKEMON logo at x=29 with masked real logo_shine.png sweeps
        if (dt >= 350L && dt < 900L) {
            drawShinedPokemonLogo(c, (dt - 350L) / 550f, 29, logoY);
        } else if (dt >= 1150L && dt < 1650L) {
            drawShinedPokemonLogo(c, (dt - 1150L) / 500f, 29, logoY);
        } else {
            c.drawBitmap(bmpPokemonLogo, 29, logoY, bmpPaint);
        }

        // Phase 2: EMERALD VERSION banner descending smoothly with fade-in into (66, 50)
        if (dt >= PHASE1_MS) {
            float t = Math.min(1f, (dt - PHASE1_MS) / (float) (PHASE2_END_MS - PHASE1_MS));
            float ease = 1f - (1f - t) * (1f - t);
            int y = Math.round(16f + ease * 34f);
            p.reset();
            p.setFilterBitmap(false);
            p.setAlpha(Math.round(ease * 255f));
            c.drawBitmap(bmpEmeraldVersion, 66, y, p);
        }

        // Initial flash-in from Rayquaza's Hyper Beam blast (0..320ms)
        if (dt < 320L) {
            float fa = 1f - dt / 320f;
            p.reset();
            p.setColor(Color.argb(Math.round(fa * 255f), 255, 255, 255));
            c.drawRect(0, 0, LCD_W, LCD_H, p);
        }
    }

    private void drawShinedPokemonLogo(Canvas c, float st, int xOffset, int yOffset) {
        logoScratch.eraseColor(Color.TRANSPARENT);
        logoScratchCanvas.drawBitmap(bmpPokemonLogo, xOffset, 0, bmpPaint);
        int sx = Math.round(-64f + st * (LCD_W + 128f));
        logoScratchCanvas.drawBitmap(bmpLogoShine, sx, 4, shineMaskPaint);
        c.drawBitmap(logoScratch, 0, yOffset, bmpPaint);
    }
}
