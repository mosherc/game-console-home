package com.oso.gameconsolehome.themes.blades;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/**
 * Shapes from the original dashboard (its BladeSkin and dashmain scenes), placed over an open blade:
 * the content panel (content_panel / Main_Panel), a sheet of glass over the body whose outline wraps
 * round the ends of the header and footer, clear in the middle and greyer toward the bands; and the
 * header's and footer's glass sheens (white_shine_panel / glass_top, glass_bottom), which stop short of
 * every band end in a hard, slanted edge, leaving the ends darker (placed from console captures). The
 * panel is fitted per blade so its notches meet our header and footer artwork.
 */
final class BladePanel {
    /** Main_Panel's outline in its own units (1027 x 617.6): per point, the point and two controls. */
    private static final float[][] OUTLINE = {
            {108.0f, 40.1f, 108.0f, 40.1f, 111.1f, 1.1f},
            {69.2f, 1.1f, 10.2f, 1.1f, 0.0f, 0.4f},
            {0.0f, 0.4f, 0.0f, 0.4f, 0.0f, 616.9f},
            {0.0f, 616.9f, 0.0f, 616.9f, 19.0f, 617.4f},
            {80.2f, 616.7f, 111.0f, 616.3f, 109.5f, 585.7f},
            {109.7f, 585.3f, 116.6f, 566.1f, 131.8f, 552.4f},
            {152.8f, 552.4f, 173.9f, 552.4f, 868.3f, 552.4f},
            {887.4f, 552.4f, 906.4f, 552.4f, 924.3f, 571.4f},
            {927.3f, 586.1f, 929.4f, 596.3f, 929.0f, 617.2f},
            {960.6f, 617.2f, 994.4f, 617.2f, 1027.0f, 617.6f},
            {1027.0f, 617.6f, 1027.0f, 617.6f, 1026.7f, 0.2f},
            {1026.7f, 0.2f, 1026.7f, 0.2f, 1003.4f, 0.0f},
            {966.4f, 0.0f, 932.1f, 0.0f, 928.9f, 28.2f},
            {928.9f, 42.4f, 928.9f, 57.2f, 916.3f, 84.9f},
            {884.2f, 85.3f, 861.9f, 85.5f, 170.9f, 85.3f},
            {153.8f, 85.3f, 134.0f, 85.3f, 112.7f, 75.5f},
    };
    private static final float W = 1027, H = 617.6f;
    /** Where the header's notch begins and ends across, and the bands' inner edges, in panel units. */
    private static final float NOTCH_L = 112.7f, NOTCH_R = 928.9f, TOP = 85.3f, BOTTOM = 552.4f;
    /**
     * How far in from each end of a band its glass sheen stops (px, measured on a console capture), at
     * the band's outer edge (the screen's) and its inner edge (the body's): {left outer, left inner,
     * right outer, right inner}. Every end of both bands stays darker, behind a hard, slightly slanted
     * edge that is further in toward the body.
     */
    private static final float[] HEADER_INSET = {12, 24, 18, 36};
    private static final float[] FOOTER_INSET = {14, 24, 16, 30};
    /** The radius where the glass turns round a band's inner corners, as the band's own corners do. */
    private static final float CORNER = 28;
    private final Path outline = new Path(), placed = new Path(), glass = new Path();
    private final Matrix matrix = new Matrix(), unit = new Matrix(), local = new Matrix();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Shader panelFill;
    private int state = -1;
    private float topL, topR, topT, topB, botL, botR, botT, botB;

    BladePanel() {
        trace(outline, OUTLINE, 1, 0, 1, 0);
        // the skin's radial fill: 0x0f969696 to 0x50b4b4b4 between 0.486 and 0.855 of its radius, the
        // ellipse scaled (0.3, 1.2) and nudged up 2%: nearly clear across the middle, greyer near the bands
        panelFill = new RadialGradient(0, 0, 1,
                new int[] {0x0F969696, 0x0F969696, 0x50B4B4B4, 0x50B4B4B4},
                new float[] {0, 0.486f, 0.855f, 1}, Shader.TileMode.CLAMP);
        unit.setScale(W * 0.5f / 0.3f, H * 0.5f / 1.2f);
        unit.postTranslate(W / 2, H * 0.48f);
        fill.setShader(panelFill);
    }

    /** Appends an outline to a path, its x and y mapped by scale then offset. */
    private static void trace(Path path, float[][] pts, float sx, float ox, float sy, float oy) {
        path.moveTo(ox + pts[0][0] * sx, oy + pts[0][1] * sy);
        for (int i = 0; i < pts.length; i++) {
            float[] p = pts[i], next = pts[(i + 1) % pts.length];
            path.cubicTo(ox + p[2] * sx, oy + p[3] * sy, ox + p[4] * sx, oy + p[5] * sy,
                    ox + next[0] * sx, oy + next[1] * sy);
        }
        path.close();
    }

    /**
     * Fits everything to one blade (an index into {@link BladeArt#ORDER}): across, the header's notch to
     * that blade's header; down, the bands' inner edges to its header's and footer's. False if the
     * artwork is missing.
     */
    boolean place(BladeArt art, int s) {
        String name = BladeArt.ORDER[s];
        BladeArt.Layer top = art.layer(name + "/top"), bottom = art.layer(name + "/bottom");
        if (top == null || bottom == null) return false;
        if (s == state) return true;
        float l = top.x, r = top.x + top.bitmap.getWidth();
        float t = top.y + top.bitmap.getHeight(), b = bottom.y;
        topL = l;
        topR = r;
        topT = top.y;
        topB = t;
        botL = bottom.x;
        botR = bottom.x + bottom.bitmap.getWidth();
        botT = b;
        botB = b + bottom.bitmap.getHeight();
        float sx = (r - l) / (NOTCH_R - NOTCH_L), sy = (b - t) / (BOTTOM - TOP);
        matrix.setScale(sx, sy);
        matrix.postTranslate(l - NOTCH_L * sx, t - TOP * sy);
        outline.transform(matrix, placed);
        local.set(unit);
        local.postConcat(matrix);
        panelFill.setLocalMatrix(local);
        state = s;
        return true;
    }

    void drawPanel(Canvas canvas, int alpha) {
        if (state < 0 || alpha <= 0) return;
        fill.setAlpha(alpha);
        canvas.drawPath(placed, fill);
    }

    /**
     * The header's (or footer's) glass sheen for the placed blade, in screen artwork space: the band's
     * span less its ends, the cut slanted as on the console (glass_top / glass_bottom).
     */
    Path glass(boolean header) {
        glass.reset();
        if (state < 0) return glass;
        float[] in = header ? HEADER_INSET : FOOTER_INSET;
        float l = header ? topL : botL, r = header ? topR : botR;
        // outer edge (the screen's) first, then the inner edge (toward the body), where the glass turns
        // round the band's rounded corners
        float outer = header ? topT - 10 : botB + 10, inner = header ? topB : botT;
        float turn = header ? -CORNER : CORNER;
        float li = l + in[1], ri = r - in[3];
        glass.moveTo(l + in[0], outer);
        glass.lineTo(r - in[2], outer);
        glass.lineTo(ri, inner + turn);
        glass.quadTo(ri, inner, ri - CORNER, inner);
        glass.lineTo(li + CORNER, inner);
        glass.quadTo(li, inner, li, inner + turn);
        glass.close();
        return glass;
    }
}
