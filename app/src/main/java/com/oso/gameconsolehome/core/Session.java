package com.oso.gameconsolehome.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;

import java.util.List;

/**
 * A session is one stretch of the TV being on: from power-on (a boot, or the screen coming back after
 * standby) until it goes off again. Each session gets the next theme in the rotation; a theme picked by
 * hand replaces it for the rest of that session only, and doesn't move the rotation.
 *
 * Kept in SharedPreferences, so it survives the launcher's process being killed while the TV is off.
 */
public final class Session {
    /** A screen that was off for less than this (Picture Off, a blank moment) isn't a new session. */
    public static final long MIN_OFF_MS = 60_000;
    /** The intro plays only if Home is on screen this soon after the session starts. */
    public static final long INTRO_WINDOW_MS = 15_000;

    private final SharedPreferences prefs;
    private final List<String> rotation;

    public Session(Context c, List<String> rotation) {
        this.prefs = c.getSharedPreferences("session", Context.MODE_PRIVATE);
        this.rotation = rotation;
        int boot = bootCount(c);
        if (prefs.getInt("boot", Integer.MIN_VALUE) != boot) {
            prefs.edit().putInt("boot", boot).putLong("offAt", 0).apply();
            begin();
        } else if (!rotation.contains(prefs.getString("rotTheme", ""))) {
            begin();
        }
    }

    private static int bootCount(Context c) {
        try {
            return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT);
        } catch (Settings.SettingNotFoundException e) {
            return -1;
        }
    }

    public void screenOff() {
        prefs.edit().putLong("offAt", SystemClock.elapsedRealtime()).apply();
    }

    /** Returns true when this screen-on starts a new session. */
    public boolean screenOn() {
        long off = prefs.getLong("offAt", 0);
        prefs.edit().putLong("offAt", 0).apply();
        if (off > 0 && SystemClock.elapsedRealtime() - off >= MIN_OFF_MS) {
            begin();
            return true;
        }
        return false;
    }

    /**
     * For a launcher (re)started while the screen was off and missed the screen-on broadcast: a pending
     * screen-off old enough counts as a new session.
     */
    public boolean catchUp(boolean interactive) {
        long off = prefs.getLong("offAt", 0);
        if (interactive && off > 0 && SystemClock.elapsedRealtime() - off >= MIN_OFF_MS) {
            prefs.edit().putLong("offAt", 0).apply();
            begin();
            return true;
        }
        return false;
    }

    private void begin() {
        // by the theme it's on, which keeps its place when the order changes
        int i = rotation.indexOf(prefs.getString("rotTheme", ""));
        if (i < 0) i = prefs.getInt("rotIndex", -1);
        i = rotation.isEmpty() ? 0 : (i + 1) % rotation.size();
        prefs.edit()
                .putInt("rotIndex", i)
                .putString("rotTheme", rotation.isEmpty() ? "" : rotation.get(i))
                .remove("manualTheme")
                .putLong("startedAt", SystemClock.elapsedRealtime())
                .putBoolean("introPending", true)
                .apply();
    }

    /** The theme for this session: a hand-picked one, else the rotation's. */
    public String theme() {
        String m = prefs.getString("manualTheme", null);
        return m != null ? m : prefs.getString("rotTheme", rotation.isEmpty() ? "" : rotation.get(0));
    }

    /** Switch theme for the rest of this session; its intro plays right away. */
    public void pick(String themeId) {
        prefs.edit().putString("manualTheme", themeId).putBoolean("introPending", false).apply();
    }

    /**
     * Whether the intro should play now that Home is showing. It plays once per session, and only if Home
     * is the first thing seen; a session that began on an input or an app goes straight to the menu.
     */
    public boolean takeIntro() {
        if (!prefs.getBoolean("introPending", false)) return false;
        prefs.edit().putBoolean("introPending", false).apply();
        return SystemClock.elapsedRealtime() - prefs.getLong("startedAt", 0) < INTRO_WINDOW_MS;
    }
}
