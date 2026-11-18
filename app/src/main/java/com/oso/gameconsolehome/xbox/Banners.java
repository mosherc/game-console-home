package com.oso.gameconsolehome.xbox;

import android.graphics.Bitmap;
import android.graphics.Color;

/** App banners on Xbox tiles and panes: they rarely fit, so the space round them takes their edge colour. */
public final class Banners {
    private Banners() { }

    /** The mean colour round a banner's edge, which its letterbox is filled with. */
    public static int edgeColour(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        long r = 0, g = 0, bl = 0, n = 0;
        for (int x = 0; x < w; x += 4) {
            for (int y : new int[] {0, 1, h - 2, h - 1}) {
                int c = b.getPixel(x, y);
                r += Color.red(c);
                g += Color.green(c);
                bl += Color.blue(c);
                n++;
            }
        }
        for (int y = 0; y < h; y += 4) {
            for (int x : new int[] {0, 1, w - 2, w - 1}) {
                int c = b.getPixel(x, y);
                r += Color.red(c);
                g += Color.green(c);
                bl += Color.blue(c);
                n++;
            }
        }
        return n == 0 ? Color.DKGRAY : Color.rgb((int) (r / n), (int) (g / n), (int) (bl / n));
    }

    /** The scale halfway between showing all of a banner in a w x h box and filling the box with it. */
    public static float halfFill(Bitmap b, float w, float h) {
        float fit = Math.min(w / b.getWidth(), h / b.getHeight()), cover = Math.max(w / b.getWidth(), h / b.getHeight());
        return (fit + cover) / 2;
    }
}
