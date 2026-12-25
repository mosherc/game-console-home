package com.oso.gameconsolehome.themes.ps5;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.text.format.DateFormat;

import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.Date;

/**
 * The home's top line: Games and Media at the left, and at the right search, settings, the player's
 * picture and the clock; and the toast that drops over the right of it.
 */
final class TopBar {
    /** What can take focus along the bar, left to right. */
    static final int GAMES = 0, MEDIA = 1, SEARCH = 2, SETTINGS = 3, PROFILE = 4, COUNT = 5;
    private static final float BASELINE = 76, GAMES_X = 93, MEDIA_X = 291, CLOCK_RIGHT = 1835;
    private static final float ICON_Y = 63, SEARCH_X = 1370, SETTINGS_X = 1475, PROFILE_X = 1579, AVATAR_R = 25;
    /** The focus disc behind a focused icon. */
    private static final float FOCUS_R = 36;
    /** The toast: its panel and line. */
    private static final float TOAST_L = 1236, TOAST_T = 30, TOAST_R = 1890, TOAST_B = 141, TOAST_X = 1263, TOAST_BASELINE = 95;
    private static final int TOAST_FILL = Color.argb(238, 24, 25, 28);

    private final Context context;
    private final Ps5Ui ui;
    private final Paint on, off, clock, toast, avatar = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();
    private Bitmap picture;
    private BitmapShader pictureShader;

    TopBar(Context context, SstType type, Ps5Ui ui) {
        this.context = context;
        this.ui = ui;
        on = Lettering.style(type.medium, 34.5f, Color.WHITE);
        off = Lettering.style(type.light, 34.5f, Ps5Ui.DIM);
        clock = Lettering.style(type.light, 36, Color.WHITE);
        clock.setTextAlign(Paint.Align.RIGHT);
        toast = Lettering.style(type.light, 29.5f, Color.WHITE);
    }

    /**
     * Draws the bar: tab is the open tab (GAMES or MEDIA); focus the element in focus, or -1 when the bar
     * isn't focused.
     */
    void draw(Canvas c, int tab, int focus, float alpha) {
        if (alpha <= 0) return;
        tab(c, "Games", GAMES_X, tab == GAMES, focus == GAMES, alpha);
        tab(c, "Media", MEDIA_X, tab == MEDIA, focus == MEDIA, alpha);
        icon(c, SEARCH, SEARCH_X, focus, alpha);
        icon(c, SETTINGS, SETTINGS_X, focus, alpha);
        icon(c, PROFILE, PROFILE_X, focus, alpha);
        clock(c, alpha);
    }

    void clock(Canvas c, float alpha) {
        Lettering.text(c, DateFormat.getTimeFormat(context).format(new Date()), CLOCK_RIGHT, BASELINE, clock, alpha);
    }

    private void tab(Canvas c, String name, float x, boolean open, boolean focused, float alpha) {
        Paint p = open || focused ? on : off;
        if (focused) {
            float w = p.measureText(name);
            ui.box(c, x - 18, BASELINE - 44, x + w + 18, BASELINE + 16, 30, Ps5Ui.GLASS_FOCUS, alpha * 0.18f);
        }
        Lettering.text(c, name, x, BASELINE, p, alpha);
    }

    private void icon(Canvas c, int which, float x, int focus, float alpha) {
        boolean focused = focus == which;
        if (focused) ui.box(c, x - FOCUS_R, ICON_Y - FOCUS_R, x + FOCUS_R, ICON_Y + FOCUS_R, FOCUS_R, Ps5Ui.GLASS_FOCUS, alpha);
        int ink = focused ? Color.BLACK : Color.WHITE;
        switch (which) {
            case SEARCH: ui.search(c, x, ICON_Y, ink, alpha); break;
            case SETTINGS: ui.gear(c, x, ICON_Y, ink, alpha); break;
            default: avatar(c, x, alpha);
        }
    }

    /** The player's picture in a circle (the shared Xbox profile, as the Xbox themes show it). */
    private void avatar(Canvas c, float x, float alpha) {
        Bitmap b = Gamer.picture();
        if (b != picture) {
            picture = b;
            pictureShader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        }
        float s = AVATAR_R * 2 / Math.min(b.getWidth(), b.getHeight());
        matrix.setScale(s, s);
        matrix.postTranslate(x - b.getWidth() * s / 2, ICON_Y - b.getHeight() * s / 2);
        pictureShader.setLocalMatrix(matrix);
        avatar.setShader(pictureShader);
        avatar.setAlpha(Math.round(255 * alpha));
        c.drawCircle(x, ICON_Y, AVATAR_R, avatar);
    }

    /** The toast, at an opacity: the panel over the bar's right side with its one line. */
    void toast(Canvas c, String text, float alpha) {
        if (alpha <= 0) return;
        ui.box(c, TOAST_L, TOAST_T, TOAST_R, TOAST_B, 14, TOAST_FILL, alpha);
        Lettering.text(c, Lettering.fit(text, toast, TOAST_R - TOAST_X - 24), TOAST_X, TOAST_BASELINE, toast, alpha);
    }
}
