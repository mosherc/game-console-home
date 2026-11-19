package com.oso.gameconsolehome.themes.ps1;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;

import java.io.IOException;
import java.io.InputStream;

/**
 * Gran Turismo's title: the logo over the night city, and Quick Arcade, Gran Turismo, Replay Theater and
 * Option in two rows. As in the game, the entry the cursor is on blinks while the others stay lit; Enter
 * leaves the chosen one lit and dims the rest, then the screen changes. The picture is the game's own,
 * assembled from a recording (a plate with every entry dim, and each entry lit).
 */
final class TitlePage implements Page {
    /** The entries, left to right and top to bottom, and where each one's lit picture goes. */
    static final int QUICK_ARCADE = 0, REPLAY_THEATER = 1, GRAN_TURISMO = 2, OPTION = 3;
    private static final String[] LIT = {"ps1/title_qa.png", "ps1/title_rt.png", "ps1/title_gt.png", "ps1/title_op.png"};
    private static final int[][] AT = {{300, 515}, {683, 518}, {410, 566}, {712, 568}};
    /** The cursor's blink (on, then off), and how long the choice shows before the screen changes. */
    private static final long BLINK_MS = 100, CONFIRM_MS = 400;

    interface Choice { void chose(int entry); }

    private final Nav nav;
    private final Choice choice;
    private final Bitmap plate;
    private final Bitmap[] lit = new Bitmap[4];
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private int at = QUICK_ARCADE;
    private long confirmedAt = -1;

    TitlePage(Nav nav, AssetManager assets, Choice choice) {
        this.nav = nav;
        this.choice = choice;
        plate = load(assets, "ps1/title_plate.webp");
        for (int i = 0; i < 4; i++) lit[i] = load(assets, LIT[i]);
    }

    private static Bitmap load(AssetManager assets, String path) {
        try (InputStream in = assets.open(path)) {
            return BitmapFactory.decodeStream(in);
        } catch (IOException e) {
            throw new IllegalStateException("missing " + path, e);
        }
    }

    @Override
    public void draw(Canvas c, long now) {
        c.drawBitmap(plate, 0, 0, image);
        if (confirmedAt >= 0) {
            c.drawBitmap(lit[at], AT[at][0], AT[at][1], image);
            if (now - confirmedAt >= CONFIRM_MS) {
                confirmedAt = -1;
                choice.chose(at);
            }
            return;
        }
        boolean on = (now / BLINK_MS) % 2 == 0;
        for (int i = 0; i < 4; i++) if (i != at || on) c.drawBitmap(lit[i], AT[i][0], AT[i][1], image);
    }

    @Override
    public boolean key(int code, long now) {
        if (confirmedAt >= 0) return true;
        int col = at % 2, row = at / 2;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: col = 0; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: col = 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: row = 0; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: row = 1; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                nav.sound(CONFIRM);
                confirmedAt = now;
                return true;
            default:
                return false;
        }
        int next = row * 2 + col;
        if (next != at) {
            at = next;
            nav.sound(CURSOR);
        }
        return true;
    }
}
