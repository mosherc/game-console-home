package com.oso.gameconsolehome.themes.ps2;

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
 * The PS2 picture as a TV of its day showed it: over the screen, one dark scanline for every row of the
 * console's own 448-line picture, a faint red-green-blue stripe, darker corners and a flicker. 448 rows don't
 * land on whole TV pixels (2.41 a row at 1080), so each line is placed where it falls and shared between the TV
 * rows it straddles, which keeps them evenly spaced.
 */
final class Crt extends FrameLayout {
    static final int ROWS = 448;
    /** A scanline's darkness and its share of a row. */
    private static final float LINE_ALPHA = 0.62f, LINE = 0.4f;

    Crt(Context c, View screen) {
        super(c);
        addView(screen, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(new Lines(c), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    /** The tube's glass, at the TV's own resolution. */
    private static final class Lines extends View {
        private final Paint scan = new Paint(), mask = new Paint(), vignette = new Paint(), flicker = new Paint();
        private long flickerAt;

        Lines(Context c) {
            super(c);
            flicker.setColor(Color.rgb(18, 16, 16));
            int[] stripe = {Color.argb(26, 255, 0, 0), Color.argb(12, 0, 255, 0), Color.argb(26, 0, 0, 255)};
            mask.setShader(new BitmapShader(Bitmap.createBitmap(stripe, 3, 1, Bitmap.Config.ARGB_8888),
                    Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            if (w <= 0 || h <= 0) return;
            vignette.setShader(new RadialGradient(w / 2f, h / 2f, (float) Math.hypot(w / 2f, h / 2f),
                    new int[] {0, 0, Color.argb(120, 0, 0, 0)}, new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP));
            // one TV-pixel column holding every line, repeated across the screen
            float row = h / (float) ROWS, band = row * LINE;
            float[] cover = new float[h];
            for (int i = 1; i <= ROWS; i++) {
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
