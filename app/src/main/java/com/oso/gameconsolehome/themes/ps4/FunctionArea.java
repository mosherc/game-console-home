package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.ArrayList;
import java.util.List;

/**
 * The PS4's function area: a line of status along the top of the home, which Up opens into a row of icons with a
 * glimpse of each one's page above. Only the console's functions with something behind them on a TV are here; the
 * player's Xbox profile stands in for the account, as it does in the PS5 theme.
 */
final class FunctionArea {
    enum Item {
        NOTIFICATIONS("Notifications", Glyph.INFO, 216, true), FRIENDS("Friends", Glyph.FRIENDS, 744, true),
        PROFILE("Profile", null, 888, true), TROPHIES("Trophies", Glyph.TROPHY, 1322, true),
        SETTINGS("Settings", Glyph.TOOLBOX, 1470, false), POWER("Power", Glyph.POWER, 1560, false);

        final String label;
        /** Its icon, or null for the player's picture. */
        final Glyph glyph;
        /** Where it is in the closed line, and whether it shows there. */
        final float x;
        final boolean inLine;

        Item(String label, Glyph glyph, float x, boolean inLine) {
            this.label = label;
            this.glyph = glyph;
            this.x = x;
            this.inLine = inLine;
        }
    }

    private static final Item[] ITEMS = Item.values();
    private static final float LINE_Y = 102, LINE_SIZE = 38, LINE_PICTURE = 48, LINE_BASELINE = 111, NAME_X = 922, LEVEL_X = 1382;
    private static final float OPEN_Y = 732, PITCH = 158, SIZE = 52, FOCUSED = 96, PICTURE = 64, LABEL_BASELINE = 837;
    /** As it first shows on the way in, over the small row of tiles. */
    private static final float SMALL_Y = 264, SMALL_PITCH = 98, SMALL_SIZE = 32;
    private static final float HEADING_X = 194, HEADING_BASELINE = 145, CENTRE_BASELINE = 403;
    private static final float CARD_L = 440, CARD_R = 1480, CARD_T = 180, CARD_H = 130, CARD_PITCH = 142;
    private static final int CARDS = 3;
    /** The preview waits for the row to settle, then fades in (ms). */
    private static final long PREVIEW_WAIT = 400, PREVIEW_FADE = 250;

    private final Ps4Ui ui;
    private final WatchNext watchNext;
    private final Paint name, level, badge, label, heading, centre, card, cardSub, big;
    private int index;
    private long settledAt;

    FunctionArea(Ps4Ui ui, WatchNext watchNext) {
        this.ui = ui;
        this.watchNext = watchNext;
        SstType type = ui.type;
        name = Lettering.style(type.light, 29, Ps4Ui.TEXT);
        level = Lettering.style(type.light, 27, Ps4Ui.TEXT);
        badge = Lettering.style(type.roman, 23, Ps4Ui.TEXT);
        label = Lettering.style(type.light, 28, Ps4Ui.TEXT);
        label.setTextAlign(Paint.Align.CENTER);
        label.setShadowLayer(12, 0, 0, Color.rgb(90, 170, 255));
        heading = Lettering.style(type.light, 31, Color.rgb(200, 216, 255));
        centre = Lettering.style(type.light, 34, Ps4Ui.TEXT);
        centre.setTextAlign(Paint.Align.CENTER);
        card = Lettering.style(type.light, 32, Ps4Ui.TEXT);
        cardSub = Lettering.style(type.light, 25, Ps4Ui.SOFT);
        big = Lettering.style(type.light, 48, Ps4Ui.TEXT);
    }

    Item item() { return ITEMS[index]; }

    void focus(int i, long now) {
        index = i;
        settledAt = now + PREVIEW_WAIT;
    }

    boolean move(int by, long now) {
        int to = index + by;
        if (to < 0 || to >= ITEMS.length) return false;
        focus(to, now);
        return true;
    }

    boolean animating(long now) { return now < settledAt + PREVIEW_FADE; }

    /** Draws it opened by `open`, brought in from the entrance's small row by zoom (1 once the home's up). */
    void draw(Canvas c, long now, float open, float zoom, float alpha) {
        if (alpha <= 0) return;
        float line = (1 - Ps4Ui.clamp(open * 2.2f)) * zoom * alpha;
        for (int i = 0; i < ITEMS.length; i++) {
            Item it = ITEMS[i];
            float from = i - (ITEMS.length - 1) / 2f;
            float x = Ps4Ui.lerp(it.x, Ps4View.W / 2 + from * PITCH, open), y = Ps4Ui.lerp(LINE_Y, OPEN_Y, open);
            boolean on = i == index;
            float rest = it.glyph == null ? PICTURE : SIZE, shut = it.glyph == null ? LINE_PICTURE : LINE_SIZE;
            float size = Ps4Ui.lerp(shut, on ? FOCUSED : rest, open);
            float a = Ps4Ui.lerp(it.inLine ? 1 : 0, on ? 1 : Ps4Ui.RESTING, open);
            if (zoom < 1) {
                x = Ps4Ui.lerp(Ps4View.W / 2 + from * SMALL_PITCH, x, zoom);
                y = Ps4Ui.lerp(SMALL_Y, y, zoom);
                size = Ps4Ui.lerp(SMALL_SIZE, size, zoom);
                a = Ps4Ui.lerp(Ps4Ui.RESTING, a, zoom);
            }
            icon(c, it, x, y, size, a * alpha);
            if (on) Lettering.text(c, it.label, x, y + LABEL_BASELINE - OPEN_Y, label, alpha * Ps4Ui.clamp(open * 2 - 1));
        }
        Lettering.text(c, Lettering.fit(Gamer.tag(), name, 330), NAME_X, LINE_BASELINE, name, line);
        ui.glyph(c, Glyph.STAR, 1359, LINE_Y - 1, 25, Ps4Ui.GOLD, line);
        Lettering.text(c, Gamer.score(), LEVEL_X, LINE_BASELINE, level, line);
        preview(c, now, alpha * open * open);
    }

    private void icon(Canvas c, Item it, float x, float y, float size, float a) {
        if (it.glyph == null) {
            ui.picture(c, Gamer.picture(), x - size / 2, y - size / 2, x + size / 2, y + size / 2, a);
            ui.dot(c, x - size / 2 - 17, y, 7, Ps4Ui.ONLINE, a);
            return;
        }
        ui.glyph(c, it.glyph, x, y, size, Ps4Ui.TEXT, a);
        int count = it == Item.FRIENDS ? Gamer.friendsOnline() : 0;
        if (count > 0) {
            float up = y - size / 2 - 18;
            ui.dot(c, x - 13, up, 8, Ps4Ui.ONLINE, a);
            Lettering.text(c, String.valueOf(count), x + 5, up + 8, badge, a);
        }
    }

    // ---------------------------------------------------------------- the page's glimpse

    private void preview(Canvas c, long now, float alpha) {
        float a = alpha * Ps4Ui.clamp((now - settledAt) / (float) PREVIEW_FADE);
        if (a <= 0) return;
        switch (item()) {
            case NOTIFICATIONS: {
                heading(c, "New Notifications", a);
                List<WatchNext.Item> all = watchNext == null ? new ArrayList<>() : watchNext.all();
                if (all.isEmpty()) Lettering.text(c, "There are no notifications.", Ps4View.W / 2, CENTRE_BASELINE, centre, a);
                for (int i = 0; i < Math.min(CARDS, all.size()); i++) {
                    WatchNext.Item it = all.get(i);
                    card(c, i, watchNext.art(it), it.title, it.appAndMeta(), a);
                }
                break;
            }
            case FRIENDS: {
                heading(c, "Online Friends", a);
                int n = 0;
                for (Gamer.Friend f : Gamer.friends()) if (f.online && n < CARDS) card(c, n++, f.picture(), f.tag, f.presence, a);
                if (n == 0) Lettering.text(c, "There are no friends online.", Ps4View.W / 2, CENTRE_BASELINE, centre, a);
                break;
            }
            case PROFILE:
                heading(c, "Your Profile", a);
                ui.picture(c, Gamer.picture(), 770, 325, 900, 455, a);
                Lettering.text(c, Lettering.fit(Gamer.tag(), big, 800), 922, 407, big, a);
                break;
            case TROPHIES: {
                heading(c, "Recently Earned", a);
                List<Gamer.Game> games = Gamer.games();
                for (int i = 0; i < Math.min(CARDS, games.size()); i++) {
                    Gamer.Game g = games.get(i);
                    card(c, i, g.art(), g.name, Pages.earned(g), a);
                }
                if (games.isEmpty()) Lettering.text(c, "There are no trophies.", Ps4View.W / 2, CENTRE_BASELINE, centre, a);
                break;
            }
            default:
        }
    }

    private void heading(Canvas c, String text, float a) { Lettering.text(c, text, HEADING_X, HEADING_BASELINE, heading, a); }

    private void card(Canvas c, int slot, Bitmap picture, String title, String sub, float a) {
        float t = CARD_T + slot * CARD_PITCH, x = CARD_L + CARD_H + 22;
        ui.box(c, CARD_L, t, CARD_R, t + CARD_H, Ps4Ui.PANEL, a);
        if (picture != null) ui.picture(c, picture, CARD_L, t, CARD_L + CARD_H, t + CARD_H, a);
        else ui.glyph(c, item().glyph, CARD_L + CARD_H / 2, t + CARD_H / 2, 56, Ps4Ui.SOFT, a);
        ui.outline(c, CARD_L, t, CARD_R, t + CARD_H, 2, Ps4Ui.HAIRLINE, a);
        Lettering.text(c, Lettering.fit(title, card, CARD_R - x - 20), x, t + 50, card, a);
        Lettering.text(c, Lettering.fit(sub, cardSub, CARD_R - x - 20), x, t + 98, cardSub, a);
    }
}
