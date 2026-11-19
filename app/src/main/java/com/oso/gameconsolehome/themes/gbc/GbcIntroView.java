package com.oso.gameconsolehome.themes.gbc;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import androidx.core.graphics.PathParser;

import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.List;

/**
 * Hardware-accurate Game Boy Color boot, Pokemon Crystal splash/opening movie, and interactive
 * Pokemon Crystal title screen rendered inside the Grape Game Boy Color shell at 59.7275 Hz.
 *
 * <p>Stages:
 * <ol>
 *   <li><b>GBC BIOS</b> ({@code cgb_boot.asm}): stationary GAME BOY wordmark with 2-frame-per-tile
 *       8-color rainbow palette sweep, two-note chime, 48-frame hold, and 64-frame fade to white.</li>
 *   <li><b>Copyright &amp; Game Freak Presents</b> ({@code splash.asm}): 100-frame copyright card
 *       followed by the full 46-frame Ditto bounce, morph, Omanyte spiral, and golden star logo.</li>
 *   <li><b>Pokemon Crystal Opening Movie</b> ({@code intro.asm}, Scenes 1-28): Unown A, parallax
 *       forest, Unown I &amp; H, Suicune sprint, rustling grass with Wooper &amp; Pichu, 8-Unown
 *       cascade, fast forest &amp; Suicune leap, upward pounce with motion lines &amp; Unown F,
 *       Suicune close-up pan, back view with gathering Unown, whiteout, and Unown spelling CRYSTAL,
 *       synced to {@link GbcBgm.Track#INTRO_1} and {@link GbcBgm.Track#INTRO_2}.</li>
 *   <li><b>Pokemon Crystal Title Screen</b> ({@code title.asm}): interlaced scanline logo weave +
 *       descending purple crystal entrance, 4-frame running Suicune animation, looping Crystal
 *       title music, waiting indefinitely for a button press to enter Goldenrod City.</li>
 * </ol>
 *
 * <p>Pressing a button at any point during the BIOS, Splash, or Opening Movie skips directly to
 * the Title Screen (logo screen). Pressing a button on the Title Screen enters Goldenrod City.
 */
final class GbcIntroView extends View {
    private static final int LCD_W = GbcShell.LCD_W;
    private static final int LCD_H = GbcShell.LCD_H;
    private static final double GBC_FPS = 59.7275;

    private enum Phase {
        BIOS,
        SPLASH,
        MOVIE_P1,
        MOVIE_P2,
        TITLE_ENTRANCE,
        TITLE_WAIT
    }

    // Exact 8 GBC boot ROM AnimationColors (cgb_boot.asm: White, Cyan, Green, Yellow, Orange, Red, Purple, Blue)
    private static final int[] GBC_PALETTE = {
            Color.rgb(255, 255, 255),
            Color.rgb(123, 214, 247),
            Color.rgb(57, 181, 66),
            Color.rgb(255, 231, 0),
            Color.rgb(239, 90, 0),
            Color.rgb(239, 0, 74),
            Color.rgb(198, 74, 222),
            Color.rgb(0, 66, 173)
    };
    private static final int GBC_NINTENDO = Color.rgb(206, 24, 57);

    // Phase frame counts (at 59.7275 Hz)
    private static final int BIOS_TOTAL_F = 173;      // 52 sweep + 4 + 5 chime + 48 hold + 64 fade-white
    private static final int SPLASH_TOTAL_F = 526;    // 10 black + 100 copy + 416 GF Presents

    // Movie Part 1 (synced to gbc_bgm_intro1.m4a, ~15.0s = 896 frames)
    private static final int P1_S2_END = 152;         // Unown A (pulse at f=119 -> 2.00s)
    private static final int P1_S4_END = 336;         // Forest panorama scroll
    private static final int P1_S6_END = 468;         // Unown I & H (pulses at f=368 -> 6.16s, f=432 -> 7.23s)
    private static final int P1_S8_END = 562;         // Forest + Suicune sprint across (64 scroll + 30 run)
    private static final int P1_S10_END = 682;        // Forest + rustling grass + Wooper & Pichu
    private static final int P1_TOTAL_F = 892;        // 8-Unown cascade (682..892 -> 11.42s..14.93s)

    // Movie Part 2 (synced to gbc_bgm_intro2.m4a, ~19.0s = 1135 frames)
    private static final int P2_S14_END = 144;        // Fast forest + Suicune run & jump
    private static final int P2_S16_END = 298;        // Suicune jump upward + motion lines + Unown F
    private static final int P2_S18_END = 430;        // Suicune close-up pan & hold
    private static final int P2_S20_END = 610;        // Suicune back view + 8 Unown gathering
    private static final int P2_S25_END = 730;        // Silhouette + fade to white + white hold
    private static final int P2_TOTAL_F = 1135;       // CRYSTAL Unown wordmark + clear + whoosh

    // Title entrance (28 frames = 0.47s: hSCX 112 -> 0 by 4, crystal y -34 -> 6 by 2)
    private static final int TITLE_ENTRANCE_F = 28;

    // Exact fade-to-white palette steps from gfx/intro/fade.pal (8 steps x 4 shades)
    private static final int[][] FADE_WHITE_PAL = {
            {rgb5(24, 12, 9), rgb5(31, 31, 31), rgb5(12, 0, 31), rgb5(0, 0, 0)},
            {rgb5(31, 19, 5), rgb5(31, 31, 31), rgb5(15, 5, 31), rgb5(7, 7, 7)},
            {rgb5(31, 21, 9), rgb5(31, 31, 31), rgb5(18, 9, 31), rgb5(11, 11, 11)},
            {rgb5(31, 23, 13), rgb5(31, 31, 31), rgb5(21, 13, 31), rgb5(15, 15, 15)},
            {rgb5(31, 25, 17), rgb5(31, 31, 31), rgb5(24, 17, 31), rgb5(19, 19, 19)},
            {rgb5(31, 27, 21), rgb5(31, 31, 31), rgb5(27, 21, 31), rgb5(23, 23, 23)},
            {rgb5(31, 29, 26), rgb5(31, 31, 31), rgb5(29, 26, 31), rgb5(27, 27, 27)},
            {rgb5(31, 31, 31), rgb5(31, 31, 31), rgb5(31, 31, 31), rgb5(31, 31, 31)}
    };

    private static final int[][] SUICUNE_BACK_BASE_PALS = {
            {rgb5(24, 12, 9), rgb5(20, 20, 20), rgb5(11, 11, 11), rgb5(0, 0, 0)},
            {rgb5(24, 12, 9), rgb5(31, 31, 31), rgb5(8, 9, 31), rgb5(0, 0, 0)}
    };
    private static final int[] UNOWN_BACK_PAL1 = {
            rgb5(24, 12, 9), rgb5(31, 31, 31), rgb5(12, 0, 31), rgb5(0, 0, 0)
    };
    private static final int BG_BURNT_ORANGE = rgb5(24, 12, 9);

    // Compact Nintendo logo paths borrowed from GbaView
    private static final String[] NINTENDO_PATHS = {
            "M 449.33,388.74 L 467.54,388.74 L 492.75,429.52 L 492.74,388.74 L 510.82,388.74 L 510.82,447.21 L 492.77,447.21 L 467.43,406.43 L 467.43,447.21 L 449.32,447.21 Z",
            "M 609.11,394.75 L 626.71,394.75 L 626.71,402.61 L 636.22,402.61 L 636.22,408.40 L 626.71,408.40 L 626.72,447.21 L 609.10,447.21 L 609.11,408.40 L 599.55,408.40 L 599.55,402.63 L 609.12,402.63 Z",
            "M 520.88,408.33 L 538.46,408.33 L 538.46,447.21 L 520.88,447.21 Z",
            "M 520.84,388.72 L 538.46,388.72 L 538.46,400.67 L 520.84,400.67 Z",
            "M 836.12,427.46 C 836.12,427.46 836.10,433.34 836.10,435.69 C 836.10,441.89 832.44,444.44 828.91,444.44 C 825.39,444.44 821.72,441.89 821.72,435.69 L 821.73,419.20 C 821.73,413.03 825.41,410.49 828.91,410.49 C 832.43,410.49 836.10,413.03 836.10,419.20 Z M 829.06,405.67 C 814.86,405.67 803.35,415.45 803.35,427.50 C 803.35,439.57 814.86,449.34 829.06,449.34 C 843.25,449.34 854.75,439.57 854.75,427.50 C 854.75,415.45 843.25,405.67 829.06,405.67 Z",
            "M 780.27,388.74 L 797.63,388.74 L 797.63,447.21 L 780.24,447.21 L 780.22,444.97 C 773.50,449.18 765.91,449.17 759.99,446.43 C 758.41,445.68 747.96,440.68 747.96,427.14 C 747.96,416.88 757.65,405.66 770.32,406.78 C 774.49,407.15 777.47,408.67 780.27,410.26 Z M 780.40,427.57 L 780.40,420.63 C 780.40,414.60 776.24,413.07 773.51,413.07 C 770.71,413.07 766.61,414.60 766.61,420.63 L 766.61,434.48 C 766.61,440.47 770.71,442.05 773.50,442.05 C 776.24,442.05 780.40,440.47 780.40,434.48 Z",
            "M 579.64,406.52 C 586.20,406.35 599.55,410.65 599.47,426.04 L 599.45,447.20 L 581.97,447.20 L 581.97,421.67 C 581.97,418.28 578.73,414.50 573.95,414.50 C 569.15,414.50 565.60,418.28 565.60,421.67 L 565.62,447.20 L 548.15,447.20 L 548.14,408.32 L 565.62,408.30 L 565.62,412.40 C 568.97,409.19 573.83,406.70 579.64,406.52 Z",
            "M 722.55,406.52 C 729.13,406.35 742.46,410.65 742.36,426.04 L 742.36,447.20 L 724.90,447.20 L 724.90,421.67 C 724.90,418.28 721.64,414.50 716.86,414.50 C 712.07,414.50 708.51,418.28 708.51,421.67 L 708.53,447.20 L 691.06,447.20 L 691.08,408.32 L 708.53,408.30 L 708.53,412.40 C 711.90,409.19 716.74,406.70 722.55,406.52 Z",
            "M 652.60,421.88 C 652.57,418.47 652.65,416.19 653.77,414.25 C 655.14,411.86 657.67,410.71 659.96,410.71 C 662.25,410.71 664.77,411.86 666.14,414.25 C 667.25,416.19 667.31,418.47 667.28,421.88 Z M 667.22,433.62 L 667.24,435.96 C 667.24,443.08 662.55,444.66 659.96,444.66 C 657.36,444.66 652.60,443.08 652.60,435.96 L 652.62,427.94 L 685.74,427.94 C 685.74,415.87 674.09,405.88 659.80,405.88 C 645.50,405.88 633.90,415.65 633.90,427.72 C 633.90,439.77 645.50,449.55 659.80,449.55 C 671.66,449.55 681.68,442.78 684.75,433.60 Z"
    };

    private static final class CodedLayer {
        final byte[] palIdx;
        final byte[] shade;
        final byte[] tileId;

        CodedLayer(Bitmap bmp) {
            int n = LCD_W * LCD_H;
            palIdx = new byte[n];
            shade = new byte[n];
            tileId = new byte[n];
            if (bmp == null) return;
            int[] px = new int[n];
            bmp.getPixels(px, 0, LCD_W, 0, 0, LCD_W, LCD_H);
            for (int i = 0; i < n; i++) {
                int c = px[i];
                palIdx[i] = (byte) Math.min(7, (Color.red(c) + 16) / 32);
                shade[i] = (byte) Math.min(3, (Color.green(c) + 40) / 80);
                tileId[i] = (byte) Color.blue(c);
            }
            bmp.recycle();
        }
    }

    private final GbcShell shell = new GbcShell();
    private final GbcSfx sfx;
    private final GbcBgm bgm;
    private final GbcTimeOfDay timeOfDay;

    private final Bitmap lcd = Bitmap.createBitmap(LCD_W, LCD_H, Bitmap.Config.ARGB_8888);
    private final Canvas lcdCanvas = new Canvas(lcd);
    private final Bitmap dynBmp = Bitmap.createBitmap(LCD_W, LCD_H, Bitmap.Config.ARGB_8888);
    private final int[] dynPixels = new int[LCD_W * LCD_H];

    // Loaded intro & title bitmaps
    private final Bitmap bmpCopyright;
    private final Bitmap bmpGfAtlas;
    private final Bitmap bmpForest;
    private final Bitmap bmpGrassRustle;
    private final Bitmap bmpSuicuneRun;
    private final Bitmap bmpPichu;
    private final Bitmap bmpWooper;
    private final Bitmap bmpPulse;
    private final Bitmap bmpJump0;
    private final Bitmap bmpJump1;
    private final Bitmap bmpMotionLines;
    private final Bitmap bmpUnownF;
    private final Bitmap bmpClose;
    private final Bitmap bmpTitleLogo;
    private final Bitmap bmpTitleCrystal;
    private final Bitmap bmpTitleSuicune;
    private final Bitmap bmpTitleCopy;

    // Palette-coded layers for exact hardware palette animation
    private final CodedLayer layerUnownA;
    private final CodedLayer layerUnownHI;
    private final CodedLayer layerUnowns8;
    private final CodedLayer layerSuicuneBack0;
    private final CodedLayer layerSuicuneBack1;
    private final CodedLayer layerCrystalWord;

    // BIOS wordmark paths
    private final Path gbFullPath = new Path();
    private final Path nintendoPath = new Path();

    private final Paint p = new Paint();
    private final Paint bmpPaint = new Paint();
    private final Rect srcR = new Rect();
    private final Rect dstR = new Rect();
    private final int[][] workPals = new int[8][4];

    final Tween curtain = new Tween();
    private Runnable onEnterWorld;

    private Phase phase = Phase.BIOS;
    private long phaseStartMs;
    private boolean playedBootSfx;
    private boolean playedGfStarSfx;
    private boolean playedTitleEntranceSfx;
    private boolean enteringWorld;

    GbcIntroView(Context ctx, GbcSfx sfx, GbcBgm bgm, GbcTimeOfDay timeOfDay) {
        super(ctx);
        this.sfx = sfx;
        this.bgm = bgm;
        this.timeOfDay = timeOfDay;

        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bmpPaint.setDither(false);

        AssetManager am = ctx.getAssets();
        bmpCopyright    = CrystalUi.loadAssetBitmap(am, "gbc/intro_copyright.png");
        bmpGfAtlas      = CrystalUi.loadAssetBitmap(am, "gbc/intro_gf_atlas.png");
        bmpForest       = CrystalUi.loadAssetBitmap(am, "gbc/intro_forest.png");
        bmpGrassRustle  = CrystalUi.loadAssetBitmap(am, "gbc/intro_grass_rustle.png");
        bmpSuicuneRun   = CrystalUi.loadAssetBitmap(am, "gbc/intro_suicune_run.png");
        bmpPichu        = CrystalUi.loadAssetBitmap(am, "gbc/intro_pichu.png");
        bmpWooper       = CrystalUi.loadAssetBitmap(am, "gbc/intro_wooper.png");
        bmpPulse        = CrystalUi.loadAssetBitmap(am, "gbc/intro_pulse.png");
        bmpJump0        = CrystalUi.loadAssetBitmap(am, "gbc/intro_suicune_jump_0.png");
        bmpJump1        = CrystalUi.loadAssetBitmap(am, "gbc/intro_suicune_jump_1.png");
        bmpMotionLines  = CrystalUi.loadAssetBitmap(am, "gbc/intro_motion_lines.png");
        bmpUnownF       = CrystalUi.loadAssetBitmap(am, "gbc/intro_unown_f.png");
        bmpClose        = CrystalUi.loadAssetBitmap(am, "gbc/intro_suicune_close.png");
        bmpTitleLogo    = CrystalUi.loadAssetBitmap(am, "gbc/intro_title_logo.png");
        bmpTitleCrystal = CrystalUi.loadAssetBitmap(am, "gbc/intro_title_crystal.png");
        bmpTitleSuicune = CrystalUi.loadAssetBitmap(am, "gbc/intro_title_suicune.png");
        bmpTitleCopy    = CrystalUi.loadAssetBitmap(am, "gbc/intro_title_copy.png");

        layerUnownA       = new CodedLayer(CrystalUi.loadAssetBitmap(am, "gbc/intro_unown_a.png"));
        layerUnownHI      = new CodedLayer(CrystalUi.loadAssetBitmap(am, "gbc/intro_unown_hi.png"));
        layerUnowns8      = new CodedLayer(CrystalUi.loadAssetBitmap(am, "gbc/intro_unowns.png"));
        layerSuicuneBack0 = new CodedLayer(CrystalUi.loadAssetBitmap(am, "gbc/intro_suicune_back_0.png"));
        layerSuicuneBack1 = new CodedLayer(CrystalUi.loadAssetBitmap(am, "gbc/intro_suicune_back_1.png"));
        layerCrystalWord  = new CodedLayer(CrystalUi.loadAssetBitmap(am, "gbc/intro_crystal_word.png"));

        buildBiosPaths(am);

        curtain.set(0);
        phaseStartMs = SystemClock.uptimeMillis();
        setFocusable(true);
    }

    private void buildBiosPaths(AssetManager am) {
        Typeface gbFace = Typeface.createFromAsset(am, "gba/fonts/game_boy_1989.ttf");
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(gbFace);
        tp.setTextSize(26f);
        String logo = "GAME BOY";
        float totalW = tp.measureText(logo);
        float targetW = 128f; // 16 tiles * 8px, matching cgb_boot.asm (_SCRN0 + 6*32 + 2)
        float sx = targetW / totalW;
        float sy = 21f / 26f;
        float baseX = 16f;
        float baseY = 72f;

        Path raw = new Path();
        tp.getTextPath(logo, 0, logo.length(), 0f, 0f, raw);
        Matrix m = new Matrix();
        m.postScale(sx, sy);
        m.postTranslate(baseX, baseY);
        raw.transform(m);
        gbFullPath.set(raw);

        nintendoPath.setFillType(Path.FillType.WINDING);
        float ninW = 64f;
        float ninSx = ninW / (854.75f - 449.32f);
        float ninSy = 11f / 60.83f;
        float ninTx = (LCD_W - ninW) * 0.5f - 449.32f * ninSx;
        float ninTy = 96f - 388.72f * ninSy;
        for (String d : NINTENDO_PATHS) {
            Path np = PathParser.createPathFromPathData(d);
            np.setFillType(Path.FillType.WINDING);
            m.reset();
            m.postScale(ninSx, ninSy);
            m.postTranslate(ninTx, ninTy);
            np.transform(m);
            nintendoPath.addPath(np);
        }
    }

    void setOnEnterWorld(Runnable r) {
        onEnterWorld = r;
    }

    void playIntro() {
        enteringWorld = false;
        playedBootSfx = false;
        playedGfStarSfx = false;
        playedTitleEntranceSfx = false;
        bgm.stop(true);
        bgm.preloadIntro();
        setPhase(Phase.BIOS, SystemClock.uptimeMillis());
        invalidate();
    }

    private void setPhase(Phase next, long nowMs) {
        phase = next;
        phaseStartMs = nowMs;
        if (next == Phase.MOVIE_P1) {
            bgm.play(GbcBgm.Track.INTRO_1, true);
        } else if (next == Phase.MOVIE_P2) {
            bgm.play(GbcBgm.Track.INTRO_2, true);
        } else if (next == Phase.TITLE_ENTRANCE) {
            playedTitleEntranceSfx = false;
            bgm.stop(true);
        } else if (next == Phase.TITLE_WAIT) {
            bgm.play(GbcBgm.Track.TITLE, true);
        }
    }

    private void skipToTitle() {
        if (phase == Phase.TITLE_ENTRANCE || phase == Phase.TITLE_WAIT || enteringWorld) return;
        bgm.stop(true);
        setPhase(Phase.TITLE_ENTRANCE, SystemClock.uptimeMillis());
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
                || k == KeyEvent.KEYCODE_MENU
                || k == KeyEvent.KEYCODE_G
                || k == KeyEvent.KEYCODE_X;
        boolean isSkip = isAction
                || k == KeyEvent.KEYCODE_BUTTON_B
                || k == KeyEvent.KEYCODE_BACK
                || k == KeyEvent.KEYCODE_ESCAPE;

        if (phase == Phase.TITLE_WAIT) {
            if (isAction) {
                enteringWorld = true;
                sfx.confirm();
                bgm.stop(false);
                if (onEnterWorld != null) post(onEnterWorld);
            }
            return true;
        }
        if (phase == Phase.TITLE_ENTRANCE) {
            return true; // Let the 0.47s logo weave complete cleanly
        }
        if (isSkip) {
            skipToTitle();
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = SystemClock.uptimeMillis();
        advancePhases(now);
        int f = currentFrame(now);

        switch (phase) {
            case BIOS:
                drawBios(lcdCanvas, f);
                break;
            case SPLASH:
                drawSplash(lcdCanvas, f);
                break;
            case MOVIE_P1:
                drawMoviePart1(lcdCanvas, f);
                break;
            case MOVIE_P2:
                drawMoviePart2(lcdCanvas, f);
                break;
            case TITLE_ENTRANCE:
                drawTitleEntrance(lcdCanvas, f);
                break;
            case TITLE_WAIT:
                drawTitleWait(lcdCanvas, f);
                break;
        }

        GbcTimeOfDay.Snapshot tod = timeOfDay.evaluate(GbcTimeOfDay.Mode.AUTO);
        shell.draw(canvas, w, h, lcd, tod.nightBlend);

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

    private int currentFrame(long nowMs) {
        return (int) Math.max(0L, Math.floor((nowMs - phaseStartMs) * GBC_FPS / 1000.0));
    }

    private void advancePhases(long nowMs) {
        int f = currentFrame(nowMs);
        switch (phase) {
            case BIOS:
                if (f >= BIOS_TOTAL_F) setPhase(Phase.SPLASH, nowMs);
                break;
            case SPLASH:
                if (f >= SPLASH_TOTAL_F) setPhase(Phase.MOVIE_P1, nowMs);
                break;
            case MOVIE_P1:
                if (f >= P1_TOTAL_F) setPhase(Phase.MOVIE_P2, nowMs);
                break;
            case MOVIE_P2:
                if (f >= P2_TOTAL_F) setPhase(Phase.TITLE_ENTRANCE, nowMs);
                break;
            case TITLE_ENTRANCE:
                if (f >= TITLE_ENTRANCE_F) setPhase(Phase.TITLE_WAIT, nowMs);
                break;
            case TITLE_WAIT:
                break;
        }
    }

    // ---------------------------------------------------------------- Stage 1: GBC BIOS

    private void drawBios(Canvas c, int f) {
        c.drawColor(Color.WHITE);

        if (!playedBootSfx && f >= 56) {
            playedBootSfx = true;
            sfx.boot();
        }

        // cgb_boot.asm DoIntroAnimation: 26 steps x 2 frames (52 frames).
        // Each 8px tile column (0..15 across x=16..144) steps through the 8 discrete GBC colors.
        int step = Math.min(26, f / 2);

        p.reset();
        p.setAntiAlias(false);
        p.setStyle(Paint.Style.FILL);

        for (int tileCol = 0; tileCol < 16; tileCol++) {
            int palIdx = Math.max(0, Math.min(7, step - tileCol));
            if (palIdx == 0) continue; // White (invisible on white background)
            c.save();
            c.clipRect(16 + tileCol * 8, 46, 16 + (tileCol + 1) * 8, 78);
            p.setColor(GBC_PALETTE[palIdx]);
            c.drawPath(gbFullPath, p);
            c.restore();
        }

        // Nintendo wordmark snaps in crisp once sweep reaches center-right
        if (step >= 18) {
            p.setColor(GBC_NINTENDO);
            c.drawPath(nintendoPath, p);
        }

        // Preboot fade to WHITE: 32 steps x 2 frames = frames 109..172
        if (f >= 109) {
            int fadeStep = Math.min(32, (f - 109) / 2);
            int alpha = Math.round(fadeStep * 255f / 32f);
            p.setColor(Color.argb(alpha, 255, 255, 255));
            c.drawRect(0, 0, LCD_W, LCD_H, p);
        }
    }

    // ---------------------------------------------------------------- Stage 2: Copyright + Game Freak

    private void drawSplash(Canvas c, int f) {
        c.drawColor(Color.BLACK);
        if (f < 10) return;

        // Copyright card: 100 frames (1.67s)
        if (f < 110) {
            c.drawBitmap(bmpCopyright, 0, 0, bmpPaint);
            return;
        }

        int gf = f - 110; // 0..415
        int atlasIdx;
        if (gf < 80) {
            // Ditto drop & double bounce: atlas frames 1..21 across 80 frames
            atlasIdx = 1 + Math.min(20, (gf * 21) / 80);
        } else if (gf < 112) {
            // Ditto morph & smile: atlas frames 22..29 across 32 frames
            atlasIdx = 22 + Math.min(7, ((gf - 80) * 8) / 32);
        } else if (gf < 176) {
            // Ditto -> Omanyte -> Star transform: atlas frames 30..41 across 64 frames
            atlasIdx = 30 + Math.min(11, ((gf - 112) * 12) / 64);
        } else if (gf < 208) {
            // Golden star hold before text: 32 frames
            atlasIdx = 41;
        } else if (gf < 272) {
            // GAME FREAK appears + chime: 64 frames
            if (!playedGfStarSfx) {
                playedGfStarSfx = true;
                sfx.star();
            }
            atlasIdx = 42;
        } else if (gf < 400) {
            // GAME FREAK PRESENTS: 128 frames
            atlasIdx = 43;
        } else if (gf < 408) {
            // Text clears, star remains briefly
            atlasIdx = 44;
        } else {
            // Black gap before CrystalIntro
            atlasIdx = 45;
        }

        int col = atlasIdx % 8;
        int row = atlasIdx / 8;
        srcR.set(col * LCD_W, row * LCD_H, (col + 1) * LCD_W, (row + 1) * LCD_H);
        dstR.set(0, 0, LCD_W, LCD_H);
        c.drawBitmap(bmpGfAtlas, srcR, dstR, bmpPaint);
    }

    // ---------------------------------------------------------------- Stage 3A: Crystal Opening Part 1

    private void drawMoviePart1(Canvas c, int f) {
        c.drawColor(Color.BLACK);

        // Scene 1-2: Unown A fades in, pulses at f=119, fades out
        if (f < P1_S2_END) {
            int sf = f - 23; // 23-frame black lead matches audio peak at 2.00s (sf=96)
            if (sf < 0 || sf >= 128) return;
            renderUnownFade(layerUnownA, 0, sf);
            c.drawBitmap(dynBmp, 0, 0, bmpPaint);
            if (sf >= 96) {
                drawUnownPulse(c, 80, 80, sf - 96);
            }
            return;
        }

        // Scene 3-4: Outdoor forest perspective scroll
        if (f < P1_S4_END) {
            int sf = f - P1_S2_END;
            if (sf < 8) return; // Brief scene cut black
            int scrollF = sf - 8;
            drawPerspectiveForest(c, scrollF / 2, scrollF * 2);
            return;
        }

        // Scene 5-6: Unown I (pal 0, pulse at sf=32) & Unown H (pal 1, pulse at sf=96)
        if (f < P1_S6_END) {
            int sf = f - P1_S4_END;
            if (sf >= 128) return;
            if (sf < 64) {
                renderUnownFade(layerUnownHI, 0, sf);
            } else {
                renderUnownFade(layerUnownHI, 1, sf);
            }
            c.drawBitmap(dynBmp, 0, 0, bmpPaint);
            if (sf >= 32 && sf < 56) {
                drawUnownPulse(c, 112, 48, sf - 32);
            }
            if (sf >= 96 && sf < 120) {
                drawUnownPulse(c, 40, 104, sf - 96);
            }
            return;
        }

        // Scene 7-8: Outdoor forest scrolls 64 frames, then Suicune sprints across (30 frames)
        if (f < P1_S8_END) {
            int sf = f - P1_S6_END;
            int scrollF = Math.min(sf, 64);
            drawPerspectiveForest(c, scrollF / 2, scrollF * 2);
            if (sf >= 64) {
                int runF = sf - 64;
                int globalX = Math.max(0, 240 - runF * 8);
                int suiX = 212 + globalX - 256; // depixel 13,27 + wGlobalAnimXOffset wraps across 160px
                int suiY = 88;
                int suiFrame = (runF / 3) % 4;
                drawSuicuneRunFrame(c, suiFrame, suiX, suiY);
            }
            return;
        }

        // Scene 9-10: Forest stops, grass rustles (36 frames), Wooper & Pichu hop out
        if (f < P1_S10_END) {
            int sf = f - P1_S8_END;
            // Upper trees at stopped scroll position
            drawWrappedBand(c, bmpForest, 32, 0, 96);
            // Lower grass with rustling animation (cycles every 4 frames for 36 frames)
            int grassIdx = 0;
            if (sf < 36) {
                int[] seq = {0, 1, 2, 1};
                grassIdx = seq[(sf / 4) & 3];
            }
            drawGrassRustleBand(c, grassIdx, 128);

            // Wooper hops out at sf=16
            if (sf >= 16) {
                int wf = sf - 16;
                int hop = pichuWooperHopOffset(wf);
                c.drawBitmap(bmpWooper, 24, 104 + hop, bmpPaint);
            }
            // Pichu hops out at sf=36 (3-frame head turn after 32 frames)
            if (sf >= 36) {
                int pf = sf - 36;
                int hop = pichuWooperHopOffset(pf);
                int pFrame = pf < 32 ? 0 : (pf < 39 ? 1 : 2);
                srcR.set(pFrame * 40, 0, (pFrame + 1) * 40, 40);
                dstR.set(104, 96 + hop, 144, 136 + hop);
                c.drawBitmap(bmpPichu, srcR, dstR, bmpPaint);
            }
            return;
        }

        // Scene 11-12: 8-Unown cascade (4 slow @ 32f, then 4 double-speed @ 16f)
        int sf = f - P1_S10_END;
        if (sf >= 192) return;
        if (sf < 128) {
            int pal = (sf >> 5) & 7;
            int timer = (sf & 0x1F) << 1;
            renderUnownFade(layerUnowns8, pal, timer);
        } else {
            int pal = 4 + ((sf >> 4) & 3);
            int timer = (sf & 0x0F) << 2;
            renderUnownFade(layerUnowns8, pal, timer);
        }
        c.drawBitmap(dynBmp, 0, 0, bmpPaint);
    }

    // ---------------------------------------------------------------- Stage 3B: Crystal Opening Part 2

    private void drawMoviePart2(Canvas c, int f) {
        c.drawColor(Color.BLACK);

        // Scene 13-14: Fast forest scroll (hSCX -= 10/frame), Suicune runs & leaps!
        if (f < P2_S14_END) {
            int sf = f;
            int bgScroll = Math.floorMod(-sf * 10, bmpForest.getWidth());
            drawWrappedBand(c, bmpForest, bgScroll, 0, LCD_H);

            int suiX = 62;
            int suiY = 86;
            int suiFrame = (sf / 3) % 4;
            boolean visible = true;
            if (sf >= 64 && sf < 96) {
                suiX -= (sf - 64) * 2;
            } else if (sf >= 96) {
                int jf = sf - 96;
                suiX = 62 - 64 - jf * 8;
                int angle = jf * 2;
                int yOff = -(int) Math.round(32.0 * Math.sin(angle * Math.PI / 32.0));
                suiY += yOff;
                suiFrame = jf < 3 ? 3 : 0;
                if (suiX < -64) visible = false;
            }
            if (visible) {
                drawSuicuneRunFrame(c, suiFrame, suiX, suiY);
            }
            return;
        }

        // Scene 15-16: Suicune jumping upward + rapid motion lines + Unown F appearing in front
        if (f < P2_S16_END) {
            int sf = f - P2_S14_END;
            c.drawColor(BG_BURNT_ORANGE);

            // Rapidly falling motion lines behind Suicune (16px/frame)
            int lineY = (sf * 16) % 40;
            for (int y = lineY - 40; y < LCD_H; y += 40) {
                c.drawBitmap(bmpMotionLines, 0, y, bmpPaint);
            }

            // Suicune slides up from bottom (144 -> 0 at 8px/frame = 18 frames)
            int slideY = Math.max(0, LCD_H - sf * 8);
            Bitmap jumpBmp = ((sf / 4) % 2 == 0) ? bmpJump0 : bmpJump1;
            if (slideY < LCD_H) {
                c.drawBitmap(jumpBmp, 0, slideY, bmpPaint);
            }

            // Unown F materializes at sf >= 64 (frames 0..4: 3, 3, 3, 7, hold)
            if (sf >= 64) {
                int uf = sf - 64;
                int uFrame;
                if (uf < 3) uFrame = 0;
                else if (uf < 6) uFrame = 1;
                else if (uf < 9) uFrame = 2;
                else if (uf < 16) uFrame = 3;
                else uFrame = 4;
                srcR.set(uFrame * 32, 0, (uFrame + 1) * 32, 48);
                dstR.set(24, 40, 56, 88);
                c.drawBitmap(bmpUnownF, srcR, dstR, bmpPaint);
            }
            return;
        }

        // Scene 17-18: Suicune Close-Up (slides hSCX from 0 to 96 at 8px/frame = 12 frames, holds)
        if (f < P2_S18_END) {
            int sf = f - P2_S16_END;
            int scx = Math.min(96, sf * 8);
            srcR.set(scx, 0, scx + LCD_W, LCD_H);
            dstR.set(0, 0, LCD_W, LCD_H);
            c.drawBitmap(bmpClose, srcR, dstR, bmpPaint);
            return;
        }

        // Scene 19-20: Suicune running away (back view) + 8 Unown appearing one by one
        if (f < P2_S20_END) {
            int sf = f - P2_S18_END;
            c.drawColor(BG_BURNT_ORANGE);

            // Rapid motion lines
            int lineY = (sf * 16) % 40;
            for (int y = lineY - 40; y < LCD_H; y += 40) {
                c.drawBitmap(bmpMotionLines, 0, y, bmpPaint);
            }

            // Pan vertically: hSCY from -40 to 0 over 40 frames
            int offsetY = Math.max(0, 40 - sf);
            // Count how many Unown palettes (2..7) have appeared: every 4 frames starting at sf=64
            int unownCount = sf < 64 ? 0 : Math.min(6, 1 + (sf - 64) / 4);
            renderSuicuneBack(layerSuicuneBack0, unownCount, -1);
            c.drawBitmap(dynBmp, 0, offsetY, bmpPaint);
            return;
        }

        // Scene 21-25: Suicune swaps frame -> holds 12f -> fades to PURE WHITE (32f) -> holds white
        if (f < P2_S25_END) {
            int sf = f - P2_S20_END;
            if (sf < 16) {
                renderSuicuneBack(layerSuicuneBack1, 6, -1);
                c.drawBitmap(dynBmp, 0, 0, bmpPaint);
            } else if (sf < 48) {
                int fadeIdx = Math.min(7, (sf - 16) / 4);
                renderSuicuneBack(layerSuicuneBack1, 6, fadeIdx);
                c.drawBitmap(dynBmp, 0, 0, bmpPaint);
            } else {
                c.drawColor(Color.WHITE);
            }
            return;
        }

        // Scene 26-28: Unown spell out C R Y S T A L on pure white, then cut to black before Title!
        int sf = f - P2_S25_END;
        int sceneLen = P2_TOTAL_F - P2_S25_END; // 405 frames
        if (sf >= sceneLen - 24) {
            // Clear to black for final 24 frames (whoosh at -8)
            c.drawColor(Color.BLACK);
            return;
        }
        renderCrystalWord(sf);
        c.drawBitmap(dynBmp, 0, 0, bmpPaint);
    }

    // ---------------------------------------------------------------- Stage 4: Title Screen

    private void drawTitleEntrance(Canvas c, int f) {
        c.drawColor(Color.BLACK);

        if (!playedTitleEntranceSfx && f == 0) {
            playedTitleEntranceSfx = true;
            sfx.star();
        }

        int step = Math.min(TITLE_ENTRANCE_F, f);
        int scx = Math.max(0, 112 - step * 4);
        int crysY = 6 - (TITLE_ENTRANCE_F - step) * 2;

        // 1. Descending purple crystal behind the logo
        c.drawBitmap(bmpTitleCrystal, 56, crysY, bmpPaint);

        // 2. Interlaced alternating scanline weave of Pokemon CRYSTAL VERSION logo (y=16..72)
        int logoW = bmpTitleLogo.getWidth();
        int logoH = bmpTitleLogo.getHeight();
        for (int row = 0; row < logoH; row++) {
            int dx = (row % 2 == 0) ? scx : -scx;
            srcR.set(0, row, logoW, row + 1);
            dstR.set(dx, 16 + row, dx + logoW, 17 + row);
            c.drawBitmap(bmpTitleLogo, srcR, dstR, bmpPaint);
        }

        // 3. Running Suicune already galloping underneath (every 8 frames)
        drawTitleSuicune(c, (f / 8) % 4);
    }

    private void drawTitleWait(Canvas c, int f) {
        c.drawColor(Color.BLACK);

        // 1. Purple crystal behind the logo on pure black
        c.drawBitmap(bmpTitleCrystal, 56, 6, bmpPaint);

        // 2. Crisp English Pokemon CRYSTAL VERSION logo
        c.drawBitmap(bmpTitleLogo, 0, 16, bmpPaint);

        // 3. Authentic 4-frame running Suicune silhouette (advances every 8 frames = 7.47 fps)
        drawTitleSuicune(c, (f / 8) % 4);

        // 4. Copyright footer
        c.drawBitmap(bmpTitleCopy, 0, 134, bmpPaint);
    }

    private void drawTitleSuicune(Canvas c, int frameIdx) {
        srcR.set(frameIdx * 64, 0, (frameIdx + 1) * 64, 48);
        dstR.set(48, 86, 112, 134);
        c.drawBitmap(bmpTitleSuicune, srcR, dstR, bmpPaint);
    }

    // ---------------------------------------------------------------- Palette-coded & sprite helpers

    private void renderUnownFade(CodedLayer layer, int activePal, int timer) {
        // Exact CrystalIntro_UnownFade curve (intro.asm lines 1241-1328)
        int t = timer & 0x3F;
        int hue = (t <= 31) ? t : (63 - t);
        int c0 = Color.BLACK;
        int c1 = rgb5(hue, hue, hue);
        int c2 = rgb5(0, hue / 2, hue);
        int c3 = rgb5(0, 0, hue);

        for (int i = 0; i < 8; i++) {
            if (i == activePal) {
                workPals[i][0] = c0;
                workPals[i][1] = c1;
                workPals[i][2] = c2;
                workPals[i][3] = c3;
            } else {
                workPals[i][0] = Color.BLACK;
                workPals[i][1] = Color.BLACK;
                workPals[i][2] = Color.BLACK;
                workPals[i][3] = Color.BLACK;
            }
        }
        applyCodedLayer(layer);
    }

    private void renderSuicuneBack(CodedLayer layer, int unownCount, int fadeStep) {
        if (fadeStep >= 0) {
            int[] fp = FADE_WHITE_PAL[Math.min(7, fadeStep)];
            for (int i = 0; i < 8; i++) {
                workPals[i][0] = fp[0];
                workPals[i][1] = fp[1];
                workPals[i][2] = fp[2];
                workPals[i][3] = fp[3];
            }
        } else {
            System.arraycopy(SUICUNE_BACK_BASE_PALS[0], 0, workPals[0], 0, 4);
            System.arraycopy(SUICUNE_BACK_BASE_PALS[1], 0, workPals[1], 0, 4);
            for (int i = 2; i < 8; i++) {
                boolean shown = (i - 2) < unownCount;
                if (shown) {
                    System.arraycopy(UNOWN_BACK_PAL1, 0, workPals[i], 0, 4);
                } else {
                    workPals[i][0] = BG_BURNT_ORANGE;
                    workPals[i][1] = BG_BURNT_ORANGE;
                    workPals[i][2] = BG_BURNT_ORANGE;
                    workPals[i][3] = BG_BURNT_ORANGE;
                }
            }
        }
        applyCodedLayer(layer);
    }

    private void renderCrystalWord(int sf) {
        // IntroScene27 (intro.asm lines 1105-1128 & 1390-1455):
        // Palettes 0..6 correspond to C, R, Y, S, T, A, L; each fades from pure white to dark over 16 frames!
        for (int i = 0; i < 8; i++) {
            int local = sf - i * 16;
            if (i >= 7 || local < 0) {
                workPals[i][0] = Color.WHITE;
                workPals[i][1] = Color.WHITE;
                workPals[i][2] = Color.WHITE;
                workPals[i][3] = Color.WHITE;
            } else {
                int step = Math.min(15, local);
                // FastFadePalettes: 31 -> 8; SlowFadePalettes: 31 -> 16 (darkened cleanly for contrast)
                int fastHue = Math.max(0, 31 - step * 2);
                int slowHue = Math.max(0, 31 - (step * 31) / 15);
                workPals[i][0] = Color.WHITE;
                workPals[i][1] = Color.WHITE;
                workPals[i][2] = rgb5(fastHue, fastHue, fastHue);
                workPals[i][3] = rgb5(slowHue, slowHue, slowHue);
            }
        }
        applyCodedLayer(layerCrystalWord);
    }

    private void applyCodedLayer(CodedLayer layer) {
        byte[] pi = layer.palIdx;
        byte[] sh = layer.shade;
        int n = LCD_W * LCD_H;
        for (int i = 0; i < n; i++) {
            dynPixels[i] = workPals[pi[i]][sh[i]];
        }
        dynBmp.setPixels(dynPixels, 0, LCD_W, 0, 0, LCD_W, LCD_H);
    }

    private void drawUnownPulse(Canvas c, int cx, int cy, int age) {
        // 4 quadrant rings expanding radially (SpriteAnimFunc_IntroUnown: radius += 3/frame, frames 0,1,2 over 3,3,7 ticks)
        if (age < 0 || age >= 13) return;
        int frame = age < 3 ? 0 : (age < 6 ? 1 : 2);
        int radius = age * 3;
        int[] angles = {8, 24, 40, 56}; // 45, 135, 225, 315 degrees in 64-unit circle
        int[] sx = {-1, 1, 1, -1};
        int[] sy = {-1, -1, 1, 1};
        srcR.set(frame * 32, 0, (frame + 1) * 32, 32);
        for (int i = 0; i < 4; i++) {
            double rad = angles[i] * Math.PI * 2.0 / 64.0;
            int ox = cx + (int) Math.round(radius * Math.cos(rad));
            int oy = cy + (int) Math.round(radius * Math.sin(rad));
            c.save();
            c.translate(ox, oy);
            c.scale(sx[i], sy[i]);
            dstR.set(-16, -16, 16, 16);
            c.drawBitmap(bmpPulse, srcR, dstR, bmpPaint);
            c.restore();
        }
    }

    private void drawPerspectiveForest(Canvas c, int treeScroll, int grassScroll) {
        int sw = bmpForest.getWidth();
        int ts = Math.floorMod(treeScroll, sw);
        int gs = Math.floorMod(grassScroll, sw);
        drawWrappedBand(c, bmpForest, ts, 0, 95);
        drawWrappedBand(c, bmpForest, gs, 95, LCD_H);
    }

    private void drawGrassRustleBand(Canvas c, int grassIdx, int scrollX) {
        int sw = bmpGrassRustle.getWidth();
        int sx = Math.floorMod(scrollX, sw);
        int yOff = grassIdx * 48;
        int firstW = Math.min(LCD_W, sw - sx);
        srcR.set(sx, yOff, sx + firstW, yOff + 48);
        dstR.set(0, 96, firstW, 144);
        c.drawBitmap(bmpGrassRustle, srcR, dstR, bmpPaint);
        if (firstW < LCD_W) {
            int rem = LCD_W - firstW;
            srcR.set(0, yOff, rem, yOff + 48);
            dstR.set(firstW, 96, LCD_W, 144);
            c.drawBitmap(bmpGrassRustle, srcR, dstR, bmpPaint);
        }
    }

    private void drawSuicuneRunFrame(Canvas c, int frameIdx, int x, int y) {
        srcR.set(frameIdx * 64, 0, (frameIdx + 1) * 64, 48);
        dstR.set(x, y, x + 64, y + 48);
        c.drawBitmap(bmpSuicuneRun, srcR, dstR, bmpPaint);
    }

    private static int pichuWooperHopOffset(int age) {
        // SpriteAnimFunc_IntroPichuWooper: var1 steps 0..20 by 2, yOff = -32 * sin(var1 * pi / 32)
        int v = Math.min(20, age * 2);
        return -(int) Math.round(28.0 * Math.sin(v * Math.PI / 32.0));
    }

    private void drawWrappedBand(Canvas c, Bitmap src, int scrollX, int y0, int y1) {
        int sw = src.getWidth();
        int sx = Math.floorMod(scrollX, sw);
        int firstW = Math.min(LCD_W, sw - sx);
        srcR.set(sx, y0, sx + firstW, y1);
        dstR.set(0, y0, firstW, y1);
        c.drawBitmap(src, srcR, dstR, bmpPaint);
        if (firstW < LCD_W) {
            int rem = LCD_W - firstW;
            srcR.set(0, y0, rem, y1);
            dstR.set(firstW, y0, LCD_W, y1);
            c.drawBitmap(src, srcR, dstR, bmpPaint);
        }
    }

    private static int rgb5(int r, int g, int b) {
        return Color.rgb((r * 255) / 31, (g * 255) / 31, (b * 255) / 31);
    }
}
