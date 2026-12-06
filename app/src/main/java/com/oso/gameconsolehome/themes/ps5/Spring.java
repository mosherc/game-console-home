package com.oso.gameconsolehome.themes.ps5;

import android.os.SystemClock;

/**
 * The PS5 interface's motion: a critically damped spring, quick to start and settling softly without
 * overshoot. Fitted to the console's own picture, where its tiles move at a stiffness of about 12 per second.
 * Retargeting mid-flight keeps the velocity, so a held direction glides instead of restarting each step.
 */
final class Spring {
    /** How the console's tiles move. */
    static final float ROW = 12;
    private static final float REST = 0.002f;

    private final float w;
    float value, target, velocity;
    private long last;

    Spring(float w) { this.w = w; }

    void set(float v) {
        value = target = v;
        velocity = 0;
    }

    void to(float t) {
        if (!moving()) last = SystemClock.uptimeMillis();
        target = t;
    }

    boolean moving() { return Math.abs(value - target) > REST || Math.abs(velocity) > REST * w; }

    /** Advances to now; true while still moving. */
    boolean step(long now) {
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
    static float fromRest(float t, float w) {
        if (t <= 0) return 0;
        return 1 - (1 + w * t) * (float) Math.exp(-w * t);
    }
}
