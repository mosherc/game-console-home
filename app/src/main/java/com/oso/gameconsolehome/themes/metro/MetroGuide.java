package com.oso.gameconsolehome.themes.metro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.xbox.Gamer;
import com.oso.gameconsolehome.xbox.XboxNotice;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The Xbox Guide of the 2011 dashboard: one flat panel of four tabs side by side (Games & Apps, the
 * gamer's own Home tab, Media, Settings). The open tab shows its name down a light spine and its list
 * beside it; the others are slate strips either side. Measured on a 1920 x 1080 capture of the console
 * (copetti.org), drawn here in 1280 x 720.
 */
final class MetroGuide extends View {
    interface Actions {
        void onMove();

        void onTab();

        /** A row was chosen: its tab and its label. */
        void onSelect(String tab, String row);

        void onClose();
    }

    /** A row: its label, the count shown at its right (or null), and the icon after it (or null). */
    private static final class Row {
        final String label, icon;
        /** Read as it's drawn, so the real profile's counts show as soon as they're in. */
        final java.util.function.Supplier<String> count;

        Row(String label, java.util.function.Supplier<String> count, String icon) {
            this.label = label;
            this.count = count;
            this.icon = icon;
        }
    }

    static final String GAMES = "Games & Apps", HOME = "Home", MEDIA = "Media", SETTINGS = "Settings";
    private static final String[] TABS = {GAMES, HOME, MEDIA, SETTINGS};
    private static final Row[][] ROWS = {
            {new Row("Achievements", null, null), new Row("Awards", null, null), new Row("Recently Played", null, null),
                    new Row("My Games & Apps", null, "controller"), new Row("Redeem Code", null, null)},
            {new Row("Xbox Home", null, null), new Row("Friends", () -> String.valueOf(Gamer.friendsOnline()), "friends"), new Row("Party", () -> "0", "party"),
                    new Row("Messages", () -> String.valueOf(Gamer.messages()), "mail"), new Row("Beacons & Activity", null, null), new Row("Chat", null, "chat"),
                    new Row("Open Tray", null, "tray")},
            {new Row("Select Music", null, "music"), new Row("Music Player", null, null), new Row("Video Player", null, "video"),
                    new Row("Picture Viewer", null, null), new Row("Windows Media Center", null, null)},
            {new Row("Profile", null, null), new Row("Preferences", null, null), new Row("System Settings", null, null),
                    new Row("Family Settings", null, null), new Row("Turn Off Console", null, null)}};

    private static final float W = 1280, H = 720, K = 1 / 1.5f;
    /** The panel, its rows and spines (the capture's pixels over 1.5). */
    private static final float LEFT = 480 * K, RIGHT = 1505 * K, TOP = 303 * K, BOTTOM = 776 * K;
    private static final float STRIP = 66 * K, SPINE = 94 * K, SEAM = 2 * K, ROW = 63 * K;
    private static final int SLATE = Color.rgb(80, 92, 104), SLATE_SEAM = Color.rgb(70, 81, 92);
    private static final int SPINE_FILL = Color.rgb(168, 171, 176), INK = Color.rgb(38, 41, 46);
    private static final int GREEN = Color.rgb(16, 124, 15), SEPARATOR = Color.rgb(188, 192, 192);

    private final Actions actions;
    private final MetroView icons;
    private final Typeface face;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF rect = new RectF();
    /** The list's light grey, a little darker toward the foot. */
    private final Shader listFill = new LinearGradient(0, TOP, 0, BOTTOM, Color.rgb(208, 212, 212), Color.rgb(184, 188, 190),
            Shader.TileMode.CLAMP);
    private final float rowSize, headSize, clockSize, spineSize;
    private final Tween shown = new Tween();
    private final Tween slide = new Tween();
    private final int[] focus = {0, 0, 0, 0};
    private int tab = 1;
    private boolean open;
    private final SimpleDateFormat clock = new SimpleDateFormat("h:mm a", Locale.US);

    MetroGuide(Context c, Actions actions, MetroView view, Typeface face) {
        super(c);
        this.actions = actions;
        this.icons = view;
        this.face = face;
        text.setTypeface(face);
        line.setStyle(Paint.Style.STROKE);
        dark.setColorFilter(new PorterDuffColorFilter(Color.rgb(20, 22, 26), PorterDuff.Mode.SRC_IN));
        rowSize = fit("Friends", 124 * K);
        headSize = fit("Xbox Guide", 198 * K);
        clockSize = fit("5:10 PM", 140 * K);
        spineSize = fit("Games & Apps", 227 * K);
        shown.set(0);
        slide.set(tab);
        setVisibility(GONE);
    }

    private float fit(String sample, float width) {
        text.setTextSize(100);
        return 100 * width / text.measureText(sample);
    }

    boolean isOpen() { return open; }

    /** Opens on the gamer's Home tab, on Xbox Home, as the console's does. */
    void open() {
        open = true;
        tab = 1;
        focus[1] = 0;
        slide.set(tab);
        setVisibility(VISIBLE);
        shown.to(1, 180, Tween.EASE);
        invalidate();
    }

    void close() {
        if (!open) return;
        open = false;
        actions.onClose();
        shown.to(0, 160, Tween.EASE);
        invalidate();
    }

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (focus[tab] > 0) {
                    focus[tab]--;
                    actions.onMove();
                    invalidate();
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (focus[tab] < ROWS[tab].length - 1) {
                    focus[tab]++;
                    actions.onMove();
                    invalidate();
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_BUTTON_L1:
                return switchTab(-1);
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_BUTTON_R1:
                return switchTab(1);
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_BUTTON_A:
                if (e.getRepeatCount() == 0) actions.onSelect(TABS[tab], ROWS[tab][focus[tab]].label);
                return true;
            case KeyEvent.KEYCODE_BUTTON_Y:
                actions.onSelect(HOME, "Xbox Home");
                return true;
            case KeyEvent.KEYCODE_BUTTON_X:
                actions.onSelect(HOME, "Sign Out");
                return true;
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_BUTTON_MODE: case KeyEvent.KEYCODE_GUIDE: case KeyEvent.KEYCODE_PROG_YELLOW:
                if (e.getRepeatCount() == 0) close();
                return true;
            default:
                return true;
        }
    }

    private boolean switchTab(int d) {
        int to = tab + d;
        if (to < 0 || to >= TABS.length) return true;
        tab = to;
        slide.to(tab, 260, Tween.EASE);
        actions.onTab();
        invalidate();
        return true;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        boolean anim = shown.step(now) | slide.step(now);
        float a = shown.value;
        if (a <= 0.001f && !open) {
            setVisibility(GONE);
            return;
        }
        float k = getWidth() / W;
        canvas.save();
        canvas.scale(k, getHeight() / H);
        // the dashboard behind, darkened
        fill.setColor(Color.argb(Math.round(215 * a), 0, 0, 0));
        canvas.drawRect(0, 0, W, H, fill);
        int alpha = Math.round(255 * a);
        float s = 0.96f + 0.04f * a;
        canvas.scale(s, s, (LEFT + RIGHT) / 2, (TOP + BOTTOM) / 2);
        drawHeader(canvas, k, alpha);
        drawPanel(canvas, k, alpha);
        drawLegend(canvas, k, alpha);
        canvas.restore();
        if (anim) postInvalidateOnAnimation();
    }

    private void drawHeader(Canvas canvas, float k, int alpha) {
        text.setTextSize(headSize);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(withAlpha(Color.WHITE, alpha));
        XboxNotice.sharp(canvas, text, "Xbox Guide", 548 * K, 272 * K, k);
        rect.set(924 * K, 222 * K, 995 * K, 292 * K);
        img.setAlpha(alpha);
        canvas.drawBitmap(Gamer.picture(), null, rect, img);
        text.setTextSize(clockSize);
        text.setTextAlign(Paint.Align.RIGHT);
        XboxNotice.sharp(canvas, text, clock.format(new Date()), 1370 * K, 291 * K, k);
        // the ring of light, player one's quarter lit
        float cx = 1351 * K, cy = 238 * K, r = 11;
        line.setStrokeWidth(2.4f);
        line.setColor(withAlpha(Color.rgb(150, 150, 150), alpha));
        canvas.drawArc(cx - r, cy - r, cx + r, cy + r, -60, 300, false, line);
        line.setColor(withAlpha(Color.rgb(120, 200, 40), alpha));
        canvas.drawArc(cx - r, cy - r, cx + r, cy + r, -150, 85, false, line);
        // the controller's battery
        float bx = 1268 * K, by = 230 * K;
        line.setStrokeWidth(1.6f);
        line.setColor(withAlpha(Color.WHITE, alpha));
        rect.set(bx, by, bx + 26, by + 12);
        canvas.drawRect(rect, line);
        fill.setColor(withAlpha(Color.WHITE, alpha));
        canvas.drawRect(bx + 26, by + 3.5f, bx + 28, by + 8.5f, fill);
        for (int i = 0; i < 4; i++) canvas.drawRect(bx + 2.5f + i * 5.6f, by + 2.5f, bx + 6.5f + i * 5.6f, by + 9.5f, fill);
    }

    /**
     * The tabs are blades stacked left to right, each the full width of a spine and a list, each lying
     * on the one before it. Tabs up to the open one sit at the left, showing only their spines; the rest
     * wait at the right. Switching slides the next blade across over the open one, or back off it.
     */
    private void drawPanel(Canvas canvas, float k, int alpha) {
        float listW = RIGHT - LEFT - (TABS.length - 1) * STRIP - SPINE;
        float t = slide.value;
        canvas.save();
        canvas.clipRect(LEFT, TOP, RIGHT, BOTTOM);
        for (int i = 0; i < TABS.length; i++) {
            float left = LEFT + i * STRIP, right = RIGHT - (TABS.length - i) * STRIP;
            float x = right + (left - right) * Math.max(0, Math.min(1, t - i + 1));
            drawBlade(canvas, k, alpha, i, x, listW, Math.max(0, 1 - Math.abs(i - t)));
        }
        canvas.restore();
    }

    private void drawBlade(Canvas canvas, float k, int alpha, int i, float x, float listW, float openness) {
        if (x >= RIGHT) return;
        // a soft shadow on the blade beneath, then the spine: slate while folded, light grey while open
        if (i > 0) {
            fill.setColor(withAlpha(0x40000000, alpha));
            canvas.drawRect(x - 3, TOP, x, BOTTOM, fill);
        }
        fill.setColor(withAlpha(blend(SLATE, SPINE_FILL, openness), alpha));
        canvas.drawRect(x, TOP, x + SPINE, BOTTOM, fill);
        fill.setColor(withAlpha(SLATE_SEAM, Math.round(alpha * (1 - openness))));
        canvas.drawRect(x, TOP, x + SEAM, BOTTOM, fill);
        // its name, down the spine (the Home tab's is the gamertag), centred in what shows of it
        String name = i == 1 ? Gamer.tag() : TABS[i];
        text.setTextSize(spineSize);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(withAlpha(blend(Color.rgb(222, 226, 230), Color.rgb(70, 80, 90), openness), alpha));
        float shown = STRIP + (SPINE - STRIP) * openness;
        canvas.save();
        float tx = x + shown / 2 - spineSize * 0.36f, ty = TOP + 18;
        canvas.rotate(90, tx, ty);
        XboxNotice.sharp(canvas, text, name, tx, ty, k);
        canvas.restore();
        drawList(canvas, k, alpha, i, x + SPINE, listW);
    }

    private void drawList(Canvas canvas, float k, int alpha, int i, float x, float w) {
        fill.setShader(listFill);
        fill.setAlpha(alpha);
        canvas.drawRect(x, TOP, x + w, BOTTOM, fill);
        fill.setShader(null);
        Row[] rows = ROWS[i];
        for (int r = 0; r < rows.length; r++) {
            float y = TOP + r * ROW;
            boolean on = r == focus[i];
            if (on) {
                fill.setColor(withAlpha(GREEN, alpha));
                canvas.drawRect(x, y + (r == 0 ? 1 : 0), x + w, y + ROW - 1, fill);
            } else {
                fill.setColor(withAlpha(SEPARATOR, alpha));
                canvas.drawRect(x, y + ROW - 1.4f, x + w, y + ROW, fill);
            }
            int ink = on ? Color.WHITE : INK;
            text.setTextSize(rowSize);
            text.setTextAlign(Paint.Align.LEFT);
            text.setColor(withAlpha(ink, alpha));
            float base = y + ROW / 2 + rowSize * 0.34f;
            XboxNotice.sharp(canvas, text, rows[r].label, x + 23 * K, base, k);
            float ix = x + w - 14 * K - 30 * K;
            Bitmap icon = rows[r].icon != null ? icon(rows[r].icon) : null;
            if (icon != null) {
                float box = 30 * K, sc = Math.min(box / icon.getWidth(), box / icon.getHeight());
                float iw = icon.getWidth() * sc, ih = icon.getHeight() * sc;
                rect.set(ix + (box - iw) / 2, y + (ROW - ih) / 2, ix + (box + iw) / 2, y + (ROW + ih) / 2);
                Paint p = on ? img : dark;
                p.setAlpha(alpha);
                canvas.drawBitmap(icon, null, rect, p);
            }
            if (rows[r].count != null) {
                text.setTextAlign(Paint.Align.RIGHT);
                XboxNotice.sharp(canvas, text, rows[r].count.get(), x + w - 72 * K, base, k);
            }
        }
    }

    private Bitmap icon(String name) {
        Bitmap b = icons.asset("metro/icons/" + name + ".png");
        return b;
    }

    /** A Select, B Back, X Sign Out, Y Xbox Home, under the panel. */
    private void drawLegend(Canvas canvas, float k, int alpha) {
        float x = 548 * K, cy = 809 * K;
        String[][] items = {{"A", "Select"}, {"B", "Back"}, {"X", "Sign Out"}, {"Y", "Xbox Home"}};
        int[] colours = {Color.rgb(96, 176, 44), Color.rgb(210, 50, 40), Color.rgb(40, 110, 210), Color.rgb(230, 170, 30)};
        for (int i = 0; i < items.length; i++) {
            float r = 10;
            fill.setColor(withAlpha(colours[i], alpha));
            canvas.drawCircle(x + r, cy, r, fill);
            text.setTypeface(Typeface.create(face, Typeface.BOLD));
            text.setTextSize(13.5f);
            text.setTextAlign(Paint.Align.CENTER);
            text.setColor(withAlpha(Color.WHITE, alpha));
            XboxNotice.sharp(canvas, text, items[i][0], x + r, cy + 5, k);
            text.setTypeface(face);
            text.setTextSize(rowSize * 0.94f);
            text.setTextAlign(Paint.Align.LEFT);
            text.setColor(withAlpha(Color.rgb(222, 222, 222), alpha));
            float tx = x + 2 * r + 7;
            XboxNotice.sharp(canvas, text, items[i][1], tx, cy + 7, k);
            x = tx + text.measureText(items[i][1]) + 16;
        }
    }

    private static int blend(int a, int b, float f) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * f),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * f),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }

    private static int withAlpha(int c, int a) {
        return (c & 0x00FFFFFF) | (Math.max(0, Math.min(255, Color.alpha(c) * a / 255)) << 24);
    }
}
