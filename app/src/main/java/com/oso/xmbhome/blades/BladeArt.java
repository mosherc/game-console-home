package com.oso.xmbhome.blades;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * The blades' artwork, from DashX360 by zivvoz (github.com/ZivvoZ/dashx360, Assets/Blades): for each open
 * blade, every blade's tab and the silver runners at the screen's edges, as 1920 x 1080 layers (cropped
 * to what's visible, with their offsets in assets/blades/art/layers.json); the header and footer masks
 * of each open blade; and the startup shutters. Also the open blade's moving backdrop, after DashX360's
 * BladeAmbientTexture. Bitmaps load when first drawn.
 */
final class BladeArt {
    static final float W = 1920, H = 1080;
    /** The blades, left to right, as the artwork names them. */
    static final String[] ORDER = {"marketplace", "live", "games", "media", "system"};
    /** Each open blade's body, under the side artwork (DashX360's BladeShellGeometry, BodyLeft - 112). */
    private static final int[][] BODY = {{20, 1518}, {72, 1584}, {146, 1644}, {260, 1715}, {272, 1784}};
    /** Where each open blade's text column starts and ends (the shell's body edges). */
    private static final int[][] SHELL = {{132, 1518}, {184, 1584}, {258, 1644}, {372, 1715}, {384, 1784}};

    static final class Layer {
        final String file;
        final int x, y;
        Bitmap bitmap;

        Layer(String file, JSONArray box) {
            this.file = file;
            x = box.optInt(0);
            y = box.optInt(1);
        }
    }

    private final Context context;
    private final Map<String, Layer> layers = new HashMap<>();

    BladeArt(Context c) {
        context = c.getApplicationContext();
        try (InputStream in = context.getAssets().open("blades/art/layers.json")) {
            JSONObject man = new JSONObject(read(in));
            JSONObject states = man.getJSONObject("states");
            for (String s : ORDER) {
                JSONObject st = states.getJSONObject(s);
                for (String k : ORDER) put(s + "/" + k, s + "_" + k, st.optJSONArray(k));
                put(s + "/left", s + "_runnerL", st.optJSONArray("left"));
                put(s + "/right", s + "_runnerR", st.optJSONArray("right"));
                JSONObject ov = man.getJSONObject("overlays").getJSONObject(s);
                put(s + "/top", "ov_" + s + "_top", ov.optJSONArray("top"));
                put(s + "/bottom", "ov_" + s + "_bottom", ov.optJSONArray("bottom"));
            }
            JSONObject boot = man.getJSONObject("startup");
            put("boot/left", "boot_runnerL", boot.optJSONArray("left"));
            put("boot/right", "boot_runnerR", boot.optJSONArray("right"));
        } catch (Exception e) {
            Log.w("BladeArt", "can't read the blades' layer list", e);
        }
    }

    private void put(String key, String file, JSONArray box) {
        if (box != null) layers.put(key, new Layer(file, box));
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        return out.toString(StandardCharsets.UTF_8.name());
    }

    static int index(String id) {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i].equals(id)) return i;
        return 1;
    }

    /**
     * Decodes, on a background thread, what the startup and one open blade draw, so their first frames
     * don't stall on it.
     */
    void preload(int state) {
        String s = ORDER[state];
        new Thread(() -> {
            for (String k : new String[] {"boot/left", "boot/right", s + "/left", s + "/right", s + "/top", s + "/bottom"}) layer(k);
            for (String k : ORDER) layer(s + "/" + k);
        }, "BladeArt preload").start();
    }

    /** A layer with its bitmap loaded; null when the artwork lacks it. Masks come back as alpha only. */
    synchronized Layer layer(String key) {
        Layer l = layers.get(key);
        if (l == null) return null;
        if (l.bitmap == null) {
            try (InputStream in = context.getAssets().open("blades/art/" + l.file + ".webp")) {
                Bitmap b = BitmapFactory.decodeStream(in);
                if (b != null && (key.endsWith("/top") || key.endsWith("/bottom"))) {
                    Bitmap mask = b.extractAlpha();
                    b.recycle();
                    b = mask;
                }
                l.bitmap = b;
            } catch (IOException e) {
                Log.w("BladeArt", "missing " + l.file, e);
                layers.remove(key);
                return null;
            }
        }
        return l.bitmap != null ? l : null;
    }

    static float bodyLeft(int state) { return BODY[state][0]; }

    static float bodyRight(int state) { return BODY[state][1]; }

    static float shellLeft(int state) { return SHELL[state][0]; }

    static float shellRight(int state) { return SHELL[state][1]; }

    // ---------------------------------------------------------------- the moving backdrop

    private static final int TW = 160, TH = 90;
    /** How far apart the backdrop's frames are; the frames between are crossfaded. */
    private static final long STEP_MS = 66;
    private final int[] pixels = new int[TW * TH];
    private final float[] columnWave = new float[TW];
    /** Two frames of the backdrop, at steps {@code step} and {@code step + 1}. */
    private Bitmap ambientA, ambientB;
    private int ambientColor;
    private long step = Long.MIN_VALUE;

    /**
     * Soft rings drifting around the middle of the open blade, stretched over {@code box}. The texture is
     * small and computed only every {@link #STEP_MS} (it moves slowly); in between, the two nearest frames
     * are crossfaded, so it moves smoothly at the display's rate.
     */
    void drawAmbient(Canvas canvas, RectF box, Paint paint, int color, long nowMs, int alpha) {
        long k = Math.floorDiv(nowMs, STEP_MS);
        if (ambientA == null) {
            ambientA = Bitmap.createBitmap(TW, TH, Bitmap.Config.ARGB_8888);
            ambientB = Bitmap.createBitmap(TW, TH, Bitmap.Config.ARGB_8888);
        }
        if (color != ambientColor || k != step) {
            if (color == ambientColor && k == step + 1) {
                Bitmap t = ambientA;
                ambientA = ambientB;
                ambientB = t;
            } else {
                render(ambientA, color, k * STEP_MS);
            }
            render(ambientB, color, (k + 1) * STEP_MS);
            ambientColor = color;
            step = k;
        }
        float f = (nowMs - k * STEP_MS) / (float) STEP_MS;
        paint.setAlpha(alpha);
        canvas.drawBitmap(ambientA, null, box, paint);
        paint.setAlpha(Math.round(alpha * f));
        canvas.drawBitmap(ambientB, null, box, paint);
        paint.setAlpha(255);
    }

    private void render(Bitmap into, int color, long nowMs) {
        double phase = nowMs / 1000.0 * 0.8;
        double drift = 0.11 * Math.cos(phase * 0.73);
        for (int x = 0; x < TW; x++) columnWave[x] = (float) (0.12 * Math.sin((x / (TW - 1.0) - 0.51) * 6.2 + phase * 0.6));
        float r0 = Color.red(color), g0 = Color.green(color), b0 = Color.blue(color);
        for (int y = 0; y < TH; y++) {
            double v = (y / (TH - 1.0) - 0.49) * 1.7;
            double warp = 0.14 * Math.sin(v * 3 + phase), b = v + drift;
            for (int x = 0; x < TW; x++) {
                double u = (x / (TW - 1.0) - 0.51) * 2;
                double a = u + warp;
                double radius = Math.sqrt(a * a * 0.83 + b * b);
                double band = (radius - 0.65 - columnWave[x]) * 4.2;
                double ribbon = Math.exp(-band * band);
                // gentler than DashX360's: the dashboard's rings are a faint shimmer, not a stripe
                double light = 0.9 + ribbon * 0.24 + Math.sin(u * 3.4 + v * 2.8 + phase * 0.8) * 0.05
                        + Math.sin(radius * 9 - phase) * 0.03;
                int rr = clamp(r0 * light + ribbon * 10), gg = clamp(g0 * light + ribbon * 14), bb = clamp(b0 * light + ribbon * 4);
                pixels[y * TW + x] = 0xFF000000 | (rr << 16) | (gg << 8) | bb;
            }
        }
        into.setPixels(pixels, 0, TW, 0, 0, TW, TH);
    }

    private static int clamp(double v) { return (int) Math.max(0, Math.min(255, Math.round(v))); }
}
