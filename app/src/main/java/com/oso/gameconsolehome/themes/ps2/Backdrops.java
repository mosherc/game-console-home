package com.oso.gameconsolehome.themes.ps2;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Random;

/**
 * The screens' grounds, made once at a low resolution and stretched (as the console's own were): the
 * Browser's grey-khaki fog lit from the top left, System Configuration's cloudy violet; plus the CRT the
 * picture is shown through. Colours sampled from console captures.
 */
final class Backdrops {
    static final int W = 1280, H = 720;
    private static final int LW = 160, LH = 90;

    final Bitmap fog, nebula;
    private final Paint stretch = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint scan = new Paint(), vignette = new Paint(), flicker = new Paint();
    private int scanHeight = -1;
    private long flickerAt;

    Backdrops() {
        Random r = new Random(2000);
        float[] noise = fbm(r);
        fog = paint(noise, (x, y, n) -> {
            // bright at the top left, olive and dark toward the bottom right
            float d = (x * 0.62f + y * 0.38f) * 1.05f + (n - 0.5f) * 0.08f;
            return mix(d, new float[] {0, 0.45f, 0.8f, 1.05f},
                    new int[] {Color.rgb(166, 164, 166), Color.rgb(120, 121, 115), Color.rgb(80, 81, 70), Color.rgb(44, 44, 36)});
        });
        nebula = paint(fbm(r), (x, y, n) -> {
            float dx = x - 0.4f, dy = (y - 0.47f) * 0.56f;
            float centre = (float) Math.sqrt(dx * dx + dy * dy);
            float cloud = (n - 0.5f) * 0.9f;
            float lift = clamp(centre * 1.6f) * 0.75f + 0.25f + cloud * 0.5f;
            int base = mix(lift, new float[] {0, 0.55f, 1}, new int[] {Color.rgb(24, 20, 40), Color.rgb(52, 42, 80), Color.rgb(74, 61, 112)});
            return base;
        });
        vignette.setShader(new RadialGradient(W / 2f, H / 2f, (float) Math.hypot(W / 2f, H / 2f),
                new int[] {0, 0, Color.argb(110, 0, 0, 0)}, new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP));
        flicker.setColor(Color.rgb(18, 16, 16));
    }

    interface Shade { int at(float x, float y, float n); }

    private static Bitmap paint(float[] noise, Shade s) {
        int[] px = new int[LW * LH];
        for (int y = 0; y < LH; y++)
            for (int x = 0; x < LW; x++) px[y * LW + x] = s.at(x / (float) (LW - 1), y / (float) (LH - 1), noise[y * LW + x]);
        return Bitmap.createBitmap(px, LW, LH, Bitmap.Config.ARGB_8888);
    }

    /** Draws a ground over the whole 1280 x 720 space. */
    void draw(Canvas c, Bitmap ground, float alpha) {
        if (alpha <= 0) return;
        stretch.setAlpha(Math.round(255 * alpha));
        c.save();
        c.scale(W / (float) LW, H / (float) LH);
        c.drawBitmap(ground, 0, 0, stretch);
        c.restore();
    }

    /**
     * The tube, over everything, in device pixels: a dark line every few rows (so about 360 show, as on
     * an interlaced set), a faint red-green-blue stripe, darker corners, and a slight flicker.
     */
    void crt(Canvas c, int w, int h, long now) {
        int pitch = Math.max(2, Math.round(h / 360f));
        if (pitch != scanHeight) {
            scanHeight = pitch;
            int[] px = new int[3 * pitch];
            for (int y = 0; y < pitch; y++) {
                for (int x = 0; x < 3; x++) {
                    int tint = x == 0 ? Color.argb(14, 255, 0, 0) : x == 1 ? Color.argb(5, 0, 255, 0) : Color.argb(14, 0, 0, 255);
                    px[y * 3 + x] = y == pitch - 1 ? Color.argb(70, 0, 0, 0) : tint;
                }
            }
            Bitmap tile = Bitmap.createBitmap(px, 3, pitch, Bitmap.Config.ARGB_8888);
            scan.setShader(new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        }
        c.drawRect(0, 0, w, h, scan);
        c.save();
        c.scale(w / (float) W, h / (float) H);
        c.drawRect(0, 0, W, H, vignette);
        c.restore();
        if (now - flickerAt > 150) {
            flickerAt = now;
            flicker.setAlpha(5 + (int) (now / 150 % 4) * 3);
        }
        c.drawRect(0, 0, w, h, flicker);
    }

    // ---------------------------------------------------------------- noise

    /** Smooth cloudy noise, 0 to 1, at the low resolution. */
    private static float[] fbm(Random r) {
        float[] out = new float[LW * LH];
        float amp = 0.5f, total = 0;
        for (int cell = 24; cell >= 3; cell /= 2) {
            int gw = LW / cell + 2, gh = LH / cell + 2;
            float[] g = new float[gw * gh];
            for (int i = 0; i < g.length; i++) g[i] = r.nextFloat();
            for (int y = 0; y < LH; y++) {
                for (int x = 0; x < LW; x++) {
                    float fx = x / (float) cell, fy = y / (float) cell;
                    int ix = (int) fx, iy = (int) fy;
                    float tx = smooth(fx - ix), ty = smooth(fy - iy);
                    float a = g[iy * gw + ix], b = g[iy * gw + ix + 1], c = g[(iy + 1) * gw + ix], d = g[(iy + 1) * gw + ix + 1];
                    out[y * LW + x] += amp * ((a + (b - a) * tx) * (1 - ty) + (c + (d - c) * tx) * ty);
                }
            }
            total += amp;
            amp *= 0.55f;
        }
        for (int i = 0; i < out.length; i++) out[i] /= total;
        return out;
    }

    private static float smooth(float t) { return t * t * (3 - 2 * t); }

    static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

    /** A colour along stops. */
    static int mix(float t, float[] at, int[] colours) {
        if (t <= at[0]) return colours[0];
        for (int i = 1; i < at.length; i++) {
            if (t <= at[i]) {
                float k = (t - at[i - 1]) / (at[i] - at[i - 1]);
                int a = colours[i - 1], b = colours[i];
                return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * k),
                        Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * k),
                        Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k));
            }
        }
        return colours[colours.length - 1];
    }

    /**
     * An opened save's ground: four corner colours blended across the screen (as icon.sys gives them),
     * drawn from a 2 x 2 bitmap stretched so its pixel centres land on the corners.
     */
    static void corners(Canvas c, Bitmap four, float alpha, Paint p) {
        Matrix m = new Matrix();
        m.setTranslate(-0.5f, -0.5f);
        m.postScale(W, H);
        BitmapShader s = new BitmapShader(four, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        s.setLocalMatrix(m);
        p.setShader(s);
        p.setAlpha(Math.round(255 * alpha));
        c.drawRect(0, 0, W, H, p);
        p.setShader(null);
    }
}
