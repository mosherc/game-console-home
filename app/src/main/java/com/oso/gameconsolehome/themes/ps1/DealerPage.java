package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.Maker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A dealer's main screen: the maker's picture (its largest app's banner, darkened and tinted as GT1's dealer
 * photos are), its name, and the round buttons: NEW CAR (its Line Up), USED CAR (its apps by when they were
 * last opened), SPECIAL MODEL (its games, when it has any) and TUNE UP (hide, uninstall, app info).
 */
final class DealerPage extends GtPage {
    private static final float[] SLOTS4 = {220, 458, 695, 933}, SLOTS3 = {339, 577, 815};

    private final Maker maker;
    private final List<App> games = new ArrayList<>();
    private final Bitmap hero;
    private final Paint photo = new Paint(Paint.FILTER_BITMAP_FLAG), fade = new Paint(), fadeDown = new Paint();
    private final RectF r = new RectF();
    private final String[][] buttons;

    DealerPage(Nav nav, Maker maker, int music) {
        super(nav, maker.name.toUpperCase(Locale.US), "MAIN", music);
        this.maker = maker;
        for (App a : maker.apps) if (a.game) games.add(a);
        hero = pictureOf(maker.apps);
        // GT1's dealer photos: dark, cool and a little purple
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(0.35f);
        ColorMatrix tint = new ColorMatrix(new float[] {
                0.5f, 0, 0, 0, 0,
                0, 0.36f, 0, 0, 0,
                0, 0, 0.6f, 0, 0,
                0, 0, 0, 1, 0});
        m.postConcat(tint);
        photo.setColorFilter(new ColorMatrixColorFilter(m));
        fade.setShader(new LinearGradient(520, 0, 700, 0, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        fadeDown.setShader(new LinearGradient(0, 300, 0, 430, Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP));
        List<String[]> b = new ArrayList<>();
        b.add(new String[] {"NEW", "CAR"});
        b.add(new String[] {"USED", "CAR"});
        if (!games.isEmpty()) b.add(new String[] {"SPECIAL", "MODEL"});
        b.add(new String[] {"TUNE", "UP"});
        buttons = b.toArray(new String[0][]);
        float[] slots = buttons.length == 4 ? SLOTS4 : SLOTS3;
        for (int i = 0; i < buttons.length; i++) {
            String which = buttons[i][0];
            target(slots[i] + 125, 377 + 112, () -> open(which));
        }
    }

    /** The picture standing for a maker: its widest banner (or its biggest icon). */
    static Bitmap pictureOf(List<App> apps) {
        Bitmap best = null;
        for (App a : apps) {
            Bitmap b = a.banner != null ? a.banner : a.icon;
            if (b != null && (best == null || b.getWidth() * b.getHeight() > best.getWidth() * best.getHeight())) best = b;
        }
        return best;
    }

    private void open(String which) {
        String name = maker.name.toUpperCase(Locale.US);
        switch (which) {
            case "NEW": nav.go(new LineUpPage(nav, name, "NEW CAR", maker.apps, music(), false)); break;
            case "USED": nav.go(ListPage.used(nav, name, maker.apps, music())); break;
            case "SPECIAL": nav.go(new LineUpPage(nav, name, "SPECIAL MODEL", games, music(), true)); break;
            default: nav.go(ListPage.tuneUp(nav, name, maker.apps, music())); break;
        }
    }

    @Override
    protected void content(Canvas c, long now) {
        if (hero != null) {
            float s = Math.max(683f / hero.getWidth(), 430f / hero.getHeight());
            float w = hero.getWidth() * s, h = hero.getHeight() * s;
            c.save();
            c.clipRect(520, 0, 1203, 430);
            r.set(1203 - w, 0, 1203, h);
            c.drawBitmap(hero, null, r, photo);
            c.drawRect(520, 0, 700, 430, fade);
            c.drawRect(520, 300, 1203, 430, fadeDown);
            c.restore();
        }
        gt.text(c, gt.fit(maker.name.toUpperCase(Locale.US), gt.dealer, 640), 232, 336, gt.dealer, Paint.Align.LEFT);
        float[] slots = buttons.length == 4 ? SLOTS4 : SLOTS3;
        for (int i = 0; i < buttons.length; i++) gt.roundButton(c, slots[i], 377, buttons[i][0], buttons[i][1]);
    }
}
