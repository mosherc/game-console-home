package com.oso.gameconsolehome.core;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * The PlayStation homes' art for well-known apps, by package (or input id): a square tile, a backdrop and a logo.
 * Decoded off the main thread the first time each is asked for, then the theme redraws.
 */
public final class ArtPack {
    private static final String DIR = "ps5/art/";

    private final AssetManager assets;
    private final Executor worker;
    private final Runnable redraw;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Bitmap> tiles = new HashMap<>(), backdrops = new HashMap<>(), logos = new HashMap<>();

    public ArtPack(AssetManager assets, Executor worker, Runnable redraw) {
        this.assets = assets;
        this.worker = worker;
        this.redraw = redraw;
    }

    /** The folder of an item's art, ending in a slash; inputs' ids carry slashes and colons, so they're made safe. */
    public static String dir(String key) { return DIR + key.replaceAll("[^A-Za-z0-9._-]", "_") + "/"; }

    /** The square tile; null until it's decoded, and for good when the pack has none. */
    public Bitmap tile(String key) { return fetch(tiles, key, "tile.png", 1); }

    /** The backdrop at half size, for cards that show an item's picture; null as for tile. */
    public Bitmap backdrop(String key) { return fetch(backdrops, key, "bg.jpg", 2); }

    /** The logo that stands over the backdrop; null as for tile. */
    public Bitmap logo(String key) { return fetch(logos, key, "logo.png", 1); }

    private Bitmap fetch(Map<String, Bitmap> into, String key, String file, int sample) {
        if (into.containsKey(key)) return into.get(key);
        into.put(key, null);
        String path = dir(key) + file;
        worker.execute(() -> {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap b = null;
            try (InputStream in = assets.open(path)) {
                b = BitmapFactory.decodeStream(in, null, o);
            } catch (IOException ignored) {
                // not in the pack: whatever stands in for it shows
            }
            if (b == null) return;
            Bitmap done = b;
            main.post(() -> {
                into.put(key, done);
                redraw.run();
            });
        });
        return null;
    }
}
