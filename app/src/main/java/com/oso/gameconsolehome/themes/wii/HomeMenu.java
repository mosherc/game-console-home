package com.oso.gameconsolehome.themes.wii;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Shader;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.Tween;

/** The HOME Menu, which comes down over whatever's on the screen when the remote's HOME Button is pressed. */
final class HomeMenu implements Screen {
    private static final int CLOSE = 0, MENU = 1, RESET = 2, STANDBY = 3, REMOTES = 4;
    private static final float HEAD = 175, FOOT = 840;
    /** Each button's bounds: Close, the three in the middle, and the remote's bar at the foot. */
    private static final float[][] BOUNDS = {{1500, 34, 1860, 142}, {221, 226, 826, 463}, {1092, 226, 1699, 463}, {655, 511, 1262, 751}, {0, FOOT, Ui.W, Ui.H}};
    private static final String[] NAMES = {"Close", "Wii Menu", "Reset", "Standby", "Wii Remote Settings"};
    /** Where up, down, left and right go from each. */
    private static final int[][] WAYS = {{CLOSE, RESET, MENU, CLOSE}, {CLOSE, STANDBY, MENU, RESET}, {CLOSE, STANDBY, MENU, RESET}, {MENU, REMOTES, MENU, RESET}, {STANDBY, REMOTES, REMOTES, REMOTES}};
    private static final int NAVY = 0xff24506e;

    private final Ui ui;
    private final Nav nav;
    private final Runnable toMenu;
    private final Shader sky = Ui.down(0xfff4fcff, 0xffcdeefb, 0xffa9dff5), lit = Ui.down(0xffffffff, 0xffe4f7ff, 0xffc5ecfb);
    private final Paint title, big, small, player;
    private final Tween shown = new Tween();
    private final Trail trail = Ui.trail();
    private boolean open;

    /** toMenu: leaves whatever is open for the Wii Menu. */
    HomeMenu(Ui ui, Nav nav, Runnable toMenu) {
        this.ui = ui;
        this.nav = nav;
        this.toMenu = toMenu;
        title = Ui.style(ui.medium, 76);
        big = Ui.centred(ui.medium, 72);
        small = Ui.centred(ui.medium, 52);
        player = Ui.style(ui.bold, 40);
    }

    boolean isOpen() { return open; }

    boolean animating() { return shown.value != shown.to || (open && trail.fading()); }

    void toggle() {
        if (open) {
            close();
            return;
        }
        open = true;
        trail.set(MENU);
        nav.sound(Nav.Sound.HOME);
        shown.to(1, 300, Tween.EASE);
    }

    private void close() {
        nav.sound(Nav.Sound.HOME_CLOSE);
        hide();
    }

    void hide() {
        open = false;
        shown.to(0, 250, Tween.EASE);
    }

    void draw(Canvas c, long now) {
        shown.step(now);
        float a = shown.value;
        if (a <= 0) return;
        ui.box(c, 0, 0, Ui.W, Ui.H, 0, Ui.BLACK, 0.72f * a);
        ui.stripes(c, 0, HEAD, Ui.W, FOOT, true, 0.07f * a);
        for (int i = MENU; i <= STANDBY; i++) button(c, i, big, 60, now, a);
        c.save();
        c.translate(0, -(1 - a) * HEAD);
        ui.box(c, 0, 0, Ui.W, HEAD, 0, Ui.BLACK, 1);
        ui.box(c, 0, HEAD - 4, Ui.W, HEAD, 0, 0xffd8d8d8, 1);
        Ui.text(c, "HOME Menu", 90, 118, title, Ui.WHITE, 1);
        button(c, CLOSE, small, 54, now, 1);
        c.restore();
        c.save();
        c.translate(0, (1 - a) * (Ui.H - FOOT));
        remote(c, now);
        c.restore();
    }

    private void button(Canvas c, int i, Paint style, float radius, long now, float alpha) {
        float[] b = BOUNDS[i];
        float on = trail.at(i, now, open), s = 1 + 0.05f * on, x = (b[0] + b[2]) / 2, y = (b[1] + b[3]) / 2;
        c.save();
        c.scale(s, s, x, y);
        ui.shade(c, b[0], b[1], b[2], b[3], radius, i == CLOSE || on > 0.5f ? lit : sky, alpha);
        ui.shade(c, b[0] + 14, b[1] + 10, b[2] - 14, y, radius - 12, lit, 0.6f * alpha);
        ui.frame(c, b[0], b[1], b[2], b[3], radius, 4 + 5 * on, on > 0 ? Ui.CYAN : 0xffe9f8ff, alpha);
        boolean house = i == CLOSE;
        if (house) ui.glyph(c, Glyph.HOUSE, b[0] + 72, y, 56, Ui.CYAN, alpha);
        Ui.text(c, NAMES[i], house ? x + 34 : x, y + style.getTextSize() * 0.36f, style, NAVY, alpha);
        c.restore();
    }

    /** The first player's remote lying along the foot, with its battery. */
    private void remote(Canvas c, long now) {
        float on = trail.at(REMOTES, now, open);
        ui.box(c, 0, FOOT, Ui.W, Ui.H, 0, Ui.BLACK, 1);
        ui.box(c, 0, FOOT, Ui.W, Ui.H, 0, Ui.CYAN, 0.3f * on);
        ui.box(c, 0, FOOT, Ui.W, FOOT + 4, 0, 0xffd8d8d8, 1);
        ui.box(c, 330, 905 - 20 * on, 496, Ui.H + 60, 30, 0xfff1f1f1, 1);
        ui.box(c, 405, 925 - 20 * on, 421, 965 - 20 * on, 4, 0xffcfcfcf, 1);
        ui.box(c, 393, 937 - 20 * on, 433, 953 - 20 * on, 4, 0xffcfcfcf, 1);
        ui.frame(c, 383, 990 - 20 * on, 443, 1050 - 20 * on, 30, 5, 0xffbdbdbd, 1);
        Ui.text(c, NAMES[REMOTES], 1030, 950, small, Ui.WHITE, 1);
        Ui.text(c, "P1", 850, 1030, player, Ui.WHITE, 1);
        ui.frame(c, 920, 996, 1040, 1036, 6, 4, Ui.WHITE, 1);
        for (int i = 0; i < 4; i++) ui.box(c, 928 + i * 27, 1004, 950 + i * 27, 1028, 0, Ui.CYAN, 1);
    }

    @Override
    public void key(int k, boolean first) {
        int way = k == KeyEvent.KEYCODE_DPAD_UP ? 0 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : k == KeyEvent.KEYCODE_DPAD_LEFT ? 2 : k == KeyEvent.KEYCODE_DPAD_RIGHT ? 3 : -1;
        if (way >= 0) {
            int to = WAYS[trail.index()][way];
            if (to == trail.index()) return;
            trail.to(to);
            nav.sound(Nav.Sound.HOVER);
        } else if (first && Keys.back(k)) close();
        else if (first && Keys.ok(k)) choose(trail.index());
    }

    private void choose(int i) {
        if (i == CLOSE) {
            close();
            return;
        }
        nav.sound(Nav.Sound.SELECT);
        hide();
        if (i == MENU) toMenu.run();
        else if (i == RESET) Dialogs.restart(nav);
        else if (i == STANDBY) nav.power(Nav.Power.SLEEP);
        else nav.launcher().openAccessories();
    }

    @Override
    public void point(PointF at) {
        float[] b = BOUNDS[trail.index()];
        if (trail.index() == REMOTES) at.set(1260, 950);
        else at.set(Ui.lerp(b[0], b[2], 0.8f), Ui.lerp(b[1], b[3], 0.62f));
    }
}
