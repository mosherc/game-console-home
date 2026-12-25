package com.oso.gameconsolehome.themes.ps4;

import android.os.SystemClock;
import android.util.SparseLongArray;

/**
 * The PS4's focus: solid white on the item it's on, and fading out behind it on the ones it left (measured from
 * the console's lists: the frame drops at once to over half, then is gone within the half second).
 */
final class Trail {
    private static final float LEFT = 0.62f, FADE_MS = 400;

    private final SparseLongArray left = new SparseLongArray();
    private int index;

    int index() { return index; }

    /** Moves the focus, leaving a trail. */
    void to(int i) {
        if (i == index) return;
        left.put(index, SystemClock.uptimeMillis());
        index = i;
    }

    /** Puts it there with none. */
    void set(int i) {
        left.clear();
        index = i;
    }

    /** How strong the frame on item i is; focused is whether this list has the focus. */
    float at(int i, long now, boolean focused) {
        if (i == index) return focused ? 1 : 0;
        int at = left.indexOfKey(i);
        if (at < 0) return 0;
        float a = 1 - (now - left.valueAt(at)) / FADE_MS;
        if (a > 0) return a * LEFT;
        left.removeAt(at);
        return 0;
    }

    boolean fading() { return left.size() > 0; }
}
