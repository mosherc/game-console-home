package com.oso.gameconsolehome.themes.wii;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.text.format.DateFormat;
import android.content.Context;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.TreeMap;

/**
 * The Wii Message Board: today's has a message for everything in the TV's Watch Next queue, and each day's has the
 * console's own note of what was played.
 */
final class Board implements Screen {
    /** Something pinned to the board: a show to carry on with, or a day's Play History. */
    private static final class Message {
        final WatchNext.Item show;
        final List<HomeItem> played;

        Message(WatchNext.Item show, List<HomeItem> played) {
            this.show = show;
            this.played = played;
        }

        String title() { return show != null ? show.title : "Today's Play History"; }
    }

    private static final int COLS = 3, SLOTS = 6, NEVER = -1, LINES = 7;
    private static final float W = 330, H = 225, DX = 460, DY = 330, X = 500, Y = 235;
    private static final float LETTER_L = 370, LETTER_R = 1550, LETTER_T = 106, LETTER_B = 1010, LETTER_HEAD = 132, RULE = 100;
    private static final float[] BUTTON_L = {90, 1452}, BUTTON_R = {468, 1830};
    private static final float BUTTON_T = 834, BUTTON_B = 985;
    private static final long TURN_MS = 333;

    private final Context context;
    private final Ui ui;
    private final Nav nav;
    private final Paint written, heading, strip;
    private final Shader pin = new RadialGradient(-7, -8, 26, new int[] {0xffffd9c0, 0xffff6a4c, 0xffd3231d}, null, Shader.TileMode.CLAMP);
    private final Trail trail = Ui.trail(), below = Ui.trail(), answers = Ui.trail();
    private final Flash pressed = new Flash(), turned = new Flash();
    private final Tween slide = new Tween(), letter = new Tween();
    /** What's on each day's board, the earliest first; today's is always there, and last. */
    private final TreeMap<LocalDate, List<Message>> days = new TreeMap<>();
    private LocalDate day = LocalDate.now(), before = day;
    private boolean onBar, reading;
    private Message read;

    Board(Context context, Ui ui, Nav nav) {
        this.context = context;
        this.ui = ui;
        this.nav = nav;
        written = Ui.style(ui.serif, 42);
        heading = Ui.centred(ui.medium, 56);
        strip = Ui.centred(ui.serif, 34);
        slide.set(1);
    }

    void set(Model model) {
        days.clear();
        LocalDate today = LocalDate.now();
        List<Message> todays = new ArrayList<>();
        for (WatchNext.Item it : nav.watchNext().all()) if (todays.size() < SLOTS - 1) todays.add(new Message(it, null));
        for (HomeItem it : model.recent) {
            LocalDate on = Instant.ofEpochMilli(it.lastOpened).atZone(ZoneId.systemDefault()).toLocalDate();
            List<Message> board = on.equals(today) ? todays : days.computeIfAbsent(on, k -> new ArrayList<>());
            Message last = board.isEmpty() ? null : board.get(board.size() - 1);
            if (last == null || last.played == null) board.add(last = new Message(null, new ArrayList<>()));
            last.played.add(it);
        }
        days.put(today, todays);
        if (!days.containsKey(day)) day = today;
        if (trail.index() >= messages(day).size()) trail.set(0);
        if (messages(day).isEmpty()) onBar = true;
    }

    int unread() { return Math.min(SLOTS - 1, nav.watchNext().all().size()); }

    Date day() { return Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant()); }

    private List<Message> messages(LocalDate d) { return days.getOrDefault(d, Collections.emptyList()); }

    /** As it's opened: today's, on its first message. */
    void open() {
        day = before = LocalDate.now();
        slide.set(1);
        letter.set(0);
        reading = false;
        trail.set(0);
        below.set(Bar.MENU);
        onBar = messages(day).isEmpty();
    }

    // ---------------------------------------------------------------- keys

    @Override
    public void key(int k, boolean first) {
        if (reading) letterKey(k, first);
        else if (first && WiiView.pageKey(k) != 0) turn(WiiView.pageKey(k));
        else if (first && Keys.back(k)) nav.back();
        else if (onBar) barKey(k, first);
        else boardKey(k, first);
    }

    private void boardKey(int k, boolean first) {
        int i = trail.index(), n = messages(day).size();
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (i % COLS > 0) to(i - 1);
            else turn(-1);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (i % COLS < COLS - 1 && i + 1 < n) to(i + 1);
            else turn(1);
        } else if (k == KeyEvent.KEYCODE_DPAD_UP) to(i - COLS);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (i / COLS < (n - 1) / COLS) to(Math.min(n - 1, i + COLS));
            else bar(i % COLS == 0 ? Bar.TODAY : Bar.MENU);
        } else if (first && Keys.ok(k)) {
            read = messages(day).get(i);
            reading = true;
            answers.set(read.show != null ? 1 : 0);
            nav.sound(Nav.Sound.BOARD);
            letter.to(1, 233, Tween.EASE);
        }
    }

    private void barKey(int k, boolean first) {
        int i = below.index();
        if (k == KeyEvent.KEYCODE_DPAD_UP && !messages(day).isEmpty()) {
            onBar = false;
            nav.sound(Nav.Sound.HOVER);
        } else if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (i == Bar.MENU) bar(Bar.TODAY);
            else turn(-1);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (i == Bar.TODAY) bar(Bar.MENU);
            else turn(1);
        } else if (first && Keys.ok(k)) {
            pressed.go(i);
            if (i == Bar.MENU) nav.back();
            else if (!day.equals(days.lastKey())) go(days.lastKey(), 1);
        }
    }

    private void letterKey(int k, boolean first) {
        int i = answers.index();
        if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int to = k == KeyEvent.KEYCODE_DPAD_LEFT ? 0 : 1;
            if (to == i || read.show == null) return;
            answers.to(to);
            nav.sound(Nav.Sound.HOVER);
        } else if (first && (Keys.back(k) || (Keys.ok(k) && i == 0))) {
            reading = false;
            nav.sound(Nav.Sound.BACK);
            letter.to(0, 200, Tween.EASE);
        } else if (first && Keys.ok(k)) {
            nav.sound(Nav.Sound.SELECT);
            nav.watch(read.show);
        }
    }

    private void to(int i) {
        if (i < 0) return;
        trail.to(i);
        nav.sound(Nav.Sound.HOVER);
    }

    private void bar(int item) {
        onBar = true;
        below.to(item);
        nav.sound(Nav.Sound.HOVER);
    }

    /** The day before with something on it, or the day after. */
    private void turn(int by) {
        LocalDate to = by < 0 ? days.lowerKey(day) : days.higherKey(day);
        if (to != null) go(to, by);
    }

    private void go(LocalDate to, int by) {
        turned.go(by);
        nav.sound(Nav.Sound.PAGE);
        before = day;
        day = to;
        trail.set(0);
        if (messages(day).isEmpty()) onBar = true;
        slide.set(0);
        slide.to(1, TURN_MS, Ui::smooth);
    }

    @Override
    public void point(PointF at) {
        int i = trail.index();
        if (reading) at.set(BUTTON_L[answers.index()] + 290, 930);
        else if (onBar) {
            if (below.index() == Bar.TODAY) at.set(212, 939);
            else at.set(1779, 939);
        } else at.set(x(i) + W * 0.68f, y(i) + H * 0.62f);
    }

    // ---------------------------------------------------------------- drawing

    private static float x(int i) { return X - W / 2 + i % COLS * DX; }

    private static float y(int i) { return Y + i / COLS * DY; }

    float barFocus(int item, long now) { return below.at(item, now, onBar && !reading); }

    float barFlash(int item, long now) { return pressed.at(item, now); }

    boolean animating(long now) {
        return slide.value < 1 || letter.value != letter.to || trail.fading() || below.fading() || answers.fading() || pressed.going(now) || turned.going(now);
    }

    void draw(Canvas c, long now, float alpha) {
        slide.step(now);
        int side = day.compareTo(before) < 0 ? -1 : 1;
        if (slide.value < 1) messages(c, before, -side * Ui.W * slide.value, NEVER, alpha);
        messages(c, day, side * Ui.W * (1 - slide.value), now, alpha);
        if (messages(day).isEmpty()) Ui.text(c, "There are no messages.", Ui.W / 2, 440, heading, Ui.GREY, alpha * slide.value);
        if (days.lowerKey(day) != null) ui.arrow(c, -1, Ui.ARROW_Y, turned.at(-1, now), alpha);
        if (days.higherKey(day) != null) ui.arrow(c, 1, Ui.ARROW_Y, turned.at(1, now), alpha);
    }

    private void messages(Canvas c, LocalDate d, float x, long now, float alpha) {
        List<Message> list = messages(d);
        for (int i = 0; i < list.size(); i++) card(c, list.get(i), x(i) + x, y(i), now == NEVER ? 0 : trail.at(i, now, !onBar && !reading), alpha);
    }

    private void card(Canvas c, Message m, float l, float t, float on, float alpha) {
        float r = l + W, b = t + H, s = 1 + 0.07f * on;
        c.save();
        c.scale(s, s, l + W / 2, t);
        ui.shadow(c, l, t, r, b, 16, alpha);
        ui.box(c, l, t, r, b, 18, Ui.WHITE, alpha);
        ui.box(c, l + 8, t + 8, r - 8, t + 34, 8, 0xffa9a9ab, alpha);
        Bitmap art = m.show == null ? null : nav.watchNext().art(m.show);
        if (art != null) ui.picture(c, art, l + 60, t + 40, r - 60, t + 158, 4, alpha);
        else ui.glyph(c, m.show == null ? Glyph.CONSOLE : Glyph.MAIL, l + W / 2, t + 98, 100, 0xffa5a5a5, alpha);
        Ui.text(c, Lettering.fit(m.title(), strip, W - 40), l + W / 2, t + 198, strip, Ui.INK, alpha);
        ui.box(c, l + 20, b - 16, r - 20, b - 14, 0, 0xffb9d5e2, alpha);
        ui.frame(c, l, t, r, b, 18, 3 + 5 * on, on > 0 ? Ui.CYAN : 0xffc3c3c7, alpha);
        c.translate(l + W / 2, t + 6);
        ui.box(c, -30, -26, 38, 42, 34, Ui.BLACK, 0.12f * alpha);
        c.save();
        c.scale(1.25f, 1.25f);
        ui.ball(c, 27, pin, alpha);
        c.restore();
        c.restore();
    }

    /** The message being read, over the board. */
    void letter(Canvas c, long now) {
        letter.step(now);
        float a = letter.value;
        if (a <= 0 || read == null) return;
        ui.box(c, 0, 0, Ui.W, Ui.H, 0, 0xff8f8f92, 0.6f * a);
        ui.stripes(c, 0, 0, Ui.W, Ui.H, false, 0.1f * a);
        float s = 0.4f + 0.6f * a;
        c.save();
        c.scale(s, s, Ui.W / 2, 500);
        ui.shadow(c, LETTER_L, LETTER_T, LETTER_R, LETTER_B, 40, a);
        ui.box(c, LETTER_L, LETTER_T, LETTER_R, LETTER_B, 40, Ui.WHITE, a);
        ui.box(c, LETTER_L + 12, LETTER_T + 12, LETTER_R - 12, LETTER_T + LETTER_HEAD, 28, 0xff9c9c9e, a);
        ui.box(c, LETTER_L + 12, LETTER_T + 60, LETTER_R - 12, LETTER_T + LETTER_HEAD, 0, 0xff9c9c9e, a);
        Ui.text(c, Lettering.fit(read.title(), heading, 1050), Ui.W / 2, LETTER_T + 94, heading, Ui.WHITE, a);
        if (read.show != null) show(c, read.show, a);
        else played(c, read.played, a);
        ui.frame(c, LETTER_L + 5, LETTER_T + 5, LETTER_R - 5, LETTER_B - 5, 36, 4, 0xffa0a0a4, a);
        c.restore();
        for (int i = 0; i < (read.show != null ? 2 : 1); i++)
            ui.pill(c, BUTTON_L[i], BUTTON_T, BUTTON_R[i], BUTTON_B, i == 0 ? "Back" : "Start", true, answers.at(i, now, reading), 0, a);
    }

    private void show(Canvas c, WatchNext.Item it, float a) {
        float l = LETTER_L + 60, wide = LETTER_R - LETTER_L - 120, beside = l;
        Bitmap art = nav.watchNext().art(it);
        rules(c, a);
        if (art != null) {
            float t = LETTER_T + LETTER_HEAD + 30;
            ui.shadow(c, l, t, l + 420, t + 236, 8, a);
            ui.picture(c, art, l, t, l + 420, t + 236, 8, a);
            beside += 460;
        }
        List<String> about = Lettering.wrap(it.appAndMeta(), written, LETTER_R - 60 - beside, 2);
        written.setColor(Ui.INK);
        Lettering.lines(c, about, beside, line(0), RULE, written, a, false);
        if (it.description == null) return;
        int from = art != null ? 3 : about.size();
        Lettering.lines(c, Lettering.wrap(it.description, written, wide, LINES - 1 - from), l, line(from), RULE, written, a, false);
    }

    private void played(Canvas c, List<HomeItem> items, float a) {
        java.text.DateFormat clock = DateFormat.getTimeFormat(context);
        rules(c, a);
        for (int i = 0; i < Math.min(LINES, items.size()); i++) {
            String at = clock.format(new Date(items.get(i).lastOpened));
            float w = written.measureText(at);
            Ui.text(c, at, LETTER_R - 60 - w, line(i), written, Ui.INK, a);
            Ui.text(c, Lettering.fit(items.get(i).label, written, 1010 - w), LETTER_L + 60, line(i), written, Ui.INK, a);
        }
    }

    /** The lines the letter is written on. */
    private void rules(Canvas c, float a) {
        for (int i = 0; i < LINES; i++) ui.box(c, LETTER_L + 50, line(i) + 26, LETTER_R - 50, line(i) + 29, 0, 0xffcfcfd2, a);
    }

    private static float line(int i) { return LETTER_T + LETTER_HEAD + 74 + i * RULE; }
}
