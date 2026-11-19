package com.oso.gameconsolehome.themes.ps1;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import java.io.IOException;
import java.io.InputStream;

/**
 * The PlayStation's (SCEA) power-on, drawn in the 1280 x 720 layout. Timed frame by frame from a recording of
 * the US BIOS, with the text's fade from a real console (the emulator shows it at once):
 *
 * <ul>
 *   <li>Black, then the screen fades to grey 180 (0.716 to 1.756 s), and the gradient diamond appears.</li>
 *   <li>Two triangles fade in over it (to 2.032 s) and shrink, linearly, into the S (2.040 to 2.730 s).</li>
 *   <li>SONY, COMPUTER ENTERTAINMENT and TM fade in over 0.28 s from 2.75 s.</li>
 *   <li>At 8.0 s the logo goes at once and the grey fades to black by 8.2 s.</li>
 *   <li>The PlayStation logo fades in (8.267 to 8.733 s); the licence lines appear at 8.783 s, and the
 *   PlayStation word fades in with them, full by 9.267 s. Held until 15.2 s, as with a game in the tray.</li>
 * </ul>
 */
final class Boot {
    /** When the boot is over (the game takes the screen). */
    static final float LENGTH = 15.2f;
    private static final float GREY_IN = 0.716f, GREY_FULL = 1.756f, TRI_IN = 1.778f, TRI_FULL = 2.032f,
            MOVE = 2.040f, MOVE_END = 2.730f, TEXT = 2.75f, TEXT_FADE = 0.28f, LOGO_OUT = 8.0f, GREY_OUT = 8.2f,
            PS_IN = 8.267f, PS_FULL = 8.733f, LICENCE = 8.783f, WORD_FULL = 9.267f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path left = new Path(), right = new Path(), triangle = new Path(), words = new Path();
    private final Shader leftShade, rightShade;
    /** The triangles' shading across one unit, stretched each frame from tip to edge. */
    private final Shader triangleShade = new LinearGradient(0, 0, 1, 0, BootShapes.TRIANGLE_RAMP, null, Shader.TileMode.CLAMP);
    private final Matrix shadeAt = new Matrix();
    private final float midX, midY;
    private final float[] tri = new float[5];
    private final Bitmap logo, word, licence;
    private final RectF at = new RectF();

    Boot(AssetManager assets) {
        float[] d = BootShapes.DIAMOND;   // top, right, bottom, left
        midX = (d[0] + d[4]) / 2;
        midY = (d[3] + d[7]) / 2;
        // the halves meet on the line from the top corner to the bottom one
        left.moveTo(d[0], d[1]);
        left.lineTo(d[4], d[5]);
        left.lineTo(d[6], d[7]);
        left.close();
        right.moveTo(d[0], d[1]);
        right.lineTo(d[2], d[3]);
        right.lineTo(d[4], d[5]);
        right.close();
        leftShade = new LinearGradient(d[6], 0, midX, 0, BootShapes.DIAMOND_RAMP, null, Shader.TileMode.CLAMP);
        rightShade = new LinearGradient(d[2], 0, midX, 0, BootShapes.DIAMOND_RAMP, null, Shader.TileMode.CLAMP);
        words.setFillType(Path.FillType.EVEN_ODD);
        for (float[][] shape : new float[][][] {BootShapes.SONY, BootShapes.TM, BootShapes.COMPUTER, BootShapes.ENTERTAINMENT}) {
            for (float[] outline : shape) {
                words.moveTo(outline[0], outline[1]);
                for (int i = 2; i < outline.length; i += 2) words.lineTo(outline[i], outline[i + 1]);
                words.close();
            }
        }
        text.setColor(BootShapes.NAVY);
        logo = bitmap(assets, "ps1/boot_ps_logo.png");
        word = bitmap(assets, "ps1/boot_ps_word.png");
        licence = bitmap(assets, "ps1/boot_ps_licence.png");
    }

    private static Bitmap bitmap(AssetManager assets, String path) {
        try (InputStream in = assets.open(path)) {
            return BitmapFactory.decodeStream(in);
        } catch (IOException e) {
            throw new IllegalStateException("missing " + path, e);
        }
    }

    /** The boot at t seconds from power on. */
    void draw(Canvas c, float t) {
        c.drawColor(Color.BLACK);
        if (t < LOGO_OUT) {
            float grey = 180 * ramp(t, GREY_IN, GREY_FULL);
            if (grey <= 0) return;
            int g = Math.round(grey);
            c.drawColor(Color.rgb(g, g, g));
            if (t >= GREY_FULL) sce(c, t);
        } else if (t < GREY_OUT) {
            int g = Math.round(180 * (1 - ramp(t, LOGO_OUT, GREY_OUT)));
            c.drawColor(Color.rgb(g, g, g));
        } else {
            layer(c, logo, BootShapes.PS_LOGO, ramp(t, PS_IN, PS_FULL));
            if (t >= LICENCE) {
                layer(c, licence, BootShapes.PS_LICENCE, 1);
                layer(c, word, BootShapes.PS_WORD, ramp(t, LICENCE, WORD_FULL));
            }
        }
    }

    /** The Sony Computer Entertainment screen: the diamond, the S forming in it, then the words. */
    private void sce(Canvas c, float t) {
        fill.setAlpha(255);
        fill.setShader(leftShade);
        c.drawPath(left, fill);
        fill.setShader(rightShade);
        c.drawPath(right, fill);
        float a = ramp(t, TRI_IN, TRI_FULL);
        if (a > 0) {
            float u = ramp(t, MOVE, MOVE_END);
            fill.setAlpha(Math.round(255 * a));
            for (int i = 0; i < 5; i++) tri[i] = BootShapes.TRIANGLE_FROM[i] + (BootShapes.TRIANGLE_TO[i] - BootShapes.TRIANGLE_FROM[i]) * u;
            drawTriangle(c);
            // the lower-right one starts as the upper one's mirror through the diamond's centre
            for (int i = 0; i < 5; i++) {
                float from = (i == 0 || i == 2 ? 2 * midX : 2 * midY) - BootShapes.TRIANGLE_FROM[i];
                tri[i] = from + (BootShapes.TRIANGLE2_TO[i] - from) * u;
            }
            drawTriangle(c);
            fill.setShader(null);
        }
        float w = ramp(t, TEXT, TEXT + TEXT_FADE);
        if (w > 0) {
            text.setAlpha(Math.round(255 * w));
            c.drawPath(words, text);
        }
    }

    /** The triangle in tri (tip x, tip y, edge x, and the edge's two ends), shaded from its tip to its edge. */
    private void drawTriangle(Canvas c) {
        triangle.rewind();
        triangle.moveTo(tri[0], tri[1]);
        triangle.lineTo(tri[2], tri[3]);
        triangle.lineTo(tri[2], tri[4]);
        triangle.close();
        shadeAt.setScale(tri[2] - tri[0], 1);
        shadeAt.postTranslate(tri[0], 0);
        triangleShade.setLocalMatrix(shadeAt);
        fill.setShader(triangleShade);
        c.drawPath(triangle, fill);
    }

    private void layer(Canvas c, Bitmap b, float[] box, float alpha) {
        if (alpha <= 0) return;
        at.set(box[0], box[1], box[2], box[3]);
        image.setAlpha(Math.round(255 * alpha));
        c.drawBitmap(b, null, at, image);
    }

    private static float ramp(float t, float from, float to) {
        return Math.max(0, Math.min(1, (t - from) / (to - from)));
    }
}
