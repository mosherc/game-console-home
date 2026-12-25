package com.oso.gameconsolehome.themes.switch2;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.List;

/** The panel that comes up from the foot to ask something, over whatever was on screen, dimmed. */
final class Sheet {
    /** What it asks, and the answers. */
    static final class Question {
        final Glyph glyph;
        final String title;
        private final List<String> answers = new ArrayList<>();
        private final List<Runnable> actions = new ArrayList<>();

        Question(Glyph glyph, String title) {
            this.glyph = glyph;
            this.title = title;
        }

        Question answer(String label, Runnable action) {
            answers.add(label);
            actions.add(action);
            return this;
        }
    }

    private static final float HEAD = 130, PITCH = 104, BUTTON = 86, HALF = 340, TAIL = 40, OUT = 9, DIM = 0.33f;
    private static final int ROOM = 7;

    private final Ui ui;
    private final Nav nav;
    private final Paint title, text;
    private final Tween shown = new Tween();
    private final Trail trail = Ui.trail();
    private Question question;
    private boolean open;

    Sheet(Ui ui, Nav nav) {
        this.ui = ui;
        this.nav = nav;
        title = ui.style(37.5f);
        text = ui.centred(37.5f);
    }

    boolean isOpen() { return open; }

    boolean animating() { return shown.value != shown.to || (open && trail.fading()); }

    void ask(Question q) {
        question = q;
        open = true;
        trail.set(0);
        shown.to(1, 230, Tween.EASE);
    }

    void close() {
        open = false;
        shown.to(0, 170, Tween.EASE);
    }

    void draw(Canvas c, long now) {
        shown.step(now);
        float a = shown.value;
        if (a <= 0 || question == null) return;
        int n = question.answers.size(), rows = Math.min(ROOM, n), from = Math.max(0, Math.min(n - rows, trail.index() - rows + 2));
        float height = Switch2View.H - Ui.FOOT_LINE + HEAD + rows * PITCH + TAIL, top = Switch2View.H - height * a;
        ui.box(c, 0, 0, Switch2View.W, Switch2View.H, 0, 0xff000000, DIM * a);
        ui.box(c, 0, top, Switch2View.W, Switch2View.H + 60, 36, ui.palette.sheet, 1);
        c.save();
        c.translate(0, top + height - Switch2View.H);
        float y = Switch2View.H - height;
        ui.glyph(c, question.glyph, 144, y + 76, 42, ui.palette.text, 1);
        Ui.text(c, Lettering.fit(question.title, title, 1600), 176, y + 89, title, ui.palette.text, 1);
        for (int i = from; i < from + rows; i++) button(c, i, y + HEAD + (i - from) * PITCH, now);
        ui.rule(c, Ui.LINE_L, Ui.LINE_R, Ui.FOOT_LINE, 1);
        ui.footer(c, 1, Ui.OK, Ui.BACK);
        c.restore();
    }

    private void button(Canvas c, int i, float t, long now) {
        float x = Switch2View.W / 2, on = trail.at(i, now, open);
        ui.box(c, x - HALF, t, x + HALF, t + BUTTON, 10, ui.palette.focused, on);
        ui.frame(c, x - HALF, t, x + HALF, t + BUTTON, 10, 2, ui.palette.soft, 1 - on);
        Ui.text(c, Lettering.fit(question.answers.get(i), text, HALF * 2 - 60), x, t + BUTTON / 2 + 13, text, on == 1 ? ui.palette.accent : ui.palette.text, 1);
        ui.ring(c, x - HALF - OUT, t - OUT, x + HALF + OUT, t + BUTTON + OUT, 18, on);
    }

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode(), i = trail.index();
        boolean first = e.getRepeatCount() == 0;
        if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN) {
            int to = i + (k == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
            if (to >= 0 && to < question.answers.size()) {
                trail.to(to);
                nav.sound(Nav.Sound.MOVE);
            } else if (first) nav.sound(Nav.Sound.LIMIT);
        } else if (first && Keys.back(k)) {
            nav.sound(Nav.Sound.BACK);
            close();
        } else if (first && Keys.ok(k)) {
            nav.sound(Nav.Sound.SELECT);
            close();
            question.actions.get(i).run();
        }
        return true;
    }
}
