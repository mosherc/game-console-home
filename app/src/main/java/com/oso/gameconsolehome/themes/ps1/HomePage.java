package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.oso.gameconsolehome.R;

/**
 * My Home: the "My Home" lettering and three gold icon buttons. GARAGE holds every app, LOAD&SAVE the
 * console's themes, TRADE the apps hidden from here (to show again).
 */
final class HomePage extends GtPage {
    static final int GARAGE = 0, LOAD_SAVE = 1, TRADE = 2;
    private static final float[] ICON_X = {270, 550, 824};
    private static final float ICON_Y = 380, ICON_W = 174, ICON_H = 150;
    private static final String[] LABELS = {"GARAGE", "LOAD&SAVE", "TRADE"};

    interface Opener { void open(int which); }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path glyph = new Path();

    HomePage(Nav nav, Opener opener) {
        super(nav, "MY HOME", "MAIN", R.raw.gt_home);
        exitColour = Gt.RED;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        for (int i = 0; i < 3; i++) {
            int which = i;
            target(ICON_X[i] + ICON_W / 2 + 12, ICON_Y + ICON_H / 2 + 14, () -> opener.open(which));
        }
    }

    @Override
    protected void content(Canvas c, long now) {
        Gt.Style logo = gt.dealer.size(78).colour(Color.rgb(200, 200, 200));
        gt.text(c, "My", 470, 242, logo, Paint.Align.LEFT);
        gt.text(c, "Home", 520, 320, logo, Paint.Align.LEFT);
        for (int i = 0; i < 3; i++) {
            float x = ICON_X[i];
            r.set(x + 4, ICON_Y + 4, x + ICON_W - 4, ICON_Y + ICON_H - 4);
            line.setColor(Gt.GOLD);
            line.setStrokeWidth(8);
            c.drawRoundRect(r, 14, 14, line);
            glyph(c, i, x + ICON_W / 2, ICON_Y + ICON_H / 2);
            gt.text(c, LABELS[i], x + ICON_W / 2, ICON_Y + ICON_H + 36, gt.header.size(22), Paint.Align.CENTER);
        }
    }

    /** The icons' gold drawings: the garage door with a car, the memory card, a car with its sale tag. */
    private void glyph(Canvas c, int which, float cx, float cy) {
        fill.setColor(Gt.GOLD);
        line.setColor(Gt.GOLD);
        line.setStrokeWidth(5);
        switch (which) {
            case GARAGE:
                glyph.rewind();
                glyph.moveTo(cx - 52, cy + 44);
                glyph.lineTo(cx - 52, cy - 22);
                glyph.lineTo(cx, cy - 48);
                glyph.lineTo(cx + 52, cy - 22);
                glyph.lineTo(cx + 52, cy + 44);
                c.drawPath(glyph, line);
                for (int k = 0; k < 3; k++) c.drawLine(cx - 40, cy - 16 + k * 10, cx + 40, cy - 16 + k * 10, line);
                car(c, cx, cy + 26, 0.9f);
                break;
            case LOAD_SAVE:
                r.set(cx - 44, cy - 40, cx + 44, cy + 40);
                c.drawRect(r, line);
                c.drawRect(cx - 38, cy + 2, cx + 38, cy + 34, fill);
                glyph.rewind();
                glyph.moveTo(cx - 12, cy - 30);
                glyph.lineTo(cx + 12, cy - 30);
                glyph.lineTo(cx, cy - 18);
                glyph.close();
                c.drawPath(glyph, fill);
                break;
            default:
                car(c, cx - 8, cy + 10, 1.1f);
                r.set(cx + 22, cy - 46, cx + 52, cy - 6);
                c.drawRoundRect(r, 4, 4, fill);
                fill.setColor(Color.BLACK);
                c.drawCircle(cx + 37, cy - 38, 4, fill);
                break;
        }
    }

    /** A small side-on car, as GT1's icons draw one. */
    private void car(Canvas c, float cx, float base, float s) {
        glyph.rewind();
        glyph.moveTo(cx - 38 * s, base);
        glyph.lineTo(cx - 38 * s, base - 14 * s);
        glyph.lineTo(cx - 20 * s, base - 16 * s);
        glyph.lineTo(cx - 10 * s, base - 28 * s);
        glyph.lineTo(cx + 18 * s, base - 28 * s);
        glyph.lineTo(cx + 30 * s, base - 16 * s);
        glyph.lineTo(cx + 40 * s, base - 12 * s);
        glyph.lineTo(cx + 40 * s, base);
        glyph.close();
        fill.setColor(Gt.GOLD);
        c.drawPath(glyph, fill);
        fill.setColor(Color.BLACK);
        c.drawCircle(cx - 22 * s, base, 8 * s, fill);
        c.drawCircle(cx + 24 * s, base, 8 * s, fill);
        fill.setColor(Gt.GOLD);
        c.drawCircle(cx - 22 * s, base, 5 * s, fill);
        c.drawCircle(cx + 24 * s, base, 5 * s, fill);
    }
}
