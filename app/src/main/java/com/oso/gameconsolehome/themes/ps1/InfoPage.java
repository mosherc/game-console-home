package com.oso.gameconsolehome.themes.ps1;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.provider.Settings;

import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * A car's Information screen, for an app: its picture large, its name in the model's place, GT1's three
 * figures (type, power, weight) as its kind, version and size, the red price line as when it was updated, and
 * the round buttons SPEC (its spec table), INFO (the TV's own app info) and BUY, which here opens it.
 */
final class InfoPage extends GtPage {
    private final App app;
    private final List<WatchNext.Item> appQueue;
    private final Turntable turntable = new Turntable();
    private long shownAt = -1;
    private final String updated;

    InfoPage(Nav nav, String where, App app, int music, boolean isSpecial) {
        super(nav, where, isSpecial ? "SPECIAL MODEL/INFORMATION" : "NEW CAR/INFORMATION", music);
        this.app = app;
        WatchNext wn = nav.data().watchNext;
        this.appQueue = wn != null ? wn.forPackage(app.pkg) : java.util.Collections.emptyList();
        special = isSpecial;
        updated = app.facts.updated > 0 ? new SimpleDateFormat("yyyy/MM/dd", Locale.US).format(new Date(app.facts.updated)) : "";
        target(1060, 530, () -> {
            nav.sound(BUY);
            nav.launch(app.intent, app.pkg);
        });
        if (!appQueue.isEmpty()) {
            target(685, 545, () -> openAppQueue(nav, music));
        }
        target(810, 545, () -> nav.go(new SpecPage(nav, app, music)));
        target(935, 545, () -> nav.launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", Catalog.realPackage(app.pkg), null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), null));
    }

    private void openAppQueue(Nav nav, int music) {
        List<ListPage.Row> rows = new ArrayList<>();
        for (WatchNext.Item item : appQueue) {
            String meta = item.subtitle();
            rows.add(ListPage.row(item.title, meta.isEmpty() ? item.typeLabel() : meta,
                    () -> nav.launch(item.launchIntent(nav.data().catalog), item.packageName)));
        }
        nav.go(new ListPage(nav, app.label.toUpperCase(Locale.US), "UP NEXT", "UP NEXT", rows, music));
    }

    @Override
    protected void content(Canvas c, long now) {
        Bitmap b = app.banner != null ? app.banner : app.icon;
        if (b != null) {
            // turning on the floor, as the game's cars do on this screen
            if (shownAt < 0) shownAt = now;
            turntable.draw(c, b, 760, 370, 460, 170, 0.045f, Turntable.angle(shownAt, now), false, 0);
        }
        // the model's name, right-aligned under the picture, and its sub-line
        Gt.Style name = gt.dealer.size(40).colour(gt.figures.colour);
        gt.text(c, gt.fit(app.label.toUpperCase(Locale.US), name, 620), 1118, 395, name, Paint.Align.RIGHT);
        String version = LineUpPage.shortVersion(app);
        if (!version.isEmpty()) gt.text(c, gt.fit(version, gt.figures.size(24), 400), 1098, 424, gt.figures.size(24), Paint.Align.RIGHT);
        if (!updated.isEmpty()) gt.text(c, "UPDATED: " + updated, 258, 437, gt.figures.size(22).colour(Gt.PRICE), Paint.Align.LEFT);
        gt.text(c, "TYPE " + app.kind, 258, 492, gt.figures, Paint.Align.LEFT);
        if (!version.isEmpty()) gt.text(c, gt.fit("v" + version, gt.figures, 440), 258, 537, gt.figures, Paint.Align.LEFT);
        String size = LineUpPage.sizeMb(app);
        if (size != null) gt.text(c, size, 258, 582, gt.figures, Paint.Align.LEFT);
        Gt.Style small = gt.button.size(20), big = gt.button.size(34);
        if (!appQueue.isEmpty()) gt.roundButton(c, 627, 490, 106, 88, 7, "QUEUE", null, small);
        gt.roundButton(c, 751, 490, 106, 88, 7, "SPEC", null, small);
        gt.roundButton(c, 875, 490, 106, 88, 7, "INFO", null, small);
        gt.roundButton(c, 1000, 452, 155, 128, 10, "OPEN", null, big);
    }
}
