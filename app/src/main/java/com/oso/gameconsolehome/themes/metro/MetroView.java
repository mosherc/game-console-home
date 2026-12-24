package com.oso.gameconsolehome.themes.metro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.avatar.AvatarRenderer;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.xbox.Banners;
import com.oso.gameconsolehome.xbox.Gamer;
import com.oso.gameconsolehome.xbox.XboxNotice;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The 2011 Xbox 360 dashboard ("Metro"): pivots across the top, the open pivot's tiles centred on a grey
 * stage, its neighbours' tiles faded at the screen's edges. Laid out in 1280 x 720, measured on captures
 * of the console (the games and video pivots, and Bing's).
 */
final class MetroView extends View {
    interface Listener {
        void onMove();

        void onTab(boolean right);

        void onSelect(Tile t);

        void onBack();

        void onOptions(Tile t);

        void onNotify();

        /** Each frame: where the live avatar should sit over the social pivot (view pixels), and its alpha. */
        void onAvatar(float alpha, float x, float y, float w, float h);
    }

    static final float W = 1280, H = 720;
    /** The tile rows' top and a row's height and gap (two rows: 222 to 522). */
    static final float TOP = 222, ROW = 148, GAP = 4;
    /** Between one pivot's tiles and the next's. */
    private static final float TAB_GAP = 186;
    /** Tiles of the pivots either side, at the screen's edges. */
    private static final float PEEK = 0.3f;
    private static final int GREEN = Color.rgb(70, 148, 40);
    /** How far a selected tile grows, and how long it takes to rise or settle. */
    private static final float LIFT_SCALE = 0.075f, LIFT_MS = 160;
    private static final int TAB_OFF = Color.rgb(138, 138, 140);
    /** A page: four tiles across, two rows on screen. */
    private static final float PAGE_W = 196, PAGE_COLS = 4;

    private final Listener listener;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF rect = new RectF();
    private final Map<String, Bitmap> assets = new HashMap<>();
    /** The legend's buttons, by colour. */
    private final Map<Integer, Shader> buttons = new HashMap<>();
    private final Typeface light, regular;
    private final WatchNext watchNext;
    /** Text sizes, fitted so a sample string measures what it does on the console's captures. */
    private final float tabSize, tileSize, tagSize, legendSize, searchSize, logoSize;
    private final XboxNotice notices;
    private final Shader artShade = new LinearGradient(0, 0, 0, 1, new int[] {0, 0x8C000000}, null, Shader.TileMode.CLAMP);
    /** Over a green tile: a touch lighter at the top, a touch darker at the bottom. */
    private final Shader greenShade = new LinearGradient(0, 0, 0, 1, new int[] {0x1AFFFFFF, 0, 0x1C000000},
            new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP);
    /** A selected tile's sheen, catching the light at its top left. */
    private final Shader sheen = new LinearGradient(0, 0, 1, 1, new int[] {0x40FFFFFF, 0x12FFFFFF, 0},
            new float[] {0, 0.3f, 0.62f}, Shader.TileMode.CLAMP);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Tile> lifted = new ArrayList<>();
    private long lastFrame;

    private List<MetroTab> tabs = new ArrayList<>();
    private int current;
    private final float[] tabX = new float[16];
    private final float[] labelX = new float[16];
    /** The strip's left edge on screen is -camera. */
    private final Tween camera = new Tween();
    /** 0 on the pivots, 1 on a page. */
    private final Tween deep = new Tween();
    private final Tween pageScroll = new Tween();
    /** Black over everything: launching an app, the screen saver, the boot. */
    final Tween curtain = new Tween();
    private MetroTab page;
    private boolean longFired, pressed;

    MetroView(Context c, Listener l, WatchNext watchNext) {
        super(c);
        listener = l;
        this.watchNext = watchNext;
        light = font(c, "metro/fonts/selawik_semilight.ttf");
        regular = font(c, "metro/fonts/selawik.ttf");
        tabSize = fit(light, "games", 90);
        tileSize = fit(regular, "My Games", 106);
        tagSize = fit(regular, "DL Black Magic", 133);
        legendSize = fit(regular, "Select", 52);
        searchSize = fit(regular, "search Xbox for TV...", 335);
        logoSize = fit(Typeface.create(regular, Typeface.BOLD), "bing", 108);
        notices = new XboxNotice(regular, name -> asset("blades/icons/" + name + ".png"), () -> listener.onNotify());
        line.setStyle(Paint.Style.STROKE);
        camera.set(0);
        deep.set(0);
        pageScroll.set(0);
        curtain.set(0);
        setFocusable(true);
    }

    Typeface regular() { return regular; }

    private static Typeface font(Context c, String path) {
        try {
            return Typeface.createFromAsset(c.getAssets(), path);
        } catch (RuntimeException e) {
            return Typeface.SANS_SERIF;
        }
    }

    private float fit(Typeface face, String sample, float width) {
        text.setTypeface(face);
        text.setTextSize(100);
        return 100 * width / text.measureText(sample);
    }

    // ---------------------------------------------------------------- model

    void setTabs(List<MetroTab> list, String startId) {
        String was = tabs.isEmpty() ? null : tabs.get(current).id;
        Map<String, Integer> focus = new HashMap<>();
        for (MetroTab t : tabs) focus.put(t.id, t.focus);
        for (MetroTab t : list) {
            Integer f = focus.get(t.id);
            if (f != null && f < t.tiles.size() && t.tiles.get(f).focusable()) t.focus = f;
        }
        tabs = list;
        String want = was != null ? was : startId;
        current = 0;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(want)) current = i;
        layoutStrip();
        camera.set(cameraFor(current));
        page = null;
        deep.set(0);
        invalidate();
    }

    private void layoutStrip() {
        float x = 0;
        for (int i = 0; i < tabs.size() && i < tabX.length; i++) {
            tabX[i] = x;
            x += tabs.get(i).width() + TAB_GAP;
        }
        // the pivots' names: from the left (as on the nine-pivot dashboard), a word space apart
        text.setTypeface(light);
        text.setTextSize(tabSize);
        float lx = tabs.size() > 7 ? 77 : 188;
        for (int i = 0; i < tabs.size() && i < labelX.length; i++) {
            labelX[i] = lx;
            lx += text.measureText(tabs.get(i).label) + 38;
        }
    }

    private float cameraFor(int i) { return tabX[i] + tabs.get(i).width() / 2 - W / 2; }

    String currentId() { return tabs.isEmpty() ? null : tabs.get(current).id; }

    void showTab(String id) {
        for (int i = 0; i < tabs.size(); i++) if (tabs.get(i).id.equals(id)) current = i;
        if (!tabs.isEmpty()) camera.set(cameraFor(current));
        closePage(false);
        invalidate();
    }

    void openPage(MetroTab p) {
        if (p.shelf) {
            // one row of cases, side by side
            for (int i = 0; i < p.tiles.size(); i++) p.tiles.get(i).at(i * (CASE_W + CASE_GAP), 0, CASE_W, CASE_H);
        }
        // four across, from the pivots' tile top
        int n = 0;
        float left = (W - (PAGE_W * PAGE_COLS + GAP * (PAGE_COLS - 1))) / 2;
        for (Tile t : p.shelf ? java.util.Collections.<Tile>emptyList() : p.tiles) {
            int col = n % (int) PAGE_COLS, row = n / (int) PAGE_COLS;
            t.at(left + col * (PAGE_W + GAP), row * (ROW + GAP), PAGE_W, ROW);
            n++;
        }
        if (p.focus < 0) p.focus = 0;
        p.scroll = 0;
        pageScroll.set(0);
        page = p;
        deep.to(1, 320, Tween.EASE);
        invalidate();
    }

    boolean pageOpen() { return page != null; }

    void closePage(boolean sound) {
        if (page == null) return;
        page = null;
        deep.to(0, 320, Tween.EASE);
        if (sound) listener.onBack();
        invalidate();
    }

    void notify(String line1, String line2, boolean signIn) {
        notices.post(line1, line2, signIn, SystemClock.uptimeMillis());
        invalidate();
    }

    Tile focused() {
        if (page != null) return page.focused();
        return tabs.isEmpty() ? null : tabs.get(current).focused();
    }

    // ---------------------------------------------------------------- input

    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (tabs.isEmpty()) return false;
        if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_BUTTON_A) {
            Tile t = focused();
            // a press that began elsewhere (the Guide, which acts on key down) isn't a select here
            if (down && e.getRepeatCount() == 0) {
                longFired = false;
                pressed = true;
            }
            // held: the options, as the Menu button would
            if (down && e.getRepeatCount() > 0 && !longFired && t != null && t.pkg != null) {
                longFired = true;
                listener.onOptions(t);
            }
            if (!down) {
                if (pressed && !longFired && !e.isCanceled() && t != null) listener.onSelect(t);
                pressed = false;
            }
            return true;
        }
        if (!down) return k != KeyEvent.KEYCODE_HOME;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return move(-1, 0);
            case KeyEvent.KEYCODE_DPAD_RIGHT: return move(1, 0);
            case KeyEvent.KEYCODE_DPAD_UP: return move(0, -1);
            case KeyEvent.KEYCODE_DPAD_DOWN: return move(0, 1);
            case KeyEvent.KEYCODE_BUTTON_L1: case KeyEvent.KEYCODE_PAGE_UP: case KeyEvent.KEYCODE_MEDIA_REWIND:
                if (page == null) switchTab(-1, false);
                return true;
            case KeyEvent.KEYCODE_BUTTON_R1: case KeyEvent.KEYCODE_PAGE_DOWN: case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                if (page == null) switchTab(1, false);
                return true;
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE:
                closePage(true);
                return true;
            case KeyEvent.KEYCODE_MENU: case KeyEvent.KEYCODE_BUTTON_X: {
                Tile t = focused();
                if (t != null && t.pkg != null) listener.onOptions(t);
                return true;
            }
            case KeyEvent.KEYCODE_BUTTON_Y: case KeyEvent.KEYCODE_SEARCH:
                if (page == null && !tabs.get(current).id.equals("bing")) {
                    for (int i = 0; i < tabs.size(); i++) if (tabs.get(i).id.equals("bing")) jumpTo(i);
                }
                return true;
            default:
                return false;
        }
    }

    private boolean move(int dx, int dy) {
        MetroTab t = page != null ? page : tabs.get(current);
        int n = t.neighbour(dx, dy);
        if (n >= 0) {
            t.focus = n;
            if (page != null && page.shelf) {
                // keep the focused case second from the left, as the console's shelf did
                page.scroll = Math.max(0, Math.min(n - 1, page.tiles.size() - SHELF_SHOWN));
                pageScroll.to(page.scroll, 260, Tween.EASE);
            } else if (page != null) {
                int row = Math.round(page.tiles.get(n).y / (ROW + GAP));
                if (row < page.scroll) page.scroll = row;
                if (row > page.scroll + 1) page.scroll = row - 1;
                pageScroll.to(page.scroll, 260, Tween.EASE);
            }
            listener.onMove();
            invalidate();
        } else if (dx != 0 && page == null) {
            switchTab(dx, true);
        }
        return true;
    }

    private void switchTab(int d, boolean entering) {
        int to = current + d;
        if (to < 0 || to >= tabs.size()) return;
        Tile was = tabs.get(current).focused();
        float y = was != null ? was.cy() : ROW;
        current = to;
        MetroTab t = tabs.get(to);
        if (entering || t.focus < 0) {
            int e = t.entry(d > 0, y);
            if (e >= 0) t.focus = e;
        }
        camera.to(cameraFor(to), 420, Tween.EASE);
        listener.onTab(d > 0);
        invalidate();
    }

    private void jumpTo(int i) {
        if (i == current) return;
        boolean right = i > current;
        current = i;
        camera.to(cameraFor(i), 520, Tween.EASE);
        listener.onTab(right);
        invalidate();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        boolean anim = camera.step(now) | deep.step(now) | pageScroll.step(now) | curtain.step(now);
        anim |= notices.active();
        anim |= stepLifts(lastFrame == 0 ? 16 : Math.min(50, now - lastFrame));
        lastFrame = now;
        float k = getWidth() / W;
        if (curtain.value >= 1 || tabs.isEmpty()) {
            canvas.drawColor(Color.BLACK);
        } else {
            canvas.save();
            canvas.scale(k, getHeight() / H);
            drawBackground(canvas);
            float d = deep.value;
            if (d < 1) {
                int a = Math.round(255 * (1 - d));
                drawLabels(canvas, k, a);
                drawStrip(canvas, k, a);
            }
            if (page != null || d > 0) drawPage(canvas, k, Math.round(255 * d));
            drawHeader(canvas, k);
            drawLegend(canvas, k);
            notices.draw(canvas, now, k);
            canvas.restore();
        }
        if (curtain.value > 0.001f && curtain.value < 1) {
            fill.setColor(Color.argb(Math.round(curtain.value * 255), 0, 0, 0));
            canvas.drawRect(0, 0, getWidth(), getHeight(), fill);
        }
        reportAvatar();
        if (anim) postInvalidateOnAnimation();
    }

    /** Eases every tile toward lifted (the selected one) or flat. True while any is still moving. */
    private boolean stepLifts(long dt) {
        float step = dt / LIFT_MS;
        boolean moving = false;
        for (int i = 0; i < tabs.size(); i++) {
            MetroTab t = tabs.get(i);
            moving |= stepLifts(t, i == current && page == null ? t.focus : -1, step);
        }
        if (page != null) moving |= stepLifts(page, page.focus, step);
        return moving;
    }

    private static boolean stepLifts(MetroTab t, int focus, float step) {
        boolean moving = false;
        for (int j = 0; j < t.tiles.size(); j++) {
            Tile tile = t.tiles.get(j);
            float want = j == focus ? 1 : 0;
            if (tile.lift == want) continue;
            tile.lift = want > tile.lift ? Math.min(want, tile.lift + step) : Math.max(want, tile.lift - step);
            moving = true;
        }
        return moving;
    }

    /** Places the live avatar over the social pivot's avatar tile, following the slide. */
    private void reportAvatar() {
        int si = -1;
        for (int i = 0; i < tabs.size(); i++) if (tabs.get(i).id.equals("social")) si = i;
        Tile box = null;
        if (si >= 0) for (Tile t : tabs.get(si).tiles) if (t.kind == Tile.Kind.AVATARS) box = t;
        if (box == null) {
            listener.onAvatar(0, 0, 0, 0, 0);
            return;
        }
        float sx = getWidth() / W, sy = getHeight() / H;
        float ox = tabX[si] - camera.value;
        float a = Math.min(1, closeness(si) * 1.6f) * (1 - deep.value) * (1 - curtain.value);
        // the renderer puts the floor FLOOR up from the view's bottom; stretch the view down past the box so
        // the feet land on the box's bottom edge (the bottom row of tiles), with room below for the shadow
        float h = box.h / (1 - AvatarRenderer.FLOOR);
        listener.onAvatar(a, (ox + box.x) * sx, (TOP + box.y) * sy, box.w * sx, h * sy);
    }

    /** How near pivot i is to the middle of the screen: 1 there, 0 a pivot or more away. */
    private float closeness(int i) {
        float centre = tabX[i] + tabs.get(i).width() / 2 - camera.value;
        return Math.max(0, 1 - Math.abs(centre - W / 2) / 700f);
    }

    private void drawBackground(Canvas canvas) {
        Bitmap bg = asset("metro/bg/dash.webp");
        rect.set(0, 0, W, H);
        if (bg != null) canvas.drawBitmap(bg, null, rect, img);
        else canvas.drawColor(Color.rgb(52, 56, 59));
        // a pivot's own photo (Bing's) fades in as it comes to the middle
        for (int i = 0; i < tabs.size(); i++) {
            String p = tabs.get(i).background;
            if (p == null) continue;
            float a = closeness(i) * (1 - deep.value);
            Bitmap b = a > 0.001f ? asset(p) : null;
            if (b == null) continue;
            img.setAlpha(Math.round(255 * Math.min(1, a * 1.4f)));
            canvas.drawBitmap(b, null, rect, img);
            img.setAlpha(255);
        }
    }

    private void drawLabels(Canvas canvas, float k, int alpha) {
        text.setTypeface(light);
        text.setTextSize(tabSize);
        text.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < tabs.size(); i++) {
            float c = closeness(i);
            c = c * c;
            text.setColor(withAlpha(blend(TAB_OFF, Color.WHITE, c), alpha));
            XboxNotice.sharp(canvas, text, tabs.get(i).label, labelX[i], 165, k);
        }
    }

    private void drawStrip(Canvas canvas, float k, int alpha) {
        for (int i = 0; i < tabs.size(); i++) {
            MetroTab t = tabs.get(i);
            float ox = tabX[i] - camera.value;
            if (ox > W || ox + t.width() < 0) continue;
            float c = closeness(i);
            int a = Math.round(alpha * (PEEK + (1 - PEEK) * Math.min(1, c * 1.6f)));
            drawTiles(canvas, t, ox, TOP, a, k);
        }
    }

    /** A tab's tiles, flat ones first so a rising (or settling) one draws over its neighbours. */
    private void drawTiles(Canvas canvas, MetroTab t, float ox, float oy, int alpha, float k) {
        lifted.clear();
        for (Tile tile : t.tiles) {
            if (tile.lift > 0) lifted.add(tile);
            else drawTile(canvas, tile, ox, oy, alpha, k);
        }
        if (lifted.size() > 1) lifted.sort((p, q) -> Float.compare(p.lift, q.lift));
        for (Tile tile : lifted) drawLifted(canvas, tile, ox, oy, alpha, k);
    }

    /** As the console: the selected tile grows from its middle, casts a soft shadow and catches a sheen. */
    private void drawLifted(Canvas canvas, Tile t, float ox, float oy, int alpha, float k) {
        float x = ox + t.x, y = oy + t.y;
        if (x > W || x + t.w < 0 || alpha <= 0) return;
        float e = t.lift * t.lift * (3 - 2 * t.lift);
        float s = 1 + LIFT_SCALE * e;
        canvas.save();
        canvas.scale(s, s, x + t.w / 2, y + t.h / 2);
        int sa = Math.round(150 * e * alpha / 255f);
        shadow.setColor(Color.argb(sa, 0, 0, 0));
        shadow.setShadowLayer(16 * e + 0.5f, 0, 5 * e, Color.argb(sa, 0, 0, 0));
        canvas.drawRect(x, y, x + t.w, y + t.h, shadow);
        drawTile(canvas, t, ox, oy, alpha, k);
        canvas.translate(x, y);
        canvas.scale(t.w, t.h);
        fill.setShader(sheen);
        fill.setAlpha(Math.round(alpha * e));
        canvas.drawRect(0, 0, 1, 1, fill);
        fill.setShader(null);
        canvas.restore();
    }

    /** My Games' shelf, measured on a capture: cases 220 x 290, their names and platform under them. */
    private static final float CASE_W = 220, CASE_H = 290, CASE_GAP = 6, SHELF_X = 100, SHELF_Y = 184;
    private static final int SHELF_SHOWN = 5;

    private void drawShelf(Canvas canvas, MetroTab p, float k, int alpha) {
        text.setTypeface(regular);
        text.setTextAlign(Paint.Align.LEFT);
        // "show me / all games" and "sort / titles", top left
        // on this dashboard's dark grey, in its own light greys (the 2012 capture's darks were for a pale one)
        text.setTextSize(legendSize * 0.8f);
        text.setColor(withAlpha(TAB_OFF, alpha));
        XboxNotice.sharp(canvas, text, "\u02c5 show me", SHELF_X, 112, k);
        XboxNotice.sharp(canvas, text, "\u02c5 sort", SHELF_X + 260, 112, k);
        text.setTextSize(legendSize * 1.15f);
        text.setColor(withAlpha(Color.WHITE, alpha));
        XboxNotice.sharp(canvas, text, "all games", SHELF_X + 14, 140, k);
        XboxNotice.sharp(canvas, text, "titles", SHELF_X + 274, 140, k);
        // the page's name and where you are, top right
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTypeface(light);
        text.setTextSize(tabSize * 0.55f);
        text.setColor(withAlpha(Color.WHITE, alpha));
        XboxNotice.sharp(canvas, text, p.label, 1184, 112, k);
        text.setTypeface(regular);
        text.setTextSize(legendSize * 0.8f);
        text.setColor(withAlpha(TAB_OFF, alpha));
        XboxNotice.sharp(canvas, text, (p.focus + 1) + " of " + p.tiles.size(), 1184, 136, k);
        float ox = SHELF_X - pageScroll.value * (CASE_W + CASE_GAP);
        for (int i = 0; i < p.tiles.size(); i++) {
            Tile t = p.tiles.get(i);
            float x = ox + t.x;
            if (x > W || x + CASE_W < 0) continue;
            boolean on = i == p.focus;
            float grow = on ? 6 : 0, top = SHELF_Y - grow;
            drawCase(canvas, t, x - grow / 2, top, CASE_W + grow, CASE_H + grow, on, alpha);
            // its name (two lines at most), then its platform
            text.setTextAlign(Paint.Align.LEFT);
            text.setTextSize(legendSize * 0.82f);
            text.setColor(withAlpha(on ? Color.WHITE : 0xFFD8DADC, alpha));
            String name = t.name != null ? t.name : t.title != null ? t.title.replace('\n', ' ') : "";
            float ty = SHELF_Y + CASE_H + 22;
            for (String ln : twoLines(name, CASE_W - 8)) {
                XboxNotice.sharp(canvas, text, ln, x + 4, ty, k);
                ty += legendSize;
            }
            text.setTextSize(legendSize * 0.7f);
            text.setColor(withAlpha(TAB_OFF, alpha));
            XboxNotice.sharp(canvas, text, t.game != null ? "Xbox 360" : "This TV", x + 4, SHELF_Y + CASE_H + 72, k);
        }
    }

    /** A game's case: a white rim round its cover; raised (lighter rim, a shadow) when it's selected. */
    private void drawCase(Canvas canvas, Tile t, float x, float y, float w, float h, boolean on, int alpha) {
        if (on) {
            shadow.setColor(Color.argb(alpha * 110 / 255, 0, 0, 0));
            shadow.setShadowLayer(14, 0, 5, Color.argb(alpha * 110 / 255, 0, 0, 0));
            canvas.drawRect(x, y, x + w, y + h, shadow);
        }
        fill.setColor(withAlpha(on ? Color.WHITE : 0xFFEDEFF0, alpha));
        canvas.drawRect(x, y, x + w, y + h, fill);
        rect.set(x + 4, y + 4, x + w - 4, y + h - 4);
        Bitmap b = t.art != null ? t.art : t.game != null ? t.game.art() : null;
        canvas.save();
        canvas.clipRect(rect);
        if (b != null) {
            float s = t.game != null ? Math.max(rect.width() / b.getWidth(), rect.height() / b.getHeight())
                    : Banners.halfFill(b, rect.width(), rect.height());
            if (t.game == null) {
                if (!t.fillKnown) {
                    t.fill = Banners.edgeColour(b);
                    t.fillKnown = true;
                }
                fill.setColor(withAlpha(t.fill, alpha));
                canvas.drawRect(rect, fill);
            }
            float bw = b.getWidth() * s, bh = b.getHeight() * s, cx = rect.centerX(), cy = rect.centerY();
            img.setAlpha(alpha);
            caseArt.set(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2);
            canvas.drawBitmap(b, null, caseArt, img);
            img.setAlpha(255);
        } else {
            fill.setColor(withAlpha(GREEN, alpha));
            canvas.drawRect(rect, fill);
            Bitmap icon = t.icon != null ? asset("metro/icons/" + t.icon + ".png") : null;
            if (icon != null) {
                float iw = rect.width() * 0.45f, ih = iw * icon.getHeight() / icon.getWidth();
                caseArt.set(rect.centerX() - iw / 2, rect.centerY() - ih / 2, rect.centerX() + iw / 2, rect.centerY() + ih / 2);
                img.setAlpha(alpha);
                canvas.drawBitmap(icon, null, caseArt, img);
                img.setAlpha(255);
            }
        }
        canvas.restore();
    }

    private final RectF caseArt = new RectF();

    /** A name broken into at most two lines that fit, the second ellipsized. */
    private java.util.List<String> twoLines(String s, float w) {
        java.util.List<String> out = new ArrayList<>();
        if (text.measureText(s) <= w) {
            out.add(s);
            return out;
        }
        int cut = s.length();
        while (cut > 0 && (text.measureText(s, 0, cut) > w || (cut < s.length() && s.charAt(cut) != ' '))) cut--;
        if (cut <= 0) cut = Math.max(1, text.breakText(s, true, w, null));
        out.add(s.substring(0, cut).trim());
        out.add(XboxNotice.ellipsize(text, s.substring(cut).trim(), w));
        return out;
    }

    private void drawPage(Canvas canvas, float k, int alpha) {
        MetroTab p = page;
        if (p == null || alpha <= 0) return;
        if (p.shelf) {
            drawShelf(canvas, p, k, alpha);
            return;
        }
        text.setTypeface(light);
        text.setTextSize(tabSize);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(withAlpha(Color.WHITE, alpha));
        float left = (W - (PAGE_W * PAGE_COLS + GAP * (PAGE_COLS - 1))) / 2;
        XboxNotice.sharp(canvas, text, p.label, left, 165, k);
        canvas.save();
        canvas.clipRect(0, TOP - 24, W, TOP + 2 * ROW + GAP + 24);
        float oy = TOP - pageScroll.value * (ROW + GAP);
        drawTiles(canvas, p, 0, oy, alpha, k);
        canvas.restore();
        // more rows below, or above: a faint arrow, as the console's scroll hints
        int rows = (p.tiles.size() + (int) PAGE_COLS - 1) / (int) PAGE_COLS;
        text.setTextSize(tileSize);
        text.setColor(withAlpha(0xB0FFFFFF, alpha));
        text.setTextAlign(Paint.Align.CENTER);
        if (p.scroll + 2 < rows) XboxNotice.sharp(canvas, text, "▾", W / 2, TOP + 2 * ROW + GAP + 28, k);
        if (p.scroll > 0) XboxNotice.sharp(canvas, text, "▴", W / 2, TOP - 12, k);
    }

    private void drawTile(Canvas canvas, Tile t, float ox, float oy, int alpha, float k) {
        float x = ox + t.x, y = oy + t.y;
        if (x > W || x + t.w < 0 || alpha <= 0) return;
        switch (t.kind) {
            case GREEN: drawGreen(canvas, t, x, y, alpha, k); break;
            case ART: drawArt(canvas, t, x, y, alpha, k); break;
            case SEARCH: drawSearch(canvas, t, x, y, alpha, k); break;
            case BING_LOGO: {
                text.setTypeface(Typeface.create(regular, Typeface.BOLD));
                text.setTextSize(logoSize);
                text.setTextAlign(Paint.Align.LEFT);
                text.setColor(withAlpha(Color.WHITE, alpha));
                XboxNotice.sharp(canvas, text, "bing", x, y + t.h * 0.5f + logoSize * 0.3f, k);
                break;
            }
            case AVATARS:
                // geometry only: the live 3D avatar (an AvatarView) is composited over this box
                break;
            case PROFILE: {
                text.setTypeface(regular);
                text.setTextAlign(Paint.Align.LEFT);
                text.setTextSize(tileSize);
                text.setColor(withAlpha(Color.WHITE, alpha));
                XboxNotice.sharp(canvas, text, Gamer.tag(), x, y + 22, k);
                text.setTextSize(tileSize * 0.7f);
                XboxNotice.sharp(canvas, text, Gamer.score() + " G", x, y + 44, k);
                break;
            }
            default:
                break;
        }
    }

    private void drawGreen(Canvas canvas, Tile t, float x, float y, int alpha, float k) {
        fill.setColor(withAlpha(t.dim ? blend(GREEN, Color.rgb(52, 56, 59), 0.45f) : GREEN, alpha));
        rect.set(x, y, x + t.w, y + t.h);
        canvas.drawRect(rect, fill);
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(t.w, t.h);
        fill.setShader(greenShade);
        fill.setAlpha(alpha);
        canvas.drawRect(0, 0, 1, 1, fill);
        fill.setShader(null);
        canvas.restore();
        int inner = t.dim ? alpha * 110 / 255 : alpha;
        Bitmap icon = t.icon != null ? asset("metro/icons/" + t.icon + ".png") : null;
        if (icon != null) {
            // as on the console: about two fifths of the tile's short side, a little above its middle
            float box = Math.min(t.w, t.h) * (t.h < 120 ? 0.36f : 0.4f);
            float s = Math.min(box / icon.getWidth(), box / icon.getHeight());
            float iw = icon.getWidth() * s, ih = icon.getHeight() * s;
            float cx = x + t.w / 2, cy = y + t.h * (t.h < 120 ? 0.4f : 0.42f);
            rect.set(cx - iw / 2, cy - ih / 2, cx + iw / 2, cy + ih / 2);
            img.setAlpha(inner);
            canvas.drawBitmap(icon, null, rect, img);
            img.setAlpha(255);
        }
        drawTitle(canvas, t, x, y, inner, k);
    }

    private void drawTitle(Canvas canvas, Tile t, float x, float y, int alpha, float k) {
        if (t.title == null || t.title.isEmpty()) return;
        text.setTypeface(regular);
        text.setTextSize(t.w < 160 && t.h < 120 ? tileSize * 0.85f : tileSize);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(withAlpha(Color.WHITE, alpha));
        String[] lines = t.title.split("\n");
        float base = y + t.h - 11;
        for (int i = lines.length - 1; i >= 0; i--) {
            XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, lines[i], t.w - 18), x + 10, base, k);
            base -= text.getTextSize() * 1.17f;
        }
    }

    private void drawArt(Canvas canvas, Tile t, float x, float y, int alpha, float k) {
        Bitmap wnArt = (t.watchNext != null && watchNext != null) ? watchNext.art(t.watchNext) : null;
        Bitmap b = wnArt != null ? wnArt : (t.art != null ? t.art : t.game != null ? t.game.art() : t.friend != null ? t.friend.picture() : null);
        if (b == null) {
            drawGreen(canvas, t, x, y, alpha, k);
            drawTileOverlays(canvas, t, x, y, alpha, k);
            return;
        }
        if (wnArt != null) {
            rect.set(x, y, x + t.w, y + t.h);
            img.setAlpha(alpha);
            WatchNext.drawCover(canvas, b, rect, img);
            img.setAlpha(255);
        } else {
            if (!t.fillKnown) {
                t.fill = Banners.edgeColour(b);
                t.fillKnown = true;
            }
            fill.setColor(withAlpha(t.fill, alpha));
            rect.set(x, y, x + t.w, y + t.h);
            canvas.drawRect(rect, fill);
            // halfway between showing the whole banner and filling the tile with it: a little off its sides,
            // and its edge colour above and below
            float s = Banners.halfFill(b, t.w, t.h);
            canvas.save();
            canvas.clipRect(x, y, x + t.w, y + t.h);
            float bw = b.getWidth() * s, bh = b.getHeight() * s;
            rect.set(x + (t.w - bw) / 2, y + (t.h - bh) / 2, x + (t.w + bw) / 2, y + (t.h + bh) / 2);
            img.setAlpha(alpha);
            canvas.drawBitmap(b, null, rect, img);
            img.setAlpha(255);
            canvas.restore();
        }
        if (t.title != null) {
            canvas.save();
            canvas.translate(x, y + t.h * 0.45f);
            canvas.scale(t.w, t.h * 0.55f);
            fill.setShader(artShade);
            fill.setAlpha(alpha);
            canvas.drawRect(0, 0, 1, 1, fill);
            fill.setShader(null);
            canvas.restore();
            drawTitle(canvas, t, x, y, alpha, k);
        }
        drawTileOverlays(canvas, t, x, y, alpha, k);
    }

    private void drawTileOverlays(Canvas canvas, Tile t, float x, float y, int alpha, float k) {
        if (t.badge != null && !t.badge.isEmpty()) {
            text.setTypeface(regular);
            text.setTextSize(11f);
            text.setTextAlign(Paint.Align.LEFT);
            String btxt = t.badge.toUpperCase(java.util.Locale.US);
            float bw = Math.min(t.w - 16f, text.measureText(btxt) + 12f);
            fill.setColor(withAlpha(0xCC107C10, alpha));
            canvas.drawRect(x + 8f, y + 8f, x + 8f + bw, y + 26f, fill);
            text.setColor(withAlpha(Color.WHITE, alpha));
            canvas.save();
            canvas.clipRect(x + 8f, y + 8f, x + 8f + bw, y + 26f);
            XboxNotice.sharp(canvas, text, btxt, x + 14f, y + 21f, k);
            canvas.restore();
        }
        if (t.watchNext != null && t.watchNext.progress() > 0f) {
            float bh = 5f;
            fill.setColor(withAlpha(0x88000000, alpha));
            canvas.drawRect(x, y + t.h - bh, x + t.w, y + t.h, fill);
            fill.setColor(withAlpha(0xFF9BF00B, alpha));
            canvas.drawRect(x, y + t.h - bh, x + t.w * Math.max(0f, Math.min(1f, t.watchNext.progress())), y + t.h, fill);
        }
    }

    private void drawSearch(Canvas canvas, Tile t, float x, float y, int alpha, float k) {
        fill.setColor(withAlpha(0xC8000000, alpha));
        rect.set(x, y, x + t.w, y + t.h);
        canvas.drawRect(rect, fill);
        line.setStrokeWidth(2);
        line.setColor(withAlpha(Color.WHITE, alpha));
        rect.inset(1, 1);
        canvas.drawRect(rect, line);
        text.setTypeface(regular);
        text.setTextSize(searchSize);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(withAlpha(Color.WHITE, alpha));
        XboxNotice.sharp(canvas, text, "search Xbox for TV...", x + 21, y + t.h / 2 + searchSize * 0.33f, k);
        // the magnifier
        float mx = x + t.w - 47, my = y + t.h / 2 - 3;
        line.setStrokeWidth(3);
        canvas.drawCircle(mx, my, 9, line);
        line.setStrokeWidth(4);
        line.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(mx - 6.5f, my + 6.5f, mx - 15, my + 15, line);
        line.setStrokeCap(Paint.Cap.BUTT);
    }

    /** Top right, as the console: friends online, messages, gamerscore and the gamer picture. */
    private void drawHeader(Canvas canvas, float k) {
        rect.set(1146, 60, 1176, 90);
        canvas.drawBitmap(Gamer.picture(), null, rect, img);
        text.setTypeface(regular);
        text.setTextSize(tagSize);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(Color.WHITE);
        float x = 1134;
        x = headerItem(canvas, k, x, "blades/icons/gscore.png", Gamer.score(), true);
        x = headerItem(canvas, k, x - 22, "metro/icons/mail.png", String.valueOf(Gamer.messages()), false);
        headerItem(canvas, k, x - 22, "metro/icons/friends.png", String.valueOf(Gamer.friendsOnline()), false);
    }

    /**
     * One header figure ending at x: an icon then a number, or (the gamerscore) the number then its G.
     * Returns the left edge it took up.
     */
    private float headerItem(Canvas canvas, float k, float x, String icon, String value, boolean iconAfter) {
        Bitmap b = asset(icon);
        float ih = 20, iw = b == null ? 0 : ih * b.getWidth() / b.getHeight(), cy = 75;
        if (iconAfter) {
            if (b != null) {
                rect.set(x - iw, cy - ih / 2, x, cy + ih / 2);
                canvas.drawBitmap(b, null, rect, img);
                x -= iw + 5;
            }
            XboxNotice.sharp(canvas, text, value, x, 82, k);
            return x - text.measureText(value);
        }
        XboxNotice.sharp(canvas, text, value, x, 82, k);
        x -= text.measureText(value) + 6;
        if (b != null) {
            rect.set(x - iw, cy - ih / 2, x, cy + ih / 2);
            canvas.drawBitmap(b, null, rect, img);
            x -= iw;
        }
        return x;
    }

    /** A Select, Y Search / B Back, and X Up Next / Options on app tiles. */
    private void drawLegend(Canvas canvas, float k) {
        float x = 140;
        x = legend(canvas, k, x, "A", Color.rgb(96, 176, 44), "Select");
        if (page == null) x = legend(canvas, k, x + 18, "Y", Color.rgb(230, 170, 30), "Search");
        else x = legend(canvas, k, x + 18, "B", Color.rgb(210, 50, 40), "Back");
        Tile f = focused();
        if (f != null && f.pkg != null) {
            boolean hasWn = watchNext != null && watchNext.hasAnyForPackage(f.pkg);
            legend(canvas, k, x + 18, "X", Color.rgb(34, 128, 214), hasWn ? "Up Next (Hold A)" : "Options (Hold A)");
        }
    }

    private float legend(Canvas canvas, float k, float x, String letter, int colour, String label) {
        float cy = 653, r = 11;
        Shader s = buttons.get(colour);
        if (s == null) {
            s = new android.graphics.RadialGradient(r - 3, -4, r * 1.6f,
                    new int[] {blend(colour, Color.WHITE, 0.35f), colour, blend(colour, Color.BLACK, 0.3f)},
                    new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP);
            buttons.put(colour, s);
        }
        canvas.save();
        canvas.translate(x, cy);
        fill.setColor(Color.WHITE);
        fill.setShader(s);
        canvas.drawCircle(r, 0, r, fill);
        canvas.restore();
        fill.setShader(null);
        text.setTypeface(Typeface.create(regular, Typeface.BOLD));
        text.setTextSize(15);
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(Color.WHITE);
        XboxNotice.sharp(canvas, text, letter, x + r, cy + 5.5f, k);
        text.setTypeface(regular);
        text.setTextSize(legendSize);
        text.setTextAlign(Paint.Align.LEFT);
        float tx = x + 2 * r + 9;
        XboxNotice.sharp(canvas, text, label, tx, cy + 7, k);
        return tx + text.measureText(label);
    }

    // ---------------------------------------------------------------- helpers

    Bitmap asset(String path) {
        if (assets.containsKey(path)) return assets.get(path);
        Bitmap b;
        try (InputStream in = getContext().getAssets().open(path)) {
            b = BitmapFactory.decodeStream(in);
        } catch (Exception e) {
            b = null;
        }
        assets.put(path, b);
        return b;
    }

    private static int withAlpha(int c, int a) {
        int base = Color.alpha(c);
        return (c & 0x00FFFFFF) | (Math.max(0, Math.min(255, base * a / 255)) << 24);
    }

    private static int blend(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
}
