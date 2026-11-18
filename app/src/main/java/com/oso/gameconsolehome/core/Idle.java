package com.oso.gameconsolehome.core;

import android.os.SystemClock;

/**
 * The consoles' screen saver: after a while without a key the screen dims, and the next key only
 * brightens it again (that key and its release are swallowed).
 */
public final class Idle {
    private final long afterMs;
    private long lastKey = SystemClock.uptimeMillis();
    private boolean dimmed, swallowUp;

    public Idle(long afterMs) { this.afterMs = afterMs; }

    public boolean dimmed() { return dimmed; }

    /** Start counting again (Home shown, intro ended). */
    public void reset() {
        lastKey = SystemClock.uptimeMillis();
        dimmed = swallowUp = false;
    }

    /** Called each frame while the menu is up; true once, when it's time to dim. */
    public boolean tick() {
        if (dimmed || SystemClock.uptimeMillis() - lastKey <= afterMs) return false;
        dimmed = true;
        return true;
    }

    /**
     * Feed a key through. Returns true when it was used to wake the screen (so the theme ignores it);
     * wake runs on the key that wakes.
     */
    public boolean consume(boolean down, Runnable wake) {
        lastKey = SystemClock.uptimeMillis();
        if (dimmed) {
            if (down) {
                dimmed = false;
                swallowUp = true;
                wake.run();
            }
            return true;
        }
        if (swallowUp && !down) {
            swallowUp = false;
            return true;
        }
        return false;
    }
}
