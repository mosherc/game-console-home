package com.oso.gameconsolehome.core;

import android.os.SystemClock;

/**
 * The PlayStation 4 and 5 interfaces' motion: a critically damped spring, quick to start and settling softly without
 * overshoot. Fitted to the PS5's own picture, where its tiles move at a stiffness of about 12 per second.
 * Retargeting mid-flight keeps the velocity, so a held direction glides instead of restarting each step.
 */
public final class Spring {
    /** How the PS5's tiles move. */
    public static final float ROW = 12;
    private static final float REST = 0.002f;

    private final float w;
    public float value, target, velocity;
    private long last;

    public Spring(float w) { this.w = w; }

    public void set(float v) {
        value = target = v;
        velocity = 0;
    }

    public void to(float t) {
        if (!moving()) last = SystemClock.uptimeMillis();
        target = t;
    }

    public boolean moving() { return Math.abs(value - target) > REST || Math.abs(velocity) > REST * w; }

    /** Advances to now; true while still moving. */
    public boolean step(long now) {
        if (!moving()) {
            value = target;
            velocity = 0;
            last = now;
            return false;
        }
        float dt = Math.min(0.1f, Math.max(0, (now - last) / 1000f));
        last = now;
        // the closed form of x'' = -w^2 x - 2w x', from where it is
        float y = value - target, c = velocity + w * y, e = (float) Math.exp(-w * dt);
        value = target + (y + c * dt) * e;
        velocity = (velocity - w * c * dt) * e;
        return true;
    }

    /** How far a spring released from rest has come (0 to 1), t seconds after its release. */
    public static float fromRest(float t, float w) {
        if (t <= 0) return 0;
        return 1 - (1 + w * t) * (float) Math.exp(-w * t);
    }
}
