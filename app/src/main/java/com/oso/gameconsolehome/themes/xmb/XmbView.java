package com.oso.gameconsolehome.themes.xmb;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.CornerPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.PathInterpolator;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.Selection;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws and drives the XMB: the category row, the selected category's column, submenus, the options panel,
 * the top-right info box and the boot logo. The wave behind it is {@link WaveRenderer}.
 *
 * Every position and size is the late-firmware XMB's, as measured from 1920 x 1080 captures by MaXMB
 * (src/js/xmb-shared.js, styles.css; MIT, MaxiBono) and checked against the reference video
 * (youtube.com/watch?v=zQDGzpmLujk): the selected category and its column on a spine at x 566, the
 * category row at y 290, the selected item at y 505, the next one at 680, the previous one above the row
 * at 120, 80 px between rows.
 */
final class XmbView extends View {
    interface Listener {
        void onMove();
        void onSelect(Xmb.Item item);
        void onBack(boolean handled);
        /** The options for an item (held OK, or Menu): an item whose options/pick describe them, or null. */
        Xmb.Item onOptions(Xmb.Item item);
    }

    // ---- layout, as fractions of a 1920 x 1080 screen
    private static final float SPINE_X = 0.295f, CAT_Y = 290 / 1080f, CAT_SEL_Y = 281 / 1080f,
            CAT_GAP_SEL = 210 / 1920f, CAT_GAP = 199 / 1920f, ITEM_SPINE_Y = 505 / 1080f, ITEM_BELOW_Y = 680 / 1080f,
            ITEM_ABOVE_Y = 120 / 1080f, ITEM_PITCH = 80 / 1080f, GAME_PITCH = 96 / 1080f;
    private static final float CAT_ICON = 0.1125f, CAT_ICON_SEL = 0.1651f, CAT_LABEL_DY = 0.0566f, CAT_LABEL = 0.0204f,
            ITEM_ICON = 0.077f, ITEM_ICON_SEL = 0.1664f, ART_H = 0.0445f, ART_H_SEL = 0.0775f,
            LABEL_DX = 0.0604f, LABEL_DX_ART = 0.1021f, TITLE = 0.0295f, SUBTITLE = 0.0186f, VALUE = 0.0155f,
            VALUE_DX = 0.342f;
    // drilled submenu (Music > album capture): open list at x 625, parent's anchor at 303, back arrow at 425
    private static final float DRILL_X = 625 / 1920f, ANCHOR_X = 303 / 1920f, ARROW_X = 425 / 1920f;
    private static final PathInterpolator MOVE = new PathInterpolator(.34f, 1.08f, .42f, 1f);

    private final Listener listener;
    private final WatchNext watchNext;
    private final Typeface rodin;
    private final Map<String, Bitmap> icons = new HashMap<>();
    private final Paint iconPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Rect src = new Rect(), dst = new Rect();
    private final Drawable psMark;
    private Bitmap ps3Word;

    private List<Xmb.Column> columns;
    private final Tween catF = new Tween();
    private final Map<Object, Tween> scroll = new HashMap<>();
    private final Deque<Level> drill = new ArrayDeque<>();
    private final Tween drillF = new Tween();
    /** The submenu being closed, drawn while it fades out. */
    private Level leaving;
    private Xmb.Item okPending;
    private static final java.util.Set<String> IDLE_COLS = new java.util.HashSet<>(java.util.Arrays.asList(
            "photo", "music", "video", "game", "network", "psn"));
    private long lastInput = SystemClock.uptimeMillis();
    private int iconTint = 0xFFD8E4F0;
    private final Map<String, Bitmap> glassCache = new HashMap<>();
    private int glassTint;
    private String notice;
    private long noticeAt;
    private final PorterDuffColorFilter markFilter = new PorterDuffColorFilter(0xFFEBEBEB, PorterDuff.Mode.SRC_IN);

    // options panel & right-side Up Next preview fade
    private Xmb.Item optItem;
    /** The row the panel was opened on. */
    private Xmb.Item optRow;
    private String[] opts;
    private int optSel;
    private final Tween optF = new Tween(), panelF = new Tween(), previewF = new Tween();
    private String previewPkg;
    /** The preview's hairlines, fading out to the right: one unit wide, stretched to fit. */
    private final Shader hair = new LinearGradient(0, 0, 1, 0, 0x4CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP);
    private final Matrix hairAt = new Matrix();
    private final Path tri = new Path();

    // fades: the whole menu, and black over everything
    final Tween menuAlpha = new Tween(), curtain = new Tween();

    // boot logo (alphas set frame by frame by the intro)
    float markA, pA, sA, tA, subA, warnA;

    private static final class Level {
        final Xmb.Item parent;
        Level(Xmb.Item parent) { this.parent = parent; }
    }

    XmbView(Context c, Listener l, WatchNext watchNext) {
        super(c);
        listener = l;
        this.watchNext = watchNext;
        Typeface t;
        try {
            t = Typeface.createFromAsset(c.getAssets(), "xmb/fonts/rodin.ttf");
        } catch (RuntimeException e) {
            t = Typeface.SANS_SERIF;
        }
        rodin = t;
        text.setTypeface(rodin);
        text.setColor(Color.WHITE);
        psMark = c.getDrawable(R.drawable.ps_logo);
        ps3Word = asset("icons/ps3_logo.png");
        setFocusable(true);
        setFocusableInTouchMode(true);
        menuAlpha.set(1);
        curtain.set(0);
    }

    // ---------------------------------------------------------------- data

    void setColumns(List<Xmb.Column> cols, int selected) {
        String keepId = columns != null && !columns.isEmpty() ? columns.get(sel()).id : null;
        if (columns != null) for (Xmb.Column c : cols) for (Xmb.Column old : columns) if (old.id.equals(c.id)) c.keepSelection(old);
        // what was open in the column: its submenus from the outside in, and the options panel
        List<Xmb.Item> path = new ArrayList<>();
        for (Level l : drill) path.add(l.parent);
        Collections.reverse(path);
        Xmb.Item panelRow = optItem != null ? optRow : null;
        String choice = optItem != null ? opts[optSel] : null;
        columns = cols;
        scroll.clear();
        int s = selected;
        if (keepId != null) for (int i = 0; i < cols.size(); i++) if (cols.get(i).id.equals(keepId)) s = i;
        catF.set(Math.max(0, Math.min(cols.size() - 1, s)));
        drill.clear();
        drillF.set(0);
        closeOptions(false);
        for (Xmb.Column c : cols) {
            c.selected = Math.max(0, Math.min(c.items.size() - 1, c.selected));
            anim(c).set(c.selected);
        }
        if (cols.isEmpty() || !cols.get(sel()).id.equals(keepId)) path.clear();
        reopen(path, panelRow, choice);
        invalidate();
    }

    /** Opens the submenus and options panel again, as far down as their rows are still there. */
    private void reopen(List<Xmb.Item> path, Xmb.Item panelRow, String choice) {
        for (Xmb.Item was : path) {
            Xmb.Item now = find(was);
            if (now == null || now.children == null) return;
            now.selected = Selection.keep(now.children, Selection.at(was.children, was.selected), was.selected, Xmb.Item::same);
            drill.push(new Level(now));
            drillF.set(drill.size());
            anim(now).set(now.selected);
        }
        Xmb.Item row = panelRow != null ? find(panelRow) : null;
        Xmb.Item panel = row == null ? null : row.options != null ? row : listener.onOptions(row);
        if (panel == null || panel.options == null) return;
        openOptions(row, panel);
        panelF.set(1);
        for (int i = 0; i < opts.length; i++) if (opts[i].equals(choice)) optSel = i;
        optF.set(optSel);
    }

    /** The row of the open list that was this one. */
    private Xmb.Item find(Xmb.Item was) {
        if (columns.isEmpty()) return null;
        for (Xmb.Item it : currentList()) if (it.same(was)) return it;
        return null;
    }

    void setIconTint(int argb) {
        if (argb != iconTint) { iconTint = argb; invalidate(); }
    }

    private int sel() { return Math.round(catF.to); }

    String selectedColumnId() {
        return columns == null || columns.isEmpty() ? null : columns.get(sel()).id;
    }

    private Tween anim(Object key) {
        Tween a = scroll.get(key);
        if (a == null) { a = new Tween(); scroll.put(key, a); }
        return a;
    }

    Bitmap asset(String path) {
        Bitmap b = icons.get(path);
        if (b != null || icons.containsKey(path)) return b;
        if ("builtin:watchnext".equals(path)) {
            b = buildWatchNextIcon();
            icons.put(path, b);
            return b;
        }
        try (InputStream in = getContext().getAssets().open("xmb/" + path)) {
            b = BitmapFactory.decodeStream(in);
        } catch (Exception e) {
            b = null;
        }
        icons.put(path, b);
        return b;
    }

    /** Native PS3 XMB white-mask Play triangle, matching the 128x128 icon row's ~48% visual height and soft corners. */
    private static Bitmap buildWatchNextIcon() {
        int s = 128;
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.FILL);
        p.setPathEffect(new CornerPathEffect(7f));
        // Matched to icon_photo (0.48h) and icon_video (0.46h); shifted slightly right for optical center.
        Path tri = new Path();
        tri.moveTo(41f, 32f);
        tri.lineTo(95f, 64f);
        tri.lineTo(41f, 96f);
        tri.close();
        g.drawPath(tri, p);
        return bmp;
    }

    // ---------------------------------------------------------------- input

    boolean key(KeyEvent e) {
        if (columns == null || columns.isEmpty()) return false;
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
        boolean menu = k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_BUTTON_Y;
        boolean nav = ok || menu || k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
                || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_BUTTON_B;
        if (!nav) return false;
        lastInput = SystemClock.uptimeMillis();

        // OK opens on release; held, it opens the item's options instead (the PS3's Triangle menu)
        if (ok && optItem == null) {
            List<Xmb.Item> list = currentList();
            Xmb.Item it = list.isEmpty() ? null : list.get(Math.round(anim(currentKey()).to));
            if (down && e.getRepeatCount() == 0) {
                okPending = it;
            } else if (down && okPending != null && e.getRepeatCount() >= 1) {
                okPending = null;
                if (it != null) openItemOptions(it);
            } else if (!down) {
                if (okPending != null) activate(okPending);
                okPending = null;
            }
            invalidate();
            return true;
        }
        if (!down) return true;
        if (menu && optItem == null) {
            List<Xmb.Item> list = currentList();
            if (!list.isEmpty() && e.getRepeatCount() == 0) openItemOptions(list.get(Math.round(anim(currentKey()).to)));
            invalidate();
            return true;
        }

        if (optItem != null) {
            if (k == KeyEvent.KEYCODE_DPAD_UP && optSel > 0) { optSel--; optF.to(optSel, 200, MOVE); listener.onMove(); }
            else if (k == KeyEvent.KEYCODE_DPAD_DOWN && optSel < opts.length - 1) { optSel++; optF.to(optSel, 200, MOVE); listener.onMove(); }
            else if (ok && e.getRepeatCount() == 0) {
                Xmb.Item it = optItem;
                int pick = optSel;
                closeOptions(true);
                if (it.pick != null) it.pick.accept(pick);
                listener.onSelect(null);
            } else if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_BUTTON_B || k == KeyEvent.KEYCODE_DPAD_LEFT) {
                closeOptions(true);
                listener.onBack(true);
            }
            invalidate();
            return true;
        }

        List<Xmb.Item> list = currentList();
        Object key = currentKey();
        Tween a = anim(key);
        int cur = Math.round(a.to);
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (cur > 0) { a.to(cur - 1, 280, MOVE); setSelected(cur - 1); listener.onMove(); }
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (cur < list.size() - 1) { a.to(cur + 1, 280, MOVE); setSelected(cur + 1); listener.onMove(); }
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (!drill.isEmpty()) { popDrill(); listener.onBack(true); }
                else if (sel() > 0) { catF.to(sel() - 1, 340, MOVE); listener.onMove(); }
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (drill.isEmpty() && sel() < columns.size() - 1) { catF.to(sel() + 1, 340, MOVE); listener.onMove(); }
                else if (!list.isEmpty() && e.getRepeatCount() == 0) activate(list.get(cur));
                break;
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_BUTTON_B:
                if (!drill.isEmpty()) { popDrill(); listener.onBack(true); }
                else listener.onBack(false);
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }

    private void openItemOptions(Xmb.Item it) {
        Xmb.Item o = listener.onOptions(it);
        if (o == null || o.options == null) return;
        openOptions(it, o);
        listener.onSelect(null);
    }

    private void openOptions(Xmb.Item row, Xmb.Item it) {
        optRow = row;
        opts = it.options.get();
        optItem = it;
        optSel = 0;
        if (it.value != null) {
            String v = it.value.get();
            for (int i = 0; i < opts.length; i++) if (opts[i].equals(v)) optSel = i;
        }
        optF.set(optSel);
        panelF.to(1, 220, Tween.EASE);
    }

    private void activate(Xmb.Item it) {
        if (it.children != null) {
            leaving = null;
            drill.push(new Level(it));
            anim(it).set(it.selected);
            drillF.to(drill.size(), 300, Tween.EASE);
            listener.onSelect(null);
        } else if (it.options != null) {
            openOptions(it, it);
            listener.onSelect(null);
        } else {
            listener.onSelect(it);
        }
    }

    private void popDrill() {
        leaving = drill.pop();
        drillF.to(drill.size(), 260, Tween.EASE);
    }

    private void closeOptions(boolean animate) {
        optItem = null;
        if (animate) panelF.to(0, 180, Tween.EASE); else panelF.set(0);
    }

    /** The row the selection is on, or null while a panel is open or nothing is showing. */
    Xmb.Item focused() {
        if (columns == null || columns.isEmpty() || optItem != null || menuAlpha.to < 1) return null;
        List<Xmb.Item> list = currentList();
        if (list.isEmpty()) return null;
        int i = Math.round(anim(currentKey()).to);
        return i >= 0 && i < list.size() ? list.get(i) : null;
    }

    /** Count now as the last key (the menu just appeared). */
    void touch() {
        lastInput = SystemClock.uptimeMillis();
    }

    /** Leave any submenu or panel (e.g. when Home is pressed again). */
    void reset() {
        drill.clear();
        drillF.set(0);
        closeOptions(false);
        invalidate();
    }

    private List<Xmb.Item> currentList() {
        return drill.isEmpty() ? columns.get(sel()).items : drill.peek().parent.children;
    }

    private Object currentKey() {
        return drill.isEmpty() ? columns.get(sel()) : drill.peek().parent;
    }

    private void setSelected(int i) {
        if (drill.isEmpty()) columns.get(sel()).selected = i;
        else drill.peek().parent.selected = i;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        boolean moving = catF.step(now) | drillF.step(now) | optF.step(now) | panelF.step(now)
                | previewF.step(now) | menuAlpha.step(now) | curtain.step(now);
        for (Tween a : scroll.values()) moving |= a.step(now);
        float W = getWidth(), H = getHeight();
        float ma = menuAlpha.value;

        if (columns != null && ma > 0.001f) {
            float dr = Math.min(1, drillF.value);
            drawCategories(c, W, H, ma * (1 - dr * 0.82f), dr);
            drawColumns(c, W, H, ma, dr);
            if (!drill.isEmpty() || drillF.value > 0.001f) drawDrill(c, W, H, ma);
            if (panelF.value > 0.001f) drawOptions(c, W, H, ma * panelF.value);
            else if (drill.isEmpty() && drillF.value < 0.05f) drawAppPreviewCard(c, W, H, ma * (1 - dr));
            drawInfoBox(c, W, H, ma);
        }
        drawNotice(c, W, H);
        drawBootLogo(c, W, H);
        if (curtain.value > 0.001f) {
            fill.setColor(Color.argb(Math.round(curtain.value * 255), 0, 0, 0));
            c.drawRect(0, 0, W, H, fill);
        }
        // moving: every frame; still, the glow breathes and the clock ticks at 30 fps
        if (moving) postInvalidateOnAnimation(); else postInvalidateDelayed(33);
    }

    private float catX(float d, float W) {
        float a = Math.abs(d), s = Math.signum(d);
        float off = a <= 1 ? a * CAT_GAP_SEL : CAT_GAP_SEL + (a - 1) * CAT_GAP;
        return W * (SPINE_X + s * off);
    }

    private void drawCategories(Canvas c, float W, float H, float alpha, float dr) {
        if (alpha <= 0.001f) return;
        for (int i = 0; i < columns.size(); i++) {
            Xmb.Column col = columns.get(i);
            float d = i - catF.value;
            float x = catX(d, W);
            float near = clamp01(1 - Math.abs(d));
            float size = H * lerp(CAT_ICON, CAT_ICON_SEL, near);
            float y = H * lerp(CAT_Y, CAT_SEL_Y, near);
            if (x < -size || x > W + size) continue;
            float ia = alpha * lerp(0.72f, 0.9f, near);
            float scale = col.tint ? 1f : 0.865f;
            drawIcon(c, col.icon, col.tint, x, y, size * scale, size * scale, ia);
            float la = alpha * clamp01(1 - Math.abs(d) * 2) * (1 - dr);
            if (la > 0.01f) {
                text.setTextSize(H * CAT_LABEL);
                text.setTextAlign(Paint.Align.CENTER);
                text.setFakeBoldText(false);
                shadow(H);
                text.setAlpha(Math.round(la * 255));
                c.drawText(col.title, x, y + H * CAT_LABEL_DY + text.getTextSize() * 0.85f, text);
            }
        }
    }

    private void drawColumns(Canvas c, float W, float H, float alpha, float dr) {
        for (int i = 0; i < columns.size(); i++) {
            float d = i - catF.value;
            if (Math.abs(d) >= 1) continue;
            Xmb.Column col = columns.get(i);
            float ca = alpha * (1 - Math.abs(d));
            float x = catX(d, W);
            float pitch = col.wideRows ? GAME_PITCH : ITEM_PITCH;
            Tween a = anim(col);
            if (col.items.isEmpty()) continue;
            float idle = idleFade(col);
            for (int j = 0; j < col.items.size(); j++) {
                Xmb.Item it = col.items.get(j);
                float e = j - a.value;
                boolean anchor = j == col.selected;
                // drilled: the parent's chosen row slides left to the anchor, the rest fade
                float ix = anchor ? lerp(x, W * ANCHOR_X, dr) : x;
                float ra = anchor ? ca : ca * (1 - dr);
                drawItem(c, W, H, it, ix, e, pitch, ra, anchor ? 1 - dr : 1 - idle);
            }
            if (dr > 0.001f) drawIcon(c, "icons/arrow_left.png", true, W * ARROW_X, H * ITEM_SPINE_Y,
                    H * 0.03f, H * 0.03f, alpha * dr);
        }
    }

    private void drawDrill(Canvas c, float W, float H, float alpha) {
        Level top = drill.peek() != null ? drill.peek() : leaving;
        float dr = clamp01(drillF.value);
        if (top == null) return;
        Xmb.Item parent = top.parent;
        Tween a = anim(parent);
        float x = lerp(W * (SPINE_X + 0.1f), W * DRILL_X, dr);
        boolean wide = false;
        for (Xmb.Item it : parent.children) wide |= it.wide;
        float pitch = wide ? GAME_PITCH : ITEM_PITCH;
        for (int j = 0; j < parent.children.size(); j++) {
            drawItem(c, W, H, parent.children.get(j), x, j - a.value, pitch, alpha * dr, 1);
        }
    }

    /**
     * MaXMB's idle rule (xmb.js _armIdle): after 4 s without a key on one row of Photo, Music, Video,
     * Game, Network or PSN, the other rows' titles fade out over 0.8 s; any key brings them back.
     */
    private float idleFade(Xmb.Column col) {
        if (!IDLE_COLS.contains(col.id) || !drill.isEmpty() || optItem != null || columns.get(sel()) != col) return 0;
        long t = SystemClock.uptimeMillis() - lastInput - 4000;
        return t <= 0 ? 0 : clamp01(t / 800f);
    }

    private float itemY(float e, float pitch, float H) {
        if (e >= 1) return H * (ITEM_BELOW_Y + (e - 1) * pitch);
        if (e >= 0) return H * lerp(ITEM_SPINE_Y, ITEM_BELOW_Y, e);
        if (e >= -1) return H * lerp(ITEM_SPINE_Y, ITEM_ABOVE_Y, -e);
        return H * (ITEM_ABOVE_Y + (e + 1) * pitch);
    }

    private void drawItem(Canvas c, float W, float H, Xmb.Item it, float x, float e, float pitch, float alpha, float labelK) {
        if (alpha <= 0.002f) return;
        float y = itemY(e, pitch, H);
        if (y < -H * 0.15f || y > H * 1.15f) return;
        float s = clamp01(1 - Math.abs(e));
        float iconW, iconH;
        Bitmap wnArt = (it.watchNext != null && watchNext != null) ? watchNext.art(it.watchNext) : null;
        Bitmap art = wnArt != null ? wnArt : it.art;
        if (art != null && it.wide) {
            iconH = H * lerp(ART_H, ART_H_SEL, s);
            iconW = iconH * 16f / 9f;
            drawCoverBitmap(c, art, x, y, iconW, iconH, alpha);
            if (it.watchNext != null && it.watchNext.progress() > 0f) {
                drawProgressBar(c, x - iconW / 2, y + iconH / 2 - H * 0.005f, iconW, H * 0.005f, it.watchNext.progress(), alpha);
            }
        } else if (art != null) {
            iconH = iconW = H * lerp(ITEM_ICON, ITEM_ICON_SEL, s) * 0.72f;
            drawBitmap(c, art, x, y, iconW, iconH, alpha);
        } else if (it.watchNext != null) {
            iconH = H * lerp(ART_H, ART_H_SEL, s);
            iconW = iconH * 16f / 9f;
            int ac = it.watchNext.accentColor();
            fill.setColor(Color.argb(Math.round(alpha * 190), Color.red(ac) / 3 + 20, Color.green(ac) / 3 + 22, Color.blue(ac) / 3 + 30));
            rf.set(x - iconW / 2, y - iconH / 2, x + iconW / 2, y + iconH / 2);
            c.drawRoundRect(rf, H * 0.006f, H * 0.006f, fill);
            drawIcon(c, it.icon, true, x, y, iconH * 0.55f, iconH * 0.55f, alpha * 0.85f);
            if (it.watchNext.progress() > 0f) {
                drawProgressBar(c, x - iconW / 2, y + iconH / 2 - H * 0.005f, iconW, H * 0.005f, it.watchNext.progress(), alpha);
            }
        } else {
            float k = it.tint ? 1f : 0.72f;
            iconH = iconW = H * lerp(ITEM_ICON, ITEM_ICON_SEL, s) * k;
            drawIcon(c, it.icon, it.tint, x, y, iconW, iconH, alpha * lerp(0.85f, 1f, s));
        }
        float la = alpha * labelK;
        if (la <= 0.01f) return;
        float dx = ((art != null || it.watchNext != null) && it.wide) ? W * lerp(LABEL_DX, LABEL_DX_ART, s) : W * LABEL_DX;
        float tx = x + dx;
        boolean selected = Math.abs(e) < 0.5f;
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(H * TITLE);
        text.setFakeBoldText(selected);
        if (selected) glow(H); else shadow(H);
        text.setAlpha(Math.round(la * lerp(0.85f, 1f, s) * 255));
        float base = y + text.getTextSize() * 0.36f;
        float maxRight = (panelF.value > 0.01f || hasPreviewCard()) ? W * (1300 / 1920f) : W * (1840 / 1920f);
        float maxW = Math.max(120f, maxRight - tx);
        c.drawText(ellipsize(it.title, text, maxW), tx, base, text);
        if (selected && it.sub != null) {
            text.setFakeBoldText(false);
            shadow(H);
            text.setTextSize(H * SUBTITLE);
            text.setAlpha(Math.round(la * s * 0.9f * 255));
            c.drawText(ellipsize(it.sub, text, maxW), tx, base + H * 0.034f, text);
        }
        if (it.value != null) {
            String v = it.value.get();
            if (v != null) {
                text.setFakeBoldText(false);
                shadow(H);
                text.setTextSize(H * VALUE);
                text.setAlpha(Math.round(la * (selected ? 1f : 0.88f) * 255));
                c.drawText(v, x + W * VALUE_DX, y + text.getTextSize() * 0.36f, text);
            }
        }
    }

    /** The options panel at the right (Theme, Color...): a dark band from x 1325 with a hairline edge. */
    private void drawOptions(Canvas c, float W, float H, float alpha) {
        float left = W * (1325 / 1920f);
        fill.setColor(Color.argb(Math.round(alpha * 150), 0, 0, 0));
        c.drawRect(left, 0, W, H, fill);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1, H / 1080f));
        line.setColor(Color.argb(Math.round(alpha * 92), 255, 255, 255));
        c.drawLine(left, 0, left, H, line);
        if (opts == null) return;
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(H * 0.023f);
        float step = H * 0.052f;
        for (int i = 0; i < opts.length; i++) {
            float y = H * ITEM_SPINE_Y + (i - optF.value) * step;
            if (y < -step || y > H + step) continue;
            boolean selected = i == optSel;
            text.setFakeBoldText(selected);
            if (selected) glow(H); else shadow(H);
            text.setAlpha(Math.round(alpha * (selected ? 1f : 0.7f) * 255));
            c.drawText(opts[i], left + W * 0.035f, y + text.getTextSize() * 0.36f, text);
        }
    }

    /**
     * The top-right info box (MaXMB's measurements of 1920 x 1080 captures): x 1329 to the screen edge,
     * y 74 to 132, open on the right; a hairline edge with a soft bevel inward. PS Plus mark, avatar and
     * friends count on the left; date, time and the clock right-aligned so the clock ends at x 1805.
     */
    private void drawInfoBox(Canvas c, float W, float H, float alpha) {
        float kx = W / 1920f, ky = H / 1080f;
        float l = 1329 * kx, t = 74 * ky, b = 132 * ky, r = W + 4;
        fill.setColor(Color.argb(Math.round(alpha * 9), 0, 0, 0));
        rf.set(l, t, r, b);
        c.drawRoundRect(rf, 4 * ky, 4 * ky, fill);
        line.setStyle(Paint.Style.STROKE);
        // hairline edge (white 36 %) with a faint bevel fading ~5 px inward
        int[] bevel = {92, 20, 13, 8, 4};
        for (int i = 0; i < 5; i++) {
            line.setStrokeWidth(Math.max(1, ky));
            line.setColor(Color.argb(Math.round(alpha * bevel[i]), 255, 255, 255));
            float o = i * ky;
            rf.set(l + o, t + o, r, b - o);
            c.drawRoundRect(rf, 4 * ky, 4 * ky, line);
        }
        float cy = 103 * ky;
        drawIcon(c, "icons/ps_plus.png", false, 1355 * kx, cy, 26 * ky, 26 * ky, alpha);
        drawIcon(c, "avatars/person_blue.png", false, 1388 * kx, cy, 30 * ky, 30 * ky, alpha);
        drawIcon(c, "avatars/square_grey.png", false, 1422 * kx, cy, 20 * ky, 20 * ky, alpha);
        text.setFakeBoldText(false);
        shadow(H);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(19 * ky);
        text.setAlpha(Math.round(alpha * 255));
        c.drawText("0", 1436 * kx, cy + 7 * ky, text);

        LocalDateTime now = LocalDateTime.now();
        boolean h24 = DateFormat.is24HourFormat(getContext());
        String date = now.getMonthValue() + "/" + now.getDayOfMonth();
        int hr = now.getHour();
        String time = h24 ? hr + ":" + two(now.getMinute())
                : (hr % 12 == 0 ? 12 : hr % 12) + ":" + two(now.getMinute()) + (hr < 12 ? " AM" : " PM");
        float clockR = 1805 * kx, clockSize = 32 * ky;
        text.setTextSize(24 * ky);
        text.setTextAlign(Paint.Align.RIGHT);
        float tx = clockR - clockSize - 6 * kx;
        float base = cy + 9 * ky;
        c.drawText(time, tx, base, text);
        c.drawText(date, tx - text.measureText(time) - 12 * kx, base, text);
        // clock: a ring with hour and minute hands
        float ccx = clockR - clockSize / 2, rr = clockSize * 17.5f / 40f;
        line.setColor(Color.argb(Math.round(alpha * 244), 244, 244, 244));
        line.setStrokeWidth(clockSize * 3.6f / 40f);
        line.setStrokeCap(Paint.Cap.ROUND);
        c.drawCircle(ccx, cy, rr, line);
        double ma = Math.toRadians((now.getMinute() + now.getSecond() / 60.0) * 6);
        double ha = Math.toRadians(((now.getHour() % 12) + now.getMinute() / 60.0) * 30);
        float mLen = clockSize * 12 / 40f, hLen = clockSize * 9 / 40f;
        c.drawLine(ccx, cy, ccx + (float) Math.sin(ha) * hLen, cy - (float) Math.cos(ha) * hLen, line);
        line.setStrokeWidth(clockSize * 3f / 40f);
        c.drawLine(ccx, cy, ccx + (float) Math.sin(ma) * mLen, cy - (float) Math.cos(ma) * mLen, line);
        line.setStrokeCap(Paint.Cap.BUTT);
    }

    private static String two(int v) { return v < 10 ? "0" + v : String.valueOf(v); }

    /** The boot logo: the PS mark and "PS3" fading in letter by letter, "PlayStation 3" under it; the warning. */
    private void drawBootLogo(Canvas c, float W, float H) {
        float vh = H / 100f;
        if (markA > 0.001f && psMark != null) {
            float h = 8.426f * vh, w = h * 200f / 154.81912f;
            int l = Math.round(W / 2 + 16.94f * vh), t = Math.round(45.37f * vh);
            psMark.setBounds(l, t, Math.round(l + w), Math.round(t + h));
            psMark.setColorFilter(markFilter);
            psMark.setAlpha(Math.round(clamp01(markA) * 255));
            psMark.draw(c);
        }
        if (ps3Word != null && (pA > 0.001f || sA > 0.001f || tA > 0.001f || subA > 0.001f)) {
            int bw = ps3Word.getWidth(), bh = ps3Word.getHeight();
            float h = 13.37f * vh, scale = h / bh;
            float l = W / 2 + 34.94f * vh, t = 45.06f * vh;
            int top = Math.round(bh * 0.70f);
            // "P", "S", "3" each fade in on their own (MaXMB's per-letter curves at 17.2 / 43.8 / 81.2 %)
            int[] cuts = {0, Math.round(bw * 0.172f), Math.round(bw * 0.438f), bw};
            float[] as = {pA, sA, tA};
            for (int i = 0; i < 3; i++) {
                src.set(cuts[i], 0, cuts[i + 1], top);
                dst.set(Math.round(l + cuts[i] * scale), Math.round(t), Math.round(l + cuts[i + 1] * scale), Math.round(t + top * scale));
                iconPaint.setColorFilter(null);
                iconPaint.setAlpha(Math.round(clamp01(as[i]) * 255));
                c.drawBitmap(ps3Word, src, dst, iconPaint);
            }
            if (subA > 0.001f) {
                float sh = 11.58f * vh, ss = sh / bh;
                float sl = W / 2 + 37.16f * vh, st = 47.02f * vh;
                int sTop = Math.round(bh * 0.72f);
                src.set(0, sTop, bw, bh);
                dst.set(Math.round(sl), Math.round(st + sTop * ss), Math.round(sl + bw * ss), Math.round(st + bh * ss));
                iconPaint.setAlpha(Math.round(clamp01(subA) * 255));
                c.drawBitmap(ps3Word, src, dst, iconPaint);
            }
        }
        if (warnA > 0.001f) {
            text.setTextAlign(Paint.Align.LEFT);
            text.setFakeBoldText(false);
            shadow(H);
            text.setTextSize(H * 0.0235f);
            text.setAlpha(Math.round(clamp01(warnA) * 255));
            float x = W * 0.169f, y = H * 0.488f, lh = H * 0.0315f;
            c.drawText("WARNING:", x, y, text);
            c.drawText("BEFORE USING, READ PRODUCT DOCUMENTATION FOR IMPORTANT INFORMATION ABOUT YOUR HEALTH", x, y + lh, text);
            c.drawText("AND SAFETY.", x, y + 2 * lh, text);
        }
    }

    // ---------------------------------------------------------------- primitives

    private void drawIcon(Canvas c, String path, boolean tint, float cx, float cy, float w, float h, float alpha) {
        Bitmap b = path == null ? null : asset(path);
        if (b == null || alpha <= 0.002f) return;
        if (tint) b = glass(path, b);
        iconPaint.setColorFilter(null);
        iconPaint.setAlpha(Math.round(clamp01(alpha) * 255));
        rf.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        c.drawBitmap(b, null, rf, iconPaint);
    }

    /**
     * A white XMB icon as the console draws it on its own background: glassy, lit from above, in the
     * background's colour. Made once per icon and colour.
     */
    private Bitmap glass(String path, Bitmap mask) {
        if (glassTint != iconTint) {
            glassCache.clear();
            glassTint = iconTint;
        }
        Bitmap g = glassCache.get(path);
        if (g != null) return g;
        int w = mask.getWidth(), h = mask.getHeight();
        g = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cc = new Canvas(g);
        cc.drawBitmap(mask, 0, 0, null);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        int top = mixColor(iconTint, 0xFFFFFFFF, 0.6f), mid = iconTint, bottom = mixColor(iconTint, 0xFF000000, 0.12f);
        p.setShader(new LinearGradient(0, 0, 0, h, new int[] {top, mid, bottom},
                new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        cc.drawRect(0, 0, w, h, p);
        glassCache.put(path, g);
        return g;
    }

    private static int mixColor(int a, int b, float t) {
        int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int gg = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bb = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.argb(255, r, gg, bb);
    }

    /** A PS3-style notice under the info box, shown for a few seconds. */
    void notify(String message) {
        notice = message;
        noticeAt = SystemClock.uptimeMillis();
        invalidate();
    }

    private void drawNotice(Canvas c, float W, float H) {
        if (notice == null) return;
        long t = SystemClock.uptimeMillis() - noticeAt;
        if (t > 4200) { notice = null; return; }
        float a = t < 200 ? t / 200f : t > 3800 ? (4200 - t) / 400f : 1f;
        float kx = W / 1920f, ky = H / 1080f;
        text.setFakeBoldText(false);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(21 * ky);
        float tw = text.measureText(notice);
        float r = W - 70 * kx, l = Math.min(1329 * kx, r - tw - 110 * kx), top = 150 * ky, bottom = 206 * ky;
        fill.setColor(Color.argb(Math.round(a * 170), 10, 12, 18));
        rf.set(l, top, r, bottom);
        c.drawRoundRect(rf, 8 * ky, 8 * ky, fill);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1, ky));
        line.setColor(Color.argb(Math.round(a * 92), 255, 255, 255));
        c.drawRoundRect(rf, 8 * ky, 8 * ky, line);
        drawIcon(c, "icons/icon_mbox.png", true, l + 34 * kx, (top + bottom) / 2, 34 * ky, 34 * ky, a);
        shadow(H);
        text.setAlpha(Math.round(a * 255));
        c.drawText(notice, l + 64 * kx, (top + bottom) / 2 + 7 * ky, text);
    }

    private boolean hasPreviewCard() {
        if (watchNext == null || !drill.isEmpty() || panelF.value > 0.01f) return false;
        Xmb.Item f = focused();
        return f != null && f.pkg != null && watchNext.hasAnyForPackage(f.pkg);
    }

    /**
     * Native PS3 XMB right-column preview: NO floating card box. Sits directly over the open wave,
     * aligned with the Info Box left edge (1329) and clock right edge (1805), using sharp unrounded
     * thumbnail art with a 1px white edge, fading horizontal hairlines, pure Rodin typography, and
     * a crisp PS3 Triangle Options prompt at the bottom.
     */
    private void drawAppPreviewCard(Canvas c, float W, float H, float alpha) {
        if (watchNext == null) return;
        Xmb.Item f = focused();
        List<WatchNext.Item> queue = (f != null && f.pkg != null) ? watchNext.forPackage(f.pkg) : null;
        boolean has = queue != null && !queue.isEmpty();
        String pkgNow = has ? f.pkg : null;
        if (!java.util.Objects.equals(pkgNow, previewPkg)) {
            previewPkg = pkgNow;
            previewF.set(has ? 0f : previewF.value);
            previewF.to(has ? 1f : 0f, 220, Tween.EASE);
        }
        float pa = alpha * previewF.value;
        if (!has || pa <= 0.01f) return;

        float kx = W / 1920f, ky = H / 1080f;
        float x = 1329 * kx;
        float contentW = (1805 - 1329) * kx;

        // Quiet header above the thumbnail, matching PS3 section headers
        text.setTextAlign(Paint.Align.LEFT);
        text.setFakeBoldText(false);
        text.setTextSize(18 * ky);
        shadow(H);
        text.setAlpha(Math.round(pa * 200));
        c.drawText("UP NEXT", x, 412 * ky, text);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setAlpha(Math.round(pa * 160));
        c.drawText(queue.size() + (queue.size() == 1 ? " item" : " items"), x + contentW, 412 * ky, text);
        text.setTextAlign(Paint.Align.LEFT);

        // Sharp unrounded 16:9 thumbnail sitting directly on the wave (PS3 ICON0 / PIC1 style)
        WatchNext.Item top = queue.get(0);
        float imgT = 428 * ky, imgH = contentW * 9f / 16f;
        // Soft drop shadow beneath art
        fill.setColor(Color.argb(Math.round(pa * 70), 0, 0, 0));
        c.drawRect(x + 3 * kx, imgT + 5 * ky, x + contentW + 3 * kx, imgT + imgH + 5 * ky, fill);

        Bitmap art = watchNext.art(top);
        rf.set(x, imgT, x + contentW, imgT + imgH);
        if (art != null) {
            iconPaint.setColorFilter(null);
            iconPaint.setAlpha(Math.round(pa * 255));
            WatchNext.drawCover(c, art, rf, iconPaint);
        } else {
            int ac = top.accentColor();
            fill.setColor(Color.argb(Math.round(pa * 170), Color.red(ac) / 3 + 18, Color.green(ac) / 3 + 20, Color.blue(ac) / 3 + 30));
            c.drawRect(rf, fill);
        }
        // Razor-thin 1px white edge
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1f, ky));
        line.setColor(Color.argb(Math.round(pa * 82), 255, 255, 255));
        c.drawRect(rf, line);

        // Hairline PS3 playback bar tucked cleanly BELOW the thumbnail (not pasted on top of the art)
        float barY = imgT + imgH + 10 * ky;
        if (top.progress() > 0f) {
            fill.setColor(Color.argb(Math.round(pa * 64), 255, 255, 255));
            c.drawRect(x, barY, x + contentW, barY + 3 * ky, fill);
            fill.setColor(Color.argb(Math.round(pa * 235), 255, 255, 255));
            c.drawRect(x, barY, x + contentW * clamp01(top.progress()), barY + 3 * ky, fill);
        }

        // Pure Rodin metadata floating directly on the wave
        float ty = barY + (top.progress() > 0f ? 38 * ky : 28 * ky);
        text.setFakeBoldText(false);
        text.setTextSize(26 * ky);
        glow(H);
        text.setAlpha(Math.round(pa * 255));
        c.drawText(ellipsize(top.title, text, contentW), x, ty, text);

        String sub = top.subtitle();
        if (sub.isEmpty()) sub = top.typeLabel();
        shadow(H);
        text.setTextSize(18 * ky);
        text.setAlpha(Math.round(pa * 188));
        c.drawText(ellipsize(sub, text, contentW), x, ty + 28 * ky, text);

        // Subsequent queued items separated by delicate fading 1px horizontal hairlines
        int extraRows = Math.min(2, queue.size() - 1);
        float rowY = ty + 54 * ky;
        hairAt.setScale(contentW, 1);
        hairAt.postTranslate(x, 0);
        hair.setLocalMatrix(hairAt);
        line.setColor(Color.argb(Math.round(pa * 255), 255, 255, 255));
        for (int i = 1; i <= extraRows; i++) {
            WatchNext.Item next = queue.get(i);
            line.setShader(hair);
            line.setStrokeWidth(Math.max(1f, ky));
            c.drawLine(x, rowY, x + contentW, rowY, line);
            line.setShader(null);
            text.setTextSize(20 * ky);
            text.setAlpha(Math.round(pa * 225));
            c.drawText(ellipsize(next.title, text, contentW), x, rowY + 30 * ky, text);
            String nsub = next.subtitle();
            if (!nsub.isEmpty()) {
                text.setTextSize(16 * ky);
                text.setAlpha(Math.round(pa * 158));
                c.drawText(ellipsize(nsub, text, contentW), x, rowY + 52 * ky, text);
            }
            rowY += 68 * ky;
        }

        // Authentic PS3 bottom-right prompt: small outlined Triangle + Options (right-aligned to clock edge)
        float py = 995 * ky;
        String prompt = "Menu / Hold OK: Resume";
        text.setTextSize(17 * ky);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setAlpha(Math.round(pa * 185));
        shadow(H);
        c.drawText(prompt, x + contentW, py, text);
        float pw = text.measureText(prompt);
        float tr = 8 * ky, tcx = x + contentW - pw - 16 * kx, tcy = py - 6 * ky;
        tri.reset();
        tri.moveTo(tcx, tcy - tr);
        tri.lineTo(tcx + tr * 0.95f, tcy + tr * 0.72f);
        tri.lineTo(tcx - tr * 0.95f, tcy + tr * 0.72f);
        tri.close();
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1.5f, 1.8f * ky));
        line.setColor(Color.argb(Math.round(pa * 195), 140, 224, 175));
        c.drawPath(tri, line);
        text.setTextAlign(Paint.Align.LEFT);
    }

    private void drawProgressBar(Canvas c, float x, float y, float w, float h, float pct, float alpha) {
        fill.setColor(Color.argb(Math.round(alpha * 95), 0, 0, 0));
        c.drawRect(x, y, x + w, y + h, fill);
        fill.setColor(Color.argb(Math.round(alpha * 235), 255, 255, 255));
        c.drawRect(x, y, x + w * clamp01(pct), y + h, fill);
    }

    private void drawCoverBitmap(Canvas c, Bitmap b, float cx, float cy, float w, float h, float alpha) {
        iconPaint.setColorFilter(null);
        iconPaint.setAlpha(Math.round(clamp01(alpha) * 255));
        rf.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        WatchNext.drawCover(c, b, rf, iconPaint);
    }

    private static String ellipsize(String s, Paint p, float maxW) {
        if (s == null || p.measureText(s) <= maxW) return s != null ? s : "";
        String ell = "...";
        float ew = p.measureText(ell);
        int end = s.length();
        while (end > 1 && p.measureText(s, 0, end) + ew > maxW) end--;
        return s.substring(0, end) + ell;
    }

    private void drawBitmap(Canvas c, Bitmap b, float cx, float cy, float w, float h, float alpha) {
        iconPaint.setColorFilter(null);
        iconPaint.setAlpha(Math.round(clamp01(alpha) * 255));
        rf.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        c.drawBitmap(b, null, rf, iconPaint);
    }

    private void shadow(float H) {
        text.setShadowLayer(2 * H / 1080f, 0, H / 1080f, 0x73000000);
    }

    /** The selected title's glow: 4 to 12 px and back over 3.4 s (MaXMB's xmbLabelGlow). */
    private void glow(float H) {
        double ph = (SystemClock.uptimeMillis() % 3400) / 3400.0;
        float k = (float) (0.5 - 0.5 * Math.cos(ph * Math.PI * 2));
        float r = (4 + 8 * k) * H / 1080f;
        int a = Math.round((0.35f + 0.6f * k) * 255);
        text.setShadowLayer(r, 0, 0, Color.argb(a, 255, 255, 255));
    }

    static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    static float clamp01(float v) { return Math.max(0, Math.min(1, v)); }
}
