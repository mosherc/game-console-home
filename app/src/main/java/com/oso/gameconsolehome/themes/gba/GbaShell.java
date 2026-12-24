package com.oso.gameconsolehome.themes.gba;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Picture;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import com.oso.gameconsolehome.core.Colours;

import java.util.Objects;

/**
 * Indigo Game Boy Advance hardware shell framing the native 240 x 160 (3:2) GBA LCD screen,
 * with live interactive D-pad, A/B, Start/Select, L/R shoulder bumpers, green POWER LED, and
 * GAME BOY ADVANCE bezel branding.
 */
final class GbaShell {
    static final int LCD_W = 240;
    static final int LCD_H = 160;

    // Logical shell coordinate space (landscape handheld!)
    private static final float SHELL_W = 680f;
    private static final float SHELL_H = 382f;

    // Bezel & LCD screen placement centered cleanly in the landscape GBA body
    private static final float BEZEL_L = 152f;
    private static final float BEZEL_T = 46f;
    private static final float BEZEL_R = 528f;
    private static final float BEZEL_B = 336f;

    // 240 x 160 (exact 3:2) screen inside bezel
    private static final float LCD_L = 186f;
    private static final float LCD_T = 76f;
    private static final float LCD_R = 494f; // width = 308 -> height = 205.3
    private static final float LCD_B = 281.33f;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpPaint = new Paint();
    private final Rect srcR = new Rect();
    private final RectF dstR = new RectF();
    private final RectF tmpR = new RectF();

    private final Picture console = new Picture();
    private boolean recorded;
    private int recordedState;

    private final Typeface boldItalic = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC);
    private final Typeface boldSans = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);

    // Live interactive button press feedback
    int pressedDir = -1;
    boolean pressedA;
    boolean pressedB;
    boolean pressedStart;

    GbaShell() {
        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bmpPaint.setDither(false);
    }

    void draw(Canvas canvas, int viewW, int viewH, Bitmap lcdBitmap, float nightBlend) {
        // the console only changes with a button or the light, so it's recorded and played back
        int state = Objects.hash(viewW, viewH, nightBlend, pressedDir, pressedA, pressedB, pressedStart);
        if (!recorded || state != recordedState) {
            drawConsole(console.beginRecording(viewW, viewH), viewW, viewH, nightBlend);
            console.endRecording();
            recorded = true;
            recordedState = state;
        }
        canvas.drawPicture(console);
        srcR.set(0, 0, lcdBitmap.getWidth(), lcdBitmap.getHeight());
        getLcdRect(viewW, viewH, dstR);
        canvas.drawBitmap(lcdBitmap, srcR, dstR, bmpPaint);
    }

    private void drawConsole(Canvas canvas, int viewW, int viewH, float nightBlend) {
        // Subtle ambient backdrop matching time of day
        int bgTop = Colours.blend(Color.rgb(122, 128, 146), Color.rgb(18, 20, 32), nightBlend);
        int bgBot = Colours.blend(Color.rgb(92, 98, 118), Color.rgb(10, 12, 22), nightBlend);
        p.reset();
        p.setShader(new LinearGradient(0, 0, 0, viewH, bgTop, bgBot, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, viewW, viewH, p);
        p.setShader(null);

        float scale = Math.min((viewW * 0.94f) / SHELL_W, (viewH * 0.92f) / SHELL_H);
        float ox = (viewW - SHELL_W * scale) * 0.5f;
        float oy = (viewH - SHELL_H * scale) * 0.5f;

        canvas.save();
        canvas.translate(ox, oy);
        canvas.scale(scale, scale);

        drawShoulders(canvas);
        drawBody(canvas);
        drawBezel(canvas);
        drawAperture(canvas);
        drawDpad(canvas);
        drawStartSelect(canvas);
        drawABButtons(canvas);
        drawSpeakerGrille(canvas);

        canvas.restore();
    }

    void getLcdRect(int viewW, int viewH, RectF out) {
        float scale = Math.min((viewW * 0.94f) / SHELL_W, (viewH * 0.92f) / SHELL_H);
        float ox = (viewW - SHELL_W * scale) * 0.5f;
        float oy = (viewH - SHELL_H * scale) * 0.5f;
        out.set(ox + LCD_L * scale, oy + LCD_T * scale, ox + LCD_R * scale, oy + LCD_B * scale);
    }

    private void drawShoulders(Canvas c) {
        // L & R translucent pale-grey shoulder bumpers
        p.reset();
        p.setAntiAlias(true);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFC2C6D2);
        tmpR.set(42f, 20f, 168f, 68f);
        c.drawRoundRect(tmpR, 28f, 22f, p);
        tmpR.set(SHELL_W - 168f, 20f, SHELL_W - 42f, 68f);
        c.drawRoundRect(tmpR, 28f, 22f, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(0xFF7D8294);
        tmpR.set(42f, 20f, 168f, 68f);
        c.drawRoundRect(tmpR, 28f, 22f, p);
        tmpR.set(SHELL_W - 168f, 20f, SHELL_W - 42f, 68f);
        c.drawRoundRect(tmpR, 28f, 22f, p);
    }

    private void drawBody(Canvas c) {
        // Drop shadow
        p.reset();
        p.setAntiAlias(true);
        p.setColor(0x55000000);
        tmpR.set(16f, 38f, SHELL_W - 8f, SHELL_H + 6f);
        c.drawRoundRect(tmpR, 92f, 92f, p);

        // Main Indigo GBA shell (reset alpha to 255 before shader!)
        p.setAlpha(255);
        p.setShader(new LinearGradient(0, 30f, 0, SHELL_H,
                0xFF5A52AE, 0xFF3E3786, Shader.TileMode.CLAMP));
        tmpR.set(10f, 30f, SHELL_W - 10f, SHELL_H - 4f);
        c.drawRoundRect(tmpR, 92f, 92f, p);
        p.setShader(null);

        // Soft glossy edge highlight
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(0x55A7A2E8);
        tmpR.set(14f, 34f, SHELL_W - 14f, SHELL_H - 8f);
        c.drawRoundRect(tmpR, 88f, 88f, p);

        // Pale-grey side grip inlays (classic GBA detail)
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFB5BAC8);
        tmpR.set(10f, 118f, 26f, 266f);
        c.drawRoundRect(tmpR, 8f, 8f, p);
        tmpR.set(SHELL_W - 26f, 118f, SHELL_W - 10f, 266f);
        c.drawRoundRect(tmpR, 8f, 8f, p);
    }

    private void drawBezel(Canvas c) {
        p.reset();
        p.setAntiAlias(true);
        p.setColor(0xFF23252C);
        tmpR.set(BEZEL_L, BEZEL_T, BEZEL_R, BEZEL_B);
        c.drawRoundRect(tmpR, 24f, 24f, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f);
        p.setColor(0xFF14151A);
        c.drawRoundRect(tmpR, 24f, 24f, p);

        // Green POWER LED on top-right of bezel
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x4436FF62);
        c.drawCircle(BEZEL_R + 28f, 94f, 10f, p);
        p.setColor(0xFF32E65A);
        c.drawCircle(BEZEL_R + 28f, 94f, 5f, p);

        p.setColor(0xFFB8BCE0);
        p.setTypeface(boldSans);
        p.setTextSize(9.5f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText("POWER", BEZEL_R + 28f, 112f, p);

        // GAME BOY ADVANCE wordmark below LCD inside bezel
        p.setColor(0xFF9EA3B5);
        p.setTypeface(boldItalic);
        p.setTextSize(17.5f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText("GAME BOY ADVANCE", (BEZEL_L + BEZEL_R) * 0.5f, BEZEL_B - 18f, p);
    }

    /** The recessed border round the screen. */
    private void drawAperture(Canvas c) {
        p.reset();
        p.setColor(0xFF0A0C10);
        c.drawRect(LCD_L - 3f, LCD_T - 3f, LCD_R + 3f, LCD_B + 3f, p);
    }

    private void drawDpad(Canvas c) {
        float cx = 84f;
        float cy = 178f;
        float arm = 34f;
        float half = 12f;

        p.reset();
        p.setAntiAlias(true);
        // Recessed socket
        p.setColor(0xFF2B2660);
        c.drawCircle(cx, cy, 42f, p);

        // Cross arms (classic light grey GBA D-pad)
        p.setColor(0xFFC0C4D0);
        tmpR.set(cx - arm, cy - half, cx + arm, cy + half);
        c.drawRoundRect(tmpR, 4f, 4f, p);
        tmpR.set(cx - half, cy - arm, cx + half, cy + arm);
        c.drawRoundRect(tmpR, 4f, 4f, p);

        // Highlight active pressed arm
        if (pressedDir >= 0) {
            p.setColor(0xFF9EA4B8);
            if (pressedDir == SlateportMap.DIR_UP) {
                c.drawRect(cx - half + 2, cy - arm + 2, cx + half - 2, cy - half, p);
            } else if (pressedDir == SlateportMap.DIR_DOWN) {
                c.drawRect(cx - half + 2, cy + half, cx + half - 2, cy + arm - 2, p);
            } else if (pressedDir == SlateportMap.DIR_LEFT) {
                c.drawRect(cx - arm + 2, cy - half + 2, cx - half, cy + half - 2, p);
            } else if (pressedDir == SlateportMap.DIR_RIGHT) {
                c.drawRect(cx + half, cy - half + 2, cx + arm - 2, cy + half - 2, p);
            }
        }

        // Center thumb dimple
        p.setColor(0xFFA7ACC0);
        c.drawCircle(cx, cy, 8.5f, p);
    }

    private void drawStartSelect(Canvas c) {
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(boldSans);
        p.setTextSize(8.5f);
        p.setTextAlign(Paint.Align.LEFT);

        // START pill
        p.setColor(pressedStart ? 0xFF9EA4B8 : 0xFFC2C6D2);
        c.drawCircle(92f, 266f, 9f, p);
        p.setColor(0xFFB8BCE0);
        c.drawText("START", 106f, 270f, p);

        // SELECT pill
        p.setColor(0xFFC2C6D2);
        c.drawCircle(92f, 294f, 9f, p);
        p.setColor(0xFFB8BCE0);
        c.drawText("SELECT", 106f, 298f, p);
    }

    private void drawABButtons(Canvas c) {
        drawRoundButton(c, 574f, 198f, "B", pressedB);
        drawRoundButton(c, 622f, 174f, "A", pressedA);
    }

    private void drawRoundButton(Canvas c, float cx, float cy, String label, boolean pressed) {
        p.reset();
        p.setAntiAlias(true);
        p.setColor(0xFF2B2660);
        c.drawCircle(cx, cy + 2f, 21f, p);

        p.setColor(pressed ? 0xFF9EA4B8 : 0xFFC4C8D4);
        c.drawCircle(cx, cy + (pressed ? 1.5f : 0f), 19f, p);

        p.setColor(0xFF5C6074);
        p.setTypeface(boldSans);
        p.setTextSize(15f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(label, cx, cy + 5.5f + (pressed ? 1.5f : 0f), p);
    }

    private void drawSpeakerGrille(Canvas c) {
        p.reset();
        p.setAntiAlias(true);
        p.setColor(0xFF2B2660);
        for (int i = 0; i < 5; i++) {
            float sx = 568f + i * 9.5f;
            float sy = 256f + (i % 2) * 3f;
            tmpR.set(sx, sy, sx + 4.5f, sy + 28f);
            c.drawRoundRect(tmpR, 2f, 2f, p);
        }
    }
}
