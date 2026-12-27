package com.oso.gameconsolehome.themes.wii;

import com.oso.gameconsolehome.core.LauncherSettings;

import java.util.List;

/** The settings pages, on what a TV has for each of the console's. */
final class Lists {
    private Lists() {}

    static Page data(Ui ui, Nav nav) {
        LauncherSettings l = nav.launcher();
        return new ListPage(ui, nav, "Data Management")
                .row("Channels", () -> nav.openPage(new Memory(ui, nav, false)))
                .row(() -> "Order: " + l.sortLabel(), false, l::cycleSort)
                .row(() -> "Hidden Channels: " + l.hiddenLabel(), false, () -> nav.openPage(new Memory(ui, nav, true)));
    }

    static Page settings(Ui ui, Nav nav) {
        LauncherSettings l = nav.launcher();
        return new ListPage(ui, nav, "Wii System Settings")
                .row(() -> "Console: " + l.activeThemeTitle(), false, () -> nav.openPage(consoles(ui, nav)))
                .row("Screen", l::openTvSettings)
                .row("Sound", l::openSound)
                .row("Wii Remotes", l::openAccessories)
                .row("Standby", () -> nav.power(Nav.Power.SLEEP))
                .row("Restart", () -> Dialogs.restart(nav))
                .row("Turn Off", () -> nav.power(Nav.Power.TURN_OFF));
    }

    private static Page consoles(Ui ui, Nav nav) {
        LauncherSettings l = nav.launcher();
        ListPage page = new ListPage(ui, nav, "Console");
        List<String[]> themes = l.themes();
        for (int i = 0; i < themes.size(); i++) {
            int theme = i;
            String name = themes.get(i)[1];
            page.row(() -> name, i == l.activeTheme(), () -> {
                if (theme == l.activeTheme()) nav.back();
                else l.switchTheme(theme);
            });
        }
        return page.at(l.activeTheme());
    }
}
