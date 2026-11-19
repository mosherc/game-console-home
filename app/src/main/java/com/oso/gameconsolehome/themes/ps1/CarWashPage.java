package com.oso.gameconsolehome.themes.ps1;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.oso.gameconsolehome.R;

/**
 * The car wash: GT1's rainbow arc with "CAR WASH!!" round it, and the WASH! button, which here starts the TV's
 * screen saver (a wash for the screen).
 */
final class CarWashPage extends GtPage {
    private static final int[] RAINBOW = {Color.rgb(120, 40, 160), Color.rgb(60, 70, 200), Color.rgb(40, 160, 200),
            Color.rgb(50, 170, 70), Color.rgb(220, 210, 40), Color.rgb(235, 130, 30), Color.rgb(210, 40, 40)};

    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG), letters = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path arc = new Path();

    CarWashPage(Nav nav) {
        super(nav, "CAR WASH", "MAIN", R.raw.gt_carwash);
        band.setStyle(Paint.Style.STROKE);
        letters.setTypeface(gt.bold);
        letters.setTextAlign(Paint.Align.CENTER);
        letters.setStyle(Paint.Style.FILL_AND_STROKE);
        arc.addArc(new RectF(250, 70, 1110, 650), 197, 146);
        target(1060, 450, () -> {
            Intent dream = new Intent(Intent.ACTION_MAIN).setComponent(
                    new ComponentName("com.android.systemui", "com.android.systemui.Somnambulator")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            nav.launch(dream, null);
        });
    }

    @Override
    protected void content(Canvas c, long now) {
        // the rainbow, outside band first
        for (int i = 0; i < RAINBOW.length; i++) {
            float inset = i * 12;
            band.setColor(RAINBOW[i]);
            band.setStrokeWidth(13);
            r.set(200 + inset, 40 + inset, 1160 - inset, 680 - inset);
            c.drawArc(r, 195, 150, false, band);
        }
        letters.setTextSize(78);
        letters.setTextScaleX(1.2f);
        letters.setStrokeWidth(10);
        letters.setColor(Color.rgb(20, 20, 20));
        c.drawTextOnPath("CAR WASH!!", arc, 0, 28, letters);
        letters.setStrokeWidth(3);
        letters.setColor(Color.rgb(225, 225, 225));
        c.drawTextOnPath("CAR WASH!!", arc, 0, 28, letters);
        gt.text(c, "SCREEN SAVER", 680, 218, gt.header.size(30).colour(Color.rgb(220, 220, 220)), Paint.Align.CENTER);
        gt.text(c, "Free", 680, 252, gt.header.size(30).colour(Color.rgb(220, 220, 220)), Paint.Align.CENTER);
        gt.roundButton(c, 944, 380, 212, 150, 9, "WASH!", null, gt.button.size(32).colour(Color.rgb(150, 150, 150)));
    }
}
