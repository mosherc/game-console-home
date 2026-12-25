package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * The PS4's background: a blue that's brightest at the top left, with broad translucent ribbons drifting across
 * it, each a lighter band and a deeper one either side of a thin pale edge. The blues are read off the console's
 * picture; the ribbons are a texture bent along a slowly wandering arc, which costs the TV two small meshes a frame.
 */
final class Waves {
    /** Green and blue (red is nil) across the screen at 7 places and down it at 6: the home, then the welcome screen. */
    private static final float[] COLUMNS = {20, 400, 700, 1000, 1300, 1600, 1900}, ROWS = {30, 170, 450, 660, 860, 1060};
    private static final int[][] HOME_G = {{60, 64, 60, 54, 49, 47, 47}, {57, 60, 57, 49, 43, 40, 39}, {45, 50, 47, 40, 33, 28, 28},
            {39, 42, 39, 33, 27, 24, 23}, {34, 34, 34, 29, 26, 24, 24}, {30, 31, 30, 27, 24, 22, 22}};
    private static final int[][] HOME_B = {{196, 202, 196, 183, 171, 168, 168}, {193, 198, 193, 177, 164, 160, 159}, {177, 187, 179, 163, 149, 143, 143},
            {172, 179, 172, 158, 149, 145, 144}, {170, 173, 170, 162, 152, 149, 149}, {170, 173, 170, 165, 160, 157, 157}};
    private static final int[][] WELCOME_G = {{96, 97, 95, 88, 83, 80, 79}, {83, 86, 83, 76, 69, 68, 67}, {56, 59, 55, 49, 42, 39, 39},
            {33, 38, 33, 25, 21, 20, 18}, {10, 14, 11, 7, 4, 1, 0}, {0, 0, 0, 0, 0, 0, 0}};
    private static final int[][] WELCOME_B = {{197, 205, 199, 184, 173, 167, 168}, {208, 213, 208, 191, 181, 174, 173}, {212, 221, 212, 198, 181, 179, 177},
            {174, 184, 176, 163, 151, 148, 146}, {111, 120, 114, 104, 98, 92, 90}, {48, 51, 48, 44, 38, 36, 36}};
    private static final int BASE_W = 192, BASE_H = 108;

    /** The ribbon's texture: along it, then across from its outer edge to its inner one. */
    private static final int TEX_W = 64, TEX_H = 256, ALONG = 96, ACROSS = 4;
    private static final float[] STOPS = {0, 0.012f, 0.30f, 0.44f, 0.600f, 0.612f, 0.640f, 0.655f, 0.86f, 1};
    private static final int[] STOP_COLOURS = {Color.argb(0, 0, 112, 255), Color.argb(170, 0, 112, 255), Color.argb(140, 0, 92, 245),
            Color.argb(92, 0, 56, 225), Color.argb(104, 0, 50, 220), Color.argb(0, 90, 190, 250), Color.argb(0, 90, 190, 250),
            Color.argb(140, 0, 16, 220), Color.argb(80, 0, 8, 200), Color.argb(0, 0, 8, 190)};
    /** The pale edge, between the two bands. */
    private static final float EDGE_FROM = 0.606f, EDGE_TO = 0.648f;
    private static final int EDGE = Color.rgb(96, 190, 250);

    /** When the welcome screen is up, in seconds: the ribbons are where the recording has them then. */
    private static final float WELCOME_AT = 10;

    private final Bitmap home, welcome, ribbon;
    private final Paint base = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), band = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF screen = new RectF(0, 0, Ps4View.W, Ps4View.H);
    private final float[] mesh = new float[(ALONG + 1) * (ACROSS + 1) * 2];

    Waves() {
        home = gradient(HOME_G, HOME_B);
        welcome = gradient(WELCOME_G, WELCOME_B);
        ribbon = ribbon();
    }

    /**
     * Draws it at t seconds; light is how far it has come up from black, and hello how much of the welcome
     * screen's darker, more vivid version shows.
     */
    void draw(Canvas c, float t, float light, float hello) {
        c.drawColor(Color.BLACK);
        if (light <= 0) return;
        base.setAlpha(Ps4Ui.alpha(light));
        c.drawBitmap(home, null, screen, base);
        if (hello > 0) {
            base.setAlpha(Ps4Ui.alpha(light * hello));
            c.drawBitmap(welcome, null, screen, base);
        }
        // the ribbons come up later than the blue behind them
        float a = light * light * light, d = t - WELCOME_AT;
        // the near one rises over the foot of the screen, as in the recording's welcome, and roams from there
        ribbon(c, d, 1480 + 420 * sin(d * 0.047f), 1246 + 240 * sin(d * 0.037f), 569 + 170 * sin(d * 0.031f), 1.69f,
                184, 172, 200, a * Ps4Ui.lerp(0.8f, 1, hello));
        // the far one hangs from the top left, crossing the lower right corner
        ribbon(c, d * 0.8f + 40, 420 + 380 * sin(d * 0.041f + 1), -420 + 300 * sin(d * 0.029f), 1560 + 160 * sin(d * 0.053f), 1.1f,
                -8, 106, 230, a * 0.38f * (1 - hello));
    }

    /**
     * One ribbon: a crescent along an ellipse stretched sideways, from an angle through a sweep (degrees), width
     * across at its middle, swelling along it as time passes.
     */
    private void ribbon(Canvas c, float t, float cx, float cy, float reach, float stretch, float from, float sweep, float width, float alpha) {
        if (alpha <= 0) return;
        int n = 0;
        for (int j = 0; j <= ACROSS; j++) {
            for (int i = 0; i <= ALONG; i++) {
                float u = i / (float) ALONG, angle = (float) Math.toRadians(from + sweep * u);
                float radius = reach + 34 * sin(3.1f * u + t * 0.11f) - 34 * sin(1.5f + t * 0.11f);
                float wide = width * (0.1f + 0.9f * sin((float) Math.PI * u)) * (1 + 0.3f * sin(4.4f * u + t * 0.13f));
                float at = radius - wide * j / ACROSS;
                mesh[n++] = cx + stretch * at * (float) Math.cos(angle);
                mesh[n++] = cy + at * (float) Math.sin(angle);
            }
        }
        band.setAlpha(Ps4Ui.alpha(alpha));
        c.drawBitmapMesh(ribbon, ALONG, ACROSS, mesh, 0, null, 0, band);
    }

    private static float sin(float v) { return (float) Math.sin(v); }

    private static Bitmap gradient(int[][] g, int[][] b) {
        int[] px = new int[BASE_W * BASE_H];
        for (int y = 0; y < BASE_H; y++) {
            for (int x = 0; x < BASE_W; x++) {
                float sx = (x + 0.5f) * Ps4View.W / BASE_W, sy = (y + 0.5f) * Ps4View.H / BASE_H;
                px[y * BASE_W + x] = Color.rgb(0, at(g, sx, sy), at(b, sx, sy));
            }
        }
        return Bitmap.createBitmap(px, BASE_W, BASE_H, Bitmap.Config.ARGB_8888);
    }

    /** The grid's value at a point, curving smoothly through its samples. */
    private static int at(int[][] grid, float x, float y) {
        int i = cell(COLUMNS, x), j = cell(ROWS, y);
        float u = (x - COLUMNS[i]) / (COLUMNS[i + 1] - COLUMNS[i]), v = (y - ROWS[j]) / (ROWS[j + 1] - ROWS[j]);
        float[] down = new float[4];
        for (int k = 0; k < 4; k++) {
            int[] row = grid[index(j + k - 1, ROWS.length)];
            down[k] = curve(row[index(i - 1, row.length)], row[i], row[i + 1], row[index(i + 2, row.length)], u);
        }
        return Math.max(0, Math.min(255, Math.round(curve(down[0], down[1], down[2], down[3], v))));
    }

    private static int cell(float[] places, float v) {
        int i = 0;
        while (i < places.length - 2 && v > places[i + 1]) i++;
        return i;
    }

    private static int index(int i, int n) { return Math.max(0, Math.min(n - 1, i)); }

    /** Catmull-Rom between b and c. */
    private static float curve(float a, float b, float c, float d, float t) {
        return b + 0.5f * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)));
    }

    private static Bitmap ribbon() {
        int[] px = new int[TEX_W * TEX_H];
        for (int y = 0; y < TEX_H; y++) {
            float v = y / (TEX_H - 1f);
            int k = 0;
            while (k < STOPS.length - 2 && v > STOPS[k + 1]) k++;
            float p = (v - STOPS[k]) / (STOPS[k + 1] - STOPS[k]);
            float edge = Ps4Ui.clamp(1 - Math.abs(2 * (v - EDGE_FROM) / (EDGE_TO - EDGE_FROM) - 1)) * 2;
            for (int x = 0; x < TEX_W; x++) {
                float ends = Math.min(1, 2.5f * sin((float) Math.PI * x / (TEX_W - 1)));
                int a = STOP_COLOURS[k], b = STOP_COLOURS[k + 1];
                float strength = ends * Ps4Ui.lerp(Color.alpha(a), Color.alpha(b), p);
                int colour = Color.argb(Math.round(strength), Math.round(Ps4Ui.lerp(Color.red(a), Color.red(b), p)),
                        Math.round(Ps4Ui.lerp(Color.green(a), Color.green(b), p)), Math.round(Ps4Ui.lerp(Color.blue(a), Color.blue(b), p)));
                if (edge > 0) colour = over(colour, Math.min(1, edge) * 0.62f * ends);
                px[y * TEX_W + x] = colour;
            }
        }
        return Bitmap.createBitmap(px, TEX_W, TEX_H, Bitmap.Config.ARGB_8888);
    }

    /** The pale edge at a strength, over a band's colour. */
    private static int over(int under, float a) {
        float ua = Color.alpha(under) / 255f * (1 - a), out = a + ua;
        if (out <= 0) return 0;
        return Color.argb(Math.round(255 * out), Math.round((Color.red(EDGE) * a + Color.red(under) * ua) / out),
                Math.round((Color.green(EDGE) * a + Color.green(under) * ua) / out),
                Math.round((Color.blue(EDGE) * a + Color.blue(under) * ua) / out));
    }
}
