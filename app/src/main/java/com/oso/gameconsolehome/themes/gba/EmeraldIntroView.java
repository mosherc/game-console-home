package com.oso.gameconsolehome.themes.gba;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.Tween;

/**
 * Full 59.7275 Hz Pokemon Emerald Opening Movie rendered at native 240 x 160 GBA resolution inside
 * the Indigo Game Boy Advance shell, choreographed directly from pret/pokeemerald {@code src/intro.c}:
 *
 * <ol>
 *   <li>Copyright splash (2005 Pokemon / Nintendo / Creatures / GAME FREAK).</li>
 *   <li>Scene 1 ({@code MUS_INTRO}): Forest leaf &amp; pond with swelling/falling water drops,
 *       ripples, GAME FREAK logo reveal, rising sparkles, 4-layer parallax pan up to the starry
 *       night sky, and Flygon's silhouette.</li>
 *   <li>Scene 2 ({@code MUS_INTRO}): Parallax Hoenn mountains, pine forest, and grass with
 *       Brendan or May riding the Mach Bike alongside Manectric, Torchic, Volbeat, and Flygon.</li>
 *   <li>Scene 3 ({@code MUS_INTRO_BATTLE}): Spinning Pokeball, widescreen Groudon rising from
 *       magma, widescreen Kyogre gliding through the ocean depths with rising bubbles, storm
 *       clouds and dual lightning bolts, and Rayquaza unleashing its Hyper Beam orb into the
 *       Title Screen.</li>
 * </ol>
 *
 * <p>Pressing A / Start / OK / Enter / Space skips directly to the Rayquaza Title Screen.
 */
final class EmeraldIntroView extends View {
    interface Listener {
        void onIntroAudioCue(GbaBgm.Zone zone);
        void onIntroFinished(boolean skipped);
    }

    private static final int LCD_W = GbaShell.LCD_W;
    private static final int LCD_H = GbaShell.LCD_H;
    private static final double GBA_FPS = 59.7275;

    // Exact frame milestones matching pret/pokeemerald src/intro.c
    private static final double F_COPYRIGHT_END = 148.0; // ~2.48s
    private static final double F_SCENE1_START  = F_COPYRIGHT_END;
    private static final double F_SCENE2_START  = F_SCENE1_START + 1026.0; // +17.18s (TIMER_START_SCENE_2)
    private static final double F_SCENE3_START  = F_SCENE1_START + 2068.0; // +34.62s (TIMER_START_SCENE_3)
    private static final double F_TOTAL_END     = F_SCENE3_START + 920.0;  // +15.40s (total ~52.5s)

    private final GbaShell shell = new GbaShell();
    private final Bitmap lcd = Bitmap.createBitmap(LCD_W, LCD_H, Bitmap.Config.ARGB_8888);
    private final Canvas lcdCanvas = new Canvas(lcd);
    private final SharedPreferences prefs;

    // Copyright
    private final Bitmap bmpCopyright;

    // Scene 1
    private final Bitmap bmpS1Bg0, bmpS1Bg1, bmpS1Bg2, bmpS1Bg3;
    private final Bitmap bmpS1Drops, bmpS1GfLogo, bmpS1Sparkle, bmpS1Flygon;

    // Scene 2
    private final Bitmap bmpS2Trees, bmpS2Grass, bmpS2TreesSmall;
    private final Bitmap bmpS2Brendan, bmpS2May, bmpS2Bicycle;
    private final Bitmap bmpS2Manectric, bmpS2Torchic, bmpS2Volbeat, bmpS2Flygon;

    // Scene 3
    private final Bitmap bmpS3Pokeball, bmpS3Streaks;
    private final Bitmap bmpS3GroudonBg, bmpS3Groudon, bmpS3GroudonGlow;
    private final Bitmap bmpS3KyogreBg, bmpS3Kyogre, bmpS3KyogreGlow;
    private final Bitmap bmpS3Bubbles;
    private final Bitmap bmpS3CloudsSun, bmpS3CloudsLeft, bmpS3CloudsRight;
    private final Bitmap bmpS3Lightning;
    private final Bitmap bmpS3Rayquaza, bmpS3RayquazaGlow, bmpS3RayquazaClouds, bmpS3Orb;

    private final Paint bmpPaint = new Paint();
    private final Paint alphaPaint = new Paint();
    private final Paint fillPaint = new Paint();
    private final Rect srcR = new Rect();
    private final Rect dstR = new Rect();
    private final RectF dstRF = new RectF();

    // Exact sparkle spawn coordinates from pret/pokeemerald sSparkleCoords
    private static final int[][] SPARKLE_COORDS = {
            {34, 136}, {82, 128}, {148, 138}, {202, 130},
            {58, 118}, {116, 124}, {176, 120}, {222, 112},
            {24, 108}, {94, 112}, {154, 108}, {190, 100},
            {68, 96},  {132, 98},  {168, 92},  {110, 88}
    };

    final Tween curtain = new Tween();
    private Listener listener;
    private long startMs, stoppedAt;
    private boolean running;
    private boolean finished;
    private boolean audioCue1Fired;
    private boolean audioCue2Fired;
    private boolean useBrendan;

    EmeraldIntroView(Context ctx) {
        super(ctx);
        this.prefs = ctx.getSharedPreferences("gba_prefs", Context.MODE_PRIVATE);
        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bmpPaint.setDither(false);
        alphaPaint.setFilterBitmap(false);
        alphaPaint.setAntiAlias(false);
        alphaPaint.setDither(false);
        fillPaint.setAntiAlias(false);
        fillPaint.setStyle(Paint.Style.FILL);

        AssetManager am = ctx.getAssets();
        bmpCopyright = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/copyright.png");

        bmpS1Bg0 = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s1_bg0.png");
        bmpS1Bg1 = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s1_bg1.png");
        bmpS1Bg2 = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s1_bg2.png");
        bmpS1Bg3 = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s1_bg3.png");
        bmpS1Drops = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s1_drops.png");
        bmpS1GfLogo = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s1_gf_logo.png");
        bmpS1Sparkle = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s1_sparkle.png");
        bmpS1Flygon = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s1_flygon.png");

        bmpS2Trees = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s2_trees.png");
        bmpS2Grass = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s2_grass.png");
        bmpS2TreesSmall = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s2_trees_small.png");
        bmpS2Brendan = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s2_brendan.png");
        bmpS2May = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s2_may.png");
        bmpS2Bicycle = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s2_bicycle.png");
        bmpS2Manectric = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s2_manectric.png");
        bmpS2Torchic = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s2_torchic.png");
        bmpS2Volbeat = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s2_volbeat.png");
        bmpS2Flygon = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s2_flygon.png");

        bmpS3Pokeball = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_pokeball.png");
        bmpS3Streaks = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_streaks.png");
        bmpS3GroudonBg = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_groudon_bg.png");
        bmpS3Groudon = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_groudon.png");
        bmpS3GroudonGlow = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_groudon_glow.png");
        bmpS3KyogreBg = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_kyogre_bg.png");
        bmpS3Kyogre = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_kyogre.png");
        bmpS3KyogreGlow = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_kyogre_glow.png");
        bmpS3Bubbles = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_bubbles.png");
        bmpS3CloudsSun = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_clouds_sun.png");
        bmpS3CloudsLeft = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_clouds_left.png");
        bmpS3CloudsRight = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_clouds_right.png");
        bmpS3Lightning = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_lightning.png");
        bmpS3Rayquaza = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_rayquaza.png");
        bmpS3RayquazaGlow = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_rayquaza_glow.png");
        bmpS3RayquazaClouds = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_rayquaza_clouds.png");
        bmpS3Orb = EmeraldUi.loadAssetBitmap(am, "gba/emerald/intro/s3_orb.png");

        curtain.set(0);
        setFocusable(true);
    }

    void setListener(Listener l) {
        listener = l;
    }

    void startMovie() {
        useBrendan = prefs.getBoolean("use_brendan", false);
        startMs = SystemClock.uptimeMillis();
        running = true;
        finished = false;
        audioCue1Fired = false;
        audioCue2Fired = false;
        curtain.set(0);
        invalidate();
    }

    void stopMovie() {
        if (running) stoppedAt = SystemClock.uptimeMillis();
        running = false;
    }

    /** Carries on from where stopMovie() left it. */
    void resumeMovie() {
        if (running || finished) return;
        startMs += SystemClock.uptimeMillis() - stoppedAt;
        running = true;
        invalidate();
    }

    boolean handleKey(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
        if (e.getRepeatCount() != 0 || finished) return true;
        int k = e.getKeyCode();
        boolean skipKey = k == KeyEvent.KEYCODE_DPAD_CENTER
                || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_BUTTON_A
                || k == KeyEvent.KEYCODE_BUTTON_START
                || k == KeyEvent.KEYCODE_SPACE
                || k == KeyEvent.KEYCODE_MENU
                || k == KeyEvent.KEYCODE_BACK
                || k == KeyEvent.KEYCODE_ESCAPE;
        if (skipKey && SystemClock.uptimeMillis() - startMs >= 180L) {
            finishMovie(true);
        }
        return true;
    }

    private void finishMovie(boolean skipped) {
        if (finished) return;
        finished = true;
        running = false;
        if (listener != null) {
            final boolean s = skipped;
            post(() -> listener.onIntroFinished(s));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = SystemClock.uptimeMillis();
        double f = Math.max(0.0, (now - startMs) * GBA_FPS / 1000.0);

        // Trigger music cues at exact intro.c frame milestones
        if (running && !finished) {
            if (!audioCue1Fired && f >= F_SCENE1_START) {
                audioCue1Fired = true;
                if (listener != null) listener.onIntroAudioCue(GbaBgm.Zone.INTRO_1);
            }
            if (!audioCue2Fired && f >= F_SCENE3_START) {
                audioCue2Fired = true;
                if (listener != null) listener.onIntroAudioCue(GbaBgm.Zone.INTRO_2);
            }
            if (f >= F_TOTAL_END) {
                finishMovie(false);
            }
        }

        drawLcdFrame(lcdCanvas, f);
        float nightDim = (f >= F_SCENE1_START && f < F_SCENE2_START) ? 0.35f : 0.22f;
        shell.draw(canvas, w, h, lcd, nightDim);

        boolean curtainMoving = curtain.step(now);
        if (curtain.value > 0.004f) {
            fillPaint.setColor(Color.argb(Math.round(curtain.value * 255f), 0, 0, 0));
            canvas.drawRect(0, 0, w, h, fillPaint);
        }

        if ((running && !finished) || curtainMoving) {
            postInvalidateOnAnimation();
        }
    }

    private void drawLcdFrame(Canvas c, double f) {
        c.drawColor(Color.BLACK);
        if (f < F_COPYRIGHT_END) {
            drawCopyright(c, f);
        } else if (f < F_SCENE2_START) {
            drawScene1(c, f - F_SCENE1_START);
        } else if (f < F_SCENE3_START) {
            drawScene2(c, f - F_SCENE2_START);
        } else {
            drawScene3(c, f - F_SCENE3_START);
        }
    }

    // -------------------------------------------------------------------------
    // Phase 0: Copyright screen (0..148 frames)
    // -------------------------------------------------------------------------
    private void drawCopyright(Canvas c, double f) {
        c.drawBitmap(bmpCopyright, 0, 0, bmpPaint);
        if (f < 16.0) {
            drawOverlay(c, Color.WHITE, (float) (1.0 - f / 16.0));
        } else if (f > 130.0) {
            drawOverlay(c, Color.BLACK, clamp01((f - 130.0) / 16.0));
        }
    }

    // -------------------------------------------------------------------------
    // Phase 1: Forest Leaf, Water Drops, GAME FREAK Logo, Pan Up to Night Sky
    // -------------------------------------------------------------------------
    private void drawScene1(Canvas c, double f) {
        // Exact pret/pokeemerald Task_Scene1_Load initial VOFS + Task_Scene1_PanUp velocities
        double panF = Math.max(0.0, Math.min(904.0 - 560.0, f - 560.0));
        float bg3Y = 0f;
        float bg2Y = (float) (80.0 - panF * 0.375); // 0x6000 / 65536
        float bg1Y = (float) (24.0 - panF * 0.500); // 0x8000 / 65536
        float bg0Y = (float) (40.0 - panF * 0.750); // 0xC000 / 65536

        // Draw sky/stars (bg3) -> distant canopy (bg2) -> mid leaves (bg1) -> foreground pond/leaf (bg0)
        c.drawBitmap(bmpS1Bg3, 0, -bg3Y, bmpPaint);
        drawScrollY(c, bmpS1Bg2, bg2Y);
        drawScrollY(c, bmpS1Bg1, bg1Y);
        drawScrollY(c, bmpS1Bg0, bg0Y);

        // Big water drop sliding down top-right leaf (f=76..251), falling (251..282), rippling (282..340)
        if (f >= 76.0 && f < 340.0) {
            drawBigWaterDrop(c, f);
        }

        // GAME FREAK logo fading in (128..164), glowing (164..256), fading out (256..278)
        if (f >= 128.0 && f < 278.0) {
            float a;
            if (f < 164.0) a = clamp01((f - 128.0) / 36.0);
            else if (f < 256.0) a = 1f;
            else a = clamp01(1.0 - (f - 256.0) / 22.0);
            alphaPaint.setAlpha(Math.round(a * 255f));
            int lx = (LCD_W - bmpS1GfLogo.getWidth()) / 2;
            int ly = (LCD_H - bmpS1GfLogo.getHeight()) / 2 - 2;
            c.drawBitmap(bmpS1GfLogo, lx, ly, alphaPaint);
        }

        // Two small water drops falling into the pond (TIMER_SMALL_DROP_1=368, TIMER_SMALL_DROP_2=384)
        if (f >= 368.0 && f < 468.0) {
            drawSmallWaterDrop(c, f - 368.0, 56f, 118f);
        }
        if (f >= 384.0 && f < 484.0) {
            drawSmallWaterDrop(c, f - 384.0, 188f, 126f);
        }

        // Rising emerald sparkles (TIMER_SPARKLES=560..860)
        if (f >= 560.0 && f < 880.0) {
            for (int i = 0; i < SPARKLE_COORDS.length; i++) {
                double sf = f - (560.0 + i * 13.0);
                if (sf < 0.0 || sf > 90.0) continue;
                int frame = ((int) (sf / 5.0)) % 5;
                float sx = SPARKLE_COORDS[i][0] + (float) Math.sin(sf * 0.12 + i) * 3f;
                float sy = SPARKLE_COORDS[i][1] - (float) (sf * 0.55);
                srcR.set(0, frame * 16, 16, (frame + 1) * 16);
                dstRF.set(sx - 8, sy - 8, sx + 8, sy + 8);
                alphaPaint.setAlpha(sf > 68.0 ? Math.round((float) (1.0 - (sf - 68.0) / 22.0) * 255f) : 255);
                c.drawBitmap(bmpS1Sparkle, srcR, dstRF, alphaPaint);
            }
        }

        // Flygon night silhouette rising and gliding across the starry sky (TIMER_FLYGON_SILHOUETTE_APPEAR=832..1007)
        if (f >= 832.0) {
            double ff = f - 832.0;
            float t = clamp01(ff / 170.0);
            float fx = 120f + (float) Math.sin(t * Math.PI * 1.1) * 42f - t * 28f;
            float fy = 166f - t * 145f;
            float scale = 0.55f + t * 0.85f;
            float hw = bmpS1Flygon.getWidth() * scale * 0.5f;
            float hh = bmpS1Flygon.getHeight() * scale * 0.5f;
            dstRF.set(fx - hw, fy - hh, fx + hw, fy + hh);
            alphaPaint.setAlpha(235);
            c.drawBitmap(bmpS1Flygon, null, dstRF, alphaPaint);
        }

        // Scene 1 fade in from black (0..18) and flash out to white (1007..1026)
        if (f < 18.0) {
            drawOverlay(c, Color.BLACK, (float) (1.0 - f / 18.0));
        } else if (f >= 1007.0) {
            drawOverlay(c, Color.WHITE, clamp01((f - 1007.0) / 18.0));
        }
    }

    private void drawBigWaterDrop(Canvas c, double f) {
        if (f < 251.0) {
            // Slide along top-right leaf tip & swell before dropping
            float t = clamp01((f - 76.0) / 120.0);
            float x = 232f - t * 112f;
            float y = 6f + t * 34f;
            float swell = f > 196.0 ? (1f + clamp01((f - 196.0) / 55.0) * 0.45f) : (0.7f + t * 0.3f);
            float r = 7f * swell;
            srcR.set(0, 0, 16, 16);
            dstRF.set(x - r, y - r, x + r, y + r);
            c.drawBitmap(bmpS1Drops, srcR, dstRF, bmpPaint);
        } else if (f < 282.0) {
            // Accelerating fall down into pond center (x=120, y=40 -> 124)
            float t = clamp01((f - 251.0) / 31.0);
            float x = 120f;
            float y = 40f + t * t * 84f;
            srcR.set(0, 0, 16, 16);
            dstRF.set(x - 6f, y - 8f, x + 6f, y + 8f);
            c.drawBitmap(bmpS1Drops, srcR, dstRF, bmpPaint);
        } else {
            // Expanding concentric ripple ring on the pond surface
            float t = clamp01((f - 282.0) / 56.0);
            float rx = 14f + t * 62f;
            float ry = 7f + t * 24f;
            srcR.set(0, 16, 32, 48);
            dstRF.set(120f - rx, 124f - ry, 120f + rx, 124f + ry);
            alphaPaint.setAlpha(Math.round((1f - t) * 230f));
            c.drawBitmap(bmpS1Drops, srcR, dstRF, alphaPaint);
        }
    }

    private void drawSmallWaterDrop(Canvas c, double dt, float cx, float pondY) {
        if (dt < 38.0) {
            float t = clamp01(dt / 38.0);
            float y = -6f + t * t * (pondY + 6f);
            srcR.set(0, 0, 16, 16);
            dstRF.set(cx - 4f, y - 5f, cx + 4f, y + 5f);
            c.drawBitmap(bmpS1Drops, srcR, dstRF, bmpPaint);
        } else {
            float t = clamp01((dt - 38.0) / 55.0);
            float rx = 8f + t * 34f;
            float ry = 4f + t * 14f;
            srcR.set(0, 16, 32, 48);
            dstRF.set(cx - rx, pondY - ry, cx + rx, pondY + ry);
            alphaPaint.setAlpha(Math.round((1f - t) * 220f));
            c.drawBitmap(bmpS1Drops, srcR, dstRF, alphaPaint);
        }
    }

    // -------------------------------------------------------------------------
    // Phase 2: Brendan / May Cycling Through Hoenn with Manectric, Torchic, Volbeat & Flygon
    // -------------------------------------------------------------------------
    private void drawScene2(Canvas c, double f) {
        // Freeze scrolling cleanly right at TIMER_TORCHIC_EXIT - TIMER_START_SCENE_2 (830)
        double scrollF = Math.min(f, 890.0);

        // 1. Distant Hoenn mountains & treeline (256px seamless tilemap scrolling right-to-left)
        int treeScroll = ((int) (scrollF * 1.15)) % 256;
        drawTileWrapX(c, bmpS2Trees, treeScroll, 0, 160);

        // 2. Midground small pine trees scrolling faster across the horizon
        int smallOffset = ((int) (scrollF * 2.6)) % 128;
        for (int tx = -smallOffset; tx < LCD_W + 64; tx += 128) {
            c.drawBitmap(bmpS2TreesSmall, tx, 72, bmpPaint);
            c.drawBitmap(bmpS2TreesSmall, tx + 76, 74, bmpPaint);
        }

        // 3. Foreground emerald grass scrolling fastest!
        int grassScroll = ((int) (scrollF * 3.8)) % 256;
        drawTileWrapX(c, bmpS2Grass, grassScroll, 0, 160);

        // 4. Volbeat fluttering overhead (x drifts smoothly with bobbing sine wave)
        if (f >= 18.0 && f < 940.0) {
            double vf = f - 18.0;
            float vx = (float) ((LCD_W + 32) - (vf * 0.42) % (LCD_W + 80));
            float vy = 66f + (float) Math.sin(vf * 0.085) * 14f;
            int vFrame = ((int) (vf / 6.0)) & 1;
            // Subtle warm firefly aura behind Volbeat
            fillPaint.setColor(Color.argb(55, 255, 240, 120));
            c.drawCircle(vx + 16, vy + 18, 12, fillPaint);
            srcR.set(0, vFrame * 32, 32, (vFrame + 1) * 32);
            dstR.set(Math.round(vx), Math.round(vy), Math.round(vx) + 32, Math.round(vy) + 32);
            c.drawBitmap(bmpS2Volbeat, srcR, dstR, bmpPaint);
        }

        // 5. Brendan or May on the Mach Bike (exact intro.c choreography:
        //    enter -> drift back at 83 -> move forward at 188 -> pull back at 372 -> hold 550 -> exit left at 701)
        float bikeX = computePlayerBikeX(f);
        if (bikeX > -72f && bikeX < LCD_W + 64f) {
            int pFrame = ((int) (f / 4.0)) & 3;
            int bx = Math.round(bikeX) - 32;
            int by = 68;
            // Draw bicycle frame + spinning wheels (64x32 per frame)
            srcR.set(0, pFrame * 32, 64, (pFrame + 1) * 32);
            dstR.set(bx, by + 28, bx + 64, by + 60);
            c.drawBitmap(bmpS2Bicycle, srcR, dstR, bmpPaint);
            // Draw rider (Brendan or May, 64x64 per frame)
            Bitmap rider = useBrendan ? bmpS2Brendan : bmpS2May;
            srcR.set(0, pFrame * 64, 64, (pFrame + 1) * 64);
            dstR.set(bx, by - 4, bx + 64, by + 60);
            c.drawBitmap(rider, srcR, dstR, bmpPaint);
        }

        // 6. Torchic sprinting behind bike (f=198..830), tripping briefly around f=490..545!
        if (f >= 198.0 && f < 860.0) {
            double tf = f - 198.0;
            float tx;
            int tFrame;
            if (tf < 90.0) {
                tx = (LCD_W + 32) - (float) (tf * 1.15);
                tFrame = ((int) (tf / 4.0)) & 3;
            } else if (tf < 290.0) {
                tx = 168f + (float) Math.sin((tf - 90.0) * 0.06) * 14f;
                tFrame = ((int) (tf / 4.0)) & 3;
            } else if (tf < 345.0) {
                // Iconic Torchic stumble & slide!
                tx = 175f + (float) ((tf - 290.0) * 0.45);
                tFrame = 4 + (((int) (tf / 6.0)) & 1);
            } else if (tf < 515.0) {
                tx = 200f - (float) ((tf - 345.0) * 0.25);
                tFrame = ((int) (tf / 3.5)) & 3;
            } else {
                // Speed up to chase the bike off screen left!
                tx = 157f - (float) ((tf - 515.0) * 2.1);
                tFrame = ((int) (tf / 3.0)) & 3;
            }
            int ty = 94 + (tFrame >= 4 ? 4 : 0);
            srcR.set(0, tFrame * 32, 32, (tFrame + 1) * 32);
            dstR.set(Math.round(tx) - 16, ty, Math.round(tx) + 16, ty + 32);
            c.drawBitmap(bmpS2Torchic, srcR, dstR, bmpPaint);
        }

        // 7. Manectric bounding in foreground (TIMER_MANECTRIC_ENTER - 1026 = 62..430)
        if (f >= 62.0 && f < 460.0) {
            double mf = f - 62.0;
            float mx;
            float my = 96f;
            if (mf < 80.0) {
                mx = (LCD_W + 32) - (float) (mf * 1.9);
            } else if (mf < 240.0) {
                float ang = (float) ((mf - 80.0) * 0.045);
                mx = 120f + (float) Math.cos(ang) * 48f;
                my = 96f + (float) Math.sin(ang) * 10f;
            } else {
                mx = 160f - (float) ((mf - 240.0) * 2.2);
            }
            int mFrame = ((int) (mf / 4.0)) & 3;
            srcR.set(0, mFrame * 64, 64, (mFrame + 1) * 64);
            dstR.set(Math.round(mx) - 32, Math.round(my), Math.round(mx) + 32, Math.round(my) + 64);
            c.drawBitmap(bmpS2Manectric, srcR, dstR, bmpPaint);
        }

        // 8. Flygon swooping majestically overhead from left (TIMER_FLYGON_ENTER - 1026 = 368..960)
        if (f >= 368.0 && f < 980.0) {
            double ff = f - 368.0;
            float fx, fy;
            if (ff < 110.0) {
                float t = clamp01(ff / 110.0);
                float ease = 1f - (1f - t) * (1f - t);
                fx = -110f + ease * 195f;
                fy = 18f + (float) Math.sin(ff * 0.06) * 6f;
            } else if (ff < 440.0) {
                fx = 85f + (float) Math.sin((ff - 110.0) * 0.03) * 18f;
                fy = 18f + (float) Math.sin(ff * 0.07) * 8f;
            } else {
                float t = clamp01((ff - 440.0) / 140.0);
                fx = 85f + t * 220f;
                fy = 18f - t * 50f;
            }
            c.drawBitmap(bmpS2Flygon, Math.round(fx), Math.round(fy), bmpPaint);
        }

        // Fade in from white (0..18) and slow fade out to white (920..1042)
        if (f < 18.0) {
            drawOverlay(c, Color.WHITE, (float) (1.0 - f / 18.0));
        } else if (f >= 920.0) {
            drawOverlay(c, Color.WHITE, clamp01((f - 920.0) / 110.0));
        }
    }

    private static float computePlayerBikeX(double f) {
        if (f < 83.0) {
            float t = clamp01(f / 83.0);
            float ease = 1f - (1f - t) * (1f - t);
            return (LCD_W + 32f) - ease * 136f; // enters to x=136
        } else if (f < 188.0) {
            float t = clamp01((f - 83.0) / 105.0);
            return 136f + t * 34f; // drifts slightly right to x=170
        } else if (f < 372.0) {
            float t = clamp01((f - 188.0) / 184.0);
            return 170f - t * 62f; // surges forward to x=108
        } else if (f < 550.0) {
            float t = clamp01((f - 372.0) / 178.0);
            return 108f + t * 44f; // eases back as Flygon arrives to x=152
        } else if (f < 701.0) {
            return 152f + (float) Math.sin((f - 550.0) * 0.05) * 4f; // holds
        } else {
            float t = clamp01((f - 701.0) / 95.0);
            return 152f - t * t * 230f; // zooms off left
        }
    }

    // -------------------------------------------------------------------------
    // Phase 3: Pokeball -> Groudon -> Kyogre -> Storm Clouds & Lightning -> Rayquaza Blast
    // -------------------------------------------------------------------------
    private void drawScene3(Canvas c, double f) {
        if (f < 43.0) {
            drawScene3Pokeball(c, f);
        } else if (f < 315.0) {
            drawScene3Groudon(c, f - 43.0);
        } else if (f < 575.0) {
            drawScene3Kyogre(c, f - 315.0);
        } else if (f < 735.0) {
            drawScene3CloudsAndLightning(c, f - 575.0);
        } else {
            drawScene3Rayquaza(c, f - 735.0);
        }
    }

    private void drawScene3Pokeball(Canvas c, double f) {
        // Deep indigo speed-streak backdrop + rapidly spinning/zooming Pokeball
        c.drawColor(Color.rgb(18, 28, 86));
        int sx = ((int) (f * 7.5)) % 256;
        int sy = ((int) (f * 5.0)) % 256;
        for (int by = -sy; by < LCD_H; by += 256) {
            for (int bx = -sx; bx < LCD_W; bx += 256) {
                c.drawBitmap(bmpS3Streaks, bx, by, bmpPaint);
            }
        }

        c.save();
        float scale = (float) (0.35 + (f / 43.0) * 1.45);
        float rot = (float) (f * 18.0);
        c.translate(LCD_W * 0.5f, LCD_H * 0.5f);
        c.rotate(rot);
        c.scale(scale, scale);
        c.drawBitmap(bmpS3Pokeball, -128, -128, bmpPaint);
        c.restore();

        if (f < 8.0) {
            drawOverlay(c, Color.WHITE, (float) (1.0 - f / 8.0));
        } else if (f >= 28.0) {
            drawOverlay(c, Color.WHITE, clamp01((f - 28.0) / 14.0));
        }
    }

    private void drawScene3Groudon(Canvas c, double f) {
        // Widescreen cinematic letterbox narrowing in (0..16)
        int barH = f < 16.0 ? Math.round((float) (f / 16.0 * 28.0)) : 28;
        c.save();
        c.clipRect(0, barH, LCD_W, LCD_H - barH);

        // Scrolling volcanic magma backdrop
        int bgX = ((int) (f * 1.2)) % 256;
        int bgY = ((int) (f * 0.8)) % 256;
        for (int y = -bgY; y < LCD_H; y += 256) {
            for (int x = -bgX; x < LCD_W; x += 256) {
                c.drawBitmap(bmpS3GroudonBg, x, y, bmpPaint);
            }
        }

        // Exact measured centroids of the 3 poses inside 512x512 s3_groudon.png:
        //   Pose 0 (top-right): cx=378.5, cy=43.5 (crouching)
        //   Pose 1 (mid):       cx=203.0, cy=168.5 (roaring)
        //   Pose 2 (bot-left):  cx=123.5, cy=392.0 (lunging)
        float gx, gy, scale;
        int shake = 0;
        float glowAlpha = 0f;
        if (f < 52.0) {
            // Sweeps across screen from right to dead center (Pose 0)
            float t = clamp01(f / 52.0);
            gx = 468f - t * 90f;
            gy = 44f;
            scale = 1.15f;
        } else if (f < 105.0) {
            // Shaking crouch with glowing markings building up (Pose 0)
            gx = 378f;
            gy = 44f;
            scale = 1.15f;
            shake = (((int) f) & 2) != 0 ? 2 : -2;
            glowAlpha = (float) Math.abs(Math.sin((f - 52.0) * 0.14));
        } else if (f < 185.0) {
            // Cut to Pose 1 (roaring Groudon dead center) with tremor + blazing blue markings!
            gx = 203f;
            gy = 169f;
            scale = 1.18f;
            shake = (((int) f) & 2) != 0 ? 3 : -3;
            glowAlpha = f < 160.0 ? 0.9f : clamp01(1.0 - (f - 160.0) / 25.0);
        } else {
            // Cut to Pose 2 zooming dramatically forward!
            float t = clamp01((f - 185.0) / 85.0);
            gx = 124f;
            gy = 392f;
            scale = 1.12f + t * 0.42f;
            shake = (((int) f) & 2) != 0 ? 2 : -2;
            glowAlpha = 0.55f + 0.45f * (float) Math.sin(f * 0.25);
        }

        // Draw Groudon centered on (120, 80 + shake)
        c.save();
        c.translate(LCD_W * 0.5f, LCD_H * 0.5f + shake);
        c.scale(scale, scale);
        c.drawBitmap(bmpS3Groudon, -gx, -gy, bmpPaint);
        if (glowAlpha > 0.02f) {
            alphaPaint.setAlpha(Math.round(glowAlpha * 255f));
            c.drawBitmap(bmpS3GroudonGlow, -gx, -gy, alphaPaint);
        }
        c.restore();

        // Erupting magma embers / volcanic rock particles during Groudon's roar!
        if (f >= 48.0 && f < 250.0) {
            for (int i = 0; i < 14; i++) {
                double rf = (f - 48.0 + i * 19.0) % 64.0;
                float t = (float) (rf / 64.0);
                float rx = 20f + ((i * 53) % 200) + (float) Math.sin(i * 1.7) * t * 24f;
                float ry = 136f - t * 115f + t * t * 30f;
                int sz = 3 + (i % 3);
                fillPaint.setColor((i % 2 == 0) ? Color.rgb(72, 24, 18) : Color.rgb(255, 138, 40));
                c.drawRect(rx, ry, rx + sz, ry + sz, fillPaint);
            }
        }
        c.restore();

        // Black letterbox bars
        fillPaint.setColor(Color.BLACK);
        c.drawRect(0, 0, LCD_W, barH, fillPaint);
        c.drawRect(0, LCD_H - barH, LCD_W, LCD_H, fillPaint);

        if (f < 12.0) {
            drawOverlay(c, Color.WHITE, (float) (1.0 - f / 12.0));
        } else if (f >= 245.0) {
            drawOverlay(c, Color.WHITE, clamp01((f - 245.0) / 26.0));
        }
    }

    private void drawScene3Kyogre(Canvas c, double f) {
        int barH = 28;
        c.save();
        c.clipRect(0, barH, LCD_W, LCD_H - barH);

        // Deep-sea backdrop with horizontal ocean current scroll
        int bgX = ((int) (f * 1.6)) % 256;
        int bgY = ((int) (f * 0.5)) % 256;
        for (int y = -bgY; y < LCD_H; y += 256) {
            for (int x = -bgX; x < LCD_W; x += 256) {
                c.drawBitmap(bmpS3KyogreBg, x, y, bmpPaint);
            }
        }

        // Exact measured centroids of the 3 poses inside 512x512 s3_kyogre.png:
        //   Pose 0 (top-left):  cx=173.5, cy=127.0 (gliding)
        //   Pose 1 (bot-left):  cx=173.5, cy=377.5 (fin stroke down)
        //   Pose 2 (bot-right): cx=429.5, cy=383.5 (fin stroke up / roar)
        float kx, ky, scale;
        float glowAlpha = 0f;
        if (f < 72.0) {
            // Smooth sinusoidal glide in from right to dead center (Pose 0)
            float t = clamp01(f / 72.0);
            kx = 174f - (1f - t) * 95f;
            ky = 127f + (float) Math.sin(t * Math.PI) * 14f;
            scale = 1.15f;
        } else if (f < 165.0) {
            // Alternating giant fin flaps (Pose 1 <-> Pose 2)
            int flap = ((int) ((f - 72.0) / 14.0)) & 1;
            kx = flap == 0 ? 174f : 430f;
            ky = flap == 0 ? 378f : 384f;
            scale = 1.18f;
            glowAlpha = flap == 1 ? 0.5f : 0.15f;
        } else {
            // Roar & upward surge with blazing crimson markings!
            float t = clamp01((f - 165.0) / 90.0);
            kx = 430f;
            ky = 384f;
            scale = 1.18f + t * 0.42f;
            glowAlpha = 0.65f + 0.35f * (float) Math.sin(f * 0.28);
        }

        c.save();
        c.translate(LCD_W * 0.5f, LCD_H * 0.5f);
        c.scale(scale, scale);
        c.drawBitmap(bmpS3Kyogre, -kx, -ky, bmpPaint);
        if (glowAlpha > 0.02f) {
            alphaPaint.setAlpha(Math.round(glowAlpha * 255f));
            c.drawBitmap(bmpS3KyogreGlow, -kx, -ky, alphaPaint);
        }
        c.restore();

        // Rising underwater bubbles (s3_bubbles.png = 16x192)
        for (int i = 0; i < 12; i++) {
            double bf = (f + i * 23.0) % 76.0;
            float t = (float) (bf / 76.0);
            float bx = 18f + ((i * 47) % 204) + (float) Math.sin(bf * 0.15 + i) * 5f;
            float by = 134f - t * 112f;
            int bFrame = i % 6;
            srcR.set(0, bFrame * 16, 16, (bFrame + 1) * 16);
            dstR.set(Math.round(bx) - 8, Math.round(by) - 8, Math.round(bx) + 8, Math.round(by) + 8);
            c.drawBitmap(bmpS3Bubbles, srcR, dstR, bmpPaint);
        }
        c.restore();

        fillPaint.setColor(Color.BLACK);
        c.drawRect(0, 0, LCD_W, barH, fillPaint);
        c.drawRect(0, LCD_H - barH, LCD_W, LCD_H, fillPaint);

        if (f < 12.0) {
            drawOverlay(c, Color.WHITE, (float) (1.0 - f / 12.0));
        } else if (f >= 232.0) {
            drawOverlay(c, Color.WHITE, clamp01((f - 232.0) / 26.0));
        }
    }

    private void drawScene3CloudsAndLightning(Canvas c, double f) {
        int barH = 28;
        c.save();
        c.clipRect(0, barH, LCD_W, LCD_H - barH);

        // Bright sky & sun engulfed by left + right storm clouds closing inward (f=0..72)
        c.drawBitmap(bmpS3CloudsSun, 0, 0, bmpPaint);
        float closeT = clamp01(f / 62.0);
        int leftOffset = Math.round((1f - closeT) * 80f);
        int rightOffset = Math.round((1f - closeT) * 80f);
        c.drawBitmap(bmpS3CloudsLeft, -leftOffset, 0, bmpPaint);
        c.drawBitmap(bmpS3CloudsRight, rightOffset, 0, bmpPaint);

        // Darken sky into storm slate RGB(9*8, 10*8, 10*8) = (72, 80, 80) -> dark storm
        float darkT = clamp01((f - 26.0) / 40.0);
        if (darkT > 0.01f) {
            fillPaint.setColor(Color.argb(Math.round(darkT * 215f), 26, 30, 34));
            c.drawRect(0, 0, LCD_W, LCD_H, fillPaint);
        }

        // Lightning Bolt 1 at x=200 (f=76..98) and Bolt 2 at x=40 (f=122..144)
        drawLightningStrike(c, f - 76.0, 184);
        drawLightningStrike(c, f - 122.0, 24);
        c.restore();

        fillPaint.setColor(Color.BLACK);
        c.drawRect(0, 0, LCD_W, barH, fillPaint);
        c.drawRect(0, LCD_H - barH, LCD_W, LCD_H, fillPaint);

        if (f < 10.0) {
            drawOverlay(c, Color.WHITE, (float) (1.0 - f / 10.0));
        }
    }

    private void drawLightningStrike(Canvas c, double dt, int x) {
        if (dt < 0.0 || dt > 24.0) return;
        // Brief bright white sky flash on bolt impact
        if (dt < 6.0 || (dt >= 10.0 && dt < 14.0)) {
            fillPaint.setColor(Color.argb(dt < 6.0 ? 150 : 95, 225, 245, 255));
            c.drawRect(0, 0, LCD_W, LCD_H, fillPaint);
        }
        // s3_lightning.png (32x192): top 96px is thin strike (3x32), bottom 96px is forked strike (3x32)
        int srcY = (dt < 8.0) ? 0 : 96;
        srcR.set(0, srcY, 32, srcY + 96);
        dstR.set(x, 32, x + 32, 128);
        alphaPaint.setAlpha(dt > 16.0 ? Math.round((float) (1.0 - (dt - 16.0) / 8.0) * 255f) : 255);
        c.drawBitmap(bmpS3Lightning, srcR, dstR, alphaPaint);
    }

    private void drawScene3Rayquaza(Canvas c, double f) {
        int barH = 28;
        c.save();
        c.clipRect(0, barH, LCD_W, LCD_H - barH);

        // Rayquaza tremor during descent & Hyper Beam charge
        int shake = (((int) f) & 2) != 0 ? 1 : -1;
        c.drawBitmap(bmpS3Rayquaza, 0, shake, bmpPaint);

        // Igniting eyes, golden rings & blazing mouth (f=35..140)
        float glow = clamp01((f - 30.0) / 55.0);
        if (glow > 0.01f) {
            alphaPaint.setAlpha(Math.round(glow * 255f));
            c.drawBitmap(bmpS3RayquazaGlow, 0, shake, alphaPaint);
        }

        // Foreground storm clouds parting cleanly outward from Rayquaza (exact Task_Scene3_Rayquaza!)
        float part = f < 44.0 ? clamp01(f / 44.0) : (1f + clamp01((f - 44.0) / 48.0) * 1.4f);
        int clShift = Math.round(part * 48f);
        int clY = Math.round(-part * 10f);
        // Left & right halves of rayquaza_clouds parting away from center
        srcR.set(0, 0, 120, 160);
        dstR.set(-clShift, clY, 120 - clShift, 160 + clY);
        c.drawBitmap(bmpS3RayquazaClouds, srcR, dstR, bmpPaint);
        srcR.set(120, 0, 240, 160);
        dstR.set(120 + clShift, clY, 240 + clShift, 160 + clY);
        c.drawBitmap(bmpS3RayquazaClouds, srcR, dstR, bmpPaint);

        // Charging & erupting Hyper Beam orb at Rayquaza's mouth (120, 88)! (f=95..165)
        if (f >= 95.0) {
            float ot = clamp01((f - 95.0) / 58.0);
            float orbScale = (ot < 0.35f)
                    ? (0.18f + (ot / 0.35f) * 0.42f)
                    : (0.60f + (float) Math.pow((ot - 0.35f) / 0.65f, 2.0) * 5.6f);
            float r = 32f * orbScale;
            dstRF.set(120f - r, 86f - r, 120f + r, 86f + r);
            c.drawBitmap(bmpS3Orb, null, dstRF, bmpPaint);
        }
        c.restore();

        fillPaint.setColor(Color.BLACK);
        c.drawRect(0, 0, LCD_W, barH, fillPaint);
        c.drawRect(0, LCD_H - barH, LCD_W, LCD_H, fillPaint);

        // Initial fade in from storm slate (0..18)
        if (f < 18.0) {
            drawOverlay(c, Color.rgb(32, 36, 40), (float) (1.0 - f / 18.0));
        }

        // Blinding emerald-white Hyper Beam flash swallowing the whole LCD -> seamless Title Screen handoff!
        if (f >= 132.0) {
            float flash = clamp01((f - 132.0) / 30.0);
            drawOverlay(c, Color.WHITE, flash);
        }
    }

    private void drawScrollY(Canvas c, Bitmap bmp, float vofs) {
        int y = -Math.round(vofs);
        c.drawBitmap(bmp, 0, y, bmpPaint);
    }

    private void drawTileWrapX(Canvas c, Bitmap bmp, int scrollX, int y, int h) {
        int bw = bmp.getWidth();
        int sx = ((scrollX % bw) + bw) % bw;
        int firstW = Math.min(LCD_W, bw - sx);
        srcR.set(sx, 0, sx + firstW, h);
        dstR.set(0, y, firstW, y + h);
        c.drawBitmap(bmp, srcR, dstR, bmpPaint);
        if (firstW < LCD_W) {
            int rem = LCD_W - firstW;
            srcR.set(0, 0, rem, h);
            dstR.set(firstW, y, LCD_W, y + h);
            c.drawBitmap(bmp, srcR, dstR, bmpPaint);
        }
    }

    private void drawOverlay(Canvas c, int color, float alpha) {
        if (alpha <= 0.004f) return;
        fillPaint.setColor(Color.argb(Math.round(clamp01(alpha) * 255f),
                Color.red(color), Color.green(color), Color.blue(color)));
        c.drawRect(0, 0, LCD_W, LCD_H, fillPaint);
    }

    private static float clamp01(double v) {
        return v <= 0.0 ? 0f : (v >= 1.0 ? 1f : (float) v);
    }
}
