package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Path;

import com.oso.gameconsolehome.core.IconPen;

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

    Glyph(Consumer<IconPen> draw) {
        IconPen p = new IconPen();
        draw.accept(p);
        path = p.path;
    }
}
