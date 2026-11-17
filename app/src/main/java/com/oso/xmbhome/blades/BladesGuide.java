package com.oso.xmbhome.blades;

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

import com.oso.xmbhome.core.Tween;

import java.io.InputStream;
import java.text.DateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * The Xbox Guide of the Blades era, in its default grey: a silver blade that slides in from the left
 * over a darkened screen (its outline after DashX360's BladesGuideChrome). Its content follows the
 * original dashboard's signed-in, offline guide (MainMenuSignedIn) as measured from a photo of the real
 * one, in the 1280 x 720 of that photo: the gamer card, "Not connected to Xbox LIVE" with Connect to Xbox
 * LIVE, Personal Settings, the media controls, and the Xbox 360 banner back to the Dashboard.
 */
final class BladesGuide extends View {
    /** What the guide's controls do; the theme carries them out. */
    interface Actions {
        void onFocus();
        /** Connect to Xbox LIVE (there is no LIVE here). */
        void community(String which);
        void personalSettings();
        /** A media key for whatever is playing (KeyEvent.KEYCODE_MEDIA_*), or SHUFFLE or VOLUME. */
        void media(int keyCode);
        void selectMusic();
        void dashboard();
        /** The guide is closing (for its sound). */
        void closing();
    }

    static final int SHUFFLE = -1, VOLUME = -2;
    private static final float W = 1280, H = 720, SHELL = 560;
    // DashX360's guide in the silver of the real Blades guide, where DashX360 uses gold
    private static final int INK = Color.rgb(36, 38, 36);
    private static final int CLOCK = Color.rgb(246, 247, 244);

    /** The guide's controls, row by row, as the d-pad moves through them. */
    private static final String[][] GRID = {
            {"live"},
            {"settings"},
            {"play", "previous", "stop", "next", "shuffle", "volume"},
            {"music"},
            {"dashboard"}};

    private final Actions actions;
    private final Typeface font;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path body = new Path(), cap = new Path(), edge = new Path(), glyph = new Path();
    private final RectF rect = new RectF();
    private final android.graphics.Rect src = new android.graphics.Rect();
    private final Shader silver, capShade, focusShade, toolShade;
    private final Map<String, Bitmap> assets = new HashMap<>();
    private final Tween slide = new Tween();
    private int row, col;
    private Bitmap gamerpic;
    private String gamertag = "", gamerscore = "0";

    BladesGuide(Context c, Actions a, Typeface t) {
        super(c);
        actions = a;
        font = t;
        text.setTypeface(font);
        line.setStyle(Paint.Style.STROKE);
        silver = new LinearGradient(0, 0, SHELL, 0, new int[] {Color.rgb(198, 201, 196), Color.rgb(228, 230, 226), Color.rgb(182, 185, 180)},
                new float[] {0, 0.6f, 1}, Shader.TileMode.CLAMP);
        capShade = new LinearGradient(0, 0, 0, 95, new int[] {Color.rgb(122, 126, 120), Color.rgb(160, 164, 158), Color.rgb(192, 195, 189)},
                new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP);
        focusShade = new LinearGradient(0, 0, 371, 0, new int[] {0xFFFFFFFF, 0xC8F4F5F2, 0x10FFFFFF},
                new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP);
        toolShade = new LinearGradient(0, 0, 0, 34, new int[] {0x80FFFFFF, 0x20FFFFFF, 0x40707470},
                new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP);
        float w = SHELL;
        body.moveTo(0, 0);
        body.lineTo(w - 16, 0);
        body.lineTo(w - 29, 86);
        body.quadTo(w - 10, 83, w - 10, 98);
        body.lineTo(w - 24, 462);
        body.quadTo(w - 22, 482, w - 38, 517);
        body.quadTo(w - 60, 550, w - 16, 720);
        body.lineTo(0, 720);
        body.close();
        cap.moveTo(0, 0);
        cap.lineTo(w - 39, 0);
        cap.lineTo(w - 55, 76);
        cap.quadTo(w - 57, 95, w - 88, 95);
        cap.lineTo(0, 95);
        cap.close();
        edge.moveTo(w - 31, 0);
        edge.lineTo(w - 45, 84);
        edge.quadTo(w - 67, 250, w - 61, 464);
        edge.quadTo(w - 60, 507, w - 56, 552);
        edge.quadTo(w - 48, 638, w - 31, 720);
        slide.set(0);
        setVisibility(GONE);
    }

    void setPlayer(String tag, String score, Bitmap pic) {
        gamertag = tag;
        gamerscore = score;
        gamerpic = pic;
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
            case "live": actions.community(id); break;
            case "settings": actions.personalSettings(); break;
            case "play": actions.media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); break;
            case "previous": actions.media(KeyEvent.KEYCODE_MEDIA_PREVIOUS); break;
            case "stop": actions.media(KeyEvent.KEYCODE_MEDIA_STOP); break;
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
        float k = getWidth() / W;
        // the screen behind dims
        fill.setColor(Color.argb(Math.round(0xB8 * Math.min(1, s * 1.36f)), 0, 0, 0));
        canvas.drawRect(0, 0, getWidth(), getHeight(), fill);
        canvas.save();
        canvas.scale(k, getHeight() / H);
        canvas.translate(-SHELL * (1 - s), 0);
        drawChrome(canvas);
        drawHome(canvas);
        canvas.restore();
        if (anim) postInvalidateOnAnimation();
        else postInvalidateDelayed(1000);   // the clock
    }

    private void drawChrome(Canvas canvas) {
        fill.setShader(silver);
        fill.setAlpha(255);
        canvas.drawPath(body, fill);
        fill.setShader(null);
        canvas.save();
        canvas.clipPath(body);
        fill.setShader(capShade);
        fill.setAlpha(255);
        canvas.drawPath(cap, fill);
        canvas.save();
        canvas.translate(0, 574);
        canvas.drawRect(0, 0, SHELL, 146, fill);
        canvas.restore();
        fill.setShader(null);
        line.setStrokeWidth(2);
        line.setColor(Color.rgb(238, 240, 236));
        canvas.drawPath(cap, line);
        line.setColor(Color.rgb(232, 234, 230));
        canvas.drawLine(0, 574, SHELL - 57, 574, line);
        canvas.restore();
        line.setStrokeWidth(3);
        line.setColor(Color.rgb(72, 75, 70));
        canvas.drawPath(body, line);
        line.setColor(Color.rgb(246, 247, 244));
        canvas.drawPath(edge, line);
        canvas.save();
        canvas.translate(-5, 0);
        line.setColor(Color.rgb(104, 107, 102));
        canvas.drawPath(edge, line);
        canvas.restore();

        // the clock in the cap, the ring of light and the gamertag down the tab
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(25);
        text.setColor(CLOCK);
        drawSharp(canvas, DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date()), SHELL - 88, 85);
        ringOfLight(canvas, SHELL - 31, 150);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(24);
        text.setFakeBoldText(true);
        text.setColor(INK);
        canvas.save();
        canvas.rotate(90, SHELL - 42, 262);
        drawSharp(canvas, gamertag, SHELL - 42, 262);
        canvas.restore();
        text.setFakeBoldText(false);
    }

    /**
     * The controller's ring of light, as the guide's tab shows it: four quarters, the first (player one,
     * top left) lit green, the others dim.
     */
    private void ringOfLight(Canvas canvas, float cx, float cy) {
        rect.set(cx - 12, cy - 12, cx + 12, cy + 12);
        line.setStrokeWidth(3.6f);
        line.setStrokeCap(Paint.Cap.BUTT);
        for (int q = 0; q < 4; q++) {
            line.setColor(q == 0 ? 0xFF62C43A : 0x806A6C68);
            canvas.drawArc(rect, 186 + q * 90, 78, false, line);
        }
        line.setStrokeWidth(1);
        line.setColor(0x60FFFFFF);
        rect.inset(-3.5f, -3.5f);
        canvas.drawOval(rect, line);
    }

    /** The guide's panels: a rounded frame (a dark line with a light one inside it) over a pale fill. */
    private void panel(Canvas c, float l, float t, float r, float b, int fillColor) {
        rect.set(l, t, r, b);
        if (fillColor != 0) {
            fill.setColor(fillColor);
            c.drawRoundRect(rect, 7, 7, fill);
        }
        line.setStrokeWidth(2);
        line.setColor(0xB0626561);
        c.drawRoundRect(rect, 7, 7, line);
        rect.inset(1.6f, 1.6f);
        line.setStrokeWidth(1.2f);
        line.setColor(0x80FFFFFF);
        c.drawRoundRect(rect, 5.5f, 5.5f, line);
    }

    private void drawHome(Canvas canvas) {
        text.setShadowLayer(1.2f, 0, 1, 0x70FFFFFF);
        // gamer card
        panel(canvas, 97, 111, 474, 192, 0x30FFFFFF);
        rect.set(108, 121, 168, 181);
        if (gamerpic != null) canvas.drawBitmap(gamerpic, null, rect, img);
        line.setStrokeWidth(2);
        line.setColor(0xA04A4C48);
        canvas.drawRect(rect, line);
        text.setTextSize(25);
        text.setColor(INK);
        text.setTextAlign(Paint.Align.LEFT);
        Bitmap g = asset("icons/gscore.png");
        float gx = 180;
        if (g != null) {
            rect.set(180, 124, 200, 144);
            canvas.drawBitmap(g, null, rect, img);
            gx = 201;
        }
        drawSharp(canvas, g != null ? "amerscore" : "Gamerscore", gx, 143);
        drawSharp(canvas, "Status", 180, 173);
        text.setTextAlign(Paint.Align.RIGHT);
        drawSharp(canvas, gamerscore, 465, 143);
        drawSharp(canvas, "Offline", 465, 173);

        text.setTextAlign(Paint.Align.CENTER);
        drawSharp(canvas, "Not connected to Xbox LIVE", 285.5f, 249);

        row(canvas, "Connect to Xbox LIVE", 97, 291, 377, 42, focused("live"));
        row(canvas, "Personal Settings", 97, 333, 377, 40, focused("settings"));

        // the media controls: six keys, then Select Music, in one panel
        panel(canvas, 97, 380, 474, 472, 0x22FFFFFF);
        boolean playing = isMusicPlaying();
        String[] media = {"play", "previous", "stop", "next", "shuffle", "volume"};
        for (int i = 0; i < 6; i++) {
            float x = 106 + i * 60.4f;
            key(canvas, x, 392, x + 54, 425, focused(media[i]));
            // the transport keys are greyed while nothing plays, as on the console
            boolean live = playing || i >= 4;
            String glyphId = i == 0 && !playing ? "playOnly" : media[i];
            mediaGlyph(canvas, glyphId, x + 27, 408.5f, live ? 0xFF2C2C2C : 0x48303030);
        }
        key(canvas, 106, 435, 466, 462, focused("music"));
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(25);
        text.setColor(INK);
        drawSharp(canvas, "Select Music", 120, 456);

        // the Xbox 360 banner, back to the Dashboard
        boolean on = focused("dashboard");
        rect.set(97, 482, 474, 557);
        bannerShade.setLocalMatrix(null);
        fill.setShader(bannerShade);
        fill.setAlpha(255);
        canvas.drawRoundRect(rect, 7, 7, fill);
        fill.setShader(null);
        panel(canvas, 97, 482, 474, 557, 0);
        if (on) {
            line.setStrokeWidth(3);
            line.setColor(0xE0FFFFFF);
            rect.set(95.5f, 480.5f, 475.5f, 558.5f);
            canvas.drawRoundRect(rect, 8, 8, line);
        }
        Bitmap logo = asset("icons/logo_xbox360_lockup.png");
        if (logo != null) {
            float lw = 273, lh = lw * logo.getHeight() / logo.getWidth();
            rect.set(278.5f - lw / 2, 519.5f - lh / 2, 278.5f + lw / 2, 519.5f + lh / 2);
            canvas.drawBitmap(logo, null, rect, img);
        }

        // legends: Y and X stacked on the left, Back and Select on the right, their buttons staggered
        text.clearShadowLayer();
        text.setShadowLayer(2, 0, 1, 0x90000000);
        text.setColor(Color.WHITE);
        text.setTextSize(24);
        text.setTextAlign(Paint.Align.LEFT);
        pad(canvas, "Y", 116, 600);
        drawSharp(canvas, "Xbox Dashboard", 136, 608);
        pad(canvas, "X", 105, 627);
        drawSharp(canvas, "Sign Out", 125, 635);
        text.setTextAlign(Paint.Align.RIGHT);
        drawSharp(canvas, "Back", 428, 608);
        pad(canvas, "B", 446, 600);
        drawSharp(canvas, "Select", 441, 635);
        pad(canvas, "A", 457, 627);
        text.clearShadowLayer();
    }

    private final Shader bannerShade = new LinearGradient(97, 0, 474, 0, new int[] {0xFFFBFBFA, 0xFFF2F2F0, 0xFFE0E1DE},
            new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP);

    private boolean isMusicPlaying() {
        android.media.AudioManager am = getContext().getSystemService(android.media.AudioManager.class);
        return am != null && am.isMusicActive();
    }

    /**
     * A guide row: engraved lines above and below, its label at the left; focused, lit with white from
     * its left fading out to the right, as the console does.
     */
    private void row(Canvas canvas, String label, float x, float y, float w, float h, boolean on) {
        if (on) {
            canvas.save();
            canvas.translate(x, 0);
            fill.setShader(focusShade);
            fill.setAlpha(255);
            rect.set(0, y, w, y + h);
            canvas.drawRect(rect, fill);
            fill.setShader(null);
            canvas.restore();
        }
        engraved(canvas, x + 4, x + w - 4, y);
        engraved(canvas, x + 4, x + w - 4, y + h);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(25.5f);
        text.setColor(INK);
        drawSharp(canvas, label, x + 15, y + h / 2 + 9);
    }

    private void engraved(Canvas canvas, float l, float r, float y) {
        line.setStrokeWidth(1);
        line.setColor(0x50606360);
        canvas.drawLine(l, y - 0.5f, r, y - 0.5f, line);
        line.setColor(0x90FFFFFF);
        canvas.drawLine(l, y + 0.5f, r, y + 0.5f, line);
    }

    /** A rounded glass key with a dark rim and a light inner line; focused, lit white. */
    private void key(Canvas canvas, float l, float t, float r, float b, boolean on) {
        rect.set(l, t, r, b);
        if (on) {
            fill.setColor(0xF0FFFFFF);
            canvas.drawRoundRect(rect, 5, 5, fill);
        } else {
            canvas.save();
            canvas.translate(0, t);
            fill.setShader(toolShade);
            fill.setAlpha(255);
            rect.set(l, 0, r, b - t);
            canvas.drawRoundRect(rect, 5, 5, fill);
            fill.setShader(null);
            canvas.restore();
            rect.set(l, t, r, b);
        }
        line.setStrokeWidth(1.5f);
        line.setColor(on ? 0xC0FFFFFF : 0x90707370);
        canvas.drawRoundRect(rect, 5, 5, line);
        rect.inset(1.5f, 1.5f);
        line.setStrokeWidth(1);
        line.setColor(0x70FFFFFF);
        canvas.drawRoundRect(rect, 4, 4, line);
    }

    /** The transport glyphs, drawn rather than taken from a symbol font. */
    private void mediaGlyph(Canvas canvas, String id, float cx, float cy, int color) {
        fill.setColor(color);
        line.setColor(color);
        line.setStrokeWidth(2.2f);
        glyph.reset();
        switch (id) {
            case "playOnly":
                tri(cx - 5, cy, 9, true);
                canvas.drawPath(glyph, fill);
                break;
            case "play":
                tri(cx - 9, cy, 9, true);
                canvas.drawPath(glyph, fill);
                canvas.drawRect(cx + 2, cy - 7, cx + 5, cy + 7, fill);
                canvas.drawRect(cx + 7, cy - 7, cx + 10, cy + 7, fill);
                break;
            case "previous":
                tri(cx - 1, cy, 8, false);
                tri(cx + 8, cy, 8, false);
                canvas.drawPath(glyph, fill);
                canvas.drawRect(cx - 11, cy - 7, cx - 9, cy + 7, fill);
                break;
            case "stop":
                canvas.drawRect(cx - 7, cy - 7, cx + 7, cy + 7, fill);
                break;
            case "next":
                tri(cx - 8, cy, 8, true);
                tri(cx + 1, cy, 8, true);
                canvas.drawPath(glyph, fill);
                canvas.drawRect(cx + 9, cy - 7, cx + 11, cy + 7, fill);
                break;
            case "shuffle":
                canvas.drawLine(cx - 10, cy - 6, cx + 8, cy + 6, line);
                canvas.drawLine(cx - 10, cy + 6, cx + 8, cy - 6, line);
                tri(cx + 6, cy - 6, 5, true);
                tri(cx + 6, cy + 6, 5, true);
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
        if (right) {
            glyph.moveTo(x, cy - w);
            glyph.lineTo(x + w, cy);
            glyph.lineTo(x, cy + w);
        } else {
            glyph.moveTo(x, cy - w);
            glyph.lineTo(x - w, cy);
            glyph.lineTo(x, cy + w);
        }
        glyph.close();
    }

    /** A controller button glyph (DashX360's BladePadGlyph colours). */
    private void pad(Canvas canvas, String letter, float cx, float cy) {
        Bitmap orb = asset("icons/" + letter + "-Button.png");
        if (orb != null) {
            rect.set(cx - 11.5f, cy - 11.5f, cx + 11.5f, cy + 11.5f);
            canvas.drawBitmap(orb, null, rect, img);
        }
        int keep = text.getColor();
        float size = text.getTextSize();
        Paint.Align align = text.getTextAlign();
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(15);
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
