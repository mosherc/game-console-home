package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.xbox.Gamer;

/** The PS4's look, shared by everything on it: its colours, white focus frame, hairlines, icons and hint bar. */
final class Ps4Ui {
    static final int TEXT = Color.WHITE, SOFT = Color.rgb(176, 200, 255), HAIRLINE = Color.argb(120, 150, 185, 255);
    /** Panels over the background: a list's cells, cards. */
    static final int PANEL = Color.argb(150, 0, 84, 214), START = Color.rgb(0, 74, 205);
    static final int INK = Color.rgb(30, 30, 34);
    static final int GOLD = Color.rgb(255, 204, 60), ONLINE = Color.rgb(70, 160, 255);
    /** Dimmed content behind a menu, and icons that aren't in focus. */
    static final float DIMMED = 0.42f, RESTING = 0.66f;
    private static final float FRAME = 5;

    /** The foot of every page. */
    static final float FOOT_LINE = 946, FOOT_BASELINE = 984, FOOT_Y = 973;

    final SstType type;
    private final Paint fill = new Paint(), shape = new Paint(Paint.ANTI_ALIAS_FLAG),
            picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hint, hintKey;
    private final RectF r = new RectF();

    Ps4Ui(SstType type) {
        this.type = type;
        stroke.setStyle(Paint.Style.STROKE);
        hint = Lettering.style(type.light, 31, TEXT);
        hintKey = Lettering.style(type.medium, 17, TEXT);
        hintKey.setTextAlign(Paint.Align.CENTER);
    }

    /** The focus frame drops at once to over half, then is gone within the half second (from the console's lists). */
    static Trail trail() { return new Trail(0.62f, 400); }

    static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

    static float lerp(float a, float b, float p) { return a + (b - a) * p; }

    /** How far t is through the span that starts at from, 0 to 1, eased at both ends. */
    static float phase(float t, float from, float span) {
        float p = clamp((t - from) / span);
        return p * p * (3 - 2 * p);
    }

    static int alpha(float a) { return Math.round(255 * clamp(a)); }

    void box(Canvas c, float l, float t, float rr, float b, int colour, float alpha) {
        if (alpha <= 0) return;
        fill.setColor(colour);
        fill.setAlpha(Math.round(Color.alpha(colour) * clamp(alpha)));
        c.drawRect(l, t, rr, b, fill);
    }

    /** The white focus frame, its outer edge on the bounds. */
    void frame(Canvas c, float l, float t, float rr, float b, float alpha) { outline(c, l, t, rr, b, FRAME, TEXT, alpha); }

    void outline(Canvas c, float l, float t, float rr, float b, float width, int colour, float alpha) {
        if (alpha <= 0) return;
        stroke.setStrokeWidth(width);
        stroke.setColor(colour);
        stroke.setAlpha(Math.round(Color.alpha(colour) * clamp(alpha)));
        float in = width / 2;
        c.drawRect(l + in, t + in, rr - in, b - in, stroke);
    }

    void hairline(Canvas c, float l, float rr, float y, float alpha) { box(c, l, y - 1, rr, y + 1, HAIRLINE, alpha); }

    /** An icon centred at (x, y), size across. */
    void glyph(Canvas c, Glyph g, float x, float y, float size, int colour, float alpha) {
        if (alpha <= 0 || size <= 0) return;
        shape.setColor(colour);
        shape.setAlpha(Math.round(Color.alpha(colour) * clamp(alpha)));
        c.save();
        c.translate(x - size / 2, y - size / 2);
        c.scale(size / 100, size / 100);
        c.drawPath(g.path, shape);
        c.restore();
    }

    void dot(Canvas c, float x, float y, float radius, int colour, float alpha) {
        shape.setColor(colour);
        shape.setAlpha(alpha(alpha));
        c.drawCircle(x, y, radius, shape);
    }

    /** A picture filling the bounds, cropped where its shape differs. */
    void picture(Canvas c, Bitmap b, float l, float t, float rr, float bb, float alpha) {
        if (b == null || alpha <= 0) return;
        picture.setAlpha(alpha(alpha));
        r.set(l, t, rr, bb);
        WatchNext.drawCover(c, b, r, picture);
    }

    /** The player's picture and name, as at the foot of every page. */
    void player(Canvas c, float x, float alpha) {
        picture(c, Gamer.picture(), x, FOOT_Y - 24, x + 48, FOOT_Y + 24, alpha);
        Lettering.text(c, Lettering.fit(Gamer.tag(), hint, 300), x + 60, FOOT_BASELINE, hint, alpha);
    }

    /** A page's foot: its line, what the buttons do, and the player. */
    void footer(Canvas c, float alpha) {
        hairline(c, 0, Ps4View.W, FOOT_LINE, alpha);
        dot(c, 127, FOOT_Y, 16, Color.rgb(28, 40, 84), alpha);
        float s = 7;
        stroke.setStrokeWidth(2.5f);
        stroke.setColor(Color.rgb(170, 200, 255));
        stroke.setAlpha(alpha(alpha));
        c.drawLine(127 - s, FOOT_Y - s, 127 + s, FOOT_Y + s, stroke);
        c.drawLine(127 - s, FOOT_Y + s, 127 + s, FOOT_Y - s, stroke);
        c.drawCircle(127, FOOT_Y, 15, stroke);
        Lettering.text(c, "Enter", 150, FOOT_BASELINE, hint, alpha);
        dot(c, 281, FOOT_Y, 16, Color.rgb(28, 40, 84), alpha);
        stroke.setColor(Color.rgb(170, 200, 255));
        stroke.setAlpha(alpha(alpha));
        c.drawCircle(281, FOOT_Y, 15, stroke);
        stroke.setColor(Color.rgb(255, 96, 72));
        stroke.setAlpha(alpha(alpha));
        c.drawCircle(281, FOOT_Y, 8, stroke);
        Lettering.text(c, "Back", 304, FOOT_BASELINE, hint, alpha);
        player(c, 1420, alpha);
    }

    /** A button named by its label ("R1", "OPTIONS") and what it does; returns where the next can start. */
    float keyHint(Canvas c, float x, String key, String text, float alpha) {
        float w = hintKey.measureText(key) + 20;
        r.set(x, FOOT_Y - 13, x + w, FOOT_Y + 13);
        shape.setColor(Color.rgb(62, 70, 98));
        shape.setAlpha(alpha(alpha));
        c.drawRoundRect(r, 6, 6, shape);
        Lettering.text(c, key, x + w / 2, FOOT_Y + 6, hintKey, alpha);
        Lettering.text(c, text, x + w + 10, FOOT_BASELINE, hint, alpha);
        return x + w + 10 + hint.measureText(text) + 48;
    }
}
