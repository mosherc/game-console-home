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
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.Crt;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;

import java.io.File;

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
        }, data);
        view.setRoot(new TitlePage(view, this::chose));
        rebuild();
        crt = new Crt(c, view, Ps1View.GAME_ROWS);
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
        else if (entry == TitlePage.REPLAY_THEATER) {
            if (data.liveTv != null) launch(data.liveTv, data.liveTvFallbackPkg);
            else host.toast("There's no Live TV on this TV.");
        }
    }

    /** What the city map's places open. */
    private final MapPage.Opener cityMap = new MapPage.Opener() {
        @Override public void dealer(Ps1Model.Maker m, int music) { }

        @Override
        public void place(int which) {
            if (which == MapPage.EXIT) view.home();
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
            PackageInfo info = pm.getPackageInfo(app.pkg, 0);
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
