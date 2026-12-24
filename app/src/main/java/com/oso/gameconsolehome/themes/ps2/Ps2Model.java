package com.oso.gameconsolehome.themes.ps2;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;

import com.oso.gameconsolehome.core.WatchNext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** What the PS2 screens show: the Browser's devices and what's on them, and the settings. */
final class Ps2Model {
    private Ps2Model() {}

    /** Something in the Browser: a memory card (opens to its saves) or a disc (starts what it is). */
    static final class Device {
        enum Kind { CARD, DISC }

        final Kind kind;
        /** Its name, top right when it's chosen: "Memory Card (PS2)/1", "PlayStation 5". */
        final String name;
        /** Under the name for a disc ("HDMI 4"); empty for a card. */
        final String sub;
        final List<Save> saves = new ArrayList<>();
        Intent intent;
        String fallbackPkg;
        /** Gold DVD-Video disc for Watch Next items in the Browser. */
        boolean dvd;
        /** Amber-tinted Bookmarks memory card for Watch Next queue. */
        boolean bookmarks;

        Device(Kind kind, String name, String sub) {
            this.kind = kind;
            this.name = name;
            this.sub = sub;
        }
    }

    /** An app, shown as a save on a memory card. */
    static final class Save {
        /** Its title in two lines, as a save's own title is split. */
        final String[] title;
        final String label, pkg;
        final Bitmap icon;
        final Intent intent;
        final boolean removable;
        /** When it was installed or last updated, and its size in KB; 0 when unknown. */
        long updated, sizeKb;
        /** Non-null when this save block represents a Watch Next item (Bookmarks card). */
        WatchNext.Item watchNext;
        /** Optional per-app Watch Next queue attached to a regular app's save block. */
        List<WatchNext.Item> appQueue;
        private Bitmap corners;

        Save(String label, String pkg, Bitmap icon, Intent intent, boolean removable) {
            this.label = label;
            this.pkg = pkg;
            this.icon = icon;
            this.intent = intent;
            this.removable = removable;
            title = split(label);
        }

        Save(WatchNext.Item item, Bitmap fallbackIcon, Intent intent) {
            this.label = item.title;
            this.pkg = item.packageName;
            this.icon = fallbackIcon;
            this.intent = intent;
            this.removable = false;
            this.watchNext = item;
            String sub = item.appAndMeta();
            this.title = new String[] {item.title, sub};
        }

        /**
         * The opened save's ground: four corner colours, as a game's icon.sys gives them. Here they come
         * from the icon's own quarters, made vivid.
         */
        Bitmap corners() {
            if (corners != null) return corners;
            int[] px = new int[4];
            if (icon != null) {
                Bitmap small = Bitmap.createScaledBitmap(icon, 2, 2, true);
                small.getPixels(px, 0, 2, 0, 0, 2, 2);
            }
            int[] fallback = {Color.rgb(128, 0, 0), Color.rgb(0, 128, 0), Color.rgb(0, 0, 128), Color.rgb(128, 128, 128)};
            for (int i = 0; i < 4; i++) px[i] = Color.alpha(px[i]) < 40 ? fallback[i] : vivid(px[i]);
            corners = Bitmap.createBitmap(px, 2, 2, Bitmap.Config.ARGB_8888);
            return corners;
        }

        private static int vivid(int c) {
            float[] hsv = new float[3];
            Color.colorToHSV(c, hsv);
            hsv[1] = Math.min(1, hsv[1] * 1.4f + 0.15f);
            hsv[2] = 0.45f + hsv[2] * 0.35f;
            return Color.HSVToColor(hsv);
        }

        /** Two lines, broken at the space nearest the middle when the name is long. */
        static String[] split(String s) {
            if (s.length() <= 16) return new String[] {s, ""};
            int mid = s.length() / 2, best = -1;
            for (int i = 0; i < s.length(); i++) {
                if (s.charAt(i) == ' ' && (best < 0 || Math.abs(i - mid) < Math.abs(best - mid))) best = i;
            }
            return best < 0 ? new String[] {s, ""} : new String[] {s.substring(0, best), s.substring(best + 1)};
        }
    }

    /**
     * A System Configuration line: its name, and either a value read when shown or choices picked with
     * left and right (drawn between arrows). Enter runs it with the choice.
     */
    static final class Setting {
        interface Action { void run(int choice); }

        final String label;
        final Supplier<String> value;
        final String[] choices;
        int choice;
        final Action action;

        Setting(String label, Supplier<String> value, Action action) {
            this.label = label;
            this.value = value;
            this.choices = null;
            this.action = action;
        }

        Setting(String label, String[] choices, int choice, Action action) {
            this.label = label;
            this.value = null;
            this.choices = choices;
            this.choice = choice;
            this.action = action;
        }

        String shown() { return choices != null ? choices[choice] : value.get(); }
    }
}
