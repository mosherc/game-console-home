package com.oso.gameconsolehome.themes.ps5;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * The selected tile's art filling the screen behind the home: the art pack's picture and logo where it has
 * them (assets/ps5/art/KEY/bg.jpg and logo.png), else the app's banner enlarged and blurred under the PS5's
 * shading, the banner itself sharp at the right and the name set as the logo. Crossfades as the selection
 * moves; pictures are decoded off the main thread.
 */
final class Hero {
    static final String ART = "ps5/art/";
    /** The crossfade between one tile's art and the next. */
    private static final long FADE_MS = 350;
    /** The blurred banner is dimmed at least this much, and further until its mean brightness is about this. */
    private static final float MIN_DIM = 0.43f, DIM_TARGET = 55;
    private static final Interpolator LINEAR = new LinearInterpolator();
    /** Where the logo sits: its box, bottom-left aligned, just over the description (or lower, without one). */
    static final float LOGO_X = 172, LOGO_W = 720, LOGO_H = 190, LOGO_GAP = 56, LOGO_ALONE = 740;
    /** The art pack's line about it under the logo, its last baseline fixed as the console sets it. */
    private static final float DESC_BASELINE = 762, DESC_LEADING = 42, DESC_W = 900;
    private static final int DESC_LINES = 2;
    /** The name standing in for a logo. */
    private static final float NAME_LEADING = 84;
    /** The fallback's sharp banner, right-aligned with the cards below. */
    private static final float CARD_RIGHT = 1747, CARD_W = 640, CARD_TOP = 430;

    /** One tile's art. */
    static final class Art {
        Bitmap bg, logo;
        /** No art pack picture: bg is the blurred banner. */
        boolean blurred;
        /** How much black goes over the blurred banner (0 to 1): more for a bright one, so text reads on it. */
        float dim;
        Bitmap banner;
        String name, desc;
        /** desc wrapped to its width, done on first draw. */
        List<String> descLines, nameLines;
    }

    private final AssetManager assets;
    private final Runnable redraw;
    private final Ps5Type type;
    private final Ps5Ui ui;
    private final Executor worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Art> cache = new LruCache<>(6);
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), shade = new Paint(Paint.DITHER_FLAG);
    private final Paint name, desc;
    private final RectF dst = new RectF();
    private final Rect src = new Rect();
    private final Tween fade = new Tween();
    private Art shown, previous;
    private String wanted;
    private final LinearGradient left, top, bottom;

    Hero(AssetManager assets, Ps5Type type, Ps5Ui ui, Executor worker, Runnable redraw) {
        this.assets = assets;
        this.worker = worker;
        this.type = type;
        this.ui = ui;
        this.redraw = redraw;
        name = Ps5Type.style(type.medium, 76, Color.WHITE);
        desc = Ps5Type.style(type.light, 30, Color.WHITE);
        // the PS5's shading over the art, so the row, the text and the buttons read on any picture
        left = new LinearGradient(0, 0, 1250, 0, Color.argb(150, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP);
        top = new LinearGradient(0, 0, 0, 330, Color.argb(120, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP);
        bottom = new LinearGradient(0, 640, 0, 1080, Color.TRANSPARENT, Color.argb(130, 0, 0, 0), Shader.TileMode.CLAMP);
    }

    /** Shows a Watch Next item as the full-screen hero backdrop. */
    void showWatchNext(WatchNext.Item item, Bitmap poster) {
        if (item == null) return;
        String key = "wn:" + item.key() + ":" + (poster != null ? "art" : "none");
        if (key.equals(wanted)) return;
        wanted = key;
        Art art = new Art();
        if (poster != null) {
            art.bg = poster;
            art.blurred = false;
        }
        art.name = item.title;
        String meta = item.appAndMeta();
        if (!item.description.isEmpty()) {
            art.desc = meta.isEmpty() ? item.description : (meta + "  |  " + item.description);
        } else {
            art.desc = meta.isEmpty() ? item.typeLabel() : meta;
        }
        swap(art);
    }

    /** Shows this item's art, crossfading from what was shown. */
    void show(Ps5Model.Item item) {
        String key = item.key;
        if (key.equals(wanted)) return;
        wanted = key;
        Art cached = cache.get(key);
        if (cached != null) {
            swap(cached);
            return;
        }
        Bitmap banner = item.banner != null ? item.banner : item.icon;
        // Explore's page has its own words over its picture, not the tile's name
        String label = item.kind == Ps5Model.Kind.EXPLORE ? null : item.label;
        worker.execute(() -> {
            Art art = load(key, banner, label);
            main.post(() -> {
                cache.put(key, art);
                if (key.equals(wanted)) swap(art);
            });
        });
    }

    private void swap(Art art) {
        if (art == shown) return;
        previous = shown;
        shown = art;
        fade.set(0);
        fade.to(1, FADE_MS, LINEAR);
        redraw.run();
    }

    boolean animating() { return fade.value != fade.to; }

    /** Draws the art and its shading; front draws what stands on it, apart so the home can move it. */
    void draw(Canvas c, long now) {
        fade.step(now);
        c.drawColor(Color.BLACK);
        if (previous != null && fade.value < 1) picture(c, previous, 1);
        if (shown != null) picture(c, shown, previous == null ? 1 : fade.value);
        shade.setShader(left);
        c.drawRect(0, 0, Ps5View.W, Ps5View.H, shade);
        shade.setShader(top);
        c.drawRect(0, 0, Ps5View.W, 330, shade);
        shade.setShader(bottom);
        c.drawRect(0, 640, Ps5View.W, Ps5View.H, shade);
        shade.setShader(null);
    }

    /** What stands on the art (the logo, its line, the banner) at an opacity. */
    void front(Canvas c, float content) {
        if (content <= 0) return;
        if (previous != null && fade.value < 1) front(c, previous, (1 - fade.value) * content);
        if (shown != null) front(c, shown, (previous == null ? 1 : fade.value) * content);
    }

    private void picture(Canvas c, Art a, float alpha) {
        if (a.bg == null) return;
        image.setAlpha(Math.round(255 * alpha));
        dst.set(0, 0, Ps5View.W, Ps5View.H);
        cover(a.bg, dst);
        c.drawBitmap(a.bg, src, dst, image);
        if (a.blurred) {
            // the blurred banner only hints at the app: dim it as the PS5 dims its art behind text
            shade.setColor(Color.argb(Math.round(255 * a.dim * alpha), 0, 0, 0));
            c.drawRect(dst, shade);
        }
        image.setAlpha(255);
    }

    /** What sits in front of the shading: the logo, and for a fallback the banner itself. */
    private void front(Canvas c, Art a, float alpha) {
        if (a.blurred && a.banner != null) {
            float h = CARD_W * a.banner.getHeight() / a.banner.getWidth();
            ui.box(c, CARD_RIGHT - CARD_W - 2, CARD_TOP - 2, CARD_RIGHT + 2, CARD_TOP + h + 2, 14, Color.argb(90, 0, 0, 0), alpha);
            image.setAlpha(Math.round(255 * alpha));
            dst.set(CARD_RIGHT - CARD_W, CARD_TOP, CARD_RIGHT, CARD_TOP + h);
            c.save();
            c.clipPath(rounded(dst, 12));
            c.drawBitmap(a.banner, null, dst, image);
            c.restore();
            image.setAlpha(255);
        }
        float logoBottom = LOGO_ALONE;
        if (a.desc != null) {
            if (a.descLines == null) a.descLines = Ps5Type.wrap(a.desc, desc, DESC_W, DESC_LINES);
            Ps5Type.lines(c, a.descLines, LOGO_X, DESC_BASELINE, DESC_LEADING, desc, alpha, true);
            logoBottom = DESC_BASELINE - (a.descLines.size() - 1) * DESC_LEADING - LOGO_GAP;
        }
        if (a.logo != null) {
            float s = Math.min(LOGO_W / a.logo.getWidth(), LOGO_H / a.logo.getHeight());
            float w = a.logo.getWidth() * s, h = a.logo.getHeight() * s;
            image.setAlpha(Math.round(255 * alpha));
            dst.set(LOGO_X, logoBottom - h, LOGO_X + w, logoBottom);
            c.drawBitmap(a.logo, null, dst, image);
            image.setAlpha(255);
        } else if (a.name != null) {
            if (a.nameLines == null) a.nameLines = Ps5Type.wrap(a.name, name, LOGO_W, 2);
            Ps5Type.lines(c, a.nameLines, LOGO_X, logoBottom - 14, NAME_LEADING, name, alpha, true);
        }
    }

    private final Path clip = new Path();

    private Path rounded(RectF r, float radius) {
        clip.reset();
        clip.addRoundRect(r, radius, radius, Path.Direction.CW);
        return clip;
    }

    /** Sets src to the part of b that covers dst's shape, centred (as CSS background-size: cover). */
    private void cover(Bitmap b, RectF d) {
        float bw = b.getWidth(), bh = b.getHeight(), want = d.width() / d.height();
        if (bw / bh > want) {
            int w = Math.round(bh * want);
            src.set(Math.round((bw - w) / 2), 0, Math.round((bw + w) / 2), (int) bh);
        } else {
            int h = Math.round(bw / want);
            src.set(0, Math.round((bh - h) / 2), (int) bw, Math.round((bh + h) / 2));
        }
    }

    // ---------------------------------------------------------------- loading, on the worker

    private Art load(String key, Bitmap banner, String label) {
        Art a = new Art();
        String dir = ART + safe(key) + "/";
        a.bg = decode(dir + "bg.jpg", Bitmap.Config.RGB_565);
        a.logo = decode(dir + "logo.png", Bitmap.Config.ARGB_8888);
        if (a.bg == null && banner != null) {
            a.bg = blur(banner);
            a.blurred = true;
            a.dim = Math.max(MIN_DIM, 1 - DIM_TARGET / Math.max(1, luminance(a.bg)));
            a.banner = banner;
        }
        if (a.logo == null) a.name = label;
        a.desc = text(dir + "desc.txt");
        return a;
    }

    /** A file name for a key: inputs' ids carry slashes and colons. */
    static String safe(String key) { return key.replaceAll("[^A-Za-z0-9._-]", "_"); }

    private String text(String path) {
        try (InputStream in = assets.open(path)) {
            byte[] b = new byte[in.available()];
            int n = in.read(b);
            String s = new String(b, 0, Math.max(0, n), StandardCharsets.UTF_8).trim();
            return s.isEmpty() ? null : s;
        } catch (IOException e) {
            return null;
        }
    }

    private Bitmap decode(String path, Bitmap.Config config) {
        try (InputStream in = assets.open(path)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = config;
            return BitmapFactory.decodeStream(in, null, o);
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * The banner as a soft wash of its colours: shrunk to a few pixels and grown back with filtering, twice,
     * which blurs like a wide gaussian at almost no cost. Drawn full screen, filtered again.
     */
    /** The picture's mean brightness, 0 to 255, sampled on a coarse grid. */
    private static float luminance(Bitmap b) {
        float sum = 0;
        int n = 0;
        for (int y = 0; y < b.getHeight(); y += 6) {
            for (int x = 0; x < b.getWidth(); x += 6, n++) {
                int p = b.getPixel(x, y);
                sum += 0.2126f * Color.red(p) + 0.7152f * Color.green(p) + 0.0722f * Color.blue(p);
            }
        }
        return n == 0 ? 0 : sum / n;
    }

    private static Bitmap blur(Bitmap b) {
        Bitmap tiny = Bitmap.createScaledBitmap(b, 24, 14, true);
        Bitmap mid = Bitmap.createScaledBitmap(tiny, 96, 54, true);
        Bitmap again = Bitmap.createScaledBitmap(mid, 32, 18, true);
        Bitmap soft = Bitmap.createScaledBitmap(again, 192, 108, true);
        tiny.recycle();
        mid.recycle();
        again.recycle();
        return soft;
    }
}
