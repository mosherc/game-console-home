package com.oso.gameconsolehome.themes.switch2;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;

import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Trail;

import java.util.Map;
import java.util.WeakHashMap;

/** The Switch 2's look, shared by everything on it: the theme's colours, its type, the turning focus ring and the foot. */
final class Ui {
    /** The rules under a page's title and above its foot. */
    static final float LINE_L = 72, LINE_R = 1848, HEAD_LINE = 128, FOOT_LINE = 968;
    /** The buttons at the foot, last first. */
    static final String[] OK = {"A", "OK"}, BACK = {"B", "Back"}, OPTIONS = {"+", "Options"}, START = {"A", "Start"};
    private static final float RING = 6, TURN = 55, FOOT_Y = 1020, HINT_R = 1823, HINT_GAP = 45, BUTTON = 17.5f;

    /** The colours of the theme that's on. */
    Palette palette = Palette.BLACK;
    final Typeface regular, medium;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG),
            picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint hint, button, title;
    private final Matrix matrix = new Matrix();
    private final RectF r = new RectF();
    private final SweepGradient colours;
    private final Map<Bitmap, BitmapShader> shaders = new WeakHashMap<>();
    /** How far round the ring's colours have come, in degrees. */
    private float turned;

    Ui(AssetManager assets) {
        regular = Typeface.createFromAsset(assets, "switch2/fonts/murecho.ttf");
        medium = Typeface.createFromAsset(assets, "switch2/fonts/murecho_medium.ttf");
        hint = style(38);
        title = style(45.5f);
        button = Lettering.style(medium, 25, Color.WHITE);
        button.setTextAlign(Paint.Align.CENTER);
        ring.setStyle(Paint.Style.STROKE);
        colours = new SweepGradient(0, 0,
                new int[] {0xff0168f2, 0xff3a87fc, 0xff9dd2ff, 0xffafe7fd, 0xff91bdfa, 0xff7769ea, 0xff8f78f6, 0xffc8a5e1, 0xfff5b4d2, 0xffdea9d8, 0xff0168f2},
                new float[] {0, 0.08f, 0.2f, 0.28f, 0.36f, 0.46f, 0.6f, 0.72f, 0.8f, 0.88f, 1});
        ring.setShader(colours);
    }

    /** The interface's text at this size; its colour is given as it's drawn. */
    Paint style(float size) { return Lettering.style(regular, size, Color.WHITE); }

    Paint centred(float size) {
        Paint p = style(size);
        p.setTextAlign(Paint.Align.CENTER);
        return p;
    }

    static Trail trail() { return new Trail(0.7f, 180); }

    static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

    static float lerp(float a, float b, float p) { return a + (b - a) * p; }

    static int alpha(float a) { return Math.round(255 * clamp(a)); }

    void tick(long now) { turned = now % 360_000 * TURN / 1000 % 360; }

    static void text(Canvas c, String s, float x, float baseline, Paint style, int colour, float alpha) {
        style.setColor(colour);
        Lettering.text(c, s, x, baseline, style, alpha);
    }

    void box(Canvas c, float l, float t, float rr, float b, float radius, int colour, float alpha) {
        if (alpha <= 0) return;
        fill.setColor(colour);
        fill.setAlpha(alpha(alpha));
        c.drawRoundRect(l, t, rr, b, radius, radius, fill);
    }

    void dot(Canvas c, float x, float y, float radius, int colour, float alpha) { box(c, x - radius, y - radius, x + radius, y + radius, radius, colour, alpha); }

    /** An outline within the bounds. */
    void frame(Canvas c, float l, float t, float rr, float b, float radius, float width, int colour, float alpha) {
        if (alpha <= 0) return;
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(width);
        float in = width / 2;
        box(c, l + in, t + in, rr - in, b - in, radius - in, colour, alpha);
        fill.setStyle(Paint.Style.FILL);
    }

    /** The focus: its outer edge on the bounds, its colours always turning. */
    void ring(Canvas c, float l, float t, float rr, float b, float radius, float alpha) {
        if (alpha <= 0) return;
        // turned first, then stretched to the shape, so each corner gets its share of the colours
        matrix.setRotate(turned);
        matrix.postScale((rr - l) / 2, (b - t) / 2);
        matrix.postTranslate((l + rr) / 2, (t + b) / 2);
        colours.setLocalMatrix(matrix);
        ring.setShader(colours);
        ring.setStrokeWidth(RING);
        ring.setAlpha(alpha(alpha));
        float in = RING / 2;
        c.drawRoundRect(l + in, t + in, rr - in, b - in, radius - in, radius - in, ring);
    }

    void rule(Canvas c, float l, float rr, float y, float alpha) { box(c, l, y - 1, rr, y + 1, 0, palette.line, alpha); }

    /** An icon centred at (x, y), size across. */
    void glyph(Canvas c, Glyph g, float x, float y, float size, int colour, float alpha) {
        if (alpha <= 0 || size <= 0) return;
        fill.setColor(colour);
        fill.setAlpha(alpha(alpha));
        c.save();
        c.translate(x - size / 2, y - size / 2);
        c.scale(size / 100, size / 100);
        c.drawPath(g.path, fill);
        c.restore();
    }

    /** A picture filling the bounds with its corners rounded, cropped where its shape differs. */
    void picture(Canvas c, Bitmap b, float l, float t, float rr, float bb, float radius, float alpha) { picture(c, b, l, t, rr, bb, radius, 1, alpha); }

    /** bleed: how much larger than the bounds to draw it, to lose a frame round its edge. */
    void picture(Canvas c, Bitmap b, float l, float t, float rr, float bb, float radius, float bleed, float alpha) {
        if (b == null || alpha <= 0) return;
        BitmapShader s = shaders.computeIfAbsent(b, k -> new BitmapShader(k, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        float scale = Math.max((rr - l) / b.getWidth(), (bb - t) / b.getHeight()) * bleed;
        matrix.setScale(scale, scale);
        matrix.postTranslate((l + rr - b.getWidth() * scale) / 2, (t + bb - b.getHeight() * scale) / 2);
        s.setLocalMatrix(matrix);
        picture.setShader(s);
        picture.setAlpha(alpha(alpha));
        c.drawRoundRect(l, t, rr, bb, radius, radius, picture);
    }

    void portrait(Canvas c, Bitmap b, float x, float y, float radius, float alpha) {
        picture(c, b, x - radius, y - radius, x + radius, y + radius, radius, alpha);
    }

    /** A page's title beside its icon or picture, over a rule. */
    void header(Canvas c, Glyph g, Bitmap portrait, String text, float alpha) {
        float x = 184;
        if (portrait != null) {
            portrait(c, portrait, 161, 73, 41, alpha);
            x = 227;
        } else glyph(c, g, 147, 75, 50, palette.text, alpha);
        text(c, text, x, 91, title, palette.text, alpha);
        rule(c, LINE_L, LINE_R, HEAD_LINE, alpha);
    }

    /** The controllers in use at the left, and what the buttons do at the right: the last button first. */
    void footer(Canvas c, float alpha, String[]... hints) {
        controllers(c, alpha);
        float x = HINT_R;
        for (String[] h : hints) {
            x -= hint.measureText(h[1]);
            text(c, h[1], x, FOOT_Y + 14, hint, palette.text, alpha);
            x -= 34;
            dot(c, x, FOOT_Y, BUTTON, palette.text, alpha);
            text(c, h[0], x, FOOT_Y + 9, button, palette.background, alpha);
            x -= BUTTON + HINT_GAP;
        }
    }

    private void controllers(Canvas c, float a) {
        for (int i = 0; i < 4; i++) box(c, 76, 991 + i * 16, 87, 1001 + i * 16, 0, i == 0 ? palette.lamp : palette.off, a);
        int ink = palette.text, hole = palette.background;
        half(c, 101, 127, true, ink, a);
        half(c, 138, 164, false, ink, a);
        dot(c, 114, 1005, 6, hole, a);
        dot(c, 151, 1028, 6, hole, a);
        for (int i = 0; i < 4; i++) {
            float x = i == 0 ? -6 : i == 1 ? 6 : 0, y = i == 2 ? -6 : i == 3 ? 6 : 0;
            dot(c, 114 + x, 1026 + y, 2.6f, hole, a);
            dot(c, 151 + x, 1008 + y, 2.6f, hole, a);
        }
    }

    /** One Joy-Con: round on its outer side, square where it meets the console. */
    private void half(Canvas c, float l, float rr, boolean left, int colour, float a) {
        c.save();
        c.clipRect(l, 987, rr, 1054);
        box(c, left ? l : l - 30, 987, left ? rr + 30 : rr, 1054, 20, colour, a);
        c.restore();
    }
}
