package com.oso.gameconsolehome.themes.ps1;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.Tween;

/**
 * The PlayStation's screen: the boot, then Gran Turismo's menus. Everything is drawn in a 1280 x 720 layout
 * (the reference recordings' own frame, a 4:3 picture stretched to 16:9 as the console fills a wide TV) and
 * scaled to the view.
 */
final class Ps1View extends View {
    static final float W = 1280, H = 720;
    /** The console's picture height while booting (interlaced) and in the game's menus. */
    static final int BOOT_ROWS = 480, GAME_ROWS = 240;
    /** Where in the boot its sound starts (the recording's sound begins in the black before the fade). */
    private static final long SOUND_AT_MS = 100;
    /** Debug only: freezes the boot at a moment, in seconds (set by DebugSnapshot). */
    private static final String INTRO_AT = "gch.introAt";

    interface Listener {
        /** The boot finished or was skipped. */
        void introDone();

        /** The picture's line count changed (for the scanlines). */
        void rows(int rows);
    }

    enum Screen { BOOT, TITLE }

    private final Listener listener;
    private final Boot boot;
    private final android.graphics.Paint shade = new android.graphics.Paint();
    private Screen screen = Screen.TITLE;
    private long bootAt;

    /** Black over everything: launching, coming back from an app, the screen saver. */
    final Tween curtain = new Tween();

    Ps1View(Context c, Listener l) {
        super(c);
        listener = l;
        boot = new Boot(c.getAssets());
        setFocusable(true);
    }

    /** Starts the boot; call just after its sound starts (the sound's first moment is 0.1 s into the boot). */
    void playIntro() {
        screen = Screen.BOOT;
        bootAt = SystemClock.uptimeMillis() - SOUND_AT_MS;
        listener.rows(BOOT_ROWS);
        invalidate();
    }

    void skipIntro() {
        if (screen == Screen.BOOT) endBoot();
    }

    private void endBoot() {
        screen = Screen.TITLE;
        listener.rows(GAME_ROWS);
        listener.introDone();
    }

    boolean key(KeyEvent e) {
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (screen == Screen.BOOT) {
            if (down && e.getRepeatCount() == 0) skipIntro();
            return true;
        }
        return false;
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        c.save();
        c.scale(getWidth() / W, getHeight() / H);
        if (screen == Screen.BOOT) {
            float t = (now - bootAt) / 1000f;
            String at = System.getProperty(INTRO_AT);
            if (at != null) t = Float.parseFloat(at);
            if (t >= Boot.LENGTH) endBoot();
            else boot.draw(c, t);
        }
        if (screen != Screen.BOOT) c.drawColor(Color.BLACK);
        curtain.step(now);
        float black = curtain.value;
        if (black > 0) {
            shade.setColor(Color.argb(Math.round(255 * black), 0, 0, 0));
            c.drawRect(0, 0, W, H, shade);
        }
        c.restore();
        postInvalidateOnAnimation();
    }
}
