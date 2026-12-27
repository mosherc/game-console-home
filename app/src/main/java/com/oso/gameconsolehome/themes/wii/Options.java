package com.oso.gameconsolehome.themes.wii;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Shader;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Trail;

/** What the Wii button opens: Data Management and Wii Settings. */
final class Options extends Page {
    private static final float[] TILE_L = {242, 1105};
    private static final float W = 573, T = 295, B = 753, RULE = 626;
    private static final String[] NAMES = {"Data Management", "Wii Settings"};

    private final Shader paper = Ui.down(0xffececec, 0xffc6c6c6, 0xfff4f4f4, 0xffffffff);
    private final Paint name, logo, small;
    private final Trail trail = Ui.trail();
    private boolean below;

    Options(Ui ui, Nav nav) {
        super(ui, nav, 188, 670);
        name = Ui.centred(ui.medium, 56);
        logo = Ui.centred(ui.bold, 104);
        small = Ui.centred(ui.bold, 30);
    }

    @Override float stripes() { return 0.25f; }

    @Override void head(Canvas c, long now, float alpha) { Ui.text(c, "Wii", 1730, 142, logo, Ui.WHITE, alpha); }

    @Override
    void body(Canvas c, long now, float alpha) {
        for (int i = 0; i < 2; i++) tile(c, i, now, alpha);
    }

    private void tile(Canvas c, int i, long now, float alpha) {
        float l = TILE_L[i], r = l + W, x = (l + r) / 2, on = trail.at(i, now, !below), s = 1 + 0.04f * on;
        c.save();
        c.scale(s, s, x, (T + B) / 2);
        ui.box(c, l, T, r, B, 18, Ui.WHITE, alpha);
        ui.shade(c, l + 14, T + 14, r - 14, B - 14, 8, paper, alpha);
        ui.box(c, l + 14, RULE, r - 14, RULE + 3, 0, 0xffc4c4c4, alpha);
        ui.box(c, l + 14, RULE + 3, r - 14, B - 14, 6, 0xffafaffa, 0.8f * on * alpha);
        ui.frame(c, l + 6, T + 6, r - 6, B - 6, 14, 8, Ui.CYAN, alpha);
        if (i == 0) {
            ui.glyph(c, Glyph.CONSOLE, x - 140, 480, 170, 0xff9d9d9d, alpha);
            ui.glyph(c, Glyph.CARD, x + 18, 500, 84, 0xffa8a8a8, alpha);
            ui.box(c, x + 88, 455, x + 200, 545, 18, 0xff8e8e8e, alpha);
            Ui.text(c, "Wii", x + 144, 511, small, Ui.WHITE, alpha);
        } else ui.glyph(c, Glyph.WRENCH, x, 482, 250, 0xffa2a2a2, alpha);
        Ui.text(c, NAMES[i], x, 698, name, 0xff777777, alpha);
        ui.box(c, l, T, r, B, 18, Ui.WHITE, pressed.at(i, now) * alpha);
        c.restore();
    }

    @Override float onBack(long now) { return below ? 1 : 0; }

    @Override boolean animating(long now) { return super.animating(now) || trail.fading(); }

    @Override
    public void key(int k, boolean first) {
        if (leaves(k, first, below)) return;
        int i = trail.index();
        if (vertical(k)) {
            if (below == (k == KeyEvent.KEYCODE_DPAD_DOWN)) return;
            below = !below;
            sound(Nav.Sound.HOVER);
        } else if (!below && k == (i == 0 ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT)) {
            trail.to(1 - i);
            sound(Nav.Sound.HOVER);
        } else if (first && Keys.ok(k)) {
            pressed.go(i);
            sound(Nav.Sound.SELECT);
            nav.openPage(i == 0 ? Lists.data(ui, nav) : Lists.settings(ui, nav));
        }
    }

    @Override
    public void point(PointF at) {
        if (below) at.set(backX(), 990);
        else at.set(TILE_L[trail.index()] + W * 0.84f, 560);
    }
}
