package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.List;

/** The Options button's menu: a black panel in from the right with what can be done to the app in focus. */
final class OptionsMenu {
    private static final float LEFT = 1350, TEXT_X = 1379, FIRST_Y = 280, PITCH = 74, HALF = 41, FRAME_L = 1358, FRAME_R = 1805, SLIDE = 60;
    private static final int BLACK = Color.argb(247, 0, 0, 0);

    private final Ps4Ui ui;
    private final Nav nav;
    private final Paint text;
    private final Tween shown = new Tween();
    private final Trail trail = Ps4Ui.trail();
    private List<String> choices = new ArrayList<>();
    private HomeItem item;
    private boolean open;

    OptionsMenu(Ps4Ui ui, Nav nav) {
        this.ui = ui;
        this.nav = nav;
        text = Lettering.style(ui.type.light, 32, Ps4Ui.TEXT);
    }

    /** Only apps have options; the inputs, Live TV and the theme's own pages don't. */
    static boolean has(HomeItem it) { return it.kind == HomeItem.Kind.APP; }

    boolean isOpen() { return open; }

    /** How far in it is, 0 to 1. */
    float shown() { return shown.value; }

    boolean animating() { return shown.value != shown.to || (open && trail.fading()); }

    void openFor(HomeItem it) {
        item = it;
        choices = new ArrayList<>();
        // the console's order: Delete, then Information last; hiding is the launcher's own, so it goes first
        choices.add(AppActions.HIDE);
        if (it.removable) choices.add(AppActions.DELETE);
        choices.add(AppActions.INFO);
        trail.set(0);
        open = true;
        shown.to(1, 200, Tween.EASE);
        nav.sound(Nav.Sound.MENU_OPEN);
    }

    void close(boolean sound) {
        if (!open) return;
        open = false;
        shown.to(0, 160, Tween.EASE);
        if (sound) nav.sound(Nav.Sound.MENU_CLOSE);
    }

    void draw(Canvas c, long now) {
        shown.step(now);
        float a = shown.value;
        if (a <= 0) return;
        float dx = SLIDE * (1 - a);
        ui.box(c, LEFT + dx, 0, Ps4View.W, Ps4View.H, BLACK, a);
        ui.box(c, LEFT + dx, 0, LEFT + 2 + dx, Ps4View.H, Color.rgb(170, 175, 190), a);
        for (int i = 0; i < choices.size(); i++) {
            float y = FIRST_Y + i * PITCH;
            Lettering.text(c, choices.get(i), TEXT_X + dx, y + 11, text, a);
            ui.frame(c, FRAME_L + dx, y - HALF, FRAME_R + dx, y + HALF, a * trail.at(i, now, true));
        }
    }

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode(), i = trail.index();
        if (k == KeyEvent.KEYCODE_DPAD_UP && i > 0) move(i - 1);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN && i < choices.size() - 1) move(i + 1);
        else if (e.getRepeatCount() > 0) return true;
        else if (Keys.back(k) || Keys.options(k)) close(true);
        else if (Keys.ok(k)) {
            nav.sound(Nav.Sound.SELECT);
            close(false);
            nav.act(item, choices.get(i));
        }
        return true;
    }

    private void move(int i) {
        trail.to(i);
        nav.sound(Nav.Sound.MOVE);
    }
}
