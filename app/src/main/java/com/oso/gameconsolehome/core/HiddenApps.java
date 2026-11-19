package com.oso.gameconsolehome.core;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Apps the user hid from Home. One list for every theme, so hiding an app in one hides it in all. */
public final class HiddenApps {
    private static final String KEY = "hidden";
    private final SharedPreferences prefs;

    public HiddenApps(Context c) {
        prefs = c.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        // the PlayStation 3 theme kept its own list before there were other themes
        SharedPreferences old = c.getSharedPreferences("xmb", Context.MODE_PRIVATE);
        Set<String> legacy = old.getStringSet(KEY, null);
        if (legacy != null) {
            Set<String> merged = new HashSet<>(all());
            merged.addAll(legacy);
            prefs.edit().putStringSet(KEY, merged).apply();
            old.edit().remove(KEY).apply();
        }
    }

    public Set<String> all() {
        return Collections.unmodifiableSet(prefs.getStringSet(KEY, Collections.emptySet()));
    }

    public boolean contains(String pkg) { return all().contains(pkg); }

    public int count() { return all().size(); }

    public void hide(String pkg) {
        Set<String> s = new HashSet<>(all());
        s.add(pkg);
        prefs.edit().putStringSet(KEY, s).apply();
    }

    public void show(String pkg) {
        Set<String> s = new HashSet<>(all());
        s.remove(pkg);
        prefs.edit().putStringSet(KEY, s).apply();
    }

    public void showAll() { prefs.edit().remove(KEY).apply(); }
}
