package com.oso.gameconsolehome.themes.switch2;

/** The console's two themes, sampled from its picture. */
enum Palette {
    BLACK("Basic Black", 0xff191919, 0xff1e1e1e, 0xff2c2c2c, 0xff2a2a2a, 0xff3a3a3a, 0xff191919, 0xff3c3c3c, 0xff2d2d2d,
            0xfff3f3f3, 0xffa0a0a0, 0xff505050, 0xff28c3f5,
            0xffdc7323, 0xff28b464, 0xffdc4b3c, 0xff4b96f0, 0xff28aaaf, 0xffb9b9be, 0xff626266, 0xff8cff00),
    WHITE("Basic White", 0xffeeeeee, 0xffeeeeee, 0xfff8f8f8, 0xfffbfbfb, 0xfff4f4f4, 0xfffbfbfb, 0xfffbfbfb, 0xfff3f3f3,
            0xff141414, 0xff757575, 0xffc6c6c6, 0xff1469dc,
            0xfff5960f, 0xff41b905, 0xfff0412d, 0xff2d73eb, 0xff14bec8, 0xff828282, 0xffc8c8c8, 0xff00dc00);

    final String label;
    final int background, page, dock, tile, tileEdge;
    /** Between a tile and the ring round it; under the row in focus; the panel that comes up from the foot. */
    final int gap, focused, sheet;
    final int text, soft, line, accent;
    final int orange, green, red, blue, teal, grey, off, lamp;

    Palette(String label, int background, int page, int dock, int tile, int tileEdge, int gap, int focused, int sheet, int text, int soft,
            int line, int accent, int orange, int green, int red, int blue, int teal, int grey, int off, int lamp) {
        this.label = label;
        this.background = background;
        this.page = page;
        this.dock = dock;
        this.tile = tile;
        this.tileEdge = tileEdge;
        this.gap = gap;
        this.focused = focused;
        this.sheet = sheet;
        this.text = text;
        this.soft = soft;
        this.line = line;
        this.accent = accent;
        this.orange = orange;
        this.green = green;
        this.red = red;
        this.blue = blue;
        this.teal = teal;
        this.grey = grey;
        this.off = off;
        this.lamp = lamp;
    }
}
