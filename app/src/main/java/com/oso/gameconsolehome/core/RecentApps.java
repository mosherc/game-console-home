package com.oso.gameconsolehome.core;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The apps one theme opened last, most recent first: what its Open Tray and recent lists show. */
public final class RecentApps {
    private static final String KEY = "recent";

    private final SharedPreferences prefs;
    private final int max;

    public RecentApps(SharedPreferences prefs, int max) {
        this.prefs = prefs;
        this.max = max;
    }

    public List<String> packages() {
        String s = prefs.getString(KEY, "");
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(s.split(",")));
    }

    public void remember(String pkg) {
        Set<String> l = new LinkedHashSet<>();
        l.add(pkg);
        l.addAll(packages());
        List<String> out = new ArrayList<>(l).subList(0, Math.min(max, l.size()));
        prefs.edit().putString(KEY, String.join(",", out)).apply();
    }

    /** The last one still installed and not hidden, or null. */
    public Catalog.App last(Theme.Host host) {
        for (String p : packages()) {
            Catalog.App a = host.catalog().app(p);
            if (a != null && !host.hiddenApps().contains(p)) return a;
        }
        return null;
    }
}
