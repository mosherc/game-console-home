package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.function.Consumer;

/** The PS4's white icons as paths, each drawn in a 100 x 100 box (Ps4Ui scales and colours them). */
enum Glyph {
    INFO(g -> g.oval(3, 0, 93, 90).poly(56, 82, 97, 99, 82, 58)
            .cut(h -> h.oval(40, 13, 56, 29).box(33, 36, 56, 45, 0).box(42, 36, 56, 68, 0).box(31, 63, 67, 72, 0))),
    /** Two dice with faces, the nearer one in front. */
    FRIENDS(g -> g.box(38, 2, 98, 62, 15).cut(h -> h.oval(56, 20, 65, 29).oval(76, 20, 85, 29).box(0, 30, 68, 100, 18))
            .box(4, 36, 62, 98, 15).cut(h -> h.oval(16, 52, 25, 61).oval(38, 52, 47, 61).smile(18, 60, 46, 84, 6))),
    TROPHY(g -> g.ring(7, 8, 41, 48, 9).ring(59, 8, 93, 48, 9).cut(h -> h.box(26, 0, 74, 60, 0))
            .cup().box(43, 58, 57, 84, 0).poly(38, 72, 62, 72, 70, 94, 30, 94)),
    TOOLBOX(g -> g.box(31, 14, 69, 40, 8).cut(h -> h.box(40, 23, 60, 50, 3))
            .box(2, 32, 98, 86, 9).cut(h -> h.box(0, 55, 100, 61, 0)).box(20, 49, 36, 68, 3).box(64, 49, 80, 68, 3)
            .cut(h -> h.box(25, 54, 31, 63, 1).box(69, 54, 75, 63, 1))),
    POWER(g -> g.arc(8, 12, 92, 96, -52, 284, 9).box(45, 2, 55, 48, 5)),
    POWER_OPTIONS(g -> g.arc(6, 10, 80, 84, -52, 284, 8).box(39, 0, 48, 42, 4)
            .cut(h -> h.oval(46, 46, 104, 104)).oval(50, 50, 100, 100)
            .cut(h -> h.oval(58, 71, 66, 79).oval(71, 71, 79, 79).oval(84, 71, 92, 79))),
    NOTE(g -> g.oval(4, 70, 36, 94).oval(60, 62, 92, 86).box(26, 8, 36, 82, 0).box(82, 4, 92, 74, 0).poly(26, 8, 92, 2, 92, 20, 26, 26)),
    SPEAKER(g -> g.poly(4, 34, 24, 34, 50, 10, 50, 90, 24, 66, 4, 66).arc(38, 28, 74, 72, -50, 100, 8).arc(34, 10, 94, 90, -50, 100, 8)),
    /** A keyboard with a controller over its corner. */
    DEVICES(g -> g.box(0, 10, 72, 56, 5)
            .cut(h -> {
                for (int row = 0; row < 3; row++) for (int col = 0; col < 5; col++) h.box(8 + col * 12, 18 + row * 11, 15 + col * 12, 24 + row * 11, 0);
            })
            .cut(h -> h.pad(35, 39, 105, 95)).pad(41, 45, 99, 89)),
    CONTROLLER(g -> g.pad(2, 14, 98, 86)),
    /** The console's four shapes: What's New. */
    SHAPES(g -> g.frame(5, 5, 43, 43, 6).triangle(76, 2, 97, 43, 55, 6)
            .line(5, 58, 43, 96, 6).line(43, 58, 5, 96, 6).ring(55, 56, 97, 98, 6)),
    /** The Library's bookshelf. */
    SHELF(g -> g.box(0, 0, 100, 92, 8).cut(h -> h.box(8, 8, 92, 40, 0).box(8, 46, 92, 78, 0).box(8, 84, 92, 100, 0))
            .books(19, 40).books(57, 78)),
    TV(g -> g.frame(0, 10, 100, 76, 8).box(30, 84, 70, 91, 0)),
    INPUT(g -> g.frame(0, 12, 100, 88, 8).poly(38, 32, 68, 50, 38, 68)),
    ALL(g -> g.box(4, 4, 46, 46, 5).box(54, 4, 96, 46, 5).box(4, 54, 46, 96, 5).box(54, 54, 96, 96, 5)),
    APPS(g -> g.box(4, 4, 46, 46, 5).box(54, 54, 96, 96, 5).frame(54, 4, 96, 46, 7).frame(4, 54, 46, 96, 7)),
    CLOCK(g -> g.oval(3, 3, 97, 97).cut(h -> h.box(46, 18, 54, 56, 0).box(26, 48, 54, 56, 0))),
    THEMES(g -> g.poly(30, 8, 40, 14, 60, 14, 70, 8, 98, 26, 86, 48, 76, 42, 76, 94, 24, 94, 24, 42, 14, 48, 2, 26)),
    SORT(g -> g.box(4, 14, 62, 24, 0).box(4, 38, 50, 48, 0).box(4, 62, 38, 72, 0).box(74, 14, 83, 78, 0).poly(60, 68, 97, 68, 78.5f, 92)),
    HIDDEN(g -> g.eye().line(14, 90, 86, 10, 8)),
    WRENCH(g -> g.oval(2, 2, 98, 98).cut(h -> h.line(28, 72, 62, 38, 13).oval(48, 18, 82, 52)).poly(62, 38, 72, 10, 90, 28)),
    DOWN(g -> g.box(38, 4, 62, 50, 0).poly(12, 46, 88, 46, 50, 94)),
    PLAY(g -> g.poly(14, 4, 92, 50, 14, 96)),
    CHEVRON(g -> g.line(6, 30, 50, 70, 8).line(50, 70, 94, 30, 8)),
    /** Two arrows chasing round: loading. */
    SYNC(g -> g.arc(14, 14, 86, 86, 200, 110, 11).arc(14, 14, 86, 86, 20, 110, 11).poly(62, 34, 98, 38, 90, 2).poly(38, 66, 2, 62, 10, 98)),
    STAR(g -> g.star());

    final Path path;

    Glyph(Consumer<Pen> draw) {
        Pen p = new Pen();
        draw.accept(p);
        path = p.path;
    }

    /** Builds a path from solid pieces, each added to what's there or cut out of it. */
    private static final class Pen {
        final Path path = new Path();
        private final Paint stroke = new Paint();
        private final RectF r = new RectF();

        Pen() { stroke.setStyle(Paint.Style.STROKE); }

        private Pen add(Path p) {
            path.op(p, Path.Op.UNION);
            return this;
        }

        Pen cut(Consumer<Pen> draw) {
            Pen hole = new Pen();
            draw.accept(hole);
            path.op(hole.path, Path.Op.DIFFERENCE);
            return this;
        }

        /** A path's outline as a solid piece, width across. */
        private Pen stroked(Path p, float width) {
            stroke.setStrokeWidth(width);
            Path solid = new Path();
            stroke.getFillPath(p, solid);
            return add(solid);
        }

        Pen box(float l, float t, float rr, float b, float radius) {
            Path p = new Path();
            p.addRoundRect(l, t, rr, b, radius, radius, Path.Direction.CW);
            return add(p);
        }

        Pen oval(float l, float t, float rr, float b) {
            Path p = new Path();
            p.addOval(l, t, rr, b, Path.Direction.CW);
            return add(p);
        }

        Pen poly(float... xy) {
            Path p = new Path();
            p.moveTo(xy[0], xy[1]);
            for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
            p.close();
            return add(p);
        }

        Pen line(float x0, float y0, float x1, float y1, float width) {
            Path p = new Path();
            p.moveTo(x0, y0);
            p.lineTo(x1, y1);
            return stroked(p, width);
        }

        /** An outlined rectangle within the bounds. */
        Pen frame(float l, float t, float rr, float b, float width) {
            return box(l, t, rr, b, 0).cut(h -> h.box(l + width, t + width, rr - width, b - width, 0));
        }

        Pen ring(float l, float t, float rr, float b, float width) {
            return arc(l + width / 2, t + width / 2, rr - width / 2, b - width / 2, 0, 359.9f, width);
        }

        Pen arc(float l, float t, float rr, float b, float from, float sweep, float width) {
            Path p = new Path();
            r.set(l, t, rr, b);
            p.addArc(r, from, sweep);
            return stroked(p, width);
        }

        Pen smile(float l, float t, float rr, float b, float width) { return arc(l, t, rr, b, 15, 150, width); }

        Pen triangle(float topX, float top, float right, float bottom, float left, float width) {
            Path p = new Path();
            p.moveTo(topX, top + width);
            p.lineTo(right - width / 2, bottom - width / 2);
            p.lineTo(left + width / 2, bottom - width / 2);
            p.close();
            return stroked(p, width);
        }

        Pen cup() {
            Path p = new Path();
            p.moveTo(24, 6);
            p.lineTo(76, 6);
            p.cubicTo(76, 40, 70, 62, 50, 62);
            p.cubicTo(30, 62, 24, 40, 24, 6);
            p.close();
            return add(p);
        }

        /** Spines standing on a shelf. */
        Pen books(float top, float bottom) {
            for (int i = 0; i < 6; i++) box(16 + i * 12, top, 22 + i * 12, bottom, 0);
            return this;
        }

        Pen eye() {
            Path p = new Path();
            p.moveTo(2, 50);
            p.quadTo(50, 4, 98, 50);
            p.quadTo(50, 96, 2, 50);
            p.close();
            return add(p).cut(h -> h.oval(33, 33, 67, 67)).oval(41, 41, 59, 59);
        }

        /** A DualShock seen from the front, within the bounds. */
        Pen pad(float l, float t, float rr, float b) {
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

        Pen star() {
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
}
