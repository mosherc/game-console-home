package com.oso.gameconsolehome.themes.ps5;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.LruCache;

import com.oso.gameconsolehome.core.ArtPack;
import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.WatchNext;

import java.util.concurrent.Executor;

/**
 * Draws an item as the PS5's rounded square tile, wherever it shows (the home's row, the libraries): the art
 * pack's square picture where it has one, else the item's icon on a dark plate, or the console's own glyph for
 * Explore, the libraries and the TV.
 */
final class Tiles {
    /** The corner radius, as a share of the tile's side. */
    static final float RADIUS = 0.115f;
    /** Dark tile under an icon. */
    private static final int PLATE = Color.argb(215, 28, 28, 31);
    /**
     * How far a game's icon is enlarged to fill its tile: many are drawn with a thin white frame, which the
     * rounded corners would cut into, so it's pushed out past the edge.
     */
    private static final float COVER_ZOOM = 1.05f;
    /** The side the glyphs are drawn for at scale 1. */
    private static final float GLYPH_BASE = 106;

    private final Ps5Ui ui;
    private final ArtPack art;
    private final WatchNext watchNext;
    /** Bounded, as each holds its bitmap and Watch Next's posters keep changing. */
    private final LruCache<Bitmap, BitmapShader> shaders = new LruCache<>(96);
    private final Paint plate = new Paint(Paint.ANTI_ALIAS_FLAG),
            picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();
    private final RectF r = new RectF(), circle = new RectF();

    Tiles(Ps5Ui ui, AssetManager assets, Executor worker, Runnable redraw, WatchNext watchNext) {
        this.ui = ui;
        art = new ArtPack(assets, worker, redraw);
        this.watchNext = watchNext;
        plate.setColor(PLATE);
    }

    void draw(Canvas c, HomeItem it, float left, float top, float s, float alpha) {
        float radius = s * RADIUS;
        r.set(left, top, left + s, top + s);
        Bitmap b = art.tile(it.key);
        if (b != null) {
            picture(c, b, r, radius, alpha);
            return;
        }
        // a game's icon is its cover art, filling the tile as the console's covers do
        if (it.game && it.icon != null) {
            picture(c, it.icon, r, radius, alpha, 0.5f, COVER_ZOOM);
            return;
        }
        plate.setAlpha(Math.round(Color.alpha(PLATE) * alpha));
        c.drawRoundRect(r, radius, radius, plate);
        float cx = left + s / 2, cy = top + s / 2, k = s / GLYPH_BASE;
        switch (it.kind) {
            case HUB: ui.compass(c, cx, cy, 52 * k, Color.WHITE, alpha); break;
            case WATCH_NEXT: {
                Bitmap poster = null;
                if (watchNext != null && !watchNext.isEmpty()) {
                    poster = watchNext.art(watchNext.all().get(0));
                }
                if (poster != null) {
                    picture(c, poster, r, radius, alpha);
                    ui.box(c, left, top, left + s, top + s, radius, Color.argb(110, 8, 10, 18), alpha);
                }
                ui.play(c, cx + 2 * k, cy, 44 * k, Color.WHITE, alpha);
                break;
            }
            case LIBRARY: ui.library(c, cx, cy, k, Color.WHITE, alpha); break;
            case INPUT:
            case LIVE_TV: ui.tv(c, cx, cy, 54 * k, Color.WHITE, alpha); break;
            default:
                if (it.icon != null) {
                    float inset = s * 0.12f;
                    r.inset(inset, inset);
                    picture(c, it.icon, r, radius * 0.6f, alpha);
                }
        }
    }

    /** A bitmap filling a rounded rectangle, through a shader so the corners are cut cleanly. */
    void picture(Canvas c, Bitmap b, RectF dst, float radius, float alpha) { picture(c, b, dst, radius, alpha, 0.5f); }

    /** The same, cropped where it overflows to keep focusX (0 for its left edge, 1 its right) in view. */
    void picture(Canvas c, Bitmap b, RectF dst, float radius, float alpha, float focusX) {
        picture(c, b, dst, radius, alpha, focusX, 1);
    }

    /** The same, enlarged by zoom about its centre, its edges cut away. */
    void picture(Canvas c, Bitmap b, RectF dst, float radius, float alpha, float focusX, float zoom) {
        BitmapShader sh = shaders.get(b);
        if (sh == null) {
            sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            shaders.put(b, sh);
        }
        float s = Math.max(dst.width() / b.getWidth(), dst.height() / b.getHeight()) * zoom;
        matrix.setScale(s, s);
        float spare = b.getWidth() * s - dst.width();
        matrix.postTranslate(dst.left - spare * focusX, dst.centerY() - b.getHeight() * s / 2);
        sh.setLocalMatrix(matrix);
        picture.setShader(sh);
        picture.setAlpha(Math.round(255 * alpha));
        c.drawRoundRect(dst, radius, radius, picture);
        picture.setShader(null);
    }

    /** A picture cut to a circle: gamer pictures. */
    void circle(Canvas c, Bitmap b, float cx, float cy, float radius, float alpha) {
        circle.set(cx - radius, cy - radius, cx + radius, cy + radius);
        picture(c, b, circle, radius, alpha);
    }

    /** Starts decoding an item's tile before it's drawn. */
    void load(String key) { art.tile(key); }

    /** The art pack's backdrop, for the cards that show an item's picture (the Control Center's, Explore's). */
    Bitmap backdrop(String key) { return art.backdrop(key); }
}
