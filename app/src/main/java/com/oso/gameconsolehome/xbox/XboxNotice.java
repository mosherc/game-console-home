package com.oso.gameconsolehome.xbox;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayDeque;
import java.util.function.Function;

/**
 * The Xbox 360 notification, shared by the Xbox themes: the orb (or alert glyph) pops in, the dark
 * lozenge sweeps out from it, two lines fade in, and after a few seconds it all folds back. Queued while
 * one shows. Drawn in a 1280 x 720 text space; text is drawn at the screen's own pixel size.
 */
public final class XboxNotice {
    /** DashX360's RunSignInToastSequenceAsync, in ms from the start. */
    private static final long N_ICON = 120, N_ICON_POP = 300, N_ICON_SETTLE = 415, N_PILL = 470, N_PILL_END = 735,
            N_TEXT = 790, N_TEXT_END = 975, N_HOLD_END = 3425, N_TEXT_OUT = 3610, N_FOLD = 3760, N_FOLD_END = 4080,
            N_END = 4160;
    /** Its height and text, measured against the screen in the style guide's screenshot. */
    private static final float H = 51, TEXT = 17.5f;

    private final ArrayDeque<String[]> queue = new ArrayDeque<>();
    private final Function<String, Bitmap> icons;
    private final Runnable sound;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF rect = new RectF();
    /** The lozenge: dark grey to black (style guide, Notification). */
    private final Shader lozenge = new LinearGradient(0, 0, 0, H, new int[] {0xF23A3A38, 0xF4272725, 0xF61B1B1A},
            new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP);
    private String[] showing;
    private long at;
    private boolean sounded;
    /** Where it sits: its centre, in the text space. */
    private float cx = 640, cy = 621;

    /**
     * icons: loads "orb" (signed in) and "alert" (anything else) glyphs; sound: the popup sound, played
     * as the icon pops in.
     */
    public XboxNotice(Typeface face, Function<String, Bitmap> icons, Runnable sound) {
        this.icons = icons;
        this.sound = sound;
        text.setTypeface(face);
        line.setStyle(Paint.Style.STROKE);
    }

    public void place(float centreX, float centreY) {
        cx = centreX;
        cy = centreY;
    }

    public void post(String line1, String line2, boolean signIn, long now) {
        queue.add(new String[] {line1, line2 == null ? "" : line2, signIn ? "orb" : "alert"});
        if (showing == null) next(now);
    }

    public boolean active() { return showing != null; }

    private void next(long now) {
        showing = queue.poll();
        at = now;
        sounded = false;
    }

    /** Draws the current one (k: screen pixels per text-space unit); true while one is up. */
    public boolean draw(Canvas canvas, long now, float k) {
        if (showing == null) return false;
        long t = now - at;
        if (!sounded && t >= N_ICON) {
            sounded = true;
            if (sound != null) sound.run();
        }
        if (t >= N_END) {
            next(now);
            return showing != null;
        }
        drawAt(canvas, t, k);
        return true;
    }

    private void drawAt(Canvas canvas, long t, float k) {
        String[] n = showing;
        text.setTextSize(TEXT);
        float textW = Math.min(300, Math.max(text.measureText(n[0]), text.measureText(n[1])));
        float h = H, pw = h + 8 + textW + 22, ox = cx - pw / 2, oy = cy - h / 2;
        float all = t < N_FOLD_END ? 1 : 1 - clamp01((t - N_FOLD_END) / (float) (N_END - N_FOLD_END));
        float pill, pillA, iconS, iconA, textA;
        if (t < N_FOLD) {
            pill = cubicOut((t - N_PILL) / (float) (N_PILL_END - N_PILL));
            pillA = clamp01((t - N_PILL) / 110f);
            iconS = t < N_ICON_POP ? lerp(0.56f, 1.04f, cubicOut((t - N_ICON) / (float) (N_ICON_POP - N_ICON)))
                    : lerp(1.04f, 1, cubicOut((t - N_ICON_POP) / (float) (N_ICON_SETTLE - N_ICON_POP)));
            iconA = cubicOut((t - N_ICON) / 150f);
            textA = t < N_HOLD_END ? clamp01((t - N_TEXT) / (float) (N_TEXT_END - N_TEXT))
                    : 1 - cubicIn((t - N_HOLD_END) / (float) (N_TEXT_OUT - N_HOLD_END));
        } else {
            pill = 1 - cubicIn((t - N_FOLD) / (float) (N_FOLD_END - N_FOLD));
            pillA = 1 - cubicIn((t - N_FOLD) / 300f);
            iconS = lerp(1, 0.52f, cubicIn((t - N_FOLD) / 210f));
            iconA = 1 - cubicIn((t - N_FOLD) / 210f);
            textA = 0;
        }
        if (pill > 0.001f) {
            canvas.save();
            canvas.scale(pill, 1, ox, oy);
            // a soft shadow, then the lozenge with a faint light rim along its top
            fill.setColor(Color.argb(Math.round(110 * pillA * all), 0, 0, 0));
            rect.set(ox, oy + 3, ox + pw, oy + h + 3);
            canvas.drawRoundRect(rect, h / 2, h / 2, fill);
            canvas.translate(ox, oy);
            fill.setShader(lozenge);
            fill.setAlpha(Math.round(255 * pillA * all));
            rect.set(0, 0, pw, h);
            canvas.drawRoundRect(rect, h / 2, h / 2, fill);
            fill.setShader(null);
            fill.setAlpha(255);
            line.setStrokeWidth(1.2f);
            line.setColor(Color.argb(Math.round(0x48 * pillA * all), 255, 255, 255));
            rect.inset(0.8f, 0.8f);
            canvas.drawRoundRect(rect, h / 2, h / 2, line);
            canvas.restore();
        }
        Bitmap icon = icons.apply(n[2]);
        if (icon != null && iconA > 0.001f) {
            float ix = ox + h / 2, iy = oy + h / 2, r = h / 2 * iconS;
            img.setAlpha(Math.round(255 * clamp01(iconA) * all));
            rect.set(ix - r, iy - r, ix + r, iy + r);
            canvas.drawBitmap(icon, null, rect, img);
            img.setAlpha(255);
        }
        if (textA > 0.001f) {
            text.setTextAlign(Paint.Align.LEFT);
            text.setColor(Color.argb(Math.round(248 * textA * all), 255, 255, 255));
            float tx = ox + h + 8, ty = oy + h / 2 - 3;
            sharp(canvas, text, ellipsize(text, n[0], textW), tx, ty, k);
            sharp(canvas, text, ellipsize(text, n[1], textW), tx, ty + 20, k);
        }
    }

    /**
     * Text at the screen's own pixel size: glyphs drawn through a scaled canvas come out soft on the TV,
     * so the line undoes the scale (k) around its origin and is drawn at the larger size instead.
     */
    public static void sharp(Canvas canvas, Paint p, String s, float x, float y, float k) {
        if (k == 1) {
            canvas.drawText(s, x, y, p);
            return;
        }
        float size = p.getTextSize();
        canvas.save();
        canvas.scale(1 / k, 1 / k, x, y);
        p.setTextSize(size * k);
        canvas.drawText(s, x, y, p);
        p.setTextSize(size);
        canvas.restore();
    }

    public static String ellipsize(Paint p, String s, float max) {
        if (p.measureText(s) <= max) return s;
        String e = "…";
        int n = s.length();
        while (n > 1 && p.measureText(s, 0, n) + p.measureText(e) > max) n--;
        return s.substring(0, n).trim() + e;
    }

    private static float cubicOut(float t) {
        t = clamp01(t);
        float u = 1 - t;
        return 1 - u * u * u;
    }

    private static float cubicIn(float t) {
        t = clamp01(t);
        return t * t * t;
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float clamp01(float v) { return Math.max(0, Math.min(1, v)); }
}
