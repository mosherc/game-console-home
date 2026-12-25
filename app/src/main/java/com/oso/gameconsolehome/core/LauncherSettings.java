package com.oso.gameconsolehome.core;

import android.content.Intent;
import android.provider.Settings;

import java.util.List;

/** What every theme's settings page offers: the theme, the app sort, showing hidden apps again and the TV's settings. */
public final class LauncherSettings {
    private final Theme.Host host;
    private final String themeId;
    private final AppActions.Feedback feedback;

    public LauncherSettings(Theme.Host host, String themeId, AppActions.Feedback feedback) {
        this.host = host;
        this.themeId = themeId;
        this.feedback = feedback;
    }

    /** Every theme, {id, title}, in rotation order. */
    public List<String[]> themes() { return host.themes(); }

    /** Where the theme in use is in the list. */
    public int activeTheme() {
        List<String[]> all = themes();
        for (int i = 0; i < all.size(); i++) if (all.get(i)[0].equals(themeId)) return i;
        return 0;
    }

    public String activeThemeTitle() { return themes().get(activeTheme())[1]; }

    public void switchTheme(int i) { host.switchTheme(themes().get(i)[0]); }

    public String sortLabel() { return host.appSort().label; }

    public void cycleSort() { host.setAppSort(host.appSort().next()); }

    /** "None", or how many apps are hidden. */
    public String hiddenLabel() {
        int n = host.hiddenApps().count();
        return n == 0 ? "None" : String.valueOf(n);
    }

    public void showHiddenApps() {
        if (host.hiddenApps().count() == 0) {
            feedback.say("No apps are hidden.");
            return;
        }
        host.hiddenApps().showAll();
        feedback.changed();
        feedback.say("Hidden apps are shown again.");
    }

    public void openTvSettings() { open(Settings.ACTION_SETTINGS, ".MainSettings", "TV Settings"); }

    public void openSound() { open(Settings.ACTION_SOUND_SETTINGS, ".SoundActivity", "Sound settings"); }

    public void openAccessories() { open(Settings.ACTION_BLUETOOTH_SETTINGS, null, "Accessory settings"); }

    private void open(String action, String activity, String name) {
        Intent i = host.catalog().setting(action, activity);
        if (i == null || !host.launch(i, null)) feedback.say(name + " aren't available.");
    }
}
