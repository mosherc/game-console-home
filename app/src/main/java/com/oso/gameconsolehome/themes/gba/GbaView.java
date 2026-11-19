package com.oso.gameconsolehome.themes.gba;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import androidx.core.graphics.PathParser;

import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Game Boy Advance startup screen: 1000 ms of blank white, a 300 ms fade-in of the magenta
 * "Nintendo" wordmark, then the seven "GAME BOY" letters flying in at 5-frame (83.4 ms) intervals
 * through the GBA rainbow palette, bouncing to a halt in royal blue, and swept by the diagonal
 * purple-magenta sheen and circular pink highlight in sync with the startup chime.
 *
 * Layout, colours, trajectories and shine timings measured frame-by-frame against a 60 fps GBA
 * capture (youtube.com/watch?v=g8Z3zrNQjkY). {@code assets/gba/fonts/game_boy_1989.ttf} is bundled
 * alongside these fitted BIOS letter paths for any custom Game Boy style logos in the future.
 */
final class GbaView extends View {
    interface Listener {
        void onPickTheme(String id);
    }

    interface IntroDoneListener {
        void onIntroDone(boolean skipped);
    }

    /** Set to a string (e.g. "GAME BOY") to render with game_boy_1989.ttf, or null for the BIOS paths. */
    private static final String LOGO_TEXT = "GAME BOY";

    /** Reference capture coordinate space (1076 x 720, 59.94 fps). */
    private static final float REF_W = 1076f, REF_H = 720f;
    private static final float FPS = 59.94f;

    /** Timeline milestones in milliseconds from intro start. */
    private static final long BLANK_WHITE_MS = 1000;
    private static final long NINTENDO_FADE_MS = 300;
    private static final long LETTERS_START_MS = 1384; // frame 29 in reference video (900 ms + 484 ms)
    private static final long INTRO_DONE_MS = 4700;
    private static final long MENU_FADE_MS = 300;

    private static final int GBA_BLUE = Color.rgb(0, 0, 241);
    private static final int NINTENDO_COLOR = Color.rgb(230, 0, 242);

    /** Fitted GAME BOY placement in 1076 x 720 space (x: 173..906, y: 221..357). */
    private static final float GB_SX = 734.0f / 848.05f;
    private static final float GB_SY = 137.0f / 152.14f;
    private static final float GB_TX = 173.0f - 80.45f * GB_SX;
    private static final float GB_TY = 221.0f - 0.40f * GB_SY;
    private static final float[] LETTER_X = {2.5f, 104.0f, 211.0f, 378.5f, 498.5f, 617.0f, 729.5f};

    /** Fitted Nintendo placement in 1076 x 720 space (x: 326..781, y: 500..568). */
    private static final float NIN_SX = 412.0f / (854.75f - 449.32f);
    private static final float NIN_SY = 69.0f / 60.83f;
    private static final float NIN_TX = 326.0f - 449.32f * NIN_SX;
    private static final float NIN_TY = 500.0f - 388.72f * NIN_SY;
    private static final float[] NIN_GLYPH_DX = {0.0f, -0.5f, -1.0f, -1.0f, 4.5f, 4.5f, -1.0f, 1.5f, 1.5f, -2.0f};

    /** Per-letter horizontal entry and overshoot amplitudes in 1076 x 720 pixels. */
    private static final float[] DX_INIT = {-165f, -145f, -55f, 45f, 145f, 155f, 185f};
    private static final float[] DX_OVER = {104f, 66f, 32f, -10f, -35f, -78f, -118f};

    /** Keyframe frame-age stops k (0..80 frames at 59.94 fps) for scale, vertical bounce, and X weights. */
    private static final float[] K_STOPS = {
            0, 2, 4, 5, 7, 10, 12, 15, 18, 20, 22, 25, 27, 30, 32, 35, 38, 41, 45, 48, 51, 55, 59, 62, 65, 69, 74, 77, 80
    };
    private static final float[] S_VALS = {
            3.10f, 2.90f, 2.73f, 2.65f, 2.46f, 2.21f, 2.00f, 1.82f, 1.67f, 1.60f,
            1.46f, 1.40f, 1.32f, 1.26f, 1.19f, 1.13f, 1.06f, 1.01f, 1.00f, 1.00f,
            1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1.00f
    };
    private static final float[] DY_VALS = {
            252f, 116f, 36f, 6.5f, -60.5f, -119.5f, -145.5f, -161f, -160f, -146.5f,
            -132.5f, -110.5f, -87.5f, -51.5f, -24.5f, -20.5f, -9.5f, -6.0f, 0f, -27f,
            -39f, -45f, -37f, -19f, 0f, -13f, 0f, -5f, 0f
    };
    private static final float[] W_INIT = {
            1.00f, 0.82f, 0.58f, 0.45f, 0.22f, 0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f
    };
    private static final float[] W_OVER = {
            0f, 0f, 0f, 0f, 0f, 0.28f, 0.50f, 0.76f, 0.94f, 1.00f,
            0.98f, 0.95f, 0.92f, 0.89f, 0.83f, 0.73f, 0.58f, 0.38f, 0.10f, 0f,
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f
    };

    /** 48-frame rainbow palette (k = 0..47) measured from the reference capture and white-normalized. */
    private static final int[] RAINBOW = {
            Color.rgb(250, 215, 253), Color.rgb(248, 176, 250), Color.rgb(246, 138, 249), Color.rgb(244,  99, 249),
            Color.rgb(241,  59, 246), Color.rgb(238,  22, 246), Color.rgb(234,   0, 245), Color.rgb(232,   0, 245),
            Color.rgb(233,   0, 213), Color.rgb(232,   0, 183), Color.rgb(232,   0, 151), Color.rgb(232,   0, 118),
            Color.rgb(230,   0,  86), Color.rgb(232,   0,  53), Color.rgb(229,   0,  20), Color.rgb(230,   0,   0),
            Color.rgb(233,   0,   1), Color.rgb(237,  40,   2), Color.rgb(237,  76,   2), Color.rgb(240, 116,   2),
            Color.rgb(245, 155,   4), Color.rgb(246, 196,   8), Color.rgb(249, 233,   8), Color.rgb(250, 255,   6),
            Color.rgb(250, 255,   6), Color.rgb(222, 255,   8), Color.rgb(191, 255,   6), Color.rgb(160, 255,   6),
            Color.rgb(129, 255,   5), Color.rgb( 98, 255,   6), Color.rgb( 71, 255,   5), Color.rgb( 39, 255,   5),
            Color.rgb( 17, 255,   4), Color.rgb( 17, 255,  28), Color.rgb( 16, 255,  59), Color.rgb( 16, 255,  90),
            Color.rgb( 17, 255, 125), Color.rgb( 17, 255, 155), Color.rgb( 18, 255, 188), Color.rgb( 17, 255, 217),
            Color.rgb( 18, 255, 249), Color.rgb( 16, 242, 249), Color.rgb( 14, 206, 248), Color.rgb( 12, 163, 248),
            Color.rgb(  9, 126, 246), Color.rgb(  7,  84, 246), Color.rgb(  5,  48, 244), GBA_BLUE
    };

    private static final String[] LETTER_PATHS = {
            // G
            "M112.8,135.3 L118.9,75.5 H62.6 L56.5,104.5 H82.5 L81.9,110.7"
                    + " C81.3,116.7,77.6,117.1,61.6,117.1 C45.5,117.1,31.6,104.8,31.6,82.0"
                    + " C31.6,59.2,60.6,32.6,89.6,32.6 C115.7,32.6,116.5,37.1,126.5,39.6"
                    + " L133.4,7.0 C73.1,-13.8,-1.4,30.2,-1.4,81.8 C-1.4,122.3,31.2,146.0,65.1,146.0"
                    + " C90.2,146.0,102.8,138.8,112.8,135.3 Z",
            // A
            "M121.7,118.5l-0.1,0.2L101.8,0.4H65L9.8,125L4.7,137l0.1,0l-4.4,9.8h31.3l20.1-43.6h34.5"
                    + "l7.7,43.6h32.6L121.7,118.5z M63.3,74.6l12.8-28.2l5.6,28.2H63.3z",
            // M
            "M164.1,1.1 L127.7,1.1 L93.6,81.1 L78.9,1.1 L49.1,1.1 L31.9,53.7 L31.9,53.7 L1.5,147.4"
                    + " L33.9,147.4 L60,65.7 L76.8,147.4 L97.1,147.4 L136.3,56.9 L140.3,147.4 L170.2,147.4 Z",
            // E
            "M107,0.8 L23.7,0.8 L0.3,147.1 L84.1,147.1 L89.5,116 L36.7,116 L40.9,89.9 L86.7,89.9"
                    + " L91.6,58.4 L45.4,58.4 L49.3,32.3 L102.1,32.3 Z",
            // B
            "M96.4,6.7c-5.8-3.7-11.7-5.6-17.3-5.6h-56L0,146.4h67.2c7.2,0,14.7-2.3,22.4-7"
                    + "s13.5-10.5,18.2-17.5c4.9-8.2,6.8-16.1,5.8-24.5c-0.9-9.1-5.8-17.7-14.5-25.9"
                    + "c17-17.5,21-34.1,12.1-49.9C107.8,15.8,102.9,10.6,96.4,6.7z M44.3,58.9L49,31.9h19.6"
                    + "c4.9,0,8.6,1.4,11.2,4.2c2.1,2.6,3,5.6,2.6,9.3c-0.5,3.7-2.3,6.8-5.1,9.3"
                    + "c-3.3,2.8-7.2,4.2-11.9,4.2H44.3l33.8,34.5c2.8,2.8,4.2,6.3,4,10.3"
                    + "c-0.2,4-2.1,7.2-5.6,10c-3.5,2.8-8.4,4.4-15.2,4.4l-26.4,0l4.7-29.4h25.2"
                    + "c5.6,0,10,1.6,13.3,4.7L44.3,58.9L44.3,58.9z",
            // O
            "M81.3,2c-17-4-32.7,0-47.8,11.7C18.3,24.8,8.5,40.9,3.3,61.2c-4.4,20.1-2.3,39,5.8,55.8"
                    + "c8.6,17.3,21,27.8,38,31.5c16.8,4,32.4,0,47.6-11.4C110,125.4,120,109.3,124.7,89"
                    + "c4.7-20.1,2.6-38.7-5.8-55.8S97.8,5.7,81.3,2L81.3,2z M78.7,31.1c8.2,3.3,13.3,10.7,16.1,21.7"
                    + "c2.8,11.2,2.1,22.9-1.9,35.2c-4,12.1-10.5,21.2-18.9,27.1c-8.6,6.3-16.8,7.5-24.5,4"
                    + "c-8.2-3.3-13.5-10.7-16.3-21.7c-3-11.4-1.9-23.1,2.1-35.2c4-11.9,10.5-21.2,18.9-27.5"
                    + "C62.4,28.8,70.8,27.4,78.7,31.1L78.7,31.1z",
            // Y
            "M118.5,0.6 L83.5,0.6 L53.6,48.5 L35,0.6 L0.4,0.6 L36.1,77.9 L25,146.9 L55.3,146.9 L64.4,86 Z"
    };

    private static final String[] NINTENDO_PATHS = {
            // N1
            "M 449.33391,388.73589 L 467.54235,388.73589 L 492.75402,429.51519 L 492.73943,388.73589"
                    + " L 510.81655,388.73589 L 510.81655,447.21297 L 492.76861,447.21297"
                    + " L 467.42562,406.43366 L 467.42562,447.21297 L 449.31932,447.21297 L 449.33391,388.73589",
            // T
            "M 609.10999,394.747 L 626.70564,394.747 L 626.70564,402.61106 L 636.21838,402.61106"
                    + " L 636.21838,408.40333 L 626.70564,408.40333 L 626.72023,447.21297 L 609.0954,447.21297"
                    + " L 609.10999,408.40333 L 599.55348,408.40333 L 599.55348,402.62565 L 609.12458,402.62565"
                    + " L 609.10999,394.747",
            // I stem
            "M 520.88371,408.33038 L 538.46477,408.33038 L 538.46477,447.21297 L 520.88371,447.21297"
                    + " L 520.88371,408.33038",
            // I dot
            "M 520.83994,388.7213 L 538.46477,388.7213 L 538.46477,400.67058 L 520.83994,400.67058"
                    + " L 520.83994,388.7213 z",
            // O1
            "M 836.1172,427.45798 C 836.1172,427.45798 836.10261,433.33779 836.10261,435.68679"
                    + " C 836.10261,441.88758 832.4405,444.44085 828.90969,444.44085"
                    + " C 825.39348,444.44085 821.71678,441.88758 821.71678,435.68679"
                    + " C 821.71678,433.33779 821.71678,427.31208 821.71678,427.31208"
                    + " C 821.71678,427.31208 821.73137,421.549 821.73137,419.19999"
                    + " C 821.73137,413.02839 825.40807,410.48971 828.90969,410.48971"
                    + " C 832.42591,410.48971 836.10261,413.02839 836.10261,419.19999"
                    + " C 836.10261,421.549 836.10261,425.91143 836.1172,427.47257 L 836.1172,427.45798 z"
                    + " M 829.0556,405.67498 C 814.85944,405.67498 803.34786,415.45034 803.34786,427.50175"
                    + " C 803.34786,439.56776 814.85944,449.34312 829.0556,449.34312"
                    + " C 843.25175,449.34312 854.74874,439.56776 854.74874,427.50175"
                    + " C 854.74874,415.45034 843.25175,405.67498 829.0556,405.67498",
            // D
            "M 780.26633,388.73589 L 797.62854,388.73589 L 797.62854,447.21297 L 780.23715,447.21297"
                    + " C 780.23715,447.21297 780.22256,445.31625 780.22256,444.96609"
                    + " C 773.49653,449.18263 765.90969,449.16804 759.98611,446.4251"
                    + " C 758.41038,445.68101 747.96388,440.67661 747.96388,427.137"
                    + " C 747.96388,416.88017 757.6517,405.66039 770.31589,406.78383"
                    + " C 774.48866,407.14858 777.46504,408.66595 780.26633,410.25627"
                    + " C 780.26633,401.25418 780.26633,388.73589 780.26633,388.73589 z"
                    + " M 780.39765,427.5747 C 780.39765,427.5747 780.39765,422.68702 780.39765,420.62982"
                    + " C 780.39765,414.60411 776.23947,413.07216 773.51112,413.07216"
                    + " C 770.70983,413.07216 766.61001,414.60411 766.61001,420.62982"
                    + " C 766.61001,422.61407 766.6246,427.54552 766.6246,427.54552"
                    + " C 766.6246,427.54552 766.61001,432.40402 766.61001,434.47582"
                    + " C 766.61001,440.47234 770.70983,442.04807 773.49653,442.04807"
                    + " C 776.23947,442.04807 780.39765,440.47234 780.39765,434.47582"
                    + " C 780.39765,431.96632 780.39765,427.5747 780.39765,427.5747",
            // N2
            "M 579.63801,406.5212 C 586.20355,406.34612 599.55348,410.6502 599.46594,426.04275"
                    + " C 599.43676,428.78568 599.45135,447.19838 599.45135,447.19838 L 581.97242,447.19838"
                    + " C 581.97242,447.19838 581.97242,424.10226 581.97242,421.66572"
                    + " C 581.97242,418.28082 578.73342,414.50198 573.94787,414.50198"
                    + " C 569.14773,414.50198 565.60234,418.28082 565.60234,421.66572"
                    + " C 565.60234,423.3144 565.61693,447.19838 565.61693,447.19838 L 548.15259,447.19838"
                    + " L 548.138,408.31579 L 565.61693,408.3012"
                    + " C 565.61693,408.3012 565.58775,411.43807 565.61693,412.40101"
                    + " C 568.97265,409.19119 573.83115,406.69629 579.63801,406.5212",
            // N3
            "M 722.54794,406.5212 C 729.12807,406.34612 742.46341,410.6502 742.36128,426.04275"
                    + " C 742.34669,428.78568 742.36128,447.19838 742.36128,447.19838 L 724.89694,447.19838"
                    + " C 724.89694,447.19838 724.89694,424.10226 724.89694,421.66572"
                    + " C 724.89694,418.28082 721.64335,414.50198 716.8578,414.50198"
                    + " C 712.07225,414.50198 708.51227,418.28082 708.51227,421.66572"
                    + " C 708.51227,423.3144 708.52686,447.19838 708.52686,447.19838 L 691.06252,447.19838"
                    + " L 691.07711,408.31579 L 708.52686,408.3012"
                    + " C 708.52686,408.3012 708.51227,411.43807 708.52686,412.40101"
                    + " C 711.89717,409.19119 716.74108,406.69629 722.54794,406.5212",
            // E
            "M 652.60305,421.88457 C 652.57387,418.47049 652.64682,416.19443 653.77025,414.25395"
                    + " C 655.14172,411.86118 657.66581,410.70856 659.95645,410.70856 L 659.94186,410.70856"
                    + " C 662.2471,410.70856 664.77118,411.86118 666.14265,414.25395"
                    + " C 667.2515,416.19443 667.30986,418.47049 667.28068,421.88457 L 652.60305,421.88457 z"
                    + " M 667.22232,433.615 C 667.22232,433.615 667.23691,433.77549 667.23691,435.96401"
                    + " C 667.23691,443.08397 662.55349,444.6597 659.95645,444.6597"
                    + " C 657.35942,444.6597 652.60305,443.08397 652.60305,435.96401"
                    + " C 652.60305,433.83385 652.61764,427.93946 652.61764,427.93946"
                    + " C 652.61764,427.93946 685.73714,427.95405 685.73714,427.93946"
                    + " C 685.73714,415.87345 674.09425,405.87924 659.79596,405.87924"
                    + " C 645.49767,405.87924 633.89855,415.6546 633.89855,427.72061"
                    + " C 633.89855,439.77202 645.49767,449.54738 659.79596,449.54738"
                    + " C 671.6577,449.54738 681.6811,442.77758 684.74502,433.60041 L 667.22232,433.615",
            // copyright (R)
            "M 857.49168,393.08373 C 860.33675,393.08373 861.75199,394.04668 861.75199,395.95798"
                    + " C 861.75199,397.27109 860.93494,398.26321 859.56347,398.59879 L 861.79576,403.06335"
                    + " L 859.09659,403.06335 L 857.19988,398.97813 L 856.00349,398.97813 L 856.00349,403.06335"
                    + " L 853.58154,403.06335 L 853.58154,393.08373 L 857.49168,393.08373 z"
                    + " M 857.27283,389.18818 C 852.29761,389.18818 848.27074,393.22963 848.27074,398.19026"
                    + " C 848.27074,403.16548 852.29761,407.19235 857.27283,407.19235"
                    + " C 862.24805,407.19235 866.27492,403.16548 866.27492,398.19026"
                    + " C 866.27492,393.22963 862.24805,389.18818 857.27283,389.18818 z"
                    + " M 864.55328,398.19026 C 864.55328,402.21713 861.2851,405.47072 857.27283,405.47072"
                    + " C 853.24596,405.47072 849.99237,402.21713 849.99237,398.19026"
                    + " C 849.99237,394.17799 853.24596,390.90981 857.27283,390.90981"
                    + " C 861.2851,390.90981 864.55328,394.17799 864.55328,398.19026 z"
                    + " M 856.00349,397.51912 L 857.19988,397.51912"
                    + " C 858.58594,397.51912 859.24249,397.09601 859.24249,396.10388"
                    + " C 859.24249,395.06798 858.52758,394.61569 857.06857,394.61569 L 856.00349,394.61569"
                    + " L 856.00349,397.51912"
    };

    private final Listener listener;
    private final GbaShell gbaShell = new GbaShell();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    /**
     * The intro is drawn at the GBA's own 240 x 160, without anti-aliasing, then blown up with no filtering,
     * so it shows the hard-edged pixels of the real screen.
     */
    private static final int LCD_W = 240, LCD_H = 160;
    private final Bitmap lcd = Bitmap.createBitmap(LCD_W, LCD_H, Bitmap.Config.ARGB_8888);
    private final Canvas lcdCanvas = new Canvas(lcd);
    /** No filtering (on by default since Android 9), so each GBA pixel stays a hard square. */
    private final Paint pixels = new Paint();
    {
        pixels.setFilterBitmap(false);
        pixels.setDither(false);
    }
    private final RectF lcdRect = new RectF();
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF pill = new RectF();
    private final Path[] letters;
    private final float[] letterCx;
    private final float[] letterCy;
    private final float[] dxInit;
    private final float[] dxOver;
    private final Path nintendoPath = new Path();
    private final Path gameboyPath = new Path();
    private final Path tempPath = new Path();
    private final Matrix mat = new Matrix();
    private List<String[]> themes = Collections.emptyList();
    private int focus;
    final Tween curtain = new Tween();
    private long startMs;
    private IntroDoneListener introDoneListener;
    private boolean introDoneFired;

    GbaView(Context c, Listener l) {
        super(c);
        listener = l;
        fill.setStyle(Paint.Style.FILL);
        text.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        if (LOGO_TEXT != null) {
            List<Path> built = buildFontLetters(c, LOGO_TEXT);
            int n = built.size();
            letters = built.toArray(new Path[0]);
            letterCx = new float[n];
            letterCy = new float[n];
            dxInit = new float[n];
            dxOver = new float[n];
            RectF bounds = new RectF();
            float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                letters[i].computeBounds(bounds, true);
                letterCx[i] = bounds.centerX();
                letterCy[i] = bounds.centerY();
                minX = Math.min(minX, bounds.left);
                maxX = Math.max(maxX, bounds.right);
            }
            float midX = (minX + maxX) * 0.5f;
            float halfSpan = Math.max(1f, (maxX - minX) * 0.5f);
            for (int i = 0; i < n; i++) {
                float u = (letterCx[i] - midX) / halfSpan;
                dxInit[i] = u * 175f;
                dxOver[i] = -u * 110f;
            }
        } else {
            int n = LETTER_PATHS.length;
            letters = new Path[n];
            letterCx = new float[n];
            letterCy = new float[n];
            dxInit = DX_INIT;
            dxOver = DX_OVER;
            RectF bounds = new RectF();
            for (int i = 0; i < n; i++) {
                Path p = PathParser.createPathFromPathData(LETTER_PATHS[i]);
                p.setFillType(Path.FillType.WINDING);
                mat.reset();
                mat.postTranslate(80f + LETTER_X[i], 0f);
                mat.postScale(GB_SX, GB_SY);
                mat.postTranslate(GB_TX, GB_TY);
                p.transform(mat);
                p.computeBounds(bounds, true);
                letterCx[i] = bounds.centerX();
                letterCy[i] = bounds.centerY();
                letters[i] = p;
            }
        }

        nintendoPath.setFillType(Path.FillType.WINDING);
        for (int i = 0; i < NINTENDO_PATHS.length; i++) {
            Path p = PathParser.createPathFromPathData(NINTENDO_PATHS[i]);
            p.setFillType(Path.FillType.WINDING);
            mat.reset();
            if (i == 9) {
                // Scale the (R) symbol by 1.95x around its center and place it to match the GBA BIOS
                mat.postTranslate(-857.27283f, -398.19026f);
                mat.postScale(1.95f, 1.95f);
                mat.postTranslate(880.5f + NIN_GLYPH_DX[i], 404.5f);
            } else {
                mat.postTranslate(NIN_GLYPH_DX[i], 0f);
            }
            mat.postScale(NIN_SX, NIN_SY);
            mat.postTranslate(NIN_TX, NIN_TY);
            p.transform(mat);
            nintendoPath.addPath(p);
        }

        curtain.set(0);
        startMs = SystemClock.uptimeMillis();
        setFocusable(true);
    }

    void setThemes(List<String[]> list, String currentId) {
        themes = list != null ? list : Collections.emptyList();
        focus = 0;
        for (int i = 0; i < themes.size(); i++) {
            if (themes.get(i)[0].equals(currentId)) {
                focus = i;
                break;
            }
        }
        invalidate();
    }

    void setOnIntroDone(IntroDoneListener r) {
        introDoneListener = r;
    }

    void playIntro() {
        introDoneFired = false;
        startMs = SystemClock.uptimeMillis();
        invalidate();
    }

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
        int k = e.getKeyCode();
        if (introDoneListener != null) {
            if (!introDoneFired && e.getRepeatCount() == 0
                    && (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                    || k == KeyEvent.KEYCODE_BUTTON_A || k == KeyEvent.KEYCODE_SPACE
                    || k == KeyEvent.KEYCODE_BUTTON_START || k == KeyEvent.KEYCODE_MENU
                    || k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE)) {
                introDoneFired = true;
                post(() -> introDoneListener.onIntroDone(true));
                return true;
            }
            return true;
        }
        if (themes.isEmpty()) return false;
        if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_UP) {
            focus = (focus - 1 + themes.size()) % themes.size();
            invalidate();
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_DPAD_DOWN) {
            focus = (focus + 1) % themes.size();
            invalidate();
            return true;
        }
        if ((k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_BUTTON_A)
                && e.getRepeatCount() == 0) {
            listener.onPickTheme(themes.get(focus)[0]);
            return true;
        }
        return false;
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        c.drawColor(Color.WHITE);

        long now = SystemClock.uptimeMillis();
        long elapsed = Math.max(0L, now - startMs);
        boolean animating = elapsed < INTRO_DONE_MS + MENU_FADE_MS;

        float scale = Math.min(w / REF_W, h / REF_H);
        float ox = (w - REF_W * scale) * 0.5f;
        float oy = (h - REF_H * scale) * 0.5f;

        Canvas c0 = c;
        c = lcdCanvas;
        c.drawColor(Color.WHITE);
        c.save();
        c.scale(LCD_W / REF_W, LCD_H / REF_H);
        fill.setAntiAlias(false);

        // Equivalent frame index in the 59.94 fps reference capture once letters begin at 1384 ms
        float fVid = 29.0f + (elapsed - LETTERS_START_MS) * (FPS / 1000.0f);

        // 1. Nintendo logo: blank white for 1000 ms, then 300 ms fade-in, with shine sweep at fVid 158..195
        if (elapsed >= BLANK_WHITE_MS) {
            float ninAlpha = Math.min(1f, (elapsed - BLANK_WHITE_MS) / (float) NINTENDO_FADE_MS);
            if (elapsed >= LETTERS_START_MS && fVid >= 158f && fVid <= 195f) {
                float xNin = 315f + (fVid - 162f) * 15.83f;
                int peak = Color.rgb(246, 187, 250);
                LinearGradient grad = new LinearGradient(
                        xNin - 52f, 534f - 52f * 0.15f,
                        xNin + 52f, 534f + 52f * 0.15f,
                        new int[] {NINTENDO_COLOR, peak, peak, NINTENDO_COLOR},
                        new float[] {0f, (52f - 34f) / 104f, (52f + 34f) / 104f, 1f},
                        Shader.TileMode.CLAMP);
                fill.setShader(grad);
                c.drawPath(nintendoPath, fill);
                fill.setShader(null);
            } else {
                int r = Math.round(255f + (Color.red(NINTENDO_COLOR) - 255f) * ninAlpha);
                int g = Math.round(255f + (Color.green(NINTENDO_COLOR) - 255f) * ninAlpha);
                int b = Math.round(255f + (Color.blue(NINTENDO_COLOR) - 255f) * ninAlpha);
                fill.setColor(Color.rgb(r, g, b));
                c.drawPath(nintendoPath, fill);
            }
        }

        // 2. GAME BOY letters: fly in starting at 1384 ms (staggered by 5 frames = 83.4 ms per letter)
        if (elapsed >= LETTERS_START_MS) {
            if (fVid < 118f) {
                for (int i = 0; i < letters.length; i++) {
                    float k = fVid - (29f + 5f * i);
                    if (k < 0f) continue;
                    float kc = Math.min(80f, k);
                    float s = interp(kc, K_STOPS, S_VALS);
                    float dy = interp(kc, K_STOPS, DY_VALS);
                    float wi = interp(kc, K_STOPS, W_INIT);
                    float wo = interp(kc, K_STOPS, W_OVER);
                    float dx = dxInit[i] * wi + dxOver[i] * wo;

                    fill.setColor(sampleRainbow(k));
                    buildLetterPath(i, s, dx, dy, tempPath);
                    c.drawPath(tempPath, fill);
                }
            } else {
                // Combined final bounce + diagonal purple/magenta shine + circular highlight sweep
                gameboyPath.reset();
                gameboyPath.setFillType(Path.FillType.WINDING);
                for (int i = 0; i < letters.length; i++) {
                    float kc = Math.min(80f, fVid - (29f + 5f * i));
                    float dy = interp(kc, K_STOPS, DY_VALS);
                    buildLetterPath(i, 1f, 0f, dy, tempPath);
                    gameboyPath.addPath(tempPath);
                }

                if (fVid <= 216f) {
                    float xCrest = 180f + (fVid - 132f) * 13.7f;
                    int crestColor = Color.rgb(232, 0, 245);
                    // Gradient vector normal to the forward-slanted wave (u = (x - xCrest) + 0.20 * (y - 289))
                    float nx = 1f / 1.04f, ny = 0.20f / 1.04f;
                    LinearGradient sheen = new LinearGradient(
                            xCrest - 500f * nx, 289f - 500f * ny,
                            xCrest + 460f * nx, 289f + 460f * ny,
                            new int[] {GBA_BLUE, crestColor, GBA_BLUE},
                            new float[] {0f, 500f / 960f, 1f},
                            Shader.TileMode.CLAMP);
                    fill.setShader(sheen);
                    c.drawPath(gameboyPath, fill);
                    fill.setShader(null);

                    if (fVid >= 130f && fVid <= 185f) {
                        c.save();
                        c.clipPath(gameboyPath);
                        fill.setColor(Color.rgb(234, 95, 244));
                        c.drawCircle(xCrest, 264f, 56f, fill);
                        fill.setColor(Color.rgb(240, 152, 246));
                        c.drawCircle(xCrest, 264f, 47f, fill);
                        c.restore();
                    }
                } else {
                    fill.setColor(GBA_BLUE);
                    c.drawPath(gameboyPath, fill);
                }
            }
        }

        c.restore();
        fill.setAntiAlias(true);
        c = c0;
        if (introDoneListener != null) {
            gbaShell.draw(c, w, h, lcd, 0.20f);
        } else {
            lcdRect.set(ox, oy, ox + REF_W * scale, oy + REF_H * scale);
            c.drawBitmap(lcd, null, lcdRect, pixels);
        }

        // 3. Hand off to Pokemon Emerald opening movie once BIOS boot completes
        if (introDoneListener != null) {
            if (elapsed >= INTRO_DONE_MS && !introDoneFired) {
                introDoneFired = true;
                post(() -> introDoneListener.onIntroDone(false));
            }
        } else if (!themes.isEmpty() && elapsed > INTRO_DONE_MS) {
            long menuElapsed = elapsed - INTRO_DONE_MS;
            float menuAlpha = Math.min(1f, (float) menuElapsed / MENU_FADE_MS);
            drawThemeBar(c, w, h, menuAlpha);
        }

        boolean curtainMoving = curtain.step(now);
        float cur = curtain.value;
        if (cur > 0.001f) {
            fill.setColor(Color.argb(Math.round(cur * 255f), 0, 0, 0));
            c.drawRect(0, 0, w, h, fill);
        }

        if (animating || curtainMoving) postInvalidateOnAnimation();
    }

    private void buildLetterPath(int i, float s, float dxVid, float dyVid, Path out) {
        float lcx = letterCx[i], lcy = letterCy[i];
        mat.reset();
        mat.postTranslate(-lcx, -lcy);
        mat.postScale(s, s);
        mat.postTranslate(lcx + dxVid, lcy + dyVid);
        letters[i].transform(mat, out);
        out.setFillType(Path.FillType.WINDING);
    }

    private List<Path> buildFontLetters(Context c, String word) {
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTypeface(Typeface.createFromAsset(c.getAssets(), "gba/fonts/game_boy_1989.ttf"));
        tp.setTextSize(180f);

        // Measure reference cap height using "B" so any word aligns to y = 221..357 in 1076 x 720 space
        Path refCap = new Path();
        tp.getTextPath("B", 0, 1, 0f, 0f, refCap);
        RectF refBounds = new RectF();
        refCap.computeBounds(refBounds, true);
        float sy = 136f / Math.max(1f, refBounds.height());
        float sx = sy * 0.94f;

        float[] widths = new float[word.length()];
        tp.getTextWidths(word, widths);

        List<Path> out = new ArrayList<>();
        float advance = 0f;
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            if (ch != ' ') {
                Path p = new Path();
                tp.getTextPath(word, i, i + 1, advance, 0f, p);
                p.setFillType(Path.FillType.WINDING);
                RectF b = new RectF();
                p.computeBounds(b, true);
                minX = Math.min(minX, b.left);
                maxX = Math.max(maxX, b.right);
                out.add(p);
                // Slightly tighten inter-letter spacing to match the GBA BIOS wordmark
                advance += widths[i] * 0.88f;
            } else {
                advance += widths[i] * 0.72f;
            }
        }

        float midX = (minX + maxX) * 0.5f;
        float targetMidX = 539.5f;
        float targetTopY = 221f;
        mat.reset();
        mat.postTranslate(-midX, -refBounds.top);
        mat.postScale(sx, sy);
        mat.postTranslate(targetMidX, targetTopY);
        for (Path p : out) p.transform(mat);
        return out;
    }

    private static float interp(float x, float[] xs, float[] ys) {
        if (x <= xs[0]) return ys[0];
        int n = xs.length;
        if (x >= xs[n - 1]) return ys[n - 1];
        for (int i = 0; i < n - 1; i++) {
            if (x <= xs[i + 1]) {
                float u = (x - xs[i]) / (xs[i + 1] - xs[i]);
                return ys[i] + (ys[i + 1] - ys[i]) * u;
            }
        }
        return ys[n - 1];
    }

    private static int sampleRainbow(float k) {
        if (k <= 0f) return RAINBOW[0];
        int last = RAINBOW.length - 1;
        if (k >= last) return RAINBOW[last];
        int idx = (int) k;
        float u = k - idx;
        int c0 = RAINBOW[idx], c1 = RAINBOW[idx + 1];
        int r = Math.round(Color.red(c0) + (Color.red(c1) - Color.red(c0)) * u);
        int g = Math.round(Color.green(c0) + (Color.green(c1) - Color.green(c0)) * u);
        int b = Math.round(Color.blue(c0) + (Color.blue(c1) - Color.blue(c0)) * u);
        return Color.rgb(r, g, b);
    }

    private void drawThemeBar(Canvas c, int w, int h, float alpha) {
        float unit = h / 720f;
        text.setTextSize(16f * unit);
        float padX = 16f * unit, padY = 8f * unit, gap = 12f * unit;
        float totalW = -gap;
        float[] widths = new float[themes.size()];
        for (int i = 0; i < themes.size(); i++) {
            widths[i] = text.measureText(themes.get(i)[1]) + 2f * padX;
            totalW += widths[i] + gap;
        }
        float pillH = 20f * unit + 2f * padY;
        float top = h - pillH - 28f * unit;
        float x = (w - totalW) * 0.5f;
        Paint.FontMetrics fm = text.getFontMetrics();
        float textY = top + (pillH - fm.ascent - fm.descent) * 0.5f;

        for (int i = 0; i < themes.size(); i++) {
            boolean sel = i == focus;
            pill.set(x, top, x + widths[i], top + pillH);
            if (sel) {
                fill.setColor(withAlpha(GBA_BLUE, alpha));
                c.drawRoundRect(pill, pillH * 0.5f, pillH * 0.5f, fill);
                text.setColor(withAlpha(Color.WHITE, alpha));
            } else {
                fill.setColor(withAlpha(0xFFEEF1FF, alpha));
                c.drawRoundRect(pill, pillH * 0.5f, pillH * 0.5f, fill);
                text.setColor(withAlpha(0xFF5A67A8, alpha));
            }
            c.drawText(themes.get(i)[1], x + padX, textY, text);
            x += widths[i] + gap;
        }
    }

    private static int withAlpha(int color, float a) {
        int alpha = Math.round(Color.alpha(color) * a);
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
