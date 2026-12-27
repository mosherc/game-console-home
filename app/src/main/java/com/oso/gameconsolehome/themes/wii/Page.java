package com.oso.gameconsolehome.themes.wii;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.Keys;

/** One of the black pages behind the Wii button: its stripes, its tab at the top and its Back button at the foot. */
abstract class Page implements Screen {
    static final float HEAD = 145, FOOT = 878;
    private static final Shader ABOVE = Ui.down(0xff161815, Ui.BLACK), BELOW = Ui.down(Ui.BLACK, 0xff161815);

    final Ui ui;
    final Nav nav;
    final Flash pressed = new Flash();
    private final float backL, backR;
    private final Paint title;
    private final Path tab = new Path();

    /** backL, backR: the ends of its Back button. */
    Page(Ui ui, Nav nav, float backL, float backR) {
        this.ui = ui;
        this.nav = nav;
        this.backL = backL;
        this.backR = backR;
        title = Ui.style(ui.medium, 60);
    }

    void refresh(Model model) { }

    abstract void body(Canvas c, long now, float alpha);

    abstract void head(Canvas c, long now, float alpha);

    void foot(Canvas c, long now, float alpha) { }

    /** Whether the hand is on Back, 0 to 1. */
    abstract float onBack(long now);

    boolean animating(long now) { return pressed.going(now); }

    /** in: how far its head and foot have slid on; alpha: how much of it shows as it changes with another. */
    final void draw(Canvas c, long now, float in, float alpha) {
        ui.box(c, 0, 0, Ui.W, Ui.H, 0, Ui.BLACK, alpha);
        ui.stripes(c, 0, HEAD, Ui.W, FOOT, true, stripes() * in * alpha);
        body(c, now, in * alpha);
        c.save();
        c.translate(0, -(1 - in) * (HEAD + 8));
        ui.shade(c, 0, 0, Ui.W, HEAD, 0, ABOVE, alpha);
        head(c, now, alpha);
        ui.box(c, 0, HEAD, Ui.W, HEAD + 4, 0, Ui.WHITE, alpha);
        c.restore();
        c.save();
        c.translate(0, (1 - in) * (Ui.H - FOOT + 8));
        ui.shade(c, 0, FOOT, Ui.W, Ui.H, 0, BELOW, alpha);
        ui.box(c, 0, FOOT - 4, Ui.W, FOOT, 0, Ui.WHITE, alpha);
        ui.pill(c, backL, 893, backR, 1037, "Back", false, onBack(now), pressed.at(BACK, now), alpha);
        foot(c, now, alpha);
        c.restore();
    }

    static final int BACK = -1;

    float stripes() { return 0.1f; }

    /** A white tab standing on the head's line, with a title in it. */
    final void tab(Canvas c, float l, float r, String text, float alpha) {
        tab.rewind();
        tab.moveTo(l, HEAD);
        tab.lineTo(l, 62);
        tab.lineTo(r - 48, 62);
        tab.quadTo(r, 62, r, 110);
        tab.lineTo(r, HEAD);
        tab.close();
        ui.path(c, tab, Ui.WHITE, alpha);
        Ui.text(c, text, l + 16, 126, title, Ui.INK, alpha);
    }

    final float backX() { return Ui.lerp(backL, backR, 0.8f); }

    final void sound(Nav.Sound s) { nav.sound(s); }

    /** Back, by its button or the remote's; true if that's what it was. */
    final boolean leaves(int k, boolean first, boolean onBack) {
        if (!first || !(Keys.back(k) || (onBack && Keys.ok(k)))) return false;
        pressed.go(BACK);
        nav.back();
        return true;
    }

    static boolean vertical(int k) { return k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN; }
}
