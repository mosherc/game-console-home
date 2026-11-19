package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import com.oso.gameconsolehome.R;

/**
 * Go Race, the Gran Turismo Foundation: the GTF lettering on the left, the chequered flag on the right with the
 * entries on it. GT LEAGUE is the games, EVENT the consoles, TIME TRIAL Live TV, SPOT RACE the apps opened
 * most recently.
 */
final class GoRacePage extends GtPage {
    static final int LEAGUE = 0, EVENT = 1, TIME_TRIAL = 2, SPOT_RACE = 3;

    interface Opener { void open(int which); }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    GoRacePage(Nav nav, Opener opener) {
        super(nav, "GO RACE", "GRAN TURISMO FOUNDATION", R.raw.gt_race);
        line.setStyle(Paint.Style.STROKE);
        int[][] at = {{700, 225}, {1010, 225}, {700, 365}, {1010, 365}};
        for (int i = 0; i < 4; i++) {
            int which = i;
            target(at[i][0], at[i][1], () -> opener.open(which));
        }
    }

    @Override
    protected void content(Canvas c, long now) {
        flag(c);
        Gt.Style big = new Gt.Style(gt.boldItalic, 96, 1.25f, 3, Color.rgb(210, 210, 210));
        gt.text(c, "GTF", 360, 222, big, Paint.Align.CENTER);
        Gt.Style words = gt.header.colour(Color.rgb(200, 200, 200));
        gt.text(c, "GRAN", 360, 280, words.size(40), Paint.Align.CENTER);
        gt.text(c, "TURISMO", 360, 312, words.size(30), Paint.Align.CENTER);
        gt.text(c, "FOUNDATION", 360, 338, words.size(24), Paint.Align.CENTER);
        gt.text(c, "Pick a race", 360, 450, words.size(30), Paint.Align.CENTER);
        // GT LEAGUE: the GT badge in its frame
        r.set(572, 150, 822, 258);
        fill.setColor(Color.rgb(20, 20, 30));
        c.drawRect(r, fill);
        line.setColor(Color.rgb(230, 230, 230));
        line.setStrokeWidth(4);
        c.drawRect(r, line);
        gt.text(c, "G", 660, 225, big.size(76).colour(Color.rgb(40, 70, 200)), Paint.Align.CENTER);
        gt.text(c, "T", 730, 225, big.size(76).colour(Color.rgb(205, 20, 20)), Paint.Align.CENTER);
        gt.text(c, "LEAGUE", 697, 251, gt.header.size(20).colour(Color.rgb(230, 230, 230)), Paint.Align.CENTER);
        // EVENT, TIME TRIAL, SPOT RACE: their lettering on the flag
        Gt.Style ev = new Gt.Style(gt.boldItalic, 50, 1.3f, 3, Color.rgb(235, 235, 235));
        gt.text(c, "EVENT", 1010, 232, ev, Paint.Align.CENTER);
        gt.text(c, "Special", 990, 182, ev.size(30).colour(Color.rgb(200, 20, 20)), Paint.Align.CENTER);
        gt.text(c, "TT", 640, 380, ev.size(80).colour(Color.rgb(205, 20, 20)), Paint.Align.CENTER);
        gt.text(c, "TIME", 742, 358, ev.size(28), Paint.Align.CENTER);
        gt.text(c, "TRIAL", 742, 392, ev.size(28), Paint.Align.CENTER);
        gt.text(c, "SPOT", 1005, 352, ev.size(44).colour(Color.rgb(60, 140, 225)), Paint.Align.CENTER);
        gt.text(c, "RACE", 1015, 396, ev.size(44).colour(Color.rgb(60, 140, 225)), Paint.Align.CENTER);
    }

    /** The chequered flag behind the entries, shaded as if it waves. */
    private void flag(Canvas c) {
        float size = 68;
        for (int row = 0; row * size < 600; row++) {
            for (int col = 0; 524 + col * size < 1203; col++) {
                float x = 524 + col * size, y = row * size;
                float wave = (float) (0.5 + 0.5 * Math.sin((x + y) / 140.0));
                boolean light = (row + col) % 2 == 0;
                int v = Math.round(light ? 150 + 70 * wave : 30 + 25 * wave);
                fill.setColor(Color.rgb(v, v, v));
                c.drawRect(x, y, Math.min(1203, x + size), Math.min(600, y + size), fill);
            }
        }
    }
}
