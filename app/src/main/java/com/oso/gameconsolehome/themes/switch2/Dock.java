package com.oso.gameconsolehome.themes.switch2;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Trail;

/** The bar of round buttons under the row. Each pops up as the cursor's OK picks it. */
final class Dock {
    enum Item {
        ONLINE("Nintendo Switch Online", null, 403), CHAT("GameChat", Glyph.CHAT, 541), NEWS("News", Glyph.NEWS, 663),
        SHOP("Nintendo eShop", Glyph.SHOP, 785), ALBUM("Album", Glyph.ALBUM, 907), SHARE("GameShare", Glyph.SHARE, 1029),
        CONTROLLERS("Controllers", Glyph.CONTROLLER, 1152), CARDS("Virtual Game Cards", Glyph.CARD, 1272),
        SETTINGS("System Settings", Glyph.GEAR, 1395), SLEEP("Sleep Mode", Glyph.POWER, 1517);

        final String label;
        /** Its icon, or null for the red badge. */
        final Glyph glyph;
        final float x;

        Item(String label, Glyph glyph, float x) {
            this.label = label;
            this.glyph = glyph;
            this.x = x;
        }

        int colour(Palette p) {
            switch (this) {
                case CHAT: return p.orange;
                case NEWS: return p.green;
                case SHOP: return p.red;
                case ALBUM: return p.blue;
                case SHARE: return p.teal;
                default: return p.grey;
            }
        }
    }

    private static final Item[] ITEMS = Item.values();
    private static final float L = 333, TOP = 770, BOTTOM = 909, Y = 840, TAIL = 69, ICON = 60, BADGE = 48, RING = 62, LABEL_BASELINE = 951;
    private static final float ITEMS_IN = 8.72f, EACH = 0.165f, POP_MS = 260;
    private static final int RED = Color.rgb(227, 0, 16);

    private final Ui ui;
    private final Logo logo;
    private final Paint label, online;
    private final Trail trail = Ui.trail();
    private long pressedAt = -1;

    Dock(Ui ui, Logo logo) {
        this.ui = ui;
        this.logo = logo;
        label = ui.centred(37.5f);
        online = Lettering.style(ui.medium, 15, Color.WHITE);
        online.setTextAlign(Paint.Align.CENTER);
    }

    Item item() { return ITEMS[trail.index()]; }

    void first() { trail.set(0); }

    boolean move(int by) {
        int i = trail.index() + by;
        if (i < 0 || i >= ITEMS.length) return false;
        trail.to(i);
        return true;
    }

    void pressed(long now) { pressedAt = now; }

    boolean animating(long now) { return trail.fading() || (pressedAt >= 0 && now < pressedAt + POP_MS); }

    void draw(Canvas c, long now, float t, boolean focused, float alpha) {
        boolean entering = t >= 0;
        float along = entering ? (t - ITEMS_IN) / EACH : ITEMS.length;
        if (along <= 0) return;
        int last = Math.min(ITEMS.length - 1, (int) along);
        // the bar runs ahead of the icons as they land on it
        float reach = ITEMS[last].x + (last + 1 < ITEMS.length ? (ITEMS[last + 1].x - ITEMS[last].x) * Ui.clamp(along - last) : 0);
        ui.box(c, L, TOP, reach + TAIL, BOTTOM, (BOTTOM - TOP) / 2, ui.palette.dock, alpha * Ui.clamp(along));
        for (int i = 0; i <= last; i++) {
            Item it = ITEMS[i];
            float in = entering ? (along - i) * EACH : 1, a = alpha * Ui.clamp(in / 0.1f), y = Y - 26 * Home.drop(in);
            float on = a * trail.at(i, now, focused);
            if (on > 0 && it.glyph != null) ui.dot(c, it.x, y, RING, ui.palette.focused, on);
            float pop = i == trail.index() && pressedAt >= 0 ? (float) Math.sin(Math.PI * Ui.clamp((now - pressedAt) / POP_MS)) : 0;
            icon(c, it, y, 1 + 0.18f * pop, a);
            ui.ring(c, it.x - RING, y - RING, it.x + RING, y + RING, RING, on);
            if (focused && i == trail.index()) Ui.text(c, it.label, it.x, LABEL_BASELINE, label, ui.palette.accent, a);
        }
    }

    private void icon(Canvas c, Item it, float y, float scale, float a) {
        if (it.glyph != null) {
            ui.glyph(c, it.glyph, it.x, y, ICON * scale, it.colour(ui.palette), a);
            return;
        }
        ui.dot(c, it.x, y, BADGE * scale, RED, a);
        logo.mark(c, it.x, y - 7, 32 * scale, a);
        Lettering.text(c, "ONLINE", it.x, y + 24, online, a);
    }
}
