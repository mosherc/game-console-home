package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.KeyEvent;

import com.oso.gameconsolehome.R;

/**
 * Option: GT1's Configuration panel, in Quick Arcade's lettering. Each row has its choices side by side, the
 * chosen one lit; left and right change it. Theme switches console (on Enter), Music and Scanlines turn
 * those on or off.
 */
final class OptionPage implements Page {
    /** What the panel changes, kept by the theme. */
    interface Settings {
        String[] themes();

        int theme();

        void switchTheme(int which);

        boolean music();

        void music(boolean on);

        boolean scanlines();

        void scanlines(boolean on);

        String[] sortModes();

        int sortMode();

        void sortMode(int which);
    }

    private static final int ROWS = 4, LIT = Color.rgb(236, 236, 236), DIM = Color.rgb(110, 110, 110),
            HEAD = Color.rgb(205, 30, 30), EDGE = Color.rgb(16, 16, 16);

    private final Nav nav;
    private final Settings settings;
    private final Paint fill = new Paint(), band = new Paint();
    private int row, theme;

    OptionPage(Nav nav, Settings settings) {
        this.nav = nav;
        this.settings = settings;
        theme = settings.theme();
        band.setColor(Color.rgb(70, 70, 72));
        fill.setShader(new LinearGradient(0, 90, 0, 720, Color.rgb(24, 26, 52), Color.rgb(6, 6, 12), Shader.TileMode.CLAMP));
    }

    @Override public int music() { return R.raw.gt_arcade; }

    @Override public long fadeInMs() { return 270; }

    @Override
    public void draw(Canvas c, long now) {
        c.drawRect(78, 90, 1212, 720, fill);
        c.drawRect(78, 0, 1212, 90, band);
        PixelText px = nav.gt().pixel;
        px.begin();
        px.text("Option", 645, 75, 22, 1.3f, Color.rgb(205, 205, 205), EDGE, Paint.Align.CENTER);
        px.text("Configuration", 645, 165, 20, 1.3f, Color.rgb(180, 180, 180), EDGE, Paint.Align.CENTER);
        String[] themes = settings.themes();
        String[] sorts = settings.sortModes();
        row(px, 0, "Theme", new String[] {themes[theme]}, 0, true);
        row(px, 1, "App Sort", new String[] {sorts[settings.sortMode()]}, 0, true);
        row(px, 2, "Music", new String[] {"On", "Off"}, settings.music() ? 0 : 1, false);
        row(px, 3, "Scanlines", new String[] {"On", "Off"}, settings.scanlines() ? 0 : 1, false);
        px.end(c);
    }

    private void row(PixelText px, int i, String name, String[] choices, int chosen, boolean arrows) {
        float y = 250 + i * 84;
        int nameColour = i == row ? HEAD : Color.rgb(200, 200, 200);
        px.text(name, 170, y, 15, 1.25f, nameColour, EDGE, Paint.Align.LEFT);
        float x = 560;
        for (int k = 0; k < choices.length; k++) {
            String s = (arrows ? "< " : "") + choices[k] + (arrows ? " >" : "");
            px.text(s, x, y, 15, 1.25f, k == chosen ? LIT : DIM, EDGE, Paint.Align.LEFT);
            x += px.width(s, 15, 1.25f) + 60;
        }
    }

    @Override
    public boolean key(int code, long now) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (row > 0) { row--; nav.sound(CURSOR); }
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (row < ROWS - 1) { row++; nav.sound(CURSOR); }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                int d = code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1;
                if (row == 0) theme = (theme + d + settings.themes().length) % settings.themes().length;
                else if (row == 1) {
                    int n = settings.sortModes().length;
                    settings.sortMode((settings.sortMode() + d + n) % n);
                } else if (row == 2) settings.music(!settings.music());
                else settings.scanlines(!settings.scanlines());
                nav.sound(CURSOR);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (row == 0 && theme != settings.theme()) {
                    nav.sound(CONFIRM);
                    settings.switchTheme(theme);
                }
                return true;
            default:
                return false;
        }
    }
}
