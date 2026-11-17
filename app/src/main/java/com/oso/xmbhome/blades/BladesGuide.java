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
 * The Xbox Guide of the Blades era: a silver blade that slides in from the left over a darkened screen,
 * after DashX360's BladesGuideWindow and BladesGuideChrome (layout in the 1280 x 720 of the reference).
 * It holds the gamer card, Community (Messages, Friends, Recent Players), Private Chat, Personal Settings,
 * the media controls, and the way back to the Xbox Dashboard.
 */
final class BladesGuide extends View {
    /** What the guide's controls do; the theme carries them out. */
    interface Actions {
        void onFocus();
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
            {"messages", "friends", "recent"},
            {"chat"},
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
            case "messages": case "friends": case "recent": case "chat": actions.community(id); break;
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

        // the clock in the cap, the gamertag down the edge
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(21);
        text.setColor(CLOCK);
        drawSharp(canvas, DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date()), SHELL - 87, 65 + 20);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(23);
        text.setColor(INK);
        canvas.save();
        canvas.rotate(90, SHELL - 50, 249);
        drawSharp(canvas, gamertag, SHELL - 50, 249);
        canvas.restore();
    }

    private void drawHome(Canvas canvas) {
        // gamer card
        box(canvas, 102, 109, 371, 82, 0x80808580, 0x30FFFFFF, 3, 1.5f);
        if (gamerpic != null) {
            rect.set(110, 117, 172, 179);
            canvas.drawBitmap(gamerpic, null, rect, img);
        }
        box(canvas, 110, 117, 62, 62, 0x80808580, 0, 0, 1.5f);
        text.setTextSize(22);
        text.setColor(INK);
        text.setTextAlign(Paint.Align.LEFT);
        drawSharp(canvas, "Gamerscore", 180, 139);
        drawSharp(canvas, "Status", 180, 168);
        text.setTextAlign(Paint.Align.RIGHT);
        drawSharp(canvas, gamerscore, 466, 139);
        drawSharp(canvas, "Online", 466, 168);

        // Community
        box(canvas, 102, 201, 371, 80, 0x70707570, 0, 3, 1);
        text.setTextAlign(Paint.Align.LEFT);
        drawSharp(canvas, "Community", 108, 223);
        String[] ids = {"messages", "friends", "recent"};
        String[] icons = {"live_mail.png", "live_friends.png", "ico_32x_Players.png"};
        for (int i = 0; i < 3; i++) {
            float x = 108 + i * 121.7f, y = 236;
            tool(canvas, x, y, 119.7f, 38, focused(ids[i]));
            Bitmap ic = asset("icons/" + icons[i]);
            if (ic != null) {
                rect.set(x + 18, y + 5, x + 46, y + 33);
                canvas.drawBitmap(ic, null, rect, img);
            }
            text.setTextAlign(Paint.Align.LEFT);
            text.setTextSize(21);
            text.setColor(INK);
            drawSharp(canvas, "0", x + 72, y + 27);
        }

        row(canvas, "Private Chat", 102, 286, focused("chat"));
        row(canvas, "Personal Settings", 102, 328, focused("settings"));

        // media
        box(canvas, 102, 381, 371, 92, 0x80808580, 0, 4, 1.5f);
        String[] media = {"play", "previous", "stop", "next", "shuffle", "volume"};
        for (int i = 0; i < 6; i++) {
            float x = 108 + i * 60, y = 386;
            tool(canvas, x, y, 58, 34, focused(media[i]));
            mediaGlyph(canvas, media[i], x + 29, y + 17);
        }
        row(canvas, "Select Music", 108, 424, focused("music"), 359, 36);

        // back to the dashboard
        boolean on = focused("dashboard");
        box(canvas, 102, 484, 371, 77, 0x90787D78, on ? 0xFFFFFFFF : 0xFFF1F2EF, 3, on ? 3 : 1);
        Bitmap logo = asset("icons/logo_xbox360.png");
        if (logo != null) {
            // just the wordmark, as DashX360 crops it
            int lw = logo.getWidth(), lh = logo.getHeight();
            src.set((int) (lw * 0.02f), (int) (lh * 0.62f), (int) (lw * 0.98f), lh);
            float dh = 50, dw = dh * src.width() / src.height();
            rect.set(287.5f - dw / 2, 522.5f - dh / 2, 287.5f + dw / 2, 522.5f + dh / 2);
            canvas.drawBitmap(logo, src, rect, img);
        }

        // footer: Y and X on the left, Back and Select stacked on the right (the real guide's labels)
        text.setColor(Color.WHITE);
        text.setTextSize(18);
        text.setTextAlign(Paint.Align.LEFT);
        pad(canvas, "Y", 113.5f, 597);
        drawSharp(canvas, "Xbox Dashboard", 128, 603);
        pad(canvas, "X", 113.5f, 621);
        drawSharp(canvas, "Switch Profile", 128, 627);
        text.setTextSize(21);
        text.setTextAlign(Paint.Align.RIGHT);
        drawSharp(canvas, "Back", 447, 604);
        pad(canvas, "B", 462.5f, 597);
        text.setTextAlign(Paint.Align.RIGHT);
        drawSharp(canvas, "Select", 447, 628);
        pad(canvas, "A", 462.5f, 621);
    }

    private void box(Canvas c, float x, float y, float w, float h, int border, int bg, float r, float stroke) {
        rect.set(x, y, x + w, y + h);
        if (bg != 0) {
            fill.setColor(bg);
            c.drawRoundRect(rect, r, r, fill);
        }
        line.setStrokeWidth(stroke);
        line.setColor(border);
        c.drawRoundRect(rect, r, r, line);
    }

    private void row(Canvas canvas, String label, float x, float y, boolean on) {
        row(canvas, label, x, y, on, 371, 42);
    }

    /** A guide row: a plate with a fine line under it, lit pale yellow when focused. */
    private void row(Canvas canvas, String label, float x, float y, boolean on, float w, float h) {
        rect.set(x, y, x + w, y + h);
        if (on) {
            canvas.save();
            canvas.translate(x, 0);
            fill.setShader(focusShade);
            fill.setAlpha(255);
            rect.set(0, y, w, y + h);
            canvas.drawRoundRect(rect, 2, 2, fill);
            fill.setShader(null);
            canvas.restore();
        } else {
            fill.setColor(0x08FFFFFF);
            canvas.drawRoundRect(rect, 2, 2, fill);
        }
        line.setStrokeWidth(1);
        line.setColor(0x40606560);
        canvas.drawLine(x, y + h - 0.5f, x + w, y + h - 0.5f, line);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(23);
        text.setColor(0xFF2C2C20);
        drawSharp(canvas, label, x + 8, y + h / 2 + 8);
    }

    /** A guide tool button: a small glass plate with a fine grey edge. */
    private void tool(Canvas canvas, float x, float y, float w, float h, boolean on) {
        rect.set(x, y, x + w, y + h);
        if (on) {
            canvas.save();
            canvas.translate(x, 0);
            fill.setShader(focusShade);
            fill.setAlpha(255);
            rect.set(0, y, w, y + h);
            canvas.drawRoundRect(rect, 2, 2, fill);
            canvas.restore();
            rect.set(x, y, x + w, y + h);
        } else {
            canvas.save();
            canvas.translate(0, y);
            fill.setShader(toolShade);
            fill.setAlpha(255);
            rect.set(x, 0, x + w, h);
            canvas.drawRoundRect(rect, 2, 2, fill);
            canvas.restore();
            rect.set(x, y, x + w, y + h);
        }
        fill.setShader(null);
        line.setStrokeWidth(1);
        line.setColor(0x90787D78);
        canvas.drawRoundRect(rect, 2, 2, line);
    }

    /** The transport glyphs, drawn rather than taken from a symbol font. */
    private void mediaGlyph(Canvas canvas, String id, float cx, float cy) {
        fill.setColor(0xFF2C2C20);
        line.setColor(0xFF2C2C20);
        line.setStrokeWidth(2.2f);
        glyph.reset();
        switch (id) {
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
