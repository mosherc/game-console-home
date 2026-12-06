package com.oso.gameconsolehome.themes.ps5;

import android.content.res.AssetManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/**
 * The PS5's typeface, SST (Sony's own, in the weights its interface uses), and the text styles built on it.
 * Sizes are in the theme's 1920 x 1080 layout, as measured from the console's 1080p picture.
 */
final class Ps5Type {
    final Typeface light, roman, medium, bold;

    Ps5Type(AssetManager assets) {
        light = Typeface.createFromAsset(assets, "ps5/fonts/sst_light.ttf");
        roman = Typeface.createFromAsset(assets, "ps5/fonts/sst_roman.ttf");
        medium = Typeface.createFromAsset(assets, "ps5/fonts/sst_medium.ttf");
        bold = Typeface.createFromAsset(assets, "ps5/fonts/sst_bold.ttf");
    }

    /** A text style: face, size and colour (alpha is the paint's, scaled by the alpha a draw passes). */
    static Paint style(Typeface face, float size, int colour) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        // unhinted, as the console sets it: hinting rounds each letter's advance and shortens the line
        p.setHinting(Paint.HINTING_OFF);
        p.setTypeface(face);
        p.setTextSize(size);
        p.setColor(colour);
        return p;
    }

    /** The text cut to fit width, ending in an ellipsis if it had to be cut. */
    static String fit(String s, Paint style, float width) {
        if (style.measureText(s) <= width) return s;
        int n = style.breakText(s, true, width - style.measureText("\u2026"), null);
        return s.substring(0, Math.max(0, n)).trim() + "\u2026";
    }

    /** Text wrapped at spaces into at most maxLines lines of width, the last cut with an ellipsis if need be. */
    static List<String> wrap(String s, Paint style, float width, int maxLines) {
        List<String> out = new ArrayList<>();
        String rest = s.trim();
        while (!rest.isEmpty() && out.size() < maxLines) {
            if (out.size() == maxLines - 1 || style.measureText(rest) <= width) {
                out.add(fit(rest, style, width));
                break;
            }
            int n = style.breakText(rest, true, width, null);
            int cut = rest.lastIndexOf(' ', n);
            if (cut <= 0) cut = n;
            out.add(rest.substring(0, cut).trim());
            rest = rest.substring(cut).trim();
        }
        return out;
    }

    /** Lines a leading apart: the first line's baseline at y, or with bottomUp the last line's. */
    static void lines(Canvas c, List<String> lines, float x, float y, float leading, Paint style, float alpha, boolean bottomUp) {
        float first = bottomUp ? y - (lines.size() - 1) * leading : y;
        for (int i = 0; i < lines.size(); i++) text(c, lines.get(i), x, first + i * leading, style, alpha);
    }

    /** Draws text with the style at an opacity (0 to 1) on top of the style's own. */
    static void text(Canvas c, String s, float x, float baseline, Paint style, float alpha) {
        if (alpha <= 0) return;
        int a = style.getAlpha();
        style.setAlpha(Math.round(a * Math.min(1, alpha)));
        c.drawText(s, x, baseline, style);
        style.setAlpha(a);
    }
}
