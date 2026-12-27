package com.oso.gameconsolehome.themes.wii;

import android.graphics.Path;

import com.oso.gameconsolehome.core.IconPen;

import java.util.function.Consumer;

/** The menu's pictures as paths, each in a 100 x 100 box (Ui scales and colours them). */
enum Glyph {
    MAIL(g -> g.box(0, 17, 100, 83, 8).cut(h -> h.stroked(line(-4, 32, 50, 58, 104, 32), 7))),
    CALENDAR(g -> {
        g.box(8, 12, 92, 90, 4);
        g.cut(h -> {
            for (int i = 0; i < 24; i++) h.box(14 + i % 6 * 12.4f, 18 + i / 6 * 13, 24 + i % 6 * 12.4f, 28 + i / 6 * 13, 0);
        });
    }),
    CARD(g -> g.poly(4, 0, 78, 0, 96, 20, 96, 100, 4, 100)),
    HOUSE(g -> g.poly(50, 6, 98, 52, 84, 52, 84, 94, 60, 94, 60, 64, 40, 64, 40, 94, 16, 94, 16, 52, 2, 52)),
    WRENCH(g -> g.line(34, 34, 84, 88, 17).oval(6, 6, 50, 50).cut(h -> h.poly(-6, 8, 12, -8, 34, 20, 20, 34)).cut(h -> h.oval(77, 80, 87, 90))),
    CONSOLE(g -> g.poly(22, 6, 84, 14, 78, 92, 12, 86).cut(h -> h.poly(66, 20, 71, 21, 67, 72, 62, 71))),
    SCREEN(g -> g.frame(4, 18, 96, 80, 7).box(30, 86, 70, 93, 0).poly(41, 36, 64, 49, 41, 62));

    final Path path;

    Glyph(Consumer<IconPen> draw) {
        IconPen p = new IconPen();
        draw.accept(p);
        path = p.path;
    }

    private static Path line(float... xy) {
        Path p = new Path();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        return p;
    }
}
