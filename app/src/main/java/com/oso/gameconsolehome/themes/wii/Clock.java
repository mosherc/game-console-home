package com.oso.gameconsolehome.themes.wii;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.format.DateFormat;

import java.util.Calendar;

/** The time under the channels, in segments, its colon blinking with the seconds. */
final class Clock {
    private static final float W = 52, H = 84, THICK = 12, TOP = 787;
    private static final float[] DIGITS = {823, 885, 983, 1045};
    private static final float COLON = 960, HALF_X = 1143, HALF_Y = 870;
    /** Which segments each digit lights: top, upper left, upper right, middle, lower left, lower right, bottom. */
    private static final int[] LIT = {0b1110111, 0b0100100, 0b1011101, 0b1101101, 0b0101110, 0b1101011, 0b1111011, 0b0100101, 0b1111111, 0b1101111};

    private final Context context;
    private final Ui ui;
    private final Path[] segments = new Path[7];
    private final Paint half;

    Clock(Context context, Ui ui) {
        this.context = context;
        this.ui = ui;
        half = Ui.style(ui.bold, 38);
        float m = H / 2, in = THICK / 2;
        segments[0] = across(in);
        segments[1] = upright(in, in, m);
        segments[2] = upright(W - in, in, m);
        segments[3] = across(m);
        segments[4] = upright(in, m, H - in);
        segments[5] = upright(W - in, m, H - in);
        segments[6] = across(H - in);
    }

    /** A bar with pointed ends, a hair short of its neighbours. */
    private static Path across(float y) {
        float h = THICK / 2, l = h + 1.5f, r = W - h - 1.5f;
        return closed(l, y, l + h, y - h, r - h, y - h, r, y, r - h, y + h, l + h, y + h);
    }

    private static Path upright(float x, float top, float bottom) {
        float h = THICK / 2, t = top + 1.5f, b = bottom - 1.5f;
        return closed(x, t, x + h, t + h, x + h, b - h, x, b, x - h, b - h, x - h, t + h);
    }

    private static Path closed(float... xy) {
        Path p = new Path();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        p.close();
        return p;
    }

    void draw(Canvas c, float alpha) {
        if (alpha <= 0) return;
        Calendar now = Calendar.getInstance();
        boolean day = DateFormat.is24HourFormat(context);
        int h = now.get(Calendar.HOUR_OF_DAY), m = now.get(Calendar.MINUTE);
        if (!day) h = h % 12 == 0 ? 12 : h % 12;
        if (h > 9 || day) digit(c, h / 10, DIGITS[0], alpha);
        digit(c, h % 10, DIGITS[1], alpha);
        digit(c, m / 10, DIGITS[2], alpha);
        digit(c, m % 10, DIGITS[3], alpha);
        if (now.get(Calendar.MILLISECOND) < 500)
            for (int i = 0; i < 2; i++) ui.box(c, COLON - 6, TOP + 24 + i * 26, COLON + 6, TOP + 36 + i * 26, 0, Ui.GREY, alpha);
        if (!day) Ui.text(c, now.get(Calendar.AM_PM) == Calendar.AM ? "AM" : "PM", HALF_X, HALF_Y, half, Ui.GREY, alpha);
    }

    private void digit(Canvas c, int d, float x, float alpha) {
        c.save();
        c.translate(x, TOP);
        for (int i = 0; i < 7; i++) if ((LIT[d] >> i & 1) != 0) ui.path(c, segments[i], Ui.GREY, alpha);
        c.restore();
    }
}
