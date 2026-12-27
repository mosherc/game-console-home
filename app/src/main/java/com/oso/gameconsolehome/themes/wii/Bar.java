package com.oso.gameconsolehome.themes.wii;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Shader;
import android.text.format.DateFormat;

import java.util.Date;
import java.util.Locale;

/**
 * Along the foot of the menu and the Message Board: the day, and a wheel in each corner with the menu's button on one
 * side and the board's on the other, which turn over as one becomes the other.
 */
final class Bar {
    /** The menu's own, then the board's. */
    static final int WII = 0, CARD = 1, MAIL = 2, TODAY = 0, MENU = 1;
    private static final float Y = 909, R = 86, LEFT = 32, RIGHT = Ui.W - LEFT, WII_X = 176, MAIL_X = 1747, TODAY_X = 178, MENU_X = 1745, CARD_X = 395, CARD_Y = 947;
    private static final int INK = 0xff999999;
    private static final String[] NAMES = {"Wii Options", "SD Card Menu", "Wii Message Board"};

    private final Ui ui;
    private final Shader back = Ui.down(0xffcdcdd7, 0xffeeeeee, 0xffcdced7);
    private final Paint day, wii, sd, count;

    Bar(Ui ui) {
        this.ui = ui;
        day = Ui.centred(ui.bold, 70);
        wii = Ui.centred(ui.bold, 58);
        sd = Ui.centred(ui.bold, 34);
        sd.setTextSkewX(-0.25f);
        count = Ui.centred(ui.bold, 34);
    }

    void background(Canvas c) {
        ui.shade(c, 0, 0, Ui.W, Ui.H, 0, back, 1);
        ui.stripes(c, 0, 0, Ui.W, Ui.H, false, 0.12f);
    }

    /** turned: 0 on the menu, 1 on the board; unread: the messages on it. */
    void draw(Canvas c, long now, float turned, Home home, Board board, int unread) {
        Ui.text(c, day(board.day()), 955, 983, day, 0xff888888, 1);
        float angle = 180 * Frames.WHEEL.at(turned);
        c.save();
        c.rotate(angle, LEFT, Y);
        if (turned < 1) {
            pod(c, -200, 297);
            float s = ui.disc(c, WII_X, Y, R, home.barFocus(WII, now), home.barFlash(WII, now), 1);
            scaled(c, WII_X, s, () -> Ui.text(c, "Wii", WII_X, Y + 21, wii, INK, 1));
        }
        c.rotate(180, LEFT, Y);
        if (turned > 0) {
            pod(c, -200, 297);
            float s = ui.disc(c, TODAY_X, Y, R - 6, board.barFocus(TODAY, now), board.barFlash(TODAY, now), 1);
            ui.glyph(c, Glyph.CALENDAR, TODAY_X, Y, 82 * s, INK, 1);
        }
        c.restore();
        c.save();
        c.rotate(-angle, RIGHT, Y);
        if (turned < 1) {
            pod(c, Ui.W - 297, Ui.W + 200);
            float s = ui.disc(c, MAIL_X, Y, R, home.barFocus(MAIL, now), home.barFlash(MAIL, now), 1);
            ui.glyph(c, Glyph.MAIL, MAIL_X, Y, 101 * s, INK, 1);
            if (unread > 0) {
                ui.box(c, MAIL_X + 22, Y - 66, MAIL_X + 82, Y - 14, 26, Ui.CYAN, 1);
                Ui.text(c, unread > 9 ? "9+" : String.valueOf(unread), MAIL_X + 52, Y - 28, count, Ui.WHITE, 1);
            }
        }
        c.rotate(180, RIGHT, Y);
        if (turned > 0) {
            pod(c, Ui.W - 297, Ui.W + 200);
            float s = ui.disc(c, MENU_X, Y, R, board.barFocus(MENU, now), board.barFlash(MENU, now), 1);
            scaled(c, MENU_X, s, () -> {
                ui.box(c, MENU_X - 52, Y - 36, MENU_X + 52, Y + 36, 10, INK, 1);
                Ui.text(c, "Wii", MENU_X, Y + 14, count, Ui.WHITE, 1);
            });
        }
        c.restore();
        card(c, home.barFocus(CARD, now), 1 - Ui.clamp(turned * 3));
    }

    private static void scaled(Canvas c, float x, float s, Runnable draw) {
        c.save();
        c.scale(s, s, x, Y);
        draw.run();
        c.restore();
    }

    /** The groove a corner's button sits in, running off the screen. */
    private void pod(Canvas c, float l, float r) {
        ui.box(c, l, 820, r, 1032, 106, 0xffffffff, 0.12f);
        ui.frame(c, l, 820, r, 1032, 106, 8, 0xffb5b5be, 0.9f);
        ui.frame(c, l + 18, 838, r - 18, 1014, 88, 5, 0xffe3e3e8, 0.8f);
    }

    private void card(Canvas c, float on, float alpha) {
        if (alpha <= 0) return;
        float s = 1 + 0.16f * on;
        c.save();
        c.scale(s, s, CARD_X, CARD_Y);
        ui.glyph(c, Glyph.CARD, CARD_X + 7, CARD_Y + 9, 100, 0xff000000, 0.13f * alpha);
        c.save();
        c.scale(0.78f, 1, CARD_X, CARD_Y);
        ui.glyph(c, Glyph.CARD, CARD_X, CARD_Y, 100, Ui.CYAN, alpha);
        ui.glyph(c, Glyph.CARD, CARD_X, CARD_Y, 91, 0xffbfe6f5, alpha);
        c.restore();
        ui.box(c, CARD_X - 28, CARD_Y - 34, CARD_X + 28, CARD_Y + 24, 0, Ui.WHITE, alpha);
        Ui.text(c, "SD", CARD_X, CARD_Y + 7, sd, Ui.CYAN, alpha);
        ui.box(c, CARD_X - 28, CARD_Y + 28, CARD_X + 28, CARD_Y + 39, 0, Ui.CYAN, alpha);
        c.restore();
    }

    /** The name of one of the menu's buttons, over it. */
    void name(Canvas c, int item, float alpha) { ui.balloon(c, NAMES[item], item == WII ? WII_X : item == CARD ? CARD_X : MAIL_X, item == CARD ? 780 : 700, alpha); }

    /** Where the hand goes for one of the menu's buttons. */
    void point(int item, PointF at) { at.set((item == WII ? WII_X : item == CARD ? CARD_X : MAIL_X) + 34, (item == CARD ? CARD_Y : Y) + 30); }

    void pointBoard(int item, PointF at) { at.set((item == TODAY ? TODAY_X : MENU_X) + 34, Y + 30); }

    /** "Sat 1/11", in the TV's own order. */
    static String day(Date d) {
        Locale l = Locale.getDefault();
        return DateFormat.format(DateFormat.getBestDateTimePattern(l, "EEEMd").replace(",", ""), d).toString();
    }
}
