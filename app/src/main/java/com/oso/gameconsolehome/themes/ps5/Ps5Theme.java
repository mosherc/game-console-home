package com.oso.gameconsolehome.themes.ps5;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Curtain;
import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.LauncherSettings;
import com.oso.gameconsolehome.core.Music;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Standby;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.R;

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

    private Host host;
    private Ps5View view;
    private Sfx sfx;
    private Music music;
    /** Opens of what the launcher doesn't record itself: the inputs and Live TV. */
    private AppHistory history;
    private SharedPreferences prefs;
    private int tabSound, toastSound, menuOpenSound, menuCloseSound, ccOpenSound, ccCloseSound;
    private final Runnable stopBootLater = () -> sfx.stopBoot();
    private Curtain curtain;
    private Standby standby;
    private LauncherSettings launcher;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean shown, inIntro;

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
        launcher = new LauncherSettings(host, ID, feedback);
        view = new Ps5View(c, this::endIntro, homeListener, launcher, this::sound, libraryListener, controlListener, host.watchNext());
        curtain = new Curtain(host, view, view.curtain, 450, 300, () -> inIntro || standby.asleep());
        standby = new Standby(host, curtain, music, this::playIntro);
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
        public void open(HomeItem it) {
            if (it.opens()) launch(it);
            else if (it.kind == HomeItem.Kind.LIBRARY) view.openLibrary(it.key.equals(Ps5Model.GAME_LIBRARY));
        }

        @Override
        public void openWatchNext(WatchNext.Item item) {
            if (item == null) return;
            launchIntent(item.launchIntent(host.catalog()), item.packageName, item.title);
        }

        @Override
        public void act(HomeItem it, String choice) {
            if (it.pkg != null) AppActions.run(choice, it.pkg, it.label, host, feedback);
        }

        @Override
        public void bar(int element) {
            if (element == TopBar.SETTINGS) view.openSettings();
            else if (element == TopBar.SEARCH) view.openSearch();
            else if (element == TopBar.PROFILE) view.openProfile();
        }
    };

    private final Library.Listener libraryListener = new Library.Listener() {
        @Override public void sound(Home.Sound s) { Ps5Theme.this.sound(s); }

        @Override public void act(HomeItem it, String choice) { homeListener.act(it, choice); }

        @Override public void open(HomeItem it) { launch(it); }

        @Override public void search() { homeListener.bar(TopBar.SEARCH); }

        @Override public void cycleSort() { launcher.cycleSort(); }
    };

    private final ControlCenter.Listener controlListener = new ControlCenter.Listener() {
        @Override public void sound(Home.Sound s) { Ps5Theme.this.sound(s); }

        @Override public void open(HomeItem it) { launch(it); }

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
                case ControlCenter.SOUND: launcher.openSound(); break;
                default: launcher.openAccessories();
            }
        }

        @Override
        public void power(int choice) {
            view.goHome();
            switch (choice) {
                case ControlCenter.REST:
                    standby.rest();
                    view.rest(standby::screenSaver);
                    break;
                case ControlCenter.TURN_OFF: standby.turnOff(); break;
                default: standby.restart();
            }
        }
    };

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
    private void launch(HomeItem it) {
        if (curtain.launching() || it.intent == null) return;
        // the launcher records the apps it opens; inputs and Live TV are this theme's to remember
        if (it.ownHistory()) history.opened(it.key);
        launchIntent(it.intent, it.pkg, it.label);
    }

    private void launchIntent(Intent intent, String fallbackPkg, String label) {
        curtain.launch(intent, fallbackPkg, () -> say(label + " can't be opened."));
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        standby.shown();
        if (fromApp) rebuild();
        curtain.shown(fromApp, 600, new LinearInterpolator());
        if (!inIntro) {
            music.play(R.raw.ps5_home);
            music.resume();
        }
    }

    @Override
    public void onHidden() {
        shown = false;
        curtain.hidden();
        standby.hidden();
        music.pause();
        if (inIntro) {
            sfx.stopBoot();
            view.skipIntro();
        }
    }

    @Override
    public void onDestroy() {
        curtain.destroy();
        standby.hidden();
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
        curtain.touch();
    }

    @Override
    public void onScreenOn() {
        if (shown && !inIntro && !standby.asleep()) {
            curtain.lift(700, new LinearInterpolator());
        }
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (inIntro) return view.key(e);
        if (standby.takes(e) || curtain.takes(e)) return true;
        return view.key(e);
    }

    @Override
    public void onCatalogChanged() { rebuild(); }
}
