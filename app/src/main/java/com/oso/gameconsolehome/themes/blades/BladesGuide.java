package com.oso.gameconsolehome.themes.blades;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.Colours;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.xbox.Gamer;
import com.oso.gameconsolehome.xbox.XboxNotice;

import java.io.InputStream;
import java.text.DateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * The Xbox Guide of the Blades era in its default grey, after the Guide Home of the Xbox 360 Design Style
 * Guide (November 2007, pp. 51 to 53): a brushed silver blade that slides in from the left over a
 * darkened screen, its tab carrying the ring of light and the gamertag. The blade itself is an image
 * (assets/blades/guide/chrome.webp, made by tools/make_guide_chrome.py from that screenshot); its content,
 * drawn here, is placed as measured on the same screenshot, in a 1280 x 720 space: the gamer card,
 * Community, Private Chat, Personal Settings, the music controls and the Xbox 360 banner. Focus is the
 * Guide's own: white highlights and green glows, never the dashboard's colours.
 */
final class BladesGuide extends View {
    /** What the guide's controls do; the theme carries them out. */
    interface Actions {
        void onFocus();
        /** The gamer card, Messages, Friends, Recent Players or Private Chat (all need Xbox LIVE). */
        void community(String which);
        void personalSettings();
        /** A media key for whatever is playing (KeyEvent.KEYCODE_MEDIA_*), or SHUFFLE or VOLUME. */
        void media(int keyCode);
        void selectMusic();
        void dashboard();
        void switchProfile();
        /** The guide is closing (for its sound). */
        void closing();
    }

    static final int SHUFFLE = -1, VOLUME = -2;
    private static final float W = 1280, H = 720, CHROME_W = 600;
    /** The style guide's Guide text colour: R15 G15 B15 A230. */
    private static final int INK = 0xE60F0F0F;
    /** The Guide's green (its loaders' highlight, R176 G220 B53). */
    private static final int GREEN = 0x00B0DC35;
    /** Where the blade's tab is centred, for the ring of light and the gamertag. */
    private static final float TAB_X = 528;

    /** The guide's controls, row by row, as the d-pad moves through them. */
    private static final String[][] GRID = {
            {"card"},
            {"messages", "friends", "recent"},
            {"chat"},
            {"settings"},
            {"play", "previous", "next", "shuffle", "volume"},
            {"music"},
            {"dashboard"}};

    private final Actions actions;
    private final XboxNotice notices;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path glyph = new Path();
    private final RectF rect = new RectF();
    private final Map<String, Bitmap> assets = new HashMap<>();
    private final Tween slide = new Tween();
    private final Shader glowLine;
    private static final android.graphics.PorterDuffXfermode MULTIPLY =
            new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.MULTIPLY);
    private int row, col;

    BladesGuide(Context c, Actions a, Typeface t, XboxNotice notices) {
        super(c);
        actions = a;
        this.notices = notices;
        text.setTypeface(t);
        line.setStyle(Paint.Style.STROKE);
        glow.setStyle(Paint.Style.STROKE);
        glow.setMaskFilter(new android.graphics.BlurMaskFilter(4, android.graphics.BlurMaskFilter.Blur.NORMAL));
        glowLine = new LinearGradient(0, 0, 1, 0, new int[] {GREEN, 0xC0000000 | GREEN, 0xC0000000 | GREEN, GREEN},
                new float[] {0, 0.25f, 0.75f, 1}, Shader.TileMode.CLAMP);
        slide.set(0);
        setVisibility(GONE);
    }

    boolean isOpen() { return getVisibility() == VISIBLE && slide.to > 0; }

    void open() {
        row = 0;
        col = 0;
        setVisibility(VISIBLE);
        slide.to(1, 300, Tween.EASE);
        invalidate();
    }

    void close() {
        if (slide.to == 0) return;
        actions.closing();
        slide.to(0, 240, new LinearInterpolator());
        invalidate();
    }

    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        if (e.getAction() != KeyEvent.ACTION_DOWN) return isHandled(k);
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP: move(-1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: move(1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: move(0, -1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: move(0, 1); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (e.getRepeatCount() == 0) activate(GRID[row][col]);
                return true;
            case KeyEvent.KEYCODE_BUTTON_Y:
                actions.dashboard();
                return true;
            case KeyEvent.KEYCODE_BUTTON_X:
                if (e.getRepeatCount() == 0) actions.switchProfile();
                return true;
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_BUTTON_MODE:
            case KeyEvent.KEYCODE_GUIDE:
            case KeyEvent.KEYCODE_PROG_YELLOW:
                close();
                return true;
            default:
                return isHandled(k);
        }
    }

    private static boolean isHandled(int k) {
        return k != KeyEvent.KEYCODE_HOME && k != KeyEvent.KEYCODE_VOLUME_UP && k != KeyEvent.KEYCODE_VOLUME_DOWN
                && k != KeyEvent.KEYCODE_VOLUME_MUTE && k != KeyEvent.KEYCODE_POWER;
    }

    private void move(int dr, int dc) {
        int r = Math.max(0, Math.min(GRID.length - 1, row + dr));
        int c;
        if (dr != 0) {
            // keep roughly the same column when moving between rows of different widths
            float at = (col + 0.5f) / GRID[row].length;
            c = Math.min(GRID[r].length - 1, (int) (at * GRID[r].length));
        } else {
            c = Math.max(0, Math.min(GRID[r].length - 1, col + dc));
        }
        if (r == row && c == col) return;
        row = r;
        col = c;
        actions.onFocus();
        invalidate();
    }

    private void activate(String id) {
        switch (id) {
            case "card": case "messages": case "friends": case "recent": case "chat": actions.community(id); break;
            case "settings": actions.personalSettings(); break;
            case "play": actions.media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); break;
            case "previous": actions.media(KeyEvent.KEYCODE_MEDIA_PREVIOUS); break;
            case "next": actions.media(KeyEvent.KEYCODE_MEDIA_NEXT); break;
            case "shuffle": actions.media(SHUFFLE); break;
            case "volume": actions.media(VOLUME); break;
            case "music": actions.selectMusic(); break;
            case "dashboard": actions.dashboard(); break;
            default: break;
        }
    }

    private boolean focused(String id) { return GRID[row][col].equals(id); }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        boolean anim = slide.step(now);
        float s = slide.value;
        if (s <= 0 && slide.to == 0) {
            setVisibility(GONE);
            return;
        }
        // the screen behind dims
        fill.setShader(null);
        fill.setColor(Color.argb(Math.round(0xB8 * Math.min(1, s * 1.36f)), 0, 0, 0));
        canvas.drawRect(0, 0, getWidth(), getHeight(), fill);
        canvas.save();
        canvas.scale(getWidth() / W, getHeight() / H);
        canvas.translate(-CHROME_W * (1 - s), 0);
        drawChrome(canvas);
        drawHome(canvas);
        canvas.restore();
        // over the dimmed copy the blades draw behind it
        canvas.save();
        canvas.scale(getWidth() / W, getHeight() / H);
        anim |= notices.draw(canvas, now, getWidth() / W);
        canvas.restore();
        if (anim) postInvalidateOnAnimation();
        else postInvalidateDelayed(1000);   // the clock
    }

    private void drawChrome(Canvas canvas) {
        Bitmap chrome = asset("guide/chrome.webp");
        if (chrome != null) {
            rect.set(0, 0, CHROME_W, H);
            canvas.drawBitmap(chrome, null, rect, img);
        }
        // the clock on the cap, white over its dark grey
        text.setShadowLayer(2, 0, 1.5f, 0xB0000000);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(25.5f);
        text.setColor(Color.WHITE);
        drawSharp(canvas, DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date()), 472, 86);
        text.clearShadowLayer();
        ringOfLight(canvas, 530, 150);
        // the gamertag down the tab, centred on the same point whatever its length (as measured on both the
        // style guide's screenshot and a photo of the console)
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(27);
        text.setColor(INK);
        canvas.save();
        canvas.rotate(90, TAB_X - 16, 338);
        drawSharp(canvas, Gamer.tag(), TAB_X - 16, 338);
        canvas.restore();
    }

    /**
     * The ring of light on the tab: four quarters round a light centre, the first (player one, top left)
     * lit green, the others grey.
     */
    private void ringOfLight(Canvas canvas, float cx, float cy) {
        rect.set(cx - 11, cy - 11, cx + 11, cy + 11);
        line.setStrokeWidth(3.6f);
        line.setStrokeCap(Paint.Cap.BUTT);
        for (int q = 0; q < 4; q++) {
            line.setColor(q == 0 ? Color.rgb(123, 196, 58) : 0xA0808280);
            canvas.drawArc(rect, 186 + q * 90, 78, false, line);
        }
        line.setStrokeWidth(1);
        line.setColor(0x70FFFFFF);
        rect.inset(-3.5f, -3.5f);
        canvas.drawOval(rect, line);
    }

    private void drawHome(Canvas canvas) {
        // the gamer card
        boolean on = focused("card");
        if (on) raised(canvas, 97, 111, 474, 193, 8); else inset(canvas, 97, 111, 474, 193, 8);
        rect.set(107, 121, 169, 183);
        canvas.drawBitmap(Gamer.picture(), null, rect, img);
        line.setStrokeWidth(2.5f);
        line.setColor(0xB0505250);
        canvas.drawRect(rect, line);
        text.setTextSize(25.5f);
        text.setColor(INK);
        text.setTextAlign(Paint.Align.LEFT);
        Bitmap g = asset("icons/gscore.png");
        float gx = 177;
        if (g != null) {
            rect.set(177, 122, 199, 144);
            canvas.drawBitmap(g, null, rect, img);
            gx = 200;
        }
        drawSharp(canvas, g != null ? "amerscore" : "Gamerscore", gx, 141);
        drawSharp(canvas, "Achievements", 177, 170);
        text.setTextAlign(Paint.Align.RIGHT);
        drawSharp(canvas, Gamer.score(), 464, 141);
        drawSharp(canvas, String.valueOf(Gamer.achievements()), 464, 170);
        if (on) greenGlow(canvas, 97, 111, 474, 193);

        // Community, with its three buttons
        inset(canvas, 97, 202, 474, 282, 8);
        text.setTextAlign(Paint.Align.LEFT);
        drawSharp(canvas, "Community", 113, 225);
        String[] ids = {"messages", "friends", "recent"};
        String[] icons = {"ico_32x_Mail.png", "ico_32x_Friend.png", "ico_32x_Players.png"};
        float[][] xs = {{109, 220}, {231, 341}, {352, 463}};
        for (int i = 0; i < 3; i++) {
            key(canvas, xs[i][0], 236, xs[i][1], 273, focused(ids[i]));
            icon(canvas, icons[i], xs[i][0] + 14, 240, 30);
        }

        // Private Chat, Personal Settings
        engraved(canvas, 107, 467, 290);
        listRow(canvas, "Private Chat", 290, 330, focused("chat"));
        engraved(canvas, 107, 467, 330);
        listRow(canvas, "Personal Settings", 330, 372, focused("settings"));
        engraved(canvas, 107, 467, 372);

        // the music controls: five keys, then Select Music, in one panel; the transport is greyed out
        // while nothing plays
        inset(canvas, 97, 380, 474, 471, 8);
        boolean playing = isMusicPlaying();
        String[] media = {"play", "previous", "next", "shuffle", "volume"};
        float[][] mx = {{107, 183}, {194, 253}, {263, 324}, {333, 394}, {402, 463}};
        for (int i = 0; i < 5; i++) {
            key(canvas, mx[i][0], 389, mx[i][1], 425, focused(media[i]));
            boolean live = playing || i >= 3;
            String id = i == 0 && !playing ? "playOnly" : media[i];
            mediaGlyph(canvas, id, (mx[i][0] + mx[i][1]) / 2, 407, live);
        }
        field(canvas, 106, 433, 466, 463, focused("music"));
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(25.5f);
        text.setColor(INK);
        drawSharp(canvas, "Select Music", 120, 457);

        // the Xbox 360 banner, back to the Dashboard
        banner(canvas, 97, 482, 474, 563, focused("dashboard"));

        // legends (Convection, white with a drop shadow): Y and X on the left, Back and Select on the right
        text.setShadowLayer(2, 0, 1.5f, 0xB0000000);
        text.setColor(Color.WHITE);
        text.setTextSize(24.3f);
        text.setTextAlign(Paint.Align.LEFT);
        pad(canvas, "Y", 118, 600);
        drawSharp(canvas, "Xbox Dashboard", 133, 609);
        pad(canvas, "X", 104, 628);
        drawSharp(canvas, "Switch Profile", 119, 636);
        text.setTextAlign(Paint.Align.RIGHT);
        drawSharp(canvas, "Back", 430, 609);
        pad(canvas, "B", 444, 600);
        drawSharp(canvas, "Select", 442, 636);
        pad(canvas, "A", 457, 628);
        text.clearShadowLayer();
    }

    private boolean isMusicPlaying() {
        android.media.AudioManager am = getContext().getSystemService(android.media.AudioManager.class);
        return am != null && am.isMusicActive();
    }

    /** A recessed panel: a darker rim with a light line under it, over a faintly lighter fill. */
    private void inset(Canvas c, float l, float t, float r, float b, float rad) {
        rect.set(l, t, r, b);
        fill.setShader(null);
        fill.setColor(0x10FFFFFF);
        c.drawRoundRect(rect, rad, rad, fill);
        line.setStrokeWidth(3);
        line.setColor(0x48000000);
        c.drawRoundRect(rect, rad, rad, line);
        rect.inset(2, 2);
        rect.offset(0, 1);
        line.setStrokeWidth(1.4f);
        line.setColor(0x60FFFFFF);
        c.drawRoundRect(rect, rad - 2, rad - 2, line);
    }

    /** A focused panel: bright silver glass, lightest across its middle, with a white rim. */
    private void raised(Canvas c, float l, float t, float r, float b, float rad) {
        rect.set(l, t, r, b);
        fill.setShader(new LinearGradient(l, 0, r, 0,
                new int[] {Color.rgb(194, 194, 194), Color.rgb(222, 222, 222), Color.rgb(238, 238, 238),
                        Color.rgb(212, 212, 212), Color.rgb(182, 182, 182)},
                new float[] {0, 0.3f, 0.55f, 0.82f, 1}, Shader.TileMode.CLAMP));
        c.drawRoundRect(rect, rad, rad, fill);
        fill.setShader(new LinearGradient(0, t, 0, b, new int[] {0x50FFFFFF, 0x00FFFFFF, 0x00000000, 0x22000000},
                new float[] {0, 0.45f, 0.7f, 1}, Shader.TileMode.CLAMP));
        c.drawRoundRect(rect, rad, rad, fill);
        fill.setShader(null);
        line.setStrokeWidth(2);
        line.setColor(0x80606260);
        c.drawRoundRect(rect, rad, rad, line);
        rect.inset(1.5f, 1.5f);
        line.setStrokeWidth(1.2f);
        line.setColor(0xC0FFFFFF);
        c.drawRoundRect(rect, rad - 1.5f, rad - 1.5f, line);
    }

    /** The Guide's focus glow: soft green lines just outside a focused item's top and bottom. */
    private void greenGlow(Canvas c, float l, float t, float r, float b) {
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(r - l, 1);
        m.postTranslate(l, 0);
        glowLine.setLocalMatrix(m);
        glow.setShader(glowLine);
        glow.setStrokeWidth(4);
        c.drawLine(l + 10, t - 3.5f, r - 10, t - 3.5f, glow);
        c.drawLine(l + 10, b + 3.5f, r - 10, b + 3.5f, glow);
        glow.setShader(null);
    }

    /** An engraved divider: a dark line over a light one. */
    private void engraved(Canvas canvas, float l, float r, float y) {
        line.setStrokeWidth(1.4f);
        line.setColor(0x58000000);
        canvas.drawLine(l, y - 0.7f, r, y - 0.7f, line);
        line.setColor(0x90FFFFFF);
        canvas.drawLine(l, y + 0.8f, r, y + 0.8f, line);
    }

    /** A list row (Private Chat, Personal Settings); focused, it stands out as glass with the green glow. */
    private void listRow(Canvas canvas, String label, float t, float b, boolean on) {
        if (on) {
            raised(canvas, 99, t + 1, 472, b - 1, 5);
            greenGlow(canvas, 99, t + 1, 472, b - 1);
        }
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(25.5f);
        text.setColor(INK);
        // focused text moves two pixels left, as if scaled up (style guide, Flex buttons)
        drawSharp(canvas, label, on ? 111 : 113, (t + b) / 2 + 9);
    }

    /** A raised glass key, lighter at its top edge and darker at its foot; focused, bright with a glow. */
    private void key(Canvas canvas, float l, float t, float r, float b, boolean on) {
        rect.set(l, t, r, b);
        int top = on ? Color.rgb(250, 250, 250) : Color.rgb(196, 196, 196);
        int bottom = on ? Color.rgb(214, 214, 214) : Color.rgb(160, 160, 160);
        fill.setShader(new LinearGradient(0, t, 0, b, new int[] {top, Colours.blend(top, bottom, 0.4f), bottom},
                new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, 6, 6, fill);
        fill.setShader(null);
        line.setStrokeWidth(1.6f);
        line.setColor(0x90505250);
        canvas.drawRoundRect(rect, 6, 6, line);
        rect.inset(1.5f, 1.5f);
        line.setStrokeWidth(1.2f);
        line.setColor(0xA0FFFFFF);
        canvas.drawRoundRect(rect, 5, 5, line);
        if (on) {
            glow.setShader(null);
            glow.setColor(0xB0000000 | GREEN);
            glow.setStrokeWidth(3);
            rect.set(l - 2, t - 2, r + 2, b + 2);
            canvas.drawRoundRect(rect, 7, 7, glow);
        }
    }

    /** The Select Music field: recessed, with a dark rim; focused, raised glass. */
    private void field(Canvas canvas, float l, float t, float r, float b, boolean on) {
        if (on) {
            raised(canvas, l, t, r, b, 7);
            greenGlow(canvas, l, t, r, b);
            return;
        }
        rect.set(l, t, r, b);
        fill.setShader(null);
        fill.setColor(0x18FFFFFF);
        canvas.drawRoundRect(rect, 7, 7, fill);
        line.setStrokeWidth(1.8f);
        line.setColor(0x80404240);
        canvas.drawRoundRect(rect, 7, 7, line);
        rect.inset(1.6f, 1.6f);
        rect.offset(0, 0.8f);
        line.setStrokeWidth(1.2f);
        line.setColor(0x70FFFFFF);
        canvas.drawRoundRect(rect, 6, 6, line);
    }

    /** The Xbox 360 banner: white glass in a recessed frame, its edges shaded; focused, a green glow. */
    private void banner(Canvas canvas, float l, float t, float r, float b, boolean on) {
        inset(canvas, l, t, r, b, 8);
        rect.set(l + 5, t + 5, r - 5, b - 5);
        fill.setShader(new LinearGradient(l, 0, r, 0,
                new int[] {Color.rgb(226, 226, 226), Color.rgb(246, 246, 246), Color.rgb(252, 252, 252),
                        Color.rgb(246, 246, 246), Color.rgb(224, 224, 224)},
                new float[] {0, 0.2f, 0.55f, 0.85f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, 6, 6, fill);
        fill.setShader(new LinearGradient(0, t, 0, b, new int[] {0x34000000, 0x00000000, 0x00000000, 0x2C000000},
                new float[] {0, 0.12f, 0.82f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, 6, 6, fill);
        fill.setShader(null);
        // the logo on its own white, multiplied in, so its colours stay exact on the glass
        Bitmap logo = asset("icons/logo_xbox360_lockup.png");
        if (logo != null) {
            float lw = 274, lh = lw * logo.getHeight() / logo.getWidth();
            rect.set(279 - lw / 2, 523 - lh / 2, 279 + lw / 2, 523 + lh / 2);
            img.setXfermode(MULTIPLY);
            canvas.drawBitmap(logo, null, rect, img);
            img.setXfermode(null);
        }
        if (on) greenGlow(canvas, l, t, r, b);
    }

    /** A white Guide icon (with its dark drop shadow, in the artwork). */
    private void icon(Canvas canvas, String name, float x, float y, float size) {
        Bitmap ic = asset("icons/" + name);
        if (ic == null) return;
        rect.set(x, y, x + size, y + size);
        canvas.drawBitmap(ic, null, rect, img);
    }

    /** The transport glyphs, white with a dark shadow, as the Guide's icons; pale when inactive. */
    private void mediaGlyph(Canvas canvas, String id, float cx, float cy, boolean live) {
        canvas.save();
        canvas.translate(0, 1.5f);
        drawGlyph(canvas, id, cx, cy, live ? 0x90000000 : 0x30000000);
        canvas.restore();
        drawGlyph(canvas, id, cx, cy, live ? 0xFFFFFFFF : 0xA0E8E8E8);
    }

    private void drawGlyph(Canvas canvas, String id, float cx, float cy, int color) {
        fill.setShader(null);
        fill.setColor(color);
        line.setColor(color);
        line.setStrokeWidth(2.4f);
        glyph.reset();
        switch (id) {
            case "playOnly":
                tri(cx - 5, cy, 8, true);
                canvas.drawPath(glyph, fill);
                break;
            case "play":
                tri(cx - 9, cy, 8, true);
                canvas.drawPath(glyph, fill);
                canvas.drawRect(cx + 2, cy - 7, cx + 5, cy + 7, fill);
                canvas.drawRect(cx + 7, cy - 7, cx + 10, cy + 7, fill);
                break;
            case "previous":
                tri(cx + 6, cy, 8, false);
                canvas.drawPath(glyph, fill);
                canvas.drawRect(cx - 7, cy - 7, cx - 4, cy + 7, fill);
                break;
            case "next":
                tri(cx - 6, cy, 8, true);
                canvas.drawPath(glyph, fill);
                canvas.drawRect(cx + 4, cy - 7, cx + 7, cy + 7, fill);
                break;
            case "shuffle":   // an arrow up and an arrow down, side by side
                canvas.drawLine(cx - 4, cy + 7, cx - 4, cy - 3, line);
                glyph.moveTo(cx - 9, cy - 2);
                glyph.lineTo(cx - 4, cy - 8);
                glyph.lineTo(cx + 1, cy - 2);
                glyph.close();
                canvas.drawLine(cx + 5, cy - 7, cx + 5, cy + 3, line);
                glyph.moveTo(cx, cy + 2);
                glyph.lineTo(cx + 5, cy + 8);
                glyph.lineTo(cx + 10, cy + 2);
                glyph.close();
                canvas.drawPath(glyph, fill);
                break;
            default:   // volume: a speaker and two waves
                glyph.moveTo(cx - 10, cy - 4);
                glyph.lineTo(cx - 5, cy - 4);
                glyph.lineTo(cx + 1, cy - 9);
                glyph.lineTo(cx + 1, cy + 9);
                glyph.lineTo(cx - 5, cy + 4);
                glyph.lineTo(cx - 10, cy + 4);
                glyph.close();
                canvas.drawPath(glyph, fill);
                rect.set(cx - 2, cy - 6, cx + 8, cy + 6);
                canvas.drawArc(rect, -50, 100, false, line);
                rect.set(cx - 2, cy - 10, cx + 12, cy + 10);
                canvas.drawArc(rect, -50, 100, false, line);
                break;
        }
    }

    private void tri(float x, float cy, float w, boolean right) {
        glyph.moveTo(x, cy - w);
        glyph.lineTo(right ? x + w : x - w, cy);
        glyph.lineTo(x, cy + w);
        glyph.close();
    }

    /** A controller button glyph. */
    private void pad(Canvas canvas, String letter, float cx, float cy) {
        Bitmap orb = asset("icons/" + letter + "-Button.png");
        if (orb != null) {
            rect.set(cx - 12, cy - 12, cx + 12, cy + 12);
            canvas.drawBitmap(orb, null, rect, img);
        }
        int keep = text.getColor();
        float size = text.getTextSize();
        Paint.Align align = text.getTextAlign();
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(16);
        text.setFakeBoldText(true);
        text.setColor(Color.WHITE);
        drawSharp(canvas, letter, cx, cy + 5.5f);
        text.setFakeBoldText(false);
        text.setTextSize(size);
        text.setColor(keep);
        text.setTextAlign(align);
    }

    /** Text at the screen's own pixel size (see BladesView.drawSharp). */
    private void drawSharp(Canvas canvas, String s, float x, float y) {
        float k = getWidth() / W;
        float size = text.getTextSize();
        canvas.save();
        canvas.scale(1 / k, 1 / k, x, y);
        text.setTextSize(size * k);
        canvas.drawText(s, x, y, text);
        text.setTextSize(size);
        canvas.restore();
    }

    private Bitmap asset(String path) {
        if (assets.containsKey(path)) return assets.get(path);
        Bitmap b;
        try (InputStream in = getContext().getAssets().open("blades/" + path)) {
            b = BitmapFactory.decodeStream(in);
        } catch (Exception e) {
            b = null;
        }
        assets.put(path, b);
        return b;
    }
}
