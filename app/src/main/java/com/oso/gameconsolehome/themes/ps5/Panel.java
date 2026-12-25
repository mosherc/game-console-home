package com.oso.gameconsolehome.themes.ps5;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.List;

/**
 * The PS5's pop-up list: a dark panel of rows, an optional title over them, the focused row outlined and
 * showing its description. The options menu ("...") and the power menu are both this. Measured on the 2020
 * reveal's power menu in 1080p: 652 wide, rows 98 apart, the focused one growing by its description's lines.
 */
final class Panel {
    interface Glyph {
        void draw(Canvas c, float cx, float cy, int colour, float alpha);
    }

    static final class Row {
        final String label, desc;
        final Glyph glyph;
        /** A rule above this row, setting it apart from those before. */
        final boolean apart;

        Row(String label, String desc, Glyph glyph, boolean apart) {
            this.label = label;
            this.desc = desc;
            this.glyph = glyph;
            this.apart = apart;
        }

    }

    interface Listener {
        void sound(Home.Sound s);

        /** A row was chosen; the panel has closed. Choosing and closing make no sound of their own. */
        void chosen(int index);

        /** Closed without a choice. */
        void dismissed();
    }

    /** Row heights: the power menu's rows carry an icon; the options menu's are plain text (2024, measured on a TV). */
    static final float ROW = 98, ROW_PLAIN = 71;
    static final float WIDTH = 652, WIDTH_PLAIN = 527;
    private static final float INSET = 13, RADIUS = 14, PAD_BOTTOM = 18;
    private static final float TITLE_BASELINE = 49, TITLE_TO_ROWS = 80, TITLE_X = 25;
    private static final float LABEL_X = 100, LABEL_X_PLAIN = 33, GLYPH_X = 52, CAP = 22;
    private static final float DESC_GAP = 43, DESC_LEADING = 34, DESC_RIGHT = 70;
    private static final int DESC_LINES = 4;
    /** How far the panel rises as it opens. */
    private static final float RISE = 8;
    private static final int FILL_TOP = Color.rgb(22, 23, 28), FILL_BOTTOM = Color.rgb(39, 40, 45);
    private static final int OUTLINE = Color.argb(48, 255, 255, 255), RULE = Color.argb(22, 255, 255, 255);

    private final Ps5Ui ui;
    private final Paint title, label, desc, fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF box = new RectF();
    private final Tween fade = new Tween();
    private Listener listener;
    private String heading;
    private List<Row> rows = new ArrayList<>();
    private List<List<String>> wrapped = new ArrayList<>();
    private float left, top, width, rowH, labelX;
    private int focus;
    private boolean open;
    /** Where the fill's gradient was last made for, so it's only made again when the panel moves or grows. */
    private float shadedTop = Float.NaN, shadedHeight;

    Panel(SstType type, Ps5Ui ui) {
        this.ui = ui;
        title = Lettering.style(type.light, 27, Color.argb(180, 255, 255, 255));
        label = Lettering.style(type.light, 30, Color.WHITE);
        desc = Lettering.style(type.light, 24, Color.argb(100, 255, 255, 255));
    }

    boolean isOpen() { return open; }

    boolean animating() { return fade.value != fade.to; }

    /** How far open, 0 to 1, as it fades in and out. */
    float shown() { return fade.value; }

    /** Opens with its top-left corner at (left, top); a null title leaves the rows at the top. */
    void open(String heading, List<Row> rows, int focus, float left, float top, Listener l) {
        this.heading = heading;
        this.rows = rows;
        this.focus = focus;
        this.left = left;
        this.top = top;
        this.listener = l;
        boolean glyphs = false;
        for (Row r : rows) glyphs |= r.glyph != null;
        width = glyphs ? WIDTH : WIDTH_PLAIN;
        rowH = glyphs ? ROW : ROW_PLAIN;
        labelX = glyphs ? LABEL_X : LABEL_X_PLAIN;
        wrapped = new ArrayList<>();
        for (Row r : rows) wrapped.add(r.desc == null ? null : Lettering.wrap(r.desc, desc, width - labelX - DESC_RIGHT, DESC_LINES));
        open = true;
        fade.to(1, 180, new DecelerateInterpolator());
    }

    /** Opens with its bottom at bottom instead, its height worked out from its rows. */
    void openAbove(String heading, List<Row> rows, int focus, float left, float bottom, Listener l) {
        open(heading, rows, focus, left, 0, l);
        top = bottom - height();
    }

    void close() {
        open = false;
        fade.to(0, 120, new LinearInterpolator());
    }

    private float height() {
        float h = (heading != null ? TITLE_TO_ROWS : INSET) + PAD_BOTTOM;
        for (int i = 0; i < rows.size(); i++) h += rowHeight(i);
        return h;
    }

    private float rowHeight(int i) {
        List<String> d = wrapped.get(i);
        return i == focus && d != null ? rowH + d.size() * DESC_LEADING - 2 : rowH;
    }

    void draw(Canvas c, long now) {
        fade.step(now);
        float a = fade.value;
        if (a <= 0) return;
        float y0 = top + RISE * (1 - a), h = height(), right = left + width;
        if (shadedTop != y0 || shadedHeight != h) {
            fill.setShader(new LinearGradient(left, y0 + h, right, y0, FILL_BOTTOM, FILL_TOP, Shader.TileMode.CLAMP));
            shadedTop = y0;
            shadedHeight = h;
        }
        fill.setAlpha(Math.round(250 * a));
        box.set(left, y0, right, y0 + h);
        c.drawRoundRect(box, RADIUS, RADIUS, fill);
        float y = y0;
        if (heading != null) {
            Lettering.text(c, heading, left + TITLE_X, y + TITLE_BASELINE, title, a);
            y += TITLE_TO_ROWS;
            rule(c, left + INSET, right - INSET, y - 14, a);
        } else {
            y += INSET;
        }
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            float rh = rowHeight(i);
            boolean f = i == focus;
            // the power menu rules off every row; the options menu only sets a group apart
            boolean ruled = r.apart || rowH == ROW;
            if (i > 0 && ruled && !f && i - 1 != focus) rule(c, left + labelX, right - 25, y, a);
            if (f) ui.outline(c, left + INSET, y, right - INSET, y + rh, 6, 2, OUTLINE, a);
            float baseline = y + rowH / 2 + CAP / 2;
            if (r.glyph != null) r.glyph.draw(c, left + GLYPH_X, y + rowH / 2, Color.WHITE, a);
            Lettering.text(c, Lettering.fit(r.label, label, width - labelX - 25), left + labelX, baseline, label, a);
            List<String> d = wrapped.get(i);
            if (f && d != null) Lettering.lines(c, d, left + labelX, baseline + DESC_GAP, DESC_LEADING, desc, a, false);
            y += rh;
        }
    }

    private void rule(Canvas c, float l, float r, float y, float a) {
        ui.box(c, l, y, r, y + 1, 0, RULE, a);
    }

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_DPAD_UP && focus > 0) {
            focus--;
            listener.sound(Home.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN && focus < rows.size() - 1) {
            focus++;
            listener.sound(Home.Sound.MOVE);
        } else if (Keys.ok(k) && e.getRepeatCount() == 0) {
            close();
            listener.chosen(focus);
        } else if (Keys.back(k) || Keys.options(k)) {
            close();
            listener.dismissed();
        }
        return true;
    }
}
