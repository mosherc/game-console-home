package com.oso.gameconsolehome.themes.wii;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Trail;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.List;

/** The box that comes up over the screen to say or ask something, its answers two to a row. */
final class Dialog implements Screen {
    static final class Question {
        final String text;
        private final List<String> answers = new ArrayList<>();
        private final List<Runnable> actions = new ArrayList<>();

        Question(String text) { this.text = text; }

        Question answer(String label, Runnable action) {
            answers.add(label);
            actions.add(action);
            return this;
        }
    }

    private static final float L = 330, R = 1590, BUTTON = 540, HIGH = 140, GAP = 50, DY = 168, LEADING = 78, PAD = 70;

    private final Ui ui;
    private final Nav nav;
    private final Paint text;
    private final Tween shown = new Tween();
    private final Trail trail = Ui.trail();
    private Question question;
    private List<String> lines;
    private boolean open;

    Dialog(Ui ui, Nav nav) {
        this.ui = ui;
        this.nav = nav;
        text = Ui.centred(ui.medium, 56);
    }

    boolean isOpen() { return open; }

    boolean animating() { return shown.value != shown.to || (open && trail.fading()); }

    void ask(Question q) {
        question = q;
        lines = Lettering.wrap(q.text, text, R - L - 160, 4);
        open = true;
        trail.set(0);
        shown.to(1, 170, Tween.EASE);
    }

    void close() {
        open = false;
        shown.to(0, 130, Tween.EASE);
    }

    private int rows() { return (question.answers.size() + 1) / 2; }

    private float top() { return (Ui.H - height()) / 2; }

    private float height() { return PAD * 2 + lines.size() * LEADING + 40 + rows() * DY - (DY - HIGH); }

    /** Where an answer's button starts: alone on the last row, it's in the middle. */
    private float left(int i) {
        if (i % 2 == 0 && i == question.answers.size() - 1) return (Ui.W - BUTTON) / 2;
        return Ui.W / 2 + (i % 2 == 0 ? -BUTTON - GAP / 2 : GAP / 2);
    }

    private float buttonTop(int i) { return top() + PAD + lines.size() * LEADING + 40 + i / 2 * DY; }

    void draw(Canvas c, long now) {
        shown.step(now);
        float a = shown.value;
        if (a <= 0 || question == null) return;
        ui.box(c, 0, 0, Ui.W, Ui.H, 0, Ui.BLACK, 0.5f * a);
        float t = top(), b = t + height(), s = 0.92f + 0.08f * a;
        c.save();
        c.scale(s, s, Ui.W / 2, Ui.H / 2);
        ui.shadow(c, L, t, R, b, 44, a);
        ui.box(c, L, t, R, b, 44, 0xfff2f2f3, a);
        ui.stripes(c, L + 20, t + 20, R - 20, b - 20, false, 0.5f * a);
        ui.frame(c, L, t, R, b, 44, 10, Ui.WHITE, a);
        ui.frame(c, L + 9, t + 9, R - 9, b - 9, 36, 4, 0xffa9a9ad, a);
        Lettering.lines(c, lines, Ui.W / 2, t + PAD + 58, LEADING, inked(), a, false);
        for (int i = 0; i < question.answers.size(); i++)
            ui.pill(c, left(i), buttonTop(i), left(i) + BUTTON, buttonTop(i) + HIGH, question.answers.get(i), true, trail.at(i, now, open), 0, a);
        c.restore();
    }

    private Paint inked() {
        text.setColor(Ui.INK);
        return text;
    }

    @Override
    public void key(int k, boolean first) {
        int i = trail.index(), n = question.answers.size();
        if (k == KeyEvent.KEYCODE_DPAD_LEFT) to(i % 2 == 1 ? i - 1 : i);
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) to(i % 2 == 0 ? i + 1 : i);
        else if (k == KeyEvent.KEYCODE_DPAD_UP) to(i - 2);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN) to(i / 2 < rows() - 1 ? Math.min(n - 1, i + 2) : i);
        else if (first && Keys.back(k)) {
            nav.sound(Nav.Sound.BACK);
            close();
        } else if (first && Keys.ok(k)) {
            nav.sound(Nav.Sound.SELECT);
            close();
            question.actions.get(i).run();
        }
    }

    private void to(int i) {
        if (i < 0 || i >= question.answers.size() || i == trail.index()) return;
        trail.to(i);
        nav.sound(Nav.Sound.HOVER);
    }

    @Override public void point(PointF at) { at.set(left(trail.index()) + BUTTON * 0.8f, buttonTop(trail.index()) + 90); }
}
