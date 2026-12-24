package com.oso.gameconsolehome.themes.nxe;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.avatar.AvatarView;
import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.IntroVideo;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.xbox.Gamer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Xbox 360, the New Xbox Experience (November 2008): Inside Xbox, Friends, Video Marketplace, Game
 * Marketplace and My Xbox, the avatar among the panes. My Xbox's libraries open the apps, inputs and Live
 * TV; Xbox LIVE's channels are kept for the look and answer with a notification.
 */
public final class NxeTheme implements Theme {
    public static final String ID = "x360nxe", TITLE = "Xbox 360 (NXE)";
    private static final String TAG = "NxeTheme";
    private static final String BOOT_VIDEO = "metro/boot.mp4", HOME = "myxbox";
    private static final long VIDEO_TIMEOUT_MS = 12_000, DISSOLVE_MS = 400;
    private static final String STORE = "com.android.vending";
    private static final int RECENT_MAX = 12;

    private Host host;
    private Context ctx;
    private SharedPreferences prefs;
    private FrameLayout root;
    private NxeView view;
    private Sfx sfx;
    private IntroVideo intro;
    private int channelSound, libraryOpen, notifySound, inactive, guideOpen, guideClose;
    private final int[] bladeSwitch = new int[3];
    private AvatarView avatar;
    private NxeGuide guide;
    private Shelves shelves = new Shelves();
    private List<Channel> channels = new ArrayList<>();
    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown, introRunning, launching;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        ctx = h.context();
        prefs = ctx.getSharedPreferences("nxe", Context.MODE_PRIVATE);
        root = new FrameLayout(ctx);
        root.setBackgroundColor(Color.BLACK);
        sfx = new Sfx(ctx, R.raw.nxe_btn_focus_g, R.raw.nxe_btn_select_g, R.raw.nxe_btn_back, 0);
        channelSound = sfx.load(R.raw.nxe_tab_switch);
        libraryOpen = sfx.load(R.raw.nxe_blade_open_g);
        notifySound = sfx.load(R.raw.nxe_notify_popup);
        inactive = sfx.load(R.raw.nxe_btn_inactive_select);
        view = new NxeView(ctx, new NxeView.Listener() {
            @Override public void onPane() { sfx.move(); }

            @Override public void onChannel() { sfx.play(channelSound); }

            @Override public void onSelect(Pane p) {
                if (p.dead) sfx.play(inactive);
                else sfx.select();
                if (p.action != null) p.action.run();
            }

            @Override public void onBack() {
                if (!view.inLibrary()) return;
                sfx.back();
                view.closeLibrary(channels);
            }

            @Override public void onOptions(Pane p) { options(p); }

            @Override public void onNotify() { sfx.play(notifySound); }

            @Override public void onAvatar(float a, float x, float y, float w, float h) { placeAvatar(a, x, y, w, h); }
        }, host.watchNext());
        root.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        avatar = new AvatarView(ctx, "xbox/avatar/avatar.glb", "standing", "Warhorse");
        avatar.setVisibility(View.INVISIBLE);
        root.addView(avatar, new FrameLayout.LayoutParams(10, 10));
        guideOpen = sfx.load(R.raw.nxe_hud_open);
        guideClose = sfx.load(R.raw.nxe_hud_close);
        bladeSwitch[0] = sfx.load(R.raw.nxe_blade_switch_1);
        bladeSwitch[1] = sfx.load(R.raw.nxe_blade_switch_2);
        bladeSwitch[2] = sfx.load(R.raw.nxe_blade_switch_3);
        guide = new NxeGuide(ctx, guideActions(), view.face(), view::asset);
        root.addView(guide, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        intro = new IntroVideo(ctx, root, BOOT_VIDEO, VIDEO_TIMEOUT_MS, DISSOLVE_MS);
        rebuild();
        return root;
    }

    // ---------------------------------------------------------------- channels

    /** The apps, inputs and Live TV, sorted into the libraries. */
    private static final class Shelves {
        final List<Pane> games = new ArrayList<>(), video = new ArrayList<>(), music = new ArrayList<>(),
                apps = new ArrayList<>(), tv = new ArrayList<>();
    }

    private Shelves shelves() {
        Catalog cat = host.catalog();
        Shelves s = new Shelves();
        for (Catalog.App a : cat.apps) {
            if (host.hiddenApps().contains(a.pkg)) continue;
            switch (a.kind) {
                case GAME: s.games.add(appPane(a)); break;
                case VIDEO: s.video.add(appPane(a)); break;
                case MUSIC: s.music.add(appPane(a)); break;
                default: s.apps.add(appPane(a)); break;
            }
        }
        if (cat.liveTv != null) s.tv.add(green("Live TV", "video", () -> launch(cat.liveTv, cat.liveTvFallbackPkg, null)));
        for (Catalog.Input in : cat.inputs) {
            Pane p = green(in.title, in.game ? "controller" : "video", () -> launch(in.intent, null, null));
            (in.game ? s.games : s.tv).add(p);
        }
        return s;
    }

    private void rebuild() {
        Shelves s = shelves();
        shelves = s;
        List<Channel> l = new ArrayList<>();
        l.add(insideXbox());
        l.add(friends());
        WatchNext wn = host.watchNext();
        List<WatchNext.Item> queue = wn != null ? wn.all() : java.util.Collections.emptyList();
        if (!queue.isEmpty()) {
            // Dedicated 'Up Next' channel replaces Video Marketplace to avoid duplication
            l.add(upNextChannel(queue));
        } else {
            l.add(marketplace("video", "Video Marketplace", s.video));
        }
        l.add(marketplace("games", "Game Marketplace", s.games));
        l.add(myXbox(s));
        channels = l;
        view.setChannels(l, HOME);
    }

    private Channel upNextChannel(List<WatchNext.Item> queue) {
        Channel c = new Channel("upnext", "Up Next");
        for (WatchNext.Item item : queue) c.add(watchNextPane(item));
        return c;
    }

    private Pane watchNextPane(WatchNext.Item item) {
        Pane p = new Pane(Pane.Kind.ART, item.title);
        p.watchNext = item;
        p.icon = "video";
        String meta = item.appAndMeta();
        p.subtitle = meta.isEmpty() ? item.typeLabel() : meta;
        Intent intent = item.launchIntent(host.catalog());
        String pkg = item.packageName;
        p.action = () -> launch(intent, pkg, pkg);
        return p;
    }

    private Channel insideXbox() {
        Channel c = new Channel("inside", "Inside Xbox");
        c.add(dead("Spotlight", "marketplace").sub("Xbox LIVE"));
        c.add(dead("What's New", "recent"));
        c.add(dead("Xbox LIVE Arcade", "controller"));
        c.add(dead("Inside Xbox", "bag"));
        return c;
    }

    private Channel friends() {
        Channel c = new Channel("friends", "Friends");
        List<Gamer.Friend> all = Gamer.friends();
        c.add(dead("Friends", "friends").sub(all.isEmpty() ? Gamer.friendsOnline() + " Online"
                : Gamer.friendsOnline() + " of " + all.size() + " Online"));
        // each friend, those online first
        for (Gamer.Friend f : all) {
            Pane p = new Pane(Pane.Kind.FRIEND, f.tag).sub(f.presence);
            p.friend = f;
            p.dead = true;
            p.action = () -> notice(f.tag, f.presence);
            c.add(p);
        }
        c.add(dead("Messages", "mail").sub(Gamer.messages() + " New"));
        c.add(dead("Party", "party"));
        c.add(dead("Private Chat", "chat"));
        return c;
    }

    /** The installed apps of a kind, then the store. */
    private Channel marketplace(String id, String title, List<Pane> items) {
        Channel c = new Channel(id, title);
        for (Pane p : items) c.add(p);
        c.add(green("Explore " + title, "bag", this::openStore));
        return c;
    }

    private Channel myXbox(Shelves s) {
        Catalog cat = host.catalog();
        Channel c = new Channel(HOME, "My Xbox");
        Catalog.App last = lastPlayed(cat);
        c.add(green("Open Tray", "tray", last != null ? () -> launch(last.intent, null, last.pkg)
                : () -> notice("There's no disc in the tray.", "Play something to put it here."))
                .sub(last != null ? last.label : null));
        Pane card = new Pane(Pane.Kind.GAMER_CARD, "Disconnected").sub("Xbox LIVE");
        card.art = last != null ? last.icon : null;
        card.action = this::noLive;
        card.dead = true;
        c.add(card);
        Pane gameLib = green("Game Library", "controller", this::openGameLibrary);
        int nGames = s.games.size() + Gamer.games().size();
        c.add(gameLib.sub(nGames == 1 ? "1 game" : nGames + " games"));
        c.add(library("Video Library", "video", s.video));
        c.add(library("Music Library", "music", s.music));
        c.add(library("App Library", "myapps", s.apps));
        c.add(dead("Picture Library", "pin"));
        c.panes.get(c.panes.size() - 1).action = () -> notice("Picture Library isn't", "available on this TV.");
        c.add(library("Windows Media Center", "video", s.tv).sub("Live TV and inputs"));
        Pane settings = green("System Settings", "system", () -> openLibrary("System Settings", settingsPanes(cat)));
        c.add(settings.sub(s.games.size() + s.video.size() + s.music.size() + s.apps.size() + " apps"));
        return c;
    }

    /** A My Xbox pane that opens its apps as a channel of their own. */
    private Pane library(String title, String icon, List<Pane> items) {
        Pane p = green(title, icon, () -> {
            if (items.isEmpty()) notice("There's nothing in", title + " yet.");
            else openLibrary(title, items);
        });
        return p.sub(items.size() == 1 ? "1 item" : items.size() + " items");
    }

    /** Game Library: a shelf of game cases, what can be started on this TV first, then the Xbox 360 games played. */
    private void openGameLibrary() {
        List<Pane> l = new ArrayList<>(shelves.games);
        for (Pane p : l) if (p.type == null) p.type = p.kind == Pane.Kind.ART ? "Game" : "Game Console";
        l.addAll(gamePanes());
        if (l.isEmpty()) {
            notice("There's nothing in", "Game Library yet.");
            return;
        }
        openShelf("Game Library", "Game Library", "Your games, on this TV and on Xbox 360", l);
    }

    private void openShelf(String title, String heading, String subheading, List<Pane> panes) {
        Channel lib = new Channel("lib:" + title, title);
        lib.boxes = true;
        lib.heading = heading;
        lib.subheading = subheading;
        for (Pane p : panes) lib.add(p);
        sfx.play(libraryOpen);
        view.openLibrary(lib);
    }

    private void openLibrary(String title, List<Pane> panes) {
        Channel lib = new Channel("lib:" + title, title);
        for (Pane p : panes) lib.add(p);
        sfx.play(libraryOpen);
        view.openLibrary(lib);
    }

    private List<Pane> settingsPanes(Catalog cat) {
        List<Pane> l = new ArrayList<>();
        setting(l, "Display", cat.setting(Settings.ACTION_DISPLAY_SETTINGS, null));
        setting(l, "Audio", cat.setting(Settings.ACTION_SOUND_SETTINGS, ".SoundActivity"));
        setting(l, "Network Settings", cat.setting(Settings.ACTION_WIFI_SETTINGS, null));
        setting(l, "Storage", cat.setting(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, null));
        setting(l, "Language", cat.setting(Settings.ACTION_LOCALE_SETTINGS, null));
        setting(l, "Clock", cat.setting(Settings.ACTION_DATE_SETTINGS, null));
        setting(l, "Accessories", cat.setting(Settings.ACTION_BLUETOOTH_SETTINGS, null));
        setting(l, "Accessibility", cat.setting(Settings.ACTION_ACCESSIBILITY_SETTINGS, null));
        Intent update = cat.launchIntentFor("com.sony.dtv.systemupdate");
        setting(l, "System Update", update != null ? update : cat.setting(Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity"));
        setting(l, "All Settings", cat.setting(Settings.ACTION_SETTINGS, ".MainSettings"));
        for (String[] th : host.themes()) {
            String id = th[0];
            Pane t = green(th[1], "preferences", () -> host.switchTheme(id)).sub(id.equals(ID) ? "Current Theme" : "Theme");
            l.add(t);
        }
        l.add(green("App Sort", "preferences", () -> {
            if (view.inLibrary()) view.closeLibrary(channels);
            openLibrary("App Sort", sortPanes());
        }).sub(host.appSort().label));
        int n = host.hiddenApps().count();
        l.add(green("Hidden Apps", "privacy", () -> {
            if (host.hiddenApps().count() == 0) {
                notice("No apps are hidden.", null);
                return;
            }
            host.hiddenApps().showAll();
            rebuild();
            notice("Hidden apps are", "shown again.");
        }).sub(n == 0 ? "None" : String.valueOf(n)));
        return l;
    }

    private List<Pane> sortPanes() {
        List<Pane> l = new ArrayList<>();
        com.oso.gameconsolehome.core.AppHistory.SortMode cur = host.appSort();
        for (com.oso.gameconsolehome.core.AppHistory.SortMode m : com.oso.gameconsolehome.core.AppHistory.SortMode.values()) {
            l.add(green(m.label, "preferences", () -> {
                host.setAppSort(m);
                notice("App sort set to", m.label + ".");
            }).sub(m == cur ? "Current" : "Sort Order"));
        }
        return l;
    }

    private void setting(List<Pane> l, String title, Intent i) {
        if (i != null) l.add(green(title, "system", () -> launch(i, null, null)));
    }

    private Pane green(String title, String icon, Runnable action) {
        Pane p = new Pane(Pane.Kind.GREEN, title);
        p.icon = icon;
        p.action = action;
        return p;
    }

    private Pane dead(String title, String icon) {
        Pane p = green(title, icon, this::noLive);
        p.dead = true;
        return p;
    }

    private Pane appPane(Catalog.App a) {
        Pane p = new Pane(Pane.Kind.ART, a.label);
        p.art = a.banner != null ? a.banner : a.icon;
        p.pkg = a.pkg;
        p.removable = a.removable;
        WatchNext wn = host.watchNext();
        if (wn != null) {
            List<WatchNext.Item> q = wn.forPackage(a.pkg);
            if (!q.isEmpty()) p.subtitle = q.size() + " up next";
        }
        p.action = () -> launch(a.intent, null, a.pkg);
        return p;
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

    // ---------------------------------------------------------------- actions

    private void openStore() {
        Intent store = host.catalog().launchIntentFor(STORE);
        if (store != null) launch(store, STORE, null);
        else notice("Marketplace isn't", "available on this TV.");
    }

    private void noLive() { notice("Xbox LIVE isn't", "available on this TV."); }

    private void notice(String line1, String line2) { view.notify(line1, line2, false); }

    /** Y / X / Menu (or holding A) on an app: authentic 2008 NXE Details card with Up Next queue + actions. */
    private void options(Pane app) {
        if (app == null || app.pkg == null) return;
        String title = app.title;
        List<NxeView.DetailAction> actions = new ArrayList<>();
        actions.add(new NxeView.DetailAction("Open " + title, () -> {
            view.closeDetails(false);
            if (app.action != null) app.action.run();
        }));
        for (String choice : AppActions.choices(app.removable)) {
            actions.add(new NxeView.DetailAction(choice, () -> {
                view.closeDetails(false);
                AppActions.run(choice, app.pkg, title, host, new AppActions.Feedback() {
                    @Override public void say(String text) { notice(text, null); }

                    @Override public void changed() { view.post(NxeTheme.this::rebuild); }
                });
            }));
        }
        WatchNext wn = host.watchNext();
        List<WatchNext.Item> queue = wn != null ? wn.forPackage(app.pkg) : java.util.Collections.emptyList();
        sfx.play(libraryOpen);
        view.openDetails(app, actions, queue, item -> {
            view.closeDetails(false);
            launch(item.launchIntent(host.catalog()), item.packageName, item.packageName);
        });
    }

    /** Fade to black, then start it; apps go to the tray. */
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
        // back from an app: the tray and gamer card show what was played, the row coming in pane by pane
        if (fromApp) {
            rebuild();
            view.reveal();
        }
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
        Catalog.App last = lastPlayed(host.catalog());
        guide.setTray(last != null ? last.label : null, last != null ? last.icon : null);
        sfx.play(guideOpen);
        guide.open();
    }

    private NxeGuide.Actions guideActions() {
        return new NxeGuide.Actions() {
            private int next;

            @Override public void onMove() { sfx.move(); }

            @Override public void onTab() { sfx.play(bladeSwitch[next++ % bladeSwitch.length]); }

            @Override public void onClose() { sfx.play(guideClose); }

            @Override public void onSelect(String row) { guideRow(row); }
        };
    }

    /** Back on the dashboard's own channels, on one of them. */
    private void toChannel(String id) {
        if (view.inLibrary()) view.closeLibrary(channels);
        view.showChannel(id);
    }

    /** What each of the Guide's rows does here; Xbox LIVE's answer with a notification. */
    private void guideRow(String row) {
        Catalog cat = host.catalog();
        if (row.startsWith("Play ")) {
            Catalog.App last = lastPlayed(cat);
            sfx.select();
            guide.close();
            if (last != null) launch(last.intent, null, last.pkg);
            return;
        }
        switch (row) {
            case NxeGuide.DASHBOARD: sfx.select(); guide.close(); toChannel(HOME); return;
            case "Quick Launch": guideLibrary(row, recentPanes(cat)); return;
            case "Game Marketplace": sfx.select(); guide.close(); toChannel("games"); return;
            case "Video Marketplace": sfx.select(); guide.close(); toChannel("video"); return;
            case "My Games": guide.close(); toChannel(HOME); openGameLibrary(); return;
            case "Video Library": guideLibrary(row, shelves.video); return;
            case "Music Library": guideLibrary(row, shelves.music); return;
            case "Windows Media Center": guideLibrary(row, shelves.tv); return;
            case "Preferences": case "System Settings": guideLibrary("System Settings", settingsPanes(cat)); return;
            case "Disc in Tray": sfx.play(inactive); notice("There's no disc in the tray.", "Play something to put it here."); return;
            case "Picture Library": sfx.play(inactive); notice("Picture Library isn't", "available on this TV."); return;
            case "Family Settings": sfx.play(inactive); notice("Family Settings aren't", "available on this TV."); return;
            case "Turn Off Console": sfx.play(inactive); notice("Turn off the TV", "with your remote."); return;
            case NxeGuide.SIGN_OUT: sfx.play(inactive); notice("You can't sign out", "on this TV."); return;
            case "Achievements": {
                List<Pane> games = gamePanes();
                if (games.isEmpty()) {
                    sfx.play(inactive);
                    noLive();
                    return;
                }
                guide.close();
                toChannel(HOME);
                openShelf("Achievements", "Achievements", Gamer.achievements() + " unlocked, Gamerscore " + Gamer.score(), games);
                return;
            }
            default: sfx.play(inactive); noLive();
        }
    }

    /** Closes the Guide on My Xbox with a library open. */
    private void guideLibrary(String title, List<Pane> panes) {
        if (panes.isEmpty()) {
            sfx.play(inactive);
            notice("There's nothing in", title + " yet.");
            return;
        }
        guide.close();
        toChannel(HOME);
        openLibrary(title, panes);
    }

    /** The Xbox 360 games played, the most recent first, with their box art and achievement progress. */
    private List<Pane> gamePanes() {
        List<Pane> l = new ArrayList<>();
        for (Gamer.Game g : Gamer.games()) {
            Pane p = new Pane(Pane.Kind.ART, g.name).sub(g.progress());
            p.game = g;
            p.type = g.totalGamerscore > 0 && g.totalGamerscore <= 400 ? "Arcade Game" : "Xbox 360 Game";
            p.dead = true;
            p.action = () -> notice(g.name, g.achievements + " of " + g.totalAchievements + " achievements");
            l.add(p);
        }
        return l;
    }

    /** What was played last, most recent first. */
    private List<Pane> recentPanes(Catalog cat) {
        List<Pane> l = new ArrayList<>();
        for (String p : recentPkgs()) {
            Catalog.App a = cat.app(p);
            if (a != null && !host.hiddenApps().contains(p)) l.add(appPane(a));
        }
        return l;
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

    /** The startup video, then the dashboard fades up on My Xbox and the gamer signs in. Any key skips it. */
    @Override
    public void playIntro() {
        Log.i(TAG, "intro starts");
        introRunning = true;
        view.showChannel(HOME);
        view.curtain.set(1);
        view.invalidate();
        intro.play(new IntroVideo.Listener() {
            @Override public void onDissolve(boolean skipped) { view.curtain.set(1); }

            @Override public void onDone(boolean skipped) {
                view.curtain.to(0, 600, Tween.EASE);
                view.reveal();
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
