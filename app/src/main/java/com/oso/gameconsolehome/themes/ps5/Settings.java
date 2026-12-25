package com.oso.gameconsolehome.themes.ps5;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.KeyEvent;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.LauncherSettings;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;

import java.util.List;

/**
 * The launcher's settings in the PS5's list style, over a darkened home: which console theme, how apps are
 * sorted, showing hidden apps again, and the TV's own settings. Theme opens a second list of every theme.
 */
final class Settings {
    interface Listener {
        void sound(Home.Sound s);
    }

    private static final int THEME = 0, SORT = 1, HIDDEN = 2, TV = 3, ROWS = 4;
    private static final float LEFT = 172, TITLE_BASELINE = 170, ROW_TOP = 240, ROW_H = 84, ROW_W = 1000, ROW_RADIUS = 14;
    private static final float TEXT_PAD = 32, ROW_BASELINE = 54, HINT_BASELINE = 1010;
    /** Lines that fit above the hint; a longer list scrolls with the focus. */
    private static final int VISIBLE = 8;
    private static final int BACKDROP = Color.argb(235, 14, 15, 18);

    private final Ps5Ui ui;
    private final Listener listener;
    private final LauncherSettings launcher;
    private final Paint title, item, itemFocused, value, valueFocused, hint;
    private final Tween fade = new Tween();
    private boolean open, themes;
    private int index, first;

    Settings(SstType type, Ps5Ui ui, LauncherSettings launcher, Listener listener) {
        this.ui = ui;
        this.launcher = launcher;
        this.listener = listener;
        title = Lettering.style(type.light, 48, Color.WHITE);
        item = Lettering.style(type.light, 32, Color.WHITE);
        itemFocused = Lettering.style(type.roman, 32, Color.BLACK);
        value = Lettering.style(type.light, 28, Ps5Ui.DIM);
        value.setTextAlign(Paint.Align.RIGHT);
        valueFocused = new Paint(value);
        valueFocused.setColor(Color.argb(170, 0, 0, 0));
        hint = Lettering.style(type.light, 24, Ps5Ui.DIM);
    }

    boolean isOpen() { return open; }

    boolean animating() { return fade.value != fade.to; }

    void open() {
        open = true;
        themes = false;
        index = 0;
        fade.to(1, 200, new LinearInterpolator());
        listener.sound(Home.Sound.SELECT);
    }

    private void close() {
        hide();
        listener.sound(Home.Sound.BACK);
    }

    /** Leaves without a sound, when something else takes the screen. */
    void hide() {
        open = false;
        fade.to(0, 200, new LinearInterpolator());
    }

    void draw(Canvas c, long now) {
        fade.step(now);
        float a = fade.value;
        if (a <= 0) return;
        ui.box(c, 0, 0, Ps5View.W, Ps5View.H, 0, BACKDROP, a);
        Lettering.text(c, themes ? "Switch Theme" : "Settings", LEFT, TITLE_BASELINE, title, a);
        if (themes) {
            List<String[]> all = launcher.themes();
            int active = launcher.activeTheme();
            int shown = Math.min(VISIBLE, all.size());
            first = Math.max(0, Math.min(Math.max(first, index - shown + 1), index));
            for (int i = first; i < first + shown; i++) row(c, i - first, i, all.get(i)[1], i == active ? "Current" : null, a);
        } else {
            row(c, THEME, THEME, "Theme", launcher.activeThemeTitle(), a);
            row(c, SORT, SORT, "App Sort", launcher.sortLabel(), a);
            row(c, HIDDEN, HIDDEN, "Hidden Apps", launcher.hiddenLabel(), a);
            row(c, TV, TV, "TV Settings", null, a);
        }
        Lettering.text(c, themes ? "OK: Switch    Back: Settings" : "OK: Select    Back: Close", LEFT, HINT_BASELINE, hint, a);
    }

    /** One line of the list at a slot, for entry i. */
    private void row(Canvas c, int slot, int i, String label, String v, float a) {
        float top = ROW_TOP + slot * ROW_H;
        boolean f = i == index;
        if (f) ui.box(c, LEFT, top, LEFT + ROW_W, top + ROW_H - 8, ROW_RADIUS, Ps5Ui.GLASS_FOCUS, a);
        Lettering.text(c, label, LEFT + TEXT_PAD, top + ROW_BASELINE, f ? itemFocused : item, a);
        if (v != null) Lettering.text(c, v, LEFT + ROW_W - TEXT_PAD, top + ROW_BASELINE, f ? valueFocused : value, a);
    }

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode(), count = themes ? launcher.themes().size() : ROWS;
        if (k == KeyEvent.KEYCODE_DPAD_UP && index > 0) {
            index--;
            listener.sound(Home.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN && index < count - 1) {
            index++;
            listener.sound(Home.Sound.MOVE);
        } else if (Keys.back(k)) {
            if (themes) {
                themes = false;
                index = THEME;
                listener.sound(Home.Sound.BACK);
            } else close();
        } else if (Keys.ok(k) && e.getRepeatCount() == 0) {
            choose();
        }
        return true;
    }

    private void choose() {
        listener.sound(Home.Sound.SELECT);
        if (themes) {
            if (index == launcher.activeTheme()) {
                themes = false;
                index = THEME;
            } else launcher.switchTheme(index);
            return;
        }
        switch (index) {
            case THEME:
                themes = true;
                index = launcher.activeTheme();
                first = 0;
                break;
            case SORT:
                launcher.cycleSort();
                break;
            case HIDDEN:
                launcher.showHiddenApps();
                break;
            default:
                launcher.openTvSettings();
        }
    }
}
