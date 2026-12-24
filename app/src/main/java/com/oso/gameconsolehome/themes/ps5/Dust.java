package com.oso.gameconsolehome.themes.ps5;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * A layer of dust for the boot: specks and motes drifting, each a sprite in additive light. Drawn grouped by
 * colour so the GPU can batch them.
 */
final class Dust {
    /** Where a speck's light comes from: 1 in the brightest beam, 0 in the dark. */
    interface Light {
        float at(float x, float y);
    }

    private static final class Speck {
        float x, y, vx, vy, radius, stretch, angle, bright, phase;
        int tint;
        Bitmap sprite;
    }

    private final List<Speck> specks = new ArrayList<>();
    private final List<ColorFilter> tints = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final RectF dst = new RectF();
    private final Random random;
    private Speck[] drawn;

    Dust(long seed) {
        random = new Random(seed);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
    }

    /** Where specks are put, as a fraction of the screen: x and y from 0 to 1. */
    interface Place {
        void at(Random r, float[] out);
    }

    /**
     * Scatters count specks of a colour: radius (of the sprite, px) and brightness each between their bounds,
     * drifting at up to speed px/s, and a share of them streaked (long as 1.5 to 2.1 widths, at any angle).
     */
    Dust add(int count, Place place, Bitmap sprite, int colour, float rMin, float rMax, float bMin, float bMax, float speed, float streaked) {
        int tint = tints.size();
        tints.add(new LightingColorFilter(colour, 0));
        float[] p = new float[2];
        for (int i = 0; i < count; i++) {
            Speck s = new Speck();
            place.at(random, p);
            s.x = p[0] * Boot.W;
            s.y = p[1] * Boot.H;
            double heading = random.nextFloat() * Math.PI * 2;
            float v = speed * (0.25f + 0.75f * random.nextFloat());
            s.vx = (float) Math.cos(heading) * v;
            s.vy = (float) Math.sin(heading) * v;
            s.radius = rMin + random.nextFloat() * (rMax - rMin);
            s.bright = bMin + random.nextFloat() * (bMax - bMin);
            s.stretch = random.nextFloat() < streaked ? 1.5f + random.nextFloat() * 0.6f : 1;
            s.angle = random.nextFloat() * 180;
            s.phase = random.nextFloat() * 6.28f;
            s.tint = tint;
            s.sprite = sprite;
            specks.add(s);
        }
        drawn = null;
        return this;
    }

    /**
     * Draws the layer s seconds into its drift. Out of focus by blur (1 is sharp), each speck grows by it and
     * spreads its light thinner. Where light is given, specks show by how lit they stand, by lightMix.
     */
    void draw(Canvas c, float s, float blur, float alpha, Light light, float lightMix) {
        if (alpha <= 0) return;
        if (drawn == null) {
            drawn = specks.toArray(new Speck[0]);
            Arrays.sort(drawn, (a, b) -> a.tint - b.tint);
        }
        int tint = -1;
        float spread = alpha / (blur * blur);
        for (Speck m : drawn) {
            float x = wrap(m.x + m.vx * s, Boot.W), y = wrap(m.y + m.vy * s, Boot.H);
            float twinkle = 0.8f + 0.2f * (float) Math.sin(m.phase + s * 2.1f);
            float lit = light == null ? 1 : Boot.lerp(1, 0.2f + 1.6f * light.at(x, y), lightMix);
            float a = m.bright * twinkle * spread * Boot.clamp(lit, 0, 1.2f);
            if (a <= 0.01f) continue;
            if (m.tint != tint) paint.setColorFilter(tints.get(tint = m.tint));
            paint.setAlpha(Math.round(255 * Boot.clamp(a, 0, 1)));
            float r = m.radius * blur, l = r * (blur > 1.5f ? 1 : m.stretch);
            dst.set(x - l, y - r, x + l, y + r);
            if (l == r) {
                c.drawBitmap(m.sprite, null, dst, paint);
            } else {
                c.save();
                c.rotate(m.angle, x, y);
                c.drawBitmap(m.sprite, null, dst, paint);
                c.restore();
            }
        }
    }

    /** A soft white dot of size px, its light falling off as a gaussian. */
    static Bitmap soft(int size) {
        return dot(size, d -> (float) Math.exp(-d * d * 5.5f) * Boot.clamp((1 - d) / 0.1f, 0, 1));
    }

    /** A flat white disc of size px, its rim softened over the given share of its radius. */
    static Bitmap disc(int size, float rim) {
        return dot(size, d -> smooth(Boot.clamp((1 - d) / rim, 0, 1)));
    }

    private interface Profile {
        /** Opacity at d, the distance from the centre as a share of the radius. */
        float at(float d);
    }

    private static Bitmap dot(int size, Profile profile) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        float h = size / 2f;
        int[] px = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float d = (float) Math.hypot(x + 0.5f - h, y + 0.5f - h) / h;
                px[y * size + x] = Color.argb(Math.round(255 * profile.at(d)), 255, 255, 255);
            }
        }
        b.setPixels(px, 0, size, 0, 0, size, size);
        return b;
    }

    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    private static float wrap(float v, float span) {
        v %= span;
        return v < 0 ? v + span : v;
    }
}
