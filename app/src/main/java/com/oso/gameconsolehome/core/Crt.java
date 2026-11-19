package com.oso.gameconsolehome.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;

/**
 * A console's picture as a TV of its day showed it: over the screen, one dark scanline for every row of the
 * console's own picture (448 for a PS2 menu, 240 for most PS1 games), a faint red-green-blue stripe, darker
 * corners and a flicker. The rows don't land on whole TV pixels (2.41 a row for 448 at 1080), so each line is
 * placed where it falls and shared between the TV rows it straddles, which keeps them evenly spaced.
 */
public final class Crt extends FrameLayout {
    /** A scanline's darkness and its share of a row. */
    private static final float LINE_ALPHA = 0.62f, LINE = 0.4f;
    private final Lines lines;

    public Crt(Context c, View screen, int rows) {
        super(c);
        lines = new Lines(c, rows);
        addView(screen, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(lines, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    /** Turns the tube's glass (scanlines, stripe, corners, flicker) on or off. */
    public void setScanlines(boolean on) { lines.setVisibility(on ? VISIBLE : GONE); }

    /** The console's picture changed height (a PS1 game after the 480-line boot screen). */
    public void setRows(int rows) { lines.setRows(rows); }

    /** The tube's glass, at the TV's own resolution. */
    private static final class Lines extends View {
        private final Paint scan = new Paint(), mask = new Paint(), vignette = new Paint(), flicker = new Paint();
        private long flickerAt;
        private int rows;

        Lines(Context c, int rows) {
            super(c);
            this.rows = rows;
            flicker.setColor(Color.rgb(18, 16, 16));
            int[] stripe = {Color.argb(26, 255, 0, 0), Color.argb(12, 0, 255, 0), Color.argb(26, 0, 0, 255)};
            mask.setShader(new BitmapShader(Bitmap.createBitmap(stripe, 3, 1, Bitmap.Config.ARGB_8888),
                    Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        }

        void setRows(int rows) {
            if (rows == this.rows) return;
            this.rows = rows;
            if (getHeight() > 0) scanlines(getHeight());
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            if (w <= 0 || h <= 0) return;
            vignette.setShader(new RadialGradient(w / 2f, h / 2f, (float) Math.hypot(w / 2f, h / 2f),
                    new int[] {0, 0, Color.argb(120, 0, 0, 0)}, new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP));
            scanlines(h);
        }

        /** One TV-pixel column holding every line, repeated across the screen. */
        private void scanlines(int h) {
            float row = h / (float) rows, band = row * LINE;
            float[] cover = new float[h];
            for (int i = 1; i <= rows; i++) {
                float end = i * row, start = end - band;
                for (int y = (int) start; y < Math.min(h, (int) Math.ceil(end)); y++) {
                    cover[y] += Math.max(0, Math.min(y + 1, end) - Math.max(y, start));
                }
            }
            int[] px = new int[h];
            for (int y = 0; y < h; y++) px[y] = Color.argb(Math.round(255 * LINE_ALPHA * Math.min(1, cover[y])), 0, 0, 0);
            scan.setShader(new BitmapShader(Bitmap.createBitmap(px, 1, h, Bitmap.Config.ARGB_8888),
                    Shader.TileMode.REPEAT, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            c.drawRect(0, 0, w, h, mask);
            c.drawRect(0, 0, w, h, scan);
            c.drawRect(0, 0, w, h, vignette);
            long now = SystemClock.uptimeMillis();
            if (now - flickerAt > 150) {
                flickerAt = now;
                flicker.setAlpha(5 + (int) (now / 150 % 4) * 3);
            }
            c.drawRect(0, 0, w, h, flicker);
            postInvalidateDelayed(150);
        }
    }
}
