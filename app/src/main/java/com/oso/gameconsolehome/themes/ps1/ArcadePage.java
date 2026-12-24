package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.KeyEvent;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;

import java.util.ArrayList;
import java.util.List;

/**
 * Quick Arcade's menu: six rows over the race picture, each with its coloured square, standing for the TV's
 * kinds of app and its consoles. As in the game, the row under the cursor pulses (dims and returns, about
 * three times a second), and Enter wipes the rows away from the bottom before the next screen.
 */
final class ArcadePage implements Page {
    private static final String[] ROWS = {"Games", "Video", "Music", "Apps", "Consoles", "Live TV"};
    /** Which kind each of the first four rows lists (Machine Selection), as Ps1Model.App.kind says it. */
    private static final String[] KINDS = {"GAME", "VIDEO", "MUSIC", "APP"};
    private static final int[] SQUARES = {Color.rgb(9, 139, 132), Color.rgb(159, 6, 21), Color.rgb(235, 140, 4),
            Color.rgb(78, 72, 145), Color.rgb(94, 94, 94), Color.rgb(45, 45, 45)};
    /** Row centres, the squares' left and right, the words' centre (measured on the game). */
    private static final float[] ROW_Y = {203, 282, 360, 438, 517, 596};
    private static final float SQUARE_L = 247, SQUARE_R = 296, WORDS_X = 645;
    /** The pulse: the row dims from full over 0.2 s and comes back in 0.08 s. */
    private static final long PULSE_DOWN = 200, PULSE_UP = 80, WIPE_ROW_MS = 33;
    private static final int LIT = 239, DIMMEST = 64;

    private final Nav nav;
    private final Bitmap bg;
    private final Paint fill = new Paint(), image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private int at;
    private long chosenAt = -1;

    ArcadePage(Nav nav) {
        this.nav = nav;
        bg = nav.gt().image("ps1/qa_menu_bg.webp");
        at = firstRow();
    }

    private boolean hasContinue() {
        return nav.data().watchNext != null && !nav.data().watchNext.isEmpty();
    }

    /** Continue (-1) while there's something to continue, else the first of ROWS. */
    private int firstRow() { return hasContinue() ? -1 : 0; }

    /** Watch Next can empty while this page is up, taking Continue with it. */
    private void keepRow() { at = Math.max(at, firstRow()); }

    @Override public int music() { return R.raw.gt_arcade; }

    @Override public long fadeInMs() { return 230; }

    @Override
    public void draw(Canvas c, long now) {
        keepRow();
        c.drawBitmap(bg, 0, 0, image);
        int gone = 0;
        if (chosenAt >= 0) {
            gone = (int) ((now - chosenAt) / WIPE_ROW_MS);
            if (gone > ROWS.length) {
                chosenAt = -1;
                open(at);
                gone = ROWS.length;
            }
        }
        PixelText px = nav.gt().pixel;
        px.begin();
        boolean cont = hasContinue();
        float[] ys = cont ? new float[] {248, 310, 372, 434, 496, 558} : ROW_Y;
        float rowSize = cont ? 22f : 25f;
        if (cont && chosenAt < 0) {
            WatchNext.Item top = nav.data().watchNext.all().get(0);
            boolean sel = at == -1;
            fill.setColor(Color.rgb(235, 196, 62));
            c.drawRect(SQUARE_L, 166, SQUARE_R, 204, fill);
            int v = sel ? pulse(now) : LIT;
            String bannerText = "Continue: " + top.title;
            if (bannerText.length() > 26) bannerText = bannerText.substring(0, 25) + ".";
            px.text(bannerText, WORDS_X, 208, 20f, 1.1f,
                    Color.rgb(v, sel ? v : Math.round(v * 0.92f), sel ? Math.round(v * 0.65f) : v),
                    Color.rgb(16, 16, 16), Paint.Align.CENTER);
        }
        for (int i = 0; i < ROWS.length; i++) {
            if (i >= ROWS.length - gone) continue;
            fill.setColor(SQUARES[i]);
            c.drawRect(SQUARE_L, ys[i] - 20, SQUARE_R, ys[i] + 20, fill);
            int v = i == at && chosenAt < 0 ? pulse(now) : LIT;
            px.text(ROWS[i], WORDS_X, ys[i] + (cont ? 22 : 25), rowSize, 1.32f, Color.rgb(v, v, v), Color.rgb(16, 16, 16), Paint.Align.CENTER);
        }
        px.end(c);
    }

    private static int pulse(long now) {
        long t = now % (PULSE_DOWN + PULSE_UP);
        float k = t < PULSE_DOWN ? 1 - t / (float) PULSE_DOWN : (t - PULSE_DOWN) / (float) PULSE_UP;
        return Math.round(DIMMEST + (LIT - DIMMEST) * k);
    }

    @Override
    public boolean key(int code, long now) {
        if (chosenAt >= 0) return true;
        keepRow();
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (at > firstRow()) {
                    at--;
                    nav.sound(CURSOR);
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (at < ROWS.length - 1) {
                    at++;
                    nav.sound(CURSOR);
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                nav.sound(CONFIRM);
                if (at == -1) {
                    WatchNext.Item top = nav.data().watchNext.all().get(0);
                    nav.launch(top.launchIntent(nav.data().catalog), top.packageName);
                } else {
                    chosenAt = now;
                }
                return true;
            default:
                return false;
        }
    }

    private void open(int row) {
        Ps1Data d = nav.data();
        if (row < KINDS.length) {
            List<App> apps = new ArrayList<>();
            for (App a : d.apps) if (a.kind.equals(KINDS[row])) apps.add(a);
            nav.go(new MachinePage(nav, apps));
        } else if (row == 4) {
            nav.go(new CoursePage(nav));
        } else if (d.liveTv != null) {
            nav.launch(d.liveTv, d.liveTvFallbackPkg);
        }
    }
}
