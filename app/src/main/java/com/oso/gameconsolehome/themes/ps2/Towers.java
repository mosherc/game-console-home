package com.oso.gameconsolehome.themes.ps2;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Arrays;
import java.util.Random;

/**
 * The startup's field of towers, seen from straight above: a grid of square columns of different heights,
 * pale and grainy on top, lit blue from deep in the middle, which the camera turns over and then dives
 * into. Measured from a capture of a late-model console's startup (towers appear 1.5 s in, the dive
 * starts at 3.75 s, black at 5.5 s).
 */
final class Towers {
    private static final int COLS = 11, ROWS = 9;
    private static final float SIZE = 1, PITCH = 1.13f;
    /** Focal length, in the 1280 x 720 space. */
    private static final float F = 1080;

    private final float[] height = new float[COLS * ROWS];
    private final float[] shade = new float[COLS * ROWS];
    private final Integer[] order = new Integer[COLS * ROWS];
    private final float[] depth = new float[COLS * ROWS];
    private final Bitmap grain;
    private final Paint top = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint side = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(), light = new Paint();
    private final Matrix map = new Matrix();
    private final Path path = new Path();
    private final float[] src, dst = new float[8], corners = new float[16];
    private final float[] sparks = new float[5 * 3];
    private final float[] xs = new float[4], ys = new float[4];
    private final ColorFilter[] tint = new ColorFilter[COLS * ROWS];

    Towers() {
        Random r = new Random(1999);
        for (int i = 0; i < height.length; i++) {
            int cx = i % COLS - COLS / 2, cy = i / COLS - ROWS / 2;
            float d = (float) Math.sqrt(cx * cx + cy * cy);
            // a bowl: low towers and gaps in the middle, where the light comes up from below, taller outward
            float h = 0.4f + d * 0.5f + r.nextFloat() * 1.3f;
            if (d < 1.6f) h *= 0.3f + r.nextFloat() * 0.3f;
            height[i] = r.nextFloat() < 0.04f ? 0 : h;
            shade[i] = r.nextFloat() < 0.14f ? 0.28f + r.nextFloat() * 0.2f : 0.78f + r.nextFloat() * 0.22f;
            order[i] = i;
            int v = Math.round(255 * shade[i]);
            tint[i] = new PorterDuffColorFilter(Color.rgb(v, v, v), PorterDuff.Mode.MULTIPLY);
        }
        for (int i = 0; i < sparks.length; i += 3) {
            sparks[i] = (r.nextFloat() - 0.5f) * COLS * PITCH * 0.7f;
            sparks[i + 1] = (r.nextFloat() - 0.5f) * ROWS * PITCH * 0.7f;
            sparks[i + 2] = 0.5f + r.nextFloat() * 2;
        }
        grain = grain(r);
        src = new float[] {0, 0, grain.getWidth(), 0, grain.getWidth(), grain.getHeight(), 0, grain.getHeight()};
        top.setShader(new BitmapShader(grain, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(0, 0, 1,
                new int[] {Color.rgb(70, 95, 255), Color.rgb(26, 40, 150), Color.rgb(8, 12, 50), Color.BLACK},
                new float[] {0, 0.3f, 0.65f, 1}, Shader.TileMode.CLAMP));
        light.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        light.setShader(new RadialGradient(0, 0, 1, new int[] {Color.argb(95, 60, 80, 255), Color.argb(0, 30, 40, 200)},
                null, Shader.TileMode.CLAMP));
    }

    /** A pale, speckled top surface. */
    private static Bitmap grain(Random r) {
        int n = 48;
        int[] px = new int[n * n];
        for (int i = 0; i < px.length; i++) {
            int v = 196 + r.nextInt(48);
            int b = Math.min(255, v + 10);
            px[i] = Color.rgb(v - 6, v - 4, b);
        }
        return Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
    }

    /** Draws the field t seconds into the startup (towers show from 1.5 s), centred on (cx, cy). */
    void draw(Canvas c, float t, float cx, float cy) {
        float fade = clamp((t - 1.45f) / 0.25f) * (1 - clamp((t - 5.25f) / 0.25f));
        if (fade <= 0) return;
        float dive = ease(clamp((t - 3.75f) / 1.6f));
        float height0 = 19 - (t - 1.5f) * 0.35f;
        float camZ = height0 - dive * dive * 14f;
        float roll = (float) Math.toRadians(-2 + (t - 1.5f) * 1.5f + dive * 38);
        float panX = dive * 1.2f, panY = -dive * 0.6f;
        float cos = (float) Math.cos(roll), sin = (float) Math.sin(roll);

        c.save();
        c.translate(cx, cy);
        float spread = 420 * (1 + dive * 0.8f);
        c.save();
        c.scale(spread, spread * 0.8f);
        glow.setAlpha(Math.round(255 * fade));
        c.drawCircle(0, 0, 1, glow);
        c.restore();

        for (int i = 0; i < order.length; i++) {
            float wx = (i % COLS - (COLS - 1) / 2f) * PITCH - panX, wy = (i / COLS - (ROWS - 1) / 2f) * PITCH - panY;
            float d = camZ - height[i];
            depth[i] = wx * wx + wy * wy + d * d;
        }
        Arrays.sort(order, (x, y) -> Float.compare(depth[y], depth[x]));
        for (Integer idx : order) {
            int i = idx;
            if (height[i] <= 0) continue;
            float wx = (i % COLS - (COLS - 1) / 2f) * PITCH - panX, wy = (i / COLS - (ROWS - 1) / 2f) * PITCH - panY;
            tower(c, i, wx, wy, camZ, cos, sin, fade);
        }
        // coloured sparks drifting among the towers
        for (int i = 0; i < sparks.length; i += 3) {
            float z = sparks[i + 2] + (float) Math.sin(t * 1.3 + i) * 0.3f;
            float d = camZ - z;
            if (d < 0.5f) continue;
            float x = sparks[i] - panX + (float) Math.sin(t * 0.7 + i) * 0.4f, y = sparks[i + 1] - panY;
            float sx = F * (x * cos - y * sin) / d, sy = F * (x * sin + y * cos) / d;
            side.setColor(i % 2 == 0 ? Color.argb(Math.round(220 * fade), 90, 255, 90) : Color.argb(Math.round(220 * fade), 255, 70, 70));
            c.drawCircle(sx, sy, 2.4f, side);
        }
        c.save();
        c.scale(240, 200);
        light.setAlpha(Math.round(255 * fade));
        c.drawCircle(0, 0, 1, light);
        c.restore();
        c.restore();
    }

    private void tower(Canvas c, int i, float wx, float wy, float camZ, float cos, float sin, float fade) {
        float h = height[i], shade = this.shade[i], half = SIZE / 2;
        xs[0] = xs[3] = wx - half;
        xs[1] = xs[2] = wx + half;
        ys[0] = ys[1] = wy - half;
        ys[2] = ys[3] = wy + half;
        float dTop = camZ - h, dBase = camZ;
        if (dTop < 0.15f) return;
        for (int k = 0; k < 4; k++) {
            float x = xs[k] * cos - ys[k] * sin, y = xs[k] * sin + ys[k] * cos;
            corners[k * 2] = F * x / dTop;
            corners[k * 2 + 1] = F * y / dTop;
            corners[8 + k * 2] = F * x / dBase;
            corners[8 + k * 2 + 1] = F * y / dBase;
        }
        // the sides that face the middle of the view, which is where the camera is
        int sideAlpha = Math.round(255 * fade);
        for (int k = 0; k < 4; k++) {
            int j = (k + 1) % 4;
            float mx = (xs[k] + xs[j]) / 2, my = (ys[k] + ys[j]) / 2;
            float nx = mx - wx, ny = my - wy;
            if (nx * -mx + ny * -my <= 0) continue;
            float lit = 0.55f + 0.45f * (nx * -0.6f + ny * -0.8f) / half;
            int v = Math.round(clamp(lit * shade) * 150);
            side.setColor(Color.argb(sideAlpha, v, v, Math.min(255, v + 22)));
            path.rewind();
            path.moveTo(corners[k * 2], corners[k * 2 + 1]);
            path.lineTo(corners[j * 2], corners[j * 2 + 1]);
            path.lineTo(corners[8 + j * 2], corners[8 + j * 2 + 1]);
            path.lineTo(corners[8 + k * 2], corners[8 + k * 2 + 1]);
            path.close();
            c.drawPath(path, side);
        }
        System.arraycopy(corners, 0, dst, 0, 8);
        map.setPolyToPoly(src, 0, dst, 0, 4);
        top.getShader().setLocalMatrix(map);
        top.setColorFilter(tint[i]);
        top.setAlpha(Math.round(255 * fade));
        path.rewind();
        path.moveTo(dst[0], dst[1]);
        for (int k = 1; k < 4; k++) path.lineTo(dst[k * 2], dst[k * 2 + 1]);
        path.close();
        c.drawPath(path, top);
    }

    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

    private static float ease(float t) { return t * t * (3 - 2 * t); }
}
