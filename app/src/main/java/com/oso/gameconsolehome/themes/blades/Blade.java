package com.oso.gameconsolehome.themes.blades;

import android.graphics.Bitmap;

import com.oso.gameconsolehome.core.Selection;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/** One blade of the 2005 dashboard: a coloured page with a tab, a title and a list of rows. */
final class Blade {
    /** A row in a blade or in a page opened from one. */
    static final class Row {
        String title;
        /** A 32px dashboard glyph in assets/blades/icons. */
        String icon;
        /** An app's banner or icon, shown at the top right while the row is selected. */
        Bitmap art;
        /** Art read only when it's wanted (box art, gamer pictures): used when art is null. */
        Supplier<Bitmap> artSource;
        /** Text shown at the right while the row is selected. */
        String desc;
        /** A setting's current value, at the right of the row. */
        Supplier<String> value;
        /** A real game played: its page shows a panel of its achievements and box art. */
        com.oso.gameconsolehome.xbox.Gamer.Game game;
        /** What the game panel calls it ("Xbox 360 Game", "Arcade Game", "Game Console"), or null for no panel. */
        String kind;
        /** Opened, these show as tabs across the page (left and right move between them, wrapping round). */
        List<String> tabNames;
        List<List<Row>> tabRows;
        /** What A does; null when the row opens its children (or tabs) as a page. */
        Runnable action;
        List<Row> children;
        String pkg;
        boolean removable;
        /** True when this app row has per-app Watch Next items available via X / Menu / Hold A. */
        boolean hasUpNext;
        /** Music (an asset path) that plays while this row stays selected. */
        String music;
        /** What the Open Tray bar remembers when this row is launched ("input:..." or "app:..."). */
        String trayKey;

        Bitmap art() { return art != null ? art : artSource != null ? artSource.get() : null; }

        /** The same row, before and after the blades are built again. */
        boolean same(Row o) { return title.equals(o.title) && Objects.equals(pkg, o.pkg); }

        Row(String title, String icon, String desc) {
            this.title = title;
            this.icon = icon;
            this.desc = desc;
        }
    }

    final String id, title;
    final int color;
    final List<Row> rows = new ArrayList<>();
    /** The gamer card above the rows, selectable (selected == -1) when present; null when absent. */
    Row card;
    /** Shows the Xbox LIVE tile under the rows. */
    boolean liveTile;
    /** The Open Tray bar under the list, selected by moving down past the last row; null when absent. */
    Row tray;
    /** Drawn at the top right when the selected row has no art of its own. */
    Logo logo = Logo.NONE;
    /**
     * The header's and footer's colours where the console's glass lights them, measured from a capture:
     * header top, middle, bottom, then footer top, middle, bottom. Null to derive them from the colour.
     */
    int[] bandTones;
    /** The body's base colour, where a capture shows it differs from the blade's colour; else 0. */
    int bodyColor;
    /** The selected row; -1 means the gamer card, rows.size() the Open Tray bar. */
    int selected, scroll;

    /** The first place the selection can rest: the gamer card, else the first row. */
    int first() { return card != null ? -1 : 0; }

    /** The last place the selection can rest: the tray, else the last row. */
    int last() { return rows.size() - 1 + (tray != null ? 1 : 0); }

    /** The card, row or tray bar the selection rests on, or null. */
    Row focus() {
        if (selected < 0) return card;
        if (selected < rows.size()) return rows.get(selected);
        return selected == rows.size() ? tray : null;
    }

    /** Rest where this blade's old self did. */
    void keepSelection(Blade old) {
        boolean onRow = old.selected >= 0 && old.selected < old.rows.size();
        selected = onRow ? Selection.keep(rows, old.rows.get(old.selected), old.selected, Row::same)
                : old.selected < 0 ? first() : last();
    }

    enum Logo { NONE, LIVE, XBOX360, MARKETPLACE }

    Blade(String id, String title, int color) {
        this.id = id;
        this.title = title;
        this.color = color;
    }
}
