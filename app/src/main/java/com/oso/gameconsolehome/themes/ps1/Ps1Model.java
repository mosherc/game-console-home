package com.oso.gameconsolehome.themes.ps1;

import android.content.Intent;
import android.graphics.Bitmap;

import com.oso.gameconsolehome.core.PackageFacts;
import com.oso.gameconsolehome.core.WatchNext;

import java.util.List;

/** What Gran Turismo's screens hold here: apps in place of cars, their makers in place of car makers. */
final class Ps1Model {
    private Ps1Model() {}

    /** An app, with what GT1 would show about a car: its kind, version and size where the drivetrain and power go. */
    static final class App {
        final String pkg, label;
        String kind = "";
        Bitmap banner, icon;
        Intent intent;
        boolean removable, game;
        /** Version, size, dates and target Android, for the Information and Spec screens. */
        PackageFacts facts = PackageFacts.NONE;
        /** Non-null when this Garage tile is a Watch Next shortcut. */
        WatchNext.Item watchNext;

        App(String pkg, String label) {
            this.pkg = pkg;
            this.label = label;
        }
    }

    /** A maker and its apps, as a dealer on the city map (or Garage, holding every app). */
    static final class Maker {
        final String name;
        final List<App> apps;

        Maker(String name, List<App> apps) {
            this.name = name;
            this.apps = apps;
        }
    }
}
