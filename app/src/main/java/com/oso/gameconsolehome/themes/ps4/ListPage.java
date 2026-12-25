package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.Trail;

import java.util.List;
import java.util.function.Supplier;

/** The PS4's list, which most of its pages are: Settings, Power, notifications. Measured at 1080p. */
final class ListPage extends Page {
    static final class Row {
        final String label;
        final Runnable action;
        private Glyph glyph;
        private Bitmap picture;
        private String value;
        private String about;
        private boolean group;

        /** action: what OK does, or null for a row that only tells. */
        Row(String label, Runnable action) {
            this.label = label;
            this.action = action;
        }

        Row icon(Glyph g) {
            glyph = g;
            return this;
        }

        Row picture(Bitmap b) {
            picture = b;
            return this;
        }

        /** What it's set to, at its right. */
        Row value(String v) {
            value = v;
            return this;
        }

        /** A longer explanation below its name. */
        Row about(String text) {
            about = text;
            return this;
        }

        /** Set apart from the rows above by a line. */
        Row group() {
            group = true;
            return this;
        }
    }

    private static final float L = 288, R = 1632, TOP = 168, BOTTOM = 926, ROW = 84, GROUP = 22;
    private static final float ICON_X = 332, ICON = 46, PICTURE = 64, TEXT_X = 385, BASELINE = 54, LINE_L = 374;
    private static final float ABOUT_LEADING = 38, ABOUT_FIRST = 95, ABOUT_FOOT = 4, VALUE_R = 1606, BAR_X = 1652;
    private static final float CENTRE_BASELINE = 553;

    private final Ps4Ui ui;
    private final Nav nav;
    private final Supplier<List<Row>> source;
    private final String empty;
    private final Paint label, value, about, centre;
    private final Trail trail = Ps4Ui.trail();
    private final Spring scroll = new Spring(20);
    private List<Row> rows;

    /** source: the rows, asked for again whenever something may have changed; empty: what to say with none. */
    ListPage(String title, Ps4Ui ui, Nav nav, String empty, Supplier<List<Row>> source) {
        super(title);
        this.ui = ui;
        this.nav = nav;
        this.empty = empty;
        this.source = source;
        label = Lettering.style(ui.type.light, 35, Ps4Ui.TEXT);
        value = Lettering.style(ui.type.light, 31, Ps4Ui.SOFT);
        value.setTextAlign(Paint.Align.RIGHT);
        about = Lettering.style(ui.type.light, 27, Color.rgb(190, 210, 255));
        centre = Lettering.style(ui.type.light, 34, Ps4Ui.TEXT);
        centre.setTextAlign(Paint.Align.CENTER);
        rows = source.get();
    }

    /** Opens with the focus on this row. */
    ListPage at(int i) {
        trail.set(i);
        scroll.set(target());
        return this;
    }

    @Override
    void refresh(Ps4Model model) {
        rows = source.get();
        if (trail.index() >= rows.size()) trail.set(Math.max(0, rows.size() - 1));
        scroll.to(target());
    }

    private List<String> about(Row r) { return Lettering.wrap(r.about, about, R - TEXT_X - 30, 4); }

    private float height(Row r) { return r.about == null ? ROW : ABOUT_FIRST + about(r).size() * ABOUT_LEADING - 11 + ABOUT_FOOT; }

    /** The top of row i, from the list's own top. */
    private float top(int i) {
        float y = 0;
        for (int j = 0; j < i; j++) y += height(rows.get(j)) + (rows.get(j + 1 < rows.size() ? j + 1 : j).group ? GROUP : 0);
        return y;
    }

    private float length() { return rows.isEmpty() ? 0 : top(rows.size() - 1) + height(rows.get(rows.size() - 1)); }

    /** Scrolls only as far as it must to keep the focus and the row beyond it in view. */
    private float target() {
        float room = BOTTOM - TOP, most = Math.max(0, length() - room);
        if (rows.isEmpty() || most == 0) return 0;
        float t = top(trail.index()), b = t + height(rows.get(trail.index()));
        float s = scroll.target;
        if (t - ROW < s) s = t - ROW;
        if (b + ROW > s + room) s = b + ROW - room;
        return Math.max(0, Math.min(most, s));
    }

    @Override boolean animating() { return trail.fading() || scroll.moving(); }

    @Override
    void draw(Canvas c, long now, float alpha) {
        if (rows.isEmpty()) {
            Lettering.text(c, empty, Ps4View.W / 2, CENTRE_BASELINE, centre, alpha);
            return;
        }
        scroll.step(now);
        float y = TOP - scroll.value;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            float h = height(r);
            if (i > 0 && r.group) y += GROUP;
            // rows fade at the list's ends as they scroll out
            float a = alpha * Math.min(Ps4Ui.clamp((y - TOP + ROW) / ROW), Ps4Ui.clamp((BOTTOM - y - h * 0.4f) / ROW));
            if (a > 0) row(c, r, y, h, a, trail.at(i, now, true), i == rows.size() - 1);
            y += h;
        }
        float length = length(), room = BOTTOM - TOP - 16;
        if (length > BOTTOM - TOP) {
            ui.box(c, BAR_X - 2, TOP + 2, BAR_X + 2, TOP + 2 + room, Ps4Ui.HAIRLINE, alpha * 0.7f);
            float from = scroll.value / length * room, size = (BOTTOM - TOP) / length * room;
            ui.box(c, BAR_X - 2, TOP + 2 + from, BAR_X + 2, TOP + 2 + from + size, Ps4Ui.TEXT, alpha);
        }
    }

    private void row(Canvas c, Row r, float y, float h, float a, float focus, boolean last) {
        float mid = y + 44;
        if (r.group) ui.hairline(c, LINE_L, R - 2, y - 11, a);
        if (r.picture != null) ui.picture(c, r.picture, ICON_X - PICTURE / 2, mid - PICTURE / 2, ICON_X + PICTURE / 2, mid + PICTURE / 2, a);
        else if (r.glyph != null) ui.glyph(c, r.glyph, ICON_X, mid, ICON, Ps4Ui.TEXT, a);
        float right = VALUE_R;
        if (r.value != null) {
            Lettering.text(c, r.value, right, y + BASELINE, value, a);
            right -= value.measureText(r.value) + 30;
        }
        Lettering.text(c, Lettering.fit(r.label, label, right - TEXT_X), TEXT_X, y + BASELINE, label, a);
        if (r.about != null) Lettering.lines(c, about(r), TEXT_X, y + ABOUT_FIRST, ABOUT_LEADING, about, a, false);
        if (!last) ui.hairline(c, LINE_L, R - 2, y + h + 1, a * (1 - focus));
        ui.frame(c, L - 3, y - 3, R + 3, y + h + 5, a * focus);
    }

    @Override
    void key(int k, KeyEvent e) {
        int i = trail.index();
        if (k == KeyEvent.KEYCODE_DPAD_UP && i > 0) move(i - 1);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN && i < rows.size() - 1) move(i + 1);
        else if (Keys.ok(k) && e.getRepeatCount() == 0 && i < rows.size() && rows.get(i).action != null) {
            nav.sound(Nav.Sound.SELECT);
            rows.get(i).action.run();
            refresh(null);
        }
    }

    private void move(int i) {
        trail.to(i);
        scroll.to(target());
        nav.sound(Nav.Sound.MOVE);
    }
}
