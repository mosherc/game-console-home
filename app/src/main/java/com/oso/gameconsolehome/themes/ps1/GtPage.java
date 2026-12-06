package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Canvas;
import android.view.KeyEvent;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * A Gran Turismo mode screen: the header (where you are, what this is), the left column (EXIT, Map, Go Race,
 * Home, Load/Save), the bottom bar, and the yellow pointer moving between the screen's targets. A subclass
 * draws its own content and adds its targets.
 */
abstract class GtPage implements Page {
    /** Something the pointer can rest on: where its tip goes, and what Enter on it does. */
    static final class Target {
        final float x, y;
        final Runnable run;

        Target(float x, float y, Runnable run) {
            this.x = x;
            this.y = y;
            this.run = run;
        }
    }

    /** The left column's targets come first: EXIT, then the four icons. */
    private static final int COLUMN = 5;
    private static final SimpleDateFormat DAY = new SimpleDateFormat("M/d", Locale.US);

    protected final Nav nav;
    protected final Gt gt;
    private final String left, right;
    private final int music;
    private final List<Target> targets = new ArrayList<>();
    private final Pointer pointer = new Pointer();
    private int focus = -1;
    /** The Special Model screens' white header with red rules. */
    protected boolean special;
    /** EXIT's ring: gold at the dealers, red at home and the license centre. */
    protected int exitColour = Gt.GOLD;

    GtPage(Nav nav, String left, String right, int music) {
        this.nav = nav;
        this.gt = nav.gt();
        this.left = left;
        this.right = right;
        this.music = music;
        targets.add(new Target(160, 160, nav::back));
        targets.add(new Target(160, 260, () -> nav.place(MapPage.MAP)));
        targets.add(new Target(160, 323, () -> nav.place(MapPage.GO_RACE)));
        targets.add(new Target(160, 385, () -> nav.place(MapPage.HOME)));
        targets.add(new Target(160, 449, () -> nav.place(MapPage.LOAD_SAVE)));
    }

    /** Adds a target; the first added is where the pointer starts. */
    protected final void target(float x, float y, Runnable run) {
        targets.add(new Target(x, y, run));
        if (focus < 0) {
            focus = targets.size() - 1;
            pointer.place(x, y);
        }
    }

    /** Clears the screen's own targets (keeping the left column) to lay them out again. */
    protected final void clearTargets() {
        while (targets.size() > COLUMN) targets.remove(targets.size() - 1);
        if (focus >= targets.size()) focus = -1;
    }

    /** Which of the screen's own targets the pointer is on (-1 for the left column). */
    protected final int focused() { return focus - COLUMN; }

    @Override public int music() { return music; }

    @Override
    public final void draw(Canvas c, long now) {
        if (focus < 0) {
            focus = 0;
            pointer.place(targets.get(0).x, targets.get(0).y);
        }
        content(c, now);
        if (special) gt.specialHeader(c, left, right);
        else gt.header(c, left, right);
        gt.sideColumn(c, exitColour);
        Ps1Data d = nav.data();
        gt.bottomBar(c, DAY.format(new Date()), NumberFormat.getIntegerInstance(Locale.US).format(d.freeMb), d.lastApp.isEmpty() ? "My Car" : d.lastApp);
        pointer.draw(c, gt, now);
    }

    protected abstract void content(Canvas c, long now);

    @Override
    public boolean key(int code, long now) {
        int dx = 0, dy = 0;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: dx = -1; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dx = 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: dy = -1; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dy = 1; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (focus >= 0) {
                    nav.sound(CONFIRM);
                    targets.get(focus).run.run();
                }
                return true;
            default:
                return false;
        }
        int n = targets.size();
        float[] xs = new float[n], ys = new float[n];
        boolean[] present = new boolean[n];
        for (int i = 0; i < n; i++) {
            xs[i] = targets.get(i).x;
            ys[i] = targets.get(i).y;
            present[i] = true;
        }
        int next = Pointer.next(xs, ys, present, Math.max(0, focus), dx, dy);
        if (next == focus && edge(dx, dy, now)) return true;
        if (next != focus) {
            focus = next;
            pointer.moveTo(xs[next], ys[next], now);
            nav.sound(CURSOR);
            moved(focused());
        }
        return true;
    }

    /** The pointer reached one of the screen's own targets (or the column, -1). */
    protected void moved(int target) { }

    /**
     * The pointer can't go further this way (dx, dy): a screen may use it (a Line Up turning its page).
     * Returns whether it did.
     */
    protected boolean edge(int dx, int dy, long now) { return false; }

    /** Puts the pointer on one of the screen's own targets, gliding there. */
    protected final void focusOn(int target, long now) {
        int i = COLUMN + target;
        if (i >= targets.size()) return;
        focus = i;
        pointer.moveTo(targets.get(i).x, targets.get(i).y, now);
        nav.sound(CURSOR);
    }
}
