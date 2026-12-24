package com.oso.gameconsolehome.themes.blades;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.Colours;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.Selection;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.xbox.Gamer;
import com.oso.gameconsolehome.xbox.XboxNotice;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The 2005 Xbox 360 dashboard: a stack of blades, the open one in the middle with the others' tabs at
 * either side. The blades are DashX360's artwork (see {@link BladeArt}), moved the way DashX360 moves
 * them: a switch slides the arriving blade's tab across in 0.2 s, and the startup opens two silver
 * shutters over a green glow while the blades settle behind them (its RunBladesStartupTimelineAsync).
 * Text is laid out in the reference video's 1280 x 720 (youtube.com/watch?v=RUlH_f9GIJY).
 */
final class BladesView extends View {
    interface Listener {
        void onMove();
        /** Moved from one blade to the next (indexes, left to right). */
        void onSwitch(int from, int to);
        /** A notification is popping up: time for its sound. */
        void onNotify();
        /** A blade finished sweeping into place. */
        void onLand();
        void onSelect(Blade.Row row);
        void onOpenPage();
        void onClosePage();
        /** The options for a row (an app's Information/Delete/Hide), as a row with children; or null. */
        Blade.Row onOptions(Blade.Row row);
    }

    /** Text space: the reference video's frame. */
    private static final float W = 1280, H = 720;
    /** Artwork space to text space. */
    private static final float K = W / BladeArt.W;
    private static final float ROW_H = 49, LIST_BOTTOM = 588;
    /** Text sizes, measured against captures of the console (its text runs about a fifth larger than DashX360's). */
    private static final float TITLE_SIZE = 34, ROW_SIZE = 29, HINT_SIZE = 27;
    /** The Open Tray bar's centre line, and the top of the Xbox LIVE tile (the reference video's). */
    private static final float TRAY_Y = 549, LIVE_TILE_Y = 405;
    private static final int DARK_INK = Color.rgb(34, 34, 34);
    private static final int BACKDROP = Color.rgb(182, 182, 182);
    /** DashX360's startup: 1.167 s from the shutters parting to the text being in. */
    static final long OPEN_MS = 1167;
    /** A switch: the tab slides for 0.2 s; the next can start after a third of a second. */
    private static final long NAV_SLIDE_MS = 200, NAV_MS = 333;

    private static final java.util.Set<Integer> HANDLED = new java.util.HashSet<>(java.util.Arrays.asList(
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y));
    private static final LinearInterpolator LINEAR = new LinearInterpolator();
    private static final DecelerateInterpolator EASE_OUT_CUBIC = new DecelerateInterpolator(1.5f);

    private final Listener listener;
    private final BladeArt art;
    private final BladePanel panel = new BladePanel();
    /** Convection, shared with the guide. */
    final Typeface typeface;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF rect = new RectF();
    private final Matrix local = new Matrix();
    private final Map<String, Bitmap> assets = new HashMap<>();
    private final Shader highlight, bodyShade, greenGlow, tileGloss, trayGloss;

    private List<Blade> blades = new ArrayList<>();
    private int current;
    /** A switch in progress: from one open blade to the next. */
    private int navFrom = -1;
    private final Tween nav = new Tween();
    /** The startup (0 to 1 over OPEN_MS); 1 when the blades are simply up. */
    final Tween open = new Tween();
    /** 0 on the blades, 1 on a page. */
    private final Tween deep = new Tween();
    /** The open blade's text, faded out while blades move. */
    private final Tween content = new Tween();
    /** Black over everything: launching an app, the screen saver. */
    final Tween curtain = new Tween();
    final XboxNotice notices;

    /** A page opened from a row: its own title and rows. */
    private static final class Page {
        final String title;
        List<Blade.Row> rows;
        int selected, scroll;
        /** Tabs across the top (My Games' All Games, Arcade...), or null. */
        List<String> tabs;
        List<List<Blade.Row>> tabRows;
        int tab;
        /** The rows that led here from the blade, and whether the last was asked for its options. */
        List<Blade.Row> path;
        boolean options;

        Page(String title, List<Blade.Row> rows) {
            this.title = title;
            this.rows = rows;
        }
    }

    private Page page;
    private long okDown;
    private boolean okLong, pressed;

    BladesView(Context c, Listener l) {
        super(c);
        listener = l;
        art = new BladeArt(c);
        Typeface t;
        try {
            t = Typeface.createFromAsset(c.getAssets(), "blades/fonts/ConvectionRegular.ttf");
        } catch (RuntimeException e) {
            t = Typeface.SANS_SERIF;
        }
        text.setTypeface(t);
        typeface = t;
        notices = new XboxNotice(t, name -> asset("icons/" + name + ".png"), () -> listener.onNotify());
        line.setStyle(Paint.Style.STROKE);
        highlight = new LinearGradient(0, 0, 400, 0,
                new int[] {Color.argb(255, 255, 255, 255), Color.argb(238, 250, 250, 252), Color.argb(150, 240, 240, 244),
                        Color.argb(0, 255, 255, 255)},
                new float[] {0, 0.35f, 0.7f, 1}, Shader.TileMode.CLAMP);
        // lighter at the top, as DashX360's body brush; not darkened at the foot, which the captures don't
        // show (the footer is the darker one there)
        bodyShade = new LinearGradient(0, 0, 0, BladeArt.H,
                new int[] {Color.argb(46, 255, 255, 255), Color.argb(15, 255, 255, 255), Color.argb(0, 0, 0, 0), Color.argb(0, 0, 0, 0)},
                new float[] {0, 0.36f, 0.7f, 1}, Shader.TileMode.CLAMP);
        // the glow the boot video ends on, which the shutters open onto
        greenGlow = new RadialGradient(BladeArt.W * 0.5f, BladeArt.H * 0.48f, BladeArt.W * 0.62f,
                new int[] {Color.rgb(191, 236, 194), Color.rgb(119, 207, 88), Color.rgb(58, 173, 44)},
                new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP);
        // unit-sized, placed with a local matrix where they're drawn
        tileGloss = new LinearGradient(0, 0, 0, 1, new int[] {Color.WHITE, 0x22FFFFFF, 0x33000000},
                new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP);
        trayGloss = new LinearGradient(0, 0, 0, 1, new int[] {0x1CFFFFFF, 0x12FFFFFF, 0x10FFFFFF},
                new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP);
        nav.set(1);
        open.set(1);
        deep.set(0);
        content.set(1);
        curtain.set(0);
        setFocusable(true);
    }

    // ---------------------------------------------------------------- model

    void setBlades(List<Blade> list, int start) {
        // keep each blade's selection across a rebuild (an app installed, a theme setting changed)
        for (Blade b : list) for (Blade old : blades) if (old.id.equals(b.id)) b.keepSelection(old);
        String was = blades.isEmpty() ? null : blades.get(current).id;
        blades = list;
        int idx = start;
        if (was != null) for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(was)) idx = i;
        current = Math.max(0, Math.min(idx, list.size() - 1));
        navFrom = -1;
        nav.set(1);
        page = page != null && blades.get(current).id.equals(was) ? reopened(page) : null;
        deep.set(page != null ? 1 : 0);
        invalidate();
    }

    /** An open page as the new blades have it, resting where it was; null once a row that led to it is gone. */
    private Page reopened(Page was) {
        Blade b = blades.get(current);
        List<Blade.Row> rows = new ArrayList<>(b.rows);
        if (b.card != null) rows.add(b.card);
        if (b.tray != null) rows.add(b.tray);
        Page p = null;
        for (int i = 0; i < was.path.size(); i++) {
            Blade.Row row = null;
            for (Blade.Row r : rows) if (row == null && r.same(was.path.get(i))) row = r;
            if (row != null && was.options && i == was.path.size() - 1) row = listener.onOptions(row);
            if (row == null || !opens(row)) return null;
            p = pageOf(row);
            rows = new ArrayList<>(p.rows);
            if (p.tabRows != null) for (List<Blade.Row> tab : p.tabRows) rows.addAll(tab);
        }
        if (p == null) return null;
        p.path = was.path;
        p.options = was.options;
        if (p.tabRows != null) {
            p.tab = Math.min(was.tab, p.tabRows.size() - 1);
            p.rows = p.tabRows.get(p.tab);
        }
        p.selected = Selection.keep(p.rows, Selection.at(was.rows, was.selected), was.selected, Blade.Row::same);
        p.scroll = was.scroll;
        return p;
    }

    private static boolean opens(Blade.Row r) { return r.children != null || r.tabRows != null && !r.tabRows.isEmpty(); }

    private static Page pageOf(Blade.Row r) {
        boolean tabbed = r.tabRows != null && !r.tabRows.isEmpty();
        Page p = new Page(r.title, tabbed ? r.tabRows.get(0) : r.children);
        if (tabbed) {
            p.tabs = r.tabNames;
            p.tabRows = r.tabRows;
        }
        return p;
    }

    String currentId() { return blades.isEmpty() ? null : blades.get(current).id; }

    /** Open on this blade, without the switch animation (the startup always opens on Xbox LIVE). */
    void showBlade(String id) {
        for (int i = 0; i < blades.size(); i++) if (blades.get(i).id.equals(id)) current = i;
        navFrom = -1;
        nav.set(1);
        invalidate();
    }

    /** The row the menu rests on (for music), or null while anything moves. */
    Blade.Row focused() {
        if (blades.isEmpty() || moving()) return null;
        return focusedRow();
    }

    boolean moving() {
        return navFrom >= 0 || open.value != open.to || deep.value != deep.to;
    }

    /** Back to the blade's own list (Home pressed while Home is showing). */
    void reset() {
        if (page != null) closePage(false);
    }

    /** The startup: the shutters part over the green glow and the blades settle in behind them. */
    void playOpen() {
        page = null;
        deep.set(0);
        navFrom = -1;
        nav.set(1);
        open.set(0);
        open.to(1, OPEN_MS, LINEAR);
        // the content fades in on the opening's own curve; once open, it shows in full
        content.set(1);
        invalidate();
    }

    /** Before the startup: just the green glow between closed shutters, the boot video's last frame. */
    void holdClosed() {
        art.preload(BladeArt.index("live"));
        open.set(0);
        content.set(1);
        invalidate();
    }

    /**
     * An Xbox 360 notification: the orb pops in, the pill sweeps out from it, the two lines fade in, and
     * after a few seconds it all folds back. Queued if one is showing. signIn shows the Xbox orb, anything
     * else the alert glyph.
     */
    void notify(String line1, String line2, boolean signIn) {
        notices.post(line1, line2, signIn, SystemClock.uptimeMillis());
        invalidate();
    }

    // ---------------------------------------------------------------- input

    boolean key(KeyEvent e) {
        if (blades.isEmpty()) return false;
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
        if (!ok && !HANDLED.contains(k)) return false;
        if (ok) {
            // A acts on release, so holding it can open the options instead
            if (down) {
                if (e.getRepeatCount() == 0) { okDown = e.getEventTime(); okLong = false; pressed = true; }
                else if (pressed && !okLong && e.getEventTime() - okDown > 600) { okLong = true; options(); }
            } else {
                // a press that began in the Guide, which acts on key down, isn't a select here
                if (pressed && !okLong) select();
                pressed = false;
            }
            return true;
        }
        if (!down) return true;
        if (open.value < 1) return true;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (page == null) step(-1);
                else if (page.tabs != null) switchTab(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (page == null) step(1);
                else if (page.tabs != null) switchTab(1);
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                moveRow(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                moveRow(1);
                return true;
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_ESCAPE:
                if (page != null) closePage(true);
                return true;
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_BUTTON_X:
            case KeyEvent.KEYCODE_BUTTON_Y:
                options();
                return true;
            default:
                return false;
        }
    }

    /** One blade left or right; pressed mid-switch, it waits for the switch to land (as DashX360 queues). */
    private void step(int dir) {
        if (navFrom >= 0) {
            queued = dir;
            return;
        }
        int to = current + dir;
        if (to >= 0 && to < blades.size()) switchTo(to);
    }

    private int queued;

    private void switchTo(int to) {
        navFrom = current;
        current = to;
        nav.set(0);
        nav.to(1, NAV_MS, LINEAR);
        content.set(0);
        listener.onSwitch(navFrom, to);
        invalidate();
    }

    /** A tabbed page's next tab, wrapping round as the console's did. */
    private void switchTab(int d) {
        Page p = page;
        int n = p.tabs.size();
        p.tab = ((p.tab + d) % n + n) % n;
        p.rows = p.tabRows.get(p.tab);
        p.selected = 0;
        p.scroll = 0;
        listener.onMove();
        invalidate();
    }

    private void moveRow(int d) {
        int sel, lo, hi;
        if (page != null) { sel = page.selected; lo = 0; hi = page.rows.size() - 1; }
        else { Blade b = blades.get(current); sel = b.selected; lo = b.first(); hi = b.last(); }
        int to = sel + d;
        if (to < lo || to > hi) return;
        if (page != null) page.selected = to; else blades.get(current).selected = to;
        listener.onMove();
        invalidate();
    }

    private void select() {
        if (open.value < 1 || deep.value != deep.to || navFrom >= 0) return;
        Blade.Row r = focusedRow();
        if (r == null) return;
        if (opens(r)) openPage(pageOf(r), r);
        else listener.onSelect(r);
    }

    private void options() {
        Blade.Row r = focusedRow();
        if (r == null || page != null || navFrom >= 0) return;
        Blade.Row o = listener.onOptions(r);
        if (o == null) return;
        Page p = pageOf(o);
        p.options = true;
        openPage(p, r);
    }

    private Blade.Row focusedRow() {
        if (page != null) return page.rows.isEmpty() ? null : page.rows.get(page.selected);
        return blades.get(current).focus();
    }

    private void openPage(Page p, Blade.Row from) {
        p.path = page != null ? new ArrayList<>(page.path) : new ArrayList<>();
        p.path.add(from);
        page = p;
        deep.to(1, 380, Tween.EASE);
        content.set(0);
        content.to(1, 260, LINEAR);
        listener.onOpenPage();
        invalidate();
    }

    void closePage(boolean sound) {
        if (page == null) return;
        page = null;
        deep.to(0, 380, Tween.EASE);
        content.set(0);
        content.to(1, 260, LINEAR);
        if (sound) listener.onClosePage();
        invalidate();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        boolean anim = nav.step(now) | open.step(now) | deep.step(now) | content.step(now)
                | curtain.step(now);
        anim |= notices.active();
        if (navFrom >= 0 && nav.value >= 1) {
            navFrom = -1;
            listener.onLand();
            anim = true;
            int q = queued;
            queued = 0;
            if (q != 0 && current + q >= 0 && current + q < blades.size()) switchTo(current + q);
            else content.to(1, 240, LINEAR);
        }

        // under a fully black curtain (behind the boot video) there's nothing to draw: skipping it keeps the
        // artwork's first decode off the frame the video is waiting on
        boolean covered = curtain.value >= 1;
        if (covered) canvas.drawColor(Color.BLACK);
        if (!blades.isEmpty() && !covered) {
            canvas.save();
            canvas.scale(getWidth() / BladeArt.W, getHeight() / BladeArt.H);
            drawArtwork(canvas, now);
            canvas.restore();

            float s = open.value * OPEN_MS / 1000f;
            float c = open.value < 1 ? curve(s, 0.967f, 0, 1.0f, 0.12f, 1.033f, 0.36f, 1.067f, 0.57f, 1.1f, 0.83f, 1.133f, 1)
                    : content.value;
            canvas.save();
            canvas.scale(getWidth() / W, getHeight() / H);
            if (c > 0.01f) drawText(canvas, c);
            notices.draw(canvas, now, getWidth() / W);
            canvas.restore();
        }
        if (curtain.value > 0.001f) {
            fill.setColor(Color.argb(Math.round(curtain.value * 255), 0, 0, 0));
            canvas.drawRect(0, 0, getWidth(), getHeight(), fill);
        }
        // the backdrop drifts and the Xbox LIVE tile's rings ripple, so the view draws every frame while up
        if (anim || open.value > 0 && curtain.value < 1) Idle.nextFrame(this, curtain);
    }

    /** The blades, in artwork space (1920 x 1080). */
    private void drawArtwork(Canvas canvas, long now) {
        fill.setColor(BACKDROP);
        canvas.drawRect(0, 0, BladeArt.W, BladeArt.H, fill);
        if (open.value < 1) {
            drawStartup(canvas, now, open.value * OPEN_MS / 1000f);
            return;
        }
        int to = stateOf(current);
        float d = deep.value;
        if (navFrom < 0) {
            drawBody(canvas, to, blades.get(current).color, 1, now, d, 0, BladeArt.W);
            drawLayers(canvas, to, -1, 0, d);
            return;
        }
        // a switch: the arriving blade's colour fills the middle at once, and its layers slide from where
        // they were in the leaving state
        int from = stateOf(navFrom);
        float p = EASE_OUT_CUBIC.getInterpolation(Math.min(1, nav.value * NAV_MS / NAV_SLIDE_MS));
        drawBody(canvas, to, blades.get(current).color, 1, now, 0, 0, BladeArt.W);
        drawLayers(canvas, to, from, p, 0);
    }

    private int stateOf(int bladeIndex) { return BladeArt.index(blades.get(bladeIndex).id); }

    /**
     * An open blade's body: the drifting backdrop under the shell's light, and the header and footer
     * bands (DashX360's focused overlays, as masks). On a page it widens to the whole screen. With a clip
     * only the span from clipL to clipR is drawn.
     */
    private void drawBody(Canvas canvas, int state, int color, float alpha, long now, float d, float clipL, float clipR) {
        float l = lerp(BladeArt.bodyLeft(state), 0, d), r = lerp(BladeArt.bodyRight(state), BladeArt.W, d);
        boolean clip = clipL > 0 || clipR < BladeArt.W;
        if (clip) {
            canvas.save();
            canvas.clipRect(clipL, 0, clipR, BladeArt.H);
        }
        int a = Math.round(alpha * 255);
        rect.set(l, 0, r, BladeArt.H);
        art.drawAmbient(canvas, rect, img, bodyColorOf(state, color), now, a);
        fill.setShader(bodyShade);
        fill.setAlpha(a);
        canvas.drawRect(rect, fill);
        fill.setShader(null);
        fill.setAlpha(255);
        if (panel.place(art, state)) panel.drawPanel(canvas, Math.round(a * (1 - d)));
        // the header and footer: glass in the blade's own colour, as on the console (measured from captures):
        // the header pale and greyed at its top, deepening to the full colour at its lower edge; the footer
        // the other way round
        bandShaders(color, bladeTones(state));
        drawBand(canvas, BladeArt.ORDER[state] + "/top", headerFill, alpha, d, true);
        drawBand(canvas, BladeArt.ORDER[state] + "/bottom", footerFill, alpha, d, false);
        if (clip) canvas.restore();
    }

    private int bandColor;
    private Shader headerFill, footerFill, headerLit, footerLit;

    /**
     * The bands' vertical gradients for this blade colour, unit-sized; kept until the colour changes.
     * Each band's lit part (inside the console's glass) is the blade colour mixed with grey in measured
     * amounts (fitted across captures of three blades): the header greyer at its top, richer at its
     * lower edge; the footer the other way. Its ends, outside the glass, are deeper and more saturated.
     */
    private void bandShaders(int c, int[] tones) {
        if (headerFill != null && c == bandColor) return;
        bandColor = c;
        // both bands are darkest in a fine line right at their inner edge, under a light rim
        int edge = Colours.blend(c, Color.BLACK, 0.55f);
        int deep = Colours.blend(c, Color.BLACK, 0.43f);
        int[] t = tones != null ? tones : new int[] {tone(c, 0.335f, 85.7f), tone(c, 0.49f, 67.6f), tone(c, 0.648f, 37.5f),
                tone(c, 0.457f, 40.5f), tone(c, 0.377f, 65.9f), tone(c, 0.291f, 84.7f)};
        int hTop = t[0], hMid = t[1], hBot = t[2], fTop = t[3], fMid = t[4], fBot = t[5];
        float[] hStops = {0, 0.5f, 0.96f, 1}, fStops = {0, 0.04f, 0.4f, 1};
        headerLit = new LinearGradient(0, 0, 0, 1, new int[] {hTop, hMid, hBot, edge}, hStops, Shader.TileMode.CLAMP);
        headerFill = new LinearGradient(0, 0, 0, 1,
                new int[] {Colours.blend(hTop, deep, 0.8f), Colours.blend(hMid, deep, 0.8f), Colours.blend(hBot, deep, 0.8f), edge},
                hStops, Shader.TileMode.CLAMP);
        footerLit = new LinearGradient(0, 0, 0, 1, new int[] {edge, fTop, fMid, fBot}, fStops, Shader.TileMode.CLAMP);
        footerFill = new LinearGradient(0, 0, 0, 1,
                new int[] {edge, Colours.blend(fTop, deep, 0.45f), Colours.blend(fMid, deep, 0.45f), Colours.blend(fBot, deep, 0.45f)},
                fStops, Shader.TileMode.CLAMP);
    }

    /** The body's base colour for the blade shown in a state: as measured where a capture showed it. */
    private int bodyColorOf(int state, int color) {
        String id = BladeArt.ORDER[state];
        for (Blade b : blades) if (b.id.equals(id) && b.bodyColor != 0) return b.bodyColor;
        return color;
    }

    /** The measured band colours of the blade shown in a state, if it has them. */
    private int[] bladeTones(int state) {
        String id = BladeArt.ORDER[state];
        for (Blade b : blades) if (b.id.equals(id)) return b.bandTones;
        return null;
    }

    /** a times the colour plus a grey of g, per channel. */
    private static int tone(int c, float a, float g) {
        return Color.rgb(clampByte(Color.red(c) * a + g), clampByte(Color.green(c) * a + g), clampByte(Color.blue(c) * a + g));
    }

    private static int clampByte(float v) { return Math.max(0, Math.min(255, Math.round(v))); }

    /**
     * One band, through its mask: its deeper ends, then its lit glass between them (stopping in hard,
     * slanted edges short of each end); a thin light rim runs just outside its inner edge.
     */
    private void drawBand(Canvas canvas, String key, Shader glass, float alpha, float d, boolean header) {
        BladeArt.Layer m = art.layer(key);
        if (m == null) return;
        float w = m.bitmap.getWidth(), h = m.bitmap.getHeight();
        float l = lerp(m.x, -40, d), r = lerp(m.x + w, BladeArt.W + 40, d);
        int a = Math.round(alpha * 255);
        // in the mask's own space, so the gradients (unit-sized, scaled to it) line up with it
        canvas.save();
        canvas.translate(l, m.y);
        canvas.scale((r - l) / w, 1);
        mask.setShader(null);
        mask.setColor(Color.WHITE);
        mask.setAlpha(a * (header ? 0x30 : 0x2C) / 255);
        canvas.drawBitmap(m.bitmap, 0, header ? 2 : -2, mask);
        local.setScale(1, h);
        glass.setLocalMatrix(local);
        mask.setShader(glass);
        mask.setAlpha(a * 0xF8 / 255);
        canvas.drawBitmap(m.bitmap, 0, 0, mask);
        mask.setShader(null);
        canvas.restore();
        // the dashboard's own sheen over the band, kept inside it; its slanted ends leave the band's
        // ends darker, with a hard edge between
        int sheenAlpha = Math.round(a * (1 - d));
        if (sheenAlpha <= 0) return;
        android.graphics.Path sheen = panel.glass(header);
        int layer = canvas.saveLayer(m.x - 40, m.y, m.x + w + 40, m.y + h, null);
        local.setScale(1, h);
        local.postTranslate(0, m.y);
        Shader shade = header ? headerLit : footerLit;
        shade.setLocalMatrix(local);
        fill.setShader(shade);
        fill.setAlpha(sheenAlpha * 0xF8 / 255);
        canvas.drawPath(sheen, fill);
        fill.setShader(null);
        fill.setAlpha(255);
        mask.setXfermode(DST_IN);
        mask.setAlpha(255);
        canvas.save();
        canvas.translate(l, m.y);
        canvas.scale((r - l) / w, 1);
        canvas.drawBitmap(m.bitmap, 0, 0, mask);
        canvas.restore();
        mask.setXfermode(null);
        canvas.restoreToCount(layer);
    }

    private static final android.graphics.PorterDuffXfermode DST_IN =
            new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN);

    /**
     * The runners and every blade's tab, for an open blade. In a switch, each layer slides from its place
     * in the leaving state (from) to its place in this one; the moving tab rides on top. On a page they
     * slide off to either side.
     */
    private void drawLayers(Canvas canvas, int state, int from, float p, float d) {
        String s = BladeArt.ORDER[state];
        float out = 800 * d;
        // the shadows the tabs either side cast on the body, under everything else
        String next = state + 1 < BladeArt.ORDER.length ? BladeArt.ORDER[state + 1] : "right";
        drawShadow(canvas, s + "/" + s, slide(s, s, from, p) - out);
        drawShadow(canvas, s + "/" + next, (next.equals("right") ? 0 : slide(s, next, from, p)) + out);
        drawLayer(canvas, s + "/left", 0, -out, 255);
        drawLayer(canvas, s + "/right", 0, out, 255);
        String moving = from < 0 ? null : BladeArt.ORDER[state > from ? state : from];
        // far blades first; the open blade (or the moving one) last
        for (int dist = BladeArt.ORDER.length - 1; dist >= 0; dist--) {
            for (int side = -1; side <= 1; side += 2) {
                int i = state + side * dist;
                if (dist == 0 && side > 0 || i < 0 || i >= BladeArt.ORDER.length) continue;
                String k = BladeArt.ORDER[i];
                if (k.equals(moving)) continue;
                drawSliding(canvas, s, k, from, p, i <= state ? -out : out);
            }
        }
        if (moving != null) drawSliding(canvas, s, moving, from, p, 0);
    }

    private void drawSliding(Canvas canvas, String s, String k, int from, float p, float out) {
        BladeArt.Layer to = art.layer(s + "/" + k);
        if (to == null) return;
        img.setAlpha(255);
        canvas.drawBitmap(to.bitmap, to.x + slide(s, k, from, p) + out, to.y, img);
    }

    /** How far a tab still is from its place in state s, sliding over from its place in state from. */
    private float slide(String s, String k, int from, float p) {
        if (from < 0) return 0;
        BladeArt.Layer to = art.layer(s + "/" + k), was = art.layer(BladeArt.ORDER[from] + "/" + k);
        return to != null && was != null ? (was.x - to.x) * (1 - p) : 0;
    }

    private void drawShadow(Canvas canvas, String key, float dx) {
        BladeArt.Layer l = art.layer(key);
        if (l == null || l.shadow == null) return;
        shadowPaint.setColor(Color.BLACK);
        canvas.drawBitmap(l.shadow, l.x + l.shadowX + dx, l.y, shadowPaint);
    }

    private final Paint shadowPaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    private void drawLayer(Canvas canvas, String key, float dx, float extra, int alpha) {
        BladeArt.Layer l = art.layer(key);
        if (l == null) return;
        img.setAlpha(alpha);
        canvas.drawBitmap(l.bitmap, l.x + dx + extra, l.y, img);
        img.setAlpha(255);
    }

    /**
     * DashX360's startup, second by second: the shutters part (their inner edges from 714 / 1228 out to
     * 105 / 1751), the green fades into the Xbox LIVE blade, and the blades ease in from behind.
     */
    private void drawStartup(Canvas canvas, long now, float s) {
        int live = BladeArt.index("live");
        Blade b = blades.get(current);
        float centre = smooth((s - 0.36f) / 0.30f);
        if (centre > 0) drawBody(canvas, live, b.color, centre, now, 0, 0, BladeArt.W);
        float green = curve(s, 0, 0.18f, 0.1f, 0.26f, 0.2f, 0.36f, 0.3f, 0.55f, 0.4f, 0.72f, 0.5f, 0.92f, 0.567f, 1);
        fill.setShader(greenGlow);
        fill.setAlpha(Math.round((1 - green) * 255));
        canvas.drawRect(0, 0, BladeArt.W, BladeArt.H, fill);
        fill.setShader(null);
        fill.setAlpha(255);

        int runners = Math.round(curve(s, 0.767f, 0, 0.8f, 1) * 255);
        drawLayer(canvas, "live/left", 0, 0, runners);
        drawLayer(canvas, "live/right", 0, 0, runners);
        float games = curve(s, 0.567f, 210, 0.6f, 205, 0.633f, 203, 0.667f, 194, 0.7f, 167, 0.733f, 138, 0.767f, 111,
                0.8f, 97, 0.833f, 87, 0.867f, 78, 0.9f, 68, 0.933f, 59, 0.967f, 49, 1f, 39, 1.033f, 30, 1.067f, 20,
                1.1f, 12, 1.133f, 3, 1.167f, 0);
        float media = Math.max(games - 71, curve(s, 0.833f, 20, 1f, 12, 1.067f, 7, 1.1f, 4, 1.133f, 1, 1.167f, 0));
        float system = curve(s, 0.9f, 80, 1f, 68, 1.067f, 30, 1.133f, 7, 1.167f, 0);
        float xboxLive = curve(s, 0.6f, -110, 0.7f, -85, 0.767f, -38, 0.8f, -15, 0.833f, 0);
        float market = curve(s, 0.8f, -60, 1f, -42, 1.067f, -26, 1.133f, -9, 1.167f, 0);
        drawShadow(canvas, "live/live", xboxLive);
        drawShadow(canvas, "live/games", games);
        drawLayer(canvas, "live/system", system, 0, 255);
        drawLayer(canvas, "live/media", media, 0, 255);
        drawLayer(canvas, "live/marketplace", market, 0, 255);
        drawLayer(canvas, "live/games", games, 0, 255);
        drawLayer(canvas, "live/live", xboxLive, 0, 255);

        // the shutters, in front until the blades are in place
        int shutters = Math.round((1 - smooth((s - 1.033f) / 0.134f)) * 255);
        if (shutters > 0) {
            float[] edges = shutterEdges(s);
            drawLayer(canvas, "boot/left", edges[0] - 739, 0, shutters);
            drawLayer(canvas, "boot/right", edges[1] - 1203, 0, shutters);
        }
    }

    private static final float[][] SHUTTERS = {{0, 714, 1228}, {1, 691, 1250}, {2, 649, 1290}, {3, 610, 1328},
            {4, 571, 1365}, {5, 533, 1402}, {6, 497, 1437}, {7, 448, 1484}, {8, 429, 1502}, {9, 396, 1534},
            {10, 363, 1565}, {11, 332, 1595}, {12, 301, 1624}, {13, 271, 1653}, {14, 242, 1681}, {15, 213, 1708},
            {16, 185, 1734}, {17, 177, 1739}, {20, 175, 1739}, {23, 169, 1741}, {26, 160, 1743}, {29, 148, 1746},
            {32, 128, 1749}, {35, 105, 1751}};
    private final float[] shutterOut = new float[2];

    /** The shutters' inner edges at s seconds (DashX360's keys, at 30 frames a second). */
    private float[] shutterEdges(float s) {
        float f = s * 30;
        for (int i = 1; i < SHUTTERS.length; i++) {
            if (f <= SHUTTERS[i][0]) {
                float t = (f - SHUTTERS[i - 1][0]) / (SHUTTERS[i][0] - SHUTTERS[i - 1][0]);
                shutterOut[0] = lerp(SHUTTERS[i - 1][1], SHUTTERS[i][1], t);
                shutterOut[1] = lerp(SHUTTERS[i - 1][2], SHUTTERS[i][2], t);
                return shutterOut;
            }
        }
        shutterOut[0] = 105;
        shutterOut[1] = 1751;
        return shutterOut;
    }

    /** The open blade's text, or a page's, in text space. */
    private void drawText(Canvas canvas, float c) {
        float d = deep.value;
        int state = stateOf(current);
        float faceL = textLeft(state), faceR = BladeArt.shellRight(state) * K;
        if (page != null) drawPage(canvas, page, c * d, W - 120);
        else drawBladeContent(canvas, blades.get(current), faceL, faceR, c * (1 - d));
    }

    /** Where an open blade's text column begins: just right of its own tab. */
    private static float textLeft(int state) {
        return TITLE_X[state] - 38;
    }

    /**
     * Where each blade's title starts, in text space, measured from captures of the console (Xbox LIVE
     * and System directly; Games and Media from the reference video; Marketplace by the same spacing).
     * The rest of the open blade's text is laid out from it.
     */
    private static final float[] TITLE_X = {190, 225, 260, 312, 343};

    /** Linear through (time, value) pairs, held at the ends. */
    private static float curve(float s, float... tv) {
        if (s <= tv[0]) return tv[1];
        for (int i = 2; i < tv.length; i += 2) {
            if (s <= tv[i]) {
                float span = tv[i] - tv[i - 2];
                float t = span <= 0 ? 1 : (s - tv[i - 2]) / span;
                return tv[i - 1] + (tv[i + 1] - tv[i - 1]) * t;
            }
        }
        return tv[tv.length - 1];
    }

    private static float smooth(float t) {
        t = clamp01(t);
        return t * t * (3 - 2 * t);
    }

    // ---------------------------------------------------------------- an open blade's content

    private void drawBladeContent(Canvas canvas, Blade b, float faceL, float faceR, float alpha) {
        int a = Math.round(alpha * 255);
        int ink = DARK_INK;
        // title
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(TITLE_SIZE);
        text.setColor(withAlpha(Color.WHITE, a));
        text.setShadowLayer(3, 0, 1, Color.argb(a / 3, 0, 0, 0));
        drawSharp(canvas, b.title, faceL + 38, 73);
        text.clearShadowLayer();

        float listX = faceL + 32, listW = 400, descX = faceL + 456;
        float top = 104, bottom = b.tray != null ? TRAY_Y - 38 : LIST_BOTTOM;
        if (b.card != null) {
            drawCard(canvas, listX - 4, 95, listW - 5, b.selected < 0, a);
            top = 246;
        }
        if (b.liveTile) {
            drawLiveTile(canvas, listX, LIVE_TILE_Y, listW - 8, a);
            bottom = LIVE_TILE_Y - 6;
        }
        Blade.Row sel = b.focus();
        int rowSel = b.selected < b.rows.size() ? b.selected : -1;
        b.scroll = scrollFor(Math.max(0, Math.min(b.selected, b.rows.size() - 1)), b.scroll, b.rows.size(), top, bottom);
        drawRows(canvas, b.rows, rowSel, b.selected < 0, b.scroll, listX, listW, top, bottom, ink, a);
        if (b.tray != null) drawTray(canvas, b.tray, faceL, faceR, b.selected == b.rows.size(), ink, a);
        // right side: the row's art (or the blade's logo), then what the row is
        float descTop = 128;
        Bitmap selArt = sel != null ? sel.art() : null;
        if (selArt != null) {
            drawArt(canvas, selArt, descX, 100, 380, 140, a);
            descTop = 279;
        } else if (b.logo != Blade.Logo.NONE) {
            drawLogo(canvas, b.logo, descX, 100, 380, 140, a);
            descTop = 279;
        }
        if (sel != null) {
            float descMaxY = b.tray != null ? TRAY_Y - 38 : LIST_BOTTOM - 8;
            drawDesc(canvas, sel, descX, descTop, faceR - descX - 40, descMaxY, ink, a, b.logo != Blade.Logo.NONE || selArt != null);
        }
        String xHint = (sel != null && sel.pkg != null) ? (sel.hasUpNext ? "Up Next / Options" : "Options") : null;
        drawHints(canvas, faceL, faceR, xHint, false, a);
    }

    private void drawPage(Canvas canvas, Page pg, float alpha, float faceR) {
        int a = Math.round(alpha * 255);
        int ink = DARK_INK;
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(TITLE_SIZE);
        text.setColor(withAlpha(Color.WHITE, a));
        text.setShadowLayer(3, 0, 1, Color.argb(a / 3, 0, 0, 0));
        drawSharp(canvas, pg.title, 180, 73);
        text.clearShadowLayer();
        float listX = 165, listW = 488, top = 104;
        if (pg.tabs != null) {
            drawTabs(canvas, pg, a);
            top = 150;
        }
        pg.scroll = scrollFor(pg.selected, pg.scroll, pg.rows.size(), top, LIST_BOTTOM);
        drawRows(canvas, pg.rows, pg.selected, false, pg.scroll, listX, listW, top, LIST_BOTTOM, ink, a);
        Blade.Row sel = pg.rows.isEmpty() ? null : pg.rows.get(pg.selected);
        if (pg.rows.isEmpty()) {
            text.setTextAlign(Paint.Align.LEFT);
            text.setTextSize(22);
            text.setColor(withAlpha(ink, a));
            drawSharp(canvas, "No games are available at this time.", listX + 14, top + 34);
        }
        if (sel != null && sel.kind != null) {
            drawGamePanel(canvas, sel, 685, top, 1115, LIST_BOTTOM - 6, ink, a);
        } else if (sel != null) {
            float descTop = pg.tabs != null ? top + 24 : 128;
            Bitmap selArt = sel.art();
            if (selArt != null) {
                drawArt(canvas, selArt, 685, top, 380, 140, a);
                descTop = top + 168;
            }
            drawDesc(canvas, sel, 685, descTop, 430, LIST_BOTTOM - 8, ink, a, selArt != null);
        }
        if (pg.tabs != null && pg.rows.size() > 1) {
            // "3 of 4", under the list's right end
            text.setTextAlign(Paint.Align.RIGHT);
            text.setTextSize(20);
            text.setColor(withAlpha(ink, a * 210 / 255));
            drawSharp(canvas, (pg.selected + 1) + " of " + pg.rows.size(), listX + listW - 12, LIST_BOTTOM + 24);
        }
        drawHints(canvas, 120, W - 120, null, true, a);
    }

    /** My Games' tabs: the current one bright, the one before it showing at the left, the rest after. */
    private void drawTabs(Canvas canvas, Page pg, int a) {
        int n = pg.tabs.size();
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(26);
        float gap = 38;
        String prev = pg.tabs.get((pg.tab - 1 + n) % n);
        float x = 230 - text.measureText(prev) - gap;
        canvas.save();
        canvas.clipRect(150, 90, W - 150, 140);
        for (int k = -1; k < n - 1; k++) {
            String t = pg.tabs.get(((pg.tab + k) % n + n) % n);
            text.setColor(withAlpha(Color.WHITE, k == 0 ? a : a * 120 / 255));
            text.setShadowLayer(2, 0, 1, Color.argb(a / 4, 0, 0, 0));
            drawSharp(canvas, t, x, 126);
            x += text.measureText(t) + gap;
        }
        text.clearShadowLayer();
        canvas.restore();
    }

    /**
     * The panel right of My Games and the achievement lists: what the game is, its box art, its
     * Gamerscore and achievements; for a game on the TV, what A does.
     */
    private void drawGamePanel(Canvas canvas, Blade.Row r, float l, float t, float rt, float b, int ink, int a) {
        recess(canvas, l, t, rt, b, true, a);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(24);
        text.setColor(withAlpha(ink, a));
        drawSharp(canvas, r.kind, l + 16, t + 34);
        Bitmap art = r.art();
        float y = t + 52;
        if (art != null) {
            float h = 120, w = Math.min(160, h * art.getWidth() / art.getHeight());
            rect.set(l + 16, y, l + 16 + w, y + h);
            drawFit(canvas, art, rect);
        }
        Gamer.Game g = r.game;
        if (g != null) {
            float tx = l + 190, vx = rt - 18;
            text.setTextSize(22);
            drawSharp(canvas, "Gamerscore", tx, y + 26);
            drawSharp(canvas, "Achievements", tx, y + 62);
            text.setTextAlign(Paint.Align.RIGHT);
            drawSharp(canvas, g.gamerscore + "/" + g.totalGamerscore, vx, y + 26);
            drawSharp(canvas, g.achievements + "/" + g.totalAchievements, vx, y + 62);
            text.setTextAlign(Paint.Align.LEFT);
            // progress, as the achievements' share
            float pw = vx - tx, pct = g.totalAchievements == 0 ? 0 : (float) g.achievements / g.totalAchievements;
            fill.setColor(Colours.scaleAlpha(0x40000000, a));
            canvas.drawRect(tx, y + 80, tx + pw, y + 90, fill);
            fill.setColor(withAlpha(Color.rgb(120, 200, 40), a));
            canvas.drawRect(tx, y + 80, tx + pw * pct, y + 90, fill);
            if (g.lastPlayed.length() >= 10) {
                text.setTextSize(20);
                drawSharp(canvas, "Last played " + g.lastPlayed.substring(0, 10), tx, y + 118);
            }
        } else if (r.desc != null) {
            text.setTextSize(22);
            drawWrapped(canvas, r.desc, l + 16, y + (art != null ? 148 : 20), rt - l - 32, 29, b - 14);
        }
    }

    private static int scrollFor(int sel, int scroll, int n, float top, float bottom) {
        int visible = Math.max(1, (int) ((bottom - top) / ROW_H));
        if (sel < scroll) scroll = sel;
        if (sel >= scroll + visible) scroll = sel - visible + 1;
        return Math.max(0, Math.min(scroll, Math.max(0, n - visible)));
    }

    /** The list; {@code above} when the selection is on the gamer card over it. */
    private void drawRows(Canvas canvas, List<Blade.Row> rows, int sel, boolean above, int scroll, float x, float w,
                          float top, float bottom, int ink, int a) {
        int visible = Math.max(1, (int) ((bottom - top) / ROW_H));
        // the rows sit in a recessed panel that parts around the selected row, which stands out of it and
        // opens onto the right side; the panel above ends in a rounded corner, the one below starts in one
        int k0 = sel - scroll;
        boolean showing = sel >= 0 && k0 >= 0 && k0 < visible;
        float listEnd = top + Math.min(visible, rows.size() - scroll) * ROW_H;
        float selTop = showing ? top + k0 * ROW_H : above ? top : listEnd;
        if (showing && selTop > top + 1) recess(canvas, x, top, x + w, selTop - 1, false, a);
        if (showing && selTop + ROW_H < bottom - 4) recess(canvas, x, selTop + ROW_H + 1, x + w, bottom - 4, true, a);
        if (!showing && selTop < bottom - 4) recess(canvas, x, selTop, x + w, bottom - 4, true, a);
        if (showing) selection(canvas, x, selTop, w, a);
        // the fine line along the top of the list
        separator(canvas, x, x + w - 8, top, a);
        // when a list mixes glyphs and app icons, the glyphs sit centred in the app icons' slot so all the
        // titles start at one indent
        boolean apps = false;
        for (Blade.Row r : rows) apps |= r.icon == null && (r.art != null || r.artSource != null);
        float glyphX = apps ? x + 38 : x + 28, textX = apps ? x + 76 : x + 60;
        for (int k = 0; k < visible && scroll + k < rows.size(); k++) {
            int i = scroll + k;
            Blade.Row r = rows.get(i);
            float y = top + k * ROW_H;
            boolean on = i == sel;
            // the engraved line under each row (none under the selection: the panel's rim is there)
            if (!on) separator(canvas, x, x + w - 8, y + ROW_H, a);
            float tx = x + 12;
            Bitmap ic = r.icon != null ? asset("icons/" + r.icon) : null;
            if (ic != null) {
                img.setAlpha(a);
                rect.set(glyphX - 22, y + ROW_H / 2 - 22, glyphX + 22, y + ROW_H / 2 + 22);
                // focused, the tile and text move two pixels left, as if scaled up (style guide, Flex buttons)
                if (on) rect.offset(-2, 0);
                canvas.drawBitmap(ic, null, rect, img);
                tx = textX;
            } else if (r.art() != null) {
                img.setAlpha(a);
                Bitmap ra = r.art();
                float h = 34, wArt = h * ra.getWidth() / ra.getHeight();
                rect.set(x + 8, y + ROW_H / 2 - h / 2, x + 8 + Math.min(wArt, 60), y + ROW_H / 2 + h / 2);
                drawFit(canvas, ra, rect);
                tx = x + 76;
            }
            text.setTextAlign(Paint.Align.LEFT);
            text.setTextSize(ROW_SIZE);
            text.setColor(withAlpha(on ? DARK_INK : ink, a));
            String v = r.value != null ? r.value.get() : null;
            float maxW = (v != null ? w * 0.62f : w - 10) - (tx - x);
            // dash text: near-black with a faint light drop shadow (style guide: R235 G235 B235 A90)
            text.setShadowLayer(1, 0, 1.5f, Color.argb(a * 90 / 255, 235, 235, 235));
            drawSharp(canvas, ellipsize(r.title, maxW), on ? tx - 2 : tx, y + ROW_H / 2 + 10);
            text.clearShadowLayer();
            if (v != null) {
                text.setTextAlign(Paint.Align.RIGHT);
                text.setTextSize(20);
                text.setColor(withAlpha(on ? DARK_INK : ink, a * 200 / 255));
                drawSharp(canvas, ellipsize(v, w * 0.36f), x + w - 12, y + ROW_H / 2 + 7);
            }
        }
        // more above or below
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(18);
        text.setColor(withAlpha(ink, a * 200 / 255));
        if (scroll > 0) drawSharp(canvas, "▲", x + w - 30, top - 6);
        if (scroll + visible < rows.size()) drawSharp(canvas, "▼", x + w - 30, top + visible * ROW_H + 18);
    }

    /** An engraved line (a dark line over a light one) that fades in at its left end. */
    private void separator(Canvas canvas, float l, float r, float y, int a) {
        local.setScale(r - l, 1);
        local.postTranslate(l, 0);
        sepDark.setLocalMatrix(local);
        sepLight.setLocalMatrix(local);
        line.setStrokeWidth(1.5f);
        line.setAlpha(a);
        line.setShader(sepDark);
        canvas.drawLine(l, y - 1.5f, r, y - 1.5f, line);
        line.setShader(sepLight);
        canvas.drawLine(l, y, r, y, line);
        line.setShader(null);
    }

    private final Shader sepDark = new LinearGradient(0, 0, 1, 0, new int[] {0x00000000, 0x50000000, 0x50000000},
            new float[] {0, 0.08f, 1}, Shader.TileMode.CLAMP);
    private final Shader sepLight = new LinearGradient(0, 0, 1, 0, new int[] {0x00FFFFFF, 0x46FFFFFF, 0x46FFFFFF},
            new float[] {0, 0.08f, 1}, Shader.TileMode.CLAMP);

    private final android.graphics.Path recessPath = new android.graphics.Path();
    private final float[] radii = new float[8];

    /**
     * A stretch of the recessed list panel, as on the console: no left edge, just a faint darkening, and
     * a shadowed rim down the right side that turns through a rounded corner where it meets the selection
     * (bottom right above it, top right below it) and fades out toward the left.
     */
    private void recess(Canvas canvas, float l, float t, float r, float b, boolean below, int a) {
        java.util.Arrays.fill(radii, 0);
        int corner = below ? 2 : 4;   // top-right or bottom-right in addRoundRect's order
        radii[corner] = radii[corner + 1] = 9;
        // the far end (the bottom of the lower stretch, the top of the upper one) has no edge: the path
        // runs past it and the clip stops it there
        rect.set(l - 30, below ? t : t - 40, r, below ? b + 40 : b);
        recessPath.reset();
        recessPath.addRoundRect(rect, radii, android.graphics.Path.Direction.CW);
        // drawn in a layer so the whole panel can fade out away from the selection, as on the console
        rect.set(l, below ? t - 4 : t, r + 8, below ? b : b + 4);
        canvas.saveLayer(rect, null);
        canvas.clipRect(rect);
        fill.setColor(Color.argb(a * 14 / 255, 0, 0, 0));
        canvas.drawPath(recessPath, fill);
        local.setScale(r - l, 1);
        local.postTranslate(l, 0);
        rimFade.setLocalMatrix(local);
        // a soft blurred shadow just inside the rim, strongest toward the corner
        canvas.save();
        canvas.clipPath(recessPath);
        if (rimShadow.getMaskFilter() == null) {
            rimShadow.setMaskFilter(new android.graphics.BlurMaskFilter(5, android.graphics.BlurMaskFilter.Blur.NORMAL));
            rimShadow.setStyle(Paint.Style.STROKE);
        }
        rimShadow.setShader(rimFade);
        rimShadow.setAlpha(a);
        rimShadow.setStrokeWidth(9);
        canvas.drawPath(recessPath, rimShadow);
        canvas.restore();
        // the rim itself, a fine dark line
        line.setShader(rimFade);
        line.setAlpha(a * 200 / 255);
        line.setStrokeWidth(1.4f);
        canvas.drawPath(recessPath, line);
        line.setShader(null);
        // fade: full at the selection, gone by the far end
        local.setScale(1, below ? b - t : t - b);
        local.postTranslate(0, below ? t : b);
        panelFade.setLocalMatrix(local);
        fadePaint.setShader(panelFade);
        canvas.drawRect(l - 2, t - 6, r + 10, b + 6, fadePaint);
        canvas.restore();
    }

    private final Shader panelFade = new LinearGradient(0, 0, 0, 1, new int[] {0xFF000000, 0xE0000000, 0x00000000},
            new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP);
    private final Paint fadePaint = new Paint();
    {
        fadePaint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
    }

    private final Paint rimShadow = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** The rim's darkness across the panel: nothing at the left, full at the right edge. */
    private final Shader rimFade = new LinearGradient(0, 0, 1, 0, new int[] {0x00000000, 0x78000000, 0x84000000, 0xA0000000},
            new float[] {0, 0.12f, 0.6f, 1}, Shader.TileMode.CLAMP);


    /**
     * The selected row, matched to a capture of the console: white, flat from top to bottom, rising in a
     * straight ramp from nothing at the list's left edge to about two thirds at the middle of the row and
     * falling the same way to nothing at the list's right edge, where it meets the right side.
     */
    private void selection(Canvas canvas, float x, float y, float w, int a) {
        // it carries a little past the list's edge before it's gone
        float r = x + w + 10;
        local.setScale(r - x, 1);
        local.postTranslate(x, 0);
        selGlow.setLocalMatrix(local);
        fill.setShader(selGlow);
        fill.setAlpha(a);
        canvas.drawRect(x, y + 1, r, y + ROW_H, fill);
        fill.setShader(null);
        fill.setAlpha(255);
    }

    private final Shader selGlow = new LinearGradient(0, 0, 1, 0,
            new int[] {0x00FFFFFF, 0x08FFFFFF, 0x34FFFFFF, 0x70FFFFFF, 0x9CFFFFFF, 0xB0FFFFFF, 0xACFFFFFF, 0x90FFFFFF,
                    0x64FFFFFF, 0x40FFFFFF, 0x1EFFFFFF, 0x00FFFFFF},
            new float[] {0, 0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 0.97f, 1}, Shader.TileMode.CLAMP);

    private void drawDesc(Canvas canvas, Blade.Row r, float x, float y, float w, float maxY, int ink, int a, boolean heading) {
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(ROW_SIZE);
        text.setColor(withAlpha(ink, a));
        text.setShadowLayer(1, 0, 1.5f, Color.argb(a * 90 / 255, 235, 235, 235));
        if (heading && y <= maxY) {
            drawSharp(canvas, ellipsize(r.title, w), x, y);
            y += 35;
        }
        if (r.desc != null && y <= maxY) drawWrapped(canvas, r.desc, x, y, w, 30, maxY);
        text.clearShadowLayer();
    }

    /** Word-wrapped text clamped cleanly to {@code maxY}; "\n" starts a new line. */
    private void drawWrapped(Canvas canvas, String s, float x, float y, float w, float lh, float maxY) {
        if (w <= 20 || y > maxY) return;
        List<String> out = new ArrayList<>();
        for (String para : s.split("\n", -1)) {
            if (para.isEmpty()) {
                out.add("");
                continue;
            }
            String[] words = para.split(" ");
            StringBuilder cur = new StringBuilder();
            for (String word : words) {
                String tryLine = cur.length() == 0 ? word : cur + " " + word;
                if (text.measureText(tryLine) > w && cur.length() > 0) {
                    out.add(cur.toString());
                    cur = new StringBuilder(word);
                } else {
                    cur = new StringBuilder(tryLine);
                }
            }
            if (cur.length() > 0) out.add(cur.toString());
        }
        int maxLines = Math.max(1, (int) Math.floor((maxY - y) / lh) + 1);
        for (int i = 0; i < out.size() && i < maxLines; i++) {
            String lineText = out.get(i);
            if (!lineText.isEmpty()) {
                boolean truncated = (i == maxLines - 1 && i < out.size() - 1);
                String drawn = truncated ? ellipsize(lineText + "...", w) : ellipsize(lineText, w);
                drawSharp(canvas, drawn, x, y);
            }
            y += lh;
        }
    }

    /**
     * The gamer card: a sheet of white glass, as on the console, brightest a little left of centre and
     * clear at its right end; its header is a touch darker at the left. Inside, DashX360's layout: the
     * gamertag and a friend glyph, the gamer picture, reputation stars, Gamerscore with its "G", the zone.
     */
    private void drawCard(Canvas canvas, float x, float y, float w, boolean on, int a) {
        float h = 140, header = 34;
        // a soft shadow below it, kept outside the glass
        rect.set(x, y, x + w, y + h);
        cardPath.reset();
        cardPath.addRoundRect(rect, 8, 8, android.graphics.Path.Direction.CW);
        canvas.save();
        canvas.clipOutPath(cardPath);
        rect.set(x, y + 2, x + w, y + h + 3);
        cardShadow.setAlpha(a * 0x50 / 255);
        canvas.drawRoundRect(rect, 8, 8, cardShadow);
        canvas.restore();
        rect.set(x, y, x + w, y + h);
        local.setScale(w, 1);
        local.postTranslate(x, 0);
        cardSheen.setLocalMatrix(local);
        cardHeader.setLocalMatrix(local);
        fill.setShader(cardSheen);
        // selected, it is lit as in the captures; otherwise the glass is fainter
        fill.setAlpha(on ? a : a * 150 / 255);
        canvas.drawRoundRect(rect, 8, 8, fill);
        canvas.save();
        canvas.clipRect(x, y, x + w, y + header);
        fill.setAlpha(a);
        fill.setShader(cardHeader);
        canvas.drawRoundRect(rect, 8, 8, fill);
        canvas.restore();
        fill.setShader(null);
        fill.setAlpha(255);
        line.setStrokeWidth(1);
        line.setColor(Colours.scaleAlpha(0x22000000, a));
        canvas.drawLine(x + 2, y + header, x + w - 2, y + header, line);
        line.setColor(Colours.scaleAlpha(0x60FFFFFF, a));
        canvas.drawLine(x + 6, y + 1.5f, x + w - 6, y + 1.5f, line);
        canvas.drawLine(x + 2, y + header + 1, x + w - 2, y + header + 1, line);
        line.setStrokeWidth(1.5f);
        line.setColor(Colours.scaleAlpha(0x66102010, a));
        canvas.drawRoundRect(rect, 8, 8, line);

        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(27);
        text.setColor(withAlpha(0xFF111111, a));
        drawSharp(canvas, ellipsize(Gamer.tag(), w - 60), x + 12, y + 28);
        Bitmap friend = asset("icons/live_friends.png");
        if (friend != null) {
            img.setAlpha(a);
            rect.set(x + w - 34, y + 5, x + w - 10, y + 31);
            drawFit(canvas, friend, rect);
        }
        // the gamer picture in its frame
        float px = x + 14, py = y + 44;
        img.setAlpha(a);
        rect.set(px, py, px + 78, py + 78);
        canvas.drawBitmap(Gamer.picture(), null, rect, img);
        line.setStrokeWidth(2);
        line.setColor(Colours.scaleAlpha(0x7D5F6A62, a));
        canvas.drawRect(rect, line);

        float tx = x + 14 + 84, right = x + w - 10, row = 27;
        text.setTextSize(24);
        text.setColor(withAlpha(0xFF101010, a));
        float base = y + 44 + 20;
        drawSharp(canvas, "Rep", tx, base);
        for (int i = 0; i < 5; i++) drawStar(canvas, right - 35 * (4 - i) - 14, base - 9, i < REP, a);
        Bitmap g = asset("icons/gscore.png");
        float gx = tx;
        if (g != null) {
            img.setAlpha(a);
            rect.set(tx, base + row - 21, tx + 24, base + row + 3);
            canvas.drawBitmap(g, null, rect, img);
            gx = tx + 25;
        }
        drawSharp(canvas, "amerscore", gx, base + row);
        drawSharp(canvas, "Zone", tx, base + row * 2);
        text.setTextAlign(Paint.Align.RIGHT);
        drawSharp(canvas, Gamer.score(), right - 5, base + row);
        drawSharp(canvas, "Recreation", right, base + row * 2);
    }

    private final android.graphics.Path star = new android.graphics.Path();
    /** The card's glass, measured across a console capture: white at these strengths, left to right. */
    private final Shader cardSheen = new LinearGradient(0, 0, 1, 0,
            new int[] {0x6EFFFFFF, 0x7EFFFFFF, 0x9CFFFFFF, 0xBAFFFFFF, 0xAEFFFFFF, 0x8AFFFFFF, 0x5AFFFFFF, 0x26FFFFFF, 0x10FFFFFF},
            new float[] {0, 0.21f, 0.34f, 0.46f, 0.56f, 0.67f, 0.8f, 0.9f, 1}, Shader.TileMode.CLAMP);
    /** The card's header: a gold tint over the glass (style guide, Live blade), a touch deeper at its ends. */
    private final Shader cardHeader = new LinearGradient(0, 0, 1, 0,
            new int[] {0x78E0A830, 0x60F0C860, 0x58F5D070, 0x60F0C860, 0x78E0A830},
            new float[] {0, 0.12f, 0.5f, 0.88f, 1}, Shader.TileMode.CLAMP);
    private final Paint cardShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path cardPath = new android.graphics.Path();

    {
        cardShadow.setColor(Color.BLACK);
        cardShadow.setMaskFilter(new android.graphics.BlurMaskFilter(4, android.graphics.BlurMaskFilter.Blur.NORMAL));
    }

    /**
     * A reputation star, as DashX360 sets them: a solid five-point star in gold (#D2BD29) over a dark
     * gold shadow one pixel down and right (#645727). Stars not earned are faint.
     */
    private void drawStar(Canvas canvas, float cx, float cy, boolean earned, int a) {
        star.reset();
        float outer = 13.5f, inner = outer * 0.42f;
        for (int p = 0; p < 10; p++) {
            double ang = Math.PI / 2 + p * Math.PI / 5;
            float r = p % 2 == 0 ? outer : inner;
            float x = cx + (float) (r * Math.cos(ang)), y = cy - (float) (r * Math.sin(ang));
            if (p == 0) star.moveTo(x, y); else star.lineTo(x, y);
        }
        star.close();
        if (earned) {
            canvas.save();
            canvas.translate(1, 1);
            fill.setColor(Colours.scaleAlpha(0xCC645727, a));
            canvas.drawPath(star, fill);
            canvas.restore();
            fill.setColor(Colours.scaleAlpha(0xFFD2BD29, a));
            canvas.drawPath(star, fill);
        } else {
            // an unearned star is clear glass with a darker outline (style guide, Live blade)
            fill.setColor(Colours.scaleAlpha(0x26FFFFFF, a));
            canvas.drawPath(star, fill);
            line.setStrokeWidth(1.6f);
            line.setStrokeJoin(Paint.Join.ROUND);
            line.setColor(Colours.scaleAlpha(0xB0806E52, a));
            canvas.drawPath(star, line);
            line.setStrokeJoin(Paint.Join.MITER);
        }
    }

    /**
     * The Xbox LIVE tile under the Xbox LIVE blade's rows: a dark glass plate, rings rippling out from its
     * left edge, and the logo.
     */
    private void drawLiveTile(Canvas canvas, float x, float y, float w, int a) {
        float h = 92;
        rect.set(x, y, x + w, y + h);
        fill.setColor(Colours.scaleAlpha(0xD45C5F5F, a));
        canvas.drawRoundRect(rect, 8, 8, fill);
        canvas.save();
        canvas.clipRect(rect);
        fill.setShader(tileGloss);
        local.setScale(1, h);
        local.postTranslate(0, y);
        tileGloss.setLocalMatrix(local);
        fill.setAlpha(a * 56 / 255);
        canvas.drawRect(rect, fill);
        fill.setShader(null);
        fill.setAlpha(255);
        drawRings(canvas, x, y + h / 2, h, a);
        canvas.restore();
        line.setStrokeWidth(2);
        line.setColor(Colours.scaleAlpha(0x87434644, a));
        rect.set(x, y, x + w, y + h);
        canvas.drawRoundRect(rect, 8, 8, line);
        Bitmap logo = asset("icons/live_stack.png");
        if (logo != null) {
            img.setAlpha(a);
            float lh = 70, lw = lh * logo.getWidth() / logo.getHeight();
            float cx = x + w / 2 + 11;
            rect.set(cx - lw / 2, y + (h - lh) / 2, cx + lw / 2, y + (h + lh) / 2);
            canvas.drawBitmap(logo, null, rect, img);
        }
    }

    /** DashX360's BladeRingBackground: four green-gold rings growing out from the left edge, 2.4 s apart. */
    private void drawRings(Canvas canvas, float x, float cy, float h, int a) {
        float base = Math.min(h * 0.29f, 54), grow = Math.min(h * 0.55f, 70);
        double seconds = SystemClock.uptimeMillis() / 1000.0;
        line.setStrokeWidth(1.8f);
        for (int i = 0; i < 4; i++) {
            double cycle = (seconds / 2.4 + i / 4.0) % 1;
            int ra = (int) (185 * Math.sin(Math.PI * cycle));
            line.setColor(Color.argb(ra * a / 255, 181, 204, 40));
            canvas.drawCircle(x - base * 0.32f, cy, base + (float) cycle * grow, line);
        }
    }

    /**
     * The Open Tray bar, as on the console: a faint glass pill engraved into the blade (a dark line with a
     * light one outside it), a larger engraved ring around its rounded left end, and the eject glyph
     * embossed inside that end. Lit like a row when selected.
     */
    private void drawTray(Canvas canvas, Blade.Row tray, float faceL, float faceR, boolean on, int ink, int a) {
        float cy = TRAY_Y, cx = faceL + 60, half = 22, ring = 36;
        float left = cx - half, right = faceR - 66;
        rect.set(left, cy - half, right, cy + half);
        if (on) {
            local.setScale((right - left) / 400f, 1);
            local.postTranslate(left, 0);
            highlight.setLocalMatrix(local);
            fill.setShader(highlight);
        } else {
            local.setScale(1, half * 2);
            local.postTranslate(0, cy - half);
            trayGloss.setLocalMatrix(local);
            fill.setShader(trayGloss);
        }
        fill.setAlpha(a);
        canvas.drawRoundRect(rect, half, half, fill);
        fill.setShader(null);
        fill.setAlpha(255);
        trayShadow(canvas, a, true, half);
        engrave(canvas, a, true, half);
        rect.set(cx - ring, cy - ring, cx + ring, cy + ring);
        fill.setColor(Colours.scaleAlpha(0x0CFFFFFF, a));
        canvas.drawOval(rect, fill);
        trayShadow(canvas, a, false, ring);
        engrave(canvas, a, false, ring);
        // the glyph: a triangle pointing left and a bar, pale with a dark edge
        float gx = cx + 4;
        trayGlyph.reset();
        trayGlyph.moveTo(gx + 2, cy - 6.5f);
        trayGlyph.lineTo(gx + 2, cy + 6.5f);
        trayGlyph.lineTo(gx - 7, cy);
        trayGlyph.close();
        trayGlyph.addRect(gx + 4, cy - 6.5f, gx + 7, cy + 6.5f, android.graphics.Path.Direction.CW);
        fill.setColor(Colours.scaleAlpha(0x3CFFFFFF, a));
        canvas.drawPath(trayGlyph, fill);
        line.setStrokeWidth(1.2f);
        line.setColor(Colours.scaleAlpha(0x6A1E3A1E, a));
        canvas.drawPath(trayGlyph, line);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(ROW_SIZE - 1);
        text.setColor(withAlpha(on ? DARK_INK : ink, a));
        text.setShadowLayer(1, 0, 1.5f, Color.argb(a * 90 / 255, 235, 235, 235));
        drawSharp(canvas, tray.title, on ? cx + 50 : cx + 52, cy + 9);
        text.clearShadowLayer();
    }

    /**
     * The soft shade inside the lower edge of {@code rect}, as if the glass were raised: its outline,
     * blurred and nudged down, clipped to the shape.
     */
    private void trayShadow(Canvas canvas, int a, boolean pill, float radius) {
        if (softShadow.getMaskFilter() == null) {
            softShadow.setMaskFilter(new android.graphics.BlurMaskFilter(2.5f, android.graphics.BlurMaskFilter.Blur.NORMAL));
            softShadow.setStyle(Paint.Style.STROKE);
            softShadow.setStrokeWidth(4);
        }
        softShadow.setColor(Colours.scaleAlpha(0x46102810, a));
        canvas.save();
        trayClip.reset();
        if (pill) trayClip.addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW);
        else trayClip.addOval(rect, android.graphics.Path.Direction.CW);
        canvas.clipPath(trayClip);
        canvas.translate(0, -2.5f);
        if (pill) canvas.drawRoundRect(rect, radius, radius, softShadow); else canvas.drawOval(rect, softShadow);
        canvas.restore();
    }

    private final Paint softShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path trayClip = new android.graphics.Path();

    /** Outlines {@code rect} as an engraved line: dark, with a fainter light line just outside it. */
    private void engrave(Canvas canvas, int a, boolean pill, float radius) {
        rect.inset(-1.5f, -1.5f);
        line.setStrokeWidth(1.2f);
        line.setColor(Colours.scaleAlpha(0x34FFFFFF, a));
        if (pill) canvas.drawRoundRect(rect, radius + 1.5f, radius + 1.5f, line); else canvas.drawOval(rect, line);
        rect.inset(1.5f, 1.5f);
        line.setStrokeWidth(1.6f);
        line.setColor(Colours.scaleAlpha(0x6A1E3A1E, a));
        if (pill) canvas.drawRoundRect(rect, radius, radius, line); else canvas.drawOval(rect, line);
    }

    private final android.graphics.Path trayGlyph = new android.graphics.Path();

    /** Reputation, out of five stars. */
    private static final int REP = 1;

    /** A row's art in the logo's place: fitted to the box and centred on the same point as the logos. */
    private void drawArt(Canvas canvas, Bitmap art, float x, float y, float w, float h, int a) {
        float sc = Math.min(w / art.getWidth(), h / art.getHeight());
        float aw = art.getWidth() * sc, ah = art.getHeight() * sc;
        float cx = x + w / 2 - 20, cy = y + h / 2;
        img.setAlpha(a);
        rect.set(cx - aw / 2, cy - ah / 2, cx + aw / 2, cy + ah / 2);
        canvas.drawBitmap(art, null, rect, img);
    }

    private void drawLogo(Canvas canvas, Blade.Logo logo, float x, float y, float w, float h, int a) {
        String file = logo == Blade.Logo.LIVE ? "icons/live_stack.png" : logo == Blade.Logo.XBOX360
                ? "icons/logo_xbox360.png" : "icons/ico_32x_marketplace.png";
        Bitmap bmp = asset(file);
        if (bmp == null) return;
        img.setAlpha(a);
        // the console's size and place: about 105 tall, centred a little below the box's middle
        float sh = logo == Blade.Logo.MARKETPLACE ? 100 : 105;
        float sw = sh * bmp.getWidth() / bmp.getHeight();
        if (sw > w) { sw = w; sh = sw * bmp.getHeight() / bmp.getWidth(); }
        float cx = x + w / 2 - 25, cy = y + h / 2 + 6;
        rect.set(cx - sw / 2, cy - sh / 2, cx + sw / 2, cy + sh / 2);
        canvas.drawBitmap(bmp, null, rect, img);
    }

    /** Draw a bitmap inside a box, keeping its shape. */
    private void drawFit(Canvas canvas, Bitmap b, RectF box) {
        float s = Math.min(box.width() / b.getWidth(), box.height() / b.getHeight());
        float w = b.getWidth() * s, h = b.getHeight() * s;
        float l = box.left, t = box.top + (box.height() - h) / 2;
        rect.set(l, t, l + w, t + h);
        canvas.drawBitmap(b, null, rect, img);
    }

    /** The controller hints along the bottom band: X Options / Up Next (apps), and B Back / A Select. */
    private void drawHints(Canvas canvas, float faceL, float faceR, String xHint, boolean back, int a) {
        text.setTextSize(HINT_SIZE);
        text.setColor(withAlpha(Color.WHITE, a));
        text.setShadowLayer(2, 0, 1, Color.argb(a / 3, 0, 0, 0));
        // placed as on the console: Y up and to the right of X at the title's left, B up and to the left
        // of A at the right
        drawButton(canvas, "Y", faceL + 60, 618, 13, false, a);
        if (xHint != null) {
            drawButton(canvas, "X", faceL + 40, 649, 14, true, a);
            text.setTextAlign(Paint.Align.LEFT);
            drawSharp(canvas, xHint, faceL + 60, 659);
        } else {
            drawButton(canvas, "X", faceL + 40, 649, 13, false, a);
        }
        float ax = faceR - 64;
        text.setTextAlign(Paint.Align.RIGHT);
        if (back) {
            drawButton(canvas, "B", ax, 622, 13, true, a);
            drawSharp(canvas, "Back", ax - 18, 631);
        } else {
            drawButton(canvas, "B", ax - 19, 617, 13, false, a);
        }
        drawButton(canvas, "A", ax, 648, 15, true, a);
        drawSharp(canvas, "Select", ax - 19, 658);
        text.clearShadowLayer();
    }

    private void drawButton(Canvas canvas, String letter, float cx, float cy, float r, boolean active, int a) {
        if (!active) {
            // an unused button, as on the console: a pale grey disc with a grey rim and letter
            fill.setColor(Color.argb(a * 200 / 255, 214, 214, 218));
            canvas.drawCircle(cx, cy, r, fill);
            line.setStrokeWidth(1.5f);
            line.setColor(Color.argb(a * 170 / 255, 128, 128, 134));
            canvas.drawCircle(cx, cy, r - 0.75f, line);
            int keepC = text.getColor();
            Paint.Align keepA = text.getTextAlign();
            float keepS = text.getTextSize();
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(r * 1.3f);
            text.setColor(Color.argb(a * 220 / 255, 110, 110, 116));
            drawSharp(canvas, letter, cx, cy + r * 0.46f);
            text.setColor(keepC);
            text.setTextAlign(keepA);
            text.setTextSize(keepS);
            return;
        }
        Bitmap orb = asset("icons/" + letter + "-Button.png");
        if (orb != null) {
            int was = img.getAlpha();
            img.setAlpha(a);
            rect.set(cx - r, cy - r, cx + r, cy + r);
            canvas.drawBitmap(orb, null, rect, img);
            img.setAlpha(was);
        }
        int keep = text.getColor();
        Paint.Align align = text.getTextAlign();
        float size = text.getTextSize();
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(r * 1.25f);
        // the letter in the button's own dark ink (DashX360's BladePadGlyph: #152B1A)
        text.setColor(Color.argb(a, 21, 43, 26));
        text.setFakeBoldText(true);
        drawSharp(canvas, letter, cx, cy + r * 0.45f);
        text.setFakeBoldText(false);
        text.setColor(keep);
        text.setTextAlign(align);
        text.setTextSize(size);
    }

    /**
     * Text at the screen's own pixel size. The text space is scaled up to the screen, and glyphs drawn
     * through that scale come out soft on the TV, so each line undoes the scale around its origin and is
     * drawn at the larger size instead.
     */
    private void drawSharp(Canvas canvas, String s, float x, float y) {
        float k = getWidth() / W;
        if (k == 1) {
            canvas.drawText(s, x, y, text);
            return;
        }
        float size = text.getTextSize();
        canvas.save();
        canvas.scale(1 / k, 1 / k, x, y);
        text.setTextSize(size * k);
        canvas.drawText(s, x, y, text);
        text.setTextSize(size);
        canvas.restore();
    }

    // ---------------------------------------------------------------- textures

    Bitmap asset(String path) {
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

    // ---------------------------------------------------------------- helpers

    private String ellipsize(String s, float max) {
        if (text.measureText(s) <= max) return s;
        String e = "…";
        int n = s.length();
        while (n > 1 && text.measureText(s, 0, n) + text.measureText(e) > max) n--;
        return s.substring(0, n).trim() + e;
    }

    private static int withAlpha(int c, int a) { return (c & 0x00FFFFFF) | (Math.max(0, Math.min(255, a)) << 24); }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float clamp01(float v) { return Math.max(0, Math.min(1, v)); }

}
