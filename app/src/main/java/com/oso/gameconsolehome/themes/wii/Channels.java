package com.oso.gameconsolehome.themes.wii;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.SweepGradient;

import com.oso.gameconsolehome.core.ArtPack;
import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Lettering;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.Executor;

/**
 * What each channel shows, on its tile and in its banner: an app its Android TV banner, and an input the Disc Channel,
 * as what's plugged in there is what it plays.
 */
final class Channels {
    static final float W = 385, H = 211;
    /** The part of a banner above its buttons. */
    static final float TOP = 14, FLOOR = 805;
    private static final int LIVE_TOP = 0xff1f8fe0, LIVE_BOTTOM = 0xff0b2f86;

    private final Ui ui;
    private final ArtPack art;
    private final Path tile = Ui.bowed(0, 0, W, H, 30, 3);
    private final Shader empty = Ui.down(0xffdfdfdf, 0xffc8c8c8, 0xffdfdfdf), paper = Ui.down(0xffffffff, 0xfff1f1f2, 0xffdcdcde),
            live = Ui.down(LIVE_TOP, LIVE_BOTTOM), manual = Ui.down(0xffb9b9b9, 0xfff0f0f0, 0xffffffff),
            sheen = new SweepGradient(0, 0, new int[] {0xffe9e9e9, 0xffb4b4b4, 0xfff4f4f4, 0xffbdbdbd, 0xffe9e9e9, 0xffb4b4b4, 0xfff4f4f4, 0xffbdbdbd, 0xffe9e9e9}, null);
    private final Shader fade = new LinearGradient(0, 0, 0, H, 0x00ffffff, 0x55ffffff, Shader.TileMode.CLAMP);
    private final Paint wii, small, title;
    private final Map<Bitmap, Integer> tints = new WeakHashMap<>();

    Channels(Ui ui, AssetManager assets, Executor worker, Runnable redraw) {
        this.ui = ui;
        art = new ArtPack(assets, worker, redraw);
        wii = Ui.centred(ui.bold, 62);
        small = Ui.centred(ui.medium, 34);
        title = Ui.centred(ui.medium, 44);
    }

    /** Decodes a banner's art before it's opened. */
    void load(HomeItem it) {
        art.backdrop(it.key);
        art.logo(it.key);
    }

    // ---------------------------------------------------------------- tiles

    void empty(Canvas c, float x, float y, float alpha) {
        c.save();
        c.translate(x, y);
        ui.shade(c, tile, empty, 0, H, alpha);
        ui.stripes(c, tile, 0.16f * alpha);
        Ui.text(c, "Wii", W / 2, H / 2 + 22, wii, 0xffb9b9b9, 0.55f * alpha);
        edge(c, alpha);
        c.restore();
    }

    void tile(Canvas c, HomeItem it, float x, float y, float alpha) {
        if (alpha <= 0) return;
        c.save();
        c.translate(x, y);
        if (it.banner != null) ui.picture(c, it.banner, tile, 0, 0, W, H, alpha);
        else if (it.kind == HomeItem.Kind.LIVE_TV) {
            ui.shade(c, tile, live, 0, H, alpha);
            ui.shade(c, tile, fade, alpha);
            Ui.text(c, it.label, W / 2, 56, title, Ui.WHITE, alpha);
            ui.glyph(c, Glyph.SCREEN, W / 2, 128, 104, Ui.WHITE, 0.92f * alpha);
        } else {
            ui.shade(c, tile, paper, 0, H, alpha);
            ui.stripes(c, tile, 0.5f * alpha);
            if (it.icon != null) ui.picture(c, it.icon, W / 2 - 62, 26, W / 2 + 62, 150, 14, alpha);
            else disc(c, W / 2, 88, 70, 0, alpha);
            Ui.text(c, Lettering.fit(it.label, small, W - 50), W / 2, 190, small, 0xff777777, alpha);
        }
        edge(c, alpha);
        c.restore();
    }

    private void edge(Canvas c, float alpha) { ui.outline(c, tile, 5, 0xffb2b2b2, alpha); }

    /** The cyan round the channel the hand is on. */
    void glow(Canvas c, float x, float y, float alpha) {
        if (alpha <= 0) return;
        c.save();
        c.translate(x, y);
        ui.outline(c, tile, 22, Ui.CYAN, 0.18f * alpha);
        ui.outline(c, tile, 15, Ui.CYAN, 0.35f * alpha);
        ui.outline(c, tile, 9, Ui.CYAN, alpha);
        c.restore();
    }

    private void disc(Canvas c, float x, float y, float radius, float turned, float alpha) {
        c.save();
        c.translate(x, y);
        c.rotate(turned);
        Path ring = discPath(radius);
        ui.shade(c, ring, sheen, alpha);
        ui.outline(c, ring, 2, 0xffa9a9a9, alpha);
        c.restore();
        ui.frame(c, x - radius * 0.3f, y - radius * 0.3f, x + radius * 0.3f, y + radius * 0.3f, radius * 0.3f, radius * 0.05f, 0xffffffff, 0.8f * alpha);
    }

    private final Path discPath = new Path();

    private Path discPath(float radius) {
        discPath.rewind();
        discPath.setFillType(Path.FillType.EVEN_ODD);
        discPath.addCircle(0, 0, radius, Path.Direction.CW);
        discPath.addCircle(0, 0, radius * 0.12f, Path.Direction.CW);
        return discPath;
    }

    // ---------------------------------------------------------------- banners

    /** The picture above a banner's buttons, t seconds since it came up. */
    void banner(Canvas c, HomeItem it, float t, float alpha) {
        float x = Ui.W / 2, in = Ui.smooth(Ui.clamp(t / 0.6f));
        Bitmap backdrop = art.backdrop(it.key);
        if (backdrop != null) {
            c.save();
            c.clipRect(0, 0, Ui.W, FLOOR);
            float grown = 1.08f - 0.08f * Ui.smooth(Ui.clamp(t / 4));
            c.scale(grown, grown, x, FLOOR / 2);
            ui.picture(c, backdrop, 0, 0, Ui.W, FLOOR, 0, alpha);
            c.restore();
            Bitmap logo = art.logo(it.key);
            if (logo == null) ui.reflected(c, it.label, x, 460, 120, Ui.WHITE, in * alpha);
            else ui.fitted(c, logo, x, FLOOR / 2, 900 * (0.92f + 0.08f * in), 380 * (0.92f + 0.08f * in), in * alpha);
            return;
        }
        if (it.kind == HomeItem.Kind.LIVE_TV) {
            ui.shade(c, 0, TOP, Ui.W, FLOOR, 0, live, alpha);
            ui.stripes(c, 0, TOP, Ui.W, FLOOR, false, 0.06f * alpha);
            ui.glyph(c, Glyph.SCREEN, x, 330 + 30 * (1 - in), 330, Ui.WHITE, in * alpha);
            ui.reflected(c, it.label, x, 640, 84, Ui.WHITE, in * alpha);
            return;
        }
        Bitmap picture = it.banner;
        if (picture == null) {
            ui.shade(c, 0, TOP, Ui.W, FLOOR, 0, manual, alpha);
            ui.stripes(c, 0, TOP, Ui.W, FLOOR, false, 0.4f * alpha);
            if (it.icon != null) ui.picture(c, it.icon, x - 150, 190, x + 150, 490, 34, in * alpha);
            else disc(c, x, 340, 215, t * 60 % 360, in * alpha);
            ui.reflected(c, name(it), x, 680, 84, 0xff6c6c6c, in * alpha);
            return;
        }
        int tint = tint(picture);
        ui.box(c, 0, TOP, Ui.W, FLOOR, 0, Ui.mix(tint, Ui.WHITE, 0.35f), alpha);
        ui.stripes(c, 0, TOP, Ui.W, FLOOR, false, 0.14f * alpha);
        float w = 360 * (0.92f + 0.08f * in), h = w * 9 / 16, y = 320;
        ui.shadow(c, x - w - 10, y - h - 10, x + w + 10, y + h + 10, 14, in * alpha);
        ui.box(c, x - w - 10, y - h - 10, x + w + 10, y + h + 10, 14, Ui.WHITE, in * alpha);
        ui.picture(c, picture, x - w, y - h, x + w, y + h, 6, in * alpha);
        boolean pale = Color.luminance(tint) > 0.5f;
        ui.reflected(c, it.label, x, 672, 84, pale ? Ui.INK : Ui.WHITE, in * alpha);
    }

    private static String name(HomeItem it) {
        return it.badge == null || it.kind == HomeItem.Kind.APP || it.label.equals(it.badge) ? it.label : it.label + " (" + it.badge + ")";
    }

    /** A picture's own colour, for what's behind it. */
    private int tint(Bitmap b) { return tints.computeIfAbsent(b, k -> Bitmap.createScaledBitmap(k, 1, 1, true).getPixel(0, 0) | 0xff000000); }
}
