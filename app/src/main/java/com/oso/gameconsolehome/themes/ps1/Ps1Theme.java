package com.oso.gameconsolehome.themes.ps1;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.Crt;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.Music;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;

import android.provider.Settings;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * PlayStation: the console's boot, then Gran Turismo (1997) as the menu. The TV's apps, inputs and settings
 * take the places of GT1's screens: Quick Arcade opens apps fast, the Gran Turismo mode city map holds the
 * rest.
 */
public final class Ps1Theme implements Theme {
    public static final String ID = "ps1", TITLE = "PlayStation";
    /** How many dealers the city map has. */
    static final int DEALERS = 10;

    private Host host;
    private Ps1View view;
    private Crt crt;
    private Sfx sfx;
    private Music music;
    private LaunchHistory history;
    private final Ps1Data data = new Ps1Data();
    private final int[] sounds = new int[7];
    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown, inIntro, launching;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        Context c = h.context();
        sfx = new Sfx(c, R.raw.gt_cursor, R.raw.gt_confirm, R.raw.gt_back, R.raw.ps1_boot);
        sounds[Page.MAP_CURSOR] = sfx.load(R.raw.gt_map_cursor);
        sounds[Page.BUY] = sfx.load(R.raw.gt_buy);
        sounds[Page.START] = sfx.load(R.raw.gt_start);
        sounds[Page.START_TEST] = sfx.load(R.raw.gt_start_test);
        music = new Music(c);
        history = new LaunchHistory(c);
        data.history = history;
        view = new Ps1View(c, new Ps1View.Listener() {
            @Override public void introDone() { endIntro(); }

            @Override public void rows(int rows) { if (crt != null) crt.setRows(rows); }

            @Override public void sound(int which) { playSound(which); }

            @Override public void music(int res) { music.play(res); }

            @Override public void launch(Intent intent, String fallbackPkg) { Ps1Theme.this.launch(intent, fallbackPkg); }

            @Override public void place(int which) { cityMap.place(which); }

            @Override public String[] actions(App app) { return AppActions.choices(app.removable); }

            @Override public void act(String verb, App app) { AppActions.run(verb, app.pkg, app.label, host, feedback); }
        }, data);
        view.setRoot(new TitlePage(view, this::chose));
        rebuild();
        crt = new Crt(c, view, Ps1View.GAME_ROWS);
        crt.setScanlines(options.scanlines());
        music.setEnabled(options.music());
        return crt;
    }

    private void playSound(int which) {
        switch (which) {
            case Page.CURSOR: sfx.move(); break;
            case Page.CONFIRM: sfx.select(); break;
            case Page.BACK: sfx.back(); break;
            default: sfx.play(sounds[which]); break;
        }
    }

    /** The title's choice. */
    private void chose(int entry) {
        if (entry == TitlePage.QUICK_ARCADE) view.go(new ArcadePage(view));
        else if (entry == TitlePage.GRAN_TURISMO) view.go(new MapPage(view, cityMap));
        else if (entry == TitlePage.REPLAY_THEATER) liveTv();
        else view.go(new OptionPage(view, options));
    }

    private void liveTv() {
        if (data.liveTv != null) launch(data.liveTv, data.liveTvFallbackPkg);
        else host.toast("There's no Live TV on this TV.");
    }

    /** What the city map's places open. */
    private final MapPage.Opener cityMap = new MapPage.Opener() {
        @Override public void dealer(Ps1Model.Maker m, int music) { view.go(new DealerPage(view, m, music)); }

        @Override
        public void place(int which) {
            switch (which) {
                case MapPage.EXIT: view.home(); break;
                case MapPage.MAP: view.backTo(MapPage.class); break;
                case MapPage.HOME: view.go(new HomePage(view, home)); break;
                case MapPage.GO_RACE: view.go(new GoRacePage(view, goRace)); break;
                case MapPage.LICENSE: view.go(new LicensePage(view, license)); break;
                case MapPage.MACHINE_TEST: view.go(new MachineTestPage(view)); break;
                case MapPage.CAR_WASH: view.go(new CarWashPage(view)); break;
                case MapPage.VIDEO_SHOP: openVideoShop(); break;
                case MapPage.LOAD_SAVE: home.open(HomePage.LOAD_SAVE); break;
                default: break;
            }
        }
    };

    private void openVideoShop() {
        WatchNext wn = host.watchNext();
        List<ListPage.Row> rows = new ArrayList<>();
        if (wn != null) {
            for (WatchNext.Item item : wn.all()) {
                rows.add(ListPage.row(item.title, item.appAndMeta(),
                        () -> launch(item.launchIntent(host.catalog()), item.packageName)));
            }
        }
        view.go(new ListPage(view, "VIDEO SHOP", "UP NEXT", "UP NEXT", rows, R.raw.gt_home));
    }

    /** My Home's three: every app (plus Watch Next entries), the console's themes, the hidden apps. */
    private final HomePage.Opener home = which -> {
        if (which == HomePage.GARAGE) {
            List<App> garageList = new ArrayList<>();
            WatchNext wn = host.watchNext();
            if (wn != null) {
                for (WatchNext.Item item : wn.all()) {
                    App entry = new App(item.packageName, item.title);
                    entry.kind = "UP NEXT";
                    entry.intent = item.launchIntent(host.catalog());
                    Catalog.App src = host.catalog().app(item.packageName);
                    if (src != null) {
                        entry.banner = src.banner;
                        entry.icon = src.icon;
                    }
                    entry.watchNext = item;
                    garageList.add(entry);
                }
            }
            garageList.addAll(data.apps);
            LineUpPage garage = new LineUpPage(view, "MY HOME", "GARAGE", garageList, R.raw.gt_home, false);
            garage.heading = "GARAGE";
            view.go(garage);
        } else if (which == HomePage.LOAD_SAVE) {
            List<ListPage.Row> rows = new ArrayList<>();
            for (String[] t : host.themes()) {
                rows.add(ListPage.row(t[1], t[0].equals(ID) ? "Loaded" : null, () -> { if (!t[0].equals(ID)) host.switchTheme(t[0]); }));
            }
            view.go(new ListPage(view, "MY HOME", "LOAD&SAVE", "LOAD", rows, R.raw.gt_home));
        } else {
            List<ListPage.Row> rows = new ArrayList<>();
            for (Catalog.App a : host.catalog().apps) {
                if (!host.hiddenApps().contains(a.pkg)) continue;
                rows.add(ListPage.row(a.label, "Show", () -> {
                    host.hiddenApps().show(a.pkg);
                    host.toast(a.label + " is shown again.");
                    Ps1Theme.this.feedback.changed();
                }));
            }
            view.go(new ListPage(view, "MY HOME", "TRADE", "TRADE", rows, R.raw.gt_home));
        }
    };

    /** Go Race: the games, the consoles, Live TV, the latest apps. */
    private final GoRacePage.Opener goRace = which -> {
        if (which == GoRacePage.LEAGUE) {
            List<App> games = new ArrayList<>();
            for (App a : data.apps) if (a.game) games.add(a);
            LineUpPage league = new LineUpPage(view, "GO RACE", "GT LEAGUE", games, R.raw.gt_race, false);
            league.heading = "GT LEAGUE";
            view.go(league);
        } else if (which == GoRacePage.EVENT) {
            view.go(new CoursePage(view));
        } else if (which == GoRacePage.TIME_TRIAL) {
            liveTv();
        } else {
            List<App> recent = new ArrayList<>();
            for (App a : data.apps) if (history.lastOpened(a.pkg) > 0) recent.add(a);
            recent.sort((x, y) -> Long.compare(history.lastOpened(y.pkg), history.lastOpened(x.pkg)));
            if (recent.size() > 8) recent = new ArrayList<>(recent.subList(0, 8));
            LineUpPage spot = new LineUpPage(view, "GO RACE", "SPOT RACE", recent, R.raw.gt_race, false);
            spot.heading = "SPOT RACE";
            view.go(spot);
        }
    };

    /** The licenses' tests: the TV's settings, the picture's for B, sound and connections for A, the rest for International A. */
    private final LicensePage.Opener license = which -> {
        Catalog cat = host.catalog();
        String[][] tests = which == LicensePage.B
                ? new String[][] {{"Picture", Settings.ACTION_DISPLAY_SETTINGS}, {"Screen saver", Settings.ACTION_DREAM_SETTINGS}, {"Date & time", Settings.ACTION_DATE_SETTINGS}}
                : which == LicensePage.A
                ? new String[][] {{"Sound", Settings.ACTION_SOUND_SETTINGS}, {"Wi-Fi", Settings.ACTION_WIFI_SETTINGS}, {"Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS}, {"Accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS}}
                : new String[][] {{"Storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS}, {"Apps", Settings.ACTION_APPLICATION_SETTINGS}, {"About", Settings.ACTION_DEVICE_INFO_SETTINGS}, {"All settings", Settings.ACTION_SETTINGS}};
        String name = which == LicensePage.B ? "B LICENSE" : which == LicensePage.A ? "A LICENSE" : "INTERNATIONAL A";
        List<ListPage.Row> rows = new ArrayList<>();
        for (String[] t : tests) {
            Intent i = cat.setting(t[1], null);
            if (i != null) rows.add(ListPage.row(t[0], null, () -> launch(i, null)));
        }
        view.go(new ListPage(view, "LICENSE", name, name, rows, R.raw.gt_city));
    };

    /** Option's settings, kept between sessions. */
    private final OptionPage.Settings options = new OptionPage.Settings() {
        @Override
        public String[] themes() {
            List<String[]> t = host.themes();
            String[] names = new String[t.size()];
            for (int i = 0; i < names.length; i++) names[i] = t.get(i)[1];
            return names;
        }

        @Override
        public int theme() {
            List<String[]> t = host.themes();
            for (int i = 0; i < t.size(); i++) if (t.get(i)[0].equals(ID)) return i;
            return 0;
        }

        @Override public void switchTheme(int which) { host.switchTheme(host.themes().get(which)[0]); }

        @Override public boolean music() { return prefs().getBoolean("music", true); }

        @Override
        public void music(boolean on) {
            prefs().edit().putBoolean("music", on).apply();
            music.setEnabled(on);
        }

        @Override public boolean scanlines() { return prefs().getBoolean("scanlines", true); }

        @Override
        public void scanlines(boolean on) {
            prefs().edit().putBoolean("scanlines", on).apply();
            crt.setScanlines(on);
        }

        @Override public String[] sortModes() { return com.oso.gameconsolehome.core.AppHistory.SortMode.labels(); }

        @Override public int sortMode() { return host.appSort().ordinal(); }

        @Override
        public void sortMode(int which) {
            com.oso.gameconsolehome.core.AppHistory.SortMode[] modes = com.oso.gameconsolehome.core.AppHistory.SortMode.values();
            if (which >= 0 && which < modes.length) host.setAppSort(modes[which]);
        }
    };

    private android.content.SharedPreferences prefs() {
        return host.context().getSharedPreferences("ps1_options", Context.MODE_PRIVATE);
    }

    /** Hiding or removing an app changes what every screen lists: rebuild, and go back to the map. */
    private final AppActions.Feedback feedback = new AppActions.Feedback() {
        @Override public void say(String text) { host.toast(text); }

        @Override
        public void changed() {
            rebuild();
            view.backTo(MapPage.class);
        }
    };

    // ---------------------------------------------------------------- content

    private void rebuild() {
        Catalog cat = host.catalog();
        PackageManager pm = host.context().getPackageManager();
        data.apps.clear();
        for (Catalog.App a : cat.apps) {
            if (host.hiddenApps().contains(a.pkg)) continue;
            App app = new App(a.pkg, a.label);
            app.kind = kind(a.kind);
            app.game = a.kind == Catalog.Kind.GAME;
            app.banner = a.banner;
            app.icon = a.icon;
            app.intent = a.intent;
            app.removable = a.removable;
            details(pm, app);
            data.apps.add(app);
        }
        data.makers.clear();
        data.makers.addAll(Makers.group(data.apps, DEALERS));
        data.inputs.clear();
        data.inputs.addAll(cat.inputs);
        data.liveTv = cat.liveTv;
        data.liveTvFallbackPkg = cat.liveTvFallbackPkg;
        data.freeMb = freeMb();
        data.lastApp = lastApp();
        data.watchNext = host.watchNext();
        data.catalog = cat;
    }

    private static String kind(Catalog.Kind k) {
        switch (k) {
            case GAME: return "GAME";
            case VIDEO: return "VIDEO";
            case MUSIC: return "MUSIC";
            default: return "APP";
        }
    }

    /** Version, size, dates and target Android, for the Information and Spec screens. */
    private static void details(PackageManager pm, App app) {
        try {
            PackageInfo info = pm.getPackageInfo(Catalog.realPackage(app.pkg), 0);
            app.version = info.versionName != null ? info.versionName : "";
            app.installed = info.firstInstallTime;
            app.updated = info.lastUpdateTime;
            ApplicationInfo ai = info.applicationInfo;
            if (ai != null) {
                app.targetSdk = ai.targetSdkVersion;
                long bytes = ai.sourceDir != null ? new File(ai.sourceDir).length() : 0;
                if (ai.splitSourceDirs != null) for (String split : ai.splitSourceDirs) bytes += new File(split).length();
                app.sizeKb = bytes / 1024;
            }
        } catch (PackageManager.NameNotFoundException e) {
            app.version = "";
        }
    }

    private static long freeMb() {
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        return fs.getAvailableBytes() / (1024 * 1024);
    }

    private String lastApp() {
        App last = null;
        long at = 0;
        for (App a : data.apps) {
            long t = history.lastOpened(a.pkg);
            if (t > at) {
                at = t;
                last = a;
            }
        }
        return last != null ? last.label : "";
    }

    // ---------------------------------------------------------------- launching

    /** The screen goes to black, then it starts. */
    private void launch(Intent i, String pkg) {
        if (launching || i == null) return;
        launching = true;
        if (pkg != null) history.opened(pkg);
        view.curtain.to(1, 450, Tween.EASE);
        main.postDelayed(() -> {
            launching = false;
            if (!host.launch(i, pkg)) {
                view.curtain.to(0, 300, new LinearInterpolator());
                host.toast("This can't be opened.");
            }
        }, 480);
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        if (fromApp || view.curtain.to > 0) {
            view.curtain.set(1);
            view.curtain.to(0, 600, new LinearInterpolator());
        }
        if (fromApp) rebuild();
        if (!inIntro) music.resume();
        main.removeCallbacks(tick);
        main.post(tick);
    }

    @Override
    public void onHidden() {
        shown = false;
        main.removeCallbacks(tick);
        music.pause();
        if (inIntro) {
            sfx.stopBoot();
            view.skipIntro();
        }
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        music.release();
        sfx.release();
    }

    @Override
    public void playIntro() {
        inIntro = true;
        view.curtain.set(0);
        sfx.boot(1f);
        view.playIntro();
    }

    private void endIntro() {
        inIntro = false;
        sfx.stopBoot();
        idle.reset();
    }

    @Override
    public void onScreenOn() {
        if (shown && !inIntro) {
            view.curtain.set(1);
            view.curtain.to(0, 700, new LinearInterpolator());
        }
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (inIntro) return view.key(e);
        if (launching) return true;
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> view.curtain.to(0, 400, new LinearInterpolator()))) return true;
        return view.key(e);
    }

    @Override
    public void onCatalogChanged() { rebuild(); }

    /** The screen saver: the picture dims after a while untouched. */
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!shown) return;
            if (!inIntro && !launching && idle.tick()) view.curtain.to(0.7f, 2000, new LinearInterpolator());
            main.postDelayed(this, 250);
        }
    };
}
