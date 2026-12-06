package com.oso.gameconsolehome.themes.ps5;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.KeyEvent;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Tween;

import java.util.List;

/**
 * The launcher's settings in the PS5's list style, over a darkened home: which console theme, how apps are
 * sorted, showing hidden apps again, and the TV's own settings. Theme opens a second list of every theme.
 */
final class Settings {
    interface Listener {
        void sound(Home.Sound s);

        void back();

        /** Every theme, {id, title}, in rotation order. */
        List<String[]> themes();

        String activeThemeId();

        void switchTheme(String id);

        AppHistory.SortMode appSort();

        void cycleSort();

        void openTvSettings();

        int hiddenApps();

        void showHiddenApps();
    }

    private static final int THEME = 0, SORT = 1, HIDDEN = 2, TV = 3, ROWS = 4;
    private static final float LEFT = 172, TITLE_BASELINE = 170, ROW_TOP = 240, ROW_H = 84, ROW_W = 1000, ROW_RADIUS = 14;
    private static final float TEXT_PAD = 32, ROW_BASELINE = 54, HINT_BASELINE = 1010;
    /** Lines that fit above the hint; a longer list scrolls with the focus. */
    private static final int VISIBLE = 8;
    private static final int BACKDROP = Color.argb(235, 14, 15, 18);

    private final Ps5Ui ui;
    private final Listener listener;
    private final Paint title, item, itemFocused, value, valueFocused, hint;
    private final Tween fade = new Tween();
    private boolean open, themes;
    private int index, first;

    Settings(Ps5Type type, Ps5Ui ui, Listener listener) {
        this.ui = ui;
        this.listener = listener;
        title = Ps5Type.style(type.light, 48, Color.WHITE);
        item = Ps5Type.style(type.light, 32, Color.WHITE);
        itemFocused = Ps5Type.style(type.roman, 32, Color.BLACK);
        value = Ps5Type.style(type.light, 28, Ps5Ui.DIM);
        value.setTextAlign(Paint.Align.RIGHT);
        valueFocused = new Paint(value);
        valueFocused.setColor(Color.argb(170, 0, 0, 0));
        hint = Ps5Type.style(type.light, 24, Ps5Ui.DIM);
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
        listener.back();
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
        Ps5Type.text(c, themes ? "Switch Theme" : "Settings", LEFT, TITLE_BASELINE, title, a);
        if (themes) {
            List<String[]> all = listener.themes();
            String active = listener.activeThemeId();
            int shown = Math.min(VISIBLE, all.size());
            first = Math.max(0, Math.min(Math.max(first, index - shown + 1), index));
            for (int i = first; i < first + shown; i++) row(c, i - first, i, all.get(i)[1], all.get(i)[0].equals(active) ? "Current" : null, a);
        } else {
            row(c, THEME, THEME, "Theme", activeTitle(), a);
            row(c, SORT, SORT, "App Sort", listener.appSort().label, a);
            int hidden = listener.hiddenApps();
            row(c, HIDDEN, HIDDEN, "Hidden Apps", hidden == 0 ? "None" : String.valueOf(hidden), a);
            row(c, TV, TV, "TV Settings", null, a);
        }
        Ps5Type.text(c, themes ? "OK: Switch    Back: Settings" : "OK: Select    Back: Close", LEFT, HINT_BASELINE, hint, a);
    }

    /** One line of the list at a slot, for entry i. */
    private void row(Canvas c, int slot, int i, String label, String v, float a) {
        float top = ROW_TOP + slot * ROW_H;
        boolean f = i == index;
        if (f) ui.box(c, LEFT, top, LEFT + ROW_W, top + ROW_H - 8, ROW_RADIUS, Ps5Ui.GLASS_FOCUS, a);
        Ps5Type.text(c, label, LEFT + TEXT_PAD, top + ROW_BASELINE, f ? itemFocused : item, a);
        if (v != null) Ps5Type.text(c, v, LEFT + ROW_W - TEXT_PAD, top + ROW_BASELINE, f ? valueFocused : value, a);
    }

    private String activeTitle() {
        String active = listener.activeThemeId();
        for (String[] t : listener.themes()) if (t[0].equals(active)) return t[1];
        return "";
    }

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode(), count = themes ? listener.themes().size() : ROWS;
        if (k == KeyEvent.KEYCODE_DPAD_UP && index > 0) {
            index--;
            listener.sound(Home.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN && index < count - 1) {
            index++;
            listener.sound(Home.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_BUTTON_B) {
            if (themes) {
                themes = false;
                index = THEME;
                listener.back();
            } else close();
        } else if (Home.ok(k) && e.getRepeatCount() == 0) {
            choose();
        }
        return true;
    }

    private void choose() {
        listener.sound(Home.Sound.SELECT);
        if (themes) {
            String id = listener.themes().get(index)[0];
            if (id.equals(listener.activeThemeId())) {
                themes = false;
                index = THEME;
            } else listener.switchTheme(id);
            return;
        }
        switch (index) {
            case THEME:
                themes = true;
                index = Math.max(0, indexOfActive());
                first = 0;
                break;
            case SORT:
                listener.cycleSort();
                break;
            case HIDDEN:
                listener.showHiddenApps();
                break;
            default:
                listener.openTvSettings();
        }
    }

    private int indexOfActive() {
        List<String[]> all = listener.themes();
        for (int i = 0; i < all.size(); i++) if (all.get(i)[0].equals(listener.activeThemeId())) return i;
        return -1;
    }
}
