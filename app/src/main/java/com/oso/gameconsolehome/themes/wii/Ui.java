package com.oso.gameconsolehome.themes.wii;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;

import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Trail;

import java.util.Map;
import java.util.WeakHashMap;

/** The Wii's look, shared by everything on it: its type, its glossy buttons, its cyan and its fine stripes. */
final class Ui {
    static final float W = 1920, H = 1080;
    static final int CYAN = 0xff34beed, INK = 0xff4c4c4c, GREY = 0xff999999, WHITE = Color.WHITE, BLACK = Color.BLACK;
    /** The page arrows' middle, from each edge and down. */
    static final float ARROW_X = 98, ARROW_Y = 414;
    private static final float TURN_X = 193;

    final Typeface medium, bold, serif;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG),
            shade = new Paint(Paint.ANTI_ALIAS_FLAG), picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();
    private final Path arrow = new Path(), gloss = new Path(), shape = new Path();
    private final Map<Bitmap, BitmapShader> shaders = new WeakHashMap<>();
    /** White lines on light things, and lighter ones on black. */
    private final Shader light = stripes(9, 3), dark = stripes(10, 4);
    private final Shader pill = down(0xfffdfdfe, 0xffe9ecf0, 0xffbecad9), plain = down(0xffeeeff2, 0xffe2e5e9, 0xffd0d4da),
            row = down(WHITE, WHITE, 0xfffbfbfb), rowGloss = down(0xffe4e4e6, 0xfffdfdfd), round = down(0xfff0f0f0, 0xffd2d2d2),
            shine = down(0xd0ffffff, 0x18ffffff), blue = down(0xffd9f6ff, 0xff7fd0f2);
    private final Paint button, mirror;

    Ui(AssetManager assets) {
        medium = Typeface.createFromAsset(assets, "wii/fonts/zen.ttf");
        bold = Typeface.createFromAsset(assets, "wii/fonts/zen_bold.ttf");
        serif = Typeface.createFromAsset(assets, "wii/fonts/mincho.ttf");
        line.setStyle(Paint.Style.STROKE);
        button = centred(medium, 60);
        mirror = centred(medium, 60);
        arrow.moveTo(-26, 0);
        arrow.lineTo(26, -49);
        arrow.quadTo(8, 0, 26, 49);
        arrow.close();
    }

    static Paint style(Typeface face, float size) { return Lettering.style(face, size, WHITE); }

    static Paint centred(Typeface face, float size) {
        Paint p = style(face, size);
        p.setTextAlign(Paint.Align.CENTER);
        return p;
    }

    /** The cyan glow, which stays a moment on what the hand has left. */
    static Trail trail() { return new Trail(1, 200); }

    static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

    static float lerp(float a, float b, float p) { return a + (b - a) * p; }

    static float smooth(float p) { return p * p * (3 - 2 * p); }

    static int alpha(float a) { return Math.round(255 * clamp(a)); }

    static int mix(int a, int b, float p) {
        return Color.rgb(Math.round(lerp(Color.red(a), Color.red(b), p)), Math.round(lerp(Color.green(a), Color.green(b), p)),
                Math.round(lerp(Color.blue(a), Color.blue(b), p)));
    }

    /** Colours from the top of a thing to its bottom. */
    static Shader down(int... colours) { return new LinearGradient(0, 0, 0, 1, colours, null, Shader.TileMode.CLAMP); }

    private static Shader stripes(int pitch, int lit) {
        Bitmap b = Bitmap.createBitmap(1, pitch, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < lit; y++) b.setPixel(0, y, WHITE);
        return new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    }

    // ---------------------------------------------------------------- plain shapes

    static void text(Canvas c, String s, float x, float baseline, Paint style, int colour, float alpha) {
        style.setColor(colour);
        Lettering.text(c, s, x, baseline, style, alpha);
    }

    void box(Canvas c, float l, float t, float r, float b, float radius, int colour, float alpha) {
        if (alpha <= 0) return;
        fill.setColor(colour);
        fill.setAlpha(Math.round(Color.alpha(colour) * clamp(alpha)));
        c.drawRoundRect(l, t, r, b, radius, radius, fill);
    }

    void path(Canvas c, Path p, int colour, float alpha) {
        if (alpha <= 0) return;
        fill.setColor(colour);
        fill.setAlpha(alpha(alpha));
        c.drawPath(p, fill);
    }

    void outline(Canvas c, Path p, float width, int colour, float alpha) {
        if (alpha <= 0) return;
        c.drawPath(p, pen(width, colour, alpha));
    }

    /** An outline within the bounds. */
    void frame(Canvas c, float l, float t, float r, float b, float radius, float width, int colour, float alpha) {
        if (alpha <= 0) return;
        float in = width / 2;
        c.drawRoundRect(l + in, t + in, r - in, b - in, radius - in, radius - in, pen(width, colour, alpha));
    }

    private Paint pen(float width, int colour, float alpha) {
        line.setStrokeWidth(width);
        line.setColor(colour);
        line.setAlpha(alpha(alpha));
        return line;
    }

    /** A soft shadow under a box, down and to the right as the console has them. */
    void shadow(Canvas c, float l, float t, float r, float b, float radius, float alpha) {
        for (int i = 0; i < 3; i++) box(c, l + 10 - i * 3, t + 12 - i * 3, r + 6 + i * 3, b + 8 + i * 3, radius + i * 3, BLACK, 0.07f * alpha);
    }

    private Paint shaded(Shader s, float t, float b, float alpha) {
        matrix.setScale(1, b - t);
        matrix.postTranslate(0, t);
        s.setLocalMatrix(matrix);
        shade.setShader(s);
        shade.setAlpha(alpha(alpha));
        return shade;
    }

    void shade(Canvas c, float l, float t, float r, float b, float radius, Shader s, float alpha) {
        if (alpha > 0) c.drawRoundRect(l, t, r, b, radius, radius, shaded(s, t, b, alpha));
    }

    void shade(Canvas c, Path p, Shader s, float t, float b, float alpha) {
        if (alpha > 0) c.drawPath(p, shaded(s, t, b, alpha));
    }

    /** A path in a gradient made with its own coordinates. */
    void shade(Canvas c, Path p, Shader s, float alpha) {
        if (alpha <= 0) return;
        shade.setShader(s);
        shade.setAlpha(alpha(alpha));
        c.drawPath(p, shade);
    }

    void stripes(Canvas c, float l, float t, float r, float b, boolean onBlack, float alpha) {
        shade.setShader(onBlack ? dark : light);
        shade.setAlpha(alpha(alpha));
        c.drawRect(l, t, r, b, shade);
    }

    void stripes(Canvas c, Path p, float alpha) { shade(c, p, light, alpha); }

    /** A rectangle whose sides swell a little, as the channels are. */
    static Path bowed(float l, float t, float r, float b, float radius, float bow) {
        Path p = new Path();
        float x = (l + r) / 2, y = (t + b) / 2, k = radius * 0.4f;
        p.moveTo(l + radius, t + bow);
        p.quadTo(x, t - bow, r - radius, t + bow);
        p.cubicTo(r - k, t + bow, r - bow, t + k, r - bow, t + radius);
        p.quadTo(r + bow, y, r - bow, b - radius);
        p.cubicTo(r - bow, b - k, r - k, b - bow, r - radius, b - bow);
        p.quadTo(x, b + bow, l + radius, b - bow);
        p.cubicTo(l + k, b - bow, l + bow, b - k, l + bow, b - radius);
        p.quadTo(l - bow, y, l + bow, t + radius);
        p.cubicTo(l + bow, t + k, l + k, t + bow, l + radius, t + bow);
        p.close();
        return p;
    }

    /** A line running smoothly by way of the points (x, y, x, y, ...), carried on from wherever the path is. */
    static void through(Path p, float... xy) {
        for (int i = 0; i + 3 < xy.length; i += 2) p.quadTo(xy[i], xy[i + 1], (xy[i] + xy[i + 2]) / 2, (xy[i + 1] + xy[i + 3]) / 2);
        p.lineTo(xy[xy.length - 2], xy[xy.length - 1]);
    }

    // ---------------------------------------------------------------- pictures

    /** A picture's paint, filling the bounds and cropped where its shape differs. */
    private Paint fitted(Bitmap b, float l, float t, float r, float bb, float alpha) {
        BitmapShader s = shaders.computeIfAbsent(b, k -> new BitmapShader(k, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        float scale = Math.max((r - l) / b.getWidth(), (bb - t) / b.getHeight());
        matrix.setScale(scale, scale);
        matrix.postTranslate((l + r - b.getWidth() * scale) / 2, (t + bb - b.getHeight() * scale) / 2);
        s.setLocalMatrix(matrix);
        picture.setShader(s);
        picture.setAlpha(alpha(alpha));
        return picture;
    }

    void picture(Canvas c, Bitmap b, float l, float t, float r, float bb, float radius, float alpha) {
        if (b != null && alpha > 0) c.drawRoundRect(l, t, r, bb, radius, radius, fitted(b, l, t, r, bb, alpha));
    }

    void picture(Canvas c, Bitmap b, Path p, float l, float t, float r, float bb, float alpha) {
        if (b != null && alpha > 0) c.drawPath(p, fitted(b, l, t, r, bb, alpha));
    }

    /** A whole picture centred at (x, y), as large as fits in w by h. */
    void fitted(Canvas c, Bitmap b, float x, float y, float w, float h, float alpha) {
        float scale = Math.min(w / b.getWidth(), h / b.getHeight()), hw = b.getWidth() * scale / 2, hh = b.getHeight() * scale / 2;
        picture(c, b, x - hw, y - hh, x + hw, y + hh, 0, alpha);
    }

    void glyph(Canvas c, Glyph g, float x, float y, float size, int colour, float alpha) {
        if (alpha <= 0) return;
        c.save();
        c.translate(x - size / 2, y - size / 2);
        c.scale(size / 100, size / 100);
        path(c, g.path, colour, alpha);
        c.restore();
    }

    // ---------------------------------------------------------------- the console's own pieces

    /** A long glossy button; ringed ones have the cyan outline. on: how much the hand is on it; flash: how white the press has it. */
    void pill(Canvas c, float l, float t, float r, float b, String label, boolean ringed, float on, float flash, float alpha) {
        if (alpha <= 0) return;
        float x = (l + r) / 2, y = (t + b) / 2, radius = (b - t) / 2, h = b - t;
        c.save();
        c.scale(1 + 0.05f * on, 1 + 0.05f * on, x, y);
        shade(c, l, t, r, b, radius, ringed ? pill : plain, alpha);
        shade(c, l + h * 0.12f, t + h * 0.07f, r - h * 0.12f, y + h * 0.02f, radius * 0.8f, shine, alpha);
        if (ringed || on > 0) frame(c, l, t, r, b, radius, 4 + 4 * on, CYAN, alpha * (ringed ? 1 : on));
        box(c, l, t, r, b, radius, WHITE, flash * alpha);
        text(c, Lettering.fit(label, button, r - l - h * 0.6f), x, y + 22, button, INK, alpha);
        c.restore();
    }

    /** One of a settings page's wide buttons: blue under the hand, and red at the corners when it's the one chosen. */
    void row(Canvas c, float l, float t, float r, float b, String label, boolean chosen, float on, float flash, float alpha) {
        if (alpha <= 0) return;
        float radius = 26, y = (t + b) / 2;
        box(c, l, t, r, b, radius, WHITE, alpha);
        shade(c, l + 12, t + 12, r - 12, b - 12, radius - 12, row, alpha);
        gloss.rewind();
        gloss.moveTo(l + 14, b - 14);
        gloss.lineTo(l + 14, y + 18);
        gloss.quadTo(l + 20, y - 4, l + 70, y - 6);
        gloss.lineTo(r - 70, y - 6);
        gloss.quadTo(r - 20, y - 8, r - 14, y - 34);
        gloss.lineTo(r - 14, b - 14);
        gloss.close();
        shade(c, gloss, rowGloss, y - 10, b - 14, alpha);
        box(c, l + 12, t + 12, r - 12, b - 12, radius - 12, 0xffafaffa, 0.85f * on * alpha);
        frame(c, l + 8, t + 8, r - 8, b - 8, radius - 8, 5, CYAN, alpha);
        box(c, l, t, r, b, radius, WHITE, flash * alpha);
        if (chosen) corners(c, l - 16, t - 12, r + 16, b + 12, alpha);
        text(c, Lettering.fit(label, button, r - l - 90), (l + r) / 2, y + 22, button, INK, alpha);
    }

    private void corners(Canvas c, float l, float t, float r, float b, float alpha) {
        float arm = 34;
        shape.rewind();
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? l : r, y = i < 2 ? t : b, dx = i % 2 == 0 ? arm : -arm, dy = i < 2 ? arm : -arm;
            shape.moveTo(x + dx, y);
            shape.lineTo(x, y);
            shape.lineTo(x, y + dy);
        }
        outline(c, shape, 8, 0xffe8343c, alpha);
    }

    /** A round button. Grows under the hand; what's on it is drawn after, at the scale this returns. */
    float disc(Canvas c, float x, float y, float radius, float on, float flash, float alpha) {
        float grown = 1 + 0.14f * on, s = radius * grown;
        box(c, x - s + 14, y - s + 16, x + s + 14, y + s + 16, s, BLACK, 0.11f * alpha);
        shade(c, x - s, y - s, x + s, y + s, s, round, alpha);
        c.save();
        c.rotate(-28, x, y);
        shade(c, x - s * 0.72f, y - s * 0.86f, x + s * 0.5f, y + s * 0.1f, s * 0.6f, shine, alpha);
        c.restore();
        box(c, x - s, y - s, x + s, y + s, s, WHITE, flash * alpha);
        frame(c, x - s - 2, y - s - 2, x + s + 2, y + s + 2, s + 2, 4 + 3 * on, CYAN, alpha);
        return grown;
    }

    /** A shiny ball at the origin. */
    void ball(Canvas c, float radius, Shader s, float alpha) {
        shade.setShader(s);
        shade.setAlpha(alpha(alpha));
        c.drawCircle(0, 0, radius, shade);
    }

    /** The blue arrow at a side of the screen (-1 left, 1 right), and the + or - button that shows as it's used. */
    void arrow(Canvas c, int side, float y, float used, float alpha) {
        if (alpha <= 0) return;
        float x = side < 0 ? ARROW_X : W - ARROW_X;
        if (used > 0) {
            float at = side < 0 ? TURN_X : W - TURN_X;
            disc(c, at, y, 80, 0, 0, used * alpha);
            box(c, at - 36, y - 9, at + 36, y + 9, 2, GREY, used * alpha);
            if (side > 0) box(c, at - 9, y - 36, at + 9, y + 36, 2, GREY, used * alpha);
        }
        pointer(c, x, y, side, 1, used, alpha);
    }

    /** The arrow alone, pointing left (-1) or right (1). */
    void pointer(Canvas c, float x, float y, int side, float size, float flash, float alpha) {
        c.save();
        c.translate(x, y);
        c.scale(-side * size, size);
        shade(c, arrow, blue, -49, 49, alpha);
        path(c, arrow, WHITE, flash * alpha);
        outline(c, arrow, 3, 0xff2f79ad, alpha);
        c.restore();
    }

    /** The name that pops up by what the hand is on. */
    void balloon(Canvas c, String label, float x, float top, float alpha) {
        if (alpha <= 0) return;
        String s = Lettering.fit(label, button, 900);
        float half = Math.max(150, button.measureText(s) / 2 + 74);
        x = Math.max(half + 24, Math.min(W - half - 24, x));
        shadow(c, x - half, top, x + half, top + 96, 48, alpha);
        box(c, x - half, top, x + half, top + 96, 48, 0xfffcfcfc, alpha);
        frame(c, x - half, top, x + half, top + 96, 48, 2, 0xffc9c9cd, alpha);
        text(c, s, x, top + 69, button, INK, alpha);
    }

    /** Words standing on a shiny floor. */
    void reflected(Canvas c, String s, float x, float baseline, float size, int colour, float alpha) {
        mirror.setTextSize(size);
        text(c, s, x, baseline, mirror, colour, alpha);
        c.save();
        c.scale(1, -0.75f, x, baseline + size * 0.08f);
        text(c, s, x, baseline, mirror, colour, 0.22f * alpha);
        c.restore();
    }
}
