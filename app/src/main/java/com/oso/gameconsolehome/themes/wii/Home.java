package com.oso.gameconsolehome.themes.wii;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.Tween;

import java.util.Collections;
import java.util.List;

/**
 * The Wii Menu: pages of channels on a lid with a scooped edge, the clock in the scoop, over the bar that the Wii
 * button, the SD card and the Message Board's button are on.
 */
final class Home implements Screen {
    static final int COLS = 4, ROWS = 3, SLOTS = COLS * ROWS;
    /** The console has four pages, however few channels are on them. */
    private static final int PAGES = 4;
    private static final float L = 161, T = 91, DX = 404.5f, DY = 227.5f, PITCH = 1618, EDGE = (Ui.W - PITCH) / 2;
    /** Half of the scoop, from where the edge leaves the straight to the middle; the other half mirrors it. */
    private static final float[] SCOOP = {320, 783.5f, 360, 786.5f, 400, 794.5f, 440, 811, 460, 825, 480, 839, 500, 852, 520, 865, 540, 876.5f, 560, 884.5f, 580, 891, 600, 896, 620, 898.5f, 640, 900.5f};
    private static final long TURN_MS = 333, NAMED_AFTER_MS = 300, NAMING_MS = 100;
    /** On starting the console the clock's place says what this is, and the channels come up in their tiles. */
    private static final long GREETS_MS = 4500, GREETING_MS = 300, ARRIVE_MS = 500;

    private final Ui ui;
    private final Channels channels;
    private final Bar bar;
    private final Nav nav;
    private final Clock clock;
    private final Path lid = new Path(), edge = new Path();
    private final Shader paper = new LinearGradient(EDGE, 0, EDGE + PITCH, 0, new int[] {0xffe5e5e5, 0xfff3f3f3, 0xfff3f3f3, 0xffe5e5e5},
            new float[] {0, 0.43f, 0.57f, 1}, Shader.TileMode.REPEAT);
    private final Paint greeting;
    private final Trail trail = Ui.trail(), below = Ui.trail();
    private final Tween page = new Tween();
    private final Flash turned = new Flash(), pressed = new Flash();
    private List<HomeItem> items = Collections.emptyList();
    /** The bar has the focus, not the channels. */
    private boolean onBar;
    private long restedAt, startedAt = -GREETS_MS * 2;
    private boolean spoken;

    Home(Context context, Ui ui, Channels channels, Bar bar, Nav nav) {
        this.ui = ui;
        this.channels = channels;
        this.bar = bar;
        this.nav = nav;
        clock = new Clock(context, ui);
        greeting = Ui.centred(ui.medium, 62);
        // enough of the edge, repeating with the pages, to cover the screen wherever between two it is
        edge.moveTo(EDGE - PITCH, SCOOP[1]);
        for (int i = -1; i < 3; i++) scoop(edge, i * PITCH);
        edge.lineTo(EDGE + 3 * PITCH, SCOOP[1]);
        lid.addPath(edge);
        lid.lineTo(EDGE + 3 * PITCH, -10);
        lid.lineTo(EDGE - PITCH, -10);
        lid.close();
    }

    private static void scoop(Path p, float x) {
        float[] whole = new float[SCOOP.length * 2];
        for (int i = 0; i < SCOOP.length; i += 2) {
            whole[i] = SCOOP[i] + x;
            whole[whole.length - 2 - i] = Ui.W - SCOOP[i] + x;
            whole[i + 1] = whole[whole.length - 1 - i] = SCOOP[i + 1];
        }
        p.lineTo(whole[0] - 40, whole[1]);
        Ui.through(p, whole);
    }

    void set(List<HomeItem> all) {
        String on = trail.index() < items.size() ? items.get(trail.index()).key : null;
        items = all;
        int i = HomeItem.indexOf(all, on);
        settle(i >= 0 ? i : Math.min(trail.index(), all.size() - 1));
    }

    /** Straight to a channel, on whichever page it is. */
    void settle(int index) {
        index = Math.max(0, index);
        if (index != trail.index()) trail.set(index);
        page.set(index / SLOTS);
    }

    /** As the console starts: the first channel. */
    void start() {
        settle(0);
        onBar = false;
        startedAt = SystemClock.uptimeMillis();
        rest();
    }

    /** The hand has come to something, whose name shows if it stays. */
    void rest() {
        restedAt = SystemClock.uptimeMillis();
        spoken = false;
    }

    /** Where a channel's tile is on the screen. */
    void tile(int index, RectF out) {
        float x = L + index % COLS * DX, y = T + index % SLOTS / COLS * DY;
        out.set(x, y, x + Channels.W, y + Channels.H);
    }

    // ---------------------------------------------------------------- keys

    @Override
    public void key(int k, boolean first) {
        if (first && WiiView.pageKey(k) != 0) turn(WiiView.pageKey(k));
        else if (onBar) barKey(k, first);
        else gridKey(k, first);
    }

    private void gridKey(int k, boolean first) {
        int i = trail.index(), col = i % COLS;
        if (items.isEmpty()) toBar(Bar.WII);
        else if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (col > 0) focus(i - 1);
            else if (i >= SLOTS) turn(-1);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (col < COLS - 1 && i + 1 < items.size()) focus(i + 1);
            else turn(1);
        } else if (k == KeyEvent.KEYCODE_DPAD_UP) {
            if (i % SLOTS >= COLS) focus(i - COLS);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (i % SLOTS < SLOTS - COLS && i + COLS < items.size()) focus(i + COLS);
            else if (first) toBar(col == 0 ? Bar.WII : col == 1 ? Bar.CARD : Bar.MAIL);
        } else if (first && Keys.ok(k)) nav.openChannel(i);
        else if (first && Keys.options(k)) Dialogs.channel(nav, items.get(i));
    }

    private void barKey(int k, boolean first) {
        int i = below.index();
        if (k == KeyEvent.KEYCODE_DPAD_UP) {
            if (items.isEmpty()) return;
            onBar = false;
            int from = trail.index() / SLOTS * SLOTS, last = Math.min(items.size(), from + SLOTS) - 1;
            int col = i == Bar.WII ? 0 : i == Bar.CARD ? 1 : COLS - 1, row = (last - from) / COLS;
            focus(Math.min(last, from + row * COLS + col));
        } else if (k == KeyEvent.KEYCODE_DPAD_LEFT && i > Bar.WII) toBar(i - 1);
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && i < Bar.MAIL) toBar(i + 1);
        else if (first && Keys.ok(k)) {
            pressed.go(i);
            if (i == Bar.MAIL) nav.openBoard();
            else {
                nav.sound(Nav.Sound.SELECT);
                nav.openPage(i == Bar.WII ? new Options(ui, nav) : new Memory(ui, nav, true));
            }
        }
    }

    private void focus(int index) {
        trail.to(index);
        nav.sound(Nav.Sound.HOVER);
        rest();
    }

    private void toBar(int item) {
        onBar = true;
        below.to(item);
        nav.sound(Nav.Sound.HOVER);
        rest();
    }

    /** The page beside this one, if there are channels on it: into its near column, on the same row. */
    private void turn(int by) {
        int i = trail.index(), from = (i / SLOTS + by) * SLOTS;
        if (from < 0 || from >= items.size()) return;
        int row = i % SLOTS / COLS, last = Math.min(items.size(), from + SLOTS) - 1;
        turned.go(by);
        nav.sound(Nav.Sound.PAGE);
        trail.set(Math.min(last, from + row * COLS + (by < 0 ? COLS - 1 : 0)));
        page.to(from / SLOTS, TURN_MS, Ui::smooth);
        rest();
    }

    @Override
    public void point(PointF at) {
        if (onBar) {
            bar.point(below.index(), at);
            return;
        }
        float x = L + trail.index() % COLS * DX, y = T + trail.index() % SLOTS / COLS * DY;
        at.set(x + Channels.W * 0.74f, y + Channels.H * 0.66f);
    }

    // ---------------------------------------------------------------- drawing

    boolean animating(long now) {
        return page.value != page.to || trail.fading() || below.fading() || turned.going(now) || pressed.going(now)
                || now - restedAt < NAMED_AFTER_MS + NAMING_MS || now - startedAt < ARRIVE_MS
                || Math.abs(now - startedAt - GREETS_MS) < GREETING_MS * 2;
    }

    /** The lid, raised by this much; the bar's own things are drawn apart, as they stay. */
    void draw(Canvas c, long now, float raised) {
        page.step(now);
        c.save();
        c.translate(0, -raised);
        float shift = -(page.value - (float) Math.floor(page.value)) * PITCH;
        c.save();
        c.translate(shift, 0);
        for (int i = 0; i < 3; i++) ui.outline(c, edge, 70 - i * 22, 0xff000000, 0.022f);
        ui.shade(c, lid, paper, 1);
        ui.stripes(c, lid, 0.45f);
        ui.outline(c, edge, 5, Ui.CYAN, 1);
        c.restore();
        int near = Math.round(page.value), pages = Math.max(PAGES, (items.size() + SLOTS - 1) / SLOTS);
        for (int p = Math.max(0, near - 1); p <= Math.min(pages - 1, near + 1); p++) page(c, p, (p - page.value) * PITCH, now);
        c.restore();
    }

    private void page(Canvas c, int p, float x, long now) {
        float arrived = Ui.clamp((now - startedAt) / (float) ARRIVE_MS);
        for (int s = 0; s < SLOTS; s++) {
            float l = L + s % COLS * DX + x, t = T + s / COLS * DY;
            if (l > Ui.W || l + Channels.W < 0) continue;
            int i = p * SLOTS + s;
            if (i >= items.size() || arrived < 1) channels.empty(c, l, t, 1);
            if (i >= items.size()) continue;
            channels.tile(c, items.get(i), l, t, arrived);
            channels.glow(c, l, t, trail.at(i, now, !onBar));
        }
        float says = 1 - Ui.clamp((now - startedAt - GREETS_MS) / (float) GREETING_MS);
        if (x <= -Ui.W || x >= Ui.W) return;
        Ui.text(c, "Wii Menu", Ui.W / 2 + x, 853, greeting, Ui.CYAN, says);
        c.save();
        c.translate(x, 0);
        clock.draw(c, 1 - says);
        c.restore();
    }

    /** What's in front of the lid and the bar: the arrows and the name of what the hand is on. */
    void front(Canvas c, long now, float alpha) {
        int p = trail.index() / SLOTS;
        if (p > 0) ui.arrow(c, -1, Ui.ARROW_Y, turned.at(-1, now), alpha);
        if ((p + 1) * SLOTS < items.size()) ui.arrow(c, 1, Ui.ARROW_Y, turned.at(1, now), alpha);
        long rested = now - restedAt;
        float a = Ui.clamp((rested - NAMED_AFTER_MS) / (float) NAMING_MS) * alpha;
        if (a <= 0 || (items.isEmpty() && !onBar)) return;
        if (!spoken) {
            spoken = true;
            // a rest long over is one the menu has only now come back to
            if (rested < NAMED_AFTER_MS * 2) nav.sound(Nav.Sound.LABEL);
        }
        if (onBar) bar.name(c, below.index(), a);
        else {
            int s = trail.index() % SLOTS;
            ui.balloon(c, items.get(trail.index()).label, L + s % COLS * DX + Channels.W / 2, T + s / COLS * DY + Channels.H + 13, a);
        }
    }

    float barFocus(int item, long now) { return below.at(item, now, onBar); }

    float barFlash(int item, long now) { return pressed.at(item, now); }
}
