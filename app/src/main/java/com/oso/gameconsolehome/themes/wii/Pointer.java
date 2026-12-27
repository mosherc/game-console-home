package com.oso.gameconsolehome.themes.wii;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.Shader;

import com.oso.gameconsolehome.core.IconPen;
import com.oso.gameconsolehome.core.Tween;

/** The first player's hand, which goes to whatever has the focus, and leaves the screen when the remote's put down. */
final class Pointer {
    private static final long GLIDE_MS = 170, RESTS_MS = 5000, FADE_MS = 300;
    private static final Shader SKIN = new LinearGradient(0, 0, 0, 108,
            new int[] {Ui.WHITE, 0xfff4fbff, 0xffbfe2fb}, new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP);

    private final Ui ui;
    private final Path hand, one;
    private final Tween x = new Tween(), y = new Tween();
    private long usedAt = -RESTS_MS * 2;

    Pointer(Ui ui) {
        this.ui = ui;
        // its fingertip is at the origin
        hand = new IconPen().box(-10, -2, 10, 60, 10).box(9, 36, 24, 70, 7.5f).box(23, 40, 37, 70, 7).box(36, 45, 49, 74, 6.5f)
                .box(-24, 52, -9, 84, 7.5f).add(palm()).path;
        one = new IconPen().poly(5, 65, 19, 65, 19, 97, 9, 97, 9, 74, 1, 74, 1, 68).path;
    }

    private static Path palm() {
        Path p = new Path();
        p.moveTo(-10, 50);
        p.lineTo(49, 58);
        p.lineTo(49, 80);
        p.quadTo(48, 94, 38, 100);
        p.lineTo(38, 108);
        p.lineTo(-10, 108);
        p.lineTo(-10, 101);
        p.quadTo(-23, 94, -24, 78);
        p.close();
        return p;
    }

    /** The remote's been used: the hand shows, and goes there. */
    void to(PointF at, long now) {
        boolean away = !showing(now);
        usedAt = now;
        if (away) {
            x.set(at.x);
            y.set(at.y);
        } else if (at.x != x.to || at.y != y.to) {
            x.to(at.x, GLIDE_MS, Tween.EASE);
            y.to(at.y, GLIDE_MS, Tween.EASE);
        }
    }

    void hide() { usedAt = -RESTS_MS * 2; }

    boolean showing(long now) { return now - usedAt < RESTS_MS + FADE_MS; }

    boolean animating(long now) { return x.value != x.to || y.value != y.to || (showing(now) && now - usedAt > RESTS_MS); }

    void draw(Canvas c, long now) {
        x.step(now);
        y.step(now);
        float a = Ui.clamp((RESTS_MS + FADE_MS - (now - usedAt)) / (float) FADE_MS);
        if (a <= 0) return;
        c.save();
        c.translate(x.value + 7, y.value + 8);
        ui.outline(c, hand, 12, Ui.BLACK, 0.25f * a);
        ui.path(c, hand, Ui.BLACK, 0.25f * a);
        c.translate(-7, -8);
        ui.outline(c, hand, 12, Ui.BLACK, a);
        ui.shade(c, hand, SKIN, a);
        ui.path(c, one, 0xff1a90ee, a);
        c.restore();
    }
}
