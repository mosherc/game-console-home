package com.oso.gameconsolehome.themes.metro;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import com.oso.gameconsolehome.BrowserActivity;
import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.IntroVideo;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.avatar.AvatarView;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Xbox 360, the December 2011 dashboard ("Metro"), with the 2012 pivots: bing, home, social, tv, video,
 * games, music, apps, settings. Boot: the Xbox 360 S startup video, then the dashboard on home. Tiles
 * with nothing behind them on a TV (Xbox LIVE, Kinect) are kept for the look and answer with a
 * notification.
 */
public final class MetroTheme implements Theme {
    public static final String ID = "x360metro", TITLE = "Xbox 360 (Metro)";
    private static final String TAG = "MetroTheme";
    private static final String BOOT_VIDEO = "metro/boot.mp4";
    private static final long VIDEO_TIMEOUT_MS = 12_000, DISSOLVE_MS = 400;
    private static final String STORE = "com.android.vending";
    private static final int RECENT_MAX = 12;

    private static final float ROW = MetroView.ROW, G = MetroView.GAP, R2 = 2 * ROW + G;
    /** A green column of two, a big tile, and a column of two wide ones (games and video, measured). */
    private static final float[][] MEDIA = {{0, 0, 150, ROW}, {0, ROW + G, 150, ROW}, {154, 0, 400, R2},
            {558, 0, 196, ROW}, {558, ROW + G, 196, ROW}};
    /** Apps: a green column of two, a big square, and four small squares. */
    private static final float[][] APPS = {{0, 0, 150, ROW}, {0, ROW + G, 150, ROW}, {154, 0, 300, R2},
            {458, 0, ROW, ROW}, {610, 0, ROW, ROW}, {458, ROW + G, ROW, ROW}, {610, ROW + G, ROW, ROW}};
    /** Home: a green column of three short tiles, the big tile, and a column of two wide ones. */
    private static final float SHORT = (R2 - 2 * G) / 3;
    private static final float[][] HOME = {{0, 0, 150, SHORT}, {0, SHORT + G, 150, SHORT}, {0, 2 * (SHORT + G), 150, SHORT},
            {154, 0, 400, R2}, {558, 0, 196, ROW}, {558, ROW + G, 196, ROW}};

    private Host host;
    private Context ctx;
    private SharedPreferences prefs;
    private FrameLayout root;
    private MetroView view;
    private Sfx sfx;
    private IntroVideo intro;
    private int pageLeft, pageRight, notifySound, guideOpen, guideClose;
    private MetroGuide guide;
    private AvatarView avatar;
    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown, introRunning, launching;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        ctx = h.context();
        prefs = ctx.getSharedPreferences("metro", Context.MODE_PRIVATE);
        root = new FrameLayout(ctx);
        root.setBackgroundColor(Color.BLACK);
        sfx = new Sfx(ctx, R.raw.metro_focus, R.raw.metro_select, R.raw.metro_back, 0);
        pageLeft = sfx.load(R.raw.metro_page_left);
        pageRight = sfx.load(R.raw.metro_page_right);
        notifySound = sfx.load(R.raw.metro_notify);
        view = new MetroView(ctx, new MetroView.Listener() {
            @Override public void onMove() { sfx.move(); }

            @Override public void onTab(boolean right) { sfx.play(right ? pageRight : pageLeft); }

            @Override public void onSelect(Tile t) {
                sfx.select();
                if (t.action != null) t.action.run();
            }

            @Override public void onBack() { sfx.back(); }

            @Override public void onOptions(Tile t) { options(t); }

            @Override public void onNotify() { sfx.play(notifySound); }

            @Override public void onAvatar(float a, float x, float y, float w, float h) { placeAvatar(a, x, y, w, h); }
        }, host.watchNext());
        root.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        avatar = new AvatarView(ctx, "xbox/avatar/avatar.glb", "standing", "Warhorse");
        avatar.setVisibility(View.INVISIBLE);
        root.addView(avatar, new FrameLayout.LayoutParams(10, 10));
        guideOpen = sfx.load(R.raw.metro_guide_open);
        guideClose = sfx.load(R.raw.metro_guide_close);
        guide = new MetroGuide(ctx, guideActions(), view, view.regular());
        root.addView(guide, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        intro = new IntroVideo(ctx, root, BOOT_VIDEO, VIDEO_TIMEOUT_MS, DISSOLVE_MS);
        rebuild();
        return root;
    }

    // ---------------------------------------------------------------- pivots

    private void rebuild() {
        Catalog cat = host.catalog();
        List<Tile> video = new ArrayList<>(), games = new ArrayList<>(), music = new ArrayList<>(), apps = new ArrayList<>();
        for (Catalog.App a : cat.apps) {
            if (host.hiddenApps().contains(a.pkg)) continue;
            switch (a.kind) {
                case GAME: games.add(appTile(a)); break;
                case VIDEO: video.add(appTile(a)); break;
                case MUSIC: music.add(appTile(a)); break;
                default: apps.add(appTile(a)); break;
            }
        }
        List<Tile> inputs = new ArrayList<>();
        for (Catalog.Input in : cat.inputs) {
            Tile t = green(in.title, in.game ? "controller" : "video", () -> launch(in.intent, null, null));
            (in.game ? games : inputs).add(t);
        }
        List<MetroTab> tabs = new ArrayList<>();
        tabs.add(bing());
        tabs.add(home(cat));
        WatchNext wn = host.watchNext();
        if (wn != null && !wn.isEmpty()) {
            // Option B: Dedicated 'up next' pivot tab
            tabs.add(upNextTab(cat, wn));
        }
        tabs.add(social());
        tabs.add(tv(cat, inputs));
        tabs.add(videoTab(cat, video, wn));
        tabs.add(gamesTab(games));
        tabs.add(media("music", "My Music Apps", "music", "Music\nMarketplace", music));
        tabs.add(appsTab(apps));
        tabs.add(settings(cat));
        view.setTabs(tabs, "home");
    }

    private MetroTab upNextTab(Catalog cat, WatchNext wn) {
        MetroTab t = new MetroTab("upnext", "up next");
        List<WatchNext.Item> queue = wn.all();
        List<Tile> allTiles = new ArrayList<>();
        for (WatchNext.Item item : queue) allTiles.add(watchNextTile(item, cat));
        List<Tile> tiles = new ArrayList<>();
        tiles.add(green("All Up Next", "video", () -> view.openPage(page("up next", allTiles))));
        tiles.add(green("By App", "myapps", () -> openWatchNextByApp(cat, wn)));
        tiles.addAll(allTiles.subList(0, Math.min(3, allTiles.size())));
        place(t, tiles, MEDIA);
        return t;
    }

    private void openWatchNextByApp(Catalog cat, WatchNext wn) {
        Map<String, List<WatchNext.Item>> grouped = new LinkedHashMap<>();
        for (Catalog.App a : cat.apps) {
            if (host.hiddenApps().contains(a.pkg)) continue;
            List<WatchNext.Item> q = wn.forPackage(a.pkg);
            if (!q.isEmpty()) grouped.put(a.pkg, q);
        }
        List<Tile> appTiles = new ArrayList<>();
        for (Map.Entry<String, List<WatchNext.Item>> e : grouped.entrySet()) {
            Catalog.App a = cat.app(e.getKey());
            String label = a != null ? a.label : e.getKey();
            List<Tile> showTiles = new ArrayList<>();
            for (WatchNext.Item item : e.getValue()) showTiles.add(watchNextTile(item, cat));
            Tile at = new Tile(Tile.Kind.ART, label);
            if (a != null) at.art = a.banner != null ? a.banner : a.icon;
            at.badge = showTiles.size() + " UP NEXT";
            at.action = () -> view.openPage(page(label.toLowerCase(java.util.Locale.ROOT) + " up next", showTiles));
            appTiles.add(at);
        }
        if (appTiles.isEmpty()) notice("No per-app queues", "available right now.");
        else view.openPage(page("up next by app", appTiles));
    }

    private MetroTab videoTab(Catalog cat, List<Tile> videoApps, WatchNext wn) {
        MetroTab t = new MetroTab("video", "video");
        List<Tile> tiles = new ArrayList<>();
        tiles.add(green("My Video Apps", "video", () -> view.openPage(page("my video apps", videoApps))));
        tiles.add(green("Video\nMarketplace", "bag", this::openStore));
        if (wn != null && !wn.isEmpty()) {
            // Option A: Hero live tile on video pivot
            tiles.add(watchNextTile(wn.all().get(0), cat));
            tiles.addAll(videoApps.subList(0, Math.min(2, videoApps.size())));
        } else {
            tiles.addAll(videoApps.subList(0, Math.min(3, videoApps.size())));
        }
        place(t, tiles, MEDIA);
        return t;
    }

    private Tile watchNextTile(WatchNext.Item item, Catalog cat) {
        String sub = item.subtitle();
        String label = sub.isEmpty() ? item.title : (item.title + "\n" + sub);
        Tile t = new Tile(Tile.Kind.ART, label);
        t.name = item.title;
        t.watchNext = item;
        t.badge = item.appLabel.isEmpty() ? item.typeLabel() : (item.typeLabel() + " · " + item.appLabel);
        t.icon = "video";
        Intent intent = item.launchIntent(cat);
        String pkg = item.packageName;
        t.action = () -> launch(intent, pkg, pkg);
        return t;
    }

    private MetroTab bing() {
        MetroTab t = new MetroTab("bing", "bing");
        t.background = "metro/bg/bing.webp";
        // measured on a capture of Bing's pivot: the logo, then the box, centred on the tile rows
        t.add(new Tile(Tile.Kind.BING_LOGO, null).at(0, 105, 112, 84));
        Tile box = t.add(new Tile(Tile.Kind.SEARCH, null).at(171, 105, 762, 84));
        box.action = () -> launch(new Intent(ctx, BrowserActivity.class).setData(Uri.parse("https://www.bing.com/")), null, null);
        return t;
    }

    private MetroTab home(Catalog cat) {
        MetroTab t = new MetroTab("home", "home");
        List<Tile> tiles = new ArrayList<>();
        Catalog.App last = lastPlayed(cat);
        tiles.add(green("Open Tray", "tray", last != null ? () -> launch(last.intent, null, last.pkg)
                : () -> notice("There's no disc in the tray.", "Play something to put it here.")));
        tiles.add(green("My Pins", "pin", () -> notice("You haven't pinned", "anything yet.")));
        List<Tile> recent = recentTiles(cat);
        tiles.add(green("Recent", "recent", () -> view.openPage(page("recent", recent))));
        WatchNext wn = host.watchNext();
        if (wn != null && !wn.isEmpty()) {
            // Option A: Hero live tile on home pivot + recent tiles beside it
            tiles.add(watchNextTile(wn.all().get(0), cat));
            tiles.addAll(recent.subList(0, Math.min(2, recent.size())));
        } else {
            // the big tile and the two beside it: what was played last
            tiles.addAll(recent.subList(0, Math.min(3, recent.size())));
        }
        place(t, tiles, HOME);
        return t;
    }

    private MetroTab social() {
        MetroTab t = new MetroTab("social", "social");
        float s = (R2 - 2 * G) / 3;
        t.add(green("Friends", "friends", this::openFriends).at(0, 0, 150, s));
        t.add(green("My Social Apps", "myapps", this::noLive).at(0, s + G, 150, s));
        t.add(green("Sign In/Out", "signin", this::noLive).at(0, 2 * (s + G), 150, s));
        t.add(new Tile(Tile.Kind.PROFILE, null).at(177, 4, 120, 50));
        Tile avatars = t.add(new Tile(Tile.Kind.AVATARS, null).at(300, -26, 420, R2 + 26));
        avatars.icon = "avatars";
        return t;
    }

    private MetroTab tv(Catalog cat, List<Tile> inputs) {
        MetroTab t = new MetroTab("tv", "tv");
        List<Tile> tiles = new ArrayList<>();
        if (cat.liveTv != null) tiles.add(green("Live TV", "video", () -> launch(cat.liveTv, cat.liveTvFallbackPkg, null)));
        tiles.add(green("TV Inputs", "myapps", () -> view.openPage(page("tv inputs", inputs))));
        tiles.addAll(inputs);
        place(t, tiles, MEDIA);
        return t;
    }

    /** A pivot of apps: the "My" tile with all of them, the store, then the first three. */
    private MetroTab media(String id, String mine, String icon, String store, List<Tile> items) {
        MetroTab t = new MetroTab(id, id);
        List<Tile> tiles = new ArrayList<>();
        tiles.add(green(mine, icon, () -> view.openPage(page(mine.toLowerCase(java.util.Locale.ROOT), items))));
        tiles.add(green(store, "bag", this::openStore));
        tiles.addAll(items.subList(0, Math.min(3, items.size())));
        place(t, tiles, MEDIA);
        return t;
    }

    /**
     * Games, as the console's: My Games, Game Marketplace, then the last game played big and the two
     * before it beside it (the real Xbox 360 games once a profile is in; the games here until then).
     */
    private MetroTab gamesTab(List<Tile> games) {
        MetroTab t = new MetroTab("games", "games");
        List<Tile> tiles = new ArrayList<>();
        tiles.add(green("My Games", "controller", () -> openMyGames(games)));
        tiles.add(green("Game\nMarketplace", "bag", this::openStore));
        List<Tile> recent = gameTiles();
        tiles.addAll((recent.isEmpty() ? games : recent).subList(0, Math.min(3, (recent.isEmpty() ? games : recent).size())));
        place(t, tiles, MEDIA);
        return t;
    }

    /** My Games: a shelf of cases, the games on this TV first, then the Xbox 360 games played, by title. */
    private void openMyGames(List<Tile> games) {
        List<Tile> all = new ArrayList<>(games);
        List<Tile> real = gameTiles();
        real.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
        all.addAll(real);
        if (all.isEmpty()) {
            notice("There are no games", "on this TV yet.");
            return;
        }
        view.openPage(shelf("My Games", all));
    }

    private static MetroTab shelf(String title, List<Tile> tiles) {
        MetroTab p = page(title, tiles);
        p.shelf = true;
        return p;
    }

    private MetroTab appsTab(List<Tile> items) {
        MetroTab t = new MetroTab("apps", "apps");
        List<Tile> tiles = new ArrayList<>();
        tiles.add(green("My Apps", "myapps", () -> view.openPage(page("my apps", items))));
        tiles.add(green("Apps\nMarketplace", "bag", this::openStore));
        tiles.addAll(items.subList(0, Math.min(5, items.size())));
        place(t, tiles, APPS);
        return t;
    }

    private MetroTab settings(Catalog cat) {
        MetroTab t = new MetroTab("settings", "settings");
        float s = ROW, x = s + G;
        t.add(green("System", "system", () -> view.openPage(page("system", systemTiles(cat)))).at(0, 0, s, s));
        t.add(green("Preferences", "preferences", () -> view.openPage(page("preferences", preferenceTiles()))).at(x, 0, s, s));
        t.add(green("Profile", "account", this::noLive).at(2 * x, 0, s, s));
        t.add(green("Kinect", "kinect", () -> notice("No Kinect sensor", "is connected.")).at(3 * x, 0, s, s));
        Tile account = t.add(green("Account", "account", this::noLive).at(0, x, s, s));
        Tile privacy = t.add(green("Privacy", "privacy", this::noLive).at(x, x, s, s));
        account.dim = privacy.dim = true;
        t.add(green("Family", "family", () -> notice("Family Settings aren't", "available on this TV.")).at(2 * x, x, s, s));
        t.add(green("Turn Off", "turnoff", () -> notice("Turn off the TV", "with your remote.")).at(3 * x, x, s, s));
        return t;
    }

    private List<Tile> systemTiles(Catalog cat) {
        List<Tile> l = new ArrayList<>();
        setting(l, "Display", cat.setting(Settings.ACTION_DISPLAY_SETTINGS, null));
        setting(l, "Audio", cat.setting(Settings.ACTION_SOUND_SETTINGS, ".SoundActivity"));
        setting(l, "Network\nSettings", cat.setting(Settings.ACTION_WIFI_SETTINGS, null));
        setting(l, "Storage", cat.setting(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, null));
        setting(l, "Language", cat.setting(Settings.ACTION_LOCALE_SETTINGS, null));
        setting(l, "Clock", cat.setting(Settings.ACTION_DATE_SETTINGS, null));
        setting(l, "Accessories", cat.setting(Settings.ACTION_BLUETOOTH_SETTINGS, null));
        setting(l, "Accessibility", cat.setting(Settings.ACTION_ACCESSIBILITY_SETTINGS, null));
        setting(l, "Apps", cat.setting(Settings.ACTION_APPLICATION_SETTINGS, ".AppsActivity"));
        setting(l, "System Info", cat.setting(Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity"));
        Intent update = cat.launchIntentFor("com.sony.dtv.systemupdate");
        setting(l, "System\nUpdate", update != null ? update : cat.setting(Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity"));
        setting(l, "All Settings", cat.setting(Settings.ACTION_SETTINGS, ".MainSettings"));
        return l;
    }

    private void setting(List<Tile> l, String title, Intent i) {
        if (i != null) l.add(green(title, null, () -> launch(i, null, null)));
    }

    /** Themes (the one in use dimmed) and Hidden Apps. */
    private List<Tile> preferenceTiles() {
        List<Tile> l = new ArrayList<>();
        for (String[] th : host.themes()) {
            String id = th[0];
            Tile t = green(th[1].replace(" (", "\n("), "preferences", () -> host.switchTheme(id));
            t.dim = id.equals(ID);
            l.add(t);
        }
        l.add(green("App Sort\n(" + host.appSort().label + ")", "preferences",
                () -> view.openPage(page("app sort", sortTiles()))));
        int n = host.hiddenApps().count();
        l.add(green("Hidden Apps\n(" + (n == 0 ? "none" : String.valueOf(n)) + ")", "privacy", () -> {
            if (host.hiddenApps().count() == 0) {
                notice("No apps are hidden.", null);
                return;
            }
            host.hiddenApps().showAll();
            view.closePage(false);
            rebuild();
            notice("Hidden apps are", "shown again.");
        }));
        return l;
    }

    private List<Tile> sortTiles() {
        List<Tile> l = new ArrayList<>();
        com.oso.gameconsolehome.core.AppHistory.SortMode cur = host.appSort();
        for (com.oso.gameconsolehome.core.AppHistory.SortMode m : com.oso.gameconsolehome.core.AppHistory.SortMode.values()) {
            Tile t = green(m.label, "preferences", () -> {
                view.closePage(false);
                host.setAppSort(m);
                notice("App sort set to", m.label + ".");
            });
            t.dim = (m == cur);
            l.add(t);
        }
        return l;
    }

    private static void place(MetroTab t, List<Tile> tiles, float[][] slots) {
        for (int i = 0; i < tiles.size() && i < slots.length; i++) {
            float[] s = slots[i];
            t.add(tiles.get(i).at(s[0], s[1], s[2], s[3]));
        }
    }

    private static MetroTab page(String title, List<Tile> tiles) {
        MetroTab p = new MetroTab(title, title);
        // a page lays its own copies out, so a tile can be on a pivot and a page at once
        for (Tile t : tiles) p.add(copy(t));
        return p;
    }

    private static Tile copy(Tile t) {
        Tile c = new Tile(t.kind, t.title);
        c.icon = t.icon;
        c.art = t.art;
        c.name = t.name;
        c.game = t.game;
        c.friend = t.friend;
        c.watchNext = t.watchNext;
        c.badge = t.badge;
        c.dim = t.dim;
        c.action = t.action;
        c.pkg = t.pkg;
        c.removable = t.removable;
        return c;
    }

    private Tile green(String title, String icon, Runnable action) {
        Tile t = new Tile(Tile.Kind.GREEN, title);
        t.icon = icon;
        t.action = action;
        return t;
    }

    private Tile appTile(Catalog.App a) {
        Tile t = new Tile(Tile.Kind.ART, a.banner == null ? a.label : null);
        t.art = a.banner != null ? a.banner : a.icon;
        t.name = a.label;
        t.pkg = a.pkg;
        t.removable = a.removable;
        WatchNext wn = host.watchNext();
        if (wn != null) {
            List<WatchNext.Item> q = wn.forPackage(a.pkg);
            if (!q.isEmpty()) t.badge = q.size() + " UP NEXT";
        }
        t.action = () -> launch(a.intent, null, a.pkg);
        return t;
    }

    // ---------------------------------------------------------------- recent

    private List<String> recentPkgs() {
        String s = prefs.getString("recent", "");
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(s.split(",")));
    }

    private void remember(String pkg) {
        Set<String> l = new LinkedHashSet<>();
        l.add(pkg);
        l.addAll(recentPkgs());
        List<String> out = new ArrayList<>(l).subList(0, Math.min(RECENT_MAX, l.size()));
        prefs.edit().putString("recent", String.join(",", out)).apply();
    }

    private Catalog.App lastPlayed(Catalog cat) {
        for (String p : recentPkgs()) {
            Catalog.App a = cat.app(p);
            if (a != null && !host.hiddenApps().contains(p)) return a;
        }
        return null;
    }

    /** What was opened last, most recent first; the first apps alphabetically until anything has been. */
    private List<Tile> recentTiles(Catalog cat) {
        List<Tile> l = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String p : recentPkgs()) {
            Catalog.App a = cat.app(p);
            if (a != null && !host.hiddenApps().contains(p) && seen.add(p)) l.add(appTile(a));
        }
        for (Catalog.App a : cat.apps) {
            if (l.size() >= 3) break;
            if (!host.hiddenApps().contains(a.pkg) && seen.add(a.pkg)) l.add(appTile(a));
        }
        return l;
    }

    // ---------------------------------------------------------------- actions

    private void openStore() {
        Intent store = host.catalog().launchIntentFor(STORE);
        if (store != null) launch(store, STORE, null);
        else notice("Marketplace isn't", "available on this TV.");
    }

    /** The real friends, those online first; Xbox LIVE's answer until a profile has been fetched. */
    private void openFriends() {
        List<Tile> l = new ArrayList<>();
        for (Gamer.Friend f : Gamer.friends()) {
            Tile t = new Tile(Tile.Kind.ART, f.tag);
            t.friend = f;
            t.action = () -> notice(f.tag, f.presence);
            l.add(t);
        }
        if (l.isEmpty()) noLive();
        else view.openPage(page("friends", l));
    }

    /** The Xbox 360 games played, the most recent first, by their box art. */
    private List<Tile> gameTiles() {
        List<Tile> l = new ArrayList<>();
        for (Gamer.Game g : Gamer.games()) {
            Tile t = new Tile(Tile.Kind.ART, g.name);
            t.game = g;
            t.name = g.name;
            t.action = () -> notice(g.name, g.achievements + " of " + g.totalAchievements + " achievements");
            l.add(t);
        }
        return l;
    }

    private void noLive() { notice("Xbox LIVE isn't", "available on this TV."); }

    private void notice(String line1, String line2) { view.notify(line1, line2, false); }

    /** Menu (or holding A) on an app: per-app Up Next tiles + Information, Delete, Hide. */
    private void options(Tile app) {
        String title = app.title != null ? app.title : appLabel(app.pkg);
        List<Tile> l = new ArrayList<>();
        WatchNext wn = host.watchNext();
        if (wn != null && app.pkg != null) {
            for (WatchNext.Item item : wn.forPackage(app.pkg)) {
                l.add(watchNextTile(item, host.catalog()));
            }
        }
        for (String choice : AppActions.choices(app.removable)) {
            l.add(green(choice, null, () -> {
                view.closePage(false);
                AppActions.run(choice, app.pkg, title, host, new AppActions.Feedback() {
                    @Override public void say(String text) { notice(text, null); }

                    @Override public void changed() { view.post(MetroTheme.this::rebuild); }
                });
            }));
        }
        sfx.select();
        view.openPage(page(title.toLowerCase(java.util.Locale.ROOT), l));
    }

    private String appLabel(String pkg) {
        Catalog.App a = host.catalog().app(pkg);
        return a != null ? a.label : pkg;
    }

    /** Fade to black, then start it; apps go to Recent and the tray. */
    private void launch(Intent i, String fallbackPkg, String pkg) {
        if (launching || i == null) return;
        launching = true;
        if (pkg != null) remember(pkg);
        view.curtain.to(1, 320, Tween.EASE);
        view.invalidate();
        main.postDelayed(() -> {
            launching = false;
            if (!host.launch(i, fallbackPkg)) {
                view.curtain.to(0, 250, new LinearInterpolator());
                view.invalidate();
                notice("This can't be opened.", null);
            } else if (pkg != null) {
                view.post(this::rebuild);
            }
        }, 340);
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        if (fromApp || view.curtain.to > 0) {
            view.curtain.set(1);
            view.curtain.to(0, 450, Tween.EASE);
        }
        if (!fromApp) view.closePage(false);
        view.invalidate();
        main.removeCallbacks(tick);
        main.post(tick);
    }

    @Override
    public void onHidden() {
        shown = false;
        main.removeCallbacks(tick);
        if (introRunning) {
            intro.stop();
            introRunning = false;
            view.curtain.set(0);
        }
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        intro.stop();
        sfx.release();
    }

    @Override
    public void onScreenOn() {
        if (shown && !introRunning) {
            view.curtain.set(1);
            view.curtain.to(0, 700, new LinearInterpolator());
            view.invalidate();
        }
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (introRunning) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) intro.skip();
            return true;
        }
        if (launching) return true;
        if (guide.isOpen()) return guide.key(e);
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BUTTON_MODE || k == KeyEvent.KEYCODE_GUIDE || k == KeyEvent.KEYCODE_PROG_YELLOW) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) openGuide();
            return true;
        }
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> {
            view.curtain.to(0, 400, new LinearInterpolator());
            view.invalidate();
        })) return true;
        return view.key(e);
    }

    @Override
    public void onCatalogChanged() { rebuild(); }

    // ---------------------------------------------------------------- the live avatar

    private int avW, avH;

    /** Positions the avatar overlay over the social pivot each frame; it renders only while shown. */
    private void placeAvatar(float alpha, float x, float y, float w, float h) {
        if (avatar == null) return;
        boolean show = alpha > 0.02f && w > 1 && h > 1;
        avatar.setRendering(show);
        if (!show) {
            if (avatar.getVisibility() != View.INVISIBLE) avatar.setVisibility(View.INVISIBLE);
            return;
        }
        final int iw = Math.round(w), ih = Math.round(h);
        if (iw != avW || ih != avH) {
            avW = iw;
            avH = ih;
            // layout can't change during a draw pass, so apply it next frame
            avatar.post(() -> {
                ViewGroup.LayoutParams lp = avatar.getLayoutParams();
                lp.width = iw;
                lp.height = ih;
                avatar.setLayoutParams(lp);
            });
        }
        avatar.setX(x);
        avatar.setY(y);
        avatar.setAlpha(Math.min(1, alpha));
        if (avatar.getVisibility() != View.VISIBLE) avatar.setVisibility(View.VISIBLE);
    }

    // ---------------------------------------------------------------- the guide

    private void openGuide() {
        idle.reset();
        view.curtain.to(0, 200, new LinearInterpolator());
        sfx.play(guideOpen);
        guide.open();
    }

    private MetroGuide.Actions guideActions() {
        return new MetroGuide.Actions() {
            @Override public void onMove() { sfx.move(); }

            @Override public void onTab() { sfx.play(pageRight); }

            @Override public void onClose() { sfx.play(guideClose); }

            @Override public void onSelect(String tab, String row) {
                sfx.select();
                guideRow(row);
            }
        };
    }

    /** What each of the Guide's rows does here; Xbox LIVE's answer with a notification. */
    private void guideRow(String row) {
        Catalog cat = host.catalog();
        switch (row) {
            case "Achievements": {
                List<Tile> games = gameTiles();
                if (games.isEmpty()) {
                    noLive();
                    break;
                }
                guide.close();
                view.showTab("games");
                view.openPage(shelf("Achievements", games));
                break;
            }
            case "Xbox Home":
                guide.close();
                view.showTab("home");
                break;
            case "Open Tray": {
                Catalog.App last = lastPlayed(cat);
                guide.close();
                if (last != null) launch(last.intent, null, last.pkg);
                else notice("There's no disc in the tray.", "Play something to put it here.");
                break;
            }
            case "Recently Played":
                guide.close();
                view.showTab("home");
                view.openPage(page("recent", recentTiles(cat)));
                break;
            case "My Games & Apps":
                guide.close();
                view.showTab("apps");
                break;
            case "Select Music": case "Music Player":
                guide.close();
                launchFirst(cat, Catalog.Kind.MUSIC, "No music app", "is installed.");
                break;
            case "Video Player":
                guide.close();
                launchFirst(cat, Catalog.Kind.VIDEO, "No video app", "is installed.");
                break;
            case "Preferences":
                guide.close();
                view.showTab("settings");
                view.openPage(page("preferences", preferenceTiles()));
                break;
            case "System Settings":
                guide.close();
                view.showTab("settings");
                view.openPage(page("system", systemTiles(cat)));
                break;
            case "Picture Viewer": case "Windows Media Center":
                notice(row + " isn't", "available on this TV.");
                break;
            case "Family Settings":
                notice("Family Settings aren't", "available on this TV.");
                break;
            case "Turn Off Console":
                notice("Turn off the TV", "with your remote.");
                break;
            default:
                noLive();
                break;
        }
    }

    private void launchFirst(Catalog cat, Catalog.Kind kind, String line1, String line2) {
        for (Catalog.App a : cat.apps) {
            if (a.kind == kind && !host.hiddenApps().contains(a.pkg)) {
                launch(a.intent, null, a.pkg);
                return;
            }
        }
        notice(line1, line2);
    }

    /** The screen saver. */
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!shown) return;
            if (!introRunning && !launching && idle.tick()) {
                view.curtain.to(0.7f, 2000, new LinearInterpolator());
                view.invalidate();
            }
            main.postDelayed(this, 250);
        }
    };

    /** The startup video, then the dashboard fades up on home and the gamer signs in. Any key skips it. */
    @Override
    public void playIntro() {
        Log.i(TAG, "intro starts");
        introRunning = true;
        view.showTab("home");
        view.curtain.set(1);
        view.invalidate();
        intro.play(new IntroVideo.Listener() {
            @Override public void onDissolve(boolean skipped) { view.curtain.set(1); }

            @Override public void onDone(boolean skipped) {
                view.curtain.to(0, 600, Tween.EASE);
                view.invalidate();
                main.postDelayed(() -> {
                    introRunning = false;
                    idle.reset();
                }, 600);
                main.postDelayed(() -> {
                    if (shown) view.notify(Gamer.tag(), "signed in", true);
                }, 900);
            }
        });
    }
}
