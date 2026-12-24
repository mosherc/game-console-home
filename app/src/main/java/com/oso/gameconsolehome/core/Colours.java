package com.oso.gameconsolehome.core;

import android.graphics.Color;

/** Colour arithmetic the themes' views share. */
public final class Colours {
    private Colours() { }

    /** c with its own alpha scaled by a (0 to 255). */
    public static int scaleAlpha(int c, int a) {
        return (c & 0x00FFFFFF) | (Math.max(0, Math.min(255, Color.alpha(c) * a / 255)) << 24);
    }

    /** Opaque, t of the way from a to b. */
    public static int blend(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
}
