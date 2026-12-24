package com.oso.gameconsolehome.themes.ps2;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.Crt;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.themes.ps2.Ps2Model.Device;
import com.oso.gameconsolehome.themes.ps2.Ps2Model.Save;
import com.oso.gameconsolehome.themes.ps2.Ps2Model.Setting;

import java.io.File;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * PlayStation 2: the system menu. The Browser's first memory card holds the apps and the second the games
 * (as saves), and every input is a disc in the tray; System Configuration opens the TV's own settings and
 * switches console; Version Information reads the TV.
 */
public final class Ps2Theme implements Theme {
    public static final String ID = "ps2", TITLE = "PlayStation 2";
    private static final float AMBIENCE_VOLUME = 0.35f;
    /** The menu's picture height, for the scanlines. */
    private static final int PS2_ROWS = 448;

    private Host host;
    private Ps2View view;
    private Sfx sfx;
    private int cubeSound;
    private MediaPlayer ambience;
    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown, launching, inIntro;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        Context c = h.context();
        sfx = new Sfx(c, R.raw.ps2_move, R.raw.ps2_enter, R.raw.ps2_back, R.raw.ps2_boot);
        cubeSound = sfx.load(R.raw.ps2_cube);
        view = new Ps2View(c, new Ps2View.Listener() {
            @Override public void move() { sfx.move(); }

            @Override public void enter() { sfx.select(); }

            @Override public void back() { sfx.back(); }

            @Override public void cube() { sfx.play(cubeSound); }

            @Override public void openDisc(Device d) { launch(d.intent, d.fallbackPkg); }

            @Override public void start(Save s) { launch(s.intent, s.pkg); }

            @Override public void verb(Save s, String verb) {
                if (verb.startsWith("Resume: ") && s.appQueue != null) {
                    String want = verb.substring("Resume: ".length());
                    for (WatchNext.Item item : s.appQueue) {
                        if (item.title.equals(want)) {
                            launch(item.launchIntent(host.catalog()), item.packageName);
                            return;
                        }
                    }
                }
                AppActions.run(verb, s.pkg, s.label, host, feedback);
            }

            @Override public void setting(Setting s) { s.action.run(s.choice); }

            @Override public void introDone() { endIntro(); }
        }, host.watchNext());
        rebuild();
        return new Crt(c, view, PS2_ROWS);
    }

    private final AppActions.Feedback feedback = new AppActions.Feedback() {
        @Override public void say(String text) { host.toast(text); }

        @Override public void changed() { rebuild(); }
    };

    // ---------------------------------------------------------------- content

    private void rebuild() {
        Catalog cat = host.catalog();
        WatchNext wn = host.watchNext();
        PackageManager pm = host.context().getPackageManager();
        Device apps = new Device(Device.Kind.CARD, "Memory Card (PS2)/1", "");
        Device games = new Device(Device.Kind.CARD, "Memory Card (PS2)/2", "");
        for (Catalog.App a : cat.apps) {
            if (host.hiddenApps().contains(a.pkg)) continue;
            Save s = new Save(a.label, a.pkg, a.icon != null ? a.icon : a.banner, a.intent, a.removable);
            details(pm, s);
            if (wn != null) s.appQueue = wn.forPackage(a.pkg);
            (a.kind == Catalog.Kind.GAME ? games : apps).saves.add(s);
        }
        List<Device> devices = new ArrayList<>();
        devices.add(apps);
        devices.add(games);
        List<WatchNext.Item> queue = wn != null ? wn.all() : java.util.Collections.emptyList();
        if (!queue.isEmpty()) {
            // Option B: 3rd Memory Card ('Bookmarks') holding unified cross-app Watch Next saves
            Device bookmarks = new Device(Device.Kind.CARD, "Memory Card (PS2)/Bookmarks", "");
            bookmarks.bookmarks = true;
            for (WatchNext.Item item : queue) {
                Catalog.App src = cat.app(item.packageName);
                android.graphics.Bitmap fb = src != null ? (src.icon != null ? src.icon : src.banner) : null;
                bookmarks.saves.add(new Save(item, fb, item.launchIntent(cat)));
            }
            devices.add(bookmarks);
            // Option A: Glowing DVD-Video discs in Browser for the top 3 Watch Next items
            int discCount = Math.min(3, queue.size());
            for (int i = 0; i < discCount; i++) {
                WatchNext.Item item = queue.get(i);
                String meta = item.appAndMeta();
                Device dvd = new Device(Device.Kind.DISC, item.title, meta.isEmpty() ? "DVD Video" : "DVD · " + meta);
                dvd.dvd = true;
                dvd.intent = item.launchIntent(cat);
                dvd.fallbackPkg = item.packageName;
                devices.add(dvd);
            }
        }
        for (Catalog.Input in : cat.inputs) {
            Device d = new Device(Device.Kind.DISC, in.title, in.portLabel);
            d.intent = in.intent;
            devices.add(d);
        }
        if (cat.liveTv != null) {
            Device tv = new Device(Device.Kind.DISC, "Live TV", "");
            tv.intent = cat.liveTv;
            tv.fallbackPkg = cat.liveTvFallbackPkg;
            devices.add(tv);
        }
        view.setDevices(devices);
        view.setFreeSpace(freeSpace());
        view.setSettings(config(cat), options(cat));
        view.setVersion(version(pm));
    }

    /** When it was last updated, and how much room it takes. */
    private static void details(PackageManager pm, Save s) {
        try {
            PackageInfo info = pm.getPackageInfo(Catalog.realPackage(s.pkg), 0);
            s.updated = info.lastUpdateTime;
            ApplicationInfo ai = info.applicationInfo;
            long bytes = ai != null && ai.sourceDir != null ? new File(ai.sourceDir).length() : 0;
            if (ai != null && ai.splitSourceDirs != null) for (String split : ai.splitSourceDirs) bytes += new File(split).length();
            s.sizeKb = bytes / 1024;
        } catch (PackageManager.NameNotFoundException e) {
            s.updated = 0;
        }
    }

    /** The TV's free space, in the card's own words. */
    private static String freeSpace() {
        try {
            long kb = new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes() / 1024;
            return NumberFormat.getIntegerInstance(Locale.US).format(kb) + " KB Free";
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private List<Setting> config(Catalog cat) {
        List<Setting> l = new ArrayList<>();
        SimpleDateFormat clock = new SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.US);
        settingLink(l, cat, "Clock Adjustment", () -> clock.format(new Date()), Settings.ACTION_DATE_SETTINGS, null);
        settingLink(l, cat, "Screen Size", () -> "16:9", Settings.ACTION_DISPLAY_SETTINGS, null);
        settingLink(l, cat, "DIGITAL OUT (OPTICAL)", () -> "On", Settings.ACTION_SOUND_SETTINGS, ".SoundActivity");
        settingLink(l, cat, "Language", () -> Locale.getDefault().getDisplayLanguage(Locale.getDefault()),
                Settings.ACTION_LOCALE_SETTINGS, null);
        settingLink(l, cat, "Network Settings", this::network, Settings.ACTION_WIFI_SETTINGS, null);
        List<String[]> themes = host.themes();
        String[] names = new String[themes.size()];
        int at = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = themes.get(i)[1];
            if (themes.get(i)[0].equals(ID)) at = i;
        }
        l.add(new Setting("Console", names, at, choice -> host.switchTheme(themes.get(choice)[0])));
        com.oso.gameconsolehome.core.AppHistory.SortMode[] sortModes = com.oso.gameconsolehome.core.AppHistory.SortMode.values();
        l.add(new Setting("App Sort", com.oso.gameconsolehome.core.AppHistory.SortMode.labels(),
                host.appSort().ordinal(), choice -> {
            if (choice >= 0 && choice < sortModes.length) {
                host.setAppSort(sortModes[choice]);
                host.toast("App sort: " + sortModes[choice].label);
            }
        }));
        l.add(new Setting("Hidden Apps", () -> {
            int n = host.hiddenApps().count();
            return n == 0 ? "None" : String.valueOf(n);
        }, choice -> {
            if (host.hiddenApps().count() == 0) {
                host.toast("No apps are hidden.");
                return;
            }
            host.hiddenApps().showAll();
            rebuild();
            host.toast("Hidden apps are shown again.");
        }));
        return l;
    }

    /** △ Options: the rest of the TV's settings, picked like a time zone. */
    private List<Setting> options(Catalog cat) {
        List<String> names = new ArrayList<>();
        List<Intent> intents = new ArrayList<>();
        option(names, intents, "Storage", cat.setting(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, null));
        option(names, intents, "Accessories", cat.setting(Settings.ACTION_BLUETOOTH_SETTINGS, null));
        option(names, intents, "Accessibility", cat.setting(Settings.ACTION_ACCESSIBILITY_SETTINGS, null));
        Intent update = cat.launchIntentFor("com.sony.dtv.systemupdate");
        option(names, intents, "System Update", update != null ? update : cat.setting(Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity"));
        option(names, intents, "All Settings", cat.setting(Settings.ACTION_SETTINGS, ".MainSettings"));
        List<Setting> l = new ArrayList<>();
        if (!names.isEmpty()) {
            l.add(new Setting("Settings", names.toArray(new String[0]), 0, choice -> launch(intents.get(choice), null)));
        }
        return l;
    }

    private static void option(List<String> names, List<Intent> intents, String name, Intent i) {
        if (i == null) return;
        names.add(name);
        intents.add(i);
    }

    private void settingLink(List<Setting> l, Catalog cat, String label, java.util.function.Supplier<String> value, String action,
                             String preferred) {
        Intent i = cat.setting(action, preferred);
        if (i != null) l.add(new Setting(label, value, choice -> launch(i, null)));
    }

    private String network() {
        ConnectivityManager cm = host.context().getSystemService(ConnectivityManager.class);
        return cm != null && cm.getActiveNetwork() != null ? "Connected" : "Not Connected";
    }

    private String[][] version(PackageManager pm) {
        String browser = "1.0";
        try {
            browser = pm.getPackageInfo(host.context().getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException ignored) {
            // our own package is always there
        }
        return new String[][] {
                {"Console", Build.MODEL},
                {"Browser", browser},
                {"Android", Build.VERSION.RELEASE},
                {"Security Patch", Build.VERSION.SECURITY_PATCH},
        };
    }

    // ---------------------------------------------------------------- launching

    /** The screen goes to black, then it starts. */
    private void launch(Intent i, String fallbackPkg) {
        if (launching || i == null) return;
        launching = true;
        view.curtain.to(1, 450, Tween.EASE);
        view.invalidate();
        main.postDelayed(() -> {
            launching = false;
            if (!host.launch(i, fallbackPkg)) {
                view.curtain.to(0, 300, new LinearInterpolator());
                host.toast("This can't be opened.");
            }
        }, 480);
    }

    // ---------------------------------------------------------------- the menu's hum

    private void startAmbience() {
        if (ambience != null || !shown || inIntro) return;
        ambience = MediaPlayer.create(host.context(), R.raw.ps2_ambience,
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
                android.media.AudioManager.AUDIO_SESSION_ID_GENERATE);
        if (ambience == null) return;
        ambience.setLooping(true);
        ambience.setVolume(AMBIENCE_VOLUME, AMBIENCE_VOLUME);
        ambience.start();
    }

    private void stopAmbience() {
        if (ambience != null) {
            ambience.release();
            ambience = null;
        }
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        if (fromApp || view.curtain.to > 0) {
            view.curtain.set(1);
            view.curtain.to(0, 600, Tween.EASE);
        }
        if (fromApp) rebuild();
        view.setFreeSpace(freeSpace());
        startAmbience();
        main.removeCallbacks(tick);
        main.post(tick);
    }

    @Override
    public void onHidden() {
        shown = false;
        main.removeCallbacks(tick);
        stopAmbience();
        if (inIntro) {
            sfx.stopBoot();
            view.skipIntro();
        }
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        stopAmbience();
        sfx.release();
    }

    @Override
    public void playIntro() {
        inIntro = true;
        stopAmbience();
        view.curtain.set(0);
        view.playIntro();
        sfx.boot(1f);
    }

    private void endIntro() {
        inIntro = false;
        idle.reset();
        startAmbience();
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
        if (inIntro) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) sfx.stopBoot();
            return view.key(e);
        }
        if (launching) return true;
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> view.curtain.to(0, 400, new LinearInterpolator()))) return true;
        return view.key(e);
    }

    @Override
    public void onCatalogChanged() { rebuild(); }

    /** The screen saver. */
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!shown) return;
            if (!inIntro && !launching && idle.tick()) view.curtain.to(0.7f, 2000, new LinearInterpolator());
            main.postDelayed(this, 250);
        }
    };
}
