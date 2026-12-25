package com.oso.gameconsolehome.core;

import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.function.Consumer;

/** Draws an icon in a 100 x 100 square from solid pieces, each added to what's there or cut out of it. */
public final class IconPen {
    public final Path path = new Path();
    private final Paint stroke = new Paint();
    private final RectF r = new RectF();

    public IconPen() { stroke.setStyle(Paint.Style.STROKE); }

    public IconPen add(Path p) {
        path.op(p, Path.Op.UNION);
        return this;
    }

    public IconPen cut(Consumer<IconPen> draw) {
        IconPen hole = new IconPen();
        draw.accept(hole);
        path.op(hole.path, Path.Op.DIFFERENCE);
        return this;
    }

    /** A path's outline as a solid piece, width across. */
    public IconPen stroked(Path p, float width) {
        stroke.setStrokeWidth(width);
        Path solid = new Path();
        stroke.getFillPath(p, solid);
        return add(solid);
    }

    public IconPen box(float l, float t, float rr, float b, float radius) {
        Path p = new Path();
        p.addRoundRect(l, t, rr, b, radius, radius, Path.Direction.CW);
        return add(p);
    }

    public IconPen oval(float l, float t, float rr, float b) {
        Path p = new Path();
        p.addOval(l, t, rr, b, Path.Direction.CW);
        return add(p);
    }

    public IconPen poly(float... xy) {
        Path p = new Path();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        p.close();
        return add(p);
    }

    public IconPen line(float x0, float y0, float x1, float y1, float width) {
        Path p = new Path();
        p.moveTo(x0, y0);
        p.lineTo(x1, y1);
        return stroked(p, width);
    }

    /** An outlined rectangle within the bounds. */
    public IconPen frame(float l, float t, float rr, float b, float width) {
        return box(l, t, rr, b, 0).cut(h -> h.box(l + width, t + width, rr - width, b - width, 0));
    }

    public IconPen ring(float l, float t, float rr, float b, float width) {
        return arc(l + width / 2, t + width / 2, rr - width / 2, b - width / 2, 0, 359.9f, width);
    }

    public IconPen arc(float l, float t, float rr, float b, float from, float sweep, float width) {
        Path p = new Path();
        r.set(l, t, rr, b);
        p.addArc(r, from, sweep);
        return stroked(p, width);
    }

    public IconPen smile(float l, float t, float rr, float b, float width) { return arc(l, t, rr, b, 15, 150, width); }

    public IconPen triangle(float topX, float top, float right, float bottom, float left, float width) {
        Path p = new Path();
        p.moveTo(topX, top + width);
        p.lineTo(right - width / 2, bottom - width / 2);
        p.lineTo(left + width / 2, bottom - width / 2);
        p.close();
        return stroked(p, width);
    }

    public IconPen cup() {
        Path p = new Path();
        p.moveTo(24, 6);
        p.lineTo(76, 6);
        p.cubicTo(76, 40, 70, 62, 50, 62);
        p.cubicTo(30, 62, 24, 40, 24, 6);
        p.close();
        return add(p);
    }

    /** Spines standing on a shelf. */
    public IconPen books(float top, float bottom) {
        for (int i = 0; i < 6; i++) box(16 + i * 12, top, 22 + i * 12, bottom, 0);
        return this;
    }

    public IconPen eye() {
        Path p = new Path();
        p.moveTo(2, 50);
        p.quadTo(50, 4, 98, 50);
        p.quadTo(50, 96, 2, 50);
        p.close();
        return add(p).cut(h -> h.oval(33, 33, 67, 67)).oval(41, 41, 59, 59);
    }

    /** A DualShock seen from the front, within the bounds. */
    public IconPen pad(float l, float t, float rr, float b) {
        Path p = new Path();
        p.moveTo(24, 4);
        p.lineTo(38, 4);
        p.lineTo(42, 12);
        p.lineTo(58, 12);
        p.lineTo(62, 4);
        p.lineTo(76, 4);
        p.cubicTo(90, 4, 92, 24, 98, 72);
        p.cubicTo(100, 98, 82, 102, 76, 84);
        p.lineTo(68, 66);
        p.lineTo(32, 66);
        p.lineTo(24, 84);
        p.cubicTo(18, 102, 0, 98, 2, 72);
        p.cubicTo(8, 24, 10, 4, 24, 4);
        p.close();
        Matrix m = new Matrix();
        m.setScale((rr - l) / 100, (b - t) / 100);
        m.postTranslate(l, t);
        p.transform(m);
        return add(p);
    }

    public IconPen star() {
        Path p = new Path();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rad = i % 2 == 0 ? 50 : 23;
            float x = 50 + (float) Math.cos(a) * rad, y = 53 + (float) Math.sin(a) * rad;
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return add(p);
    }
}
