package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.xbox.Gamer;

/** What drops in at the left edge: who has signed in, with their controller's charge, or a message. */
final class Toast {
    /** The sign-in shows over the entrance, in seconds from the PS button. */
    private static final float SIGN_IN = 0.15f, SIGN_OUT = 3.95f, FADE = 0.2f, SECONDS = 4;
    private static final float RIGHT = 318, TOP = 134, SPLIT = 192, BOTTOM = 264, MESSAGE_B = 218, MESSAGE_W = 900;
    private static final int GREY = Color.rgb(128, 128, 128), WHITE = Color.rgb(250, 250, 250), BLUE = Color.rgb(30, 110, 230);

    private final Ps4Ui ui;
    private final Paint name, message;
    private String text;
    private long since;

    Toast(Ps4Ui ui) {
        this.ui = ui;
        name = Lettering.style(ui.type.light, 29, Ps4Ui.TEXT);
        name.setTextAlign(Paint.Align.RIGHT);
        message = Lettering.style(ui.type.light, 29, Ps4Ui.INK);
    }

    void say(String text, long now) {
        this.text = text;
        since = now;
    }

    boolean showing() { return text != null; }

    /** entered: seconds into the entrance, or negative. */
    void draw(Canvas c, long now, float entered) {
        if (text != null) {
            float t = (now - since) / 1000f;
            if (t > SECONDS) text = null;
            else message(c, fade(t, 0, SECONDS));
        } else if (entered >= 0) signIn(c, fade(entered, SIGN_IN, SIGN_OUT));
    }

    private static float fade(float t, float from, float to) { return Math.min(Ps4Ui.clamp((t - from) / FADE), Ps4Ui.clamp((to - t) / FADE)); }

    private void message(Canvas c, float a) {
        String s = Lettering.fit(text, message, MESSAGE_W);
        float right = 134 + message.measureText(s) + 36;
        ui.box(c, 0, TOP, right, MESSAGE_B, WHITE, a);
        ui.box(c, 0, TOP, right, TOP + 3, BLUE, a);
        ui.glyph(c, Glyph.INFO, 88, 177, 40, BLUE, a);
        Lettering.text(c, s, 134, 187, message, a);
    }

    private void signIn(Canvas c, float a) {
        if (a <= 0) return;
        ui.box(c, 0, TOP, RIGHT, SPLIT - 2, GREY, a);
        ui.box(c, 0, SPLIT - 2, RIGHT, SPLIT, BLUE, a);
        ui.box(c, 0, SPLIT, RIGHT, BOTTOM, WHITE, a);
        String s = Lettering.fit(Gamer.tag(), name, 190);
        float x = 292 - name.measureText(s);
        Lettering.text(c, s, 292, 173, name, a);
        ui.picture(c, Gamer.picture(), x - 52, 147, x - 20, 179, a);
        ui.glyph(c, Glyph.CONTROLLER, 173, 228, 38, Ps4Ui.INK, a);
        ui.outline(c, 201, 215, 241, 239, 3, Ps4Ui.INK, a);
        ui.box(c, 197, 222, 201, 232, Ps4Ui.INK, a);
        for (int i = 0; i < 3; i++) ui.box(c, 207 + i * 10, 220, 214 + i * 10, 234, Ps4Ui.INK, a);
    }
}
