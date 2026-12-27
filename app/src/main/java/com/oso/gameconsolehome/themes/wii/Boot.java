package com.oso.gameconsolehome.themes.wii;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

/** The Wii starting: the health notice on black, which waits for A (here OK), and then goes dark for the menu. */
final class Boot {
    /** When it starts waiting, and how long after the press the menu comes up, in seconds. */
    static final float WAITS = 1.6f, LEAVES = 0.8f;
    private static final float APPEARS = 0.3f, FADE = 0.5f, BLINK = 1.6f;

    /** Lines, each as wide as the console sets it. */
    private static final class Line {
        final String text;
        final float x, baseline;
        final Paint style;

        Line(Typeface face, String text, float size, float x, float width, float baseline) {
            this.text = text;
            this.x = x;
            this.baseline = baseline;
            style = Ui.style(face, size);
            style.setLetterSpacing((width - style.measureText(text)) / (size * (text.length() - 1)));
        }

        void draw(Canvas c, int colour, float alpha) { Ui.text(c, text, x, baseline, style, colour, alpha); }
    }

    private final Ui ui;
    private final Line[] notice, press;
    private final Path sign = new Path();
    private final Paint a;

    Boot(Ui ui) {
        this.ui = ui;
        notice = new Line[] {
                new Line(ui.bold, "WARNING-HEALTH AND SAFETY", 69, 467, 1058, 200),
                new Line(ui.medium, "BEFORE PLAYING, READ YOUR OPERATIONS", 50, 396, 1116, 378),
                new Line(ui.medium, "MANUAL FOR IMPORTANT INFORMATION", 50, 446, 1031, 468),
                new Line(ui.medium, "ABOUT YOUR HEALTH AND SAFETY.", 50, 511, 901, 558),
                new Line(ui.medium, "Also online at", 48, 814, 292, 714),
                new Line(ui.medium, "www.nintendo.com/healthsafety/", 58, 531, 862, 798)};
        press = new Line[] {new Line(ui.bold, "Press", 66, 642, 165, 938), new Line(ui.bold, "to continue.", 66, 918, 364, 938)};
        sign.moveTo(414, 130);
        sign.lineTo(458, 206);
        sign.lineTo(456, 210);
        sign.lineTo(372, 210);
        sign.lineTo(370, 206);
        sign.close();
        a = Ui.centred(ui.bold, 48);
    }

    /** t: seconds since it started, stopping at WAITS until the press and then counting on; waited: since it started waiting. */
    void draw(Canvas c, float t, float waited) {
        float shown = Ui.clamp(t / APPEARS) * (1 - Ui.clamp((t - WAITS) / FADE));
        ui.box(c, 0, 0, Ui.W, Ui.H, 0, Ui.BLACK, 1);
        for (Line l : notice) l.draw(c, Ui.WHITE, shown);
        ui.path(c, sign, Ui.WHITE, shown);
        ui.box(c, 408, 154, 420, 187, 0, Ui.BLACK, shown);
        ui.box(c, 408, 192, 420, 204, 0, Ui.BLACK, shown);
        if (t < WAITS) return;
        float blink = shown * (0.5f - 0.5f * (float) Math.cos((waited / BLINK + (t > WAITS ? 0.5f : 0)) * 2 * Math.PI));
        for (Line l : press) l.draw(c, 0xffa0a0a0, blink);
        ui.frame(c, 834, 884, 898, 948, 32, 6, 0xffa0a0a0, blink);
        Ui.text(c, "A", 866, 933, a, 0xffa0a0a0, blink);
    }
}
