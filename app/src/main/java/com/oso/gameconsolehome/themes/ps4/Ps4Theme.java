package com.oso.gameconsolehome.themes.ps4;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.R;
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

/**
 * PlayStation 4: the console's boot to its welcome screen, which OK (for the PS button) leaves for the home: the TV's
 * apps and inputs in one row of tiles between What's New and the Library, with the function area above it, the
 * options menu and the Quick Menu. The console's choice of user is left out.
 */
public final class Ps4Theme implements Theme {
    public static final String ID = "ps4", TITLE = "PlayStation 4";
    /** The sources keep the console's own levels, its music as quiet against its menu sounds as it should be. */
    private static final float MUSIC_VOLUME = 1;
    private static final String PREFS = "ps4", MUSIC_ON = "music";
    /** From the end of the entrance to the home's music. */
    private static final long MUSIC_AFTER_MS = Math.round((Home.MUSIC - Home.ENTRANCE) * 1000);

    private Host host;
    private Ps4View view;
    private Sfx sfx;
    private Music music;
    /** Opens of what the launcher doesn't record itself: the inputs and Live TV. */
    private AppHistory history;
    private SharedPreferences prefs;
    private LauncherSettings launcher;
    private Curtain curtain;
    private Standby standby;
    private int menuOpenSound, menuCloseSound, errorSound, messageSound, enterSound, sleepSound;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable homeMusic = () -> music.play(R.raw.ps4_home);
    private boolean shown, inIntro;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        Context c = h.context();
        sfx = new Sfx(c, R.raw.ps4_move, R.raw.ps4_enter, R.raw.ps4_back, 0);
        menuOpenSound = sfx.load(R.raw.ps4_options_open);
        menuCloseSound = sfx.load(R.raw.ps4_options_close);
        errorSound = sfx.load(R.raw.ps4_error);
        messageSound = sfx.load(R.raw.ps4_notification);
        enterSound = sfx.load(R.raw.ps4_startup);
        sleepSound = sfx.load(R.raw.ps4_shutdown);
        prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        music = new Music(c, MUSIC_VOLUME, 0);
        music.setEnabled(prefs.getBoolean(MUSIC_ON, true));
        history = new AppHistory(c);
        launcher = new LauncherSettings(host, ID, feedback);
        view = new Ps4View(c, introListener, nav);
        // the welcome screen waits as long as it takes, so it dims like the home
        curtain = new Curtain(host, view, view.curtain, 450, 300, () -> (inIntro && !view.waiting()) || standby.asleep());
        standby = new Standby(host, curtain, music, this::playIntro);
        rebuild();
        return view;
    }

    private void rebuild() {
        if (view == null || host == null) return;
        view.setModel(new Ps4Model(host.catalog(), host.hiddenApps(), history, host.appSort()));
    }

    private final Nav nav = new Nav() {
        @Override
        public void sound(Sound s) {
            switch (s) {
                case MOVE: sfx.move(); break;
                case SELECT: sfx.select(); break;
                case BACK: sfx.back(); break;
                case MENU_OPEN: sfx.play(menuOpenSound); break;
                default: sfx.play(menuCloseSound);
            }
        }

        @Override public void open(Page page) { view.open(page); }

        @Override public void back() { view.back(); }

        @Override
        public void launch(HomeItem it) {
            if (curtain.launching() || it.intent == null) return;
            if (it.ownHistory()) history.opened(it.key);
            start(it.intent, it.pkg, it.label);
        }

        @Override public void watch(WatchNext.Item it) { start(it.launchIntent(host.catalog()), it.packageName, it.title); }

        @Override
        public void act(HomeItem it, String choice) {
            if (it.pkg != null) AppActions.run(choice, it.pkg, it.label, host, feedback);
        }

        @Override
        public void power(Power choice) {
            sfx.play(sleepSound);
            if (choice == Power.REST) {
                standby.rest();
                view.rest(standby::screenSaver);
            } else if (choice == Power.TURN_OFF) standby.turnOff();
            else standby.restart();
        }

        @Override public boolean musicOn() { return music.enabled(); }

        @Override
        public void toggleMusic() {
            boolean on = !music.enabled();
            music.setEnabled(on);
            prefs.edit().putBoolean(MUSIC_ON, on).apply();
        }

        @Override public LauncherSettings launcher() { return launcher; }

        @Override public WatchNext watchNext() { return host.watchNext(); }
    };

    /** The screen goes to black, then it starts. */
    private void start(Intent intent, String fallbackPkg, String label) {
        curtain.launch(intent, fallbackPkg, () -> say(label + " can't be opened.", errorSound));
    }

    private final AppActions.Feedback feedback = new AppActions.Feedback() {
        @Override public void say(String text) { Ps4Theme.this.say(text, messageSound); }

        @Override public void changed() { rebuild(); }
    };

    private void say(String text, int sound) {
        view.say(text);
        sfx.play(sound);
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        standby.shown();
        if (fromApp) rebuild();
        curtain.shown(fromApp, 600, new LinearInterpolator());
        if (!inIntro) {
            homeMusic.run();
            music.resume();
        }
    }

    @Override
    public void onHidden() {
        shown = false;
        curtain.hidden();
        standby.hidden();
        main.removeCallbacks(homeMusic);
        music.pause();
        view.skipIntro();
        main.removeCallbacks(homeMusic);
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
        main.removeCallbacks(homeMusic);
        view.curtain.set(0);
        music.play(0);
        view.playIntro();
    }

    private final Ps4View.Listener introListener = new Ps4View.Listener() {
        @Override public void welcome(int lateMs) { music.play(R.raw.ps4_login, lateMs); }

        @Override public void leftWelcome() { music.play(0); }

        @Override public void pressed() { sfx.select(); }

        @Override public void entering() { sfx.play(enterSound); }

        @Override
        public void introDone() {
            inIntro = false;
            main.postDelayed(homeMusic, MUSIC_AFTER_MS);
            curtain.touch();
        }
    };

    @Override
    public void onScreenOn() {
        if (shown && !inIntro && !standby.asleep()) curtain.lift(700, new LinearInterpolator());
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (inIntro && !view.waiting()) return view.key(e);
        if (standby.takes(e) || curtain.takes(e)) return true;
        return view.key(e);
    }

    @Override
    public void onCatalogChanged() { rebuild(); }
}
