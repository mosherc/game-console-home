package com.oso.gameconsolehome.themes.blades;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HoverMusic;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.IntroVideo;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.xbox.Gamer;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Xbox 360, the 2005 "Blades" dashboard. Boot: the original startup video (2560 x 1440, 60 fps), then
 * the blades open as in youtube.com/watch?v=RUlH_f9GIJY. Sounds are the dashboard's own (dash.xex and
 * the ReLive skin), the font is Convection.
 */
public final class BladesTheme implements Theme {
    public static final String ID = "x360blades", TITLE = "Xbox 360 (Blades)";
    private static final String TAG = "BladesTheme";
    private static final String BOOT_VIDEO = "blades/boot.webm";
    /** Longest the boot video may hold the screen, should it never report its end. */
    private static final long VIDEO_TIMEOUT_MS = 11_000;
    private static final String LIVE_PITCH = "Games. Tournaments. Entertainment. All the rewards. Endless "
            + "possibilities. What are you waiting for?";

    // the blades' colours, from DashX360's BladeCenterHost
    private static final int MARKETPLACE = Color.rgb(222, 91, 15);
    // brighter than DashX360's (218, 151, 57), which looks dull on the TV; matched to captures of the console
    private static final int LIVE = Color.rgb(246, 164, 44);
    private static final int GAMES = Color.rgb(47, 178, 47);
    private static final int MEDIA = Color.rgb(37, 150, 220);
    // lighter than DashX360's (144, 91, 212): renders as the real System blade's lavender
    private static final int SYSTEM = Color.rgb(177, 140, 248);
    /**
     * Each band's lit colours (header top, middle, bottom; footer top, middle, bottom), measured from
     * captures of the console: every blade's background gradient differs, so its bands do too. Their
     * bodies' base colours are set from the same captures (the median over the open body).
     */
    private static final int[] LIVE_BANDS = {Color.rgb(149, 116, 87), Color.rgb(204, 149, 94), Color.rgb(216, 146, 70),
            Color.rgb(255, 194, 77), Color.rgb(254, 186, 86), Color.rgb(203, 149, 79)};
    private static final int[] GAMES_BANDS = {Color.rgb(110, 151, 110), Color.rgb(96, 149, 91), Color.rgb(76, 149, 67),
            Color.rgb(66, 150, 56), Color.rgb(89, 163, 75), Color.rgb(103, 166, 88)};
    /** Marketplace and Media: measured from the colour swatches in the Xbox 360 Design Style Guide (pp. 26, 27). */
    private static final int[] MARKETPLACE_BANDS = {Color.rgb(183, 132, 102), Color.rgb(182, 124, 86), Color.rgb(181, 113, 67),
            Color.rgb(191, 98, 65), Color.rgb(205, 106, 78), Color.rgb(210, 105, 83)};
    private static final int[] MEDIA_BANDS = {Color.rgb(106, 120, 158), Color.rgb(93, 116, 158), Color.rgb(79, 116, 165),
            Color.rgb(78, 137, 206), Color.rgb(84, 129, 195), Color.rgb(91, 126, 197)};
    private static final int[] SYSTEM_BANDS = {Color.rgb(159, 133, 189), Color.rgb(150, 122, 186), Color.rgb(147, 112, 192),
            Color.rgb(113, 95, 145), Color.rgb(124, 111, 149), Color.rgb(129, 122, 144)};
    /** The video dissolves into the closed shutters over this long, then they open. */
    private static final long DISSOLVE_MS = 450;

    private Host host;
    private Context ctx;
    private final Map<String, Bitmap> consoleArt = new HashMap<>();
    private SharedPreferences prefs;
    private FrameLayout root;
    private BladesView view;
    private Sfx sfx;
    private HoverMusic music;
    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private int[] switchSounds;
    private int land, openSound, closeSound, notifySound, guideOpen, guideClose;
    private BladesGuide guide;
    private boolean shown, introRunning, launching;

    private IntroVideo intro;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        ctx = h.context();
        prefs = ctx.getSharedPreferences("blades", Context.MODE_PRIVATE);
        root = new FrameLayout(ctx);
        root.setBackgroundColor(Color.BLACK);
        intro = new IntroVideo(ctx, root, BOOT_VIDEO, VIDEO_TIMEOUT_MS, DISSOLVE_MS);
        sfx = new Sfx(ctx, R.raw.blades_focus, R.raw.blades_select, R.raw.blades_back, 0);
        switchSounds = new int[] {sfx.load(R.raw.blades_switch_1), sfx.load(R.raw.blades_switch_2),
                sfx.load(R.raw.blades_switch_3), sfx.load(R.raw.blades_switch_4)};
        land = sfx.load(R.raw.blades_land);
        openSound = sfx.load(R.raw.blades_open);
        closeSound = sfx.load(R.raw.blades_close);
        notifySound = sfx.load(R.raw.blades_notify);
        music = new HoverMusic(ctx);
        view = new BladesView(ctx, new BladesView.Listener() {
            @Override public void onMove() { sfx.move(); }

            // each pair of neighbouring blades has its own pitch: Marketplace to Xbox LIVE is the first,
            // Media to System the fourth (as DashX360 picks them)
            @Override public void onSwitch(int from, int to) {
                sfx.play(switchSounds[Math.max(0, Math.min(switchSounds.length - 1, Math.min(from, to)))]);
            }

            @Override public void onNotify() { sfx.play(notifySound); }

            @Override public void onLand() { sfx.play(land); }

            @Override public void onSelect(Blade.Row row) {
                sfx.select();
                if (row.action != null) row.action.run();
            }

            @Override public void onOpenPage() { sfx.play(openSound); }

            @Override public void onClosePage() { sfx.play(closeSound); }

            @Override public Blade.Row onOptions(Blade.Row row) { return optionsFor(row); }
        });
        root.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        guide = new BladesGuide(ctx, guideActions(), view.typeface);
        root.addView(guide, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        guideOpen = sfx.load(R.raw.blades_guide_open);
        guideClose = sfx.load(R.raw.blades_guide_close);
        rebuild();
        return root;
    }

    // ---------------------------------------------------------------- blades

    private void rebuild() {
        Catalog cat = host.catalog();
        List<Blade> blades = new ArrayList<>();

        Blade market = new Blade("marketplace", "Marketplace", MARKETPLACE);
        market.bandTones = MARKETPLACE_BANDS;
        market.bodyColor = Color.rgb(226, 140, 74);
        market.logo = Blade.Logo.MARKETPLACE;
        Intent store = cat.launchIntentFor("com.android.vending");
        if (store != null) {
            market.rows.add(row("Google Play Store", "mkt_store.png",
                    "Download new apps and games for your TV.", () -> launch(store, "com.android.vending")));
        }
        market.rows.add(row("Internet Browser", "ico_32x_network.png", "Browse the web.",
                () -> launch(new Intent(ctx, BrowserActivity.class), null)));
        market.rows.add(row("Internet Search", "ico_32x_zoom.png", "Search the web with Google.",
                () -> launch(new Intent(ctx, BrowserActivity.class).setData(Uri.parse("https://www.google.com/")), null)));
        blades.add(market);

        Blade live = new Blade("live", "Xbox LIVE", LIVE);
        live.bandTones = LIVE_BANDS;
        live.bodyColor = Color.rgb(224, 174, 68);
        live.card = gamerCard();
        live.selected = -1;
        live.logo = Blade.Logo.LIVE;
        live.liveTile = true;
        live.rows.add(row("Messages", "live_mail.png", LIVE_PITCH, this::noLive));
        live.rows.add(friendsRow());
        live.rows.add(row("Chat and IM", "live_chat.png", LIVE_PITCH, this::noLive));
        blades.add(live);

        Blade games = new Blade("games", "Games", GAMES);
        games.bandTones = GAMES_BANDS;
        games.bodyColor = Color.rgb(77, 176, 68);
        games.card = gamerCard();
        games.selected = -1;
        games.logo = Blade.Logo.XBOX360;
        // what can be started here (consoles on the TV's inputs, Android games): in Games Library's My Games
        List<Blade.Row> playable = new ArrayList<>();
        Blade media = new Blade("media", "Media", MEDIA);
        media.bandTones = MEDIA_BANDS;
        media.bodyColor = Color.rgb(84, 140, 210);
        Blade.Row watchNextRow = watchNextMediaRow(cat);
        if (watchNextRow != null) media.rows.add(watchNextRow);
        if (cat.liveTv != null) {
            Intent tv = cat.liveTv;
            String fb = cat.liveTvFallbackPkg;
            media.rows.add(row("Live TV", "ico_32x_IPTV.png", "Watch live TV.", () -> launch(tv, fb)));
        }
        for (Catalog.Input in : cat.inputs) {
            Intent i = in.intent;
            Blade.Row r = row(in.title, in.game ? "ico_32x_Controller.png" : "ico_32x_HD.png",
                    in.portLabel + ".\nSwitch the TV to " + in.title + ".", () -> launch(i, null));
            if (in.console != null) {
                r.art = consoleArt(in.console);
                String track = "xmb/music/" + in.console + "_home.m4a";
                if (HoverMusic.exists(ctx, track)) r.music = track;
            }
            if (in.game) {
                pinnable(r, "input:" + in.id);
                r.kind = "Game Console";
                playable.add(r);
            } else {
                media.rows.add(r);
            }
        }
        // apps: games to Games; video, then music, then the rest to Media
        List<Blade.Row> video = new ArrayList<>(), audio = new ArrayList<>(), other = new ArrayList<>();
        for (Catalog.App a : cat.apps) {
            if (host.hiddenApps().contains(a.pkg)) continue;
            Blade.Row r = appRow(a);
            switch (a.kind) {
                case GAME:
                    pinnable(r, "app:" + a.pkg);
                    r.kind = "Game";
                    playable.add(r);
                    break;
                case VIDEO: video.add(r); break;
                case MUSIC: audio.add(r); break;
                default: other.add(r); break;
            }
        }
        media.rows.addAll(video);
        media.rows.addAll(audio);
        media.rows.addAll(other);
        blades.add(games);
        blades.add(media);
        blades.add(systemBlade(cat));
        // the Open Tray bar, on the blades that have it: holds the last game played, like a disc in the drive
        // as the console's Games blade: Games Library, Achievements, Played Games
        games.rows.add(gamesLibraryRow(playable));
        games.rows.add(achievementsRow());
        games.rows.add(playedGamesRow());
        Blade.Row inTray = trayRow(playable);
        live.tray = inTray;
        games.tray = inTray;
        media.tray = inTray;

        String start = prefs.getString("blade", "games");
        int idx = 0;
        for (int i = 0; i < blades.size(); i++) if (blades.get(i).id.equals(start)) idx = i;
        view.setBlades(blades, idx);
    }

    /** Launching this row puts it in the tray. */
    private void pinnable(Blade.Row r, String key) {
        Runnable start = r.action;
        r.trayKey = key;
        r.action = () -> {
            prefs.edit().putString("tray", key).apply();
            start.run();
        };
    }

    private Blade.Row trayRow(List<Blade.Row> playable) {
        String key = prefs.getString("tray", null);
        for (Blade.Row r : playable) {
            if (key != null && key.equals(r.trayKey)) {
                Blade.Row t = new Blade.Row(r.title, null, "Play " + r.title + ".");
                t.action = r.action;
                return t;
            }
        }
        Blade.Row open = new Blade.Row("Open Tray", null, "Games you play show up here, ready to start again.");
        open.action = () -> notice("There's no disc in the tray.", "Play a game to put it here.");
        return open;
    }

    private Blade systemBlade(Catalog cat) {
        Blade s = new Blade("system", "System", SYSTEM);
        s.bandTones = SYSTEM_BANDS;
        s.bodyColor = Color.rgb(165, 127, 236);
        Blade.Row console = new Blade.Row("Console Settings", "sys_console.png",
                "Edit your TV's system settings, including:\n\n• Display\n• Audio\n• Language\n• Clock\n• and more");
        console.children = new ArrayList<>();
        addSetting(console.children, "Display", "Change your TV's picture and screen settings.", cat.setting(Settings.ACTION_DISPLAY_SETTINGS, null));
        addSetting(console.children, "Audio", "Change your TV's sound output and sound effect settings.", cat.setting(Settings.ACTION_SOUND_SETTINGS, ".SoundActivity"));
        addSetting(console.children, "Language", "Choose the language your TV uses.", cat.setting(Settings.ACTION_LOCALE_SETTINGS, null));
        addSetting(console.children, "Clock", "Set the date, time and time zone.", cat.setting(Settings.ACTION_DATE_SETTINGS, null));
        addSetting(console.children, "Accessibility", "Captions, text size and other accessibility settings.", cat.setting(Settings.ACTION_ACCESSIBILITY_SETTINGS, null));
        addSetting(console.children, "Apps", "See and manage the apps on your TV.", cat.setting(Settings.ACTION_APPLICATION_SETTINGS, ".AppsActivity"));
        addSetting(console.children, "System Info", "View your TV's system information.", cat.setting(Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity"));
        addSetting(console.children, "All Settings", "Open the TV's full settings.", cat.setting(Settings.ACTION_SETTINGS, ".MainSettings"));
        s.rows.add(console);

        addSetting(s.rows, "Memory", "sys_memory.png", "See how much storage your TV has, and what's using it.",
                cat.setting(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, null));
        addSetting(s.rows, "Network Settings", "sys_network.png", "Set up and test your network connection.",
                cat.setting(Settings.ACTION_WIFI_SETTINGS, null));
        addSetting(s.rows, "Accessories", "ico_32x_Controller.png", "Connect controllers, remotes and other Bluetooth accessories.",
                cat.setting(Settings.ACTION_BLUETOOTH_SETTINGS, null));

        Blade.Row themes = new Blade.Row("Themes", "ico_32x_Profiles.png",
                "Choose how your home screen looks. The theme changes every time the TV turns on; a theme picked here lasts until the TV turns off.");
        themes.value = this::title;
        themes.children = new ArrayList<>();
        for (String[] t : host.themes()) {
            String id = t[0];
            Blade.Row r = new Blade.Row(t[1], null, id.equals(ID) ? "The theme you're using. Pick it to start it again." : "Switch to this theme until the TV turns off.");
            r.value = () -> id.equals(ID) ? "Current" : null;
            r.action = () -> host.switchTheme(id);
            themes.children.add(r);
        }
        s.rows.add(themes);

        Blade.Row sort = new Blade.Row("App Sort", "ico_32x_systemSet.png",
                "Choose how apps and games are ordered across every console theme.");
        sort.value = () -> host.appSort().label;
        sort.children = new ArrayList<>();
        for (AppHistory.SortMode m : AppHistory.SortMode.values()) {
            String desc = m == AppHistory.SortMode.LAST_OPENED
                    ? "Show apps you opened most recently first."
                    : m == AppHistory.SortMode.MOST_OPENED
                    ? "Show apps you open most often first."
                    : "Sort apps alphabetically from A to Z.";
            Blade.Row r = new Blade.Row(m.label, null, desc);
            r.value = () -> host.appSort() == m ? "Current" : null;
            r.action = () -> {
                host.setAppSort(m);
                notice("App sort set to " + m.label + ".", null);
            };
            sort.children.add(r);
        }
        s.rows.add(sort);

        Blade.Row hidden = new Blade.Row("Hidden Apps", "ico_32x_systemSet.png", "Show the apps you hid from Home again.");
        hidden.value = () -> {
            int n = host.hiddenApps().count();
            return n == 0 ? "None" : String.valueOf(n);
        };
        hidden.action = () -> {
            if (host.hiddenApps().count() == 0) return;
            host.hiddenApps().showAll();
            rebuild();
            notice("Hidden apps are shown again.", null);
        };
        s.rows.add(hidden);

        Intent update = cat.launchIntentFor("com.sony.dtv.systemupdate");
        if (update == null) update = cat.setting(Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity");
        addSetting(s.rows, "System Update", "ico_32x_SystemItems.png", "Check for TV software updates.", update);
        return s;
    }

    private void addSetting(List<Blade.Row> list, String title, String desc, Intent i) {
        addSetting(list, title, null, desc, i);
    }

    private void addSetting(List<Blade.Row> list, String title, String icon, String desc, Intent i) {
        if (i == null) return;
        list.add(row(title, icon, desc, () -> launch(i, null)));
    }

    private Blade.Row watchNextMediaRow(Catalog cat) {
        WatchNext wn = host.watchNext();
        if (wn == null || wn.isEmpty()) return null;
        List<WatchNext.Item> queue = wn.all();
        WatchNext.Item top = queue.get(0);
        StringBuilder desc = new StringBuilder();
        desc.append("Up Next: ").append(top.title);
        String meta = top.appAndMeta();
        if (!meta.isEmpty()) desc.append("\n").append(meta);
        if (queue.size() > 1) {
            desc.append("\nAlso queued:");
            int lim = Math.min(3, queue.size());
            for (int i = 1; i < lim; i++) {
                WatchNext.Item it = queue.get(i);
                desc.append("\n• ").append(it.title);
                if (!it.appLabel.isEmpty()) desc.append(" (").append(it.appLabel).append(")");
            }
        }
        Blade.Row r = new Blade.Row("Watch Next", "ico_32x_IPTV.png", desc.toString());
        r.value = () -> queue.size() + " queued";
        r.artSource = () -> wn.art(top);
        List<Blade.Row> allRows = new ArrayList<>();
        Map<String, List<Blade.Row>> perApp = new LinkedHashMap<>();
        for (WatchNext.Item item : queue) {
            Blade.Row wr = watchNextItemRow(item, wn, cat);
            allRows.add(wr);
            String appName = item.appLabel.isEmpty() ? "Other" : item.appLabel;
            perApp.computeIfAbsent(appName, k -> new ArrayList<>()).add(wr);
        }
        List<String> tabNames = new ArrayList<>();
        List<List<Blade.Row>> tabRows = new ArrayList<>();
        tabNames.add("All Apps");
        tabRows.add(allRows);
        for (Map.Entry<String, List<Blade.Row>> e : perApp.entrySet()) {
            if (tabNames.size() >= 6) break;
            tabNames.add(e.getKey());
            tabRows.add(e.getValue());
        }
        if (tabNames.size() > 1) {
            r.tabNames = tabNames;
            r.tabRows = tabRows;
        } else {
            r.children = allRows;
        }
        return r;
    }

    private Blade.Row watchNextItemRow(WatchNext.Item item, WatchNext wn, Catalog cat) {
        StringBuilder desc = new StringBuilder();
        String meta = item.appAndMeta();
        if (!meta.isEmpty()) desc.append(meta);
        if (!item.description.isEmpty()) {
            if (desc.length() > 0) desc.append("\n\n");
            desc.append(item.description);
        }
        if (desc.length() == 0) desc.append("Press A to resume in ").append(item.appLabel).append(".");
        Blade.Row wr = new Blade.Row(item.title, "ico_32x_IPTV.png", desc.toString());
        wr.kind = item.appLabel.isEmpty() ? item.typeLabel() : (item.typeLabel() + " · " + item.appLabel);
        String right = item.timeLeft();
        if (right.isEmpty()) right = item.appLabel;
        String finalRight = right;
        if (!finalRight.isEmpty()) wr.value = () -> finalRight;
        wr.artSource = () -> wn.art(item);
        Intent intent = item.launchIntent(cat);
        String pkg = item.packageName;
        wr.action = () -> launch(intent, pkg);
        return wr;
    }

    private Blade.Row appRow(Catalog.App a) {
        WatchNext wn = host.watchNext();
        List<WatchNext.Item> q = wn != null ? wn.forPackage(a.pkg) : java.util.Collections.emptyList();
        String desc;
        if (!q.isEmpty()) {
            StringBuilder sb = new StringBuilder("Up Next:");
            int lim = Math.min(3, q.size());
            for (int i = 0; i < lim; i++) {
                WatchNext.Item it = q.get(i);
                sb.append("\n• ").append(it.title);
                String left = it.timeLeft();
                if (!left.isEmpty()) sb.append(" (").append(left).append(")");
            }
            desc = sb.toString();
        } else {
            desc = "Press A to start " + a.label + ".";
        }
        Blade.Row r = new Blade.Row(a.label, null, desc);
        r.art = a.banner != null ? a.banner : a.icon;
        r.pkg = a.pkg;
        r.removable = a.removable;
        r.hasUpNext = !q.isEmpty();
        if (!q.isEmpty()) {
            int n = q.size();
            r.value = () -> n + " up next";
        }
        Intent i = a.intent;
        r.action = () -> launch(i, null);
        return r;
    }

    private static Blade.Row row(String title, String icon, String desc, Runnable action) {
        Blade.Row r = new Blade.Row(title, icon, desc);
        r.action = action;
        return r;
    }

    /** The PlayStation theme's console silhouettes, for the art slot. */
    private Bitmap consoleArt(String console) {
        if (!"ps4".equals(console) && !"ps5".equals(console)) return null;
        return consoleArt.computeIfAbsent(console, name -> {
            try (InputStream in = ctx.getAssets().open("xmb/icons/icon_" + name + ".png")) {
                return BitmapFactory.decodeStream(in);
            } catch (IOException e) {
                return null;
            }
        });
    }

    private void noLive() { notice("Xbox LIVE isn't", "available on this TV."); }

    /** An Xbox 360-style notification at the bottom of the screen. */
    private void notice(String line1, String line2) { view.notify(line1, line2, false); }

    /** X (Menu on a remote, or holding A) on an app: Resume queued shows, Information, Delete, Hide. */
    private Blade.Row optionsFor(Blade.Row r) {
        if (r.pkg == null) return null;
        Blade.Row o = new Blade.Row(r.title, null, null);
        o.children = new ArrayList<>();
        WatchNext wn = host.watchNext();
        if (wn != null) {
            List<WatchNext.Item> q = wn.forPackage(r.pkg);
            int lim = Math.min(4, q.size());
            for (int i = 0; i < lim; i++) {
                o.children.add(watchNextItemRow(q.get(i), wn, host.catalog()));
            }
        }
        for (String choice : AppActions.choices(r.removable)) {
            String desc = choice.equals(AppActions.INFO) ? "See this app's storage, permissions and notifications."
                    : choice.equals(AppActions.DELETE) ? "Uninstall " + r.title + " from your TV."
                    : "Remove " + r.title + " from Home. System > Hidden Apps shows it again.";
            o.children.add(row(choice, null, desc, () -> AppActions.run(choice, r.pkg, r.title, host, new AppActions.Feedback() {
                @Override public void say(String text) { notice(text, null); }

                @Override public void changed() { view.post(BladesTheme.this::rebuild); }
            })));
        }
        return o;
    }

    // ---------------------------------------------------------------- launching

    /** Fade to black, then start it. */
    private void launch(Intent i, String fallbackPkg) {
        if (launching) return;
        launching = true;
        music.stop(false);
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
        if (!fromApp) view.reset();
        view.invalidate();
        main.removeCallbacks(tick);
        main.post(tick);
    }

    @Override
    public void onHidden() {
        shown = false;
        main.removeCallbacks(tick);
        music.stop(true);
        if (introRunning) {
            intro.stop();
            introRunning = false;
            view.playOpen();
        }
        String id = view.currentId();
        if (id != null) prefs.edit().putString("blade", id).apply();
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        intro.stop();
        sfx.release();
        music.stop(true);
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

    // ---------------------------------------------------------------- the guide

    private void openGuide() {
        idle.reset();
        view.curtain.to(0, 200, new LinearInterpolator());
        music.stop(false);
        sfx.play(guideOpen);
        guide.open();
    }

    /** Friends: the real ones, those online first, each with their picture; Xbox LIVE's answer without a profile. */
    private Blade.Row friendsRow() {
        java.util.List<Gamer.Friend> all = Gamer.friends();
        if (all.isEmpty()) return row("Friends", "live_friends.png", LIVE_PITCH, this::noLive);
        Blade.Row r = row("Friends", "live_friends.png", Gamer.friendsOnline() + " of " + all.size() + " friends online.", null);
        r.children = new ArrayList<>();
        for (Gamer.Friend f : all) {
            Blade.Row fr = row(f.tag, "ico_32x_Friend.png", f.presence + "\nGamerscore " + f.score, () -> notice(f.tag, f.presence));
            fr.artSource = f::picture;
            r.children.add(fr);
        }
        return r;
    }

    /** Games Library, as the console's: My Games, the last game played, friends playing, the store, downloads. */
    private Blade.Row gamesLibraryRow(List<Blade.Row> playable) {
        List<Gamer.Game> real = Gamer.games();
        Blade.Row lib = row("Games Library", "games_library.png", "Your games, and the games your friends are playing.", null);
        lib.children = new ArrayList<>();

        Blade.Row mine = row("My Games", "games_played.png", "All your games: on this TV, and on Xbox 360.", null);
        int count = playable.size() + real.size();
        mine.value = () -> String.valueOf(count);
        // the console's tabs, wrapping round; what can be started here leads All Games
        List<Blade.Row> all = new ArrayList<>(playable), arcade = new ArrayList<>(), recent = new ArrayList<>();
        List<Gamer.Game> byName = new ArrayList<>(real);
        byName.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
        for (Gamer.Game g : byName) {
            all.add(gameRow(g, null));
            // Xbox LIVE Arcade games had 200 (later 400) Gamerscore to earn
            if (g.totalGamerscore > 0 && g.totalGamerscore <= 400) arcade.add(gameRow(g, null));
        }
        for (Gamer.Game g : real) recent.add(gameRow(g, null));
        mine.tabNames = java.util.Arrays.asList("All Games", "Arcade", "Demos", "Recently Downloaded", "Recently Played");
        mine.tabRows = java.util.Arrays.asList(all, arcade, new ArrayList<>(), new ArrayList<>(playable), recent);
        lib.children.add(mine);

        if (!real.isEmpty()) {
            Gamer.Game g = real.get(0);
            Blade.Row last = gameRow(g, () -> "Last Played Game");
            lib.children.add(last);
        }

        Blade.Row playing = row("Friends Playing Now", "live_friends.png", "Friends online and in a game.", null);
        List<Blade.Row> inGame = new ArrayList<>();
        for (Gamer.Friend f : Gamer.friends()) {
            if (!f.online || f.presence.isEmpty() || "Online".equalsIgnoreCase(f.presence)) continue;
            Blade.Row fr = row(f.tag, "ico_32x_Friend.png", f.presence, () -> notice(f.tag, f.presence));
            fr.artSource = f::picture;
            inGame.add(fr);
        }
        if (inGame.isEmpty()) playing.action = () -> notice("None of your friends", "are playing right now.");
        else playing.children = inGame;
        lib.children.add(playing);

        lib.children.add(row("Game Store", "mkt_store.png", "Get games for your TV.", this::openStore));
        Blade.Row auto = row("Auto Downloads", "mkt_downloads.png", "Download demos and trailers automatically.",
                () -> notice("Auto Downloads", "aren't available on this TV."));
        auto.value = () -> "Off";
        lib.children.add(auto);
        return lib;
    }

    /** Achievements: every Xbox 360 game played, the most recent first, with achievements earned of all. */
    private Blade.Row achievementsRow() {
        Blade.Row r = row("Achievements", "games_achievements.png",
                Gamer.achievements() + " achievements unlocked.\nGamerscore " + Gamer.score() + ".", null);
        List<Blade.Row> rows = new ArrayList<>();
        for (Gamer.Game g : Gamer.games()) rows.add(gameRow(g, () -> g.achievements + "/" + g.totalAchievements));
        if (rows.isEmpty()) r.action = this::noLive;
        else r.children = rows;
        return r;
    }

    /** Played Games: the same games, with the Gamerscore earned in each. */
    private Blade.Row playedGamesRow() {
        Blade.Row r = row("Played Games", "games_played.png", "Games you've played on Xbox 360.", null);
        List<Blade.Row> rows = new ArrayList<>();
        for (Gamer.Game g : Gamer.games()) rows.add(gameRow(g, () -> g.gamerscore + "/" + g.totalGamerscore));
        if (rows.isEmpty()) r.action = this::noLive;
        else r.children = rows;
        return r;
    }

    /** A real Xbox 360 game: its box art at the row's left, its achievements in the panel. */
    private Blade.Row gameRow(Gamer.Game g, java.util.function.Supplier<String> value) {
        Blade.Row r = row(g.name, null, null, () -> notice(g.name, g.achievements + " of " + g.totalAchievements + " achievements"));
        r.game = g;
        r.kind = g.totalGamerscore > 0 && g.totalGamerscore <= 400 ? "Arcade Game" : "Xbox 360 Game";
        r.artSource = g::art;
        r.value = value;
        return r;
    }

    private void openStore() {
        Intent store = host.catalog().launchIntentFor("com.android.vending");
        if (store != null) launch(store, "com.android.vending");
        else notice("The Game Store isn't", "available on this TV.");
    }

    /** The gamer card, as a stop above a blade's rows: A on it opens the Guide, as the console's did. */
    private Blade.Row gamerCard() {
        String bio = Gamer.bio().isEmpty() ? "Your gamer card." : Gamer.bio();
        Blade.Row r = new Blade.Row(Gamer.tag(), null, bio + "\nPress A to open the Xbox Guide.");
        r.action = this::openGuide;
        return r;
    }

    private BladesGuide.Actions guideActions() {
        return new BladesGuide.Actions() {
            @Override public void onFocus() { sfx.move(); }

            @Override public void community(String which) {
                sfx.select();
                noLive();
            }

            @Override public void personalSettings() {
                sfx.select();
                guide.close();
                launch(new Intent(Settings.ACTION_SETTINGS), null);
            }

            @Override public void media(int keyCode) {
                sfx.select();
                android.media.AudioManager am = ctx.getSystemService(android.media.AudioManager.class);
                if (am == null) return;
                if (keyCode == BladesGuide.VOLUME) {
                    am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_SAME,
                            android.media.AudioManager.FLAG_SHOW_UI);
                } else if (keyCode == BladesGuide.SHUFFLE) {
                    notice("Shuffle is set in", "the app that's playing.");
                } else {
                    // to whatever app is playing, as the remote's own media keys would
                    long t = android.os.SystemClock.uptimeMillis();
                    am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, keyCode, 0));
                    am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, keyCode, 0));
                }
            }

            @Override public void selectMusic() {
                sfx.select();
                for (Catalog.App a : host.catalog().apps) {
                    if (a.kind == Catalog.Kind.MUSIC && !host.hiddenApps().contains(a.pkg)) {
                        guide.close();
                        launch(a.intent, null);
                        return;
                    }
                }
                notice("No music app", "is installed.");
            }

            @Override public void dashboard() {
                sfx.select();
                guide.close();
                view.reset();
            }

            @Override public void closing() { sfx.play(guideClose); }
        };
    }

    /** Music for the row the menu rests on, and the screen saver. */
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!shown) return;
            Blade.Row f = introRunning || launching || idle.dimmed() || guide.isOpen() ? null : view.focused();
            music.follow(f, f != null ? f.music : null);
            if (!introRunning && !launching && idle.tick()) {
                view.curtain.to(0.7f, 2000, new LinearInterpolator());
                view.invalidate();
            }
            main.postDelayed(this, 100);
        }
    };

    // ---------------------------------------------------------------- the boot

    /**
     * The startup video; it dissolves into the green glow between the closed shutters (the colour it
     * ends on), then the shutters part onto Xbox LIVE. Any key skips the video. The black curtain stays
     * up behind the video until it ends: the closed shutters must not show before its first frame.
     */
    @Override
    public void playIntro() {
        Log.i(TAG, "intro starts");
        introRunning = true;
        music.stop(true);
        view.reset();
        view.showBlade("live");
        view.holdClosed();
        view.curtain.set(1);
        view.invalidate();
        intro.play(new IntroVideo.Listener() {
            @Override public void onDissolve(boolean skipped) {
                view.curtain.set(0);
                view.holdClosed();
            }

            @Override public void onDone(boolean skipped) {
                if (!shown && !introRunning) return;
                view.playOpen();
                sfx.play(closeSound);
                main.postDelayed(() -> {
                    introRunning = false;
                    idle.reset();
                }, BladesView.OPEN_MS);
                main.postDelayed(() -> {
                    if (!shown) return;
                    view.notify(Gamer.tag(), "signed in", true);
                }, BladesView.OPEN_MS + 300);
            }
        });
    }
}
