package com.oso.gameconsolehome.themes.ps4;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;

import com.oso.gameconsolehome.core.ArtPack;
import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Lettering;

import java.util.concurrent.Executor;

/**
 * Draws an item as the PS4's square tile: the art pack's picture where it has one, a game's icon as its cover, else
 * white on the deep blue the console gives its own applications.
 */
final class Tiles {
    /** Games' icons are often drawn with a thin white frame, so they're pushed out past the tile's edge. */
    private static final float COVER_BLEED = 0.025f;
    private static final float ICON_INSET = 0.15f, LABEL_SIZE = 0.095f;
    private static final int GLOSS_EDGE = Color.argb(170, 190, 212, 250);

    private final Ps4Ui ui;
    private final ArtPack art;
    private final Paint label, system = new Paint(Paint.DITHER_FLAG), gloss = new Paint(Paint.DITHER_FLAG), sheen = new Paint(Paint.DITHER_FLAG);

    Tiles(Ps4Ui ui, AssetManager assets, Executor worker, Runnable redraw) {
        this.ui = ui;
        art = new ArtPack(assets, worker, redraw);
        label = Lettering.style(ui.type.medium, 20, Ps4Ui.TEXT);
        label.setTextAlign(Paint.Align.CENTER);
        // in a unit square, scaled to the tile
        system.setShader(new LinearGradient(0, 0, 0, 1, new int[] {Color.rgb(0, 28, 150), Color.rgb(0, 28, 150), Color.rgb(0, 13, 99)},
                new float[] {0, 0.45f, 0.88f}, Shader.TileMode.CLAMP));
        gloss.setShader(new LinearGradient(0, 0, 0.7f, 1, new int[] {Color.rgb(92, 142, 230), Color.rgb(28, 90, 208), Color.rgb(0, 63, 195)},
                new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP));
        sheen.setShader(new LinearGradient(0.75f, 0.215f, 0.78f, 0.235f, Color.argb(34, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP));
    }

    /** Starts decoding an item's tile before it's drawn. */
    void load(HomeItem it) { art.tile(it.key); }

    /** Nothing in it yet: the console shows a turning arrow while a tile loads. */
    void empty(Canvas c, float l, float t, float s, float alpha) {
        fill(c, system, l, t, s, alpha * 0.55f);
        ui.glyph(c, Glyph.SYNC, l + s / 2, t + s / 2, s * 0.17f, Ps4Ui.SOFT, alpha * 0.55f);
    }

    void draw(Canvas c, HomeItem it, float l, float t, float s, float alpha) {
        if (alpha <= 0) return;
        float x = l + s / 2, y = t + s / 2;
        if (it.kind == HomeItem.Kind.HUB) {
            fill(c, gloss, l, t, s, alpha);
            fill(c, sheen, l, t, s, alpha);
            ui.outline(c, l, t, l + s, t + s, Math.max(2, s * 0.01f), GLOSS_EDGE, alpha);
            ui.glyph(c, Glyph.SHAPES, x, y, s * 0.6f, Ps4Ui.TEXT, alpha);
            return;
        }
        Bitmap picture = art.tile(it.key);
        if (picture != null) {
            ui.picture(c, picture, l, t, l + s, t + s, alpha);
            return;
        }
        if (it.game && it.icon != null) {
            c.save();
            c.clipRect(l, t, l + s, t + s);
            float bleed = s * COVER_BLEED;
            ui.picture(c, it.icon, l - bleed, t - bleed, l + s + bleed, t + s + bleed, alpha);
            c.restore();
            return;
        }
        fill(c, system, l, t, s, alpha);
        switch (it.kind) {
            case LIBRARY: ui.glyph(c, Glyph.SHELF, x, y, s * 0.53f, Ps4Ui.TEXT, alpha); break;
            case LIVE_TV: ui.glyph(c, Glyph.TV, x, y, s * 0.5f, Ps4Ui.TEXT, alpha); break;
            case INPUT:
                ui.glyph(c, Glyph.INPUT, x, y - s * 0.06f, s * 0.44f, Ps4Ui.TEXT, alpha);
                if (it.badge != null) {
                    label.setTextSize(s * LABEL_SIZE);
                    Lettering.text(c, it.badge, x, t + s * 0.82f, label, alpha);
                }
                break;
            default: {
                float in = s * ICON_INSET;
                ui.picture(c, it.icon, l + in, t + in, l + s - in, t + s - in, alpha);
            }
        }
    }

    private static void fill(Canvas c, Paint unit, float l, float t, float s, float alpha) {
        unit.setAlpha(Ps4Ui.alpha(alpha));
        c.save();
        c.translate(l, t);
        c.scale(s, s);
        c.drawRect(0, 0, 1, 1, unit);
        c.restore();
    }
}
