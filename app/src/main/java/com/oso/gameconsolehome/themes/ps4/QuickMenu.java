package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.LauncherSettings;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.Tween;

/** The Quick Menu, on the PS button: a deep blue panel in from the left over whatever was on screen. */
final class QuickMenu {
    private enum Entry {
        SOUND("Sound", Glyph.SPEAKER), DEVICES("Devices", Glyph.DEVICES), FRIENDS("Friends", Glyph.FRIENDS),
        NOTIFICATIONS("Notifications", Glyph.INFO), POWER("Power", Glyph.POWER), MUSIC("Music", Glyph.NOTE);

        final String label;
        final Glyph glyph;

        Entry(String label, Glyph glyph) {
            this.label = label;
            this.glyph = glyph;
        }
    }

    private static final Entry[] ENTRIES = Entry.values();
    /** The entries from here on are set apart by a line. */
    private static final int SECOND_GROUP = 2;
    private static final float RIGHT = 1602, TITLE_X = 98, TITLE_BASELINE = 115, TOP = 148, PITCH = 86, GAP = 41, L = 102, R = 534;
    private static final float ICON_X = 145, TEXT_X = 197, TOP_LINE = 136, FOOT_LINE = 972, FOOT_Y = 1002, SLIDE = 180;
    private static final int PANEL = Color.argb(247, 0, 10, 100);

    private final Ps4Ui ui;
    private final Nav nav;
    private final Pages pages;
    private final Paint title, text, value;
    private final Tween shown = new Tween();
    private final Trail trail = Ps4Ui.trail();
    private boolean open;

    QuickMenu(Ps4Ui ui, Nav nav, Pages pages) {
        this.ui = ui;
        this.nav = nav;
        this.pages = pages;
        title = Lettering.style(ui.type.light, 60, Ps4Ui.TEXT);
        text = Lettering.style(ui.type.light, 34, Ps4Ui.TEXT);
        value = Lettering.style(ui.type.light, 28, Ps4Ui.SOFT);
        value.setTextAlign(Paint.Align.RIGHT);
    }

    boolean isOpen() { return open; }

    float shown() { return shown.value; }

    boolean animating() { return shown.value != shown.to || (open && trail.fading()); }

    void open() {
        open = true;
        trail.set(0);
        shown.to(1, 220, Tween.EASE);
        nav.sound(Nav.Sound.MENU_OPEN);
    }

    void close(boolean sound) {
        if (!open) return;
        open = false;
        shown.to(0, 180, Tween.EASE);
        if (sound) nav.sound(Nav.Sound.MENU_CLOSE);
    }

    void draw(Canvas c, long now, Home home) {
        shown.step(now);
        float a = shown.value;
        if (a <= 0) return;
        c.save();
        c.translate(-SLIDE * (1 - a), 0);
        ui.box(c, -SLIDE, 0, RIGHT, Ps4View.H, PANEL, a);
        Lettering.text(c, "Quick Menu", TITLE_X, TITLE_BASELINE, title, a);
        ui.hairline(c, 0, RIGHT - 28, TOP_LINE, a);
        for (int i = 0; i < ENTRIES.length; i++) {
            float t = TOP + i * PITCH + (i >= SECOND_GROUP ? GAP : 0), mid = t + PITCH / 2;
            if (i == SECOND_GROUP) ui.hairline(c, L + 12, R - 12, t - GAP / 2, a);
            ui.glyph(c, ENTRIES[i].glyph, ICON_X, mid, 48, Ps4Ui.TEXT, a);
            Lettering.text(c, ENTRIES[i].label, TEXT_X, mid + 11, text, a);
            if (ENTRIES[i] == Entry.MUSIC) Lettering.text(c, nav.musicOn() ? "On" : "Off", R - 24, mid + 10, value, a);
            ui.frame(c, L - 2, t, R + 2, t + PITCH + 2, a * trail.at(i, now, true));
        }
        ui.hairline(c, 0, RIGHT - 28, FOOT_LINE, a);
        c.translate(0, FOOT_Y - Ps4Ui.FOOT_Y);
        ui.player(c, 96, a);
        c.restore();
        // the time stays up beside it, on black
        ui.box(c, 1683, 80, 1836, 122, Color.argb(200, 0, 0, 20), a);
        home.clock(c, a);
    }

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode(), i = trail.index();
        if (k == KeyEvent.KEYCODE_DPAD_UP && i > 0) move(i - 1);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN && i < ENTRIES.length - 1) move(i + 1);
        else if (e.getRepeatCount() > 0) return true;
        else if (Keys.back(k)) close(true);
        else if (Keys.ok(k)) choose(ENTRIES[i]);
        return true;
    }

    private void move(int i) {
        trail.to(i);
        nav.sound(Nav.Sound.MOVE);
    }

    private void choose(Entry e) {
        nav.sound(Nav.Sound.SELECT);
        LauncherSettings l = nav.launcher();
        // the music turns on or off in place; the rest leave the menu
        if (e != Entry.MUSIC) close(false);
        switch (e) {
            case SOUND: l.openSound(); break;
            case DEVICES: l.openAccessories(); break;
            case FRIENDS: nav.open(pages.friends()); break;
            case NOTIFICATIONS: nav.open(pages.notifications()); break;
            case POWER: nav.open(pages.power()); break;
            default: nav.toggleMusic();
        }
    }
}
