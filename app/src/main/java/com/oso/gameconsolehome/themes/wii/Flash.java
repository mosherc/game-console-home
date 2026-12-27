package com.oso.gameconsolehome.themes.wii;

import android.os.SystemClock;

/** The white a button goes as it's pressed. */
final class Flash {
    private static final float MS = 133;
    private long at;
    private int on = -1;

    void go(int button) {
        on = button;
        at = SystemClock.uptimeMillis();
    }

    float at(int button, long now) { return button == on ? Ui.clamp(1 - (now - at) / MS) : 0; }

    boolean going(long now) { return now - at < MS; }
}
