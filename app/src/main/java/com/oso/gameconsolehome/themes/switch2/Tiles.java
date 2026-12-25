package com.oso.gameconsolehome.themes.switch2;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import com.oso.gameconsolehome.core.ArtPack;
import com.oso.gameconsolehome.core.HomeItem;

import java.util.concurrent.Executor;

/** Draws an item as a square tile: the art pack's picture where it has one, a game's icon as its cover, else its icon on the console's blank tile. */
final class Tiles {
    /** Games' icons are often drawn with a thin white frame, so they're pushed out past the tile's edge. */
    private static final float COVER_BLEED = 1.05f, ICON_INSET = 0.17f;

    private final Ui ui;
    private final ArtPack art;
    private final Paint label;

    Tiles(Ui ui, AssetManager assets, Executor worker, Runnable redraw) {
        this.ui = ui;
        art = new ArtPack(assets, worker, redraw);
        label = ui.centred(30);
    }

    void load(HomeItem it) { art.tile(it.key); }

    void blank(Canvas c, float l, float t, float s, float radius, float alpha) {
        ui.box(c, l, t, l + s, t + s, radius, ui.palette.tile, alpha);
        ui.frame(c, l, t, l + s, t + s, radius, 2, ui.palette.tileEdge, alpha);
    }

    void draw(Canvas c, HomeItem it, float l, float t, float s, float radius, float alpha) {
        if (alpha <= 0) return;
        Bitmap picture = art.tile(it.key);
        if (picture != null) {
            ui.picture(c, picture, l, t, l + s, t + s, radius, alpha);
            return;
        }
        if (it.game && it.icon != null) {
            ui.picture(c, it.icon, l, t, l + s, t + s, radius, COVER_BLEED, alpha);
            return;
        }
        blank(c, l, t, s, radius, alpha);
        float x = l + s / 2, y = t + s / 2;
        if (it.kind == HomeItem.Kind.APP) {
            float in = s * ICON_INSET;
            ui.picture(c, it.icon, l + in, t + in, l + s - in, t + s - in, s * 0.06f, alpha);
            return;
        }
        boolean named = it.badge != null;
        ui.glyph(c, Glyph.INPUT, x, y - (named ? s * 0.06f : 0), s * 0.4f, ui.palette.grey, alpha);
        if (named) {
            label.setTextSize(s * 0.1f);
            Ui.text(c, it.badge, x, t + s * 0.82f, label, ui.palette.soft, alpha);
        }
    }
}
