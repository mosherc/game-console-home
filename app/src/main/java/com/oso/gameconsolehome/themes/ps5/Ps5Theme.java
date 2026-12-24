package com.oso.gameconsolehome.themes.ps5;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.Music;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;

import java.util.List;

/**
 * PlayStation 5: the console's boot, then its home screen with the TV's apps and inputs as the games and media,
 * each filling the screen with its own art, plus Settings for switching themes and sort order, and the Control
 * Center with its power menu. A launcher can't switch the TV off, so rest mode ends in the TV's screen saver,
 * and turning off goes dark until a key brings the console back through its boot.
 */
public final class Ps5Theme implements Theme {
    public static final String ID = "ps5", TITLE = "PlayStation 5";
    /** The system music sits well under the menu sounds, as on the console. */
    private static final float MUSIC_VOLUME = 0.3f, BOOT_VOLUME = 0.3f;
    private static final String PREFS = "ps5", MUSIC_ON = "music";
    /** How long a restart stays dark before the boot. */
    private static final long RESTART_MS = 2500;

    private Host host;
    private Ps5View view;
    private Sfx sfx;
    private Music music;
    /** Opens of what the launcher doesn't record itself: the inputs and Live TV. */
    private AppHistory history;
    private SharedPreferences prefs;
    private int tabSound, toastSound, menuOpenSound, menuCloseSound, ccOpenSound, ccCloseSound;
    /** The screen is dark after the power menu: what a key does then (null while awake). */
    private Runnable asleep;
    private final Runnable powerOnLater = this::powerOn, stopBootLater = () -> sfx.stopBoot();
    private final Idle idle = new Idle(10 * 60_000);
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown, inIntro, launching;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        Context c = h.context();
        sfx = new Sfx(c, R.raw.ps5_move, R.raw.ps5_enter, R.raw.ps5_back, R.raw.ps5_boot);
        tabSound = sfx.load(R.raw.ps5_space);
        toastSound = sfx.load(R.raw.ps5_toast);
        menuOpenSound = sfx.load(R.raw.ps5_option_open);
        menuCloseSound = sfx.load(R.raw.ps5_option_close);
        ccOpenSound = sfx.load(R.raw.ps5_cc_open);
        ccCloseSound = sfx.load(R.raw.ps5_cc_close);
        prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        music = new Music(c, MUSIC_VOLUME, 2500);
        music.setEnabled(prefs.getBoolean(MUSIC_ON, true));
        history = new AppHistory(c);
        view = new Ps5View(c, this::endIntro, homeListener, settingsListener, libraryListener, controlListener, host.watchNext());
        rebuild();
        return view;
    }

    private void rebuild() {
        if (view == null || host == null) return;
        view.setModel(Ps5Model.build(host.catalog(), host.hiddenApps(), history, host.appSort(), host.watchNext()), host.appSort().label);
    }

    private void sound(Home.Sound s) {
        switch (s) {
            case MOVE: sfx.move(); break;
            case SELECT: sfx.select(); break;
            case BACK: sfx.back(); break;
            case TAB: sfx.play(tabSound); break;
            case MENU_OPEN: sfx.play(menuOpenSound); break;
            case MENU_CLOSE: sfx.play(menuCloseSound); break;
            case CC_OPEN: sfx.play(ccOpenSound); break;
            case CC_CLOSE: sfx.play(ccCloseSound); break;
            default: sfx.play(toastSound);
        }
    }

    private final Home.Listener homeListener = new Home.Listener() {
        @Override public void sound(Home.Sound s) { Ps5Theme.this.sound(s); }

        @Override
        public void open(Ps5Model.Item it) {
            if (it.opens()) launch(it);
            else if (it.kind == Ps5Model.Kind.LIBRARY) view.openLibrary(it.key.equals(Ps5Model.GAME_LIBRARY));
        }

        @Override
        public void openWatchNext(WatchNext.Item item) {
            if (item == null) return;
            launchIntent(item.launchIntent(host.catalog()), item.packageName, item.title);
        }

        @Override
        public void act(Ps5Model.Item it, String choice) {
            if (it.pkg != null) AppActions.run(choice, it.pkg, it.label, host, feedback);
        }

        @Override
        public void bar(int element) {
            if (element == TopBar.SETTINGS) view.openSettings();
            else if (element == TopBar.SEARCH) view.openSearch();
            else if (element == TopBar.PROFILE) view.openProfile();
        }
    };

    private final Ps5Settings settingsListener = new Ps5Settings();

    private final Library.Listener libraryListener = new Library.Listener() {
        @Override public void sound(Home.Sound s) { Ps5Theme.this.sound(s); }

        @Override public void act(Ps5Model.Item it, String choice) { homeListener.act(it, choice); }

        @Override public void open(Ps5Model.Item it) { launch(it); }

        @Override public void search() { homeListener.bar(TopBar.SEARCH); }

        @Override public void cycleSort() { settingsListener.cycleSort(); }
    };

    /** The settings panel's link to the launcher. */
    private final class Ps5Settings implements com.oso.gameconsolehome.themes.ps5.Settings.Listener {
        @Override public void sound(Home.Sound s) { Ps5Theme.this.sound(s); }

        @Override public void back() { sfx.back(); }

        @Override public List<String[]> themes() { return host.themes(); }

        @Override public String activeThemeId() { return ID; }

        @Override public void switchTheme(String id) { host.switchTheme(id); }

        @Override public AppHistory.SortMode appSort() { return host.appSort(); }

        @Override public void cycleSort() { host.setAppSort(host.appSort().next()); }

        @Override public int hiddenApps() { return host.hiddenApps().count(); }

        @Override
        public void showHiddenApps() {
            if (host.hiddenApps().count() == 0) {
                say("No apps are hidden.");
                return;
            }
            host.hiddenApps().showAll();
            rebuild();
            say("Hidden apps are shown again.");
        }

        @Override public void openTvSettings() { setting(Settings.ACTION_SETTINGS, ".MainSettings", "TV Settings"); }
    }

    private void setting(String action, String activity, String name) {
        Intent i = host.catalog().setting(action, activity);
        if (i == null || !host.launch(i, null)) say(name + " aren't available.");
    }

    private final ControlCenter.Listener controlListener = new ControlCenter.Listener() {
        @Override public void sound(Home.Sound s) { Ps5Theme.this.sound(s); }

        @Override public void open(Ps5Model.Item it) { launch(it); }

        @Override public boolean musicOn() { return music.enabled(); }

        @Override
        public void use(int control) {
            switch (control) {
                case ControlCenter.HOME: view.goHome(); break;
                case ControlCenter.MUSIC: {
                    boolean on = !music.enabled();
                    music.setEnabled(on);
                    prefs.edit().putBoolean(MUSIC_ON, on).apply();
                    say(on ? "Music is on." : "Music is off.");
                    break;
                }
                case ControlCenter.SOUND: setting(Settings.ACTION_SOUND_SETTINGS, ".SoundActivity", "Sound settings"); break;
                default: setting(Settings.ACTION_BLUETOOTH_SETTINGS, null, "Accessory settings");
            }
        }

        @Override
        public void power(int choice) {
            music.pause();
            view.goHome();
            switch (choice) {
                case ControlCenter.REST:
                    asleep = () -> { };
                    view.rest(Ps5Theme.this::screenSaver);
                    break;
                case ControlCenter.TURN_OFF:
                    asleep = Ps5Theme.this::powerOn;
                    curtain(1, 500, Tween.EASE);
                    break;
                default:
                    asleep = () -> { };
                    curtain(1, 500, Tween.EASE);
                    main.postDelayed(powerOnLater, RESTART_MS);
            }
        }
    };

    /** Rest mode has faded out: the TV's screen saver takes over, or without one the screen stays dark. */
    private void screenSaver() {
        view.curtain.set(1);
        Intent dream = new Intent(Intent.ACTION_MAIN).setComponent(
                new ComponentName("com.android.systemui", "com.android.systemui.Somnambulator"));
        if (host.launch(dream, null)) asleep = null;
        else asleep = this::wake;
    }

    /** Back from rest mode with no screen saver: the home as it was. */
    private void wake() {
        asleep = null;
        idle.reset();
        music.resume();
        curtain(0, 700, new LinearInterpolator());
    }

    /** On again after turning off or restarting: the boot, then the home. */
    private void powerOn() {
        asleep = null;
        main.removeCallbacks(powerOnLater);
        // silence first, so resuming starts no track before the boot's sound
        music.play(0);
        music.resume();
        playIntro();
    }

    private final AppActions.Feedback feedback = new AppActions.Feedback() {
        @Override public void say(String text) { Ps5Theme.this.say(text); }

        @Override public void changed() { rebuild(); }
    };

    private void say(String text) {
        view.home().toast(text);
        sfx.play(toastSound);
        view.invalidate();
    }

    // ---------------------------------------------------------------- launching

    /** The screen goes to black, then it starts. */
    private void launch(Ps5Model.Item it) {
        if (launching || it.intent == null) return;
        // the launcher records the apps it opens; inputs and Live TV are this theme's to remember
        if (it.kind == Ps5Model.Kind.INPUT || it.kind == Ps5Model.Kind.LIVE_TV) history.opened(it.key);
        launchIntent(it.intent, it.pkg, it.label);
    }

    private void launchIntent(Intent intent, String fallbackPkg, String label) {
        if (launching || intent == null) return;
        launching = true;
        curtain(1, 450, Tween.EASE);
        main.postDelayed(() -> {
            launching = false;
            if (!host.launch(intent, fallbackPkg)) {
                curtain(0, 300, new LinearInterpolator());
                say(label + " can't be opened.");
            }
        }, 480);
    }

    private void curtain(float to, long ms, Interpolator i) {
        view.curtain.to(to, ms, i);
        view.invalidate();
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        // back from the screen saver, an app or the TV's own standby: awake again
        asleep = null;
        if (fromApp) rebuild();
        if (fromApp || view.curtain.to > 0) {
            view.curtain.set(1);
            curtain(0, 600, new LinearInterpolator());
        }
        if (!inIntro) {
            music.play(R.raw.ps5_home);
            music.resume();
        }
        main.removeCallbacks(tick);
        main.post(tick);
    }

    @Override
    public void onHidden() {
        shown = false;
        main.removeCallbacks(tick);
        main.removeCallbacks(powerOnLater);
        music.pause();
        if (inIntro) {
            sfx.stopBoot();
            view.skipIntro();
        }
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        if (view != null) view.release();
        music.release();
        sfx.release();
    }

    @Override
    public void playIntro() {
        inIntro = true;
        main.removeCallbacks(stopBootLater);
        view.curtain.set(0);
        music.play(0);
        sfx.boot(BOOT_VOLUME);
        view.playIntro();
    }

    private void endIntro() {
        inIntro = false;
        // Select User fades on under home's first moments, then Home Menu takes over
        main.postDelayed(stopBootLater, 1500);
        music.play(R.raw.ps5_home);
        idle.reset();
    }

    @Override
    public void onScreenOn() {
        if (shown && !inIntro && asleep == null) {
            view.curtain.set(1);
            curtain(0, 700, new LinearInterpolator());
        }
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (inIntro) return view.key(e);
        if (asleep != null) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) asleep.run();
            return true;
        }
        if (launching) return true;
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> curtain(0, 400, new LinearInterpolator()))) return true;
        return view.key(e);
    }

    @Override
    public void onCatalogChanged() { rebuild(); }

    /** The screen saver: the picture dims after a while untouched. */
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!shown) return;
            if (!inIntro && !launching && asleep == null && idle.tick()) curtain(0.7f, 2000, new LinearInterpolator());
            main.postDelayed(this, 250);
        }
    };
}
