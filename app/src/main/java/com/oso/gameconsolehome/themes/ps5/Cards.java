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

import java.text.DateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * The three cards under the selected tile's buttons, as the console's game hub has them: their tops peek over
 * the foot of the screen and Down from the buttons lifts them into view. Here they're made of what the TV
 * knows: the app's picture to jump back in, how it's been used, and its details.
 */
final class Cards {
    static final int COUNT = 3, RESUME = 0, ACTIVITY = 1, INFO = 2;
    /** Where they sit on the home, peeking; the home lifts its page by LIFT to show them whole. */
    static final float TOP = 983, LIFT = 330;
    private static final float W = 503, PITCH = 536, H = 340, RADIUS = 16;
    private static final float HEADER_BASELINE = 44, ICON_X = 36, ICON_Y = 36, TEXT_X = 62, PAD = 22;
    private static final int PANEL = Color.argb(150, 40, 42, 50);

    private final Context context;
    private final Ps5Ui ui;
    private final Tiles tiles;
    private final Paint title, name, body, dim, glyph;
    private final Paint foot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    /** Each app's install date and version, read once (until the apps change). */
    private final Map<String, String[]> details = new HashMap<>();

    Cards(Context context, Ps5Type type, Ps5Ui ui, Tiles tiles) {
        this.context = context;
        this.ui = ui;
        this.tiles = tiles;
        title = Ps5Type.style(type.medium, 25, Color.WHITE);
        name = Ps5Type.style(type.medium, 30, Color.WHITE);
        body = Ps5Type.style(type.light, 25, Color.WHITE);
        dim = Ps5Type.style(type.light, 22, Ps5Ui.DIM);
        glyph = Ps5Type.style(type.medium, 22, Color.WHITE);
        glyph.setTextAlign(Paint.Align.CENTER);
        // the cards never move on the page, so the shading under the picture's text is built once
        foot.setShader(new LinearGradient(0, TOP + H - 190, 0, TOP + H, Color.TRANSPARENT, Color.argb(215, 0, 0, 0),
                Shader.TileMode.CLAMP));
    }

    /** The apps changed: versions may have too. */
    void forget() { details.clear(); }

    static float left(int i) { return Hero.LOGO_X + i * PITCH; }

    /** The cards for an item, the focused one (or -1) ringed. */
    void draw(Canvas c, Ps5Model.Item it, int focus, float a) {
        if (a <= 0) return;
        resume(c, it, left(RESUME), a);
        activity(c, it, left(ACTIVITY), a);
        info(c, it, left(INFO), a);
        if (focus >= 0) ui.ring(c, left(focus), TOP, left(focus) + W, TOP + H, RADIUS, a);
    }

    private void resume(Canvas c, Ps5Model.Item it, float l, float a) {
        r.set(l, TOP, l + W, TOP + H);
        Bitmap pic = tiles.backdrop(it);
        if (pic == null) pic = it.banner;
        if (pic != null) tiles.picture(c, pic, r, RADIUS, a, 0.72f);
        else ui.box(c, l, TOP, l + W, TOP + H, RADIUS, PANEL, a);
        foot.setAlpha(Math.round(255 * a));
        c.drawRoundRect(r, RADIUS, RADIUS, foot);
        ui.play(c, l + ICON_X, TOP + ICON_Y, 24, Color.WHITE, a);
        Ps5Type.text(c, it.game ? "Jump Back In" : "Open", l + TEXT_X, TOP + HEADER_BASELINE, title, a);
        Ps5Type.text(c, Ps5Type.fit(it.label, name, W - PAD * 2), l + PAD, TOP + H - 62, name, a);
        String when = it.lastOpened > 0 ? "Last opened " + Home.ago(System.currentTimeMillis() - it.lastOpened).toLowerCase()
                : "Not opened yet";
        Ps5Type.text(c, when, l + PAD, TOP + H - 26, dim, a);
    }

    private void activity(Canvas c, Ps5Model.Item it, float l, float a) {
        ui.box(c, l, TOP, l + W, TOP + H, RADIUS, PANEL, a);
        ui.clock(c, l + ICON_X, TOP + ICON_Y, 24, Color.WHITE, a);
        Ps5Type.text(c, "Your Activity", l + TEXT_X, TOP + HEADER_BASELINE, title, a);
        String opens = it.opens == 0 ? "Not opened yet" : "Opened " + it.opens + (it.opens == 1 ? " time" : " times");
        line(c, l, TOP + 118, opens, it.lastOpened > 0 ? "Last on " + date(it.lastOpened) : "It counts here once you do", a);
        String[] d = details(it);
        if (d[0] != null) line(c, l, TOP + 224, "On your TV since", d[0], a);
        else Ps5Type.text(c, it.game ? "Press to play" : "Press to open", l + PAD, TOP + H - 26, dim, a);
    }

    private void info(Canvas c, Ps5Model.Item it, float l, float a) {
        ui.box(c, l, TOP, l + W, TOP + H, RADIUS, PANEL, a);
        ui.outline(c, l + ICON_X - 12, TOP + ICON_Y - 12, l + ICON_X + 12, TOP + ICON_Y + 12, 12, 2.2f, Color.WHITE, a);
        Ps5Type.text(c, "i", l + ICON_X, TOP + ICON_Y + 8, glyph, a);
        Ps5Type.text(c, "Information", l + TEXT_X, TOP + HEADER_BASELINE, title, a);
        String[] d = details(it);
        if (installed(it)) {
            line(c, l, TOP + 118, d[1] != null ? "Version " + d[1] : "Installed app", it.pkg, a);
            Ps5Type.text(c, "Press to see storage, permissions and more", l + PAD, TOP + H - 26, dim, a);
        } else if (it.kind == Ps5Model.Kind.APP) {
            line(c, l, TOP + 118, it.game ? "Game" : "App", "Runs inside this launcher", a);
        } else {
            line(c, l, TOP + 118, it.badge != null ? it.badge : "Input", "Opens straight to the picture", a);
        }
    }

    /** A line of text over a dimmer one under it. */
    private void line(Canvas c, float l, float baseline, String main, String under, float a) {
        Ps5Type.text(c, Ps5Type.fit(main, body, W - PAD * 2), l + PAD, baseline, body, a);
        if (under != null) Ps5Type.text(c, Ps5Type.fit(under, dim, W - PAD * 2), l + PAD, baseline + 34, dim, a);
    }

    private static String date(long at) { return DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(at)); }

    /** An app the TV has installed, so its system info page exists (a web game has none). */
    boolean installed(Ps5Model.Item it) { return details(it)[0] != null; }

    /** {install date, version}, either null where the TV can't say. */
    private String[] details(Ps5Model.Item it) {
        String[] d = details.get(it.key);
        if (d != null) return d;
        d = new String[2];
        if (it.pkg != null) {
            try {
                PackageInfo p = context.getPackageManager().getPackageInfo(it.pkg, 0);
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
