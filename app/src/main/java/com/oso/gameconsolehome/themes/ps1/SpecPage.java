package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Canvas;
import android.graphics.Paint;

import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** SPEC: GT1's ruled table of a car's figures, as an app's: package, version, size, dates, target Android, kind. */
final class SpecPage extends GtPage {
    private static final float LEFT = 236, SPLIT = 540, RIGHT = 950, TOP = 86, ROW_H = 30;
    private final List<String[]> rows = new ArrayList<>();
    private final Paint line = new Paint();

    SpecPage(Nav nav, App app, int music) {
        super(nav, app.label.toUpperCase(Locale.US), "SPEC", music);
        SimpleDateFormat day = new SimpleDateFormat("yyyy/MM/dd", Locale.US);
        rows.add(new String[] {"PACKAGE", app.pkg});
        rows.add(new String[] {"VERSION", app.facts.version.isEmpty() ? "-" : app.facts.version});
        String size = LineUpPage.sizeMb(app);
        rows.add(new String[] {"SIZE", size != null ? size : "-"});
        rows.add(new String[] {"INSTALLED", app.facts.installed > 0 ? day.format(new Date(app.facts.installed)) : "-"});
        rows.add(new String[] {"UPDATED", app.facts.updated > 0 ? day.format(new Date(app.facts.updated)) : "-"});
        rows.add(new String[] {"TARGET ANDROID", app.facts.targetSdk > 0 ? "API " + app.facts.targetSdk : "-"});
        rows.add(new String[] {"KIND", app.kind});
        rows.add(new String[] {"MAKER", Makers.publisher(app.pkg)});
        line.setColor(Gt.MONEY);
        line.setStrokeWidth(2);
        line.setStyle(Paint.Style.STROKE);
        target(SPLIT + 200, TOP + ROW_H * rows.size() + 30, nav::back);
    }

    @Override
    protected void content(Canvas c, long now) {
        float bottom = TOP + ROW_H * rows.size();
        c.drawRect(LEFT, TOP, RIGHT, bottom, line);
        c.drawLine(SPLIT, TOP, SPLIT, bottom, line);
        Gt.Style cell = gt.list.colour(Gt.TEXT).size(24);
        for (int i = 0; i < rows.size(); i++) {
            float y = TOP + i * ROW_H;
            if (i > 0) c.drawLine(LEFT, y, RIGHT, y, line);
            gt.text(c, rows.get(i)[0], LEFT + 6, y + 24, cell, Paint.Align.LEFT);
            gt.text(c, gt.fit(rows.get(i)[1], cell, RIGHT - SPLIT - 14), SPLIT + 8, y + 24, cell, Paint.Align.LEFT);
        }
    }
}
