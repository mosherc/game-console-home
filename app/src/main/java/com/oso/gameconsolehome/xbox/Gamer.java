package com.oso.gameconsolehome.xbox;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/** The player every Xbox theme shows: one made-up profile, as there's no Xbox LIVE here. */
public final class Gamer {
    public static final String GAMERTAG = "XxN00bSl4yerxX", GAMERSCORE = "42069";
    /** The dashboard header's counts: nobody online and an empty inbox, as there's no Xbox LIVE here. */
    public static final int FRIENDS_ONLINE = 0, MESSAGES = 0;

    private Gamer() { }

    /** The default gamer picture: green rings, like the dashboard's own. */
    public static Bitmap picture() {
        Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(10, 32, 70, new int[] {Color.rgb(196, 238, 120), Color.rgb(96, 170, 40), Color.rgb(40, 110, 20)},
                new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 64, 64, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(Color.argb(70, 255, 255, 255));
        for (int r = 14; r < 80; r += 11) c.drawCircle(4, 32, r, p);
        return b;
    }
}
