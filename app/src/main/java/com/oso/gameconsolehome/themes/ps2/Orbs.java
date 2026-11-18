package com.oso.gameconsolehome.themes.ps2;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import java.util.Random;
import java.util.TimeZone;

/**
 * The seven lights circling the main menu. Where each one is comes from the clock alone, as on imsaud.me's
 * recreation (which reads the console's own behaviour): every frame turns the time of day into angles for a
 * ring that spins and tumbles, and light i runs around it i times as fast as light 1, so they bunch into a
 * comet and spread into an even ring over each minute. Around that: the ring sliding to the chosen word,
 * gathering from scattered sparks at startup, and scattering when the Browser opens.
 */
final class Orbs {
    static final int N = 7;
    /** The ring's radius (the recreation's 90 units), in the 1280 x 720 space. */
    static final float R = 105;
    private static final float UNIT = R / 90f;
    private static final float PERSPECTIVE = 900;
    /** Each light's tail: this many earlier positions, this far apart in time. */
    private static final int TRAIL = 14;
    private static final long TRAIL_STEP_MS = 45;
    private static final long MOVE_MS = 520, MOVE_LAG_MS = 38;
    private static final Interpolator EASE = new PathInterpolator(0.4f, 0f, 0.2f, 1f);

    private static final double PI = Math.PI;
    private static final double[] L = {PI / 2, PI + PI / 6, 0};

    private final float[] m = new float[9], a = new float[9], b = new float[9], p = new float[3];
    private final float[] ring = new float[N * 3];
    private final float[] spark = new float[N * 2];
    private final Bitmap glow;
    private final Paint glowPaint = new Paint(Paint.FILTER_BITMAP_FLAG), trailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int tzOffset;

    /** The ring's centre and the move under way. */
    private float cx, cy, fromX, fromY;
    private long moveStart = -1;
    /** 1 is the ring; below it the lights are drawn in toward the centre. */
    float spread = 1;
    /** 0 is scattered sparks, 1 is the ring. */
    float gather = 1;
    float alpha = 1;
    /** How strongly the tails show. */
    float trails = 1;

    Orbs() {
        glow = glowSprite();
        glowPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        trailPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        trailPaint.setStyle(Paint.Style.STROKE);
        trailPaint.setStrokeCap(Paint.Cap.ROUND);
        tzOffset = TimeZone.getDefault().getOffset(System.currentTimeMillis());
        Random r = new Random(7);
        for (int i = 0; i < N; i++) {
            spark[i * 2] = (r.nextFloat() - 0.5f) * 900;
            spark[i * 2 + 1] = (r.nextFloat() - 0.5f) * 560;
        }
    }

    void place(float x, float y) {
        cx = fromX = x;
        cy = fromY = y;
        moveStart = -1;
    }

    /** Slide the ring to (x, y): the lights stream there one after another and open out again. */
    void moveTo(float x, float y, long now) {
        if (x == cx && y == cy) return;
        float[] at = centreAt(0, now);
        fromX = at[0];
        fromY = at[1];
        cx = x;
        cy = y;
        moveStart = now;
    }

    float x() { return cx; }

    float y() { return cy; }

    boolean moving(long now) {
        return moveStart >= 0 && now - moveStart < MOVE_MS + MOVE_LAG_MS * N;
    }

    private final float[] centre = new float[2];

    /** Light i's centre: lights trail each other along a move. */
    private float[] centreAt(int i, long now) {
        if (moveStart < 0) {
            centre[0] = cx;
            centre[1] = cy;
            return centre;
        }
        float t = Math.max(0, Math.min(1, (now - moveStart - i * MOVE_LAG_MS) / (float) MOVE_MS));
        float e = EASE.getInterpolation(t);
        centre[0] = fromX + (cx - fromX) * e;
        centre[1] = fromY + (cy - fromY) * e;
        if (t >= 1 && i == N - 1) moveStart = -1;
        return centre;
    }

    /** How tightly a move draws the ring in: most at its middle. */
    private float squeeze(long now) {
        if (moveStart < 0) return 1;
        float t = Math.max(0, Math.min(1, (now - moveStart) / (float) (MOVE_MS + MOVE_LAG_MS * N)));
        return 1 - 0.72f * (float) Math.sin(PI * t);
    }

    /** The ring at wall-clock time ms: each light's position about the centre (x, y, z toward the viewer). */
    private void ringAt(long ms) {
        long day = Math.floorMod(ms + tzOffset, 86_400_000L);
        int hours = (int) (day / 3_600_000L);
        int minutes = (int) (day / 60_000L % 60);
        double seconds = day % 60_000L / 1000.0;
        double hand = Math.toRadians(90 + (hours * 3600 + minutes * 60 + seconds) / 3600.0 % 12 * -30);
        double lift = L[minutes % 3] + seconds / 60 * (L[(minutes + 1) % 3] - L[minutes % 3]);
        set(a, rz(-PI * seconds));
        set(b, rx(PI / 2 * seconds + lift));
        mul(a, b, m);
        set(a, m);
        set(b, rz(hand));
        mul(a, b, m);
        double step = Math.toRadians(6);
        for (int i = 0; i < N; i++) {
            double n = seconds * i * step;
            Solid.apply(m, (float) (90 * Math.cos(n)), (float) (90 * Math.sin(n)), 0.2f * i, p);
            ring[i * 3] = p[0] * UNIT;
            ring[i * 3 + 1] = p[1] * UNIT;
            ring[i * 3 + 2] = p[2] * UNIT;
        }
    }

    private final float[] screen = new float[N * 3 * (TRAIL + 1)];

    /** Light i's place on screen at ms (and its depth scale), given the ring computed for ms. */
    private void project(int i, long now, float squeeze, float[] out, int at) {
        float g = gather;
        float[] c = centreAt(i, now);
        float k = spread * squeeze;
        float x = ring[i * 3] * k, y = ring[i * 3 + 1] * k, z = ring[i * 3 + 2] * k;
        float s = PERSPECTIVE / (PERSPECTIVE - z);
        float rx = c[0] + x * s, ry = c[1] + y * s;
        if (g < 1) {
            rx = rx * g + (c[0] + spark[i * 2]) * (1 - g);
            ry = ry * g + (c[1] + spark[i * 2 + 1]) * (1 - g);
        }
        out[at] = rx;
        out[at + 1] = ry;
        out[at + 2] = s;
    }

    /** Draws the lights and their tails, in the 1280 x 720 space. */
    void draw(Canvas canvas, long now) {
        if (alpha <= 0.01f) return;
        long wall = System.currentTimeMillis();
        float sq = squeeze(now);
        for (int k = 0; k <= TRAIL; k++) {
            ringAt(wall - k * TRAIL_STEP_MS);
            for (int i = 0; i < N; i++) project(i, now - k * TRAIL_STEP_MS, sq, screen, (k * N + i) * 3);
        }
        float tails = trails * alpha * gather;
        if (tails > 0.01f) {
            trailPaint.setStrokeWidth(2.2f);
            for (int i = 0; i < N; i++) {
                for (int k = 0; k < TRAIL; k++) {
                    int p0 = (k * N + i) * 3, p1 = ((k + 1) * N + i) * 3;
                    float fade = 1 - k / (float) TRAIL;
                    trailPaint.setColor(Color.argb(Math.round(150 * fade * fade * tails), 40, 110, 255));
                    canvas.drawLine(screen[p0], screen[p0 + 1], screen[p1], screen[p1 + 1], trailPaint);
                }
            }
        }
        glowPaint.setAlpha(Math.round(255 * alpha));
        float half = glow.getWidth() / 2f;
        for (int i = 0; i < N; i++) {
            int p0 = i * 3;
            float s = screen[p0 + 2] * (0.55f + 0.45f * gather);
            canvas.save();
            canvas.translate(screen[p0], screen[p0 + 1]);
            canvas.scale(s * 0.62f, s * 0.62f);
            canvas.drawBitmap(glow, -half, -half, glowPaint);
            canvas.restore();
        }
    }

    /** A light: a white core in a cyan halo that fades into deep blue (the recreation's three shadows). */
    private static Bitmap glowSprite() {
        int size = 128;
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float r = size / 2f;
        p.setShader(new RadialGradient(r, r, r,
                new int[] {Color.argb(255, 255, 255, 255), Color.argb(255, 225, 245, 255), Color.argb(170, 40, 190, 255),
                        Color.argb(70, 0, 85, 255), Color.argb(0, 0, 60, 255)},
                new float[] {0, 0.14f, 0.26f, 0.5f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(r, r, r, p);
        return b;
    }

    // ---------------------------------------------------------------- matrices

    private static float[] rz(double t) { return Solid.rotZ((float) t); }

    private static float[] rx(double t) { return Solid.rotX((float) t); }

    private static void set(float[] dst, float[] src) { System.arraycopy(src, 0, dst, 0, 9); }

    private static void mul(float[] x, float[] y, float[] out) {
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                out[i * 3 + j] = x[i * 3] * y[j] + x[i * 3 + 1] * y[3 + j] + x[i * 3 + 2] * y[6 + j];
    }
}
