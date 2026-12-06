package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;

/**
 * An app's picture on Gran Turismo's turntable, turning as the game's cars do on Machine Selection and the
 * Information screens: in perspective, seen from a little above, with a soft shadow and (on Machine Selection)
 * its reflection in the floor. Measured on the game: a turn every 16 s or so (22.5 degrees a second), a new car
 * starting three-quarter on.
 *
 * The picture is given depth by stacking it in thin layers through its thickness, the outer ones in full
 * colour and the inner ones darker, so its edge follows its own outline: an opaque icon becomes a solid tile, a
 * transparent one an extruded badge, and it never vanishes edge-on. From behind it reads the right way round.
 */
final class Turntable {
    /** How fast it turns, where a new picture starts, how far above the camera looks down from, its distance. */
    static final float DEGREES_PER_SECOND = 22.5f, START = -35, TILT = 12, DISTANCE = 1500;
    /** Layers per layout pixel of thickness: enough that the edge reads as solid. */
    private static final float LAYERS_PER_PX = 0.8f;

    private final float[] src = new float[8], dst = new float[8], p = new float[3];
    private final Matrix map = new Matrix();
    private final Paint layer = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG), fade = new Paint();
    private float fadeFor = -1;
    private final Rect visible = new Rect();
    private Bitmap visibleOf;
    // the pose of the picture being drawn
    private float w, h, d, cosYaw, sinYaw, cosTilt, sinTilt, cx, top;

    Turntable() {
        fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    /** The turn, in degrees, a picture shown since `since` has reached at `now`. */
    static float angle(long since, long now) {
        return START + (now - since) * DEGREES_PER_SECOND / 1000f;
    }

    /**
     * Draws b, fitted within maxW x maxH, turned by degrees, standing on the floor at (cx, floorY). depth is how
     * thick it is, as a share of its width (an icon is a chunky tile, a banner a thin card). reflect adds its
     * reflection below the floor, reaching down reflectH.
     */
    void draw(Canvas c, Bitmap b, float cx, float floorY, float maxW, float maxH, float depth, float degrees, boolean reflect, float reflectH) {
        Rect r = visible(b);
        float s = Math.min(maxW / r.width(), maxH / r.height());
        pose(r.width() * s, r.height() * s, Math.max(6, r.width() * s * depth), degrees, cx, floorY);
        // a soft shadow where it stands
        float spread = w * 0.55f;
        shadow.setShader(new RadialGradient(cx, floorY, spread, Color.argb(150, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        c.save();
        c.scale(1, 0.18f, cx, floorY);
        c.drawCircle(cx, floorY, spread, shadow);
        c.restore();
        if (reflect) {
            // the floor mirrors it: the picture turned upside down below the floor in 3D, seen by the same
            // camera, at half strength near the floor and fading out. It meets the picture along its bottom
            // edge, which recedes above the floor line as it turns, so it starts from the footprint's far side.
            float from = footTop();
            int saved = c.saveLayer(cx - maxW, from, cx + maxW, floorY + reflectH, null);
            c.clipRect(cx - maxW, from, cx + maxW, floorY + reflectH);
            layers(c, b, true);
            if (reflectH != fadeFor) {
                fadeFor = reflectH;
                fade.setShader(new LinearGradient(0, floorY, 0, floorY + reflectH, Color.argb(150, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP));
            }
            c.drawRect(cx - maxW, from, cx + maxW, floorY + reflectH, fade);
            c.restoreToCount(saved);
        }
        layers(c, b, false);
    }

    private void pose(float w, float h, float d, float degrees, float cx, float floorY) {
        this.w = w;
        this.h = h;
        this.d = d;
        this.cx = cx;
        double yaw = Math.toRadians(degrees), tilt = Math.toRadians(TILT);
        cosYaw = (float) Math.cos(yaw);
        sinYaw = (float) Math.sin(yaw);
        cosTilt = (float) Math.cos(tilt);
        sinTilt = (float) Math.sin(tilt);
        // its foot (the bottom edge's middle) stands on the floor line
        top = 0;
        project(0, h / 2, 0);
        top = floorY - p[1];
    }

    /** The highest point on screen of where the picture meets the floor. */
    private float footTop() {
        float min = Float.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            project(i < 2 ? -w / 2 : w / 2, h / 2, i % 2 == 0 ? -d / 2 : d / 2);
            min = Math.min(min, p[1]);
        }
        return min;
    }

    /** A point of the picture (x right, y down, z away, from its centre) on screen, into p. */
    private void project(float x, float y, float z) {
        float x1 = x * cosYaw + z * sinYaw, z1 = -x * sinYaw + z * cosYaw;
        float y2 = y * cosTilt - z1 * sinTilt, z2 = y * sinTilt + z1 * cosTilt;
        float k = DISTANCE / (DISTANCE + z2);
        p[0] = cx + x1 * k;
        p[1] = top + y2 * k;
        p[2] = z2;
    }

    /**
     * The picture's layers, the far side first; the nearest in full light, the rest as its dark edge. mirrored
     * draws its reflection: the same layers turned over about the floor (y = h/2) before the camera sees them.
     */
    private void layers(Canvas c, Bitmap b, boolean mirrored) {
        float top = mirrored ? 1.5f * h : -h / 2, bottom = h / 2;
        // which side faces us: the front (z = -d/2) when the turned normal points at the camera
        boolean frontFacing = cosYaw >= 0;
        int n = Math.max(2, Math.round(d * LAYERS_PER_PX));
        float faceLight = 0.5f + 0.5f * Math.abs(cosYaw), edgeLight = 0.25f + 0.3f * Math.abs(sinYaw);
        // seen from behind, the picture is flipped so it reads the right way round
        boolean flip = !frontFacing;
        Rect r = visible(b);
        src[0] = flip ? r.right : r.left; src[1] = r.top;
        src[2] = flip ? r.left : r.right; src[3] = r.top;
        src[4] = flip ? r.left : r.right; src[5] = r.bottom;
        src[6] = flip ? r.right : r.left; src[7] = r.bottom;
        int lastLight = -1;
        for (int i = 0; i < n; i++) {
            // far to near
            float t = i / (float) (n - 1);
            float z = (frontFacing ? 0.5f - t : t - 0.5f) * d;
            corner(0, -w / 2, top, z);
            corner(1, w / 2, top, z);
            corner(2, w / 2, bottom, z);
            corner(3, -w / 2, bottom, z);
            if (!map.setPolyToPoly(src, 0, dst, 0, 4)) continue;
            boolean outer = i == 0 || i == n - 1;
            int v = Math.round(255 * (outer && i == n - 1 ? faceLight : edgeLight));
            if (v != lastLight) {
                layer.setColorFilter(new LightingColorFilter(Color.rgb(v, v, v), 0));
                lastLight = v;
            }
            c.save();
            c.concat(map);
            c.drawBitmap(b, 0, 0, layer);
            c.restore();
        }
    }

    /**
     * The part of the picture that shows (inside its transparent margins), so it stands on its visible
     * bottom edge rather than floating above the floor by its padding. Worked out once per picture.
     */
    private Rect visible(Bitmap b) {
        if (b == visibleOf) return visible;
        visibleOf = b;
        int w = b.getWidth(), h = b.getHeight(), step = Math.max(1, Math.max(w, h) / 128);
        int left = w, top = h, right = -1, bottom = -1;
        for (int y = 0; y < h; y += step) {
            for (int x = 0; x < w; x += step) {
                if (Color.alpha(b.getPixel(x, y)) > 128) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        if (right < 0) visible.set(0, 0, w, h);
        else visible.set(left, top, Math.min(w, right + step), Math.min(h, bottom + step));
        return visible;
    }

    private void corner(int k, float x, float y, float z) {
        project(x, y, z);
        dst[k * 2] = p[0];
        dst[k * 2 + 1] = p[1];
    }
}
