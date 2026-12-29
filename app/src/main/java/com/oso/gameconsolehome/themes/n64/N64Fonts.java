package com.oso.gameconsolehome.themes.n64;

import android.content.Context;
import android.graphics.Typeface;

/**
 * Shared loader for the Nintendo 64 theme's Super Mario 64 typefaces:
 * - {@code hud(ctx)}: UltraMario66 (chunky tilted SM64 HUD / PAUSE / START / counter font)
 * - {@code dialog(ctx)}: Kingdom Hand (tall narrow SM64 dialog box & pause menu font)
 */
final class N64Fonts {
    private static Typeface hud;
    private static Typeface dialog;

    private N64Fonts() {}

    static synchronized Typeface hud(Context ctx) {
        if (hud == null) {
            try {
                hud = Typeface.createFromAsset(ctx.getAssets(), "n64/fonts/UltraMario66.ttf");
            } catch (Throwable t) {
                hud = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
            }
        }
        return hud;
    }

    static synchronized Typeface dialog(Context ctx) {
        if (dialog == null) {
            try {
                dialog = Typeface.createFromAsset(ctx.getAssets(), "n64/fonts/Kingdom_Hand.otf");
            } catch (Throwable t) {
                dialog = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
            }
        }
        return dialog;
    }
}
