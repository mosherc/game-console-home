package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;

import com.oso.gameconsolehome.R;

import java.util.Locale;

/**
 * Machine Test: GT1's three gauges (0-400 m, 0-1000 m, top speed) read the TV instead: its model, its Android
 * version, and its storage. Choosing a gauge starts the engines, as the game's test does.
 */
final class MachineTestPage extends GtPage {
    private static final float[] GAUGE_X = {280, 574, 864};
    private static final float GAUGE_Y = 310, GAUGE_W = 172, GAUGE_H = 140;

    private final String[] big = new String[3], under = new String[3];
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    MachineTestPage(Nav nav) {
        super(nav, "MACHINE TEST", "MAIN", R.raw.gt_race);
        line.setStyle(Paint.Style.STROKE);
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        long free = fs.getAvailableBytes(), total = fs.getTotalBytes();
        big[0] = "TV";
        under[0] = Build.MODEL;
        big[1] = Build.VERSION.RELEASE;
        under[1] = "Android " + Build.VERSION.RELEASE;
        big[2] = total > 0 ? Math.round(100f * free / total) + "%" : "-";
        under[2] = String.format(Locale.US, "%.1f GB free", free / 1e9);
        for (int i = 0; i < 3; i++) target(GAUGE_X[i] + GAUGE_W / 2 + 14, GAUGE_Y + GAUGE_H / 2 + 14, () -> nav.sound(START_TEST));
    }

    @Override
    protected void content(Canvas c, long now) {
        gt.text(c, "MACHINE TEST", 662, 168, new Gt.Style(gt.boldItalic, 50, 1.4f, 2.5f, Color.rgb(215, 215, 215)), Paint.Align.CENTER);
        gt.text(c, "Your TV's own figures", 662, 206, gt.header.size(26), Paint.Align.CENTER);
        gt.text(c, "Measured free of charge", 662, 236, gt.header.size(20), Paint.Align.CENTER);
        for (int i = 0; i < 3; i++) {
            float x = GAUGE_X[i], cx = x + GAUGE_W / 2;
            r.set(x + 3, GAUGE_Y + 3, x + GAUGE_W - 3, GAUGE_Y + GAUGE_H - 3);
            fill.setColor(Color.rgb(30, 30, 30));
            c.drawRoundRect(r, 10, 10, fill);
            line.setColor(Gt.GOLD);
            line.setStrokeWidth(6);
            c.drawRoundRect(r, 10, 10, line);
            // the dial's ticks round the top, and the road rising to the right
            fill.setColor(Color.rgb(180, 180, 180));
            for (int k = 0; k <= 8; k++) {
                double a = Math.toRadians(200 + k * 17.5);
                c.drawCircle((float) (cx - 10 + Math.cos(a) * 62), (float) (GAUGE_Y + 92 + Math.sin(a) * 62), 2.5f, fill);
            }
            line.setColor(Color.rgb(150, 150, 150));
            line.setStrokeWidth(5);
            for (int k = 0; k < 3; k++) c.drawLine(x + 20, GAUGE_Y + 118 - k * 9, x + GAUGE_W - 26, GAUGE_Y + 92 - k * 9, line);
            gt.text(c, gt.fit(big[i], gt.button, GAUGE_W - 30), x + GAUGE_W - 16, GAUGE_Y + 82, gt.button.size(38), Paint.Align.RIGHT);
            gt.text(c, gt.fit(under[i], gt.figures.size(22), 260), cx, GAUGE_Y + GAUGE_H + 44, gt.figures.size(22), Paint.Align.CENTER);
        }
    }
}
