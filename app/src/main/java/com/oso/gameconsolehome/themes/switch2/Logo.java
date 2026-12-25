package com.oso.gameconsolehome.themes.switch2;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

import com.oso.gameconsolehome.core.IconPen;

/** The console's two Joy-Cons, where they stand on its 1080p startup screen. */
final class Logo {
    private static final float L = 642, T = 261, R = 970, B = 589;
    /** Where the gap between them starts and ends. */
    private static final float GAP_L = 801, GAP_R = 832;

    private final Path left, right;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    Logo() {
        left = new IconPen().box(L, T, 1000, B, 82).cut(h -> h.box(GAP_L, 0, 1100, 1080, 0))
                .cut(h -> h.box(669, 289, 1000, 562, 57).cut(k -> k.box(774, 0, 1100, 1080, 0))).oval(693, 328, 755, 390).path;
        right = new IconPen().box(600, T, R, B, 82).cut(h -> h.box(0, 0, GAP_R, 1080, 0).oval(864, 408, 930, 474)).path;
        paint.setColor(Color.WHITE);
    }

    void left(Canvas c, float alpha) { draw(c, left, alpha); }

    void right(Canvas c, float alpha) { draw(c, right, alpha); }

    /** Both, small: centred at (x, y), size high. */
    void mark(Canvas c, float x, float y, float size, float alpha) {
        c.save();
        c.translate(x, y);
        c.scale(size / (B - T), size / (B - T));
        c.translate(-(L + R) / 2, -(T + B) / 2);
        left(c, alpha);
        right(c, alpha);
        c.restore();
    }

    private void draw(Canvas c, Path p, float alpha) {
        paint.setAlpha(Ui.alpha(alpha));
        c.drawPath(p, paint);
    }
}
