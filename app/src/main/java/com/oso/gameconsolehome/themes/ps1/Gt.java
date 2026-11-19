package com.oso.gameconsolehome.themes.ps1;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Gran Turismo's look, shared by its screens: the lettering, the gold, the header and bottom bars, the
 * left column, round buttons, Line Up tiles and the pointer. All in the 1280 x 720 layout, measured on frames
 * of the game (whose 4:3 picture is stretched to 16:9, so its text is wide and its circles are ellipses).
 */
final class Gt {
    // ---------------------------------------------------------------- palette (sampled from the game)

    static final int RED = Color.rgb(178, 36, 12), GOLD = Color.rgb(166, 109, 2), GOLD_LIGHT = Color.rgb(143, 99, 21), GOLD_DARK = Color.rgb(105, 66, 0);
    static final int TEXT = Color.rgb(173, 173, 173), TEXT_DIM = Color.rgb(157, 157, 157), RULE = Color.rgb(174, 174, 174),
            RULE_LOW = Color.rgb(143, 143, 143), MONEY = Color.rgb(151, 166, 9), PRICE = Color.rgb(139, 0, 4),
            INK = Color.rgb(4, 0, 0), THUMB = Color.rgb(53, 53, 53), POINTER = Color.rgb(242, 255, 10);

    // ---------------------------------------------------------------- lettering

    /** A way GT1 sets text: face, size, how much wider than the face it's drawn, and extra weight. */
    static final class Style {
        final Typeface face;
        final float size, scaleX, weight;
        final int colour;

        Style(Typeface face, float size, float scaleX, float weight, int colour) {
            this.face = face;
            this.size = size;
            this.scaleX = scaleX;
            this.weight = weight;
            this.colour = colour;
        }

        Style colour(int c) { return new Style(face, size, scaleX, weight, c); }

        Style size(float s) { return new Style(face, s, scaleX, weight, colour); }
    }

    final Typeface bold, regular, boldItalic, condensed, arcade;
    /** Quick Arcade's lettering, drawn at the game's resolution. */
    final PixelText pixel;
    private final AssetManager assets;
    private final Map<String, Bitmap> images = new HashMap<>();
    /** The top bar's names, the round buttons' words, the dealer's name, figures, list entries, the money. */
    final Style header, button, dealer, figures, list, listSmall, money, chip, exit;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private final Path pointer = new Path(), house = new Path();
    /** The headings' silver: fine light and dark bands, repeating down the letters. */
    private final android.graphics.Shader banding = new android.graphics.LinearGradient(0, 0, 0, 6,
            new int[] {Color.rgb(214, 214, 214), Color.rgb(214, 214, 214), Color.rgb(150, 150, 150)}, new float[] {0, 0.55f, 1},
            android.graphics.Shader.TileMode.REPEAT);

    Gt(AssetManager assets) {
        bold = Typeface.createFromAsset(assets, "ps1/fonts/texgyreadventor-bold.otf");
        regular = Typeface.createFromAsset(assets, "ps1/fonts/texgyreadventor-regular.otf");
        boldItalic = Typeface.createFromAsset(assets, "ps1/fonts/texgyreadventor-bolditalic.otf");
        condensed = Typeface.create("sans-serif-condensed", Typeface.BOLD);
        arcade = Typeface.createFromAsset(assets, "ps1/fonts/SourceSansPro-Black.otf");
        pixel = new PixelText(arcade);
        this.assets = assets;
        header = new Style(bold, 32.5f, 1.32f, 2, TEXT);
        button = new Style(bold, 31.1f, 1.54f, 2.5f, TEXT);
        dealer = new Style(bold, 66.3f, 1.40f, 4, TEXT);
        figures = new Style(regular, 37.9f, 1.64f, 1.2f, Color.rgb(168, 168, 168));
        list = new Style(condensed, 35, 1.2f, 0.6f, INK);
        listSmall = new Style(condensed, 24, 1.2f, 0.4f, INK);
        money = new Style(regular, 24.4f, 1.55f, 1.2f, MONEY);
        chip = new Style(boldItalic, 24, 0.95f, 1, INK);
        exit = new Style(bold, 19, 1.3f, 1, GOLD);
        text.setStyle(Paint.Style.FILL_AND_STROKE);
        text.setStrokeJoin(Paint.Join.ROUND);
        line.setStyle(Paint.Style.STROKE);
        // the pointer: tip at the origin (the hotspot), traced from the game
        float[] p = {0, 0, 18, 42, 21, 24, 42, 39, 48, 36, 28, 18, 49, 14};
        pointer.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) pointer.lineTo(p[i], p[i + 1]);
        pointer.close();
    }

    /** A picture from the theme's assets (ps1/...), loaded once. */
    Bitmap image(String path) {
        Bitmap b = images.get(path);
        if (b == null) {
            try (InputStream in = assets.open(path)) {
                b = BitmapFactory.decodeStream(in);
            } catch (IOException e) {
                throw new IllegalStateException("missing " + path, e);
            }
            images.put(path, b);
        }
        return b;
    }

    /** Draws text with its baseline at y; align is Paint.Align. Returns its width. */
    float text(Canvas c, String s, float x, float y, Style st, Paint.Align align) {
        apply(st);
        text.setTextAlign(align);
        c.drawText(s, x, y, text);
        return text.measureText(s);
    }

    float width(String s, Style st) {
        apply(st);
        return text.measureText(s);
    }

    /** Shortens s with an ellipsis until it fits max wide in st. */
    String fit(String s, Style st, float max) {
        if (width(s, st) <= max) return s;
        String cut = s;
        while (cut.length() > 1 && width(cut + "…", st) > max) cut = cut.substring(0, cut.length() - 1);
        return cut.trim() + "…";
    }

    private void apply(Style st) {
        text.setTypeface(st.face);
        text.setTextSize(st.size);
        text.setTextScaleX(st.scaleX);
        text.setStrokeWidth(st.weight);
        text.setColor(st.colour);
    }

    // ---------------------------------------------------------------- the frame of Gran Turismo mode's screens

    /** The top bar: where you are on the left, what this screen is on the right, over a grey rule. */
    void header(Canvas c, String left, String right) {
        text(c, left, 120, 62, header, Paint.Align.LEFT);
        text(c, right, 1143, 62, header, Paint.Align.RIGHT);
        fill.setColor(RULE);
        c.drawRect(100, 74, 1153, 76, fill);
    }

    /** The Special Model screens' header: a grey bar with dark lettering over a red rule, and a red band below. */
    void specialHeader(Canvas c, String left, String right) {
        fill.setColor(Color.rgb(173, 173, 173));
        c.drawRect(68, 0, 1201, 74, fill);
        fill.setColor(Color.rgb(148, 0, 2));
        c.drawRect(68, 76, 1201, 95, fill);
        c.drawRect(68, 590, 1201, 601, fill);
        Style ink = header.colour(Color.rgb(20, 20, 20));
        text(c, left, 120, 71, ink, Paint.Align.LEFT);
        text(c, right, 1143, 71, ink, Paint.Align.RIGHT);
    }

    /** The left column: EXIT (its ring gold, or red at home and the license centre), then Map, Go Race, Home and Load/Save. */
    void sideColumn(Canvas c, int exitColour) {
        line.setColor(exitColour);
        line.setStrokeWidth(6.7f);
        r.set(103.35f, 112.35f, 192.65f, 185.65f);
        c.drawOval(r, line);
        text(c, "EXIT", 148, 157, exit.colour(exitColour), Paint.Align.CENTER);
        float[] tops = {224, 288, 350, 414};
        for (int i = 0; i < 4; i++) icon(c, i, 120, tops[i]);
    }

    private void icon(Canvas c, int which, float x, float y) {
        int gold = GOLD;
        r.set(x + 2, y + 2, x + 54, y + 45);
        line.setColor(gold);
        line.setStrokeWidth(4.5f);
        c.drawRoundRect(r, 4, 4, line);
        fill.setColor(gold);
        switch (which) {
            case 0:   // the map: three blocks of a four-block grid
                c.drawRect(x + 11, y + 10, x + 26, y + 22, fill);
                c.drawRect(x + 30, y + 10, x + 45, y + 22, fill);
                c.drawRect(x + 11, y + 26, x + 26, y + 38, fill);
                break;
            case 1:   // the chequered flag
                for (int row = 0; row < 4; row++)
                    for (int col = 0; col < 5; col++)
                        if ((row + col) % 2 == 0) c.drawRect(x + 9 + col * 7.6f, y + 8 + row * 7.8f, x + 9 + (col + 1) * 7.6f, y + 8 + (row + 1) * 7.8f, fill);
                break;
            case 2:   // home
                house.rewind();
                house.moveTo(x + 28, y + 7);
                house.lineTo(x + 47, y + 23);
                house.lineTo(x + 42, y + 23);
                house.lineTo(x + 42, y + 39);
                house.lineTo(x + 33, y + 39);
                house.lineTo(x + 33, y + 29);
                house.lineTo(x + 23, y + 29);
                house.lineTo(x + 23, y + 39);
                house.lineTo(x + 14, y + 39);
                house.lineTo(x + 14, y + 23);
                house.lineTo(x + 9, y + 23);
                house.close();
                c.drawPath(house, fill);
                break;
            default:  // the memory card: an outline with its label strip
                r.set(x + 11, y + 10, x + 45, y + 38);
                line.setStrokeWidth(2.5f);
                c.drawRect(r, line);
                c.drawRect(x + 13, y + 20, x + 43, y + 33, fill);
                c.drawRect(x + 24, y + 7, x + 32, y + 11, fill);
                break;
        }
    }

    /** The bottom bar: the day, the credits coin and figure, and the car you're in. */
    void bottomBar(Canvas c, String day, String credits, String myCar) {
        fill.setColor(RULE_LOW);
        c.drawRect(100, 603, 1153, 606, fill);
        text(c, day, 192, 647, header.size(26).colour(TEXT_DIM), Paint.Align.LEFT);
        coin(c, 275, 613, 333, 661, true);
        text(c, credits, 616, 647, money, Paint.Align.RIGHT);
        r.set(636, 617, 741, 657);
        fill.setColor(GOLD);
        c.drawRoundRect(r, 4, 4, fill);
        text(c, fit(myCar, chip, 96), 688, 648, chip, Paint.Align.CENTER);
    }

    /** The Cr coin: gold with black letters (big), or black with white ones (small, in lists). */
    void coin(Canvas c, float l, float t, float rr, float b, boolean big) {
        r.set(l, t, rr, b);
        fill.setColor(big ? GOLD : INK);
        c.drawOval(r, fill);
        float h = b - t;
        text(c, "Cr", (l + rr) / 2, t + h * 0.72f, chip.size(h * 0.62f).colour(big ? INK : Color.rgb(220, 220, 220)), Paint.Align.CENTER);
    }

    /** One of the big gold rings with its word or two inside (NEW CAR, USED CAR...). */
    void roundButton(Canvas c, float l, float t, String top, String bottom) {
        roundButton(c, l, t, 204, 172, 13.6f, top, bottom, button);
    }

    /** A round button of any size (the Information screen's SPEC, INFO and BUY are smaller). */
    void roundButton(Canvas c, float l, float t, float w, float h, float thick, String top, String bottom, Style s) {
        line.setColor(GOLD);
        line.setStrokeWidth(thick);
        r.set(l + thick / 2, t + thick / 2, l + w - thick / 2, t + h - thick / 2);
        c.drawOval(r, line);
        float cx = l + w / 2, cy = t + h / 2;
        float lineH = s.size * 1.1f;
        if (bottom == null) {
            text(c, top, cx, cy + s.size * 0.37f, s, Paint.Align.CENTER);
        } else {
            text(c, top, cx, cy - lineH * 0.13f, s, Paint.Align.CENTER);
            text(c, bottom, cx, cy + lineH * 0.97f, s, Paint.Align.CENTER);
        }
    }

    /** A Line Up tile, 442 x 94 at (x, y): the picture on grey, the name, a second line and a figure with the coin. */
    void tile(Canvas c, float x, float y, Bitmap thumb, String name, String sub, String figure) {
        fill.setColor(GOLD_DARK);
        c.drawRect(x, y, x + 442, y + 94, fill);
        fill.setColor(GOLD_LIGHT);
        c.drawRect(x, y, x + 441, y + 93, fill);
        fill.setColor(GOLD);
        c.drawRect(x + 1, y + 1, x + 441, y + 93, fill);
        fill.setColor(THUMB);
        c.drawRect(x + 12, y + 9, x + 114, y + 88, fill);
        if (thumb != null) {
            // the picture fitted in the grey box, as the cars sit in theirs
            float bw = 96, bh = 73, s = Math.min(bw / thumb.getWidth(), bh / thumb.getHeight());
            float w = thumb.getWidth() * s, h = thumb.getHeight() * s;
            r.set(x + 63 - w / 2, y + 48.5f - h / 2, x + 63 + w / 2, y + 48.5f + h / 2);
            c.drawBitmap(thumb, null, r, image);
        }
        text(c, fit(name, list, 300), x + 128, y + 35, list, Paint.Align.LEFT);
        if (sub != null && !sub.isEmpty()) text(c, fit(sub, listSmall, 300), x + 130, y + 59, listSmall, Paint.Align.LEFT);
        if (figure != null) {
            coin(c, x + 128, y + 66, x + 151, y + 89, false);
            text(c, figure, x + 156, y + 88, list.size(28), Paint.Align.LEFT);
        }
    }

    /** The yellow pointer, its tip at (x, y). */
    void pointer(Canvas c, float x, float y) {
        c.save();
        c.translate(x, y);
        line.setColor(Color.rgb(20, 20, 0));
        line.setStrokeWidth(3);
        line.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(pointer, line);
        fill.setColor(POINTER);
        c.drawPath(pointer, fill);
        c.restore();
    }

    /**
     * A screen's big heading (LINE UP, GARAGE...): extended heavy letters, silver with the game's fine
     * horizontal banding, centred on cx.
     */
    void heading(Canvas c, String s, float cx, float baseline) {
        Style st = new Style(bold, 54, 2.0f, 3, Color.WHITE);
        apply(st);
        text.setTextAlign(Paint.Align.CENTER);
        text.setShader(banding);
        c.drawText(s, cx, baseline, text);
        text.setShader(null);
    }

    /** The page number beside a heading: a light disc with the digit in black. */
    void pageNumber(Canvas c, float cx, float cy, int n) {
        fill.setColor(Color.rgb(205, 205, 205));
        c.drawCircle(cx, cy, 20, fill);
        text(c, String.valueOf(n), cx, cy + 10, header.size(28).colour(INK), Paint.Align.CENTER);
    }

    /** The Next / Back chip: a dark plate with a gold edge, the word in gold italics and an arrow. */
    void chip(Canvas c, float x, float y, String word, boolean forward) {
        r.set(x, y, x + 106, y + 38);
        fill.setColor(Color.rgb(20, 12, 0));
        c.drawRoundRect(r, 5, 5, fill);
        line.setColor(GOLD_DARK);
        line.setStrokeWidth(2);
        c.drawRoundRect(r, 5, 5, line);
        Style s = chip.colour(GOLD).size(26);
        text(c, word, forward ? x + 12 : x + 94, y + 29, s, forward ? Paint.Align.LEFT : Paint.Align.RIGHT);
        float ax = forward ? x + 92 : x + 14, d = forward ? 1 : -1;
        house.rewind();
        house.moveTo(ax - 7 * d, y + 13);
        house.lineTo(ax, y + 13);
        house.lineTo(ax, y + 8);
        house.lineTo(ax + 9 * d, y + 19);
        house.lineTo(ax, y + 30);
        house.lineTo(ax, y + 25);
        house.lineTo(ax - 7 * d, y + 25);
        house.close();
        fill.setColor(GOLD);
        c.drawPath(house, fill);
    }

    /** A row of GT1's ruled lists: gold rules, light words, a figure on the right; red when it's chosen. */
    void listRow(Canvas c, float l, float t, float rr, float b, String words, String value, boolean chosen) {
        if (chosen) {
            fill.setColor(Color.rgb(150, 8, 10));
            c.drawRect(l, t, rr, b, fill);
        }
        line.setColor(GOLD);
        line.setStrokeWidth(2);
        r.set(l, t, rr, b);
        c.drawRect(r, line);
        Style s = list.colour(TEXT).size(28);
        float valueW = value != null ? width(value, s) + 30 : 0;
        text(c, fit(words, s, rr - l - 30 - valueW), l + 14, b - 12, s, Paint.Align.LEFT);
        if (value != null) text(c, value, rr - 12, b - 12, s, Paint.Align.RIGHT);
    }

    /** GT1's empty panel: a thin outline with "Nothing!" in it. */
    void nothing(Canvas c, float l, float t, float rr, float b) {
        r.set(l, t, rr, b);
        line.setColor(RULE);
        line.setStrokeWidth(2);
        c.drawRect(r, line);
        text(c, "Nothing!", (l + rr) / 2, (t + b) / 2 + 10, figures.size(30), Paint.Align.CENTER);
    }
}
