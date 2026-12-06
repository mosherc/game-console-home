package com.oso.gameconsolehome.themes.ps5;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * The PS5 interface's shared look: its colours and the shapes every screen is built from (glass pills and
 * cards, the focus ring, the outlined tag) and its line icons, all in the 1920 x 1080 layout.
 */
final class Ps5Ui {
    /** Text not in focus, such as the unselected tab. */
    static final int DIM = Color.argb(170, 255, 255, 255);
    /** Frosted glass over the art: buttons and the cards under the hero. */
    static final int GLASS = Color.argb(56, 110, 115, 125), GLASS_FOCUS = Color.argb(235, 255, 255, 255);
    /** The dark chips at the right of the hero. */
    static final int CHIP = Color.argb(190, 0, 0, 0);
    /** The focus ring around the selected tile or button. */
    static final int RING = Color.argb(150, 255, 255, 255);
    static final float RING_WIDTH = 3, RING_GAP = 4.5f;
    /** Trophies, and the dot beside a friend who is online. */
    static final int GOLD = Color.rgb(232, 182, 62), ONLINE = Color.rgb(60, 200, 90);

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    Ps5Ui() {
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    /** A filled rounded rectangle; radius half the height makes a pill. */
    void box(Canvas c, float l, float t, float rr, float b, float radius, int colour, float alpha) {
        fill.setColor(colour);
        fill.setAlpha(Math.round(Color.alpha(colour) * alpha));
        r.set(l, t, rr, b);
        c.drawRoundRect(r, radius, radius, fill);
    }

    /** The focus ring, RING_GAP outside a rounded rectangle of the given radius. */
    void ring(Canvas c, float l, float t, float rr, float b, float radius, float alpha) {
        outline(c, l - RING_GAP, t - RING_GAP, rr + RING_GAP, b + RING_GAP, radius + RING_GAP, RING_WIDTH, RING, alpha);
    }

    void outline(Canvas c, float l, float t, float rr, float b, float radius, float width, int colour, float alpha) {
        line.setStrokeWidth(width);
        line.setColor(colour);
        line.setAlpha(Math.round(Color.alpha(colour) * alpha));
        r.set(l, t, rr, b);
        c.drawRoundRect(r, radius, radius, line);
    }

    private void pen(float width, int colour, float alpha) {
        line.setStrokeWidth(width);
        line.setColor(colour);
        line.setAlpha(Math.round(Color.alpha(colour) * alpha));
        fill.setColor(colour);
        fill.setAlpha(Math.round(Color.alpha(colour) * alpha));
    }

    // ---------------------------------------------------------------- icons, each centred on (x, y)

    /** The magnifier, 44 px across. */
    void search(Canvas c, float x, float y, int colour, float alpha) {
        pen(5.5f, colour, alpha);
        c.drawCircle(x - 4, y - 4, 12.5f, line);
        line.setStrokeWidth(7);
        c.drawLine(x + 6, y + 6, x + 15, y + 15, line);
    }

    /** The settings gear, 44 px across: eight teeth round a hollow hub. */
    void gear(Canvas c, float x, float y, int colour, float alpha) {
        pen(0, colour, alpha);
        path.reset();
        int teeth = 8;
        for (int i = 0; i < teeth * 4; i++) {
            double a = Math.PI * 2 * i / (teeth * 4) - Math.PI / (teeth * 4) * 1.5;
            float rad = (i % 4 < 2) ? 18 : 13.5f;
            float px = x + (float) Math.cos(a) * rad, py = y + (float) Math.sin(a) * rad;
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        path.close();
        path.addCircle(x, y, 6.5f, Path.Direction.CCW);
        path.setFillType(Path.FillType.EVEN_ODD);
        c.drawPath(path, fill);
    }

    /** Sort: an arrow pointing down beside three lines, each shorter than the last, 44 px across. */
    void sort(Canvas c, float x, float y, int colour, float alpha) {
        pen(4, colour, alpha);
        c.drawLine(x - 12, y - 13, x - 12, y + 12, line);
        c.drawLine(x - 19, y + 5, x - 12, y + 12, line);
        c.drawLine(x - 5, y + 5, x - 12, y + 12, line);
        for (int i = 0; i < 3; i++) c.drawLine(x - 1, y - 10 + i * 9, x + 17 - i * 5, y - 10 + i * 9, line);
    }

    /** Three dots, for the options button. */
    void dots(Canvas c, float x, float y, int colour, float alpha) {
        pen(0, colour, alpha);
        for (int i = -1; i <= 1; i++) c.drawCircle(x + i * 13, y, 3.5f, fill);
    }

    /** A clock face, filled, its hand at twelve to three. */
    void clock(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(0, colour, alpha);
        c.drawCircle(x, y, size / 2, fill);
        pen(size * 0.14f, Color.BLACK, alpha);
        c.drawLine(x, y - size * 0.28f, x, y, line);
        c.drawLine(x, y, x + size * 0.2f, y, line);
    }

    /** A play triangle, for how often something has been opened. */
    void play(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(0, colour, alpha);
        path.reset();
        path.moveTo(x - size * 0.32f, y - size * 0.4f);
        path.lineTo(x + size * 0.42f, y);
        path.lineTo(x - size * 0.32f, y + size * 0.4f);
        path.close();
        c.drawPath(path, fill);
    }

    /** The library's icon: a grid of squares with a controller over its corner, 64 px across at scale 1. */
    void library(Canvas c, float x, float y, float scale, int colour, float alpha) {
        c.save();
        c.translate(x, y);
        c.scale(scale, scale);
        pen(0, colour, alpha);
        float s = 13, g = 4, left = -26, top = -26;
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 3; col++) {
                if (row == 1 && col == 2) continue;
                r.set(left + col * (s + g), top + row * (s + g), left + col * (s + g) + s, top + row * (s + g) + s);
                c.drawRect(r, fill);
            }
        }
        r.set(left, top + 2 * (s + g), left + s, top + 2 * (s + g) + s * 0.55f);
        c.drawRect(r, fill);
        // the controller, cut from the grid by a dark keyline
        controller(c, 8, 12, 34, colour, alpha);
        c.restore();
    }

    /** A gamepad seen from above, width w. */
    void controller(Canvas c, float x, float y, float w, int colour, float alpha) {
        float h = w * 0.62f;
        path.reset();
        path.moveTo(x - w * 0.5f, y + h * 0.42f);
        path.cubicTo(x - w * 0.52f, y - h * 0.1f, x - w * 0.42f, y - h * 0.5f, x - w * 0.22f, y - h * 0.5f);
        path.lineTo(x + w * 0.22f, y - h * 0.5f);
        path.cubicTo(x + w * 0.42f, y - h * 0.5f, x + w * 0.52f, y - h * 0.1f, x + w * 0.5f, y + h * 0.42f);
        path.cubicTo(x + w * 0.49f, y + h * 0.62f, x + w * 0.32f, y + h * 0.62f, x + w * 0.24f, y + h * 0.36f);
        path.lineTo(x + w * 0.16f, y + h * 0.12f);
        path.lineTo(x - w * 0.16f, y + h * 0.12f);
        path.lineTo(x - w * 0.24f, y + h * 0.36f);
        path.cubicTo(x - w * 0.32f, y + h * 0.62f, x - w * 0.49f, y + h * 0.62f, x - w * 0.5f, y + h * 0.42f);
        path.close();
        pen(5, Color.BLACK, alpha * 0.85f);
        c.drawPath(path, line);
        pen(0, colour, alpha);
        c.drawPath(path, fill);
    }

    /** Explore's compass: a ring with a needle. */
    void compass(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(size * 0.08f, colour, alpha);
        c.drawCircle(x, y, size * 0.42f, line);
        path.reset();
        float n = size * 0.3f, w = size * 0.1f;
        path.moveTo(x + n * 0.7f, y - n * 0.7f);
        path.lineTo(x + w * 0.7f, y + w * 0.7f);
        path.lineTo(x - n * 0.7f, y + n * 0.7f);
        path.lineTo(x - w * 0.7f, y - w * 0.7f);
        path.close();
        c.drawPath(path, fill);
    }

    // ---------------------------------------------------------------- the Control Center's and power menu's, 40 px across

    /** A house with a doorway, filled. */
    void home(Canvas c, float x, float y, int colour, float alpha) {
        pen(0, colour, alpha);
        path.reset();
        path.moveTo(x, y - 16);
        path.lineTo(x + 17, y + 1);
        path.lineTo(x + 13, y + 1);
        path.lineTo(x + 13, y + 15);
        path.lineTo(x - 13, y + 15);
        path.lineTo(x - 13, y + 1);
        path.lineTo(x - 17, y + 1);
        path.close();
        path.addRoundRect(x - 4.5f, y + 4, x + 4.5f, y + 15, DOOR, Path.Direction.CCW);
        path.setFillType(Path.FillType.EVEN_ODD);
        c.drawPath(path, fill);
    }

    private static final float[] DOOR = {4.5f, 4.5f, 4.5f, 4.5f, 0, 0, 0, 0};

    /** Two quavers under one beam. */
    void note(Canvas c, float x, float y, int colour, float alpha) {
        pen(3, colour, alpha);
        head(c, x - 9, y + 11);
        head(c, x + 10, y + 8);
        c.drawLine(x - 3.5f, y + 9, x - 3.5f, y - 11, line);
        c.drawLine(x + 15.5f, y + 6, x + 15.5f, y - 15, line);
        line.setStrokeWidth(6);
        c.drawLine(x - 3.5f, y - 12, x + 15.5f, y - 16, line);
    }

    private void head(Canvas c, float x, float y) {
        c.save();
        c.rotate(-20, x, y);
        r.set(x - 6.5f, y - 5, x + 6.5f, y + 5);
        c.drawOval(r, fill);
        c.restore();
    }

    /** A speaker sending out two waves. */
    void speaker(Canvas c, float x, float y, int colour, float alpha) {
        pen(3, colour, alpha);
        path.reset();
        path.moveTo(x - 17, y - 6);
        path.lineTo(x - 10, y - 6);
        path.lineTo(x - 1, y - 14);
        path.lineTo(x - 1, y + 14);
        path.lineTo(x - 10, y + 6);
        path.lineTo(x - 17, y + 6);
        path.close();
        c.drawPath(path, fill);
        r.set(x - 6, y - 8, x + 10, y + 8);
        c.drawArc(r, -50, 100, false, line);
        r.set(x - 6, y - 16, x + 18, y + 16);
        c.drawArc(r, -50, 100, false, line);
    }

    /** A controller with a battery at its foot, for the accessories. */
    void accessories(Canvas c, float x, float y, int colour, float alpha) {
        // compact enough to sit inside the focus disc
        controller(c, x - 4, y - 3, 31, colour, alpha);
        pen(2, colour, alpha);
        r.set(x + 7, y + 8, x + 20, y + 16);
        c.drawRoundRect(r, 1.5f, 1.5f, line);
        c.drawRect(x + 20.5f, y + 10.5f, x + 22.5f, y + 13.5f, fill);
        c.drawRect(x + 9.5f, y + 10.5f, x + 17.5f, y + 13.5f, fill);
    }

    /** The power symbol: a ring open at the top, a bar down into it. */
    void power(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(size * 0.08f, colour, alpha);
        float rad = size * 0.4f, drop = size * 0.04f;
        r.set(x - rad, y - rad + drop, x + rad, y + rad + drop);
        c.drawArc(r, -55, 290, false, line);
        c.drawLine(x, y - size * 0.46f, x, y - size * 0.02f, line);
    }

    /** A plain ring: off. */
    void ring(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(size * 0.08f, colour, alpha);
        c.drawCircle(x, y, size * 0.42f, line);
    }

    // ---------------------------------------------------------------- Explore's widgets, size px tall

    /** A trophy cup on its stand. */
    void trophy(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(size * 0.09f, colour, alpha);
        float s = size / 2;
        path.reset();
        path.moveTo(x - s * 0.62f, y - s * 0.9f);
        path.lineTo(x + s * 0.62f, y - s * 0.9f);
        path.cubicTo(x + s * 0.62f, y - s * 0.1f, x + s * 0.35f, y + s * 0.25f, x, y + s * 0.3f);
        path.cubicTo(x - s * 0.35f, y + s * 0.25f, x - s * 0.62f, y - s * 0.1f, x - s * 0.62f, y - s * 0.9f);
        path.close();
        c.drawPath(path, fill);
        c.drawRect(x - s * 0.1f, y + s * 0.25f, x + s * 0.1f, y + s * 0.7f, fill);
        c.drawRect(x - s * 0.42f, y + s * 0.68f, x + s * 0.42f, y + s * 0.9f, fill);
        r.set(x - s * 0.95f, y - s * 0.8f, x - s * 0.35f, y - s * 0.15f);
        c.drawArc(r, 90, 180, false, line);
        r.set(x + s * 0.35f, y - s * 0.8f, x + s * 0.95f, y - s * 0.15f);
        c.drawArc(r, -90, 180, false, line);
    }

    /** A five-pointed star. */
    void star(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(0, colour, alpha);
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + Math.PI * i / 5;
            float rad = i % 2 == 0 ? size / 2 : size * 0.2f;
            float px = x + (float) Math.cos(a) * rad, py = y + (float) Math.sin(a) * rad;
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        path.close();
        c.drawPath(path, fill);
    }

    /** A heart. */
    void heart(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(0, colour, alpha);
        float s = size / 2;
        path.reset();
        path.moveTo(x, y + s * 0.85f);
        path.cubicTo(x - s * 1.3f, y - s * 0.05f, x - s * 0.75f, y - s * 1.15f, x, y - s * 0.45f);
        path.cubicTo(x + s * 0.75f, y - s * 1.15f, x + s * 1.3f, y - s * 0.05f, x, y + s * 0.85f);
        path.close();
        c.drawPath(path, fill);
    }

    /** A plus, its arms rounded, as the console marks what's new. */
    void plus(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(size * 0.34f, colour, alpha);
        float s = size * 0.33f;
        c.drawLine(x - s, y, x + s, y, line);
        c.drawLine(x, y - s, x, y + s, line);
    }

    /** A drive: a short cylinder. */
    void drive(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(0, colour, alpha);
        float w = size * 0.5f, h = size * 0.36f, e = size * 0.14f;
        r.set(x - w, y - h, x + w, y + h);
        c.drawRoundRect(r, w, e * 1.4f, fill);
        pen(size * 0.06f, Color.BLACK, alpha * 0.6f);
        r.set(x - w, y - h, x + w, y - h + 2 * e);
        c.drawArc(r, 0, 180, false, line);
    }

    /** A battery, its charge (0 to 1) filled in; a negative charge draws it empty. */
    void battery(Canvas c, float x, float y, float w, float charge, int colour, float alpha) {
        float h = w * 0.55f;
        pen(w * 0.09f, colour, alpha);
        r.set(x - w / 2, y - h / 2, x + w / 2 - w * 0.1f, y + h / 2);
        c.drawRoundRect(r, w * 0.08f, w * 0.08f, line);
        c.drawRect(x + w / 2 - w * 0.06f, y - h * 0.22f, x + w / 2, y + h * 0.22f, fill);
        if (charge > 0) {
            float in = w * 0.12f;
            c.drawRect(r.left + in, r.top + in, r.left + in + (r.width() - 2 * in) * Math.min(1, charge), r.bottom - in, fill);
        }
    }

    /** Two people, for friends. */
    void people(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(0, colour, alpha);
        float s = size / 2;
        c.drawCircle(x - s * 0.3f, y - s * 0.35f, s * 0.3f, fill);
        r.set(x - s * 0.9f, y + s * 0.05f, x + s * 0.3f, y + s * 0.95f);
        c.drawRoundRect(r, s * 0.4f, s * 0.4f, fill);
        c.drawCircle(x + s * 0.45f, y - s * 0.45f, s * 0.24f, fill);
        r.set(x + s * 0.05f, y - s * 0.12f, x + s * 0.95f, y + s * 0.6f);
        c.drawRoundRect(r, s * 0.3f, s * 0.3f, fill);
    }

    /** Eight dashes round a point, as a spinner: restarting. */
    void spinner(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(size * 0.08f, colour, alpha);
        float in = size * 0.2f, out = size * 0.45f;
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
            c.drawLine(x + dx * in, y + dy * in, x + dx * out, y + dy * out, line);
        }
    }

    /** A TV screen on its stand, for Live TV and the inputs. */
    void tv(Canvas c, float x, float y, float size, int colour, float alpha) {
        pen(size * 0.07f, colour, alpha);
        r.set(x - size * 0.45f, y - size * 0.32f, x + size * 0.45f, y + size * 0.22f);
        c.drawRoundRect(r, size * 0.05f, size * 0.05f, line);
        c.drawLine(x - size * 0.18f, y + size * 0.36f, x + size * 0.18f, y + size * 0.36f, line);
    }
}
