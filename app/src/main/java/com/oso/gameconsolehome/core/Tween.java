package com.oso.gameconsolehome.core;

import android.os.SystemClock;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/** A value eased from where it is toward a target; views step it each frame. */
public final class Tween {
    /** The consoles' general-purpose ease: quick out, gentle settle. */
    public static final Interpolator EASE = new PathInterpolator(.22f, .61f, .36f, 1f);

    public float from, to, value;
    private long start, dur;
    private Interpolator interp = EASE;

    public void set(float v) { from = to = value = v; dur = 0; }

    public void to(float target, long ms, Interpolator i) {
        from = value;
        to = target;
        start = SystemClock.uptimeMillis();
        dur = Math.max(1, ms);
        interp = i;
    }

    /** Advance to now; true while still moving. */
    public boolean step(long now) {
        if (value == to) return false;
        float p = Math.min(1, (now - start) / (float) dur);
        value = p >= 1 ? to : from + (to - from) * interp.getInterpolation(p);
        return true;
    }
}
