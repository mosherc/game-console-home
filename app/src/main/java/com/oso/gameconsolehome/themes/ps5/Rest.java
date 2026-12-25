package com.oso.gameconsolehome.themes.ps5;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;

import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.SstType;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.Executor;

/**
 * "Putting your PS5 into rest mode...": the console in its light with dust drifting, as the 2020 reveal shows it.
 * Black, then the picture cuts in at 0.2 s, its text fading up; it holds, then all of it fades to black.
 */
final class Rest {
    private static final float CUT = 0.2f, TEXT_IN = 0.4f, FADE_FROM = 4.6f, END = 5.4f;
    private static final float X = 219, TITLE_LEADING = 75, TITLE_BASELINE = 461, SUB_LEADING = 42, SUB_BASELINE = 632;
    /** Set where the console breaks the lines. */
    private static final String[] TITLE = {"Putting your PS5 into rest", "mode..."};
    private static final String[] SUB = {"Don't unplug the AC power cord when the power",
            "indicator on your PS5 is lit or blinking."};

    private final AssetManager assets;
    private final Executor worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Paint title, sub, image = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final RectF dst = new RectF(0, 0, Ps5View.W, Ps5View.H);
    private final Dust dust;
    private Bitmap picture;
    private long startedAt = -1;
    private Runnable done;

    Rest(AssetManager assets, SstType type, Executor worker) {
        this.assets = assets;
        this.worker = worker;
        title = Lettering.style(type.light, 54, Color.WHITE);
        sub = Lettering.style(type.light, 30, Color.argb(214, 255, 255, 255));
        Bitmap soft = Dust.soft(64);
        // fine pale dust everywhere, and gold motes round the console on the right
        dust = new Dust(11)
                .add(150, (r, out) -> {
                    out[0] = r.nextFloat();
                    out[1] = r.nextFloat();
                }, soft, Color.rgb(240, 235, 230), 3.5f, 5, 0.12f, 0.3f, 40, 0.15f)
                .add(26, (r, out) -> {
                    out[0] = Boot.clamp(0.75f + (float) r.nextGaussian() * 0.12f, 0.45f, 1);
                    out[1] = 0.35f + r.nextFloat() * 0.65f;
                }, soft, Color.rgb(255, 215, 160), 7, 12, 0.45f, 0.8f, 45, 0);
    }

    boolean active() { return startedAt >= 0; }

    /** Starts it now; done runs once it has faded to black. */
    void start(long now, Runnable done) {
        startedAt = now;
        this.done = done;
        worker.execute(() -> {
            Bitmap b = null;
            try (InputStream in = assets.open("ps5/boot/rest.jpg")) {
                // full colour: the soft light cone bands at 16 bits
                b = BitmapFactory.decodeStream(in);
            } catch (IOException ignored) {
                // no picture: the text and dust still show on black
            }
            Bitmap loaded = b;
            main.post(() -> {
                if (active()) picture = loaded;
            });
        });
    }

    void draw(Canvas c, long now) {
        if (!active()) return;
        float t = (now - startedAt) / 1000f;
        c.drawColor(Color.BLACK);
        if (t >= END) {
            finish();
            return;
        }
        if (t < CUT) return;
        float a = t < FADE_FROM ? 1 : 1 - (t - FADE_FROM) / (END - FADE_FROM);
        if (picture != null) {
            image.setAlpha(Math.round(255 * a));
            c.drawBitmap(picture, null, dst, image);
        }
        dust.draw(c, t, 1, a, null, 0);
        float text = a * Boot.clamp((t - CUT) / TEXT_IN, 0, 1);
        for (int i = 0; i < TITLE.length; i++) Lettering.text(c, TITLE[i], X, TITLE_BASELINE + i * TITLE_LEADING, title, text);
        for (int i = 0; i < SUB.length; i++) Lettering.text(c, SUB[i], X, SUB_BASELINE + i * SUB_LEADING, sub, text);
    }

    private void finish() {
        startedAt = -1;
        picture = null;
        Runnable d = done;
        done = null;
        if (d != null) main.post(d);
    }
}
