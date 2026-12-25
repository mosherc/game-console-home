package com.oso.gameconsolehome.themes.switch2;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import java.io.IOException;
import java.io.InputStream;

/**
 * The startup: the logo on red, whose Joy-Cons lean out, then snap together and push out the 2. The motion is the
 * reference video's own, each piece's place measured in every frame of it, and blended between them for a faster screen.
 */
final class Boot {
    /** The fades, in seconds as the video has them. */
    private static final float IN_FROM = 0.03f, IN_TO = 0.87f, OUT_FROM = 4.6f, OUT_TO = 5.93f;
    private static final int RED = Color.rgb(226, 16, 18);
    /** The video's frames a second, and the ones where the logo starts to move and the 2 first shows. */
    private static final float RATE = 30;
    private static final int FIRST = 31, TWO_SHOWS = 43;
    /** How far the left and right Joy-Con are from where they end up (across, down), and how far both lean out (degrees). */
    private static final float[][] JOY_CONS = {
            {-54, 0, 333, 0, 0},
            {-57.3f, -0.4f, 335.1f, 0.3f, 0.9f},
            {-64.2f, 0.5f, 342.4f, 0.4f, 3.5f},
            {-74.4f, 0.2f, 352.4f, 1.3f, 7},
            {-86.7f, 2.4f, 363.4f, 2.8f, 11},
            {-97.7f, 4.7f, 374.3f, 4.5f, 15},
            {-107.4f, 6.6f, 383.6f, 7, 18.6f},
            {-114.8f, 9.6f, 390.4f, 9.7f, 21.1f},
            {-117.8f, 10.2f, 393.2f, 10.8f, 22},
            {-98.7f, 4.9f, 377.1f, 5.1f, 16.3f},
            {-56.9f, 0.6f, 320.4f, 1, 5.7f},
            {8, 0, -8, 0, 0},
            {3, 0, -5, 0, 0},
            {2, 0, -3, 0, 0},
            {1, 0, -2, 0, 0},
            {0, 0, 0, 0, 0},
    };
    /** The same for the 2, from when it shows. */
    private static final float[][] TWO = {{-58}, {-27}, {-10}, {-2}, {0}};
    /** Each Joy-Con's centre of mass, which it's measured by and turns about. */
    private static final float LEFT_X = 726.7f, LEFT_Y = 416.5f, RIGHT_X = 897, RIGHT_Y = 423.1f;

    private final Ui ui;
    private final Logo logo;
    private final Bitmap two, wordmark;
    private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG);

    Boot(AssetManager assets, Ui ui, Logo logo) {
        this.ui = ui;
        this.logo = logo;
        two = load(assets, "switch2/two.png");
        wordmark = load(assets, "switch2/wordmark.png");
    }

    private static Bitmap load(AssetManager assets, String path) {
        try (InputStream in = assets.open(path)) {
            return BitmapFactory.decodeStream(in);
        } catch (IOException e) {
            throw new IllegalStateException(path, e);
        }
    }

    void draw(Canvas c, float t) {
        float in = 1 - Ui.clamp((t - IN_FROM) / (IN_TO - IN_FROM)), out = Ui.clamp((OUT_TO - t) / (OUT_TO - OUT_FROM));
        float a = Math.min(1 - (float) Math.pow(in, 2.2), out * out * (3 - 2 * out));
        if (a <= 0) return;
        ui.box(c, 0, 0, Switch2View.W, Switch2View.H, 0, RED, a);
        picture.setAlpha(Ui.alpha(a));
        c.drawBitmap(wordmark, 658, 644, picture);
        float frame = t * RATE;
        if (frame >= TWO_SHOWS) c.drawBitmap(two, 1004 + at(TWO, frame - TWO_SHOWS, 0), 248, picture);
        float f = frame - FIRST, lean = at(JOY_CONS, f, 4);
        c.save();
        c.translate(at(JOY_CONS, f, 0), at(JOY_CONS, f, 1));
        c.rotate(-lean, LEFT_X, LEFT_Y);
        logo.left(c, a);
        c.restore();
        c.save();
        c.translate(at(JOY_CONS, f, 2), at(JOY_CONS, f, 3));
        c.rotate(lean, RIGHT_X, RIGHT_Y);
        logo.right(c, a);
        c.restore();
    }

    /** One of a track's values at this frame, blended with the next one's; it holds still before and after. */
    private static float at(float[][] track, float frame, int value) {
        float f = Math.max(0, Math.min(track.length - 1, frame));
        int i = Math.min(track.length - 2, (int) f);
        return Ui.lerp(track[i][value], track[i + 1][value], f - i);
    }
}
