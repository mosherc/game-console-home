package com.oso.xmbhome.blades;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/**
 * The open blade's content panel, from the original dashboard's skin (BladeSkin's "content_panel",
 * Main_Panel): a sheet of glass over the body whose outline wraps round the ends of the header and
 * footer in S-curves, clear in the middle and greyer toward the bands, with a fine light edge. It is
 * placed per blade so its notches meet our header and footer artwork exactly.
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

    private final Path outline = new Path(), placed = new Path();
    private final Matrix matrix = new Matrix(), unit = new Matrix(), local = new Matrix();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Shader glass;

    BladePanel() {
        float[] first = OUTLINE[0];
        outline.moveTo(first[0], first[1]);
        for (int i = 0; i < OUTLINE.length; i++) {
            float[] p = OUTLINE[i], next = OUTLINE[(i + 1) % OUTLINE.length];
            outline.cubicTo(p[2], p[3], p[4], p[5], next[0], next[1]);
        }
        outline.close();
        // the skin's radial fill: 0x0f969696 to 0x50b4b4b4 between 0.486 and 0.855 of its radius, the
        // ellipse scaled (0.3, 1.2) and nudged up 2%: nearly clear across the middle, greyer near the bands
        glass = new RadialGradient(0, 0, 1,
                new int[] {0x0F969696, 0x0F969696, 0x50B4B4B4, 0x50B4B4B4},
                new float[] {0, 0.486f, 0.855f, 1}, Shader.TileMode.CLAMP);
        unit.setScale(W * 0.5f / 0.3f, H * 0.5f / 1.2f);
        unit.postTranslate(W / 2, H * 0.48f);
        glass.setLocalMatrix(unit);
        fill.setShader(glass);
        edge.setStyle(Paint.Style.STROKE);
        edge.setColor(0x50FFFFFF);
    }

    /**
     * Draws the panel for an open blade, its notches fitted to that blade's header and footer: across,
     * to the header's span; down, between the header's lower edge and the footer's upper edge.
     */
    void draw(Canvas canvas, BladeArt art, String state, int alpha) {
        BladeArt.Layer top = art.layer(state + "/top"), bottom = art.layer(state + "/bottom");
        if (top == null || bottom == null || alpha <= 0) return;
        float l = top.x, r = top.x + top.bitmap.getWidth();
        float t = top.y + top.bitmap.getHeight(), b = bottom.y;
        float sx = (r - l) / (NOTCH_R - NOTCH_L), sy = (b - t) / (BOTTOM - TOP);
        matrix.setScale(sx, sy);
        matrix.postTranslate(l - NOTCH_L * sx, t - TOP * sy);
        outline.transform(matrix, placed);
        local.set(unit);
        local.postConcat(matrix);
        glass.setLocalMatrix(local);
        fill.setAlpha(alpha);
        canvas.drawPath(placed, fill);
        edge.setStrokeWidth(1.7f);
        edge.setAlpha(alpha * 0x50 / 255);
        canvas.drawPath(placed, edge);
    }
}
