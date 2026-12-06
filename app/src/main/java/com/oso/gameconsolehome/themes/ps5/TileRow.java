package com.oso.gameconsolehome.themes.ps5;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * The home's row of rounded square tiles: the selected one large with the focus ring, the rest small, the
 * row gliding on a spring as the selection moves. Measured from the console's 1080p picture.
 */
final class TileRow {
    static final float TOP = 126, SMALL = 106, BIG = 168, SEL_X = 171;
    /** Between small tiles, and either side of the selected one. */
    private static final float GAP = 8, SEL_GAP = 17;
    private static final float RADIUS = 0.115f;
    /**
     * The entrance after the boot, on the boot's clock (seconds), fitted frame by frame to the 2020 reveal: the
     * row comes in as one line of small tiles, lower down, sliding in on a spring; each tile appears small and
     * grows with its own age, later ones later; then the line lifts into place as the first game grows.
     */
    private static final float LINE_X = 86, LINE_TOP = 157;
    private static final float SLIDE_AT = 10.5f, SLIDE_A = 299, SLIDE_B = 519, SLIDE_W = 9.14f;
    private static final float APPEAR_AT = 10.33f, APPEAR_STEP = 0.0075f, APPEAR_STEP2 = 0.00375f, APPEAR_LAST = 10.95f;
    private static final float APPEAR_SIZE = 0.24f, GROW_TAU = 0.16f, FADE_IN = 0.08f;
    static final float LIFT_AT = 11.15f;
    /** Dark tile under an icon. */
    private static final int PLATE = Color.argb(215, 28, 28, 31);

    private final Ps5Ui ui;
    private final AssetManager assets;
    private final Executor worker;
    private final Runnable redraw;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Bitmap> art = new HashMap<>();
    private final Map<Bitmap, BitmapShader> shaders = new HashMap<>();
    private final Paint plate = new Paint(Paint.ANTI_ALIAS_FLAG),
            picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();
    private final RectF r = new RectF();
    /** The selection as a position along the row: fractional while gliding between tiles. */
    private final Spring scroll = new Spring(Spring.ROW);
    private List<Ps5Model.Item> items;
    private int selected;
    private float[] x = new float[0], size = new float[0];

    TileRow(Ps5Ui ui, AssetManager assets, Executor worker, Runnable redraw) {
        this.ui = ui;
        this.assets = assets;
        this.worker = worker;
        this.redraw = redraw;
        plate.setColor(PLATE);
    }

    /** Shows these tiles with one selected, at once. */
    void set(List<Ps5Model.Item> items, int selected) {
        this.items = items;
        this.selected = selected;
        x = new float[items.size()];
        size = new float[items.size()];
        for (Ps5Model.Item it : items) loadArt(it);
        scroll.set(selected);
    }

    /** Moves the selection, the row gliding there from wherever it is now. */
    void select(int i) {
        if (i == selected) return;
        selected = i;
        scroll.to(i);
        redraw.run();
    }

    boolean animating() { return scroll.moving(); }

    /** Where the selected tile's name starts, right of it. */
    float labelX() { return SEL_X + BIG + SEL_GAP; }

    /**
     * Lays the row out for a selection position s: tiles within one step of it are partly grown, and the
     * point s's fraction of the way across its tile's step sits where the selected tile does.
     */
    private void layout(float s) {
        int n = items.size(), k = Math.max(0, Math.min(n - 1, (int) Math.floor(s)));
        float f = s - k;
        for (int j = 0; j < n; j++) size[j] = SMALL + (BIG - SMALL) * Math.max(0, 1 - Math.abs(j - s));
        x[k] = SEL_X - f * (size[k] + gap(k, s));
        for (int j = k + 1; j < n; j++) x[j] = x[j - 1] + size[j - 1] + gap(j - 1, s);
        for (int j = k - 1; j >= 0; j--) x[j] = x[j + 1] - gap(j, s) - size[j];
    }

    /** The space between tile j and the next: wider beside the selected tile. */
    private static float gap(int j, float s) {
        float near = Math.max(0, 1 - Math.min(Math.abs(j - s), Math.abs(j + 1 - s)));
        return GAP + (SEL_GAP - GAP) * near;
    }

    /**
     * Draws the row. t is the boot's clock while the entrance plays, else negative; ring shows the focus
     * ring on the selected tile.
     */
    void draw(Canvas c, long now, float t, boolean ring, float alpha) {
        if (items == null || items.isEmpty()) return;
        scroll.step(now);
        layout(scroll.value);
        boolean entering = t >= 0;
        float slide = 0, lift = 1;
        if (entering) {
            if (t < APPEAR_AT) return;
            float d = t - SLIDE_AT;
            slide = (SLIDE_A + SLIDE_B * d) * (float) Math.exp(-SLIDE_W * d);
            lift = Spring.fromRest(t - LIFT_AT, Spring.ROW);
        }
        float ringAlpha = entering ? Boot.clamp((lift - 0.35f) / 0.3f, 0, 1) : 1;
        for (int i = 0; i < items.size(); i++) {
            float left = x[i], top = TOP, s = size[i], a = alpha;
            if (entering) {
                float age = t - appearAt(i);
                if (age < 0) continue;
                left = Boot.lerp(LINE_X + i * (SMALL + GAP) + slide, left, lift);
                top = Boot.lerp(LINE_TOP, TOP, lift);
                s = Boot.lerp(SMALL, s, lift);
                float k = 1 - (1 - APPEAR_SIZE) * (float) Math.exp(-age / GROW_TAU);
                left += s * (1 - k) / 2;
                top += s * (1 - k) / 2;
                s *= k;
                a *= Boot.clamp(age / FADE_IN, 0, 1);
            }
            if (left > Ps5View.W || left + s < 0 || a <= 0) continue;
            tile(c, items.get(i), left, top, s, a);
            if (ring && i == selected) ui.ring(c, left, top, left + s, top + s, s * RADIUS, a * ringAlpha);
        }
    }

    /** When tile i first shows in the entrance: the stagger widens along the row, as the slide slows. */
    private static float appearAt(int i) {
        return Math.min(APPEAR_LAST, APPEAR_AT + APPEAR_STEP * i + APPEAR_STEP2 * i * i);
    }

    private void tile(Canvas c, Ps5Model.Item it, float left, float top, float s, float alpha) {
        float radius = s * RADIUS;
        r.set(left, top, left + s, top + s);
        Bitmap b = art.get(it.key);
        if (b != null) {
            picture(c, b, r, radius, alpha);
            return;
        }
        plate.setAlpha(Math.round(Color.alpha(PLATE) * alpha));
        c.drawRoundRect(r, radius, radius, plate);
        float cx = left + s / 2, cy = top + s / 2, k = s / SMALL;
        switch (it.kind) {
            case EXPLORE: ui.compass(c, cx, cy, 52 * k, Color.WHITE, alpha); break;
            case LIBRARY: ui.library(c, cx, cy, k, Color.WHITE, alpha); break;
            case INPUT:
            case LIVE_TV: ui.tv(c, cx, cy, 54 * k, Color.WHITE, alpha); break;
            default:
                if (it.icon != null) {
                    float inset = s * 0.12f;
                    r.inset(inset, inset);
                    picture(c, it.icon, r, radius * 0.6f, alpha);
                }
        }
    }

    /** A bitmap filling a rounded rectangle, through a shader so the corners are cut cleanly. */
    private void picture(Canvas c, Bitmap b, RectF dst, float radius, float alpha) {
        BitmapShader sh = shaders.get(b);
        if (sh == null) {
            sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            shaders.put(b, sh);
        }
        float s = Math.max(dst.width() / b.getWidth(), dst.height() / b.getHeight());
        matrix.setScale(s, s);
        matrix.postTranslate(dst.centerX() - b.getWidth() * s / 2, dst.centerY() - b.getHeight() * s / 2);
        sh.setLocalMatrix(matrix);
        picture.setShader(sh);
        picture.setAlpha(Math.round(255 * alpha));
        c.drawRoundRect(dst, radius, radius, picture);
        picture.setShader(null);
    }

    /** The art pack's square tile for an item, decoded off the main thread; until then its icon shows. */
    private void loadArt(Ps5Model.Item it) {
        if (art.containsKey(it.key)) return;
        art.put(it.key, null);
        String path = Hero.ART + Hero.safe(it.key) + "/tile.png";
        worker.execute(() -> {
            Bitmap b = null;
            try (InputStream in = assets.open(path)) {
                b = BitmapFactory.decodeStream(in);
            } catch (IOException ignored) {
                // no tile in the pack: the icon stands in
            }
            if (b == null) return;
            Bitmap done = b;
            main.post(() -> {
                art.put(it.key, done);
                redraw.run();
            });
        });
    }
}
