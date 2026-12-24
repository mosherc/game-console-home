package com.oso.gameconsolehome.themes.xmb;

import android.graphics.Bitmap;

import com.oso.gameconsolehome.core.Selection;
import com.oso.gameconsolehome.core.WatchNext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** The XMB's menu: a row of categories, each a column of items; an item can open a submenu. */
final class Xmb {
    /** One row in a column. */
    static final class Item {
        String title;
        /** A second line under the selected title (a port, a hint). */
        String sub;
        /** Icon in assets/xmb (e.g. "icons/icon_update.png"); white ones are tinted to the background. */
        String icon;
        boolean tint = true;
        /** App banner / art instead of an icon; wide when 16:9. */
        Bitmap art;
        boolean wide;
        /** What OK does; null when the item opens its children. */
        Runnable action;
        /** The app behind this row, if it's an app. */
        String pkg;
        /** An app that can be uninstalled (not part of the TV's firmware). */
        boolean removable;
        /** Music (an asset path) that plays while this row stays selected, like a PS3 game's. */
        String music;
        /** Watch Next item backing this row (for live poster art and progress bar). */
        WatchNext.Item watchNext;
        /** A submenu. */
        List<Item> children;
        /** A setting's current value, shown at the right of the row. */
        Supplier<String> value;
        /** Choices for a setting (opens the options panel); pick(i) applies one. */
        Supplier<String[]> options;
        java.util.function.IntConsumer pick;
        int selected;

        Item(String title, String icon) { this.title = title; this.icon = icon; }

        /** The same row, before and after the columns are built again. */
        boolean same(Item o) { return pkg != null ? pkg.equals(o.pkg) : o.pkg == null && title.equals(o.title); }
    }

    static final class Column {
        final String id, title, icon;
        boolean tint = true;
        final List<Item> items = new ArrayList<>();
        int selected;
        /** Wide (16:9) art rows use the taller game pitch. */
        boolean wideRows;

        /** Rest where a rebuilt column's old self did: on the same item, or as far down if it's gone. */
        void keepSelection(Column old) {
            selected = Selection.keep(items, Selection.at(old.items, old.selected), old.selected, Item::same);
        }

        Column(String id, String title, String icon) { this.id = id; this.title = title; this.icon = icon; }
    }

    private Xmb() {}
}
