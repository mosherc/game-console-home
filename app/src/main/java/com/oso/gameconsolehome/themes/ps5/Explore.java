package com.oso.gameconsolehome.themes.ps5;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.hardware.BatteryState;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.view.InputDevice;
import android.view.KeyEvent;

import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Explore, as the console's 2024 redesign has it: "Welcome back" over a grid of widgets under the row, made
 * of what a TV has. The player's Xbox profile stands in for trophies and friends; the controller, the storage
 * and what was opened, used most and installed last are the TV's own. Laid out from 2024 footage in 1080p:
 * columns 504 wide and 528 apart, rows in units of 152 with 24 between, scrolling sideways by column.
 */
final class Explore {
    /** What OK on a widget does beyond opening an item: the console's own pages. */
    interface Listener {
        void sound(Home.Sound s);

        void open(HomeItem it);

        /** A bar element's page: TopBar.SETTINGS, TopBar.PROFILE. */
        void bar(int element);
    }

    private enum Kind { TROPHIES, CONTROLLER, STORAGE, LAST, PREVIOUS, FAVOURITE, NEWS, NEWEST, FRIENDS, ACTIVITY }

    private static final class Widget {
        final Kind kind;
        final int col, row, span;

        Widget(Kind kind, int col, int row, int span) {
            this.kind = kind;
            this.col = col;
            this.row = row;
            this.span = span;
        }
    }

    private static final Widget[] GRID = {
            new Widget(Kind.TROPHIES, 0, 0, 1), new Widget(Kind.CONTROLLER, 0, 1, 1), new Widget(Kind.STORAGE, 0, 2, 1),
            new Widget(Kind.LAST, 1, 0, 3),
            new Widget(Kind.PREVIOUS, 2, 0, 2), new Widget(Kind.FAVOURITE, 2, 2, 1),
            new Widget(Kind.NEWS, 3, 0, 1), new Widget(Kind.NEWEST, 3, 1, 2),
            new Widget(Kind.FRIENDS, 4, 0, 1), new Widget(Kind.ACTIVITY, 4, 1, 2)};
    private static final int COLUMNS = 5;

    /** Where it sits under the row; entering the widgets lifts it all by LIFT. */
    static final float LIFT = 128;
    private static final float LEFT = 172, WELCOME_BASELINE = 485, TOP = 528;
    private static final float COL_W = 504, COL_PITCH = 528, UNIT = 152, GAP = 24, RADIUS = 14;
    private static final int PANEL = Color.argb(225, 20, 22, 28), TRACK = Color.argb(70, 255, 255, 255);
    private static final int CYAN = Color.rgb(0, 170, 240), PLUS = Color.rgb(255, 196, 0), USED = Color.rgb(150, 90, 230);
    private static final int NEWS_TOP = Color.rgb(16, 84, 255), NEWS_BOTTOM = Color.rgb(8, 44, 190);

    private final Context context;
    private final Ps5Ui ui;
    private final Tiles tiles;
    private final Listener listener;
    private final Paint welcome, stat, body, bodyDim, title, titleBig, small, centre, centreSmall, onWhite;
    private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG), news = new Paint(Paint.ANTI_ALIAS_FLAG),
            ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    /** Unit-height gradients, built once and placed per widget with a matrix: no shaders made per frame. */
    private final LinearGradient foot = new LinearGradient(0, 0, 0, 1, Color.TRANSPARENT, Color.argb(200, 0, 0, 0), Shader.TileMode.CLAMP),
            head = new LinearGradient(0, 0, 0, 1, Color.argb(170, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP),
            blue = new LinearGradient(0, 0, 1, 1, NEWS_TOP, NEWS_BOTTOM, Shader.TileMode.CLAMP);
    private final Matrix place = new Matrix();
    /** The grid's sideways scroll, in columns. */
    private final Spring scroll = new Spring(Spring.ROW);
    private HomeItem last, previous, favourite, newest;
    private List<HomeItem> played = new ArrayList<>();
    private int focus = -1;
    /** Read when the widgets are entered, so they're current without being polled. */
    private String controllerName = "", storageFree = "", storageUsed = "", storageTotal = "";
    private float storageShare, battery = -1;
    private boolean controller;

    Explore(Context context, SstType type, Ps5Ui ui, Tiles tiles, Listener listener) {
        this.context = context;
        this.ui = ui;
        this.tiles = tiles;
        this.listener = listener;
        welcome = Lettering.style(type.light, 34, Color.WHITE);
        stat = Lettering.style(type.medium, 24, Color.WHITE);
        body = Lettering.style(type.light, 24, Color.WHITE);
        bodyDim = Lettering.style(type.light, 21, Color.argb(215, 255, 255, 255));
        title = Lettering.style(type.medium, 25, Color.WHITE);
        titleBig = Lettering.style(type.medium, 28, Color.WHITE);
        small = Lettering.style(type.light, 22, Color.WHITE);
        centre = Lettering.style(type.medium, 21, Color.WHITE);
        centre.setTextAlign(Paint.Align.CENTER);
        centreSmall = Lettering.style(type.medium, 17, Color.WHITE);
        centreSmall.setTextAlign(Paint.Align.CENTER);
        onWhite = Lettering.style(type.medium, 17, Color.rgb(24, 24, 27));
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeCap(Paint.Cap.BUTT);
    }

    /** New contents: the last two opened, the most opened, and the app installed last. */
    void set(Ps5Model m) {
        played = m.played;
        List<HomeItem> opened = new ArrayList<>();
        favourite = null;
        newest = null;
        long newestAt = 0;
        PackageManager pm = context.getPackageManager();
        for (HomeItem it : m.all) {
            if (it.lastOpened > 0) opened.add(it);
            if (it.opens > 0 && (favourite == null || it.opens > favourite.opens)) favourite = it;
            if (it.kind != HomeItem.Kind.APP || it.pkg == null) continue;
            try {
                long at = pm.getPackageInfo(Catalog.realPackage(it.pkg), 0).firstInstallTime;
                if (at > newestAt) {
                    newestAt = at;
                    newest = it;
                }
            } catch (PackageManager.NameNotFoundException ignored) {
                // a web game or a removed app: never the newest
            }
        }
        opened.sort((a, b) -> Long.compare(b.lastOpened, a.lastOpened));
        last = opened.size() > 0 ? opened.get(0) : null;
        previous = opened.size() > 1 ? opened.get(1) : null;
    }


    boolean animating() { return scroll.moving(); }

    /** Focus comes down from the row onto the first widget. */
    void enter() {
        refresh();
        focus = 0;
        scroll.to(0);
    }

    void leave() {
        focus = -1;
        scroll.to(0);
    }

    private void refresh() {
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        long total = fs.getTotalBytes(), free = fs.getAvailableBytes();
        storageShare = total > 0 ? (float) (total - free) / total : 0;
        storageFree = gb(free);
        storageUsed = gb(total - free);
        storageTotal = gb(total);
        controller = false;
        controllerName = "Remote";
        battery = -1;
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice d = InputDevice.getDevice(id);
            if (d == null || d.isVirtual()) continue;
            if ((d.getSources() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) {
                controller = true;
                controllerName = d.getName();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    BatteryState b = d.getBatteryState();
                    if (b.isPresent() && !Float.isNaN(b.getCapacity())) battery = b.getCapacity();
                }
                break;
            }
        }
    }

    private static String gb(long bytes) { return String.format(Locale.US, "%.1f GB", bytes / 1e9); }

    // ---------------------------------------------------------------- drawing

    /** Draws it at an opacity; its own lift is the home's, applied by the caller. */
    void draw(Canvas c, long now, float a) {
        if (a <= 0) return;
        scroll.step(now);
        Lettering.text(c, "Welcome back, " + Gamer.tag(), LEFT, WELCOME_BASELINE, welcome, a);
        float dx = -scroll.value * COL_PITCH;
        for (int i = 0; i < GRID.length; i++) {
            Widget w = GRID[i];
            float l = LEFT + w.col * COL_PITCH + dx, t = TOP + w.row * (UNIT + GAP);
            if (l > Ps5View.W || l + COL_W < 0) continue;
            float b = t + w.span * UNIT + (w.span - 1) * GAP;
            widget(c, w.kind, l, t, l + COL_W, b, a);
            if (i == focus) ui.ring(c, l, t, l + COL_W, b, RADIUS, a);
        }
    }

    private void widget(Canvas c, Kind k, float l, float t, float rr, float b, float a) {
        switch (k) {
            case TROPHIES: trophies(c, l, t, rr, b, a); break;
            case CONTROLLER: controller(c, l, t, rr, b, a); break;
            case STORAGE: storage(c, l, t, rr, b, a); break;
            case LAST: picture(c, last, l, t, rr, b, a, null, last == null ? "Nothing played yet" : last.label, null); break;
            case PREVIOUS:
                picture(c, previous, l, t, rr, b, a, null, previous == null ? "Play something" : previous.label,
                        previous == null ? "It shows here" : Home.ago(System.currentTimeMillis() - previous.lastOpened));
                break;
            case FAVOURITE: favourite(c, l, t, rr, b, a); break;
            case NEWS: news(c, l, t, rr, b, a); break;
            case NEWEST: picture(c, newest, l, t, rr, b, a, "New on Your TV", newest == null ? "" : newest.label, null); break;
            case FRIENDS: friends(c, l, t, rr, b, a); break;
            default: activity(c, l, t, rr, b, a);
        }
    }

    private void panel(Canvas c, float l, float t, float rr, float b, float a) {
        ui.box(c, l, t, rr, b, RADIUS, PANEL, a);
    }

    private void trophies(Canvas c, float l, float t, float rr, float b, float a) {
        panel(c, l, t, rr, b, a);
        ui.trophy(c, l + 36, t + 43, 26, Ps5Ui.GOLD, a);
        Lettering.text(c, String.valueOf(Gamer.achievements()), l + 60, t + 52, stat, a);
        float x = l + 60 + stat.measureText(String.valueOf(Gamer.achievements())) + 44;
        ui.box(c, x - 12, t + 31, x + 12, t + 55, 12, Color.WHITE, a);
        Lettering.text(c, "G", x - 7, t + 49, onWhite, a);
        Lettering.text(c, Gamer.score(), x + 22, t + 52, stat, a);
        // the games are this TV's own: the latest played where the console has its next trophy level
        ui.star(c, l + 30, t + 96, 24, Ps5Ui.GOLD, a);
        Lettering.text(c, played.size() + (played.size() == 1 ? " game played" : " games played"), l + 50, t + 104, stat, a);
        if (played.isEmpty()) {
            Lettering.text(c, "Nothing played on this TV yet", l + 16, t + 133, body, a);
            return;
        }
        HomeItem g = played.get(0);
        String ago = Home.ago(System.currentTimeMillis() - g.lastOpened);
        Lettering.text(c, ago, rr - 16 - bodyDim.measureText(ago), t + 133, bodyDim, a);
        Lettering.text(c, Lettering.fit(g.label, body, rr - l - 48 - bodyDim.measureText(ago)), l + 16, t + 133, body, a);
    }

    private void controller(Canvas c, float l, float t, float rr, float b, float a) {
        panel(c, l, t, rr, b, a);
        float cx = l + 72, cy = t + 76;
        ringPaint.setStrokeWidth(10);
        ringPaint.setColor(controller ? CYAN : TRACK);
        ringPaint.setAlpha(Math.round(Color.alpha(ringPaint.getColor()) * a));
        c.drawCircle(cx, cy, 51, ringPaint);
        ui.box(c, cx - 46, cy - 46, cx + 46, cy + 46, 46, Color.rgb(40, 44, 52), a);
        if (controller) {
            Lettering.text(c, "1", cx, t + 66, centre, a);
            ui.controller(c, cx, cy + 12, 40, Color.WHITE, a);
        } else {
            ui.tv(c, cx, cy + 2, 44, Color.WHITE, a);
        }
        Lettering.text(c, Lettering.fit(controllerName, small, rr - l - 160), l + 144, t + 68, small, a);
        if (controller) ui.battery(c, l + 158, t + 90, 22, battery, Color.WHITE, a);
        else Lettering.text(c, "No controller connected", l + 144, t + 100, bodyDim, a);
    }

    private void storage(Canvas c, float l, float t, float rr, float b, float a) {
        panel(c, l, t, rr, b, a);
        ui.drive(c, l + 36, t + 36, 26, Color.WHITE, a);
        Lettering.text(c, "Console Storage", l + 60, t + 44, title, a);
        legend(c, l, t + 80, USED, "Used  " + storageUsed, a);
        legend(c, l, t + 110, TRACK, "Total  " + storageTotal, a);
        float cx = l + 428, cy = t + 77, rad = 56;
        r.set(cx - rad, cy - rad, cx + rad, cy + rad);
        ringPaint.setStrokeWidth(9);
        ringPaint.setColor(CYAN);
        ringPaint.setAlpha(Math.round(255 * a));
        c.drawArc(r, -90 + 360 * storageShare, 360 * (1 - storageShare), false, ringPaint);
        ringPaint.setColor(USED);
        ringPaint.setAlpha(Math.round(255 * a));
        c.drawArc(r, -90, 360 * storageShare, false, ringPaint);
        Lettering.text(c, storageFree, cx, t + 74, centre, a);
        Lettering.text(c, "Free", cx, t + 98, centreSmall, a);
    }

    private void legend(Canvas c, float l, float baseline, int colour, String text, float a) {
        ui.box(c, l + 38, baseline - 13, l + 48, baseline - 3, 5, colour, a);
        Lettering.text(c, text, l + 58, baseline, bodyDim, a);
    }

    /**
     * A picture widget: the item's art filling it, darkened at the foot under its text, with a header at the
     * top when given.
     */
    private void picture(Canvas c, HomeItem it, float l, float t, float rr, float b, float a, String header, String name, String sub) {
        r.set(l, t, rr, b);
        Bitmap pic = it == null ? null : tiles.backdrop(it.key);
        if (pic == null && it != null) pic = it.banner;
        if (pic != null) {
            tiles.picture(c, pic, r, RADIUS, a, 0.72f);
        } else {
            panel(c, l, t, rr, b, a);
            if (it != null) tiles.draw(c, it, (l + rr) / 2 - 70, (t + b) / 2 - 90, 140, a);
        }
        shade.setAlpha(Math.round(255 * a));
        shade(c, foot, l, b - 180, 1, 180);
        if (header != null) {
            shade(c, head, l, t, 1, 110);
            ui.plus(c, l + 34, t + 36, 26, PLUS, a);
            Lettering.text(c, header, l + 60, t + 44, title, a);
        }
        if (sub != null) {
            Lettering.text(c, Lettering.fit(name, titleBig, rr - l - 32), l + 16, b - 55, titleBig, a);
            Lettering.text(c, sub, l + 16, b - 23, body, a);
        } else {
            Lettering.text(c, Lettering.fit(name, titleBig, rr - l - 32), l + 16, b - 28, titleBig, a);
        }
    }

    /** The widget's rounded rect (r) shaded by a unit gradient scaled to w x h at (x, y). */
    private void shade(Canvas c, LinearGradient g, float x, float y, float w, float h) {
        place.setScale(w, h);
        place.postTranslate(x, y);
        g.setLocalMatrix(place);
        shade.setShader(g);
        c.drawRoundRect(r, RADIUS, RADIUS, shade);
        shade.setShader(null);
    }

    private void favourite(Canvas c, float l, float t, float rr, float b, float a) {
        panel(c, l, t, rr, b, a);
        ui.heart(c, l + 36, t + 36, 26, Color.WHITE, a);
        Lettering.text(c, "Your Favourite", l + 60, t + 44, title, a);
        if (favourite == null) {
            Lettering.text(c, "Open something a few times", l + 16, t + 96, body, a);
            return;
        }
        float thumb = 120;
        tiles.draw(c, favourite, rr - 16 - thumb, t + 16, thumb, a);
        Lettering.text(c, Lettering.fit(favourite.label, body, rr - l - thumb - 48), l + 16, t + 96, body, a);
        ui.play(c, l + 28, t + 123, 18, PLUS, a);
        Lettering.text(c, "Opened " + favourite.opens + (favourite.opens == 1 ? " time" : " times"), l + 46, t + 130, stat, a);
    }

    private void news(Canvas c, float l, float t, float rr, float b, float a) {
        news.setAlpha(Math.round(255 * a));
        r.set(l, t, rr, b);
        place.setScale(rr - l, b - t);
        place.postTranslate(l, t);
        blue.setLocalMatrix(place);
        news.setShader(blue);
        c.drawRoundRect(r, RADIUS, RADIUS, news);
        Lettering.text(c, "What's New", l + 16, t + 98, titleBig, a);
        Lettering.text(c, "Switch themes in Settings", l + 16, t + 130, body, a);
    }

    private void friends(Canvas c, float l, float t, float rr, float b, float a) {
        panel(c, l, t, rr, b, a);
        List<Gamer.Friend> all = Gamer.friends();
        float x = l + 36;
        for (int i = 0; i < Math.min(5, all.size()); i++, x += 38) {
            tiles.circle(c, all.get(i).picture(), x, t + 36, 21, a);
        }
        if (all.isEmpty()) ui.people(c, l + 36, t + 36, 30, Color.WHITE, a);
        Lettering.text(c, "Friends", l + 16, t + 98, title, a);
        int online = Gamer.friendsOnline();
        String who = online == 0 ? "No friends online"
                : firstOnline(all) + (online > 1 ? " + " + (online - 1) + " others online" : " is online");
        if (online > 0) ui.box(c, l + 18, t + 119, l + 28, t + 129, 5, Ps5Ui.ONLINE, a);
        Lettering.text(c, Lettering.fit(who, small, rr - l - 60), l + (online > 0 ? 36 : 16), t + 130, small, a);
    }

    private static String firstOnline(List<Gamer.Friend> all) {
        for (Gamer.Friend f : all) if (f.online) return f.tag;
        return all.isEmpty() ? "" : all.get(0).tag;
    }

    private void activity(Canvas c, float l, float t, float rr, float b, float a) {
        panel(c, l, t, rr, b, a);
        ui.people(c, l + 36, t + 36, 26, Color.WHITE, a);
        Lettering.text(c, "Friends Activity", l + 60, t + 44, title, a);
        Gamer.Friend f = Gamer.friends().isEmpty() ? null : Gamer.friends().get(0);
        if (f == null) {
            Lettering.text(c, "Nothing to show yet", l + 16, b - 28, body, a);
            return;
        }
        tiles.circle(c, f.picture(), l + 76, t + 160, 56, a);
        if (f.online) ui.box(c, l + 112, t + 196, l + 132, t + 216, 10, Ps5Ui.ONLINE, a);
        Lettering.text(c, f.tag, l + 16, b - 78, titleBig, a);
        Lettering.text(c, f.online ? "Online" : "Offline", l + 16, b - 52, bodyDim, a);
        Lettering.text(c, Lettering.fit(f.presence, body, rr - l - 32), l + 16, b - 22, body, a);
    }

    // ---------------------------------------------------------------- keys

    /** A key while a widget has focus; false when up leaves the widgets for the row. */
    boolean key(int k, boolean first) {
        Widget w = GRID[focus];
        if (k == KeyEvent.KEYCODE_DPAD_UP) {
            if (w.row == 0) return false;
            move(find(w.col, w.row - 1));
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (w.row + w.span < 3) move(find(w.col, w.row + w.span));
        } else if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (w.col > 0) move(find(w.col - 1, w.row));
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (w.col < COLUMNS - 1) move(find(w.col + 1, w.row));
        } else if (Keys.ok(k) && first) {
            choose(w.kind);
        }
        return true;
    }

    /** The widget covering a column's row. */
    private static int find(int col, int row) {
        for (int i = 0; i < GRID.length; i++) {
            Widget w = GRID[i];
            if (w.col == col && row >= w.row && row < w.row + w.span) return i;
        }
        return 0;
    }

    private void move(int to) {
        focus = to;
        // the focused column stays within the first three, the grid sliding left past them
        scroll.to(Math.max(0, GRID[to].col - 2));
        listener.sound(Home.Sound.MOVE);
    }

    private void choose(Kind k) {
        HomeItem it = k == Kind.LAST ? last : k == Kind.PREVIOUS ? previous : k == Kind.FAVOURITE ? favourite
                : k == Kind.NEWEST ? newest : null;
        if (it != null) {
            listener.sound(Home.Sound.SELECT);
            listener.open(it);
        } else if (k == Kind.NEWS || k == Kind.STORAGE || k == Kind.CONTROLLER) {
            listener.sound(Home.Sound.SELECT);
            listener.bar(TopBar.SETTINGS);
        } else if (k == Kind.TROPHIES || k == Kind.FRIENDS || k == Kind.ACTIVITY) {
            listener.sound(Home.Sound.SELECT);
            listener.bar(TopBar.PROFILE);
        }
    }
}
