package com.oso.gameconsolehome.themes.switch2;

import android.graphics.Path;

import com.oso.gameconsolehome.core.IconPen;

import java.util.function.Consumer;

/** The console's line icons as paths, each drawn in a 100 x 100 box, 60 px across in the dock (Ui scales and colours them). */
enum Glyph {
    CHAT(g -> g.frame(7, 7, 93, 93, 8).arc(33, 31, 67, 69, 48, 264, 11)),
    NEWS(g -> g.box(28, 7, 95, 92, 7).cut(h -> h.box(36, 15, 87, 84, 1)).cut(h -> h.box(0, 45, 36, 100, 0))
            .stroked(curl(), 8).box(44, 28, 78, 35, 0).box(44, 46, 78, 53, 0).box(44, 64, 78, 71, 0)),
    SHOP(g -> g.stroked(bag(), 8).stroked(handle(), 8)),
    ALBUM(g -> g.frame(2, 17, 98, 86, 8).stroked(hills(), 8)),
    SHARE(g -> g.line(6, 24, 6, 87, 8).line(94, 24, 94, 87, 8).box(2, 79, 98, 87, 0).box(2, 23, 13, 31, 0).box(87, 23, 98, 31, 0)
            .arc(20, -34, 80, 16, 55, 70, 7).arc(12, -22, 88, 34, 48, 84, 7).arc(16, -8, 84, 50, 55, 70, 7)),
    CONTROLLER(g -> g.stroked(joyCon(), 8).oval(31, 58, 47, 74).oval(53, 31, 61, 39).oval(64, 31, 72, 39).oval(53, 43, 61, 51).oval(64, 43, 72, 51)),
    CARD(g -> g.box(16, 7, 85, 93, 5).cut(h -> h.box(24, 15, 77, 85, 0)).poly(36, 67, 65, 67, 50.5f, 80)),
    GEAR(g -> {
        g.ring(18, 18, 82, 82, 8);
        for (int i = 0; i < 8; i++) {
            float x = (float) Math.cos(i * Math.PI / 4), y = (float) Math.sin(i * Math.PI / 4);
            g.line(50 + 30 * x, 50 + 30 * y, 50 + 46 * x, 50 + 46 * y, 8);
        }
    }),
    POWER(g -> g.arc(14, 18, 86, 90, -56, 292, 8).box(46, 7, 54, 50, 0)),
    GRID(g -> g.frame(4, 4, 45, 45, 5).frame(55, 4, 96, 45, 5).frame(4, 55, 45, 96, 5).frame(55, 55, 96, 96, 5)),
    SORT(g -> g.line(30, 8, 30, 90, 7).line(30, 92, 10, 70, 7).line(30, 92, 50, 70, 7).line(72, 92, 72, 10, 7).line(72, 8, 92, 30, 7).line(72, 8, 52, 30, 7)),
    INPUT(g -> g.frame(4, 14, 96, 74, 8).box(28, 82, 72, 90, 0)),
    PLAY(g -> g.poly(20, 8, 90, 50, 20, 92));

    final Path path;

    Glyph(Consumer<IconPen> draw) {
        IconPen p = new IconPen();
        draw.accept(p);
        path = p.path;
    }

    /** The newspaper's turned up edge. */
    private static Path curl() {
        Path p = new Path();
        p.moveTo(30, 48);
        p.lineTo(10, 48);
        p.lineTo(10, 76);
        p.cubicTo(10, 92, 31, 92, 31, 76);
        p.lineTo(31, 48);
        p.moveTo(20, 88);
        p.lineTo(80, 88);
        return p;
    }

    private static Path bag() {
        Path p = new Path();
        p.moveTo(15, 28);
        p.lineTo(85, 28);
        p.lineTo(91, 83);
        p.lineTo(9, 83);
        p.close();
        return p;
    }

    private static Path handle() {
        Path p = new Path();
        p.moveTo(35, 42);
        p.lineTo(35, 18);
        p.cubicTo(35, 2, 65, 2, 65, 18);
        p.lineTo(65, 42);
        return p;
    }

    private static Path hills() {
        Path p = new Path();
        p.moveTo(26, 84);
        p.lineTo(26, 60);
        p.cubicTo(26, 32, 57, 32, 57, 60);
        p.moveTo(55, 66);
        p.cubicTo(58, 48, 76, 50, 76, 66);
        p.lineTo(76, 84);
        return p;
    }

    private static Path joyCon() {
        Path p = new Path();
        p.moveTo(7, 74);
        p.lineTo(74, 7);
        p.lineTo(86, 17);
        p.cubicTo(96, 27, 95, 36, 88, 43);
        p.lineTo(43, 88);
        p.cubicTo(35, 96, 26, 95, 18, 87);
        p.close();
        return p;
    }
}
