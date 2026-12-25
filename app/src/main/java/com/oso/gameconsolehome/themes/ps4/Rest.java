package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;

import com.oso.gameconsolehome.core.Lettering;

/** Going into rest mode: the console's notice over the background, then black. */
final class Rest {
    private static final float FADE = 0.3f, FADE_FROM = 3.4f, END = 4.2f;
    private static final String TITLE = "Preparing to enter rest mode...", NOTICE = "Do not unplug the AC power cord while in rest mode.";

    private final Ps4Ui ui;
    private final Paint title, notice;
    private long startedAt = -1;
    private Runnable done;

    Rest(Ps4Ui ui) {
        this.ui = ui;
        title = Lettering.style(ui.type.light, 42, Ps4Ui.TEXT);
        title.setTextAlign(Paint.Align.CENTER);
        notice = Lettering.style(ui.type.light, 34, Ps4Ui.SOFT);
        notice.setTextAlign(Paint.Align.CENTER);
    }

    boolean active() { return startedAt >= 0; }

    /** Starts now; done runs once the screen is black. */
    void start(long now, Runnable done) {
        startedAt = now;
        this.done = done;
    }

    void draw(Canvas c, long now) {
        if (!active()) return;
        float t = (now - startedAt) / 1000f, a = Ps4Ui.clamp(t / FADE);
        Lettering.text(c, TITLE, Ps4View.W / 2, 520, title, a);
        Lettering.text(c, NOTICE, Ps4View.W / 2, 590, notice, a);
        ui.box(c, 0, 0, Ps4View.W, Ps4View.H, Color.BLACK, (t - FADE_FROM) / (END - FADE_FROM));
        if (t < END) return;
        startedAt = -1;
        // not from inside a draw: it leaves the launcher
        new Handler(Looper.getMainLooper()).post(done);
    }
}
