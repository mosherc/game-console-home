package com.oso.gameconsolehome.themes.wii;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.Tween;

import java.util.Collections;
import java.util.List;

/** The channel that's open: its picture, and under it Wii Menu and Start. */
final class Banner implements Screen {
    /** Where it is on the screen, which its tile grows to. */
    static final RectF BOUNDS = new RectF(33, 14, 1897, 1066);
    private static final float BUTTONS_T = 838, BUTTONS_B = 999;
    private static final float[] BUTTON_L = {368, 1001}, BUTTON_R = {919, 1552};
    private static final int MENU = 0, START = 1;
    private static final long CHANGE_MS = 233;

    private final Ui ui;
    private final Channels channels;
    private final Nav nav;
    private final Path shape = shape();
    private final Shader bar = new LinearGradient(33, 0, 1897, 0, new int[] {0xffbcbdb1, 0xffe4e4dd, 0xfff3f3ef, 0xffe4e4dd, 0xffbcbdb1}, null, Shader.TileMode.CLAMP);
    private final Trail trail = Ui.trail();
    private final Flash pressed = new Flash(), turned = new Flash();
    private final Tween change = new Tween();
    private List<HomeItem> items = Collections.emptyList();
    private HomeItem item, before;
    private long shownAt;

    Banner(Ui ui, Channels channels, Nav nav) {
        this.ui = ui;
        this.channels = channels;
        this.nav = nav;
        change.set(1);
    }

    private static Path shape() {
        float[] top = {150, 24, 200, 23, 400, 19, 600, 17, 960, 14, 1320, 17, 1520, 19, 1720, 23, 1770, 24};
        float[] left = {118, 1052, 91, 1040, 75, 1028, 64, 1016, 56, 1004, 49, 992, 45, 980, 42, 968, 37, 850, 34, 700, 32, 540, 33, 400, 37, 250, 40, 146,
                42, 110, 45, 98, 50, 86, 56, 74, 65, 62, 76, 50, 92, 38, 122, 26};
        float[] right = new float[left.length], bottom = {1720, 1056, 1520, 1060, 960, 1065, 400, 1060, 200, 1056, 118, 1052};
        for (int i = 0; i < left.length; i += 2) {
            right[i] = Ui.W + 8 - left[left.length - 2 - i];
            right[i + 1] = left[left.length - 1 - i];
        }
        Path p = new Path();
        p.moveTo(122, 26);
        Ui.through(p, top);
        Ui.through(p, right);
        Ui.through(p, bottom);
        Ui.through(p, left);
        p.close();
        return p;
    }

    void set(List<HomeItem> all) {
        items = all;
        if (item == null) return;
        int i = HomeItem.indexOf(all, item.key);
        if (i >= 0) item = all.get(i);
    }

    /** Opens on this channel, with Start under the hand. */
    void show(int index) {
        item = items.get(index);
        before = null;
        change.set(1);
        trail.set(START);
        shownAt = SystemClock.uptimeMillis();
        preload(index);
    }

    /** Where the one showing is among the channels, or -1 if it's gone from them. */
    int index() { return item == null ? -1 : HomeItem.indexOf(items, item.key); }

    private void preload(int index) { for (int i = index - 1; i <= index + 1; i++) if (i >= 0 && i < items.size()) channels.load(items.get(i)); }

    private void turn(int by) {
        int to = index() + by;
        if (to < 0 || to >= items.size()) return;
        turned.go(by);
        nav.sound(Nav.Sound.PAGE);
        before = item;
        item = items.get(to);
        shownAt = SystemClock.uptimeMillis();
        change.set(0);
        change.to(1, CHANGE_MS, new LinearInterpolator());
        preload(to);
    }

    @Override
    public void key(int k, boolean first) {
        int on = trail.index();
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (on == START) focus(MENU);
            else if (first) turn(-1);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (on == MENU) focus(START);
            else if (first) turn(1);
        } else if (first && WiiView.pageKey(k) != 0) turn(WiiView.pageKey(k));
        else if (first && Keys.back(k)) nav.back();
        else if (first && Keys.ok(k)) {
            pressed.go(on);
            if (on == MENU) nav.back();
            else {
                nav.sound(Nav.Sound.SELECT);
                nav.launch(item);
            }
        }
    }

    private void focus(int button) {
        trail.to(button);
        nav.sound(Nav.Sound.HOVER);
    }

    @Override
    public void point(PointF at) { at.set(Ui.lerp(BUTTON_L[trail.index()], BUTTON_R[trail.index()], 0.8f), BUTTONS_B - 50); }

    boolean animating(long now) {
        return change.value < 1 || trail.fading() || pressed.going(now) || turned.going(now) || now - shownAt < 4200
                || (item != null && item.kind == HomeItem.Kind.INPUT);
    }

    void draw(Canvas c, long now, float alpha) {
        if (item == null || alpha <= 0) return;
        change.step(now);
        c.save();
        c.clipPath(shape);
        if (change.value < 1 && before != null) channels.banner(c, before, 10, alpha);
        channels.banner(c, item, (now - shownAt) / 1000f, alpha * change.value);
        c.clipRect(0, Channels.FLOOR, Ui.W, Ui.H);
        ui.shade(c, shape, bar, alpha);
        ui.stripes(c, 0, Channels.FLOOR, Ui.W, Ui.H, false, 0.3f * alpha);
        ui.box(c, 0, Channels.FLOOR, Ui.W, Channels.FLOOR + 3, 0, 0xff55554f, alpha);
        c.restore();
        for (int i = 0; i < 2; i++)
            ui.pill(c, BUTTON_L[i], BUTTONS_T, BUTTON_R[i], BUTTONS_B, i == MENU ? "Wii Menu" : "Start", true, trail.at(i, now, true), pressed.at(i, now), alpha);
        int i = index();
        if (i > 0) ui.arrow(c, -1, 530, turned.at(-1, now), alpha);
        if (i >= 0 && i < items.size() - 1) ui.arrow(c, 1, 530, turned.at(1, now), alpha);
    }
}
