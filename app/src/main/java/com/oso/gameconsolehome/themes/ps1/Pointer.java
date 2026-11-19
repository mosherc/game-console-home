package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Canvas;

/**
 * Gran Turismo mode's yellow pointer, driven by a remote: it jumps to the nearest target in the direction
 * pressed (a remote has no analogue stick) and glides there, as the game's pointer moves.
 */
final class Pointer {
    private static final long GLIDE_MS = 150;
    private float fromX, fromY, toX, toY;
    private long movedAt = -1;
    private final float[] at = new float[2];

    /** Put the pointer at (x, y) at once. */
    void place(float x, float y) {
        toX = fromX = x;
        toY = fromY = y;
        movedAt = -1;
    }

    /** Glide to (x, y). */
    void moveTo(float x, float y, long now) {
        position(now, at);
        fromX = at[0];
        fromY = at[1];
        toX = x;
        toY = y;
        movedAt = now;
    }

    private void position(long now, float[] out) {
        float k = movedAt < 0 ? 1 : Math.min(1, (now - movedAt) / (float) GLIDE_MS);
        k = 1 - (1 - k) * (1 - k);
        out[0] = fromX + (toX - fromX) * k;
        out[1] = fromY + (toY - fromY) * k;
    }

    void draw(Canvas c, Gt gt, long now) {
        position(now, at);
        gt.pointer(c, at[0], at[1]);
    }

    /**
     * The index of the nearest target within 60 degrees of the direction (dx, dy) from target from, or from if
     * there's none. Targets are their pointer positions; present says which can be chosen.
     */
    static int next(float[] xs, float[] ys, boolean[] present, int from, int dx, int dy) {
        int best = from;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < xs.length; i++) {
            if (i == from || !present[i]) continue;
            double vx = xs[i] - xs[from], vy = ys[i] - ys[from], len = Math.hypot(vx, vy);
            if (len == 0) continue;
            double cos = (vx * dx + vy * dy) / len;
            if (cos < 0.5) continue;
            // nearer wins, and straighter wins among similar distances
            double d = len * (2 - cos);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }
}
