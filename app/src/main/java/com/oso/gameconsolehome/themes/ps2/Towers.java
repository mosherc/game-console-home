package com.oso.gameconsolehome.themes.ps2;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.os.Build;

import java.util.Arrays;
import java.util.Random;

import androidx.annotation.ChecksSdkIntAtLeast;
import androidx.annotation.RequiresApi;

/**
 * The startup's field of towers, drawn in the console's own 640 x 480 space (the caller stretches it to the
 * TV, as a PS2 fills a widescreen set). Measured frame by frame from a capture of a late-model console:
 *
 * <ul>
 *   <li>1.54 s: the field fades up in 0.18 s. The camera hangs straight above it, turning slowly (3.45
 *   degrees a second) and not moving in, until 3.6 s; glass cubes over the field tumble.</li>
 *   <li>Most towers stand about an eighth of the camera's height (short sides), a few far taller (long
 *   sides thrown in toward the middle), round a low well lit blue from below. Tops about 36 px with thin
 *   gaps; some missing (holes into the dark), some dark.</li>
 *   <li>3.6 s: the camera sinks over the well, turning faster and faster (15 degrees by 4.4 s, 80 by
 *   5.2 s), the tops growing 2.3 times, smearing as it speeds up; it fades from 5.13 s, black at 5.58 s.</li>
 * </ul>
 */
final class Towers {
    private static final int COLS = 15, ROWS = 9;
    private static final float SIZE = 1, PITCH = 1.17f;
    /** Focal length, in the 640 x 480 space. */
    private static final float F = 273;
    /** Where the field's middle shows (a little up and left of the screen's), and the well under the light. */
    private static final float CX = 300, CY = 242, WELL_X = 0, WELL_Y = -1.0f;
    private static final float START_Z = 10;
    /** Side brightness by the way a side faces: toward -x, -y, +x, +y (light from the upper left). */
    private static final float[] SIDE_LIGHT = {0.95f, 0.85f, 0.6f, 0.68f};
    private static final int[][] SIDE = {{3, 0}, {0, 1}, {1, 2}, {2, 3}};
    private static final float[][] NORMAL = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};
    /** The dive's fitted curves (see zAt and rollAt). */
    private static final float SINK_A = 2.52f, SINK_P = 1.28f, TURN_B = 21.3f, TURN_Q = 2.55f;
    /** How far the camera has gone over the well when it fades out (it drifts there as it sinks). */
    private static final float END_Z = 3.7f;

    private final int count;
    private final float[] tx, ty, height;
    private final float[] shade;
    /** Each tower's tint at a few brightnesses, made as needed: brighter the nearer the camera its top is. */
    private final ColorFilter[][] tint;
    private static final int LEVELS = 8;
    private final Integer[] order;
    private final float[] depth;
    private final Paint top = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint[] side = new Paint[4];
    private final Paint glow = new Paint(), light = new Paint(), spark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix map = new Matrix();
    private final Path path = new Path();
    private final float[] topSrc, sideSrc, dst = new float[8], corners = new float[16], pt = new float[2];
    private final float[] xs = new float[4], ys = new float[4];
    private float camX, camY, camZ, cos = 1, sin;

    /**
     * Glass cubes hung over the field, tumbling: x, y, height, size, and how dark their glass is (the top
     * left and bottom left ones dark, the top right one light).
     */
    private static final float[][] CUBES = {{-3.9f, -2.35f, 4, 1.15f, 0.62f}, {3.5f, -2.9f, 4, 1.05f, 0.3f},
            {-3.6f, 2.4f, 4, 1.05f, 0.66f}};
    /**
     * How the glass bends what's behind it: through a near face shrunk (several towers show in a face, as
     * in the capture) and pushed out along the face's slant, off the far walls inside shrunk further and
     * pushed back, and softened (a blur in 640 space).
     */
    private static final float MAGNIFY = 0.6f, REFRACT = 0.7f, INNER = 0.45f, INNER_SHIFT = 0.5f, SOFT = 3.2f;
    /** How much of the far walls' image shows through the near faces. */
    private static final float NEAR_ALPHA = 0.85f;
    private final Solid[] cubes = new Solid[CUBES.length];
    private final Paint glass = new Paint(Paint.ANTI_ALIAS_FLAG), seam = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF faceBounds = new RectF();
    /** The smear's copies, and how far back they reach at its strongest (seconds). */
    private static final int GHOSTS = 10;
    private static final float SHUTTER = 0.05f, TYPICAL = 1.8f;
    /** Kept in a separate class so API 29/31 RenderNode and RenderEffect aren't touched on Android 9. */
    private final Nodes nodes;
    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.Q)
    private boolean hw;
    private float sx = 1, sy = 1;

    @RequiresApi(Build.VERSION_CODES.Q)
    private static final class Nodes {
        final RenderNode fieldNode = new RenderNode("ps2 field");
        final RenderNode frameNode = new RenderNode("ps2 startup");
        final RenderNode softNode = new RenderNode("ps2 field through glass");
        float softFor;

        Nodes() {
            fieldNode.setUseCompositingLayer(true, null);
            frameNode.setUseCompositingLayer(true, null);
        }

        void record(Towers towers, Canvas target, float t, float sx, float sy) {
            int w = Math.round(640 * sx), h = Math.round(480 * sy);
            fieldNode.setPosition(0, 0, w, h);
            frameNode.setPosition(0, 0, w, h);
            RecordingCanvas rc = fieldNode.beginRecording(w, h);
            rc.scale(sx, sy);
            towers.field(rc, t);
            fieldNode.endRecording();
            if (softFor != sx) {
                softFor = sx;
                applyBlur(SOFT * sx, SOFT * sy);
            }
            softNode.setPosition(0, 0, w, h);
            rc = softNode.beginRecording(w, h);
            rc.drawRenderNode(fieldNode);
            softNode.endRecording();
            rc = frameNode.beginRecording(w, h);
            rc.scale(sx, sy);
            towers.frame(rc, t);
            frameNode.endRecording();
        }

        void replayFrame(Canvas c, float sx, float sy) { replay(c, frameNode, sx, sy); }

        void replayField(Canvas c, float sx, float sy) { replay(c, fieldNode, sx, sy); }

        void replaySoft(Canvas c, float sx, float sy) { replay(c, softNode, sx, sy); }

        private static void replay(Canvas c, RenderNode node, float sx, float sy) {
            c.save();
            c.scale(1 / sx, 1 / sy);
            c.drawRenderNode(node);
            c.restore();
        }

        private void applyBlur(float rx, float ry) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                BlurHelper.apply(softNode, rx, ry);
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private static final class BlurHelper {
        static void apply(RenderNode node, float rx, float ry) {
            node.setRenderEffect(RenderEffect.createBlurEffect(rx, ry, Shader.TileMode.CLAMP));
        }
    }
    private final Solid slab = Solid.box(1.0f, 0.7f, 0.22f);
    private final Solid.Look slabLook = new Solid.Look(Color.argb(240, 35, 49, 97), false);
    /** Coloured sparks among the towers: x, y, height, colour. */
    private static final float[][] SPARKS = {{-3.5f, 1.4f, 2, 0}, {-2.5f, 2.6f, 2, 1}, {2.9f, -0.8f, 2.2f, 2}, {0.4f, -1.1f, 1.2f, 2}};
    private static final int[] SPARK_COLOURS = {Color.rgb(90, 255, 110), Color.rgb(170, 110, 255), Color.rgb(255, 70, 70)};

    /**
     * The field, read cell by cell off a frame of the capture (columns -7 to 7, rows -4 to 4): '.' none
     * (the well and the gaps), 'm' a tower of the usual height, 'd' the same with a dark top, 't' taller
     * (its top big and bright, pushed outward), 'T' far taller (the long ones at the bottom right). The
     * outer columns' long sides come from perspective alone.
     */
    private static final String[] FIELD = {
            ".mm...dttmdmmdm",
            "mm.dmm..mm.mmmm",
            "mmmmm..ttmdmddm",
            "m.mmmm...tdmmmm",
            ".mttt....tdm...",
            ".mmdd..tmd.m...",
            "mmm.....tdm....",
            "mmm..tttm.mmTT.",
            "mmmm.mmmtmmm...",
    };

    Towers() {
        Random r = new Random(2002);
        int max = COLS * ROWS;
        float[] x = new float[max], y = new float[max], h = new float[max], shade = new float[max];
        int n = 0;
        for (int row = 0; row < FIELD.length; row++) {
            for (int col = 0; col < FIELD[row].length(); col++) {
                char k = FIELD[row].charAt(col);
                if (k == '.') continue;
                float wx = (col - 7) * PITCH, wy = (row - 4) * PITCH;
                float dx = wx - WELL_X, dy = wy - WELL_Y;
                float near = Math.max(0, 1 - (float) Math.sqrt(dx * dx + dy * dy) / 6f);
                x[n] = wx;
                y[n] = wy;
                h[n] = (k == 'T' ? 3.0f : k == 't' ? 2.5f : 1.8f) + (r.nextFloat() - 0.5f) * 0.3f;
                // mostly mid grey, the tall ones bright, brighter near the light; dark tops where marked
                shade[n] = k == 'd' ? 0.3f + r.nextFloat() * 0.1f
                        : k == 't' || k == 'T' ? 0.9f + r.nextFloat() * 0.1f
                        : 0.48f + 0.2f * near + r.nextFloat() * 0.12f;
                n++;
            }
        }
        count = n;
        tx = Arrays.copyOf(x, n);
        ty = Arrays.copyOf(y, n);
        height = Arrays.copyOf(h, n);
        this.shade = Arrays.copyOf(shade, n);
        tint = new ColorFilter[n][LEVELS];
        order = new Integer[n];
        depth = new float[n];
        for (int i = 0; i < n; i++) order[i] = i;
        for (int i = 0; i < cubes.length; i++) cubes[i] = Solid.box(CUBES[i][3], CUBES[i][3], CUBES[i][3]);
        seam.setStyle(Paint.Style.STROKE);
        seam.setStrokeWidth(0.8f);
        seam.setStrokeJoin(Paint.Join.ROUND);
        seam.setColor(Color.argb(55, 4, 7, 18));
        nodes = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? new Nodes() : null;
        Bitmap topTex = topTexture(r);
        topSrc = new float[] {0, 0, topTex.getWidth(), 0, topTex.getWidth(), topTex.getHeight(), 0, topTex.getHeight()};
        top.setShader(new BitmapShader(topTex, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        Bitmap sideTex = null;
        for (int k = 0; k < 4; k++) {
            sideTex = sideTexture(new Random(30 + k), SIDE_LIGHT[k]);
            side[k] = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            side[k].setShader(new BitmapShader(sideTex, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        }
        sideSrc = new float[] {0, 0, sideTex.getWidth(), 0, sideTex.getWidth(), sideTex.getHeight(), 0, sideTex.getHeight()};
        glow.setShader(new RadialGradient(0, 0, 1,
                new int[] {Color.rgb(22, 38, 96), Color.rgb(12, 23, 62), Color.rgb(5, 12, 38), Color.BLACK},
                new float[] {0, 0.3f, 0.65f, 1}, Shader.TileMode.CLAMP));
        light.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        light.setShader(new RadialGradient(0, 0, 1, new int[] {Color.argb(110, 40, 60, 160), Color.argb(55, 30, 45, 130),
                Color.argb(0, 30, 40, 200)}, new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP));
    }

    /** A pale, speckled top with a lighter rim, as the capture's tops have. */
    private static Bitmap topTexture(Random r) {
        int n = 48;
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float edge = Math.max(Math.abs(x + 0.5f - n / 2f), Math.abs(y + 0.5f - n / 2f)) / (n / 2f);
                int v = 222 + r.nextInt(30) + (edge > 0.84f ? 10 : 0);
                v = Math.min(255, v);
                px[y * n + x] = Color.rgb(Math.round(v * 0.8f), Math.round(v * 0.885f), v);
            }
        }
        return Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
    }

    /** A side: grainy grey at the top (row 0), darkening down to near black at the base. */
    private static Bitmap sideTexture(Random r, float lit) {
        int w = 16, h = 96;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            float down = y / (float) (h - 1);
            float fall = (float) Math.pow(1 - down, 1.5);
            for (int x = 0; x < w; x++) {
                float v = (10 + 150 * fall) * lit * (0.88f + r.nextFloat() * 0.24f) + 2;
                int g = Math.min(255, Math.round(v));
                px[y * w + x] = Color.rgb(Math.round(g * 0.78f), Math.round(g * 0.84f), g);
            }
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }

    /** True from when the field shows until it has gone dark. */
    static boolean showing(float t) { return t >= 1.54f && t < 5.58f; }

    /**
     * Draws the field t seconds into the startup, in the 640 x 480 space; sx and sy are how many device
     * pixels one unit of it covers (so the GPU's layers are made at the screen's own resolution).
     */
    void draw(Canvas c, float t, float sx, float sy) {
        if (!showing(t)) return;
        // in over 0.18 s from 1.54 s (quick, then settling), out from 5.13 s to black at 5.58 s
        float in = clamp((t - 1.54f) / 0.18f);
        float dark = (1 - (1 - in) * (1 - in)) * (1 - clamp((t - 5.13f) / 0.45f));
        float blur = clamp((t - 4.0f) / 0.8f);
        camera(t);
        // on the GPU (API 29+) the field is recorded once a frame and replayed: through each cube face, and for the smear
        hw = nodes != null && c.isHardwareAccelerated();
        if (hw) {
            this.sx = sx;
            this.sy = sy;
            nodes.record(this, c, t, sx, sy);
        }
        boolean layer = dark < 1 || blur > 0;
        if (layer) c.saveLayerAlpha(0, 0, 640, 480, Math.round(255 * dark));
        if (blur > 0) {
            // the smear: the picture laid down again where the camera was a moment before (turned back and
            // drawn smaller), oldest first, each newer one over it at the share that keeps them all equal
            float roll = rollAt(t), zNow = zAt(t) - TYPICAL;
            for (int i = 0; i < GHOSTS; i++) {
                float ti = t - (GHOSTS - 1 - i) * SHUTTER * blur / (GHOSTS - 1);
                float k = zNow / (zAt(ti) - TYPICAL);
                c.save();
                c.rotate(rollAt(ti) - roll, CX, CY);
                c.scale(k, k, CX, CY);
                if (i > 0) c.saveLayerAlpha(0, 0, 640, 480, Math.round(255f / (i + 1)));
                drawFrame(c, t);
                if (i > 0) c.restore();
                c.restore();
            }
        } else {
            drawFrame(c, t);
        }
        if (layer) c.restore();
    }

    /**
     * The camera's height at t: still until 3.6 s, then sinking ever faster. One smooth curve fitted to the
     * tops' growth in the capture (1.1 times at 4.0 s, 1.3 at 4.4, 1.9 at 5.0, 2.3 at 5.2), so the zoom
     * never stutters as a curve through each noisy measurement would.
     */
    private static float zAt(float t) {
        float u = Math.max(0, t - 3.6f);
        return START_Z - SINK_A * (float) Math.pow(u, SINK_P);
    }

    /**
     * The camera's turn at t, in degrees: a steady 3.45 a second from the start, and from 3.6 s a turn that
     * speeds up, fitted to the grid's angle in the capture (15 degrees at 4.4 s, 25 at 4.6, 56 at 5.0, 79 at 5.2).
     */
    private static float rollAt(float t) {
        float steady = -6.5f + (t - 1.6f) * 3.45f;
        float u = Math.max(0, t - 3.6f);
        return steady + TURN_B * (float) Math.pow(u, TURN_Q);
    }

    private void camera(float t) {
        camZ = zAt(t);
        float into = Math.min(1, (START_Z - camZ) / (START_Z - END_Z));
        camX = WELL_X * into;
        camY = WELL_Y * into;
        double a = Math.toRadians(rollAt(t));
        cos = (float) Math.cos(a);
        sin = (float) Math.sin(a);
    }

    private void drawFrame(Canvas c, float t) {
        if (hw) nodes.replayFrame(c, sx, sy);
        else frame(c, t);
    }

    private void drawField(Canvas c, float t) {
        if (hw) nodes.replayField(c, sx, sy);
        else field(c, t);
    }

    /** The field as the glass shows it, softened (sharp where there's no GPU blur). */
    private void drawFieldThroughGlass(Canvas c, float t) {
        if (hw) nodes.replaySoft(c, sx, sy);
        else field(c, t);
    }

    /** Everything: the field, the glass cubes over it, the light from the well. */
    private void frame(Canvas c, float t) {
        drawField(c, t);
        drawCubes(c, t);
        if (project(WELL_X, WELL_Y, 1.0f, pt)) {
            float s = F * 3.8f / Math.max(1, camZ - 1.0f);
            c.save();
            c.translate(pt[0], pt[1]);
            c.scale(s, s);
            c.drawCircle(0, 0, 1, light);
            c.restore();
        }
    }

    /** The towers, the light deep in the well, the slab hung over it and the sparks. */
    private void field(Canvas c, float t) {
        if (project(WELL_X, WELL_Y, 0, pt)) {
            float s = F * 4.2f / camZ;
            c.save();
            c.translate(pt[0], pt[1]);
            c.scale(s, s * 0.95f);
            c.drawCircle(0, 0, 1, glow);
            c.restore();
        }
        for (int i = 0; i < count; i++) {
            float dx = tx[i] - camX, dy = ty[i] - camY, dz = camZ - height[i] * 0.5f;
            depth[i] = dx * dx + dy * dy + dz * dz;
        }
        Arrays.sort(order, (p, q) -> Float.compare(depth[q], depth[p]));
        for (Integer idx : order) tower(c, idx);
        drawSlab(c, t);
        for (float[] s : SPARKS) {
            float x = s[0] + (float) Math.sin(t * 0.9 + s[1]) * 0.12f, y = s[1] + (float) Math.cos(t * 0.8 + s[0]) * 0.12f;
            if (!project(x, y, s[2], pt)) continue;
            spark.setColor(SPARK_COLOURS[(int) s[3]]);
            spark.setAlpha(230);
            c.drawCircle(pt[0], pt[1], 1.4f, spark);
            spark.setAlpha(70);
            c.drawCircle(pt[0], pt[1], 3.2f, spark);
        }
    }

    /** World (x, y on the ground, z up) to the screen; false when it's at or behind the camera. */
    private boolean project(float x, float y, float z, float[] out) {
        float dx = x - camX, dy = y - camY, d = camZ - z;
        if (d < 0.08f) return false;
        float X = dx * cos - dy * sin, Y = dx * sin + dy * cos;
        out[0] = CX + F * X / d;
        out[1] = CY + F * Y / d;
        return true;
    }

    private void tower(Canvas c, int i) {
        float half = SIZE / 2, wx = tx[i], wy = ty[i];
        // a tower reaching past the camera is cut off just under it
        float h = Math.min(height[i], camZ - 0.25f);
        if (h <= 0.02f) return;
        // brighter as its top nears the camera: none at the start, a quarter again at the end of the dive
        int level = Math.round(clamp((START_Z - TYPICAL - (camZ - h)) / 5.5f) * (LEVELS - 1));
        ColorFilter filter = tint[i][level];
        if (filter == null) filter = tint[i][level] = lit(shade[i] * (1 + 0.25f * level / (LEVELS - 1)));
        xs[0] = xs[3] = wx - half;
        xs[1] = xs[2] = wx + half;
        ys[0] = ys[1] = wy - half;
        ys[2] = ys[3] = wy + half;
        for (int k = 0; k < 4; k++) {
            if (!project(xs[k], ys[k], h, pt)) return;
            corners[k * 2] = pt[0];
            corners[k * 2 + 1] = pt[1];
            project(xs[k], ys[k], 0, pt);
            corners[8 + k * 2] = pt[0];
            corners[8 + k * 2 + 1] = pt[1];
        }
        for (int s = 0; s < 4; s++) {
            int k = SIDE[s][0], j = SIDE[s][1];
            float mx = (xs[k] + xs[j]) / 2, my = (ys[k] + ys[j]) / 2;
            // a side shows when the camera is out past it
            if (NORMAL[s][0] * (camX - mx) + NORMAL[s][1] * (camY - my) <= 0) continue;
            dst[0] = corners[k * 2]; dst[1] = corners[k * 2 + 1];
            dst[2] = corners[j * 2]; dst[3] = corners[j * 2 + 1];
            dst[4] = corners[8 + j * 2]; dst[5] = corners[8 + j * 2 + 1];
            dst[6] = corners[8 + k * 2]; dst[7] = corners[8 + k * 2 + 1];
            textured(c, side[s], sideSrc, filter);
        }
        System.arraycopy(corners, 0, dst, 0, 8);
        textured(c, top, topSrc, filter);
    }

    /** A tint that darkens below 1 and lifts toward white above it. */
    private static ColorFilter lit(float v) {
        if (v <= 1) {
            int g = Math.round(255 * v);
            return new PorterDuffColorFilter(Color.rgb(g, g, g), PorterDuff.Mode.MULTIPLY);
        }
        int add = Math.min(255, Math.round((v - 1) * 160));
        return new LightingColorFilter(Color.WHITE, Color.rgb(add, add, add));
    }

    /** Fills the quad in dst with a texture mapped onto it in perspective. */
    private void textured(Canvas c, Paint p, float[] src, ColorFilter filter) {
        map.setPolyToPoly(src, 0, dst, 0, 4);
        p.getShader().setLocalMatrix(map);
        p.setColorFilter(filter);
        path.rewind();
        path.moveTo(dst[0], dst[1]);
        for (int k = 1; k < 4; k++) path.lineTo(dst[k * 2], dst[k * 2 + 1]);
        path.close();
        c.drawPath(path, p);
    }

    // ---------------------------------------------------------------- the floating pieces

    /** Model rotation then the camera's (z flipped so it points into the screen), for Solid. */
    private float[] toCamera(float[] model) {
        float[] cam = {cos, -sin, 0, sin, cos, 0, 0, 0, -1};
        return Solid.mul(cam, model);
    }

    private void placeAndDraw(Canvas c, Solid s, Solid.Look look, float[] model, float x, float y, float z) {
        float dx = x - camX, dy = y - camY, d = camZ - z;
        if (d < 0.3f) return;
        float X = dx * cos - dy * sin, Y = dx * sin + dy * cos;
        if (s.place(toCamera(model), X, Y, d, F, CX, CY)) s.draw(c, look, 1);
    }

    /**
     * The glass cubes, smoky and with no outline, as in the capture: each near face shows the towers behind
     * it softened and bent its own way, over the fainter image off the far walls inside, so the faces read
     * as separate planes and the cube's shape comes from where those images break. A faint dark seam where
     * faces meet, and the glass darker on the faces turned from the light.
     */
    private void drawCubes(Canvas c, float t) {
        for (int i = 0; i < cubes.length; i++) {
            float[] q = CUBES[i];
            float spin = t * (0.45f + 0.12f * i) + i * 1.7f;
            float[] m = Solid.mul(Solid.rotX(spin), Solid.mul(Solid.rotY(spin * 0.8f + i), Solid.rotZ(spin * 0.3f)));
            // the third rises into view from 2.6 s to 3.4 s
            float z = i == 2 ? 0.6f + (q[2] - 0.6f) * clamp((t - 2.6f) / 0.8f) : q[2];
            float dx = q[0] - camX, dy = q[1] - camY, d = camZ - z;
            if (d < 0.3f) continue;
            float X = dx * cos - dy * sin, Y = dx * sin + dy * cos;
            Solid cube = cubes[i];
            if (!cube.place(toCamera(m), X, Y, d, F, CX, CY)) continue;
            cube.screenCentre(F, CX, CY, pt);
            float ccx = pt[0], ccy = pt[1], dim = q[4];
            // inside: the far walls, each giving back a smaller image pushed the other way
            cube.faces(false, (outline, fx, fy, lit) -> {
                c.save();
                c.clipPath(outline);
                c.translate(-(fx - ccx) * INNER_SHIFT, -(fy - ccy) * INNER_SHIFT);
                c.scale(INNER, INNER, fx, fy);
                drawFieldThroughGlass(c, t);
                c.restore();
                glass.setColor(Color.argb(Math.round(255 * dim * 0.75f), 6, 10, 26));
                c.drawPath(outline, glass);
            });
            // the near faces: each its own shrunk image, with the inside showing through
            cube.faces(true, (outline, fx, fy, lit) -> {
                outline.computeBounds(faceBounds, true);
                c.saveLayerAlpha(faceBounds, Math.round(255 * NEAR_ALPHA));
                c.clipPath(outline);
                c.translate((fx - ccx) * REFRACT, (fy - ccy) * REFRACT);
                c.scale(MAGNIFY, MAGNIFY, ccx, ccy);
                drawFieldThroughGlass(c, t);
                c.restore();
                glass.setColor(Color.argb(Math.round(255 * dim * (0.8f - 0.2f * lit)), 8, 13, 34));
                c.drawPath(outline, glass);
                // a soft sheen on the faces the light meets squarely
                glass.setColor(Color.argb(Math.round(38 * lit * lit), 205, 220, 255));
                c.drawPath(outline, glass);
                c.drawPath(outline, seam);
            });
        }
    }

    /** The dark blue slab tipped over the well. */
    private void drawSlab(Canvas c, float t) {
        float[] m = Solid.mul(Solid.rotZ(0.7f + t * 0.05f), Solid.rotX(0.9f));
        placeAndDraw(c, slab, slabLook, m, WELL_X - 0.7f, WELL_Y - 0.05f, 4.5f);
    }

    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
}
