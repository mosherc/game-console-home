package com.oso.gameconsolehome.themes.ps1;

import android.content.Context;

import com.oso.gameconsolehome.core.AppHistory;

/**
 * When each app was last opened: Used Car lists a maker's apps by it, Spot Race shows the latest,
 * and Machine Selection's Class reads it (A this week, B this month, C otherwise). Backed by the
 * shared {@link AppHistory} so launches from any theme stay in sync.
 */
final class LaunchHistory {
    private static final long DAY = 24L * 60 * 60 * 1000;
    private final AppHistory history;

    LaunchHistory(Context c) {
        history = new AppHistory(c);
    }

    void opened(String pkg) {
        history.opened(pkg);
    }

    /** When it was last opened, or 0 for never. */
    long lastOpened(String pkg) {
        return history.lastOpened(pkg);
    }

    char recencyClass(String pkg, long now) {
        long at = lastOpened(pkg);
        if (at > 0 && now - at <= 7 * DAY) return 'A';
        if (at > 0 && now - at <= 30 * DAY) return 'B';
        return 'C';
    }
}
