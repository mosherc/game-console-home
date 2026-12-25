package com.oso.gameconsolehome.themes.ps5;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.core.WatchNext;

import java.text.DateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The cards under the selected tile's buttons, as the console's game hub has them: their tops peek over
 * the foot of the screen and Down from the buttons lifts them into view. Here they're made of what the TV
 * knows: the app's picture to jump back in, how it's been used, and its details.
 */
final class Cards {
    static final int COUNT = 3, RESUME = 0, ACTIVITY = 1, INFO = 2;
    private static final int MAX_WN_PER_APP = 8, MAX_WN_QUEUE = 12;
    /** Where they sit on the home, peeking; the home lifts its page by LIFT to show them whole. */
    static final float TOP = 983, LIFT = 330;
    private static final float W = 503, PITCH = 536, H = 340, RADIUS = 16;
    private static final float HEADER_BASELINE = 44, ICON_X = 36, ICON_Y = 36, TEXT_X = 62, PAD = 22;
    private static final int PANEL = Color.argb(150, 40, 42, 50);

    private final Context context;
    private final Ps5Ui ui;
    private final Tiles tiles;
    private final WatchNext watchNext;
    private final Paint title, name, body, dim, glyph, pill;
    private final Paint foot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    /** Each app's install date and version, read once (until the apps change). */
    private final Map<String, String[]> details = new HashMap<>();

    Cards(Context context, SstType type, Ps5Ui ui, Tiles tiles, WatchNext watchNext) {
        this.context = context;
        this.ui = ui;
        this.tiles = tiles;
        this.watchNext = watchNext;
        title = Lettering.style(type.medium, 25, Color.WHITE);
        name = Lettering.style(type.medium, 30, Color.WHITE);
        body = Lettering.style(type.light, 25, Color.WHITE);
        dim = Lettering.style(type.light, 22, Ps5Ui.DIM);
        pill = Lettering.style(type.medium, 17, Color.WHITE);
        glyph = Lettering.style(type.medium, 22, Color.WHITE);
        glyph.setTextAlign(Paint.Align.CENTER);
        // the cards never move on the page, so the shading under the picture's text is built once
        foot.setShader(new LinearGradient(0, TOP + H - 190, 0, TOP + H, Color.TRANSPARENT, Color.argb(215, 0, 0, 0),
                Shader.TileMode.CLAMP));
    }

    private List<WatchNext.Item> queueFor(HomeItem it) {
        if (watchNext == null || it == null) return Collections.emptyList();
        if (it.kind == HomeItem.Kind.WATCH_NEXT) {
            List<WatchNext.Item> all = watchNext.all();
            return all.size() > MAX_WN_QUEUE ? all.subList(0, MAX_WN_QUEUE) : all;
        }
        if (it.kind == HomeItem.Kind.APP && it.pkg != null) {
            List<WatchNext.Item> appItems = watchNext.forPackage(it.pkg);
            return appItems.size() > MAX_WN_PER_APP ? appItems.subList(0, MAX_WN_PER_APP) : appItems;
        }
        return Collections.emptyList();
    }

    int count(HomeItem it) {
        List<WatchNext.Item> q = queueFor(it);
        if (it.kind == HomeItem.Kind.WATCH_NEXT) return q.size();
        if (!q.isEmpty()) return q.size() + 2; // Watch Next cards + Activity + Information
        return COUNT;
    }

    WatchNext.Item watchNextAt(HomeItem it, int index) {
        List<WatchNext.Item> q = queueFor(it);
        return index >= 0 && index < q.size() ? q.get(index) : null;
    }

    boolean isInfoCard(HomeItem it, int index) {
        List<WatchNext.Item> q = queueFor(it);
        if (it.kind == HomeItem.Kind.WATCH_NEXT) return false;
        if (!q.isEmpty()) return index == q.size() + 1;
        return index == INFO;
    }

    /** The apps changed: versions may have too. */
    void forget() { details.clear(); }

    static float left(int i) { return Hero.LOGO_X + i * PITCH; }

    /** The cards for an item, the focused one (or -1) ringed. */
    void draw(Canvas c, HomeItem it, int focus, float a) {
        if (a <= 0) return;
        List<WatchNext.Item> q = queueFor(it);
        int total = count(it);
        if (total == 0) return;
        float shift = focus >= 2 ? (focus - 2) * PITCH : 0f;
        if (q.isEmpty()) {
            resume(c, it, left(RESUME), a);
            activity(c, it, left(ACTIVITY), a);
            info(c, it, left(INFO), a);
        } else {
            for (int i = 0; i < q.size(); i++) {
                float l = left(i) - shift;
                if (l + W < 0 || l > Ps5View.W) continue;
                watchNextCard(c, q.get(i), it.kind == HomeItem.Kind.WATCH_NEXT, l, a);
            }
            if (it.kind != HomeItem.Kind.WATCH_NEXT) {
                float al = left(q.size()) - shift;
                if (al + W >= 0 && al <= Ps5View.W) activity(c, it, al, a);
                float il = left(q.size() + 1) - shift;
                if (il + W >= 0 && il <= Ps5View.W) info(c, it, il, a);
            }
        }
        if (focus >= 0 && focus < total) {
            float fl = left(focus) - shift;
            ui.ring(c, fl, TOP, fl + W, TOP + H, RADIUS, a);
        }
    }

    private void watchNextCard(Canvas c, WatchNext.Item item, boolean showApp, float l, float a) {
        r.set(l, TOP, l + W, TOP + H);
        Bitmap pic = watchNext.art(item);
        if (pic != null) {
            tiles.picture(c, pic, r, RADIUS, a, 0.5f);
        } else {
            int ac = item.accentColor();
            int tinted = Color.argb(195, Color.red(ac) / 3 + 22, Color.green(ac) / 3 + 24, Color.blue(ac) / 3 + 32);
            ui.box(c, l, TOP, l + W, TOP + H, RADIUS, tinted, a);
        }
        foot.setAlpha(Math.round(255 * a));
        c.drawRoundRect(r, RADIUS, RADIUS, foot);
        ui.box(c, l, TOP, l + W, TOP + 74, RADIUS, Color.argb(120, 0, 0, 0), a);
        ui.play(c, l + ICON_X, TOP + ICON_Y, 22, Color.WHITE, a);
        String header = showApp && !item.appLabel.isEmpty()
                ? (item.typeLabel() + " · " + item.appLabel)
                : item.typeLabel();
        Lettering.text(c, Lettering.fit(header, pill, W - TEXT_X - PAD), l + TEXT_X, TOP + HEADER_BASELINE - 2, pill, a);
        float progress = item.progress();
        float titleY = progress > 0f ? (TOP + H - 72) : (TOP + H - 62);
        float subY = progress > 0f ? (TOP + H - 38) : (TOP + H - 26);
        Lettering.text(c, Lettering.fit(item.title, name, W - PAD * 2), l + PAD, titleY, name, a);
        String sub = item.subtitle();
        if (sub.isEmpty()) sub = item.appLabel;
        Lettering.text(c, Lettering.fit(sub, dim, W - PAD * 2), l + PAD, subY, dim, a);
        if (progress > 0f) {
            float barL = l + PAD, barR = l + W - PAD, barT = TOP + H - 18, barB = TOP + H - 12;
            ui.box(c, barL, barT, barR, barB, 3, Color.argb(90, 255, 255, 255), a);
            ui.box(c, barL, barT, barL + (barR - barL) * progress, barB, 3, Color.WHITE, a);
        }
    }

    private void resume(Canvas c, HomeItem it, float l, float a) {
        r.set(l, TOP, l + W, TOP + H);
        Bitmap pic = tiles.backdrop(it.key);
        if (pic == null) pic = it.banner;
        if (pic != null) tiles.picture(c, pic, r, RADIUS, a, 0.72f);
        else ui.box(c, l, TOP, l + W, TOP + H, RADIUS, PANEL, a);
        foot.setAlpha(Math.round(255 * a));
        c.drawRoundRect(r, RADIUS, RADIUS, foot);
        ui.play(c, l + ICON_X, TOP + ICON_Y, 24, Color.WHITE, a);
        Lettering.text(c, it.game ? "Jump Back In" : "Open", l + TEXT_X, TOP + HEADER_BASELINE, title, a);
        Lettering.text(c, Lettering.fit(it.label, name, W - PAD * 2), l + PAD, TOP + H - 62, name, a);
        String when = it.lastOpened > 0 ? "Last opened " + Home.ago(System.currentTimeMillis() - it.lastOpened).toLowerCase(Locale.ROOT)
                : "Not opened yet";
        Lettering.text(c, when, l + PAD, TOP + H - 26, dim, a);
    }

    private void activity(Canvas c, HomeItem it, float l, float a) {
        ui.box(c, l, TOP, l + W, TOP + H, RADIUS, PANEL, a);
        ui.clock(c, l + ICON_X, TOP + ICON_Y, 24, Color.WHITE, a);
        Lettering.text(c, "Your Activity", l + TEXT_X, TOP + HEADER_BASELINE, title, a);
        String opens = it.opens == 0 ? "Not opened yet" : "Opened " + it.opens + (it.opens == 1 ? " time" : " times");
        line(c, l, TOP + 118, opens, it.lastOpened > 0 ? "Last on " + date(it.lastOpened) : "It counts here once you do", a);
        String[] d = details(it);
        if (d[0] != null) line(c, l, TOP + 224, "On your TV since", d[0], a);
        else Lettering.text(c, it.game ? "Press to play" : "Press to open", l + PAD, TOP + H - 26, dim, a);
    }

    private void info(Canvas c, HomeItem it, float l, float a) {
        ui.box(c, l, TOP, l + W, TOP + H, RADIUS, PANEL, a);
        ui.outline(c, l + ICON_X - 12, TOP + ICON_Y - 12, l + ICON_X + 12, TOP + ICON_Y + 12, 12, 2.2f, Color.WHITE, a);
        Lettering.text(c, "i", l + ICON_X, TOP + ICON_Y + 8, glyph, a);
        Lettering.text(c, "Information", l + TEXT_X, TOP + HEADER_BASELINE, title, a);
        String[] d = details(it);
        if (installed(it)) {
            line(c, l, TOP + 118, d[1] != null ? "Version " + d[1] : "Installed app", it.pkg, a);
            Lettering.text(c, "Press to see storage, permissions and more", l + PAD, TOP + H - 26, dim, a);
        } else if (it.kind == HomeItem.Kind.APP) {
            line(c, l, TOP + 118, it.game ? "Game" : "App", "Runs inside this launcher", a);
        } else {
            line(c, l, TOP + 118, it.badge != null ? it.badge : "Input", "Opens straight to the picture", a);
        }
    }

    /** A line of text over a dimmer one under it. */
    private void line(Canvas c, float l, float baseline, String main, String under, float a) {
        Lettering.text(c, Lettering.fit(main, body, W - PAD * 2), l + PAD, baseline, body, a);
        if (under != null) Lettering.text(c, Lettering.fit(under, dim, W - PAD * 2), l + PAD, baseline + 34, dim, a);
    }

    private static String date(long at) { return DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(at)); }

    /** An app the TV has installed, so its system info page exists (a web game has none). */
    boolean installed(HomeItem it) { return details(it)[0] != null; }

    /** {install date, version}, either null where the TV can't say. */
    private String[] details(HomeItem it) {
        String[] d = details.get(it.key);
        if (d != null) return d;
        d = new String[2];
        if (it.pkg != null) {
            try {
                PackageInfo p = context.getPackageManager().getPackageInfo(Catalog.realPackage(it.pkg), 0);
                d[0] = date(p.firstInstallTime);
                d[1] = p.versionName;
            } catch (PackageManager.NameNotFoundException ignored) {
                // a web game or an app just removed: no details
            }
        }
        details.put(it.key, d);
        return d;
    }
}
