package com.oso.gameconsolehome.themes.ps1;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * When each app was last opened from this theme: Used Car lists a maker's apps by it, Spot Race shows the
 * latest, and Machine Selection's Class reads it (A this week, B this month, C otherwise).
 */
final class LaunchHistory {
    private static final long DAY = 24L * 60 * 60 * 1000;
    private final SharedPreferences prefs;

    LaunchHistory(Context c) {
        prefs = c.getSharedPreferences("ps1_history", Context.MODE_PRIVATE);
    }

    void opened(String pkg) {
        prefs.edit().putLong(pkg, System.currentTimeMillis()).apply();
    }

    /** When it was last opened, or 0 for never. */
    long lastOpened(String pkg) {
        return prefs.getLong(pkg, 0);
    }

    char recencyClass(String pkg, long now) {
        long at = lastOpened(pkg);
        if (at > 0 && now - at <= 7 * DAY) return 'A';
        if (at > 0 && now - at <= 30 * DAY) return 'B';
        return 'C';
    }
}
