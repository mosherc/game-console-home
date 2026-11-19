package com.oso.gameconsolehome.themes.gbc;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * Renders the iconic Grape Purple Game Boy Color handheld framing around the 160 x 144 GBC LCD,
 * modeled directly after brundolf's "Pure CSS Game Boy" (codepen.io/brundolf/pen/beagbQ).
 *
 * <p>Live input feedback highlights whichever D-pad direction or A / B / Start button is pressed.
 */
final class GbcShell {
    static final int LCD_W = 160;
    static final int LCD_H = 144;

    // Logical reference dimensions matching brundolf's 350 x 570 proportions (with crisp 10:9 LCD)
    private static final float DEV_W = 350f;
    private static final float DEV_H = 570f;

    // Exact colors from brundolf/pen/beagbQ
    private static final int SHELL_MAIN   = 0xFF4F50DB;
    private static final int SHELL_TOP    = 0xFF0D0E51;
    private static final int SHELL_BOT    = 0xFF3D38B5;
    private static final int SHELL_RIM    = 0xFF9998EB;
    private static final int BEZEL_BG     = 0xFF23252D;
    private static final int LABEL_MUTED  = 0xFF67879A;
    private static final int LED_RED      = 0xFFCA1A21;
    private static final int LED_GLOW     = 0xFFFF552E;
    private static final int NIN_DARK     = 0xFF3436BF;
    private static final int NIN_LIGHT    = 0xFF6B67ED;
    private static final int DPAD_FACE    = 0xFF565E6A;
    private static final int DPAD_PRESSED = 0xFF3A404B;
    private static final int DPAD_CARET   = 0xFF333A4A;
    private static final int AB_FACE      = 0xFF2C313E;
    private static final int AB_PRESSED   = 0xFF1A1E28;
    private static final int PILL_TOP     = 0xFF0B0A1C;
    private static final int PILL_BOT     = 0xFF62636C;
    private static final int SPK_OPEN     = 0xFF0A0717;
    private static final int SPK_TOP      = 0xFF6664E5;
    private static final int SPK_BOT      = 0xFF2D3590;

    private static final int[] COLOR_LETTERS = {
            0xFFAA2058, // C
            0xFF605BD9, // O
            0xFF78B930, // L
            0xFFB6B524, // O
            0xFF317AAF  // R
    };

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lcdPaint = new Paint();
    private final RectF rf = new RectF();
    private final Rect srcR = new Rect(0, 0, LCD_W, LCD_H);
    private final RectF dstR = new RectF();
    private final Path tri = new Path();

    private final Typeface sansBold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
    private final Typeface sansBoldItalic = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC);
    private final Typeface playfulBold = Typeface.create("casual", Typeface.BOLD);

    // Live pressed button states for tactile animation
    int pressedDir = -1; // 0=D, 1=U, 2=L, 3=R
    boolean pressedA;
    boolean pressedB;
    boolean pressedStart;

    GbcShell() {
        lcdPaint.setFilterBitmap(false);
        lcdPaint.setAntiAlias(false);
        lcdPaint.setDither(false);
    }

    /**
     * Draws the full Grape Game Boy Color shell centered in the view and blits {@code lcdBitmap}
     * cleanly inside its display aperture.
     *
     * @param nightBlend 0 = daytime studio backdrop, 1 = dark midnight living-room backdrop
     */
    void draw(Canvas c, int viewW, int viewH, Bitmap lcdBitmap, float nightBlend) {
        if (viewW <= 0 || viewH <= 0) return;

        // 1. Subtle studio backdrop gradient (bright soft gray by day, deep slate at night)
        int topDay = Color.rgb(240, 240, 245), botDay = Color.rgb(172, 174, 184);
        int topNight = Color.rgb(24, 27, 42), botNight = Color.rgb(10, 12, 20);
        int bgTop = lerpColor(topDay, topNight, nightBlend);
        int bgBot = lerpColor(botDay, botNight, nightBlend);
        p.reset();
        p.setAntiAlias(true);
        p.setShader(new LinearGradient(0, 0, 0, viewH, bgTop, bgBot, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, viewW, viewH, p);
        p.setShader(null);

        // Frame everything from the D-pad / A / B and up (y = -5 .. 454) so the GBC display is
        // much larger on TV while the lower Grape body extends cleanly to the bottom edge.
        float visibleH = 456f;
        float padTop = Math.max(14f, viewH * 0.022f);
        float scale = Math.min((viewW - 40f) / DEV_W, (viewH - padTop) / visibleH);
        float ox = (viewW - DEV_W * scale) * 0.5f;
        float oy = padTop + 5f * scale;

        c.save();
        c.translate(ox, oy);
        c.scale(scale, scale);

        // 2. Soft drop shadow behind handheld
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb(Math.round(70 + 60 * nightBlend), 6, 7, 18));
        rf.set(6, 12, DEV_W + 6, DEV_H + 16);
        c.drawRoundRect(rf, 24, 24, p);

        // 3. Outer Grape shell top lip shadow (#0d0e51) & bottom chin shadow (#3d38b5)
        p.setColor(SHELL_TOP);
        rf.set(0, -5, DEV_W, 44);
        c.drawRoundRect(rf, 20, 20, p);

        p.setColor(SHELL_BOT);
        rf.set(0, 5, DEV_W, DEV_H + 5);
        c.drawRoundRect(rf, 20, 20, p);
        rf.set(5, DEV_H - 29, DEV_W - 5, DEV_H + 21);
        c.drawOval(rf, p);

        // Rim highlight along bottom chin curve (#9998eb)
        p.setColor(SHELL_RIM);
        rf.set(5, DEV_H - 32, DEV_W - 5, DEV_H + 18);
        c.drawOval(rf, p);

        // Main Grape body (#4f50db) + curved chin
        p.setColor(SHELL_MAIN);
        rf.set(0, 0, DEV_W, DEV_H);
        c.drawRoundRect(rf, 20, 20, p);
        rf.set(5, DEV_H - 34, DEV_W - 5, DEV_H + 16);
        c.drawOval(rf, p);

        // 4. Dark Screen Bezel (.screen-area: x=20..330, y=20..292 + curved bottom)
        float bx = 20f, by = 20f, bw = 310f, bh = 258f;
        p.setColor(Color.BLACK);
        rf.set(bx - 2, by - 2, bx + bw + 2, by + bh + 2);
        c.drawRoundRect(rf, 16, 16, p);
        rf.set(bx + 5, by + bh - 18, bx + bw - 5, by + bh + 12);
        c.drawOval(rf, p);

        p.setColor(BEZEL_BG);
        rf.set(bx, by, bx + bw, by + bh);
        c.drawRoundRect(rf, 15, 15, p);
        rf.set(bx + 5, by + bh - 20, bx + bw - 5, by + bh + 10);
        c.drawOval(rf, p);

        // 5. POWER LED + 3 arcs (left bezel: x=20..70, y=96)
        float ledCx = bx + 15f, ledCy = by + 84f;
        p.setShader(new RadialGradient(ledCx, ledCy, 11f,
                Color.argb(210, 255, 85, 46), Color.argb(0, 255, 85, 46), Shader.TileMode.CLAMP));
        c.drawCircle(ledCx, ledCy, 11f, p);
        p.setShader(null);
        p.setColor(LED_RED);
        c.drawCircle(ledCx, ledCy, 4f, p);

        // 3 crescent arcs )))
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f);
        p.setColor(LABEL_MUTED);
        for (int i = 0; i < 3; i++) {
            float ax = ledCx + 5f + i * 5f;
            rf.set(ax - 3.5f, ledCy - 4f, ax + 3.5f, ledCy + 4f);
            c.drawArc(rf, -55f, 110f, false, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(sansBold);
        p.setTextSize(8.8f);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(LABEL_MUTED);
        c.drawText("POWER", bx + 25f, ledCy + 16f, p);

        // 6. Crisp 160 x 144 Display Aperture (210 x 189 = exact 10:9 ratio inside bezel!)
        float dispW = 210f, dispH = 189f;
        float dispX = bx + (bw - dispW) * 0.5f;
        float dispY = by + 30f;

        p.setColor(0xFF111318);
        rf.set(dispX - 1.5f, dispY - 1.5f, dispX + dispW + 1.5f, dispY + dispH + 1.5f);
        c.drawRoundRect(rf, 3.5f, 3.5f, p);

        dstR.set(dispX, dispY, dispX + dispW, dispY + dispH);
        if (lcdBitmap != null) {
            c.save();
            Path clip = new Path();
            clip.addRoundRect(dstR, 2.5f, 2.5f, Path.Direction.CW);
            c.clipPath(clip);
            c.drawBitmap(lcdBitmap, srcR, dstR, lcdPaint);
            c.restore();
        } else {
            p.setColor(0xFF929D97);
            c.drawRoundRect(dstR, 2.5f, 2.5f, p);
        }

        // 7. GAME BOY COLOR Logo centered below display
        float logoY = dispY + dispH + 28f;
        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(sansBoldItalic);
        p.setTextSize(19.5f);
        String gbStr = "GAME BOY";
        float gbW = p.measureText(gbStr);

        p.setTypeface(playfulBold);
        String[] cLetters = {"C", "O", "L", "O", "R"};
        float[] cSizes = {21.5f, 19.5f, 21.5f, 19.5f, 21.5f};
        float colorW = 0f;
        for (int i = 0; i < cLetters.length; i++) {
            p.setTextSize(cSizes[i]);
            colorW += p.measureText(cLetters[i]) - 0.8f;
        }
        float totalLogoW = gbW + 6f + colorW;
        float lx = bx + (bw - totalLogoW) * 0.5f;

        p.setTypeface(sansBoldItalic);
        p.setTextSize(19.5f);
        p.setColor(LABEL_MUTED);
        c.drawText(gbStr, lx, logoY, p);

        lx += gbW + 6f;
        p.setTypeface(playfulBold);
        for (int i = 0; i < cLetters.length; i++) {
            p.setTextSize(cSizes[i]);
            p.setColor(COLOR_LETTERS[i]);
            float cw = p.measureText(cLetters[i]);
            if (i == 2) { // Tilted green L (-10 deg)
                c.save();
                c.rotate(-10f, lx + cw * 0.5f, logoY - 7f);
                c.drawText(cLetters[i], lx, logoY, p);
                c.restore();
            } else {
                c.drawText(cLetters[i], lx, logoY, p);
            }
            lx += cw - 0.8f;
        }

        // 8. Embossed Nintendo Oval Badge below bezel
        float ninW = 86f, ninH = 22f;
        float ninX = (DEV_W - ninW) * 0.5f;
        float ninY = by + bh + 28f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(NIN_LIGHT);
        rf.set(ninX, ninY - 1.5f, ninX + ninW, ninY + ninH - 1.5f);
        c.drawRoundRect(rf, 11f, 11f, p);
        p.setColor(NIN_DARK);
        rf.set(ninX, ninY, ninX + ninW, ninY + ninH);
        c.drawRoundRect(rf, 11f, 11f, p);

        p.setStyle(Paint.Style.FILL);
        p.setTypeface(sansBold);
        p.setTextSize(13.5f);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(NIN_LIGHT);
        c.drawText("Nintendo", DEV_W * 0.5f, ninY + 14.5f, p);
        p.setColor(NIN_DARK);
        c.drawText("Nintendo", DEV_W * 0.5f, ninY + 15.8f, p);

        // 9. Controls: D-pad (left) & B / A buttons (right)
        float ctrlY = ninY + ninH + 18f;
        drawDpad(c, 32f, ctrlY, 88f);
        drawAB(c, DEV_W - 146f, ctrlY);

        // 10. SELECT / START rubber pills
        float ssY = ctrlY + 126f;
        drawStartSelect(c, DEV_W * 0.5f - 34f, ssY, "SELECT", false);
        drawStartSelect(c, DEV_W * 0.5f + 34f, ssY, "START", pressedStart);

        // 11. Skewed 8x8 Speaker Grille (bottom right)
        drawSpeaker(c, DEV_W - 92f, DEV_H - 76f);

        c.restore();
    }

    private void drawDpad(Canvas c, float x, float y, float size) {
        float arm = size / 3f;
        // Black 4px outer silhouette
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.BLACK);
        rf.set(x + arm - 3.5f, y - 3.5f, x + 2 * arm + 3.5f, y + size + 3.5f);
        c.drawRoundRect(rf, 7f, 7f, p);
        rf.set(x - 3.5f, y + arm - 3.5f, x + size + 3.5f, y + 2 * arm + 3.5f);
        c.drawRoundRect(rf, 7f, 7f, p);

        // Main gray cross fill
        p.setColor(DPAD_FACE);
        rf.set(x + arm, y, x + 2 * arm, y + size);
        c.drawRoundRect(rf, 4f, 4f, p);
        rf.set(x, y + arm, x + size, y + 2 * arm);
        c.drawRoundRect(rf, 4f, 4f, p);

        // Pressed direction arm highlight
        if (pressedDir >= 0) {
            p.setColor(DPAD_PRESSED);
            if (pressedDir == 1) rf.set(x + arm, y, x + 2 * arm, y + arm);
            else if (pressedDir == 0) rf.set(x + arm, y + 2 * arm, x + 2 * arm, y + size);
            else if (pressedDir == 2) rf.set(x, y + arm, x + arm, y + 2 * arm);
            else rf.set(x + 2 * arm, y + arm, x + size, y + 2 * arm);
            c.drawRoundRect(rf, 3.5f, 3.5f, p);
        }

        // Inset highlight along lower edge of arms
        p.setColor(0x88CCCCCC);
        c.drawRect(x + 2, y + 2 * arm - 2, x + arm, y + 2 * arm, p);
        c.drawRect(x + 2 * arm, y + 2 * arm - 2, x + size - 2, y + 2 * arm, p);
        c.drawRect(x + arm + 2, y + size - 2, x + 2 * arm - 2, y + size, p);

        // Directional carets
        p.setColor(DPAD_CARET);
        drawCaret(c, x + size * 0.5f, y + arm * 0.48f, 0);
        drawCaret(c, x + size * 0.5f, y + size - arm * 0.48f, 180);
        drawCaret(c, x + arm * 0.48f, y + size * 0.5f, -90);
        drawCaret(c, x + size - arm * 0.48f, y + size * 0.5f, 90);

        // Central concave dish
        float cx = x + size * 0.5f, cy = y + size * 0.5f, cr = arm * 0.36f;
        p.setShader(new LinearGradient(cx, cy - cr, cx, cy + cr, 0xFF6D7075, 0xFF23272F, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, cr, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f);
        p.setColor(0xFF6E737A);
        c.drawCircle(cx, cy, cr, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawCaret(Canvas c, float cx, float cy, float rotDeg) {
        c.save();
        c.rotate(rotDeg, cx, cy);
        tri.reset();
        tri.moveTo(cx, cy - 6.5f);
        tri.lineTo(cx - 7f, cy + 5f);
        tri.lineTo(cx + 7f, cy + 5f);
        tri.close();
        c.drawPath(tri, p);
        c.restore();
    }

    private void drawAB(Canvas c, float x, float y) {
        drawRoundButton(c, x + 24f, y + 54f, 20f, "B", pressedB);
        drawRoundButton(c, x + 88f, y + 32f, 20f, "A", pressedA);
    }

    private void drawRoundButton(Canvas c, float cx, float cy, float r, String label, boolean pressed) {
        // Drop shadow
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb(pressed ? 90 : 185, 0, 0, 0));
        c.drawCircle(cx - 1.2f, cy + (pressed ? 1.2f : 2.8f), r + 0.6f, p);

        // Rim highlight at bottom edge
        if (!pressed) {
            p.setColor(0xFF888888);
            c.drawCircle(cx, cy + 1.2f, r, p);
        }

        // Main cap
        p.setColor(pressed ? AB_PRESSED : AB_FACE);
        c.drawCircle(cx, cy + (pressed ? 1f : 0f), r - 0.5f, p);

        // Engraved letter
        p.setTypeface(sansBold);
        p.setTextSize(19f);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0x99888894);
        c.drawText(label, cx, cy + (pressed ? 7.5f : 6.2f), p);
        p.setColor(pressed ? 0xFF141820 : 0xFF232834);
        c.drawText(label, cx, cy + (pressed ? 8.3f : 7.0f), p);
    }

    private void drawStartSelect(Canvas c, float cx, float y, String label, boolean pressed) {
        float pw = 30f, ph = 10f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF8482E9);
        rf.set(cx - pw * 0.5f, y - 1.8f, cx + pw * 0.5f, y + ph - 1.8f);
        c.drawRoundRect(rf, 5f, 5f, p);

        p.setColor(PILL_TOP);
        rf.set(cx - pw * 0.5f - 1.5f, y - 1.5f, cx + pw * 0.5f + 1.5f, y + ph + 1.5f);
        c.drawRoundRect(rf, 6f, 6f, p);

        p.setShader(new LinearGradient(cx, y, cx, y + ph,
                pressed ? 0xFF070612 : PILL_TOP, pressed ? 0xFF42434C : PILL_BOT, Shader.TileMode.CLAMP));
        rf.set(cx - pw * 0.5f, y + (pressed ? 0.8f : 0f), cx + pw * 0.5f, y + ph);
        c.drawRoundRect(rf, 5f, 5f, p);
        p.setShader(null);

        p.setTypeface(sansBold);
        p.setTextSize(11.5f);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(NIN_DARK);
        c.drawText(label, cx, y + ph + 15.2f, p);
        p.setColor(NIN_LIGHT);
        c.drawText(label, cx, y + ph + 16.2f, p);
    }

    private void drawSpeaker(Canvas c, float x, float y) {
        c.save();
        c.translate(x, y);
        c.skew(0f, -0.176f); // skewY(-10deg)
        float step = 9.1f;
        float r = 3.2f;
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if ((row == 0 || row == 7) && (col == 0 || col == 7)) continue;
                float cx = col * step + r;
                float cy = row * step + r;
                boolean open = ((row + col) % 2 == 1);
                if (open) {
                    p.setShader(null);
                    p.setColor(SPK_OPEN);
                } else {
                    p.setShader(new LinearGradient(cx, cy - r, cx, cy + r,
                            SPK_TOP, SPK_BOT, Shader.TileMode.CLAMP));
                }
                c.drawCircle(cx, cy, r, p);
            }
        }
        p.setShader(null);
        c.restore();
    }

    private static int lerpColor(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }
}
