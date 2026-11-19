package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import com.oso.gameconsolehome.R;

/**
 * The License centre: the B, A and International A cards. Each opens its list of tests, which here are the
 * TV's settings: B for the picture, A for sound and connections, International A for everything else.
 */
final class LicensePage extends GtPage {
    static final int B = 0, A = 1, INTERNATIONAL_A = 2;
    private static final float[] CARD_X = {284, 572, 860};
    private static final float CARD_Y = 296, CARD_W = 204, CARD_H = 124;

    interface Opener { void open(int which); }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    LicensePage(Nav nav, Opener opener) {
        super(nav, "LICENSE", "MAIN", R.raw.gt_city);
        exitColour = Gt.RED;
        line.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 3; i++) {
            int which = i;
            target(CARD_X[i] + CARD_W / 2 + 12, CARD_Y + CARD_H / 2 + 12, () -> opener.open(which));
        }
    }

    @Override
    protected void content(Canvas c, long now) {
        gt.text(c, "LICENSE", 274, 178, new Gt.Style(gt.boldItalic, 62, 1.3f, 3, Color.rgb(215, 215, 215)), Paint.Align.LEFT);
        gt.text(c, "Earn a license to change the TV's settings", 274, 214, gt.header.size(24), Paint.Align.LEFT);
        String[] grade = {"B", "A", "A"};
        String[] under = {"B LICENSE", "A LICENSE", "INTERNATIONAL A"};
        int[] colour = {Color.rgb(40, 90, 150), Color.rgb(196, 20, 30), Color.rgb(40, 40, 40)};
        for (int i = 0; i < 3; i++) {
            float x = CARD_X[i];
            r.set(x, CARD_Y, x + CARD_W, CARD_Y + CARD_H - 30);
            fill.setColor(colour[i]);
            c.drawRoundRect(r, 12, 12, fill);
            if (i == INTERNATIONAL_A) {
                line.setColor(Color.rgb(196, 20, 30));
                line.setStrokeWidth(6);
                c.drawRoundRect(r, 12, 12, line);
                gt.text(c, "INTERNATIONAL", x + CARD_W / 2, CARD_Y + 20, gt.header.size(13).colour(Color.WHITE), Paint.Align.CENTER);
            }
            gt.text(c, grade[i], x + CARD_W / 2, CARD_Y + 82, new Gt.Style(gt.boldItalic, 80, 1.4f, 3, Color.rgb(235, 235, 235)), Paint.Align.CENTER);
            gt.text(c, "LICENSE", x + CARD_W / 2, CARD_Y + CARD_H - 4, gt.header.size(26).colour(Color.rgb(205, 205, 205)), Paint.Align.CENTER);
            gt.text(c, under[i], x + CARD_W / 2, CARD_Y + CARD_H + 30, gt.header.size(20), Paint.Align.CENTER);
        }
    }
}
