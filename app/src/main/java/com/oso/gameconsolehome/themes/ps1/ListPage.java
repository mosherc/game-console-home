package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Canvas;
import android.view.KeyEvent;

import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * GT1's ruled list (the used-car line up, the license tests): a heading over gold-ruled rows, the row under
 * the pointer filled red, a figure on the right. Used Car, Tune Up, the license tests, Load & Save and Trade
 * are all this.
 */
final class ListPage extends GtPage {
    /** A row: its words, the figure on the right (or null), and what Enter on it does. */
    static final class Row {
        final String text, value;
        final Runnable run;

        Row(String text, String value, Runnable run) {
            this.text = text;
            this.value = value;
            this.run = run;
        }
    }

    private static final int VISIBLE = 10;
    private static final float LEFT = 232, RIGHT = 1134, TOP = 154, ROW_H = 44.2f;

    private final String heading;
    private final List<Row> rows;
    private int top;

    ListPage(Nav nav, String where, String what, String heading, List<Row> rows, int music) {
        super(nav, where, what, music);
        this.heading = heading;
        this.rows = rows;
        for (int i = 0; i < Math.min(rows.size(), VISIBLE); i++) {
            int slot = i;
            target(RIGHT - 120, TOP + i * ROW_H + 30, () -> rows.get(top + slot).run.run());
        }
    }

    /** The list scrolls under the pointer while it rests on the first or last row showing. */
    @Override
    public boolean key(int code, long now) {
        int slot = focused();
        if (code == KeyEvent.KEYCODE_DPAD_DOWN && slot == VISIBLE - 1 && top + VISIBLE < rows.size()) top++;
        else if (code == KeyEvent.KEYCODE_DPAD_UP && slot == 0 && top > 0) top--;
        else return super.key(code, now);
        nav.sound(CURSOR);
        return true;
    }

    @Override
    protected void content(Canvas c, long now) {
        gt.heading(c, heading, 667, 135);
        if (rows.isEmpty()) {
            gt.nothing(c, LEFT, TOP, RIGHT, TOP + ROW_H * VISIBLE);
            return;
        }
        int lit = focused();
        int n = Math.min(VISIBLE, rows.size() - top);
        for (int i = 0; i < n; i++) {
            Row r = rows.get(top + i);
            float y = TOP + i * ROW_H;
            gt.listRow(c, LEFT, y, RIGHT, y + ROW_H, r.text, r.value, i == lit);
        }
        if (top > 0) gt.arrowHead(c, (LEFT + RIGHT) / 2, TOP - 10, true);
        if (top + VISIBLE < rows.size()) gt.arrowHead(c, (LEFT + RIGHT) / 2, TOP + VISIBLE * ROW_H + 10, false);
    }

    // ---------------------------------------------------------------- the lists

    /** USED LINE UP: a maker's apps by when they were last opened here (never opened last). */
    static ListPage used(Nav nav, String where, List<App> apps, int music) {
        List<App> sorted = new ArrayList<>(apps);
        LaunchHistory h = nav.data().history;
        sorted.sort((a, b) -> Long.compare(h.lastOpened(b.pkg), h.lastOpened(a.pkg)));
        SimpleDateFormat day = new SimpleDateFormat("yyyy/MM/dd", Locale.US);
        List<Row> rows = new ArrayList<>();
        for (App a : sorted) {
            long at = h.lastOpened(a.pkg);
            rows.add(new Row(a.label, at > 0 ? day.format(new Date(at)) : "Never", () -> nav.go(new InfoPage(nav, where, a, music, false))));
        }
        return new ListPage(nav, where, "USED LINE UP", "LINE UP", rows, music);
    }

    /** TUNE UP: a maker's apps; Enter on one lists what can be done to it. */
    static ListPage tuneUp(Nav nav, String where, List<App> apps, int music) {
        List<Row> rows = new ArrayList<>();
        for (App a : apps) rows.add(new Row(a.label, null, () -> nav.go(actions(nav, where, a, music))));
        return new ListPage(nav, where, "TUNE UP", "TUNE UP", rows, music);
    }

    /** What can be done to one app (hide it, uninstall it, its settings), as GT1's tune-up parts list. */
    static ListPage actions(Nav nav, String where, App a, int music) {
        List<Row> rows = new ArrayList<>();
        for (String verb : nav.actions(a)) rows.add(new Row(verb, null, () -> nav.act(verb, a)));
        return new ListPage(nav, where, "TUNE UP/" + a.label.toUpperCase(Locale.US), "TUNE UP", rows, music);
    }

    /** A list whose rows only open things (the license tests, the themes, the hidden apps). */
    static Row row(String text, String value, Runnable run) { return new Row(text, value, run); }
}
