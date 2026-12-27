package com.oso.gameconsolehome.themes.wii;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.view.KeyEvent;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** A settings page: four wide buttons to a page, the pages numbered at its foot. */
final class ListPage extends Page {
    private static final int ROWS = 4;
    private static final float L = 499, R = 1421, T = 185, H = 142, DY = 170.5f, ARROW_X = 1537, ARROW_Y = 512, PUSH = 1102;
    private static final float BOX_R = 1588, BOX_T = 893, BOX_W = 92, BOX_H = 75, BOX_DX = 111;

    private static final class Row {
        final Supplier<String> label;
        final boolean chosen;
        final Runnable action;

        Row(Supplier<String> label, boolean chosen, Runnable action) {
            this.label = label;
            this.chosen = chosen;
            this.action = action;
        }
    }

    private final String title;
    private final List<Row> rows = new ArrayList<>();
    private final Paint number, version;
    private final Trail trail = Ui.trail();
    private final Tween push = new Tween();
    private int page, from;
    private boolean below;

    ListPage(Ui ui, Nav nav, String title) {
        super(ui, nav, 332, 937);
        this.title = title;
        number = Ui.centred(ui.medium, 56);
        version = Ui.style(ui.medium, 42);
        push.set(1);
    }

    ListPage row(String label, Runnable action) { return row(() -> label, false, action); }

    /** label is read each time it's drawn, so the button can say what it's set to. */
    ListPage row(Supplier<String> label, boolean chosen, Runnable action) {
        rows.add(new Row(label, chosen, action));
        return this;
    }

    /** Opens with the hand on this one. */
    ListPage at(int row) {
        trail.set(row);
        page = row / ROWS;
        return this;
    }

    private int pages() { return (rows.size() + ROWS - 1) / ROWS; }

    @Override
    void head(Canvas c, long now, float alpha) {
        tab(c, 314, 1255, pages() > 1 ? title + " " + (page + 1) : title, alpha);
        Ui.text(c, "Ver. 4.3U", 1390, 122, version, Ui.WHITE, alpha);
    }

    @Override
    void body(Canvas c, long now, float alpha) {
        push.step(now);
        float p = Frames.PUSH.at(push.value);
        int side = Integer.compare(page, from);
        if (push.value < 1) rows(c, from, -side * PUSH * p, now, alpha * (1 - push.value));
        rows(c, page, side * PUSH * (1 - p), now, alpha * push.value);
        if (page > 0) ui.pointer(c, Ui.W - ARROW_X, ARROW_Y, -1, 0.9f, 0, alpha);
        if (page < pages() - 1) ui.pointer(c, ARROW_X, ARROW_Y, 1, 0.9f, 0, alpha);
    }

    private void rows(Canvas c, int p, float x, long now, float alpha) {
        for (int i = p * ROWS; i < Math.min(rows.size(), (p + 1) * ROWS); i++) {
            Row row = rows.get(i);
            float t = T + i % ROWS * DY;
            ui.row(c, L + x, t, R + x, t + H, row.label.get(), row.chosen, trail.at(i, now, !below), pressed.at(i, now), alpha);
        }
    }

    @Override
    void foot(Canvas c, long now, float alpha) {
        int n = pages();
        for (int i = 0; n > 1 && i < n; i++) {
            float l = BOX_R - BOX_W - (n - 1 - i) * BOX_DX;
            ui.box(c, l, BOX_T, l + BOX_W, BOX_T + BOX_H, 14, i == page ? Ui.WHITE : 0xff8a8a8a, alpha);
            Ui.text(c, String.valueOf(i + 1), l + BOX_W / 2, BOX_T + 58, number, i == page ? Ui.INK : 0xff333333, alpha);
        }
    }

    @Override float onBack(long now) { return below ? 1 : 0; }

    @Override boolean animating(long now) { return super.animating(now) || trail.fading() || push.value < 1; }

    @Override
    public void key(int k, boolean first) {
        if (leaves(k, first, below)) return;
        int i = trail.index(), end = Math.min(rows.size(), (page + 1) * ROWS);
        if (vertical(k)) {
            boolean down = k == KeyEvent.KEYCODE_DPAD_DOWN;
            if (below ? down : !down && i == page * ROWS) return;
            if (below || (down && i == end - 1)) below = !below;
            else trail.to(i + (down ? 1 : -1));
            sound(Nav.Sound.HOVER);
        } else if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) turn(k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
        else if (first && Keys.ok(k)) {
            pressed.go(i);
            sound(Nav.Sound.SELECT);
            rows.get(i).action.run();
        }
    }

    private void turn(int by) {
        int to = page + by;
        if (to < 0 || to >= pages()) return;
        from = page;
        page = to;
        trail.set(Math.min(rows.size() - 1, to * ROWS + trail.index() % ROWS));
        sound(Nav.Sound.CLICK);
        push.set(0);
        push.to(1, Frames.PUSH.ms, new LinearInterpolator());
    }

    @Override
    public void point(PointF at) {
        if (below) at.set(backX(), 990);
        else at.set(Ui.lerp(L, R, 0.82f), T + trail.index() % ROWS * DY + 95);
    }
}
