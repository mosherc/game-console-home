package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.format.DateUtils;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What's under the selected tile, as the console puts a game's content there: for What's New, the shows to carry on
 * with and then what was opened lately; for an app, its own shows. Down goes into it.
 */
final class Feed {
    static final float TOP = 705, PITCH = 356;
    private static final float LEFT = 196, RIGHT = 1236, HEAD = 96, BODY = 240, HEAD_ICON = 64, PAD = 24;
    private static final int TITLE_LEADING = 46;
    private static final int ACTIVITIES = 8;
    /** Who's online, down the right of What's New. */
    private static final float SIDE_X = 1335, SIDE_R = 1779, SIDE_BASELINE = 727, SIDE_TOP = 754, SIDE_PITCH = 112, SIDE_PICTURE = 96;
    private static final int FRIENDS = 5;
    private static final int HEAD_FILL = Color.argb(175, 0, 78, 208), BODY_FILL = Color.argb(150, 0, 48, 168);

    /** A card: a show, or an item that was opened. */
    private static final class Card {
        final WatchNext.Item show;
        final HomeItem item;

        Card(WatchNext.Item show, HomeItem item) {
            this.show = show;
            this.item = item;
        }
    }

    private final Ps4Ui ui;
    private final Tiles tiles;
    private final Nav nav;
    private final Paint who, when, title, sub, presence;
    private final Trail trail = Ps4Ui.trail();
    private final List<Card> cards = new ArrayList<>();
    private List<HomeItem> all = new ArrayList<>();
    private boolean hub;

    Feed(Ps4Ui ui, Tiles tiles, Nav nav) {
        this.ui = ui;
        this.tiles = tiles;
        this.nav = nav;
        who = Lettering.style(ui.type.light, 31, Ps4Ui.TEXT);
        when = Lettering.style(ui.type.light, 25, Ps4Ui.SOFT);
        when.setTextAlign(Paint.Align.RIGHT);
        title = Lettering.style(ui.type.light, 38, Ps4Ui.TEXT);
        presence = Lettering.style(ui.type.light, 25, Ps4Ui.SOFT);
        sub = Lettering.style(ui.type.light, 28, Ps4Ui.SOFT);
    }

    void show(HomeItem of, Ps4Model model) {
        all = model.all;
        cards.clear();
        trail.set(0);
        WatchNext next = nav.watchNext();
        hub = of.kind == HomeItem.Kind.HUB;
        if (next != null && (hub || of.kind == HomeItem.Kind.APP)) {
            for (WatchNext.Item it : hub ? next.all() : next.forPackage(of.key)) cards.add(new Card(it, null));
        }
        if (hub) for (HomeItem it : model.recent.subList(0, Math.min(ACTIVITIES, model.recent.size()))) cards.add(new Card(null, it));
    }

    boolean isEmpty() { return cards.isEmpty(); }

    /** Whether nothing at all shows under the row, cards or friends. */
    boolean isBlank() { return cards.isEmpty() && !(hub && Gamer.friendsOnline() > 0); }

    boolean animating() { return trail.fading(); }

    int index() { return trail.index(); }

    void enter() { trail.set(0); }

    /** Draws the cards that show with the page scrolled down by scroll. */
    void draw(Canvas c, long now, float scroll, boolean focused, float alpha) {
        if (alpha <= 0) return;
        if (hub) friends(c, alpha);
        for (int i = 0; i < cards.size(); i++) {
            float t = TOP + i * PITCH;
            if (t - scroll > Ps4View.H || t + PITCH - scroll < 0) continue;
            card(c, cards.get(i), t, alpha);
            ui.frame(c, LEFT - 5, t - 5, RIGHT + 5, t + HEAD + BODY + 5, alpha * trail.at(i, now, focused));
        }
    }

    private void friends(Canvas c, float a) {
        int n = 0;
        for (Gamer.Friend f : Gamer.friends()) {
            if (!f.online || n == FRIENDS) continue;
            float t = SIDE_TOP + n++ * SIDE_PITCH, x = SIDE_X + SIDE_PICTURE + 18;
            ui.picture(c, f.picture(), SIDE_X, t, SIDE_X + SIDE_PICTURE, t + SIDE_PICTURE, a);
            Lettering.text(c, Lettering.fit(f.tag, who, SIDE_R - x), x, t + 38, who, a);
            Lettering.text(c, Lettering.fit(f.presence, presence, SIDE_R - x), x, t + 76, presence, a);
        }
        if (n > 0) Lettering.text(c, "Online Friends", SIDE_X, SIDE_BASELINE, sub, a);
    }

    private void card(Canvas c, Card card, float t, float a) {
        ui.box(c, LEFT, t, RIGHT, t + HEAD, HEAD_FILL, a);
        ui.box(c, LEFT, t + HEAD, RIGHT, t + HEAD + BODY, BODY_FILL, a);
        float iconT = t + (HEAD - HEAD_ICON) / 2, body = t + HEAD, x = LEFT + PAD + HEAD_ICON + 18, wide;
        String line, right, name, about;
        if (card.show != null) {
            WatchNext.Item s = card.show;
            int app = HomeItem.indexOf(all, s.packageName);
            if (app >= 0) tiles.draw(c, all.get(app), LEFT + PAD, iconT, HEAD_ICON, a);
            else ui.glyph(c, Glyph.PLAY, LEFT + PAD + HEAD_ICON / 2, t + HEAD / 2, 36, Ps4Ui.TEXT, a);
            Bitmap art = nav.watchNext().art(s);
            wide = BODY * 16 / 9;
            ui.box(c, LEFT, body, LEFT + wide, body + BODY, Color.BLACK, a * 0.4f);
            if (art != null) ui.picture(c, art, LEFT, body, LEFT + wide, body + BODY, a);
            else ui.glyph(c, Glyph.PLAY, LEFT + wide / 2, body + BODY / 2, 70, Ps4Ui.SOFT, a);
            line = s.appLabel;
            right = sentence(s.typeLabel());
            name = s.title;
            about = s.subtitle();
            if (s.progress() > 0) {
                float l = LEFT + wide + PAD, r = RIGHT - PAD, y = body + BODY - 36;
                ui.box(c, l, y, r, y + 8, Color.argb(130, 0, 20, 90), a);
                ui.box(c, l, y, Ps4Ui.lerp(l, r, s.progress()), y + 8, Ps4Ui.TEXT, a);
            }
        } else {
            HomeItem it = card.item;
            ui.picture(c, Gamer.picture(), LEFT + PAD, iconT, LEFT + PAD + HEAD_ICON, iconT + HEAD_ICON, a);
            wide = BODY;
            tiles.draw(c, it, LEFT, body, BODY, a);
            line = Gamer.tag() + (it.game ? " played a game." : " opened an application.");
            right = DateUtils.getRelativeTimeSpanString(it.lastOpened, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString();
            name = it.label;
            about = it.opens == 1 ? "Opened once" : "Opened " + it.opens + " times";
        }
        Lettering.text(c, right, RIGHT - PAD, t + 58, when, a);
        Lettering.text(c, Lettering.fit(line, who, RIGHT - PAD * 2 - x - when.measureText(right)), x, t + 59, who, a);
        float tx = LEFT + wide + PAD, room = RIGHT - PAD - tx;
        List<String> names = Lettering.wrap(name, title, room, 2);
        Lettering.lines(c, names, tx, body + 50, TITLE_LEADING, title, a, false);
        Lettering.text(c, Lettering.fit(about, sub, room), tx, body + 50 + names.size() * TITLE_LEADING, sub, a);
    }

    private static String sentence(String caps) { return caps.charAt(0) + caps.substring(1).toLowerCase(Locale.US); }

    /** False when the key leaves the feed for the row above. */
    boolean key(int k, boolean first) {
        int i = trail.index();
        if (k == KeyEvent.KEYCODE_DPAD_UP) {
            if (i == 0) return false;
            trail.to(i - 1);
            nav.sound(Nav.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (i < cards.size() - 1) {
                trail.to(i + 1);
                nav.sound(Nav.Sound.MOVE);
            }
        } else if (Keys.ok(k) && first) {
            Card card = cards.get(i);
            nav.sound(Nav.Sound.SELECT);
            if (card.show != null) nav.watch(card.show);
            else nav.launch(card.item);
        }
        return true;
    }
}
