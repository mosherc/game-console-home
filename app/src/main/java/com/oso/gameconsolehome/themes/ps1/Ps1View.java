package com.oso.gameconsolehome.themes.ps1;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The PlayStation's screen: the boot, then Gran Turismo's pages on a stack. Everything is drawn in a
 * 1280 x 720 layout (the reference recordings' own frame, a 4:3 picture stretched to 16:9 as the console fills a
 * wide TV) and scaled to the view. Pages change as GT1's do: a cut through black (the game's disc loads,
 * shortened), the music changing with them.
 */
final class Ps1View extends View implements Page.Nav {
    static final float W = 1280, H = 720;
    /** The console's picture height while booting (interlaced) and in the game's menus. */
    static final int BOOT_ROWS = 480, GAME_ROWS = 240;
    /** Where in the boot its sound starts (the recording's sound begins in the black before the fade). */
    private static final long SOUND_AT_MS = 100;
    /** The black between pages (GT1 waits 0.37 to 3.2 s for its disc; capped here). */
    private static final long BLACK_MS = 350;
    /** Debug only: freezes the boot at a moment, in seconds (set by DebugSnapshot). */
    private static final String INTRO_AT = "gch.introAt";

    interface Listener {
        /** The boot finished or was skipped. */
        void introDone();

        /** The picture's line count changed (for the scanlines). */
        void rows(int rows);

        void sound(int which);

        void music(int res);

        void launch(Intent intent, String fallbackPkg);

        void place(int which);

        String[] actions(Ps1Model.App app);

        void act(String verb, Ps1Model.App app);
    }

    private final Listener listener;
    private final Boot boot;
    private final Gt gt;
    private final Ps1Data data;
    private final Paint shade = new Paint();
    private final Deque<Page> stack = new ArrayDeque<>();
    private boolean booting;
    private long bootAt;
    /** A page change under way: the page coming (null for back), and when the black began. */
    private Page coming;
    private boolean goingBack, goingHome;
    /** Going back to the first page of this kind on the stack (the map). */
    private Class<?> goingBackTo;
    private long changeAt = -1, shownAt;

    /** Black over everything: launching, coming back from an app, the screen saver. */
    final Tween curtain = new Tween();

    Ps1View(Context c, Listener l, Ps1Data data) {
        super(c);
        listener = l;
        this.data = data;
        boot = new Boot(c.getAssets());
        gt = new Gt(c.getAssets());
        setFocusable(true);
    }

    /** The first page (the title), under everything else. */
    void setRoot(Page root) {
        stack.clear();
        stack.push(root);
        shownAt = SystemClock.uptimeMillis();
    }

    /** Starts the boot; call just after its sound starts (the sound's first moment is 0.1 s into the boot). */
    void playIntro() {
        booting = true;
        bootAt = SystemClock.uptimeMillis() - SOUND_AT_MS;
        listener.rows(BOOT_ROWS);
        listener.music(0);
        invalidate();
    }

    void skipIntro() {
        if (booting) endBoot();
    }

    private void endBoot() {
        booting = false;
        listener.rows(GAME_ROWS);
        listener.introDone();
        // the game takes the screen through black
        changeAt = SystemClock.uptimeMillis();
        coming = null;
        goingBack = false;
        goingHome = true;
    }

    // ---------------------------------------------------------------- Nav

    @Override
    public void go(Page page) {
        if (changeAt >= 0) return;
        coming = page;
        goingBack = goingHome = false;
        changeAt = SystemClock.uptimeMillis();
        listener.music(page.music());
    }

    @Override
    public void back() {
        if (changeAt >= 0 || stack.size() < 2) return;
        coming = null;
        goingBack = true;
        goingHome = false;
        changeAt = SystemClock.uptimeMillis();
        listener.music(below().music());
    }

    @Override
    public void home() {
        if (changeAt >= 0 || stack.size() < 2) return;
        coming = null;
        goingBack = false;
        goingHome = true;
        changeAt = SystemClock.uptimeMillis();
        listener.music(stack.peekLast().music());
    }

    private Page below() {
        Page top = stack.pop();
        Page under = stack.peek();
        stack.push(top);
        return under;
    }

    @Override public void sound(int which) { listener.sound(which); }

    @Override public void place(int which) { listener.place(which); }

    @Override public String[] actions(Ps1Model.App app) { return listener.actions(app); }

    @Override public void act(String verb, Ps1Model.App app) { listener.act(verb, app); }

    /** Back through black to the nearest page of this kind below (the map, from a dealer's screen). */
    void backTo(Class<?> kind) {
        if (changeAt >= 0) return;
        Page target = null;
        for (Page p : stack) if (kind.isInstance(p)) { target = p; break; }
        if (target == null || target == stack.peek()) return;
        coming = null;
        goingBack = goingHome = false;
        goingBackTo = kind;
        changeAt = SystemClock.uptimeMillis();
        listener.music(target.music());
    }

    @Override public void launch(Intent intent, String fallbackPkg) { listener.launch(intent, fallbackPkg); }

    @Override public Ps1Data data() { return data; }

    @Override public Gt gt() { return gt; }

    /** The page showing (for coming back to it, with its music, after an app). */
    Page current() { return stack.peek(); }

    // ---------------------------------------------------------------- input and drawing

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        if (booting) {
            if (e.getRepeatCount() == 0) skipIntro();
            return true;
        }
        if (changeAt >= 0 || stack.isEmpty()) return true;
        int code = e.getKeyCode();
        long now = SystemClock.uptimeMillis();
        if (stack.peek().key(code, now)) return true;
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE || code == KeyEvent.KEYCODE_BUTTON_B) {
            if (stack.size() > 1) {
                listener.sound(Page.BACK);
                back();
            }
            return true;
        }
        return false;
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        c.save();
        c.scale(getWidth() / W, getHeight() / H);
        if (booting) {
            float t = (now - bootAt) / 1000f;
            String at = System.getProperty(INTRO_AT);
            if (at != null) t = Float.parseFloat(at);
            if (t >= Boot.LENGTH) endBoot();
            else boot.draw(c, t);
        }
        if (!booting) {
            c.drawColor(Color.BLACK);
            if (changeAt >= 0 && now - changeAt >= BLACK_MS) finishChange(now);
            if (changeAt < 0 && !stack.isEmpty()) {
                Page p = stack.peek();
                p.draw(c, now);
                long in = p.fadeInMs();
                if (in > 0 && now - shownAt < in) {
                    shade.setColor(Color.argb(Math.round(255 * (1 - (now - shownAt) / (float) in)), 0, 0, 0));
                    c.drawRect(0, 0, W, H, shade);
                }
            }
        }
        curtain.step(now);
        if (curtain.value > 0) {
            shade.setColor(Color.argb(Math.round(255 * curtain.value), 0, 0, 0));
            c.drawRect(0, 0, W, H, shade);
        }
        c.restore();
        postInvalidateOnAnimation();
    }

    private void finishChange(long now) {
        if (coming != null) stack.push(coming);
        else if (goingBack && stack.size() > 1) stack.pop();
        else if (goingHome) while (stack.size() > 1) stack.pop();
        else if (goingBackTo != null) while (stack.size() > 1 && !goingBackTo.isInstance(stack.peek())) stack.pop();
        coming = null;
        goingBack = goingHome = false;
        goingBackTo = null;
        changeAt = -1;
        shownAt = now;
        if (!stack.isEmpty()) listener.music(stack.peek().music());
    }
}
