package com.oso.gameconsolehome.themes.switch2;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.ArrayList;
import java.util.List;

/** News: the TV's Watch Next shows as the console's cards. */
final class News extends Page {
    private static final int COLUMNS = 3;
    private static final float LEFT = 258, TOP = 160, W = 489, PITCH = 506, PICTURE = 275, H = 380, DOWN = 396, RADIUS = 16, OUT = 10;

    private final Ui ui;
    private final Nav nav;
    private final Paint title, about, name;
    private final Trail trail = Ui.trail();
    private final Spring scroll = new Spring(24);
    private List<WatchNext.Item> items = new ArrayList<>();

    News(Ui ui, Nav nav) {
        this.ui = ui;
        this.nav = nav;
        title = ui.style(32);
        about = ui.style(27);
        name = ui.style(37.5f);
        name.setTextAlign(Paint.Align.RIGHT);
    }

    @Override
    void refresh(Model model) {
        items = nav.watchNext() == null ? new ArrayList<>() : nav.watchNext().all();
        if (trail.index() >= items.size()) trail.set(Math.max(0, items.size() - 1));
        scroll.to(target());
    }

    private float target() {
        int row = trail.index() / COLUMNS, last = (items.size() - 1) / COLUMNS;
        float most = Math.max(0, TOP + last * DOWN + H + 28 - Ui.FOOT_LINE);
        return Math.min(most, Math.max(0, row * DOWN - 110));
    }

    @Override boolean animating() { return trail.fading() || scroll.moving(); }

    @Override String[][] hints() { return items.isEmpty() ? new String[][] {Ui.BACK} : super.hints(); }

    @Override
    void draw(Canvas c, long now, float alpha) {
        scroll.step(now);
        if (items.isEmpty()) {
            String s = "There is no news.";
            Ui.text(c, s, (Switch2View.W - title.measureText(s)) / 2, 560, title, ui.palette.soft, alpha);
        }
        c.save();
        c.clipRect(0, Ui.HEAD_LINE, Switch2View.W, Ui.FOOT_LINE);
        c.translate(0, -scroll.value);
        for (int i = 0; i < items.size(); i++) card(c, i, now, alpha);
        c.restore();
        ui.header(c, Glyph.NEWS, null, "News", alpha);
        ui.portrait(c, Gamer.picture(), 1763, 73, 37, alpha);
        Ui.text(c, Gamer.tag(), 1709, 88, name, ui.palette.soft, alpha);
    }

    private void card(Canvas c, int i, long now, float a) {
        float x = LEFT + i % COLUMNS * PITCH, y = TOP + i / COLUMNS * DOWN;
        if (y - scroll.value > Ui.FOOT_LINE || y + H - scroll.value < Ui.HEAD_LINE) return;
        WatchNext.Item it = items.get(i);
        float on = a * trail.at(i, now, true);
        if (on > 0) ui.box(c, x - OUT + 2, y - OUT + 2, x + W + OUT - 2, y + H + OUT - 2, RADIUS + OUT, ui.palette.gap, on);
        ui.box(c, x, y, x + W, y + H, RADIUS, ui.palette.dock, a);
        c.save();
        // the picture's foot is square against the words
        c.clipRect(x, y, x + W, y + PICTURE);
        ui.box(c, x, y, x + W, y + H, RADIUS, it.accentColor(), a);
        ui.picture(c, nav.watchNext().art(it), x, y, x + W, y + PICTURE + RADIUS, RADIUS, a);
        c.restore();
        ui.box(c, x + 16, y + 16, x + 64, y + 44, 3, 0xff000000, a);
        ui.glyph(c, Glyph.PLAY, x + 40, y + 30, 18, 0xffffffff, a);
        Ui.text(c, Lettering.fit(it.title, title, W - 48), x + 24, y + PICTURE + 44, title, ui.palette.text, a);
        Ui.text(c, Lettering.fit(it.appAndMeta(), about, W - 48), x + 24, y + PICTURE + 82, about, ui.palette.soft, a);
        ui.ring(c, x - OUT, y - OUT, x + W + OUT, y + H + OUT, RADIUS + OUT, on);
    }

    @Override
    void key(int k, boolean first) {
        int i = trail.index(), last = items.size() - 1;
        if (Keys.ok(k)) {
            if (!first || items.isEmpty()) return;
            nav.sound(Nav.Sound.LAUNCH);
            nav.watch(items.get(i));
            return;
        }
        int to = i;
        if (k == KeyEvent.KEYCODE_DPAD_LEFT && i % COLUMNS > 0) to = i - 1;
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && i % COLUMNS < COLUMNS - 1 && i < last) to = i + 1;
        else if (k == KeyEvent.KEYCODE_DPAD_UP && i >= COLUMNS) to = i - COLUMNS;
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN && i / COLUMNS < last / COLUMNS) to = Math.min(last, i + COLUMNS);
        if (to != i) {
            trail.to(to);
            scroll.to(target());
            nav.sound(Nav.Sound.MOVE);
        } else if (first) nav.sound(Nav.Sound.LIMIT);
    }
}
