package com.oso.gameconsolehome.themes.wii;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Shader;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Trail;

import java.util.Collections;
import java.util.List;

/** Where the channels are kept: on the console, or moved off the menu to its SD card. */
final class Memory extends Page {
    private static final int COLS = 5, SLOTS = 15;
    private static final float L = 226, T = 211, W = 262, H = 148, DX = 303, DY = 217;
    private static final float[] TAB_L = {890, 1360}, TAB_R = {1300, 1730};
    private static final String[] TABS = {"Wii", "SD Card"};
    private static final int GRID = 0, HEAD_TABS = 1, FOOT_BACK = 2;

    private final Shader paper = Ui.down(0xfff0f0f0, 0xffe4e4e4), slot = Ui.down(0xffffffff, 0xffd6d6d6), cardTab = Ui.down(0xff4a4a4a, Ui.BLACK);
    private final Paint name, tab, free;
    private final Trail trail = Ui.trail();
    private Model model;
    private List<HomeItem> items = Collections.emptyList();
    private boolean card;
    private int area = GRID;

    Memory(Ui ui, Nav nav, boolean card) {
        super(ui, nav, 188, 670);
        this.card = card;
        name = Ui.centred(ui.medium, 26);
        tab = Ui.centred(ui.medium, 52);
        free = Ui.centred(ui.medium, 48);
    }

    @Override
    void refresh(Model m) {
        model = m;
        items = card ? m.card : m.apps;
        if (trail.index() >= items.size()) trail.set(Math.max(0, items.size() - 1));
        if (items.isEmpty() && area == GRID) area = HEAD_TABS;
    }

    @Override float stripes() { return 0; }

    @Override
    void head(Canvas c, long now, float alpha) {
        tab(c, 150, 500, "Channels", alpha);
        c.save();
        c.clipRect(0, 0, Ui.W, HEAD);
        for (int i = 0; i < 2; i++) {
            boolean open = card == (i == 1), on = area == HEAD_TABS && open;
            float t = open ? 32 : 44;
            ui.box(c, TAB_L[i], t, TAB_R[i], HEAD + 20, 16, Ui.WHITE, alpha);
            if (!open) ui.shade(c, TAB_L[i] + 5, t + 5, TAB_R[i] - 5, HEAD + 20, 12, cardTab, alpha);
            if (on) ui.frame(c, TAB_L[i] + 5, t + 5, TAB_R[i] - 5, HEAD + 40, 12, 6, Ui.CYAN, alpha);
            Ui.text(c, TABS[i], (TAB_L[i] + TAB_R[i]) / 2, 117, tab, open ? Ui.INK : Ui.WHITE, alpha);
        }
        c.restore();
    }

    @Override
    void body(Canvas c, long now, float alpha) {
        ui.shade(c, 0, HEAD, Ui.W, FOOT, 0, paper, alpha);
        ui.stripes(c, 0, HEAD, Ui.W, FOOT, false, 0.35f * alpha);
        int page = trail.index() / SLOTS;
        for (int s = 0; s < SLOTS; s++) {
            int i = page * SLOTS + s;
            float l = L + s % COLS * DX, t = T + s / COLS * DY, r = l + W, b = t + H;
            ui.shadow(c, l, t, r, b, 16, 0.6f * alpha);
            ui.shade(c, l, t, r, b, 16, slot, alpha);
            ui.box(c, l + 3, t + 3, r - 3, b - 3, 14, 0xffe2e2e2, 0.5f * alpha);
            if (i >= items.size()) continue;
            HomeItem it = items.get(i);
            if (it.banner != null) ui.picture(c, it.banner, l + 18, t + 12, r - 18, b - 12, 10, alpha);
            else {
                ui.picture(c, it.icon, l + W / 2 - 42, t + 12, l + W / 2 + 42, t + 96, 10, alpha);
                Ui.text(c, Lettering.fit(it.label, name, W - 40), l + W / 2, b - 18, name, Ui.INK, alpha);
            }
            ui.frame(c, l - 4, t - 4, r + 4, b + 4, 20, 9, Ui.CYAN, trail.at(i, now, area == GRID) * alpha);
        }
        if (items.isEmpty()) Ui.text(c, card ? "There are no hidden channels." : "There are no channels.", Ui.W / 2, 530, tab, Ui.INK, alpha);
        if (page > 0) ui.arrow(c, -1, 503, 0, alpha);
        if ((page + 1) * SLOTS < items.size()) ui.arrow(c, 1, 503, 0, alpha);
        if (area == GRID && !items.isEmpty()) {
            int s = trail.index() % SLOTS;
            ui.balloon(c, items.get(trail.index()).label, L + s % COLS * DX + W / 2, T + s / COLS * DY + H + 10, alpha);
        }
    }

    @Override
    void foot(Canvas c, long now, float alpha) {
        ui.stripes(c, 1038, 895, 1730, 1022, true, 0.08f * alpha);
        Ui.text(c, (card ? "Channels Hidden: " : "Channels: ") + items.size(), 1384, 974, free, Ui.WHITE, alpha);
    }

    @Override float onBack(long now) { return area == FOOT_BACK ? 1 : 0; }

    @Override boolean animating(long now) { return super.animating(now) || trail.fading(); }

    @Override
    public void key(int k, boolean first) {
        if (leaves(k, first, area == FOOT_BACK)) return;
        int i = trail.index();
        if (area == HEAD_TABS) {
            if (k == KeyEvent.KEYCODE_DPAD_DOWN) move(items.isEmpty() ? FOOT_BACK : GRID);
            else if (k == (card ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT)) {
                card = !card;
                trail.set(0);
                refresh(model);
                sound(Nav.Sound.CLICK);
            }
        } else if (area == FOOT_BACK) {
            if (k == KeyEvent.KEYCODE_DPAD_UP) move(items.isEmpty() ? HEAD_TABS : GRID);
        } else if (k == KeyEvent.KEYCODE_DPAD_UP) {
            if (i % SLOTS < COLS) move(HEAD_TABS);
            else to(i - COLS);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (i % SLOTS >= SLOTS - COLS || i + COLS >= items.size()) move(FOOT_BACK);
            else to(i + COLS);
        } else if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (i % COLS > 0) to(i - 1);
            else if (i >= SLOTS) to(i - SLOTS + COLS - 1);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (i % COLS < COLS - 1) to(i + 1);
            else if (i / SLOTS < (items.size() - 1) / SLOTS) to(Math.min(items.size() - 1, i + SLOTS - COLS + 1));
        } else if (first && (Keys.ok(k) || Keys.options(k))) {
            sound(Nav.Sound.SELECT);
            if (card) Dialogs.onCard(nav, items.get(i));
            else Dialogs.channel(nav, items.get(i));
        }
    }

    private void move(int to) {
        area = to;
        sound(Nav.Sound.HOVER);
    }

    private void to(int i) {
        if (i >= items.size()) return;
        trail.to(i);
        sound(Nav.Sound.HOVER);
    }

    @Override
    public void point(PointF at) {
        int s = trail.index() % SLOTS;
        if (area == FOOT_BACK) at.set(backX(), 990);
        else if (area == HEAD_TABS) at.set(TAB_R[card ? 1 : 0] - 90, 105);
        else at.set(L + s % COLS * DX + W * 0.68f, T + s / COLS * DY + H * 0.6f);
    }
}
