package com.oso.gameconsolehome.themes.wii;

import android.content.Context;
import android.content.Intent;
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

import java.util.EnumMap;
import java.util.Map;

/**
 * Nintendo Wii: the health notice and the Wii Menu behind it, with a channel for each of the TV's apps and inputs, its
 * Message Board holding what there is to watch next, and its settings the launcher's.
 */
public final class WiiTheme implements Theme {
    public static final String ID = "wii", TITLE = "Nintendo Wii";
    /** Against the effects, as the recordings have it. */
    private static final float MUSIC = 0.5f;
    private static final long FADE_IN_MS = 233;

    private Host host;
    private WiiView view;
    private Sfx sfx;
    private Music music;
    private final Map<Nav.Sound, Integer> sounds = new EnumMap<>(Nav.Sound.class);
    /** Opens of what the launcher doesn't record itself: the inputs and Live TV. */
    private AppHistory history;
    private LauncherSettings launcher;
    private Curtain curtain;
    private Standby standby;
    private boolean shown, inIntro;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        Context c = h.context();
        loadSounds(c);
        music = new Music(c, MUSIC, 0);
        history = new AppHistory(c);
        launcher = new LauncherSettings(host, ID, feedback);
        view = new WiiView(c, nav, this::introDone);
        curtain = new Curtain(host, view, view.curtain, 350, 300, () -> inIntro || standby.asleep());
        standby = new Standby(host, curtain, music, this::playIntro);
        rebuild();
        return view;
    }

    private void loadSounds(Context c) {
        sfx = new Sfx(c, 0, 0, 0, 0);
        for (Nav.Sound s : Nav.Sound.values()) sounds.put(s, sfx.load(resource(s)));
    }

    private static int resource(Nav.Sound s) {
        switch (s) {
            case HOVER: return R.raw.wii_hover;
            case LABEL: return R.raw.wii_label;
            case SELECT: return R.raw.wii_select;
            case BACK: return R.raw.wii_back;
            case CLICK: return R.raw.wii_click;
            case PAGE: return R.raw.wii_page;
            case OPEN: return R.raw.wii_open;
            case CLOSE: return R.raw.wii_close;
            case BOARD: return R.raw.wii_board;
            case ALERT: return R.raw.wii_alert;
            case HOME: return R.raw.wii_home;
            case HOME_CLOSE: return R.raw.wii_home_close;
            default: return R.raw.wii_startup;
        }
    }

    private void rebuild() {
        if (view != null) view.setModel(new Model(host.catalog(), host.hiddenApps(), history, host.appSort()));
    }

    private final Nav nav = new Nav() {
        @Override public void sound(Sound s) { sfx.play(sounds.get(s)); }

        @Override public void ask(Dialog.Question question) { view.ask(question); }

        @Override public void openChannel(int index) { view.openChannel(index); }

        @Override public void openBoard() { view.openBoard(); }

        @Override public void openPage(Page page) { view.openPage(page); }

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
            if (choice == Power.TURN_OFF) standby.turnOff();
            else if (choice == Power.RESTART) standby.restart();
            else {
                standby.rest();
                curtain.to(1, 500, new LinearInterpolator());
                view.postDelayed(standby::screenSaver, 550);
            }
        }

        @Override
        public void restore(HomeItem it) {
            host.hiddenApps().show(it.pkg);
            rebuild();
        }

        @Override public LauncherSettings launcher() { return launcher; }

        @Override public WatchNext watchNext() { return host.watchNext(); }
    };

    /** The screen goes to black, then it starts. */
    private void start(Intent intent, String fallbackPkg, String label) {
        curtain.launch(intent, fallbackPkg, () -> say(label + " can't be opened.", Nav.Sound.ALERT));
    }

    private final AppActions.Feedback feedback = new AppActions.Feedback() {
        @Override public void say(String text) { WiiTheme.this.say(text, Nav.Sound.LABEL); }

        @Override public void changed() { rebuild(); }
    };

    private void say(String text, Nav.Sound sound) {
        view.ask(new Dialog.Question(text).answer("OK", () -> { }));
        nav.sound(sound);
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        standby.shown();
        if (fromApp) rebuild();
        curtain.shown(fromApp, 350, new LinearInterpolator());
        if (!inIntro) {
            music.play(R.raw.wii_menu);
            music.resume();
        }
    }

    @Override
    public void onHidden() {
        shown = false;
        curtain.hidden();
        standby.hidden();
        music.pause();
        view.skipIntro();
    }

    @Override
    public void onDestroy() {
        curtain.destroy();
        standby.hidden();
        if (view != null) view.release();
        music.release();
        sfx.release();
    }

    @Override
    public void playIntro() {
        inIntro = true;
        view.curtain.set(0);
        music.play(0);
        music.resume();
        view.playIntro();
    }

    private void introDone() {
        inIntro = false;
        curtain.touch();
        // left before it was over
        if (!shown) return;
        curtain.lift(FADE_IN_MS, new LinearInterpolator());
        nav.sound(Nav.Sound.STARTUP);
        music.play(R.raw.wii_menu);
    }

    @Override
    public void onScreenOn() {
        if (shown && !inIntro && !standby.asleep()) curtain.lift(500, new LinearInterpolator());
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
