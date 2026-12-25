package com.oso.gameconsolehome.core;

import android.content.res.AssetManager;
import android.graphics.Typeface;

/** The PlayStation 4 and 5's typeface, SST: Sony's own, in the weights their interfaces use. */
public final class SstType {
    public final Typeface light, roman, medium;

    public SstType(AssetManager assets) {
        light = Typeface.createFromAsset(assets, "ps5/fonts/sst_light.ttf");
        roman = Typeface.createFromAsset(assets, "ps5/fonts/sst_roman.ttf");
        medium = Typeface.createFromAsset(assets, "ps5/fonts/sst_medium.ttf");
    }
}
