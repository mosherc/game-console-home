package com.oso.gameconsolehome.themes.blades;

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
        /**
         * For the tabs either side of an open blade's body: the shadow each casts on the body, as an
         * alpha mask placed at (x + shadowX, y); null for other layers.
         */
        Bitmap shadow;
        int shadowX;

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
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inMutable = true;
                Bitmap b = BitmapFactory.decodeStream(in, null, opts);
                if (b != null && (key.endsWith("/top") || key.endsWith("/bottom"))) {
                    Bitmap mask = b.extractAlpha();
                    b.recycle();
                    b = mask;
                }
                l.bitmap = b;
                int side = bodySide(key);
                if (b != null && side != 0) castShadow(l, side > 0);
                if (b != null && b.getConfig() != Bitmap.Config.ALPHA_8) {
                    boolean runner = !key.startsWith("boot/") && (key.endsWith("/left") || key.endsWith("/right"));
                    retone(b, runner, key.endsWith("/right"));
                }
            } catch (IOException e) {
                Log.w("BladeArt", "missing " + l.file, e);
                layers.remove(key);
                return null;
            }
        }
        return l.bitmap != null ? l : null;
    }

    /**
     * Whether a layer is a tab beside an open blade's body: 1 for the open blade's own tab (body to its
     * right), -1 for the next tab or the right runner (body to its left), else 0.
     */
    private static int bodySide(String key) {
        int slash = key.indexOf('/');
        if (slash < 0) return 0;
        String state = key.substring(0, slash), k = key.substring(slash + 1);
        int s = index(state);
        if (!ORDER[s].equals(state)) return 0;
        if (k.equals(state)) return 1;
        boolean last = s == ORDER.length - 1;
        return (!last && k.equals(ORDER[s + 1])) || (last && k.equals("right")) ? -1 : 0;
    }

    /**
     * Replaces the artwork's own black shadow on a tab's body side (a heavy one, from DashX360) with one
     * matched to a console capture, following the tab's edge row by row: from the open blade's tab a thin
     * dark line; from the next tab a longer, softer falloff.
     */
    private static void castShadow(Layer l, boolean toRight) {
        Bitmap b = l.bitmap;
        int w = b.getWidth(), h = b.getHeight(), reach = toRight ? 14 : 24;
        int[] row = new int[w];
        int[] edge = new int[h];
        for (int y = 0; y < h; y++) {
            b.getPixels(row, 0, w, 0, y, w, 1);
            int e = -1;
            if (toRight) {
                for (int x = w - 1; x >= 0; x--) {
                    if ((row[x] >>> 24) > 24 && !black(row[x])) { e = x; break; }
                }
                for (int x = e + 1; x < w; x++) row[x] = 0;
            } else {
                for (int x = 0; x < w; x++) {
                    if ((row[x] >>> 24) > 24 && !black(row[x])) { e = x; break; }
                }
                for (int x = 0; x < e; x++) row[x] = 0;
            }
            b.setPixels(row, 0, w, 0, y, w, 1);
            edge[y] = e;
        }
        int[] out = new int[(w + reach) * h];
        int ox = toRight ? 0 : reach;
        for (int y = 0; y < h; y++) {
            if (edge[y] < 0) continue;
            for (int d = 1; d <= reach; d++) {
                // measured: beside the open tab about 60% black, halving every 4 px; beside the next tab
                // about 75% black at the edge, fading over some 20 px
                double a = toRight ? 0.62 * Math.exp(-(d - 1) / 5.5) : Math.min(0.8, 0.75 * Math.exp(-0.15 * (d - 3)));
                int x = ox + edge[y] + (toRight ? d : -d);
                if (x >= 0 && x < w + reach) out[y * (w + reach) + x] = ((int) Math.round(a * 255)) << 24;
            }
        }
        Bitmap shadow = Bitmap.createBitmap(w + reach, h, Bitmap.Config.ALPHA_8);
        shadow.setPixels(out, 0, w + reach, 0, 0, w + reach, h);
        l.shadow = shadow;
        l.shadowX = -ox;
    }

    /**
     * The tabs' and runners' tones as on the console (DashX360's artwork is contrastier): a curve fitted
     * from the artwork's tones to a capture's (blacks lifted to dark grey, so the labels read grey;
     * highlights eased; mid-tones unchanged). On a runner, the flat, slightly blue grey behind it becomes
     * the console's neutral grey: lighter on the right than the left, darkening toward the bottom.
     */
    private static void retone(Bitmap b, boolean runner, boolean right) {
        int w = b.getWidth(), h = b.getHeight();
        int[] row = new int[w];
        float top = right ? 224 : 189, bottom = right ? 207 : 175;
        for (int y = 0; y < h; y++) {
            b.getPixels(row, 0, w, 0, y, w, 1);
            int v = Math.round(top + (bottom - top) * y / (float) (h - 1));
            int grey = 0xFF000000 | (v << 16) | (v << 8) | v;
            for (int x = 0; x < w; x++) {
                int p = row[x], a = p >>> 24;
                if (a == 0) continue;
                if (runner && a == 255 && Math.abs(((p >> 16) & 255) - 185) <= 2
                        && Math.abs(((p >> 8) & 255) - 190) <= 2 && Math.abs((p & 255) - 194) <= 2) {
                    row[x] = grey;
                } else {
                    row[x] = (a << 24) | (TONE[(p >> 16) & 255] << 16) | (TONE[(p >> 8) & 255] << 8) | TONE[p & 255];
                }
            }
            b.setPixels(row, 0, w, 0, y, w, 1);
        }
    }

    /** The tone curve: artwork level to console level, through measured points. */
    private static final int[] TONE = new int[256];

    static {
        int[][] pts = {{0, 78}, {72, 85}, {98, 112}, {150, 148}, {183, 183}, {217, 205}, {233, 219}, {250, 234}, {255, 237}};
        for (int i = 0; i < 256; i++) {
            int k = 1;
            while (k < pts.length - 1 && i > pts[k][0]) k++;
            float t = (i - pts[k - 1][0]) / (float) (pts[k][0] - pts[k - 1][0]);
            TONE[i] = Math.round(pts[k - 1][1] + (pts[k][1] - pts[k - 1][1]) * Math.max(0, Math.min(1, t)));
        }
    }

    private static boolean black(int argb) {
        return ((argb >> 16) & 255) < 12 && ((argb >> 8) & 255) < 12 && (argb & 255) < 12;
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
