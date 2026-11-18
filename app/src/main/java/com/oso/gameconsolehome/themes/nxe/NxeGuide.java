package com.oso.gameconsolehome.themes.nxe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.xbox.Gamer;
import com.oso.gameconsolehome.xbox.XboxNotice;

import java.text.DateFormat;
import java.util.Date;
import java.util.function.Function;

/**
 * The NXE Guide (2008): five blades, the current one open in the middle with its rows, the others' spines
 * stacked either side; left and right swing between them. Measured on a console capture of the Guide and
 * its own layout (GuideMain), in a 1280 x 720 space.
 */
final class NxeGuide extends View {
    interface Actions {
        void onMove();

        void onTab();

        void onClose();

        /** A row, or the legend's "Xbox Dashboard" (Y) and "Sign Out" (X). */
        void onSelect(String row);
    }

    static final String DASHBOARD = "Xbox Dashboard", SIGN_OUT = "Sign Out";
    private static final int HOME = 2;

    /** The open blade's body (its spine at the left), and the spines' width and how far each inset. */
    private static final float CX0 = 362, CX1 = 908, CY0 = 202, CY1 = 515, SPINE = 48, SIDE = 38, INSET = 4;
    /** Rows: the first one's top, their pitch and height, and the column they span. */
    private static final float ROW_TOP = 212, ROW_PITCH = 40.6f, ROW_H = 42, ROW_X0 = 422, ROW_X1 = 893;
    /** The blade texture's body, inside its shadow (in its 100 x 250 pixels), and how much of each side to keep. */
    private static final Rect TEX_BODY = new Rect(11, 10, 89, 239);
    private static final int TEX_EDGE = 30;

    private final Actions actions;
    private final Function<String, Bitmap> assets;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF rect = new RectF();
    private final Rect src = new Rect();
    private final float rowSize, spineSize, legendSize, clockSize;
    private final Shader rowShade = new LinearGradient(0, ROW_TOP, 0, ROW_TOP + ROW_H,
            new int[] {Color.rgb(140, 204, 44), Color.rgb(98, 172, 24), Color.rgb(74, 148, 16)},
            new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP);
    private final Tween open = new Tween(), pos = new Tween();

    private final String[] tabs = {"Marketplace", "Games", Gamer.tag(), "Media", "Settings"};
    private final String[][] rows = {
            {"Game Marketplace", "Video Marketplace", "Active Downloads", "Redeem Code"},
            {"Active Downloads", "My Games", "Awards", "Achievements"},
            {DASHBOARD, "Quick Launch", "Connect to Xbox LIVE", "Disc in Tray"},
            {"Video Library", "Music Library", "Picture Library", "Windows Media Center"},
            {"Notifications", "Preferences", "Family Settings", "System Settings", "Turn Off Console"}};
    private final int[] focus = new int[tabs.length];
    private int tab = HOME;
    /** Home's last row plays what's in the tray: its name and picture, or null for "Disc in Tray". */
    private String trayTitle;
    private Bitmap trayArt;

    NxeGuide(Context c, Actions a, Typeface face, Function<String, Bitmap> assets) {
        super(c);
        actions = a;
        this.assets = assets;
        text.setTypeface(face);
        rowSize = fit("Xbox Dashboard", 193);
        spineSize = fit("Marketplace", 115);
        legendSize = fit("Select", 56);
        clockSize = fit("11:49 PM", 87);
        open.set(0);
        pos.set(HOME);
        setVisibility(GONE);
    }

    private float fit(String sample, float width) {
        text.setTextSize(100);
        return 100 * width / text.measureText(sample);
    }

    void setTray(String title, Bitmap art) {
        trayTitle = title;
        trayArt = art;
        rows[HOME][3] = title != null ? "Play " + title : "Disc in Tray";
    }

    boolean isOpen() { return getVisibility() == VISIBLE && open.to > 0; }

    void open() {
        tab = HOME;
        pos.set(HOME);
        java.util.Arrays.fill(focus, 0);
        setVisibility(VISIBLE);
        open.to(1, 260, Tween.EASE);
        invalidate();
    }

    void close() {
        if (open.to == 0) return;
        actions.onClose();
        open.to(0, 200, new LinearInterpolator());
        invalidate();
    }

    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP: moveRow(-1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: moveRow(1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_BUTTON_L1: moveTab(-1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_BUTTON_R1: moveTab(1); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_BUTTON_A:
                if (e.getRepeatCount() == 0) actions.onSelect(rows[tab][focus[tab]]);
                return true;
            case KeyEvent.KEYCODE_BUTTON_Y:
                if (e.getRepeatCount() == 0) actions.onSelect(DASHBOARD);
                return true;
            case KeyEvent.KEYCODE_BUTTON_X:
                if (e.getRepeatCount() == 0) actions.onSelect(SIGN_OUT);
                return true;
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_BUTTON_MODE: case KeyEvent.KEYCODE_GUIDE: case KeyEvent.KEYCODE_PROG_YELLOW:
                if (e.getRepeatCount() == 0) close();
                return true;
            default:
                return true;
        }
    }

    private void moveRow(int d) {
        int to = focus[tab] + d;
        if (to < 0 || to >= rows[tab].length) return;
        focus[tab] = to;
        actions.onMove();
        invalidate();
    }

    private void moveTab(int d) {
        int to = tab + d;
        if (to < 0 || to >= tabs.length) return;
        tab = to;
        pos.to(to, 280, Tween.EASE);
        actions.onTab();
        invalidate();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        boolean anim = open.step(now) | pos.step(now);
        if (open.value <= 0.001f && open.to == 0) {
            setVisibility(GONE);
            return;
        }
        float k = getWidth() / NxeView.W;
        float o = open.value;
        // the dashboard dims behind it
        fill.setColor(Color.argb(Math.round(200 * o), 0, 0, 0));
        canvas.drawRect(0, 0, getWidth(), getHeight(), fill);
        canvas.save();
        canvas.scale(k, getHeight() / NxeView.H);
        // it swings up into place
        float s = 0.94f + 0.06f * o;
        canvas.scale(s, s, (CX0 + CX1) / 2, (CY0 + CY1) / 2);
        int a = Math.round(255 * o);
        drawSpines(canvas, a, k);
        drawBlade(canvas, false, CX0, CY0, CX1, CY1, a);
        drawCurrent(canvas, a, k);
        drawTop(canvas, a, k);
        drawLegend(canvas, a, k);
        canvas.restore();
        if (anim) postInvalidateOnAnimation();
    }

    /** The other blades' spines, the farthest first, sliding under the open one as the Guide turns. */
    private void drawSpines(Canvas canvas, int alpha, float k) {
        float p = pos.value;
        Integer[] order = {0, 1, 2, 3, 4};
        java.util.Arrays.sort(order, (x, y) -> Float.compare(Math.abs(y - p), Math.abs(x - p)));
        for (int i : order) drawSpine(canvas, i, i - p, alpha, k);
    }

    private void drawSpine(Canvas canvas, int i, float e, int alpha, float k) {
        if (Math.abs(e) < 0.02f) return;
        float d = Math.abs(e), inset = 6 + INSET * Math.max(0, d - 1);
        float top = CY0 + inset, bottom = CY1 - inset, l, r;
        if (e < 0) {
            r = CX0 + SIDE * (e + 1);
            l = r - SIDE;
        } else {
            l = CX1 + SIDE * (e - 1);
            r = l + SIDE;
        }
        // the blade's full body runs on under the ones in front of it
        if (e < 0) drawBlade(canvas, true, l, top, l + 100, bottom, alpha);
        else drawBlade(canvas, true, r - 100, top, r, bottom, alpha);
        text.setColor(withAlpha(0xFF474C51, alpha));
        spineText(canvas, tabTitle(i), (l + r) / 2, (top + bottom) / 2, k);
    }

    /** The open blade: its spine with the tab's name, then the tab's rows, fading across a turn. */
    private void drawCurrent(Canvas canvas, int alpha, float k) {
        float p = pos.value;
        int near = Math.round(p);
        float fade = 1 - Math.min(1, Math.abs(p - near) * 2);
        int a = Math.round(alpha * fade);
        Bitmap ring = assets.apply("nxe/guide/ring.png");
        if (ring != null) {
            rect.set(CX0 + 9, CY0 + 6, CX0 + 39, CY0 + 36);
            img.setAlpha(alpha);
            canvas.drawBitmap(ring, null, rect, img);
            img.setAlpha(255);
        }
        text.setColor(withAlpha(0xFFD6D6D6, a));
        spineText(canvas, tabTitle(near), CX0 + SPINE / 2, (CY0 + CY1) / 2, k);
        String[] r = rows[near];
        for (int j = 0; j < r.length; j++) {
            float top = ROW_TOP + j * ROW_PITCH;
            if (j == focus[near]) {
                canvas.save();
                canvas.translate(0, top - ROW_TOP);
                fill.setShader(rowShade);
                fill.setAlpha(a);
                rect.set(ROW_X0, ROW_TOP, ROW_X1, ROW_TOP + ROW_H);
                canvas.drawRoundRect(rect, 4, 4, fill);
                fill.setShader(null);
                canvas.restore();
            }
            text.setTextSize(rowSize);
            text.setTextAlign(Paint.Align.LEFT);
            text.setColor(withAlpha(Color.WHITE, a));
            XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, r[j], ROW_X1 - ROW_X0 - 60), ROW_X0 + 6, top + 31, k);
            if (near == HOME && j == 3 && trayArt != null) {
                rect.set(852, top + 4, 885, top + 37);
                img.setAlpha(a);
                canvas.drawBitmap(trayArt, null, rect, img);
                img.setAlpha(255);
            }
        }
    }

    /** Battery and controller, the gamer picture riding the top edge, the clock. */
    private void drawTop(Canvas canvas, int alpha, float k) {
        img.setAlpha(alpha);
        icon(canvas, "nxe/guide/battery.png", 372, 172, 21);
        icon(canvas, "nxe/guide/controller.png", 416, 172, 21);
        rect.set(612, 145, 660, 193);
        canvas.drawBitmap(Gamer.picture(), null, rect, img);
        img.setAlpha(255);
        text.setTextSize(clockSize);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(withAlpha(Color.WHITE, alpha));
        String time = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date());
        XboxNotice.sharp(canvas, text, time, 905, 191, k);
    }

    private void icon(Canvas canvas, String path, float x, float y, float h) {
        Bitmap b = assets.apply(path);
        if (b == null) return;
        rect.set(x, y, x + h * b.getWidth() / b.getHeight(), y + h);
        canvas.drawBitmap(b, null, rect, img);
    }

    private void drawLegend(Canvas canvas, int alpha, float k) {
        float x = 374;
        x = legend(canvas, k, x, "a", "Select", alpha) + 28;
        x = legend(canvas, k, x, "b", "Back", alpha) + 28;
        x = legend(canvas, k, x, "x", SIGN_OUT, alpha) + 28;
        legend(canvas, k, x, "y", DASHBOARD, alpha);
    }

    private float legend(Canvas canvas, float k, float x, String button, String label, int alpha) {
        Bitmap b = assets.apply("nxe/icons/" + button + ".png");
        if (b != null) {
            rect.set(x, 528, x + 19, 547);
            img.setAlpha(alpha);
            canvas.drawBitmap(b, null, rect, img);
            img.setAlpha(255);
        }
        text.setTextSize(legendSize);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(withAlpha(Color.WHITE, alpha));
        XboxNotice.sharp(canvas, text, label, x + 23, 544, k);
        return x + 23 + text.measureText(label);
    }

    /** Home's blade carries the gamertag, which can change when the real profile comes in. */
    private String tabTitle(int i) { return i == HOME ? Gamer.tag() : tabs[i]; }

    /** A tab's name down its spine, reading top to bottom. */
    private void spineText(Canvas canvas, String s, float cx, float cy, float k) {
        text.setTextSize(spineSize);
        text.setTextAlign(Paint.Align.CENTER);
        canvas.save();
        canvas.rotate(90, cx, cy);
        XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, s, CY1 - CY0 - 70), cx, cy + spineSize * 0.35f, k);
        canvas.restore();
    }

    /**
     * A blade texture stretched over a body rectangle, its shadow round the outside: the left and right
     * thirds keep their shape (the rounded corners), the middle stretches.
     */
    private void drawBlade(Canvas canvas, boolean grey, float l, float t, float r, float b, int alpha) {
        Bitmap tex = assets.apply(grey ? "nxe/guide/blade_grey.png" : "nxe/guide/blade_dark.png");
        if (tex == null) {
            fill.setColor(withAlpha(grey ? 0xFFC1C6CB : 0xFF42505E, alpha));
            rect.set(l, t, r, b);
            canvas.drawRoundRect(rect, 6, 6, fill);
            return;
        }
        float s = (b - t) / TEX_BODY.height();
        float top = t - TEX_BODY.top * s, bottom = b + (tex.getHeight() - TEX_BODY.bottom) * s;
        float left = l - TEX_BODY.left * s, right = r + (tex.getWidth() - TEX_BODY.right) * s;
        float edge = TEX_EDGE * s;
        img.setAlpha(alpha);
        src.set(0, 0, TEX_EDGE, tex.getHeight());
        rect.set(left, top, left + edge, bottom);
        canvas.drawBitmap(tex, src, rect, img);
        src.set(TEX_EDGE, 0, tex.getWidth() - TEX_EDGE, tex.getHeight());
        rect.set(left + edge, top, right - edge, bottom);
        canvas.drawBitmap(tex, src, rect, img);
        src.set(tex.getWidth() - TEX_EDGE, 0, tex.getWidth(), tex.getHeight());
        rect.set(right - edge, top, right, bottom);
        canvas.drawBitmap(tex, src, rect, img);
        img.setAlpha(255);
    }

    private static int withAlpha(int c, int a) {
        int base = Color.alpha(c);
        return (c & 0x00FFFFFF) | (Math.max(0, Math.min(255, base * a / 255)) << 24);
    }
}
