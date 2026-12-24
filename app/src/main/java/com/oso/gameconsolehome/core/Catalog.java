package com.oso.gameconsolehome.core;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.provider.Browser;
import android.text.TextUtils;

import java.io.IOException;
import java.io.InputStream;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * What's on the TV, for every theme: the launchable apps, the inputs (named as the remote's Input button
 * names them), Live TV, and links into TV Settings. Themes decide where each goes.
 */
public final class Catalog {
    public static final String TV_SETTINGS = "com.android.tv.settings";
    public static final String GEN1RECOMP_PKG = "com.theboisclub.pokemonred";
    public static final String CROMITE_PKG = "org.cromite.cromite";
    private static final String MEDIATEK_TV = "com.mediatek.wwtv.tvcenter";

    /**
     * Direct-to-game deep links exposed when G1R Deluxe (gen1recomp) is installed on the TV.
     * Each game gets its own synthetic pkg key ({@code com.theboisclub.pokemonred:<id>}) so
     * launch history, sorting, pinning, and hiding work independently per title.
     */
    private static final String[][] GEN1RECOMP_GAMES = {
            {"blue", "Pokemon Blue", "gen1recomp++://launch?game=blue"},
            {"yellow", "Pokemon Yellow", "gen1recomp++://launch?game=yellow"},
            {"silver", "Pokemon Silver", "gen1recomp++://launch?game=silver"},
            {"crystal", "Pokemon Crystal", "gen1recomp++://launch?game=crystal"},
            {"emerald", "Pokemon Emerald", "gen1recomp++://launch?game=emerald"},
            {"manager", "Pokemon Mods", "gen1recomp++://launch?game=blue&launcher=1"},
    };

    /** Browser-hosted WebGPU/WASM games launched in Cromite when installed (fallback: {@code WebGameActivity}). */
    private static final String[][] WEB_GAMES = {
            {"nfsu2", "NFS Underground 2", "https://nfsu2.xyz", "games/nfsu2/base"},
            {"nfsu2mod", "NFS Underground 2 Modded", "https://nfsu2mod.xyz", "games/nfsu2/modded"},
    };
    private static final Pattern GAME_NAME = Pattern.compile(
            "(?i).*(playstation|\\bps[1-5]\\b|xbox|nintendo|switch|\\bwii\\b|sega|\\bgame).*");

    /** Where an app belongs, for themes that sort apps into groups. */
    public enum Kind { MUSIC, VIDEO, GAME, APP }

    private static final Set<String> MUSIC = new HashSet<>(Arrays.asList(
            "com.spotify.tv.android", "com.google.android.youtube.tvmusic", "com.apple.android.music",
            "com.megarohas.amtv", "com.amazon.music.tv", "com.pandora.android.atv", "deezer.android.tv",
            "com.aspiro.tidal", "com.soundcloud.android", "com.sony.dtv.osat.music"));
    private static final Set<String> VIDEO = new HashSet<>(Arrays.asList(
            "org.videolan.vlc", "org.xbmc.kodi", "com.plexapp.android", "org.jellyfin.androidtv",
            "tv.emby.embyatv", "com.mxtech.videoplayer.ad", "com.mxtech.videoplayer.pro", "is.xyz.mpv",
            "com.sony.dtv.mediaplayer", "com.sony.dtv.smartmediaapp",
            "io.gh.reisxd.tizentube.cobalt", "com.google.android.youtube.tv", "com.google.android.youtube.tvunplugged",
            "com.wbd.stream", "com.hbo.hbonow", "com.disney.disneyplus",
            "com.apple.atve.sony.appletv", "com.apple.atve.androidtv.appletv",
            "com.hulu.livingroomplus", "com.amazon.amazonvideo.livingroom",
            "com.peacocktv.peacockandroid", "com.cbs.ott", "com.collegehumor.chdropout",
            "com.espn.score_center", "com.nbaimd.gametime.nba2011", "com.nbcsports.apps.tv",
            "air.com.vudu.air.DownloaderTablet", "com.moviesanywhere.goo", "com.google.android.videos",
            "com.netflix.ninja", "com.tubitv", "tv.pluto.android", "com.crunchyroll.crunchyroid",
            "com.fubo.firetv.screen", "tv.twitch.android.app", "com.sling"));
    private static final Set<String> GAME = new HashSet<>(Arrays.asList(
            "com.retroarch", "com.retroarch.aarch64", "org.ppsspp.ppsspp", "org.ppsspp.ppssppgold",
            "org.dolphinemu.dolphinemu", "xyz.aethersx2.android", "com.github.stenzek.duckstation",
            "com.explusalpha.Snes9xPlus", "com.swordfish.lemuroid", "com.valvesoftware.steamlink",
            "com.nvidia.geforcenow", "com.playstation.remoteplay", "com.playstation.remoteplay.tv",
            "io.github.yazanj082.momiji", "com.airconsole.androidtv", "com.airconsole.android",
            "com.limelight", "com.microsoft.xboxone.smartglass",
            "com.gamepass", "com.google.stadia.androidtv"));

    public static final class App {
        public String pkg, label;
        public Kind kind;
        /** 16:9 banner (320 x 180) when the app has one, else null. */
        public Bitmap banner;
        /** Square icon (160 x 160). */
        public Bitmap icon;
        public Intent intent;
        public boolean game;
        /** Installed by the user (not part of the TV's firmware), so it can be uninstalled. */
        public boolean removable;
        /** Epoch ms when this app was last opened from the launcher, or 0 if never opened. */
        public long lastOpened;
        /** Total times this app was opened from the launcher. */
        public int openCount;
    }

    public static final class Input {
        /** title: the name to show (the TV's name, or a known model); portLabel: "HDMI 4". */
        public String id, title, portLabel;
        public boolean game;
        /** A console this launcher has art and music for ("ps3", "ps4", "ps5", "xbox"), else null. */
        public String console;
        public Intent intent;
    }

    public final List<App> apps = new ArrayList<>();
    public final List<Input> inputs = new ArrayList<>();
    /** Live TV, or null without a tuner app. */
    public Intent liveTv;
    public String liveTvFallbackPkg;
    private final Context context;
    private final Set<String> hiddenAtLoad = new HashSet<>();
    private final Set<String> leanbackPackages = new HashSet<>();

    private Catalog(Context c) { context = c; }

    public static Catalog load(Context c, Set<String> hidden) {
        return load(c, hidden, new AppHistory(c));
    }

    public static Catalog load(Context c, Set<String> hidden, AppHistory history) {
        Catalog cat = new Catalog(c);
        cat.loadApps(hidden, history);
        cat.loadInputs();
        return cat;
    }

    // ---------------------------------------------------------------- apps

    private void loadApps(Set<String> hidden, AppHistory history) {
        hiddenAtLoad.addAll(hidden);
        PackageManager pm = context.getPackageManager();
        Set<String> seen = new HashSet<>();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            ActivityInfo ai = ri.activityInfo;
            if (ai.packageName.equals(context.getPackageName())
                    || ai.packageName.equals(GEN1RECOMP_PKG)
                    || hidden.contains(ai.packageName)
                    || !seen.add(ai.packageName)) continue;
            leanbackPackages.add(ai.packageName);
            App a = new App();
            a.pkg = ai.packageName;
            a.label = ri.loadLabel(pm).toString();
            Drawable banner = ai.loadBanner(pm);
            if (banner == null) banner = ai.applicationInfo.loadBanner(pm);
            if (banner != null) a.banner = render(banner, 320, 180);
            Drawable icon = ri.loadIcon(pm);
            if (icon != null) a.icon = render(icon, 160, 160);
            a.intent = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                    .setComponent(new ComponentName(ai.packageName, ai.name))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ApplicationInfo app = ai.applicationInfo;
            a.game = app.category == ApplicationInfo.CATEGORY_GAME
                    || (app.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
            a.removable = (app.flags & ApplicationInfo.FLAG_SYSTEM) == 0;
            a.kind = (MUSIC.contains(a.pkg) || app.category == ApplicationInfo.CATEGORY_AUDIO) ? Kind.MUSIC
                    : (a.game || GAME.contains(a.pkg)) ? Kind.GAME
                    : (VIDEO.contains(a.pkg) || app.category == ApplicationInfo.CATEGORY_VIDEO) ? Kind.VIDEO
                    : Kind.APP;
            apps.add(a);
        }
        loadGen1RecompGames(pm, hidden, seen);
        loadWebGames(pm, hidden, seen);
        sortApps(history);
    }

    private void loadWebGames(PackageManager pm, Set<String> hidden, Set<String> seen) {
        boolean cromiteInstalled = isPackageInstalled(pm, CROMITE_PKG);
        String hostPkg = cromiteInstalled ? CROMITE_PKG : context.getPackageName();
        for (String[] entry : WEB_GAMES) {
            String key = entry[0], label = entry[1], url = entry[2], artPrefix = entry[3];
            String syntheticPkg = hostPkg + ":" + key;
            if (hidden.contains(syntheticPkg) || !seen.add(syntheticPkg)) continue;
            App a = new App();
            a.pkg = syntheticPkg;
            a.label = label;
            a.banner = loadAssetBitmap(artPrefix + "_banner.png");
            a.icon = loadAssetBitmap(artPrefix + "_icon.png");
            if (cromiteInstalled) {
                a.intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .setPackage(CROMITE_PKG)
                        .putExtra(Browser.EXTRA_APPLICATION_ID, syntheticPkg)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            } else {
                a.intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .setClassName(context.getPackageName(), context.getPackageName() + ".WebGameActivity")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            a.game = true;
            a.removable = false;
            a.kind = Kind.GAME;
            apps.add(a);
        }
    }

    private static boolean isPackageInstalled(PackageManager pm, String pkg) {
        try {
            pm.getApplicationInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void loadGen1RecompGames(PackageManager pm, Set<String> hidden, Set<String> seen) {
        ApplicationInfo hostApp;
        try {
            hostApp = pm.getApplicationInfo(GEN1RECOMP_PKG, 0);
        } catch (PackageManager.NameNotFoundException e) {
            return;
        }
        boolean hostRemovable = (hostApp.flags & ApplicationInfo.FLAG_SYSTEM) == 0;
        for (String[] entry : GEN1RECOMP_GAMES) {
            String key = entry[0], label = entry[1], uri = entry[2];
            String syntheticPkg = GEN1RECOMP_PKG + ":" + key;
            if (hidden.contains(syntheticPkg) || !seen.add(syntheticPkg)) continue;
            App a = new App();
            a.pkg = syntheticPkg;
            a.label = label;
            a.banner = loadAssetBitmap("games/pokemon/" + key + "_banner.png");
            a.icon = loadAssetBitmap("games/pokemon/" + key + "_icon.png");
            a.intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri))
                    .setPackage(GEN1RECOMP_PKG)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.game = true;
            // Only the Mods manager entry offers uninstall so deleting one game does not remove all of them.
            a.removable = "manager".equals(key) && hostRemovable;
            a.kind = Kind.GAME;
            apps.add(a);
        }
    }

    private Bitmap loadAssetBitmap(String path) {
        try (InputStream in = context.getAssets().open(path)) {
            return BitmapFactory.decodeStream(in);
        } catch (IOException e) {
            return null;
        }
    }

    /** Strips any synthetic {@code :id} suffix from multi-game entries to return the Android package name. */
    public static String realPackage(String pkg) {
        if (pkg == null) return null;
        int colon = pkg.indexOf(':');
        return colon >= 0 ? pkg.substring(0, colon) : pkg;
    }

    /** Sorts apps according to the active {@link AppHistory.SortMode} with alphabetical tie-breaking. */
    public void sortApps(AppHistory history) {
        AppHistory.SortMode mode = AppHistory.SortMode.LAST_OPENED;
        if (history != null) {
            mode = history.sortMode();
            for (App a : apps) {
                a.lastOpened = history.lastOpened(a.pkg);
                a.openCount = history.openCount(a.pkg);
            }
        }
        final AppHistory.SortMode activeMode = mode;
        Collator collator = Collator.getInstance(Locale.getDefault());
        apps.sort((x, y) -> {
            if (activeMode == AppHistory.SortMode.MOST_OPENED) {
                int byCount = Integer.compare(y.openCount, x.openCount);
                if (byCount != 0) return byCount;
                int byRecent = Long.compare(y.lastOpened, x.lastOpened);
                if (byRecent != 0) return byRecent;
            } else if (activeMode == AppHistory.SortMode.LAST_OPENED) {
                int byRecent = Long.compare(y.lastOpened, x.lastOpened);
                if (byRecent != 0) return byRecent;
            }
            return collator.compare(x.label, y.label);
        });
    }

    private static Bitmap render(Drawable d, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Rect old = d.copyBounds();
        d.setBounds(0, 0, w, h);
        d.draw(new Canvas(b));
        d.setBounds(old);
        return b;
    }

    public App app(String pkg) {
        for (App a : apps) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    /** True when the TV's launchable packages changed since this catalog loaded (e.g. USB storage finished mounting). */
    public boolean hasPackageChanges(Context c) {
        PackageManager pm = c.getPackageManager();
        Set<String> current = new HashSet<>();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(c.getPackageName())
                    || pkg.equals(GEN1RECOMP_PKG)
                    || hiddenAtLoad.contains(pkg)) continue;
            current.add(pkg);
        }
        return !current.equals(leanbackPackages);
    }

    // ---------------------------------------------------------------- inputs

    /**
     * Every connector (HDMI ports, AV) by port, with the names given in TV settings. A device Bravia Sync
     * (CEC) found on a port is a child input: one plugged straight in stands in for the port and gives it
     * its own name ("PlayStation 5" for HDMI 4); one behind another device (a console on a receiver) is
     * listed as well. App previews (TYPE_OTHER) are left out.
     */
    private void loadInputs() {
        TvInputManager tim = context.getSystemService(TvInputManager.class);
        String tunerId = null;
        List<String[]> rows = new ArrayList<>();   // {sortKey, title, id, portLabel}
        if (tim != null) {
            List<TvInputInfo> ports = new ArrayList<>(), devices = new ArrayList<>();
            for (TvInputInfo info : tim.getTvInputList()) {
                if (info.isHidden(context)) continue;
                int type = info.getType();
                if (type == TvInputInfo.TYPE_TUNER) {
                    if (tunerId == null) tunerId = info.getId();
                } else if (type >= TvInputInfo.TYPE_COMPOSITE && type <= TvInputInfo.TYPE_DISPLAY_PORT) {
                    (info.getParentId() == null ? ports : devices).add(info);
                }
            }
            for (TvInputInfo port : ports) {
                String def = String.valueOf(port.loadLabel(context));
                boolean replaced = false;
                List<TvInputInfo> behind = new ArrayList<>();
                for (TvInputInfo dev : devices) {
                    if (!port.getId().equals(dev.getParentId())) continue;
                    if (isDirectCecDevice(dev.getId())) {
                        replaced = true;
                        rows.add(new String[] {def + "0", label(dev), dev.getId(), def});
                    } else {
                        behind.add(dev);
                    }
                }
                if (!replaced) rows.add(new String[] {def + "0", label(port), port.getId(), def});
                for (TvInputInfo dev : behind) rows.add(new String[] {def + "1", label(dev), dev.getId(), def});
            }
        }
        rows.sort((a, b) -> a[0].compareTo(b[0]));
        for (String[] r : rows) {
            Input in = new Input();
            in.id = r[2];
            in.title = modelName(r[1], in.id);
            in.console = console(in.title);
            in.portLabel = r[3];
            in.game = GAME_NAME.matcher(r[1]).matches();
            in.intent = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(r[2]));
            inputs.add(in);
        }
        // The tuner, handed over as a passthrough URI (what the MediaTek TV app switches on).
        if (tunerId != null) {
            liveTv = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(tunerId));
        } else {
            liveTv = context.getPackageManager().getLeanbackLaunchIntentForPackage(MEDIATEK_TV);
        }
        liveTvFallbackPkg = MEDIATEK_TV;
    }

    /**
     * Known consoles on this TV, where CEC can't say the model: a PS5 Pro reports itself as plain
     * "PlayStation 5" (CEC has a name, type and vendor, no model). Matched on that name plus where the TV
     * found it: the device plugged straight into HDMI 4 (CEC physical address 4.0.0.0, input id ...HDMI4000xx).
     * Moving the console to another port makes it a plain "PlayStation 5" again.
     */
    private static String modelName(String title, String id) {
        if (title.equals("PlayStation 5") && id.contains("/HDMI4000")) return "PlayStation 5 Pro";
        return title;
    }

    private static String console(String title) {
        String t = title.toLowerCase(Locale.ROOT);
        if (t.contains("xbox")) return "xbox";
        if (!t.contains("playstation") && !t.matches(".*\\bps\\d.*")) return null;
        return t.contains("5") ? "ps5" : t.contains("4") ? "ps4" : t.contains("3") ? "ps3" : null;
    }

    private String label(TvInputInfo info) {
        CharSequence custom = info.loadCustomLabel(context);
        return !TextUtils.isEmpty(custom) ? custom.toString() : String.valueOf(info.loadLabel(context));
    }

    /**
     * A CEC device's input id ends in its physical and logical address, like "HDMI200008": 2.0.0.0 is
     * plugged straight into HDMI 2, 3.4.0.0 sits behind another device on HDMI 3. An id that doesn't read
     * that way is treated as an extra device rather than lost.
     */
    private static boolean isDirectCecDevice(String inputId) {
        int at = inputId.lastIndexOf("/HDMI");
        if (at < 0) return false;
        String hex = inputId.substring(at + 5);
        if (hex.length() < 4) return false;
        try {
            return (Integer.parseInt(hex.substring(0, 4), 16) & 0x0FFF) == 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // ---------------------------------------------------------------- TV settings

    /**
     * A TV Settings screen for a settings action, or null if this TV has none. On this TV some actions
     * have two handlers inside TV Settings (Sound, Apps); preferredClass picks one so no chooser appears.
     */
    public Intent setting(String action, String preferredClass) {
        Intent i = new Intent(action);
        List<ResolveInfo> found = context.getPackageManager().queryIntentActivities(new Intent(i).setPackage(TV_SETTINGS), 0);
        if (!found.isEmpty()) {
            ActivityInfo pick = found.get(0).activityInfo;
            for (ResolveInfo ri : found) {
                if (preferredClass != null && ri.activityInfo.name.endsWith(preferredClass)) pick = ri.activityInfo;
            }
            return i.setComponent(new ComponentName(pick.packageName, pick.name));
        }
        return i.resolveActivity(context.getPackageManager()) != null ? i : null;
    }

    /** An app's own launch intent, or null if it isn't installed. */
    public Intent launchIntentFor(String pkg) {
        String real = realPackage(pkg);
        if (real == null) return null;
        PackageManager pm = context.getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(real);
        if (i == null) i = pm.getLaunchIntentForPackage(real);
        return i;
    }
}
