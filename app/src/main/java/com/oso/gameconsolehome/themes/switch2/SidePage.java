package com.oso.gameconsolehome.themes.switch2;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.Trail;

import java.util.List;
import java.util.function.Supplier;

/** The console's page of sections down the left, with the one in focus's rows beside it: its settings, a player's page. */
final class SidePage extends Page {
    static final class Section {
        final String label;
        private final Supplier<List<Entry>> source;
        private String note;
        private boolean group;

        Section(String label, Supplier<List<Entry>> source) {
            this.label = label;
            this.source = source;
        }

        /** A smaller line under its name. */
        Section note(String text) {
            note = text;
            return this;
        }

        /** Set apart from the ones above by a rule. */
        Section group() {
            group = true;
            return this;
        }
    }

    /** One row of a section. */
    static final class Entry {
        final String label;
        final Runnable action;
        private String heading, value, about;
        private Bitmap picture;
        private int swatch;
        private Boolean chosen;

        /** action: what OK does, or null for a row that only tells. */
        Entry(String label, Runnable action) {
            this.label = label;
            this.action = action;
        }

        /** The title of the rows it's the first of. */
        Entry heading(String text) {
            heading = text;
            return this;
        }

        /** What it's set to, at its right. */
        Entry value(String text) {
            value = text;
            return this;
        }

        /** A second line, under its name beside a picture, or under the row without one. */
        Entry about(String text) {
            about = text;
            return this;
        }

        Entry picture(Bitmap b) {
            picture = b;
            return this;
        }

        Entry swatch(int colour) {
            swatch = colour;
            return this;
        }

        /** One of several to choose from. */
        Entry chosen(boolean on) {
            chosen = on;
            return this;
        }

        private float height() { return picture != null ? 139 : 113; }

        private float before() { return heading != null ? 100 : 0; }

        private float after() { return about != null && picture == null ? 70 : 0; }
    }

    private static final float SIDE_X = 200, SIDE_L = 131, SIDE_R = 607, SIDE_TOP = 160, SIDE_PITCH = 122.5f, SPLIT = 640;
    private static final float L = 705, R = 1728, TEXT = 728, VALUE_R = 1704, TOP = 192, OUT = 14, BAR = 1884;
    private static final int SIDE_ROOM = 6;

    private final Ui ui;
    private final Nav nav;
    private final Glyph glyph;
    private final Bitmap portrait;
    private final String title;
    private final Supplier<List<Section>> source;
    private final Paint side, sideNote, label, value, about;
    private final Trail sections = Ui.trail(), rows = Ui.trail();
    private final Spring sideScroll = new Spring(24), scroll = new Spring(24);
    private List<Section> all;
    private List<Entry> entries;
    private boolean inside;

    SidePage(Ui ui, Nav nav, Glyph glyph, Bitmap portrait, String title, Supplier<List<Section>> source) {
        this.ui = ui;
        this.nav = nav;
        this.glyph = glyph;
        this.portrait = portrait;
        this.title = title;
        this.source = source;
        side = ui.style(34);
        sideNote = ui.style(28);
        label = ui.style(37.5f);
        value = ui.style(37.5f);
        value.setTextAlign(Paint.Align.RIGHT);
        about = ui.style(29);
        all = source.get();
        entries = all.get(0).source.get();
    }

    /** Opens on this section. */
    SidePage at(int i) {
        sections.set(i);
        entries = all.get(i).source.get();
        return this;
    }

    @Override
    void refresh(Model model) {
        all = source.get();
        entries = all.get(sections.index()).source.get();
        if (rows.index() >= entries.size()) rows.set(Math.max(0, entries.size() - 1));
        if (!canEnter()) inside = false;
        scroll.to(target());
    }

    private boolean canEnter() { return !entries.isEmpty(); }

    @Override boolean animating() { return sections.fading() || rows.fading() || scroll.moving() || sideScroll.moving(); }

    @Override
    String[][] hints() {
        boolean acts = !inside ? canEnter() : entries.get(rows.index()).action != null;
        return acts ? super.hints() : new String[][] {Ui.BACK};
    }

    // ---------------------------------------------------------------- layout

    /** The top of row i, before scrolling. */
    private float top(int i) {
        float y = TOP;
        for (int j = 0; j <= i; j++) {
            y += entries.get(j).before();
            if (j < i) y += entries.get(j).height() + entries.get(j).after();
        }
        return y;
    }

    private float length() {
        if (entries.isEmpty()) return 0;
        int last = entries.size() - 1;
        return top(last) + entries.get(last).height() + entries.get(last).after() + 30 - TOP;
    }

    private float target() {
        float room = Ui.FOOT_LINE - TOP, most = Math.max(0, length() - room);
        if (most == 0) return 0;
        Entry e = entries.get(rows.index());
        float t = top(rows.index()) - e.before() - TOP, b = t + e.before() + e.height() + e.after(), s = scroll.target;
        if (t - 113 < s) s = t - 113;
        if (b + 113 > s + room) s = b + 113 - room;
        return Math.max(0, Math.min(most, s));
    }

    // ---------------------------------------------------------------- drawing

    @Override
    void draw(Canvas c, long now, float alpha) {
        sideScroll.step(now);
        scroll.step(now);
        c.save();
        c.clipRect(0, Ui.HEAD_LINE, Switch2View.W, Ui.FOOT_LINE);
        c.save();
        c.translate(0, -sideScroll.value);
        for (int i = 0; i < all.size(); i++) section(c, i, now, alpha);
        c.restore();
        ui.box(c, SPLIT - 1, 156, SPLIT + 1, 942, 0, ui.palette.line, alpha);
        c.translate(0, -scroll.value);
        for (int i = 0; i < entries.size(); i++) row(c, i, now, alpha);
        c.restore();
        ui.header(c, glyph, portrait, title, alpha);
        float room = Ui.FOOT_LINE - Ui.HEAD_LINE - 24, length = length() + TOP - Ui.HEAD_LINE;
        if (length > room + 24) {
            float size = room * room / length, at = Ui.HEAD_LINE + 12 + (room - size) * scroll.value / Math.max(1, length - room - 24);
            ui.box(c, BAR - 2, at, BAR + 2, at + size, 2, ui.palette.line, alpha);
        }
    }

    private void section(Canvas c, int i, long now, float a) {
        Section s = all.get(i);
        float t = SIDE_TOP + i * SIDE_PITCH, mid = t + SIDE_PITCH / 2, on = a * sections.at(i, now, !inside);
        boolean current = i == sections.index();
        if (s.group) ui.rule(c, 168, 568, t, a);
        if (on > 0) {
            ui.box(c, SIDE_L, t, SIDE_R, t + SIDE_PITCH, 16, ui.palette.focused, on);
            ui.ring(c, SIDE_L, t, SIDE_R, t + SIDE_PITCH, 16, on);
        }
        if (current) ui.box(c, 163, t + 18, 168, t + SIDE_PITCH - 18, 1, ui.palette.accent, a);
        int colour = current ? ui.palette.accent : ui.palette.text;
        Ui.text(c, Lettering.fit(s.label, side, SIDE_R - SIDE_X - 20), SIDE_X, mid + (s.note == null ? 12 : -4), side, colour, a);
        if (s.note != null) Ui.text(c, s.note, SIDE_X + 2, mid + 33, sideNote, ui.palette.soft, a);
    }

    private void row(Canvas c, int i, long now, float a) {
        Entry e = entries.get(i);
        float t = top(i), b = t + e.height(), mid = (t + b) / 2;
        if (t - e.before() - scroll.value > Ui.FOOT_LINE || b + e.after() - scroll.value < Ui.HEAD_LINE) return;
        if (e.heading != null) {
            ui.box(c, L, t - 53, L + 5, t - 19, 0, ui.palette.text, a);
            Ui.text(c, e.heading, TEXT - 2, t - 24, side, ui.palette.text, a);
        }
        // a row's upper rule is the one before's lower, unless something came between
        if (i == 0 || e.heading != null || entries.get(i - 1).after() > 0) ui.rule(c, L, R, t, a);
        ui.rule(c, L, R, b, a);
        float on = a * rows.at(i, now, inside);
        if (on > 0) {
            ui.box(c, L - OUT, t - 5, R + OUT, b + 5, 16, ui.palette.focused, on);
            ui.ring(c, L - OUT, t - 5, R + OUT, b + 5, 16, on);
        }
        float x = TEXT, right = VALUE_R;
        if (e.picture != null) {
            ui.picture(c, e.picture, TEXT, mid - 56, TEXT + 112, mid + 56, 4, a);
            x = TEXT + 145;
        } else if (e.swatch != 0) {
            ui.box(c, TEXT, mid - 26, TEXT + 90, mid + 26, 0, ui.palette.line, a);
            ui.box(c, TEXT + 2, mid - 24, TEXT + 88, mid + 24, 0, e.swatch, a);
            x = TEXT + 118;
        }
        boolean lit = e.chosen != null && e.chosen;
        if (e.chosen != null) {
            ui.frame(c, right - 40, mid - 20, right, mid + 20, 20, 2, lit ? ui.palette.accent : ui.palette.soft, a);
            if (lit) {
                ui.dot(c, right - 20, mid, 20, ui.palette.accent, a);
                ui.dot(c, right - 20, mid, 8, 0xffffffff, a);
            }
            right -= 70;
        }
        if (e.value != null) {
            String v = Lettering.fit(e.value, value, 460);
            Ui.text(c, v, right, mid + 13, value, ui.palette.accent, a);
            right -= value.measureText(v) + 30;
        }
        boolean under = e.about != null && e.picture == null;
        float baseline = e.about != null && !under ? mid - 9 : mid + 13;
        Ui.text(c, Lettering.fit(e.label, label, right - x), x, baseline, label, lit ? ui.palette.accent : ui.palette.text, a);
        if (e.about != null) Ui.text(c, Lettering.fit(e.about, about, under ? R - TEXT : right - x), x, under ? b + 42 : mid + 40, about, ui.palette.soft, a);
    }

    // ---------------------------------------------------------------- keys

    @Override
    void key(int k, boolean first) {
        boolean up = k == KeyEvent.KEYCODE_DPAD_UP;
        if (up || k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (!(inside ? pick(rows.index() + (up ? -1 : 1)) : show(sections.index() + (up ? -1 : 1)))) {
                if (first) nav.sound(Nav.Sound.LIMIT);
            } else nav.sound(Nav.Sound.MOVE);
        } else if (inside && k == KeyEvent.KEYCODE_DPAD_LEFT) {
            leave();
            nav.sound(Nav.Sound.MOVE);
        } else if (!inside && canEnter() && (k == KeyEvent.KEYCODE_DPAD_RIGHT || (Keys.ok(k) && first))) {
            inside = true;
            rows.set(0);
            nav.sound(Keys.ok(k) ? Nav.Sound.SELECT : Nav.Sound.MOVE);
        } else if (inside && Keys.ok(k) && first && entries.get(rows.index()).action != null) {
            nav.sound(Nav.Sound.SELECT);
            entries.get(rows.index()).action.run();
            refresh(null);
        }
    }

    private boolean pick(int i) {
        if (i < 0 || i >= entries.size()) return false;
        rows.to(i);
        scroll.to(target());
        return true;
    }

    private boolean show(int i) {
        if (i < 0 || i >= all.size()) return false;
        sections.to(i);
        rows.set(0);
        entries = all.get(i).source.get();
        scroll.set(0);
        sideScroll.to(Math.max(0, Math.min(all.size() - SIDE_ROOM, i - SIDE_ROOM + 2)) * SIDE_PITCH);
        return true;
    }

    private void leave() {
        inside = false;
        rows.set(0);
        scroll.to(0);
    }

    @Override
    boolean back() {
        if (!inside) return false;
        leave();
        return true;
    }
}
