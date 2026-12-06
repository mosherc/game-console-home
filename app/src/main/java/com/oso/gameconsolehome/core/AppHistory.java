package com.oso.gameconsolehome.core;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;

/**
 * Shared app launch history (last-opened timestamps and launch counts) plus the user's persisted
 * {@link SortMode}, shared across every theme.
 */
public final class AppHistory {
    public enum SortMode {
        LAST_OPENED("last_opened", "Last Opened", "RECENT"),
        MOST_OPENED("most_opened", "Most Opened", "MOST"),
        ALPHABETICAL("alphabetical", "Alphabetical", "A-Z");

        public final String id;
        public final String label;
        public final String shortLabel;

        SortMode(String id, String label, String shortLabel) {
            this.id = id;
            this.label = label;
            this.shortLabel = shortLabel;
        }

        public SortMode next() {
            SortMode[] all = values();
            return all[(ordinal() + 1) % all.length];
        }

        public static SortMode fromId(String id) {
            if (id != null) {
                for (SortMode m : values()) {
                    if (m.id.equals(id)) return m;
                }
            }
            return LAST_OPENED;
        }

        public static String[] labels() {
            SortMode[] all = values();
            String[] out = new String[all.length];
            for (int i = 0; i < all.length; i++) out[i] = all[i].label;
            return out;
        }
    }

    private static final String PREFS = "app_history";
    private static final String LEGACY_PS1_PREFS = "ps1_history";
    private static final String KEY_MIGRATED_PS1 = "_migrated_ps1";
    private static final String KEY_SORT_MODE = "_sort_mode";
    private static final String COUNT_PREFIX = "cnt:";

    private final SharedPreferences prefs;

    public AppHistory(Context c) {
        prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_MIGRATED_PS1, false)) {
            migrateLegacy(c);
        }
    }

    private void migrateLegacy(Context c) {
        SharedPreferences legacy = c.getSharedPreferences(LEGACY_PS1_PREFS, Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = prefs.edit();
        for (Map.Entry<String, ?> e : legacy.getAll().entrySet()) {
            if (e.getValue() instanceof Long) {
                long ts = (Long) e.getValue();
                if (ts > lastOpened(e.getKey())) {
                    ed.putLong(e.getKey(), ts);
                }
            }
        }
        ed.putBoolean(KEY_MIGRATED_PS1, true).apply();
    }

    public void opened(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        int nextCount = openCount(pkg) + 1;
        prefs.edit()
                .putLong(pkg, System.currentTimeMillis())
                .putInt(COUNT_PREFIX + pkg, nextCount)
                .apply();
    }

    /** When this package was last opened, or 0 if never opened. */
    public long lastOpened(String pkg) {
        if (pkg == null || pkg.isEmpty()) return 0L;
        try {
            return prefs.getLong(pkg, 0L);
        } catch (ClassCastException e) {
            return 0L;
        }
    }

    /** How many times this package has been opened (1 if opened before counts were tracked). */
    public int openCount(String pkg) {
        if (pkg == null || pkg.isEmpty()) return 0;
        try {
            int c = prefs.getInt(COUNT_PREFIX + pkg, 0);
            if (c > 0) return c;
        } catch (ClassCastException ignored) {
        }
        return lastOpened(pkg) > 0L ? 1 : 0;
    }

    public SortMode sortMode() {
        try {
            return SortMode.fromId(prefs.getString(KEY_SORT_MODE, SortMode.LAST_OPENED.id));
        } catch (ClassCastException e) {
            return SortMode.LAST_OPENED;
        }
    }

    public void setSortMode(SortMode mode) {
        if (mode == null) mode = SortMode.LAST_OPENED;
        prefs.edit().putString(KEY_SORT_MODE, mode.id).apply();
    }
}
