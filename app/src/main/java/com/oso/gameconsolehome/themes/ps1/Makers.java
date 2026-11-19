package com.oso.gameconsolehome.themes.ps1;

import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.Maker;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Groups apps by who made them, read from their package names, as GT1 groups cars by maker. */
final class Makers {
    private Makers() {}

    /** Leading package segments that name no one (com.netflix, tv.twitch). */
    private static final Set<String> PREFIXES = new HashSet<>(Arrays.asList("com", "org", "net", "tv", "io", "air", "me", "co", "app"));
    /** Package segments whose maker goes by another name. */
    private static final Map<String, String> NAMES = new HashMap<>();

    static {
        NAMES.put("google", "Google");
        NAMES.put("android", "Google");
        NAMES.put("amazon", "Amazon");
        NAMES.put("sony", "Sony");
        NAMES.put("plexapp", "Plex");
        NAMES.put("disney", "Disney");
        NAMES.put("hbo", "HBO");
        NAMES.put("spotify", "Spotify");
        NAMES.put("apple", "Apple");
    }

    /** The publisher's name, from the first meaningful segment of the package. */
    static String publisher(String pkg) {
        String[] parts = pkg.split("\\.");
        String name = parts[0];
        for (String p : parts) {
            if (!PREFIXES.contains(p)) {
                name = p;
                break;
            }
        }
        String known = NAMES.get(name);
        if (known != null) return known;
        return name.isEmpty() ? name : Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    /**
     * The makers with the most apps, largest first (ties alphabetical), at most spots of them. Apps of the
     * makers left out belong to none (Garage holds every app).
     */
    static List<Maker> group(List<App> apps, int spots) {
        Map<String, List<App>> by = new LinkedHashMap<>();
        for (App a : apps) by.computeIfAbsent(publisher(a.pkg), k -> new ArrayList<>()).add(a);
        List<Maker> makers = new ArrayList<>();
        for (Map.Entry<String, List<App>> e : by.entrySet()) makers.add(new Maker(e.getKey(), e.getValue()));
        makers.sort((x, y) -> x.apps.size() != y.apps.size() ? y.apps.size() - x.apps.size() : x.name.compareToIgnoreCase(y.name));
        return makers.size() > spots ? new ArrayList<>(makers.subList(0, spots)) : makers;
    }
}
