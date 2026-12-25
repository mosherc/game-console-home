package com.oso.gameconsolehome.themes.ps5;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.SstType;

import java.io.IOException;
import java.io.InputStream;
import java.util.Random;

/**
 * The PS5 switching on, measured frame by frame from Sony's UI demo (1080p60): the white PS logo on black; the
 * photosensitivity warning over two huge out-of-focus navy discs that drift and brighten; the camera pulling
 * focus through pale bokeh until fine dust and gold motes come sharp; then the light-shaft room, the dust
 * floating in its beams, before home fades in. Drawn in the 1920 x 1080 layout.
 */
final class Boot {
    static final float W = 1920, H = 1080;
    /** Its moments, in seconds. */
    static final float LOGO_OUT = 3.65f, BLACK = 3.9f, WARN_IN = 4.0f, WARN_FULL = 4.3f, WARN_OUT = 6.3f, WARN_GONE = 6.6f,
            BOKEH = 7.55f, DUST = 7.95f, NAVY_FADE = 8.15f, NAVY_GONE = 8.5f, ROOM_FROM = 8.35f, ROOM_SPAN = 1.7f;
    /** Home starts fading in over the room at HOME_FROM and has the screen at LENGTH. */
    static final float HOME_FROM = 10.1f, LENGTH = 10.4f;
    private static final float LOGO_IN_S = 0.35f;
    /** Where the logo's mask sits (its traced frame's own position). */
    private static final float LOGO_X = 849, LOGO_Y = 450;
    private static final String[] WARNING = {
            "PHOTOSENSITIVE EPILEPSY: IF YOU HAVE A HISTORY OF EPILEPSY OR SEIZURES, CONSULT A DOCTOR BEFORE USE.",
            "CERTAIN PATTERNS MAY TRIGGER SEIZURES WITH NO PRIOR HISTORY. BEFORE USING THIS PRODUCT, CAREFULLY READ",
            "THE INSTRUCTION MANUAL."};
    private static final float WARN_X = 309, WARN_BASELINE = 514, WARN_LEADING = 34;

    /**
     * The three navy discs, fitted to the frames: time, then for each disc centre x, y, radius and brightness (in
     * the picture's 0 to 255 levels, of 0.4 green + 0.6 blue). Past 7.5 s the pale bokeh hides them, so the last
     * row carries their drift on.
     */
    private static final float[][] NAVY = {
            {3.95f, 1040, 809, 726, 0, 1290, 417, 572, 0, 1203, 1041, 576, 0},
            {4.15f, 1040, 809, 726, 0, 1290, 417, 572, 2, 1203, 1041, 576, 1},
            {4.30f, 1049, 824, 746, 2, 1317, 396, 621, 3, 1199, 1167, 650, 1},
            {4.60f, 1045, 816, 762, 5, 1332, 348, 634, 7, 1204, 1110, 631, 3},
            {5.00f, 1057, 794, 788, 7, 1333, 337, 649, 9, 1187, 1107, 654, 5},
            {5.50f, 1043, 794, 803, 9, 1313, 367, 668, 10, 1190, 1084, 674, 4},
            {6.00f, 1039, 772, 825, 11, 1293, 381, 684, 11, 1180, 1085, 692, 4},
            {6.50f, 1032, 730, 852, 13, 1273, 371, 708, 12, 1162, 1066, 707, 5},
            {7.00f, 1018, 695, 873, 15, 1234, 391, 736, 13, 1150, 1014, 728, 5},
            {7.30f, 1009, 672, 887, 17, 1215, 393, 752, 13, 1140, 983, 737, 5},
            {7.50f, 1000, 662, 895, 18, 1198, 407, 765, 13, 1133, 955, 744, 5},
            {8.45f, 975, 610, 925, 18, 1150, 420, 810, 13, 1125, 930, 760, 5}};
    /** Each disc's soft edge, half its width: the lens draws the first sharpest. */
    private static final float[] NAVY_EDGE = {15, 35, 25};

    /**
     * The pale bokeh as focus pulls, each disc dust out of focus: x, y, radius at 7.85 s, then at 8.15 s, then when
     * it has shrunk to a point.
     */
    private static final float[][] BOKEH_DISCS = {
            {760, 250, 280, 780, 210, 190, 8.35f}, {650, 160, 200, 610, 190, 90, 8.30f},
            {1120, 300, 230, 1120, 270, 90, 8.25f}, {1060, 640, 180, 1150, 680, 76, 8.30f},
            {880, 800, 270, 1030, 980, 140, 8.32f}, {1320, 900, 230, 1400, 1040, 130, 8.20f},
            {1650, 540, 250, 1760, 560, 180, 8.05f}};
    /** The discs are at their 7.85 s size then; brightest at 7.95 s; at their 8.15 s size then. */
    private static final float BOKEH_FULL = 7.85f, BOKEH_PEAK = 7.95f, BOKEH_SET = 8.15f;
    /** The dust comes into focus over this span. */
    private static final float FOCUSED = 8.05f;
    /** What one bokeh disc adds at its brightest: warm grey, measured over the navy. */
    private static final int BOKEH_TINT = Color.rgb(255, 228, 180);
    private static final float BOKEH_ALPHA = 0.085f;
    /** The navy's dust leaves as the room arrives with its own; its blurred motes go first. */
    private static final float NAVY_DUST_OUT = 8.5f, NAVY_DUST_GONE = 9.1f, BLUR_OUT = 8.35f, BLUR_GONE = 8.6f;

    private final Bitmap logo, room, disc;
    /** The room's light, 0 to 1, on a 48 x 27 grid: the dust shows most in the beams. */
    private final float[] light = new float[48 * 27];
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG),
            add = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), text;
    private final ColorFilter bokehTint = new LightingColorFilter(BOKEH_TINT, 0);
    private final Matrix matrix = new Matrix();
    private final RectF dst = new RectF();
    private final Rect roomSrc;
    private final Dust navyDust, blurDust, roomDust;
    private final Dust.Light roomLight = this::lightAt;

    Boot(AssetManager assets, SstType type) {
        logo = bitmap(assets, "ps5/boot/logo.png");
        room = bitmap(assets, "ps5/boot/room.png");
        roomSrc = new Rect(0, 0, room.getWidth(), room.getHeight());
        Bitmap soft = Dust.soft(64);
        disc = Dust.disc(256, 0.18f);
        add.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        text = Lettering.style(type.light, 24, Color.WHITE);
        measureLight();
        // As measured at 8.15 s: fine dim white dust heaviest on the left, out-of-focus mauve motes and a few
        // bright peach ones in a column on the right
        float[] leftHeavy = {163, 248, 157, 106, 79, 31};
        Dust.Place column = (r, out) -> {
            out[0] = clamp(0.69f + (float) r.nextGaussian() * 0.11f, 0.45f, 0.99f);
            out[1] = r.nextFloat();
        };
        navyDust = new Dust(5)
                .add(620, (r, out) -> {
                    out[0] = weighted(r, leftHeavy);
                    out[1] = r.nextFloat();
                }, soft, Color.rgb(235, 240, 245), 3.5f, 6, 0.25f, 0.6f, 90, 0.1f)
                .add(14, column, soft, Color.rgb(255, 190, 125), 18, 26, 0.8f, 1, 60, 0);
        blurDust = new Dust(7)
                .add(90, column, soft, Color.rgb(255, 125, 155), 18, 28, 0.15f, 0.3f, 60, 0)
                .add(40, column, soft, Color.rgb(255, 150, 115), 18, 28, 0.15f, 0.3f, 60, 0);
        // The room's: thinner, lit by the beams, its gold gathered left of centre
        roomDust = new Dust(9)
                .add(350, (r, out) -> {
                    out[0] = r.nextFloat();
                    out[1] = r.nextFloat();
                }, soft, Color.rgb(240, 235, 230), 3.5f, 5, 0.12f, 0.3f, 60, 0.15f)
                // a knot of gold that spreads out through the main beam
                .add(32, (r, out) -> {
                    boolean knot = r.nextFloat() < 0.6f;
                    out[0] = knot ? clamp(0.37f + (float) r.nextGaussian() * 0.045f, 0, 1) : 0.08f + r.nextFloat() * 0.6f;
                    out[1] = knot ? clamp(0.47f + (float) r.nextGaussian() * 0.075f, 0, 1) : r.nextFloat();
                }, soft, Color.rgb(255, 225, 175), 7, 12, 0.6f, 0.9f, 120, 0);
    }

    /** Draws the boot at t seconds, over black. */
    void draw(Canvas c, float t) {
        c.drawColor(Color.BLACK);
        if (t < BLACK) {
            float a = t < LOGO_IN_S ? t / LOGO_IN_S : t < LOGO_OUT ? 1 : 1 - (t - LOGO_OUT) / (BLACK - LOGO_OUT);
            paint.setAlpha(Math.round(255 * clamp(a, 0, 1)));
            c.drawBitmap(logo, LOGO_X, LOGO_Y, paint);
            paint.setAlpha(255);
            return;
        }
        float roomA = roomAlpha(t);
        if (roomA > 0) {
            paint.setAlpha(Math.round(255 * roomA));
            dst.set(0, 0, W, H);
            c.drawBitmap(room, roomSrc, dst, paint);
            paint.setAlpha(255);
        }
        if (t < NAVY_GONE) navy(c, t);
        if (t > BOKEH && t < NAVY_GONE) bokeh(c, t);
        if (t > DUST) {
            float s = t - DUST;
            // out of focus at first, then sharp: each speck grows by its blur and spreads its light thinner
            float focus = clamp((t - DUST) / (FOCUSED - DUST), 0, 1);
            float out = 1 - clamp((t - NAVY_DUST_OUT) / (NAVY_DUST_GONE - NAVY_DUST_OUT), 0, 1);
            float blur = 1 + (1 - focus) * 4;
            if (t < NAVY_DUST_GONE) navyDust.draw(c, s, blur, focus * out, null, 0);
            if (t < BLUR_GONE) blurDust.draw(c, s, blur, focus * (1 - clamp((t - BLUR_OUT) / (BLUR_GONE - BLUR_OUT), 0, 1)), null, 0);
            if (roomA > 0) roomDust.draw(c, s, 1, roomA, roomLight, 1);
        }
        if (t > WARN_IN && t < WARN_GONE) {
            float a = t < WARN_FULL ? (t - WARN_IN) / (WARN_FULL - WARN_IN) : t > WARN_OUT ? 1 - (t - WARN_OUT) / (WARN_GONE - WARN_OUT) : 1;
            for (int i = 0; i < WARNING.length; i++) Lettering.text(c, WARNING[i], WARN_X, WARN_BASELINE + i * WARN_LEADING, text, a);
        }
    }

    /** The room's opacity: up from 8.35 s, easing out, full by about 10 s. */
    static float roomAlpha(float t) {
        float x = clamp((t - ROOM_FROM) / ROOM_SPAN, 0, 1);
        return 1 - (1 - x) * (1 - x);
    }

    private void navy(Canvas c, float t) {
        int k = 0;
        while (k < NAVY.length - 2 && NAVY[k + 1][0] < t) k++;
        float[] a = NAVY[k], b = NAVY[k + 1];
        float f = clamp((t - a[0]) / (b[0] - a[0]), 0, 1);
        float fade = t < NAVY_FADE ? 1 : 1 - (t - NAVY_FADE) / (NAVY_GONE - NAVY_FADE);
        for (int d = 0; d < NAVY_EDGE.length; d++) {
            int o = 1 + d * 4;
            float x = lerp(a[o], b[o], f), y = lerp(a[o + 1], b[o + 1], f), r = lerp(a[o + 2], b[o + 2], f);
            float v = lerp(a[o + 3], b[o + 3], f) * fade;
            if (v <= 0) continue;
            float outer = r + NAVY_EDGE[d];
            matrix.setScale(outer, outer);
            matrix.postTranslate(x, y);
            RadialGradient g = gradient(d, r);
            g.setLocalMatrix(matrix);
            add.setShader(g);
            add.setColorFilter(navyTint(v));
            c.drawCircle(x, y, outer, add);
            add.setShader(null);
        }
        add.setColorFilter(null);
    }

    /** By blue level: the white gradient tinted to the discs' navy (a shader ignores the paint's own colour). */
    private final ColorFilter[] navyTints = new ColorFilter[256];

    /** A level v of 0.4 G + 0.6 B is green 0.71 v, blue 1.19 v: the discs' measured hue. */
    private ColorFilter navyTint(float v) {
        int blue = Math.round(clamp(v * 1.19f, 0, 255));
        if (navyTints[blue] == null) navyTints[blue] = new LightingColorFilter(Color.rgb(0, Math.round(blue * 0.71f / 1.19f), blue), 0);
        return navyTints[blue];
    }

    private final RadialGradient[] gradients = new RadialGradient[NAVY_EDGE.length];
    private final float[] gradientRatios = new float[NAVY_EDGE.length];

    /**
     * Disc d's gradient for its radius, as a unit circle: flat to (r - edge), soft to (r + edge). Made again only
     * when the ratio moves by a step, as the discs grow slowly.
     */
    private RadialGradient gradient(int d, float r) {
        float edge = NAVY_EDGE[d], ratio = Math.round((r - edge) / (r + edge) * 400) / 400f;
        if (gradients[d] == null || ratio != gradientRatios[d]) {
            gradientRatios[d] = ratio;
            gradients[d] = new RadialGradient(0, 0, 1, new int[] {Color.WHITE, Color.WHITE, Color.TRANSPARENT}, new float[] {0, ratio, 1}, Shader.TileMode.CLAMP);
        }
        return gradients[d];
    }

    /**
     * The nearest dust out of focus, as big pale discs: they swell in, then shrink to points as focus pulls,
     * fading as they go.
     */
    private void bokeh(Canvas c, float t) {
        float swell = clamp((t - BOKEH) / (BOKEH_PEAK - BOKEH), 0, 1);
        float f = clamp((t - BOKEH_FULL) / (BOKEH_SET - BOKEH_FULL), -1, 2);
        add.setColorFilter(bokehTint);
        for (float[] d : BOKEH_DISCS) {
            float end = d[6];
            if (t >= end) continue;
            float r = t < BOKEH_FULL ? d[2] * (1 + 1.6f * (BOKEH_FULL - t))
                    : t < BOKEH_SET ? lerp(d[2], d[5], f) : lerp(d[5], 8, (t - BOKEH_SET) / Math.max(0.01f, end - BOKEH_SET));
            float x = lerp(d[0], d[3], f), y = lerp(d[1], d[4], f);
            float a = BOKEH_ALPHA * swell * clamp((r - 12) / 60, 0, 1) * clamp((end - t) / 0.08f, 0, 1);
            if (a <= 0.003f) continue;
            add.setAlpha(Math.round(255 * a));
            dst.set(x - r, y - r, x + r, y + r);
            c.drawBitmap(disc, null, dst, add);
        }
        add.setColorFilter(null);
        add.setAlpha(255);
    }

    private float lightAt(float x, float y) {
        int gx = (int) clamp(x / W * 48, 0, 47), gy = (int) clamp(y / H * 27, 0, 26);
        return light[gy * 48 + gx];
    }

    private void measureLight() {
        Bitmap small = Bitmap.createScaledBitmap(room, 48, 27, true);
        float max = 1;
        for (int y = 0; y < 27; y++) {
            for (int x = 0; x < 48; x++) {
                int p = small.getPixel(x, y);
                float l = (Color.red(p) + Color.green(p) + Color.blue(p)) / 3f;
                light[y * 48 + x] = l;
                max = Math.max(max, l);
            }
        }
        for (int i = 0; i < light.length; i++) light[i] /= max;
        small.recycle();
    }

    private static Bitmap bitmap(AssetManager assets, String path) {
        try (InputStream in = assets.open(path)) {
            return BitmapFactory.decodeStream(in);
        } catch (IOException e) {
            throw new IllegalStateException(path, e);
        }
    }

    /** A random fraction 0 to 1, drawn from equal bins in proportion to their weights. */
    private static float weighted(Random r, float[] bins) {
        float sum = 0;
        for (float w : bins) sum += w;
        float pick = r.nextFloat() * sum;
        int i = 0;
        while (i < bins.length - 1 && (pick -= bins[i]) > 0) i++;
        return (i + r.nextFloat()) / bins.length;
    }

    static float lerp(float a, float b, float f) { return a + (b - a) * f; }

    static float clamp(float v, float lo, float hi) { return v < lo ? lo : v > hi ? hi : v; }
}
