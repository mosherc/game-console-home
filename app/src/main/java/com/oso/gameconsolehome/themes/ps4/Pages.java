package com.oso.gameconsolehome.themes.ps4;

import com.oso.gameconsolehome.core.LauncherSettings;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/** The pages the function area, the row and the Quick Menu open. */
final class Pages {
    private final Ps4Ui ui;
    private final Tiles tiles;
    private final Nav nav;
    private final OptionsMenu menu;

    Pages(Ps4Ui ui, Tiles tiles, Nav nav, OptionsMenu menu) {
        this.ui = ui;
        this.tiles = tiles;
        this.nav = nav;
        this.menu = menu;
    }

    Page of(FunctionArea.Item it) {
        switch (it) {
            case NOTIFICATIONS: return notifications();
            case FRIENDS: return friends();
            case PROFILE: return profile();
            case TROPHIES: return trophies();
            case SETTINGS: return settings();
            default: return power();
        }
    }

    Page library() { return new Library(ui, tiles, nav, menu); }

    private ListPage list(String title, String empty, Supplier<List<ListPage.Row>> rows) { return new ListPage(title, ui, nav, empty, rows); }

    private static ListPage.Row row(Glyph icon, String label, Runnable action) { return new ListPage.Row(label, action).icon(icon); }

    // ---------------------------------------------------------------- the TV's own

    private Page settings() {
        LauncherSettings l = nav.launcher();
        return list("Settings", "", () -> Arrays.asList(
                row(Glyph.THEMES, "Themes", () -> nav.open(themes())).value(l.activeThemeTitle()),
                row(Glyph.SORT, "App Sort", l::cycleSort).value(l.sortLabel()),
                row(Glyph.HIDDEN, "Hidden Apps", l::showHiddenApps).value(l.hiddenLabel()),
                row(Glyph.NOTE, "Music", nav::toggleMusic).value(nav.musicOn() ? "On" : "Off"),
                row(Glyph.SPEAKER, "Sound", l::openSound),
                row(Glyph.DEVICES, "Devices", l::openAccessories),
                row(Glyph.WRENCH, "TV Settings", l::openTvSettings)));
    }

    private Page themes() {
        LauncherSettings l = nav.launcher();
        return list("Themes", "", () -> {
            List<ListPage.Row> rows = new ArrayList<>();
            List<String[]> all = l.themes();
            for (int i = 0; i < all.size(); i++) {
                int at = i;
                boolean current = i == l.activeTheme();
                rows.add(row(Glyph.THEMES, all.get(i)[1], () -> {
                    if (current) nav.back();
                    else l.switchTheme(at);
                }).value(current ? "Current" : null));
            }
            return rows;
        }).at(l.activeTheme());
    }

    Page power() {
        return list("Power", "", () -> Arrays.asList(
                row(Glyph.POWER, "Enter Rest Mode", () -> nav.power(Nav.Power.REST)).about("The PS4 will keep operating at a lower "
                        + "power consumption. It can charge controllers, download update files, and keep applications suspended "
                        + "depending on the PS4's power save settings. Do not unplug the AC power cord while in rest mode."),
                row(Glyph.POWER_OPTIONS, "Power Options", () -> nav.open(powerOptions()))));
    }

    private Page powerOptions() {
        return list("Power Options", "", () -> Arrays.asList(
                row(Glyph.POWER, "Turn Off PS4", () -> nav.power(Nav.Power.TURN_OFF)),
                row(Glyph.SYNC, "Restart PS4", () -> nav.power(Nav.Power.RESTART))));
    }

    Page notifications() {
        return list("Notifications", "There are no notifications.", () -> {
            WatchNext next = nav.watchNext();
            List<ListPage.Row> rows = new ArrayList<>();
            for (WatchNext.Item it : next == null ? Collections.<WatchNext.Item>emptyList() : next.all()) {
                rows.add(row(Glyph.PLAY, it.title, () -> nav.watch(it)).picture(next.art(it)).value(it.appAndMeta()));
            }
            return rows;
        });
    }

    // ---------------------------------------------------------------- the player's

    Page friends() {
        return list("Friends", "There are no friends.", () -> {
            List<ListPage.Row> rows = new ArrayList<>();
            for (Gamer.Friend f : Gamer.friends()) rows.add(new ListPage.Row(f.tag, null).picture(f.picture()).value(f.presence));
            return rows;
        });
    }

    private Page trophies() {
        return list("Trophies", "There are no trophies.", () -> {
            List<ListPage.Row> rows = new ArrayList<>();
            for (Gamer.Game g : Gamer.games()) rows.add(row(Glyph.CONTROLLER, g.name, null).picture(g.art()).value(earned(g)));
            return rows;
        });
    }

    static String earned(Gamer.Game g) { return g.achievements + " of " + g.totalAchievements + " earned"; }

    private Page profile() {
        return list("Profile", "", () -> Arrays.asList(
                new ListPage.Row(Gamer.tag(), null).picture(Gamer.picture()).value(Gamer.tier()),
                row(Glyph.STAR, "Score", null).value(Gamer.score()),
                row(Glyph.TROPHY, "Trophies", () -> nav.open(trophies())).value(String.valueOf(Gamer.achievements())),
                row(Glyph.FRIENDS, "Friends", () -> nav.open(friends())).value(String.valueOf(Gamer.friends().size()))));
    }
}
