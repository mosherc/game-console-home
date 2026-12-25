package com.oso.gameconsolehome.core;

import android.os.SystemClock;
import android.util.SparseLongArray;

/** A console's focus frame: solid on the item it's on, and fading out behind it on the ones it left. */
public final class Trail {
    private final float leaves, fadeMs;
    private final SparseLongArray left = new SparseLongArray();
    private int index;

    /** leaves: how strong a frame is as the focus leaves it (0 to 1); fadeMs: how long a full one takes to go. */
    public Trail(float leaves, float fadeMs) {
        this.leaves = leaves;
        this.fadeMs = fadeMs;
    }

    public int index() { return index; }

    /** Moves the focus, leaving a trail. */
    public void to(int i) {
        if (i == index) return;
        left.put(index, SystemClock.uptimeMillis());
        index = i;
    }

    /** Puts it there with none. */
    public void set(int i) {
        left.clear();
        index = i;
    }

    /** How strong the frame on item i is; focused is whether this list has the focus. */
    public float at(int i, long now, boolean focused) {
        if (i == index) return focused ? 1 : 0;
        int at = left.indexOfKey(i);
        if (at < 0) return 0;
        float a = 1 - (now - left.valueAt(at)) / fadeMs;
        if (a > 0) return a * leaves;
        left.removeAt(at);
        return 0;
    }

    public boolean fading() { return left.size() > 0; }
}
