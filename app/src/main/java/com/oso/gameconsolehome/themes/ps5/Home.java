package com.oso.gameconsolehome.themes.ps5;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;

import java.util.List;
import java.util.concurrent.Executor;

/**
 * The PS5's home: the Games and Media rows, the selected tile's art filling the screen with its buttons, and
 * the bar along the top. Plays the entrance that follows the boot and moves focus between the row, the
 * buttons and the bar.
 */
final class Home {
    enum Sound { MOVE, SELECT, BACK, TAB, TOAST, MENU_OPEN, MENU_CLOSE, CC_OPEN, CC_CLOSE }

    /** Everything the home and the pages it opens ask of the theme. */
    interface Listener extends Options.Actor, Explore.Listener, Search.Listener, Profile.Listener {
        void openWatchNext(WatchNext.Item item);
    }

    private enum Focus { ROW, BUTTONS, BAR, WIDGETS, CARDS }

    /** The entrance, on the boot's clock (seconds), from the 2020 reveal: the bar, then the hero, then the toast. */
    private static final float BAR_IN = 11.2f, BAR_SPAN = 0.25f, HERO_IN = 11.45f, HERO_SPAN = 0.25f;
    private static final float TOAST_IN = 11.75f, TOAST_OUT = 17.2f, TOAST_FADE_IN = 0.25f, TOAST_FADE_OUT = 0.3f;
    static final float INTRO_END = TOAST_OUT + TOAST_FADE_OUT;
    private static final String WELCOME = "Logged in to your PS5.";
    /** Any other toast: how long it stays. */
    private static final float TOAST_SECONDS = 4;
    /** The game the home opens on: the first after Explore. */
    private static final int FIRST = 1;

    /** The selected tile's name right of it, after a white badge saying what it is (as on the 2024 console). */
    private static final float LABEL_BASELINE = 274, LABEL_MAX = 900;
    /** Moving along the row hides the name at once; it fades back in once the selection rests (ms, from the 2024 console). */
    private static final long LABEL_WAIT = 160, LABEL_FADE = 200;
    private static final float BADGE_T = 248, BADGE_B = 279, BADGE_PAD = 11, BADGE_GAP = 11, BADGE_BASELINE = 270;
    /** The buttons under the hero: the main one and the options circle. */
    private static final float BUTTON_T = 845, BUTTON_B = 917, BUTTON_L = 172, BUTTON_W = 375, BUTTON_GAP = 17, BUTTON_BASELINE = 893;
    /** The chips at the right, level with the buttons: when last opened and how often. */
    private static final float CHIP_T = 862, CHIP_B = 917, CHIP_RIGHT = 1747, CHIP_GAP = 32, CHIP_RADIUS = 10;
    private static final float CHIP_PAD = 16, CHIP_ICON = 22, CHIP_ICON_GAP = 11, CHIP_BASELINE = 897;
    /** How dark the art goes behind the cards once they're lifted into view. */
    private static final float CARDS_DIM = 0.6f;
    private static final int BADGE_INK = Color.rgb(24, 24, 27);
    /** The options menu: right of the selected tile, level with its top; or over the "..." button. */
    private static final float MENU_GAP = 26, MENU_OVER_BUTTON = 16;

    private final Ps5Ui ui;
    private final Hero hero;
    private final Explore explore;
    private final Cards cards;
    /** How far the page has lifted, 0 to 1, for Explore's widgets or the cards: liftBy at 1. */
    private final Tween lift = new Tween();
    private float liftBy = Explore.LIFT;
    private final Panel menu;
    private final TileRow row;
    private final Tiles tiles;
    private final TopBar bar;
    private final Listener listener;
    private final WatchNext watchNext;
    private final Paint label, badge, buttonText, buttonFocused, chip;
    /** Fades the row in when the tab changes. */
    private final Tween rowFade = new Tween();
    private Ps5Model model;
    private int tab = TopBar.GAMES;
    private final int[] selection = {FIRST, 0};
    private final String[] selectedKey = new String[2];
    private Focus focus = Focus.ROW;
    private int button, barFocus, card;
    private String toast;
    private long toastAt;
    /** When the selected tile's name starts fading back in after a move. */
    private long labelAt;
    private boolean welcomed, mediaMoved;

    Tiles tiles() { return tiles; }

    Home(Context c, Ps5Type type, Ps5Ui ui, Executor worker, Runnable redraw, Listener listener, WatchNext watchNext) {
        this.ui = ui;
        this.listener = listener;
        this.watchNext = watchNext;
        hero = new Hero(c.getAssets(), type, ui, worker, redraw);
        tiles = new Tiles(ui, c.getAssets(), worker, redraw, watchNext);
        row = new TileRow(ui, tiles, redraw);
        bar = new TopBar(c, type, ui);
        label = Ps5Type.style(type.light, 30, Color.WHITE);
        badge = Ps5Type.style(type.medium, 18, BADGE_INK);
        buttonText = Ps5Type.style(type.medium, 29, Color.WHITE);
        buttonText.setTextAlign(Paint.Align.CENTER);
        buttonFocused = new Paint(buttonText);
        buttonFocused.setColor(Color.BLACK);
        chip = Ps5Type.style(type.medium, 20, Color.WHITE);
        menu = new Panel(type, ui);
        explore = new Explore(c, type, ui, tiles, listener);
        cards = new Cards(c, type, ui, tiles, watchNext);
        rowFade.set(1);
    }

    /** New rows (start, or the apps changed): each tab keeps the tile it had selected where it still can. */
    void set(Ps5Model m) {
        model = m;
        explore.set(m);
        cards.forget();
        for (int t = 0; t < 2; t++) {
            List<Ps5Model.Item> items = items(t);
            if (t == TopBar.MEDIA && !mediaMoved && !items.isEmpty()
                    && items.get(0).kind == Ps5Model.Kind.WATCH_NEXT) {
                selection[t] = 0;
            } else {
                int i = indexOf(items, selectedKey[t]);
                selection[t] = i >= 0 ? i : Math.min(selection[t], items.size() - 1);
            }
            selectedKey[t] = items.get(selection[t]).key;
        }
        showTab();
    }

    /** The boot is starting: the home will come in on its clock, on the first game. */
    void startIntro() {
        tab = TopBar.GAMES;
        focus = Focus.ROW;
        welcomed = false;
        if (model != null) {
            selection[tab] = Math.min(FIRST, items(tab).size() - 1);
            selectedKey[tab] = items(tab).get(selection[tab]).key;
            showTab();
        }
    }

    /** Focus back on the selected tile, the page lowered: the Control Center's Home. */
    void toRow() {
        if (focus == Focus.WIDGETS || focus == Focus.CARDS) settle();
        if (menu.isOpen()) menu.close();
        focus = Focus.ROW;
    }

    void toast(String text) {
        toast = text;
        toastAt = SystemClock.uptimeMillis();
    }

    private List<Ps5Model.Item> items(int t) { return t == TopBar.GAMES ? model.games : model.media; }

    private static int indexOf(List<Ps5Model.Item> items, String key) {
        if (key == null) return -1;
        for (int i = 0; i < items.size(); i++) if (items.get(i).key.equals(key)) return i;
        return -1;
    }

    private Ps5Model.Item selected() { return model == null ? null : items(tab).get(selection[tab]); }

    private void showTab() {
        row.set(items(tab), selection[tab]);
        updateHero();
    }

    private void updateHero() {
        Ps5Model.Item it = selected();
        if (it == null) return;
        if (focus == Focus.CARDS) {
            WatchNext.Item wn = cards.watchNextAt(it, card);
            if (wn != null) {
                hero.showWatchNext(wn, watchNext != null ? watchNext.art(wn) : null);
                return;
            }
        }
        if (it.kind == Ps5Model.Kind.WATCH_NEXT && watchNext != null && !watchNext.isEmpty()) {
            WatchNext.Item top = watchNext.all().get(0);
            hero.showWatchNext(top, watchNext.art(top));
        } else {
            hero.show(it);
        }
    }

    /** Something is moving, so the screen needs drawing again next frame. */
    boolean animating(long now) {
        return row.animating() || hero.animating() || menu.animating() || rowFade.value != rowFade.to
                || lift.value != lift.to || explore.animating() || now < labelAt + LABEL_FADE
                || (toast != null && now - toastAt < TOAST_SECONDS * 1000);
    }

    // ---------------------------------------------------------------- drawing

    /** Draws the home; t is the boot's clock while the entrance plays, else negative. */
    void draw(Canvas c, long now, float t) {
        if (model == null) return;
        float heroA = phase(t, HERO_IN, HERO_SPAN), barA = phase(t, BAR_IN, BAR_SPAN);
        Ps5Model.Item it = selected();
        boolean exploring = it.kind == Ps5Model.Kind.EXPLORE;
        hero.draw(c, now);
        rowFade.step(now);
        lift.step(now);
        // the art darkens under the cards as they rise
        if (!exploring && lift.value > 0) ui.box(c, 0, 0, Ps5View.W, Ps5View.H, 0, Color.BLACK, CARDS_DIM * lift.value);
        // entering Explore's widgets or the cards lifts the page, the row and the bar leaving over the top
        float stay = 1 - lift.value;
        c.save();
        c.translate(0, -liftBy * lift.value);
        hero.front(c, heroA);
        if (exploring) {
            explore.draw(c, now, heroA * rowFade.value);
        } else {
            if (it.kind == Ps5Model.Kind.WATCH_NEXT) updateHero();
            if (hasCards(it)) cards.draw(c, it, focus == Focus.CARDS ? card : -1, heroA);
            buttons(c, it, heroA);
            chips(c, it, heroA);
        }
        row.draw(c, now, t, focus == Focus.ROW, rowFade.value * stay);
        // the menu takes the name's place beside the tile
        label(c, it, heroA * rowFade.value * (1 - menu.shown()) * stay * Boot.clamp((now - labelAt) / (float) LABEL_FADE, 0, 1));
        bar.draw(c, tab, focus == Focus.BAR ? barFocus : -1, barA * stay);
        c.restore();
        menu.draw(c, now);
    }

    /** How far into a step of the entrance (eased), or 1 with no entrance playing. */
    private static float phase(float t, float from, float span) {
        if (t < 0) return 1;
        float p = Boot.clamp((t - from) / span, 0, 1);
        return p * p * (3 - 2 * p);
    }

    private void buttons(Canvas c, Ps5Model.Item it, float a) {
        if (a <= 0) return;
        boolean on = focus == Focus.BUTTONS;
        boolean main = on && button == 0;
        float h = BUTTON_B - BUTTON_T;
        ui.box(c, BUTTON_L, BUTTON_T, BUTTON_L + BUTTON_W, BUTTON_B, h / 2, main ? Ps5Ui.GLASS_FOCUS : Ps5Ui.GLASS, a);
        Ps5Type.text(c, mainLabel(it), BUTTON_L + BUTTON_W / 2, BUTTON_BASELINE, main ? buttonFocused : buttonText, a);
        if (!Options.has(it)) return;
        boolean dots = on && button == 1;
        float l = BUTTON_L + BUTTON_W + BUTTON_GAP;
        ui.box(c, l, BUTTON_T, l + h, BUTTON_B, h / 2, dots ? Ps5Ui.GLASS_FOCUS : Ps5Ui.GLASS, a);
        ui.dots(c, l + h / 2, (BUTTON_T + BUTTON_B) / 2, dots ? Color.BLACK : Color.WHITE, a);
    }

    private boolean hasCards(Ps5Model.Item it) {
        return it.opens() || (it.kind == Ps5Model.Kind.WATCH_NEXT && cards.count(it) > 0);
    }

    private static String mainLabel(Ps5Model.Item it) {
        if (it.kind == Ps5Model.Kind.WATCH_NEXT) return "Resume";
        return (it.kind == Ps5Model.Kind.APP || it.kind == Ps5Model.Kind.INPUT) && it.game ? "Play Game" : "Open";
    }

    private void chips(Canvas c, Ps5Model.Item it, float a) {
        if (a <= 0 || !it.opens() || it.lastOpened <= 0) return;
        float left = chip(c, CHIP_RIGHT, true, ago(System.currentTimeMillis() - it.lastOpened), a);
        chip(c, left - CHIP_GAP, false, String.valueOf(Math.max(1, it.opens)), a);
    }

    /** One chip ending at right, an icon and its text; returns its left edge. */
    private float chip(Canvas c, float right, boolean clock, String text, float a) {
        float left = right - (CHIP_PAD + CHIP_ICON + CHIP_ICON_GAP + chip.measureText(text) + CHIP_PAD);
        ui.box(c, left, CHIP_T, right, CHIP_B, CHIP_RADIUS, Ps5Ui.CHIP, a);
        float cx = left + CHIP_PAD + CHIP_ICON / 2, cy = (CHIP_T + CHIP_B) / 2;
        if (clock) ui.clock(c, cx, cy, CHIP_ICON, Color.WHITE, a);
        else ui.play(c, cx, cy, CHIP_ICON, Color.WHITE, a);
        Ps5Type.text(c, text, left + CHIP_PAD + CHIP_ICON + CHIP_ICON_GAP, CHIP_BASELINE, chip, a);
        return left;
    }

    /** How long ago, as briefly as the console puts its times: "5m ago", "2h ago", "3d ago". */
    static String ago(long ms) {
        long m = ms / 60_000;
        if (m < 1) return "Just now";
        if (m < 60) return m + "m ago";
        if (m < 60 * 24) return m / 60 + "h ago";
        if (m < 60 * 24 * 30) return m / (60 * 24) + "d ago";
        return m / (60 * 24 * 30) + "mo ago";
    }

    private void label(Canvas c, Ps5Model.Item it, float a) {
        if (a <= 0) return;
        float x = row.labelX();
        if (it.badge != null) {
            float w = badge.measureText(it.badge) + BADGE_PAD * 2;
            ui.box(c, x, BADGE_T, x + w, BADGE_B, 4, Color.WHITE, a);
            Ps5Type.text(c, it.badge, x + BADGE_PAD, BADGE_BASELINE, badge, a);
            x += w + BADGE_GAP;
        }
        Ps5Type.text(c, Ps5Type.fit(it.label, label, LABEL_MAX), x, LABEL_BASELINE, label, a);
    }

    /** The clock alone, for pages that dim the home but keep the time bright (the Control Center). */
    void drawClock(Canvas c, float alpha) { bar.clock(c, alpha); }

    /** The toast at the top right, drawn by the view over everything else so it shows over any page. */
    void drawToast(Canvas c, long now, float t) {
        if (t >= 0) {
            float a = t < TOAST_OUT ? Boot.clamp((t - TOAST_IN) / TOAST_FADE_IN, 0, 1)
                    : 1 - Boot.clamp((t - TOAST_OUT) / TOAST_FADE_OUT, 0, 1);
            if (a > 0 && !welcomed) {
                welcomed = true;
                listener.sound(Sound.TOAST);
            }
            bar.toast(c, WELCOME, a);
        } else if (toast != null) {
            float age = (now - toastAt) / 1000f;
            if (age >= TOAST_SECONDS) {
                toast = null;
                return;
            }
            float a = Math.min(Boot.clamp(age / TOAST_FADE_IN, 0, 1), Boot.clamp((TOAST_SECONDS - age) / TOAST_FADE_OUT, 0, 1));
            bar.toast(c, toast, a);
        }
    }

    // ---------------------------------------------------------------- keys

    boolean key(KeyEvent e) {
        if (model == null) return false;
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        if (menu.isOpen()) return menu.key(e);
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BUTTON_L1 || k == KeyEvent.KEYCODE_BUTTON_R1) {
            if (e.getRepeatCount() == 0) switchTab(k == KeyEvent.KEYCODE_BUTTON_L1 ? TopBar.GAMES : TopBar.MEDIA);
            return true;
        }
        switch (focus) {
            case BUTTONS: return buttonKey(k);
            case BAR: return barKey(k);
            case CARDS: return cardKey(k);
            case WIDGETS:
                if (back(k) || !explore.key(k, e.getRepeatCount() == 0)) lower(Focus.ROW);
                return true;
            default: return rowKey(k);
        }
    }

    private boolean rowKey(int k) {
        Ps5Model.Item it = selected();
        int i = selection[tab], n = items(tab).size();
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (i > 0) select(i - 1);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (i < n - 1) select(i + 1);
        } else if (k == KeyEvent.KEYCODE_DPAD_UP) {
            focus(Focus.BAR);
            barFocus = tab;
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (it.kind == Ps5Model.Kind.EXPLORE) raise(Focus.WIDGETS, Explore.LIFT);
            else {
                focus(Focus.BUTTONS);
                button = 0;
            }
        } else if (ok(k)) {
            if (it.kind == Ps5Model.Kind.EXPLORE) raise(Focus.WIDGETS, Explore.LIFT);
            else if (it.kind == Ps5Model.Kind.WATCH_NEXT && cards.count(it) > 0) raise(Focus.CARDS, Cards.LIFT);
            else open(it);
        } else if (options(k)) {
            if (Options.has(it)) openMenu(it, false);
        } else {
            return back(k);
        }
        return true;
    }

    private boolean buttonKey(int k) {
        Ps5Model.Item it = selected();
        if (k == KeyEvent.KEYCODE_DPAD_LEFT && button == 1) moveButton(0);
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && button == 0 && Options.has(it)) moveButton(1);
        else if (k == KeyEvent.KEYCODE_DPAD_UP || back(k)) focus(Focus.ROW);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN && hasCards(it)) raise(Focus.CARDS, Cards.LIFT);
        else if (ok(k)) {
            if (button == 0) {
                if (it.kind == Ps5Model.Kind.WATCH_NEXT && watchNext != null && !watchNext.isEmpty()) {
                    listener.sound(Sound.SELECT);
                    listener.openWatchNext(watchNext.all().get(0));
                } else {
                    open(it);
                }
            }
            else openMenu(it, true);
        } else if (options(k)) {
            if (Options.has(it)) openMenu(it, true);
        } else {
            return k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_DPAD_DOWN;
        }
        return true;
    }

    private boolean cardKey(int k) {
        Ps5Model.Item it = selected();
        int n = cards.count(it);
        if (k == KeyEvent.KEYCODE_DPAD_LEFT && card > 0) moveCard(card - 1);
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && card < n - 1) moveCard(card + 1);
        else if (k == KeyEvent.KEYCODE_DPAD_UP || back(k)) lower(Focus.BUTTONS);
        else if (ok(k)) {
            WatchNext.Item wn = cards.watchNextAt(it, card);
            if (wn != null) {
                listener.sound(Sound.SELECT);
                listener.openWatchNext(wn);
            } else if (!cards.isInfoCard(it, card)) {
                open(it);
            } else if (cards.installed(it)) {
                listener.sound(Sound.SELECT);
                listener.act(it, AppActions.INFO);
            }
        } else {
            return k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_DPAD_DOWN;
        }
        return true;
    }

    private void moveCard(int to) {
        card = to;
        updateHero();
        listener.sound(Sound.MOVE);
    }

    private boolean barKey(int k) {
        if (k == KeyEvent.KEYCODE_DPAD_LEFT && barFocus > 0) moveBar(barFocus - 1);
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && barFocus < TopBar.COUNT - 1) moveBar(barFocus + 1);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN || back(k)) focus(Focus.ROW);
        else if (ok(k)) {
            if (barFocus == TopBar.GAMES || barFocus == TopBar.MEDIA) focus(Focus.ROW);
            else {
                listener.sound(Sound.SELECT);
                listener.bar(barFocus);
            }
        } else {
            return k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_DPAD_UP;
        }
        return true;
    }

    private void select(int i) {
        if (tab == TopBar.MEDIA) mediaMoved = true;
        selection[tab] = i;
        selectedKey[tab] = items(tab).get(i).key;
        row.select(i);
        labelAt = SystemClock.uptimeMillis() + LABEL_WAIT;
        updateHero();
        listener.sound(Sound.MOVE);
    }

    /** Lifts the page by distance to show Explore's widgets or the cards, focus going to them. */
    private void raise(Focus to, float distance) {
        if (to == Focus.WIDGETS) explore.enter();
        card = 0;
        liftBy = distance;
        lift.to(1, 300, Tween.EASE);
        focus(to);
        updateHero();
    }

    /** Lowers the page back under the row, focus going to back. */
    private void lower(Focus back) {
        settle();
        focus(back);
        updateHero();
    }

    private void settle() {
        explore.leave();
        lift.to(0, 300, Tween.EASE);
    }

    private void focus(Focus f) {
        focus = f;
        listener.sound(Sound.MOVE);
    }

    private void moveButton(int b) {
        button = b;
        listener.sound(Sound.MOVE);
    }

    /** Along the bar; landing on a tab shows it, as the console does. */
    private void moveBar(int to) {
        barFocus = to;
        if (to == TopBar.GAMES || to == TopBar.MEDIA) switchTab(to);
        else listener.sound(Sound.MOVE);
    }

    private void switchTab(int to) {
        if (to == tab) return;
        if (focus == Focus.WIDGETS || focus == Focus.CARDS) {
            settle();
            focus = Focus.ROW;
        }
        tab = to;
        showTab();
        rowFade.set(0);
        rowFade.to(1, 250, new LinearInterpolator());
        listener.sound(Sound.TAB);
    }

    private void openMenu(Ps5Model.Item it, boolean fromButton) {
        if (fromButton) Options.open(menu, it, listener, BUTTON_L + BUTTON_W + BUTTON_GAP, BUTTON_T - MENU_OVER_BUTTON, true);
        else Options.open(menu, it, listener, row.labelX() - TileRow.SEL_GAP + MENU_GAP, TileRow.TOP, false);
    }

    private void open(Ps5Model.Item it) {
        listener.sound(Sound.SELECT);
        listener.open(it);
    }

    static boolean ok(int k) {
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
    }

    static boolean back(int k) { return k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_BUTTON_B; }

    /** The Options button: the controller's Start, a remote's menu key, or X on a keyboard. */
    static boolean options(int k) {
        return k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_BUTTON_START || k == KeyEvent.KEYCODE_BUTTON_X;
    }
}
