package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;

import java.util.List;
import java.util.Locale;

/**
 * LINE UP: a maker's apps as GT1's gold tiles, two columns of four, in pages with Next and Back chips. Enter
 * on a tile opens its Information screen. Garage and Spot Race use it too.
 */
final class LineUpPage extends GtPage {
    private static final int PER_PAGE = 8;
    private static final float[] COL = {234, 692};
    private static final float ROW0 = 153, ROW_STEP = 112.7f;

    private final String where;
    /** The big heading: LINE UP at the dealers, GARAGE at home, SPOT RACE at the races. */
    String heading = "LINE UP";
    private final List<App> apps;
    private final boolean isSpecial;
    private int page;

    LineUpPage(Nav nav, String where, String what, List<App> apps, int music, boolean isSpecial) {
        super(nav, where, what, music);
        this.where = where;
        this.apps = apps;
        this.isSpecial = isSpecial;
        layout();
    }

    private int pages() { return Math.max(1, (apps.size() + PER_PAGE - 1) / PER_PAGE); }

    private void layout() {
        clearTargets();
        int first = page * PER_PAGE;
        for (int i = first; i < Math.min(apps.size(), first + PER_PAGE); i++) {
            int slot = i - first;
            App a = apps.get(i);
            target(COL[slot % 2] + 300, ROW0 + (slot / 2) * ROW_STEP + 60, () -> nav.go(new InfoPage(nav, where, a, music(), isSpecial)));
        }
        if (page + 1 < pages()) target(1110, 120, () -> turn(1));
        if (page > 0) target(1110, 120 + (page + 1 < pages() ? 40 : 0), () -> turn(-1));
    }

    private void turn(int by) {
        page += by;
        layout();
    }

    @Override
    protected void content(Canvas c, long now) {
        gt.heading(c, heading, 580, 135);
        if (pages() > 1) gt.pageNumber(c, 817, 115, page + 1);
        if (apps.isEmpty()) {
            gt.nothing(c, 234, 153, 1134, 585);
            return;
        }
        int first = page * PER_PAGE;
        for (int i = first; i < Math.min(apps.size(), first + PER_PAGE); i++) {
            int slot = i - first;
            App a = apps.get(i);
            Bitmap thumb = a.banner != null ? a.banner : a.icon;
            gt.tile(c, COL[slot % 2], ROW0 + (slot / 2) * ROW_STEP, thumb, a.label, shortVersion(a), sizeMb(a));
        }
        if (page + 1 < pages()) gt.chip(c, 1048, 94, "Next", true);
        if (page > 0) gt.chip(c, 1048, 94 + (page + 1 < pages() ? 40 : 0), "Back", false);
    }

    /** The version up to its first space ("29.7.18-21 [8] [PR]" is "29.7.18-21"). */
    static String shortVersion(App a) {
        int sp = a.version.indexOf(' ');
        return sp > 0 ? a.version.substring(0, sp) : a.version;
    }

    static String sizeMb(App a) {
        return a.sizeKb > 0 ? String.format(Locale.US, "%,d MB", Math.max(1, a.sizeKb / 1024)) : null;
    }
}
