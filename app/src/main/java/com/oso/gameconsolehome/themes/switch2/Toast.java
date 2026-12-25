package com.oso.gameconsolehome.themes.switch2;

import android.graphics.Canvas;
import android.graphics.Paint;

import com.oso.gameconsolehome.core.Lettering;

/** A message that comes in at the top left for a few seconds. */
final class Toast {
    private static final float SECONDS = 4, MOVE = 0.2f;

    private final Ui ui;
    private final Paint text;
    private String message;
    private long since;

    Toast(Ui ui) {
        this.ui = ui;
        text = ui.style(34);
    }

    void say(String s, long now) {
        message = Lettering.fit(s, text, 1200);
        since = now;
    }

    boolean showing() { return message != null; }

    void draw(Canvas c, long now) {
        if (message == null) return;
        float t = (now - since) / 1000f;
        if (t > SECONDS) {
            message = null;
            return;
        }
        float a = Math.min(Ui.clamp(t / MOVE), Ui.clamp((SECONDS - t) / MOVE)), x = 40 - 60 * (1 - a) * (1 - a);
        ui.box(c, x, 36, x + text.measureText(message) + 80, 132, 16, ui.palette.focused, a);
        ui.frame(c, x, 36, x + text.measureText(message) + 80, 132, 16, 2, ui.palette.line, a);
        Ui.text(c, message, x + 40, 96, text, ui.palette.text, a);
    }
}
