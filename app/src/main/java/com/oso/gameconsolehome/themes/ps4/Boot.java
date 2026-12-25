package com.oso.gameconsolehome.themes.ps4;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.Lettering;

/**
 * The PS4 starting: the PlayStation mark on black, the health notice as the blue comes up, then the welcome screen,
 * which waits for the PS button (here OK). Times are seconds from the reference recording.
 */
final class Boot {
    /** When the welcome screen's music starts, and when the screen is up and starts waiting. */
    static final float MUSIC = 5.09f, WAITS = 9.8f;
    /** From here a press goes on to the home. */
    static final float WELCOME = 7.95f;

    private static final float MARK_IN = 0.35f, MARK_OUT = 3.9f, MARK_FADE = 0.3f, NOTICE_IN = 4.55f, NOTICE_OUT = 7.0f, NOTICE_FADE = 0.2f;
    private static final float DUSK_FROM = 4.9f, DUSK = 0.6f, DUSK_LIGHT = 0.17f, DAWN_FROM = 6.45f, DAWN = 1.2f, HELLO_FROM = 8, HELLO = 1.7f;
    /** How long the welcome takes to leave, and its darker blue to lift. */
    private static final float LEAVE = 0.22f, LIFT_FROM = 0.3f, LIFT = 0.8f;
    /** Pages settle from this much smaller, and leave to it. */
    private static final float SMALLER = 0.757f;
    private static final float MARK_W = 260;

    private final Drawable mark;
    private final Paint notice, welcome, press, stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ps4 = new Path();

    Boot(Context c, Ps4Ui ui) {
        mark = c.getDrawable(R.drawable.ps_logo).mutate();
        notice = centred(ui, 41);
        welcome = centred(ui, 42);
        press = centred(ui, 35);
        // the PS4 wordmark, as strokes along its letters' middles
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(8);
        stroke.setColor(Color.WHITE);
        ps4.moveTo(289, 87);
        ps4.lineTo(362, 87);
        ps4.cubicTo(383, 87, 383, 115, 362, 115);
        ps4.lineTo(306, 115);
        ps4.quadTo(293, 115, 293, 128);
        ps4.lineTo(293, 147);
        ps4.moveTo(488, 87);
        ps4.lineTo(452, 87);
        ps4.quadTo(434, 87, 434, 105);
        ps4.lineTo(434, 125);
        ps4.quadTo(434, 143, 416, 143);
        ps4.lineTo(380, 143);
        ps4.moveTo(585, 135);
        ps4.lineTo(484, 135);
        ps4.lineTo(558, 87);
        ps4.quadTo(565, 83, 565, 94);
        ps4.lineTo(565, 147);
    }

    private static Paint centred(Ps4Ui ui, float size) {
        Paint p = Lettering.style(ui.type.light, size, Ps4Ui.TEXT);
        p.setTextAlign(Paint.Align.CENTER);
        return p;
    }

    /** How far the blue has come up at t. */
    static float light(float t) {
        return DUSK_LIGHT * Ps4Ui.phase(t, DUSK_FROM, DUSK) + (1 - DUSK_LIGHT) * Ps4Ui.phase(t, DAWN_FROM, DAWN);
    }

    /** How much of the welcome screen's own colours show at t; entered is the time since the press, or negative before it. */
    static float hello(float t, float entered) {
        return Ps4Ui.phase(t, HELLO_FROM, HELLO) * (entered < 0 ? 1 : 1 - Ps4Ui.phase(entered, LIFT_FROM, LIFT));
    }

    void draw(Canvas c, float t, float entered) {
        float a = Math.min(Ps4Ui.clamp(t / MARK_IN), 1 - Ps4Ui.clamp((t - MARK_OUT) / MARK_FADE));
        if (a > 0) mark(c, Ps4View.W / 2 - MARK_W / 2, 435, MARK_W, a);
        a = Math.min(Ps4Ui.clamp((t - NOTICE_IN) / NOTICE_FADE), 1 - Ps4Ui.clamp((t - NOTICE_OUT) / NOTICE_FADE));
        Lettering.text(c, "See important health and safety warnings in the Settings menu.", Ps4View.W / 2, 554, notice, a);
        float in = Ps4Ui.clamp((t - WELCOME) / 0.25f), out = entered < 0 ? 0 : Ps4Ui.clamp(entered / LEAVE);
        a = in * (1 - out);
        if (a <= 0) return;
        c.save();
        float s = Ps4Ui.lerp(SMALLER, 1, 1 - (1 - in) * (1 - in)) * Ps4Ui.lerp(1, SMALLER, out * out);
        c.scale(s, s, Ps4View.W / 2, Ps4View.H / 2);
        mark(c, 112, 58, 133, a);
        stroke.setAlpha(Ps4Ui.alpha(a));
        c.drawPath(ps4, stroke);
        Lettering.text(c, "Welcome Back to PlayStation", Ps4View.W / 2, 509, welcome, a);
        Lettering.text(c, "Press the PS button to use the controller.", Ps4View.W / 2, 591, press, a);
        c.restore();
    }

    private void mark(Canvas c, float l, float t, float w, float a) {
        mark.setBounds(Math.round(l), Math.round(t), Math.round(l + w), Math.round(t + w * mark.getIntrinsicHeight() / mark.getIntrinsicWidth()));
        mark.setAlpha(Ps4Ui.alpha(a));
        mark.draw(c);
    }
}
