package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * Quick Arcade's lettering as the game draws it: at its own resolution (512 x 240, each pixel 2.5 x 3 of the
 * layout), unsmoothed, white with a dark edge, then enlarged without smoothing. A page draws its text into
 * the layer between begin() and end(); positions and sizes are in the layout.
 */
final class PixelText {
    static final float SX = 2.5f, SY = 3f;
    private static final int LW = 512, LH = 240;

    private final Bitmap layer = Bitmap.createBitmap(LW, LH, Bitmap.Config.ARGB_8888);
    private final Canvas lc = new Canvas(layer);
    private final Paint fill = new Paint(), edge = new Paint(), blit = new Paint();
    private final Typeface face;

    PixelText(Typeface face) {
        this.face = face;
        for (Paint p : new Paint[] {fill, edge}) {
            p.setAntiAlias(false);
            p.setTypeface(face);
            p.setLetterSpacing(0.04f);
        }
        // the game's letters are heavy, with a dark edge that falls to the right and below (a shadow)
        fill.setStyle(Paint.Style.FILL_AND_STROKE);
        edge.setStyle(Paint.Style.FILL_AND_STROKE);
        edge.setStrokeJoin(Paint.Join.MITER);
        blit.setFilterBitmap(false);
    }

    void begin() { layer.eraseColor(Color.TRANSPARENT); }

    /**
     * Text with its baseline at (x, y) in the layout. size is the height in game pixels (a game pixel is 3
     * layout pixels tall); scaleX widens it; edge is the outline's colour (0 for none).
     */
    void text(String s, float x, float y, float size, float scaleX, int colour, int edgeColour, Paint.Align align) {
        float gx = x / SX, gy = y / SY, weight = size / 26;
        if (Color.alpha(edgeColour) > 0) {
            edge.setTextSize(size);
            edge.setTextScaleX(scaleX);
            edge.setTextAlign(align);
            edge.setColor(edgeColour);
            edge.setStrokeWidth(weight + 1.6f);
            lc.drawText(s, gx, gy, edge);
            edge.setStrokeWidth(weight + 1);
            lc.drawText(s, gx + 1, gy + 1, edge);
        }
        fill.setTextSize(size);
        fill.setTextScaleX(scaleX);
        fill.setTextAlign(align);
        fill.setStrokeWidth(weight);
        fill.setColor(colour);
        lc.drawText(s, gx, gy, fill);
    }

    /** The text's width in the layout. */
    float width(String s, float size, float scaleX) {
        fill.setTextSize(size);
        fill.setTextScaleX(scaleX);
        return fill.measureText(s) * SX;
    }

    void end(Canvas c) {
        c.save();
        c.scale(SX, SY);
        c.drawBitmap(layer, 0, 0, blit);
        c.restore();
    }
}
