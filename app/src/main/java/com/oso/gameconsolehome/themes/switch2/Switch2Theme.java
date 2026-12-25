package com.oso.gameconsolehome.themes.switch2;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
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
 * Nintendo Switch 2: the console's startup and the home that comes in after it, with the TV's apps and inputs as its
 * software, and its dock's pages filled with what a TV has for each. In Basic Black or Basic White.
 */
public final class Switch2Theme implements Theme {
    public static final String ID = "switch2", TITLE = "Nintendo Switch 2";
    private static final String PREFS = "switch2", PALETTE = "palette", STORE = "com.android.vending";

    private Host host;
    private Switch2View view;
    private Sfx sfx;
    private Music music;
    private final Map<Nav.Sound, Integer> sounds = new EnumMap<>(Nav.Sound.class);
    private int errorSound;
    /** Opens of what the launcher doesn't record itself: the inputs and Live TV. */
    private AppHistory history;
    private SharedPreferences prefs;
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
        // the console's home is silent; standing by only needs something to quieten
        music = new Music(c);
        prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        history = new AppHistory(c);
        launcher = new LauncherSettings(host, ID, feedback);
        view = new Switch2View(c, nav, this::introDone);
        view.wear(worn());
        curtain = new Curtain(host, view, view.curtain, 350, 300, () -> inIntro || standby.asleep());
        standby = new Standby(host, curtain, music, this::playIntro);
        rebuild();
        return view;
    }

    private void loadSounds(Context c) {
        sfx = new Sfx(c, 0, 0, 0, R.raw.sw2_startup);
        errorSound = sfx.load(R.raw.sw2_error);
        for (Nav.Sound s : Nav.Sound.values()) sounds.put(s, sfx.load(resource(s)));
    }

    private static int resource(Nav.Sound s) {
        switch (s) {
            case MOVE: return R.raw.sw2_move;
            case LIMIT: return R.raw.sw2_limit;
            case SELECT: return R.raw.sw2_select;
            case BACK: return R.raw.sw2_back;
            case HOME: return R.raw.sw2_home;
            case LAUNCH: return R.raw.sw2_launch;
            case USER: return R.raw.sw2_user;
            case ONLINE: return R.raw.sw2_online;
            case CHAT: return R.raw.sw2_chat;
            case NEWS: return R.raw.sw2_news;
            case SHOP: return R.raw.sw2_eshop;
            case ALBUM: return R.raw.sw2_album;
            case SHARE: return R.raw.sw2_share;
            case CONTROLLERS: return R.raw.sw2_controllers;
            case CARDS: return R.raw.sw2_cards;
            case SETTINGS: return R.raw.sw2_settings;
            default: return R.raw.sw2_sleep;
        }
    }

    private Palette worn() {
        String name = prefs.getString(PALETTE, null);
        return Palette.WHITE.name().equals(name) ? Palette.WHITE : Palette.BLACK;
    }

    private void rebuild() {
        if (view != null) view.setModel(new Model(host.catalog(), host.hiddenApps(), history, host.appSort()));
    }

    private final Nav nav = new Nav() {
        @Override public void sound(Sound s) { sfx.play(sounds.get(s)); }

        @Override public void open(Page page) { view.open(page); }

        @Override public void back() { view.back(); }

        @Override public void ask(Sheet.Question question) { view.ask(question); }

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
        public void store() {
            Intent i = host.catalog().launchIntentFor(STORE);
            if (i == null) Switch2Theme.this.say("The TV's app store isn't available.", errorSound);
            else start(i, STORE, "The TV's app store");
        }

        @Override public void album() { power(Power.SLEEP); }

        @Override
        public void wear(Palette palette) {
            prefs.edit().putString(PALETTE, palette.name()).apply();
            view.wear(palette);
        }

        @Override public LauncherSettings launcher() { return launcher; }

        @Override public WatchNext watchNext() { return host.watchNext(); }
    };

    /** The screen goes to black, then it starts. */
    private void start(Intent intent, String fallbackPkg, String label) {
        curtain.launch(intent, fallbackPkg, () -> say(label + " can't be opened.", errorSound));
    }

    private final AppActions.Feedback feedback = new AppActions.Feedback() {
        @Override public void say(String text) { view.say(text); }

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
        curtain.shown(fromApp, 350, new LinearInterpolator());
    }

    @Override
    public void onHidden() {
        shown = false;
        curtain.hidden();
        standby.hidden();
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
        sfx.boot(1);
        view.playIntro();
    }

    private void introDone() {
        inIntro = false;
        sfx.stopBoot();
        curtain.touch();
    }

    @Override
    public void onScreenOn() {
        if (shown && !inIntro && !standby.asleep()) curtain.lift(500, new LinearInterpolator());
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
