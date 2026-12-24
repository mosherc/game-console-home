package com.oso.gameconsolehome.themes.xmb;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.opengl.GLSurfaceView;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.oso.gameconsolehome.BrowserActivity;
import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HoverMusic;
import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.Sfx;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.WatchNext;

import java.util.ArrayList;
import java.util.List;

/**
 * PlayStation 3: the late-firmware XMB (reference: youtube.com/watch?v=zQDGzpmLujk; layout, colours, wave
 * and intro from MaXMB, github.com/MaxiBono/MaXMB, and linkev/PlayStation-3-XMB).
 */
public final class XmbTheme implements Theme {
    public static final String ID = "ps3", TITLE = "PlayStation 3";
    private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July",
            "August", "September", "October", "November", "December"};
    private Host host;
    private Context ctx;
    private SharedPreferences prefs;
    private FrameLayout root;
    private GLSurfaceView gl;
    private WaveRenderer renderer;
    private XmbView view;
    private Sfx sfx;
    private boolean shown, introRunning, launching;
    private int frames;
    private long introStart;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        ctx = h.context();
        prefs = ctx.getSharedPreferences("xmb", Context.MODE_PRIVATE);
        root = new FrameLayout(ctx);
        renderer = new WaveRenderer(ctx);
        renderer.setFixedMonth(prefs.getInt("color", -1));
        gl = new GLSurfaceView(ctx);
        gl.setEGLContextClientVersion(3);
        // 4x multisampling smooths the wave's edges; any GPU that can't, gets a plain config
        gl.setEGLConfigChooser((egl, display) -> {
            int es3 = 0x40; // EGL_OPENGL_ES3_BIT_KHR
            int[][] tries = {
                    {javax.microedition.khronos.egl.EGL10.EGL_RED_SIZE, 8, javax.microedition.khronos.egl.EGL10.EGL_GREEN_SIZE, 8,
                            javax.microedition.khronos.egl.EGL10.EGL_BLUE_SIZE, 8, javax.microedition.khronos.egl.EGL10.EGL_RENDERABLE_TYPE, es3,
                            javax.microedition.khronos.egl.EGL10.EGL_SAMPLE_BUFFERS, 1, javax.microedition.khronos.egl.EGL10.EGL_SAMPLES, 4,
                            javax.microedition.khronos.egl.EGL10.EGL_NONE},
                    {javax.microedition.khronos.egl.EGL10.EGL_RED_SIZE, 8, javax.microedition.khronos.egl.EGL10.EGL_GREEN_SIZE, 8,
                            javax.microedition.khronos.egl.EGL10.EGL_BLUE_SIZE, 8, javax.microedition.khronos.egl.EGL10.EGL_RENDERABLE_TYPE, es3,
                            javax.microedition.khronos.egl.EGL10.EGL_NONE}};
            javax.microedition.khronos.egl.EGLConfig[] out = new javax.microedition.khronos.egl.EGLConfig[1];
            int[] n = new int[1];
            for (int[] attrs : tries) {
                if (egl.eglChooseConfig(display, attrs, out, 1, n) && n[0] > 0) return out[0];
            }
            throw new IllegalStateException("no EGL config");
        });
        gl.setPreserveEGLContextOnPause(true);
        // drawn at 1280 x 720 and scaled up: the background is soft anyway, and it keeps the GPU cool
        gl.getHolder().setFixedSize(1280, 720);
        gl.setRenderer(renderer);
        // the wave moves slowly: 30 fps (every other vsync, from the frame callback) is plenty
        gl.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        root.addView(gl, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        view = new XmbView(ctx, new XmbView.Listener() {
            @Override public void onMove() { sfx.move(); }

            @Override public void onSelect(Xmb.Item it) {
                sfx.select();
                if (it != null) open(it);
            }

            @Override public void onBack(boolean handled) { if (handled) sfx.back(); }

            @Override public Xmb.Item onOptions(Xmb.Item it) { return optionsFor(it); }
        }, host.watchNext());
        root.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        sfx = new Sfx(ctx, R.raw.xmb_cursor, R.raw.xmb_enter, R.raw.xmb_back, R.raw.xmb_coldboot);
        music = new HoverMusic(ctx);
        rebuild();
        return root;
    }

    // ---------------------------------------------------------------- columns

    private void rebuild() {
        Catalog cat = host.catalog();
        List<Xmb.Column> cols = new ArrayList<>();

        Xmb.Column users = new Xmb.Column("users", "Users", "icons/icon_user.png");
        Xmb.Item me = new Xmb.Item("User", null);
        me.art = view.asset("avatars/person_blue.png");
        me.action = () -> view.notify("Signed in.");
        users.items.add(me);
        cols.add(users);

        cols.add(settingsColumn(cat));

        Xmb.Column photo = new Xmb.Column("photo", "Photo", "icons/icon_photo.png");
        Xmb.Item gallery = new Xmb.Item("Photo Gallery", "icons/photo_gallery.png");
        gallery.tint = false;
        gallery.action = () -> view.notify("Photo Gallery isn't set up yet.");
        photo.items.add(gallery);
        cols.add(photo);

        Xmb.Column music = new Xmb.Column("music", "Music", "icons/icon_music.png");
        Xmb.Column video = new Xmb.Column("video", "Video", "icons/icon_video.png");
        Xmb.Column tv = new Xmb.Column("tvvideo", "TV/Video Services", "icons/icon_tv.png");
        Xmb.Column game = new Xmb.Column("game", "Game", "icons/icon_game.png");
        tv.wideRows = game.wideRows = true;

        WatchNext wn = host.watchNext();
        List<WatchNext.Item> queue = wn != null ? wn.all() : java.util.Collections.emptyList();
        Xmb.Column watchNextCol = null;
        if (!queue.isEmpty()) {
            // Dedicated Watch Next category column with its own resume/play icon
            watchNextCol = new Xmb.Column("watchnext", "Watch Next", "builtin:watchnext");
            watchNextCol.wideRows = true;
            for (WatchNext.Item item : queue) {
                watchNextCol.items.add(makeWatchNextItem(item, cat));
            }
        }

        if (cat.liveTv != null) {
            Xmb.Item live = new Xmb.Item("Live TV", "icons/icon_tv.png");
            Intent i = cat.liveTv;
            String fb = cat.liveTvFallbackPkg;
            live.action = () -> launch(i, fb);
            video.items.add(live);
        }
        for (Catalog.Input in : cat.inputs) {
            Xmb.Item it = new Xmb.Item(in.title, "icons/icon_game.png");
            it.sub = in.portLabel;
            if ("ps4".equals(in.console) || "ps5".equals(in.console)) {
                it.icon = "icons/icon_" + in.console + ".png";   // console silhouettes, drawn in the XMB's glyph style
                String track = "xmb/music/" + in.console + "_home.m4a";   // the console's own home-menu music
                if (HoverMusic.exists(ctx, track)) it.music = track;
            } else if (!in.game) {
                it.icon = "icons/icon_tv.png";
            }
            Intent i = in.intent;
            it.action = () -> launch(i, null);
            (in.game ? game : tv).items.add(it);
        }
        for (Catalog.App a : cat.apps) {
            if (host.hiddenApps().contains(a.pkg)) continue;
            Xmb.Item it = new Xmb.Item(a.label, null);
            it.pkg = a.pkg;
            it.removable = a.removable;
            it.art = a.banner != null ? a.banner : a.icon;
            it.wide = a.banner != null;
            Intent i = a.intent;
            it.action = () -> launch(i, null);
            switch (a.kind) {
                case MUSIC: music.items.add(it); break;
                case GAME: game.items.add(it); break;
                case VIDEO: video.items.add(it); break;
                default: tv.items.add(it); break;
            }
        }
        music.wideRows = allWide(music);
        video.wideRows = allWide(video);
        cols.add(music);
        if (watchNextCol != null) cols.add(watchNextCol);
        cols.add(video);
        cols.add(tv);
        cols.add(game);

        Xmb.Column net = new Xmb.Column("network", "Network", "icons/icon_network.png");
        Xmb.Item browser = new Xmb.Item("Internet Browser", "icons/icon_browser.png");
        browser.action = () -> launch(new Intent(ctx, BrowserActivity.class), null);
        net.items.add(browser);
        Xmb.Item search = new Xmb.Item("Internet Search", "icons/icon_inet_search.png");
        search.action = () -> launch(new Intent(ctx, BrowserActivity.class)
                .setData(Uri.parse("https://www.google.com/")), null);
        net.items.add(search);
        cols.add(net);

        Xmb.Column psn = new Xmb.Column("psn", "PlayStation®Network", "icons/tex_psn.png");
        psn.tint = false;
        psn.items.add(dummy("Account Management", "icons/icon_accountmanage.png", true));
        psn.items.add(dummy("What's New", "icons/whatsnew.png", false));
        psn.items.add(dummy("Trophy Collection", "icons/icon_trophy.png", true));
        psn.items.add(dummy("PlayStation®Store", "icons/store.png", false));
        cols.add(psn);

        Xmb.Column friends = new Xmb.Column("friends", "Friends", "icons/icon_friend.png");
        friends.items.add(dummy("Add Friend", "icons/icon_addfriend.png", true));
        friends.items.add(dummy("Players Met", "icons/icon_playermet.png", true));
        friends.items.add(dummy("Message Box", "icons/icon_mbox.png", true));
        cols.add(friends);

        int start = 0;
        String last = prefs.getString("column", "game");
        for (int i = 0; i < cols.size(); i++) if (cols.get(i).id.equals(last)) start = i;
        view.setColumns(cols, start);
    }

    private Xmb.Item makeWatchNextItem(WatchNext.Item item, Catalog cat) {
        Xmb.Item it = new Xmb.Item(item.title, "icons/icon_video.png");
        it.sub = item.appAndMeta();
        it.wide = true;
        it.watchNext = item;
        Intent intent = item.launchIntent(cat);
        String pkg = item.packageName;
        it.action = () -> launch(intent, pkg);
        return it;
    }

    /** The Triangle menu for a row: apps get Resume (if queued), Information and Hide. */
    private Xmb.Item optionsFor(Xmb.Item it) {
        if (it.pkg == null) return null;
        String pkg = it.pkg;
        WatchNext wn = host.watchNext();
        List<WatchNext.Item> appQueue = wn != null ? wn.forPackage(pkg) : java.util.Collections.emptyList();
        Xmb.Item o = new Xmb.Item(it.title, null);
        String[] base = AppActions.choices(it.removable);
        int extra = Math.min(3, appQueue.size());
        String[] choices = new String[extra + base.length];
        for (int i = 0; i < extra; i++) {
            choices[i] = "Resume: " + appQueue.get(i).title;
        }
        System.arraycopy(base, 0, choices, extra, base.length);
        o.options = () -> choices;
        o.pick = i -> {
            if (i < extra) {
                WatchNext.Item target = appQueue.get(i);
                launch(target.launchIntent(host.catalog()), target.packageName);
                return;
            }
            AppActions.run(base[i - extra], pkg, it.title, host, new AppActions.Feedback() {
                @Override public void say(String text) { view.notify(text); }

                @Override public void changed() { view.post(XmbTheme.this::rebuild); }
            });
        };
        return o;
    }

    private static boolean allWide(Xmb.Column c) {
        if (c.items.isEmpty()) return false;
        for (Xmb.Item it : c.items) if (!it.wide) return false;
        return true;
    }

    private Xmb.Item dummy(String title, String icon, boolean tint) {
        Xmb.Item it = new Xmb.Item(title, icon);
        it.tint = tint;
        it.action = () -> view.notify("You are not signed in to PlayStation®Network.");
        return it;
    }

    /** The late-firmware Settings column, each entry opening the matching TV Settings screen. */
    private Xmb.Column settingsColumn(Catalog cat) {
        Xmb.Column s = new Xmb.Column("settings", "Settings", "icons/icon_setting.png");
        Intent update = cat.launchIntentFor("com.sony.dtv.systemupdate");
        if (update == null) update = cat.setting(Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity");
        addSetting(s.items, "System Update", "icons/icon_update.png", update, false);

        Xmb.Item system = new Xmb.Item("System Settings", "icons/icon_system_setting.png");
        system.children = new ArrayList<>();
        addSetting(system.children, "Language", "icons/icon_setting_item.png", cat.setting(Settings.ACTION_LOCALE_SETTINGS, null), false);
        addSetting(system.children, "Apps", "icons/icon_setting_item.png", cat.setting(Settings.ACTION_APPLICATION_SETTINGS, ".AppsActivity"), false);
        addSetting(system.children, "Storage", "icons/icon_setting_item.png", cat.setting(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, null), false);
        addSetting(system.children, "Accessibility", "icons/icon_setting_item.png", cat.setting(Settings.ACTION_ACCESSIBILITY_SETTINGS, null), false);
        addSetting(system.children, "System Information", "icons/icon_setting_item.png", cat.setting(Settings.ACTION_DEVICE_INFO_SETTINGS, ".AboutActivity"), false);
        addSetting(system.children, "All Settings", "icons/icon_setting_item.png", cat.setting(Settings.ACTION_SETTINGS, ".MainSettings"), false);
        Xmb.Item sort = new Xmb.Item("App Sort", "icons/icon_setting_item.png");
        sort.value = () -> host.appSort().label;
        sort.options = com.oso.gameconsolehome.core.AppHistory.SortMode::labels;
        sort.pick = i -> {
            com.oso.gameconsolehome.core.AppHistory.SortMode[] modes = com.oso.gameconsolehome.core.AppHistory.SortMode.values();
            if (i >= 0 && i < modes.length) {
                com.oso.gameconsolehome.core.AppHistory.SortMode picked = modes[i];
                view.post(() -> {
                    host.setAppSort(picked);
                    view.notify("App sort: " + picked.label);
                });
            }
        };
        system.children.add(sort);
        Xmb.Item unhide = new Xmb.Item("Show Hidden Apps", "icons/icon_setting_item.png");
        unhide.value = () -> {
            int n = host.hiddenApps().count();
            return n == 0 ? "None hidden" : n + " hidden";
        };
        unhide.action = () -> {
            if (host.hiddenApps().count() == 0) return;
            host.hiddenApps().showAll();
            view.post(this::rebuild);
            view.notify("Hidden apps are shown again.");
        };
        system.children.add(unhide);
        if (!system.children.isEmpty()) s.items.add(system);

        s.items.add(themeSettings());
        addSetting(s.items, "Date and Time Settings", "icons/icon_datetime_setting.png", cat.setting(Settings.ACTION_DATE_SETTINGS, null), false);
        addSetting(s.items, "Accessory Settings", "icons/icon_accessory.png", cat.setting(Settings.ACTION_BLUETOOTH_SETTINGS, null), false);
        addSetting(s.items, "Display Settings", "icons/icon_display_setting.png", cat.setting(Settings.ACTION_DISPLAY_SETTINGS, null), true);
        addSetting(s.items, "Sound Settings", "icons/icon_sound_setting.png", cat.setting(Settings.ACTION_SOUND_SETTINGS, ".SoundActivity"), true);
        addSetting(s.items, "Security Settings", "icons/icon_security_setting.png", cat.setting(Settings.ACTION_SECURITY_SETTINGS, null), false);
        addSetting(s.items, "Network Settings", "icons/icon_network_setting.png", cat.setting(Settings.ACTION_WIFI_SETTINGS, null), false);
        return s;
    }

    private void addSetting(List<Xmb.Item> list, String title, String icon, Intent i, boolean panel) {
        if (i == null) return;
        Xmb.Item it = new Xmb.Item(title, icon);
        it.panel = panel;
        it.action = () -> launchPanel(i, panel);
        list.add(it);
    }

    private Xmb.Item themeSettings() {
        Xmb.Item t = new Xmb.Item("Theme Settings", "icons/icon_theme_setting.png");
        t.children = new ArrayList<>();

        Xmb.Item theme = new Xmb.Item("Theme", "icons/icon_setting_item.png");
        theme.value = () -> title();
        theme.options = () -> {
            List<String[]> all = host.themes();
            String[] o = new String[all.size()];
            for (int i = 0; i < o.length; i++) o[i] = all.get(i)[1];
            return o;
        };
        theme.pick = i -> {
            List<String[]> all = host.themes();
            if (i >= 0 && i < all.size()) host.switchTheme(all.get(i)[0]);
        };
        t.children.add(theme);

        Xmb.Item color = new Xmb.Item("Color", "icons/icon_setting_item.png");
        color.value = () -> {
            int m = prefs.getInt("color", -1);
            return m < 0 ? "Original" : MONTHS[m];
        };
        color.options = () -> {
            String[] o = new String[13];
            o[0] = "Original";
            System.arraycopy(MONTHS, 0, o, 1, 12);
            return o;
        };
        color.pick = i -> {
            prefs.edit().putInt("color", i - 1).apply();
            renderer.setFixedMonth(i - 1);
        };
        t.children.add(color);
        return t;
    }

    // ---------------------------------------------------------------- opening things

    private void open(Xmb.Item it) {
        if (it.action != null) it.action.run();
    }

    private void launchPanel(Intent i, boolean panel) {
        if (panel) {
            if (!host.launch(i, null)) view.notify("This setting isn't available.");
        } else {
            launch(i, null);
        }
    }

    /** Fade to black, then start it (the XMB's way into an app). */
    private void launch(Intent i, String fallbackPkg) {
        if (launching) return;
        launching = true;
        music.stop(false);
        view.curtain.to(1, 380, new android.view.animation.PathInterpolator(.22f, .61f, .36f, 1f));
        view.postDelayed(() -> {
            launching = false;
            if (!host.launch(i, fallbackPkg)) {
                view.curtain.to(0, 250, new android.view.animation.LinearInterpolator());
                view.notify("This can't be opened.");
            }
        }, 400);
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    public void onShown(boolean fromApp) {
        shown = true;
        idle.reset();
        view.touch();
        gl.onResume();
        startFrames();
        if (fromApp || view.curtain.to > 0) {
            view.curtain.set(1);
            view.curtain.to(0, 450, new android.view.animation.PathInterpolator(.22f, .61f, .36f, 1f));
        }
        if (!fromApp) view.reset();
    }

    @Override
    public void onHidden() {
        shown = false;
        music.stop(true);
        if (introRunning) endIntro();
        prefs.edit().putString("column", currentColumnId()).apply();
        gl.onPause();
    }

    private String currentColumnId() {
        String id = view.selectedColumnId();
        return id != null ? id : "game";
    }

    @Override
    public void onDestroy() {
        sfx.release();
        music.stop(true);
    }

    // ---------------------------------------------------------------- music while a console is selected

    private HoverMusic music;

    private void updateMusic() {
        Xmb.Item f = introRunning || launching || idle.dimmed() ? null : view.focused();
        music.follow(f, f != null ? f.music : null);
    }

    @Override
    public void onScreenOn() {
        if (shown && !introRunning) {
            view.curtain.set(1);
            view.curtain.to(0, 700, new android.view.animation.LinearInterpolator());
        }
    }

    @Override
    public boolean dispatchKey(KeyEvent e) {
        if (introRunning) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) skipIntro();
            return true;
        }
        if (launching) return true;
        // the screen saver: the first key only brightens the screen again
        if (idle.consume(e.getAction() == KeyEvent.ACTION_DOWN, () -> {
            view.curtain.to(0, 400, new android.view.animation.LinearInterpolator());
            view.touch();
        })) return true;
        return view.key(e);
    }

    /** The PS3's screen saver: after 10 minutes without a key, the screen dims. */
    private final Idle idle = new Idle(10 * 60_000);

    private void checkDim() {
        if (introRunning || launching) return;
        if (idle.tick()) view.curtain.to(0.7f, 2000, new android.view.animation.LinearInterpolator());
    }

    @Override
    public void onCatalogChanged() {
        rebuild();
    }

    // ---------------------------------------------------------------- frames

    private final Choreographer.FrameCallback frame = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long nanos) {
            if (!shown) return;
            if (introRunning) introFrame(); else checkDim();
            updateMusic();
            view.setIconTint(renderer.iconTint());
            if ((++frames & 1) == 0) gl.requestRender();
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    private void startFrames() {
        Choreographer.getInstance().removeFrameCallback(frame);
        Choreographer.getInstance().postFrameCallback(frame);
    }

    // ---------------------------------------------------------------- intro

    /**
     * The PS3's cold boot, drawn rather than played: MaXMB's keyframes, measured from captures
     * (src/js/intro.js) for the background and wave brightness, the PS mark and the "PS3" letters, then
     * the health warning seen in the reference video, then the menu fades in.
     */
    @Override
    public void playIntro() {
        android.util.Log.i("XmbIntro", "intro starts");
        introRunning = true;
        introStart = SystemClock.uptimeMillis();
        renderer.setForceOriginal(true);
        view.menuAlpha.set(0);
        view.curtain.set(0);
        sfx.boot(0.85f);
        hiB = hiK = 0;
        introFrame();
    }

    private float hiB, hiK;
    private static final float LOGO_END = 7.73f, WARN_IN = 7.9f, WARN_OUT = 11.4f, MENU_IN = 11.9f;

    private void introFrame() {
        float s = (SystemClock.uptimeMillis() - introStart) / 1000f;
        // MaXMB's lvl(): each level capped at 1 and held at its peak so far; the wave never darker than the
        // background. Past the logo, the background brightens a little under the warning (as in the video).
        hiB = Math.max(hiB, Math.min(1, at(BG, s)));
        hiK = Math.max(hiK, Math.min(1, at(WAVE, s)));
        float warnLift = s < LOGO_END ? 0 : s < WARN_IN + 0.8f ? (s - LOGO_END) / (WARN_IN + 0.8f - LOGO_END)
                : s < WARN_OUT ? 1 : Math.max(0, 1 - (s - WARN_OUT) / (MENU_IN - WARN_OUT));
        renderer.bgK = hiB * (1 + 0.3f * warnLift);
        renderer.waveK = Math.max(hiK, hiB);
        renderer.waveSat = at(WAVE_SAT, s);
        renderer.bgSat = at(BG_SAT, s);
        view.markA = at(MARK_A, s);
        view.pA = at(P_A, s);
        view.sA = at(S_A, s);
        view.tA = at(T_A, s);
        view.subA = at(SUB_A, s);
        view.warnA = s < WARN_IN ? 0 : s < WARN_IN + 0.5f ? (s - WARN_IN) / 0.5f
                : s < WARN_OUT ? 1 : Math.max(0, 1 - (s - WARN_OUT) / 0.5f);
        if (s >= MENU_IN) endIntro();
    }

    private void skipIntro() {
        android.util.Log.i("XmbIntro", "intro skipped by a key");
        sfx.stopBoot();
        endIntro();
    }

    private void endIntro() {
        android.util.Log.i("XmbIntro", "intro ends");
        introRunning = false;
        renderer.bgK = renderer.waveK = renderer.bgSat = renderer.waveSat = 1f;
        renderer.setForceOriginal(false);
        view.markA = view.pA = view.sA = view.tA = view.subA = view.warnA = 0;
        view.menuAlpha.to(1, 500, new android.view.animation.LinearInterpolator());
    }

    private static float at(float[][] tab, float s) {
        if (s <= tab[0][0]) return tab[0][1];
        for (int i = 1; i < tab.length; i++) {
            if (s <= tab[i][0]) {
                float t0 = tab[i - 1][0], v0 = tab[i - 1][1], t1 = tab[i][0], v1 = tab[i][1];
                return v0 + (v1 - v0) * ((s - t0) / (t1 - t0 == 0 ? 1 : t1 - t0));
            }
        }
        return tab[tab.length - 1][1];
    }

    // MaXMB intro.js keyframes: {seconds, value}
    private static final float[][] BG = {{0, 0}, {1.70f, 0}, {1.82f, 0.05f}, {2.02f, 0.15f}, {2.22f, 0.26f}, {2.42f, 0.38f},
            {2.62f, 0.48f}, {2.82f, 0.61f}, {3.02f, 0.80f}, {3.22f, 0.95f}, {3.42f, 1.10f}, {3.62f, 1.28f}, {3.82f, 1.43f},
            {4.03f, 1.56f}, {4.23f, 1.72f}, {4.43f, 1.86f}, {4.63f, 1.99f}, {4.83f, 2.16f}, {5.03f, 2.28f}, {5.23f, 2.41f},
            {5.43f, 2.50f}, {5.63f, 2.61f}, {5.73f, 2.63f}, {5.83f, 2.55f}, {5.93f, 2.38f}, {6.03f, 2.15f}, {6.13f, 1.88f},
            {6.23f, 1.59f}, {6.33f, 1.35f}, {6.43f, 1.10f}, {6.53f, 0.94f}, {6.63f, 0.90f}, {7.03f, 0.90f}, {7.33f, 0.93f},
            {7.53f, 0.97f}, {7.73f, 1}};
    private static final float[][] WAVE = {{0, 0}, {0.12f, 0.03f}, {0.22f, 0.12f}, {0.32f, 0.24f}, {0.42f, 0.32f}, {0.52f, 0.44f},
            {0.62f, 0.53f}, {0.72f, 0.59f}, {0.82f, 0.69f}, {0.92f, 0.8f}, {1.02f, 0.88f}, {1.12f, 0.97f}, {1.22f, 1.05f},
            {1.32f, 1.1f}, {1.42f, 1.15f}, {1.52f, 1.22f}, {1.62f, 1.25f}, {1.72f, 1.34f}, {2.62f, 1.36f}, {2.82f, 1.56f},
            {3.02f, 1.76f}, {3.22f, 1.88f}, {3.42f, 1.98f}, {3.62f, 2.12f}, {3.82f, 2.17f}, {4.03f, 2.29f}, {4.23f, 2.46f},
            {4.43f, 2.5f}, {4.63f, 2.54f}, {4.83f, 2.61f}, {5.03f, 2.69f}, {5.23f, 2.76f}, {5.43f, 2.86f}, {5.63f, 2.93f},
            {5.73f, 2.93f}, {5.83f, 2.8f}, {5.93f, 2.58f}, {6.03f, 2.29f}, {6.13f, 2.02f}, {6.23f, 1.68f}, {6.33f, 1.46f},
            {6.43f, 1.22f}, {6.53f, 1.08f}, {6.63f, 1.0f}, {7.73f, 1}};
    private static final float[][] WAVE_SAT = {{0, 0}, {0.5f, 0}, {1.2f, 0.3f}, {1.9f, 0.4f}, {2.4f, 0.5f}, {3.2f, 0.75f},
            {4.4f, 0.85f}, {5.8f, 0.85f}, {6.6f, 1}};
    private static final float[][] BG_SAT = {{0, 1}, {4.0f, 1}, {4.6f, 0.85f}, {5.8f, 0.85f}, {6.6f, 1}};
    private static final float[][] MARK_A = {{0, 0}, {1.70f, 0}, {1.82f, 0.04f}, {1.86f, 0.05f}, {1.92f, 0.1f}, {1.99f, 0.17f},
            {2.06f, 0.26f}, {2.12f, 0.34f}, {2.19f, 0.39f}, {2.26f, 0.42f}, {2.32f, 0.45f}, {2.39f, 0.49f}, {2.42f, 0.52f},
            {2.46f, 0.6f}, {2.49f, 0.68f}, {2.56f, 0.82f}, {2.59f, 0.92f}, {2.66f, 0.93f}, {2.72f, 0.96f}, {2.79f, 0.98f},
            {2.86f, 0.99f}, {3.0f, 1}, {4.09f, 1}, {4.12f, 0.99f}, {4.16f, 0.98f}, {4.19f, 0.95f}, {4.23f, 0.91f}, {4.26f, 0.85f},
            {4.29f, 0.8f}, {4.33f, 0.72f}, {4.36f, 0.66f}, {4.39f, 0.6f}, {4.43f, 0.48f}, {4.46f, 0.44f}, {4.49f, 0.38f},
            {4.53f, 0.32f}, {4.56f, 0.28f}, {4.59f, 0.23f}, {4.63f, 0.18f}, {4.66f, 0.17f}, {4.69f, 0.15f}, {4.73f, 0.13f},
            {4.76f, 0.11f}, {4.81f, 0.07f}, {4.86f, 0.06f}, {4.91f, 0.05f}, {4.96f, 0.04f}, {5.01f, 0.02f}, {5.11f, 0.01f},
            {5.16f, 0}};
    private static final float[][] P_A = {{0, 0}, {1.92f, 0}, {1.99f, 0.04f}, {2.06f, 0.06f}, {2.12f, 0.1f}, {2.16f, 0.13f},
            {2.19f, 0.19f}, {2.22f, 0.25f}, {2.26f, 0.31f}, {2.29f, 0.37f}, {2.32f, 0.48f}, {2.36f, 0.61f}, {2.39f, 0.72f},
            {2.42f, 0.82f}, {2.46f, 0.9f}, {2.49f, 0.95f}, {2.56f, 0.98f}, {2.66f, 0.99f}, {3.0f, 1}, {4.23f, 1}, {4.29f, 0.98f},
            {4.33f, 0.95f}, {4.36f, 0.92f}, {4.39f, 0.89f}, {4.43f, 0.84f}, {4.46f, 0.77f}, {4.49f, 0.67f}, {4.53f, 0.59f},
            {4.56f, 0.52f}, {4.59f, 0.43f}, {4.63f, 0.33f}, {4.66f, 0.27f}, {4.69f, 0.23f}, {4.73f, 0.19f}, {4.76f, 0.15f},
            {4.81f, 0.12f}, {4.86f, 0.09f}, {4.91f, 0.06f}, {4.96f, 0.05f}, {5.01f, 0.04f}, {5.06f, 0.02f}, {5.11f, 0.01f},
            {5.16f, 0}};
    private static final float[][] S_A = {{0, 0}, {1.96f, 0}, {1.99f, 0.02f}, {2.12f, 0.04f}, {2.16f, 0.06f}, {2.19f, 0.08f},
            {2.22f, 0.11f}, {2.26f, 0.13f}, {2.29f, 0.16f}, {2.32f, 0.24f}, {2.36f, 0.31f}, {2.39f, 0.42f}, {2.42f, 0.55f},
            {2.46f, 0.71f}, {2.49f, 0.86f}, {2.56f, 0.98f}, {2.66f, 0.98f}, {3.0f, 1}, {4.26f, 1}, {4.29f, 0.99f}, {4.33f, 0.96f},
            {4.39f, 0.93f}, {4.43f, 0.89f}, {4.46f, 0.84f}, {4.49f, 0.76f}, {4.53f, 0.69f}, {4.56f, 0.63f}, {4.59f, 0.55f},
            {4.63f, 0.45f}, {4.66f, 0.37f}, {4.69f, 0.32f}, {4.73f, 0.26f}, {4.76f, 0.21f}, {4.81f, 0.13f}, {4.86f, 0.08f},
            {4.91f, 0.05f}, {4.96f, 0.04f}, {5.01f, 0.03f}, {5.16f, 0}};
    private static final float[][] T_A = {{0, 0}, {2.09f, 0}, {2.12f, 0.02f}, {2.19f, 0.03f}, {2.22f, 0.05f}, {2.29f, 0.06f},
            {2.32f, 0.12f}, {2.36f, 0.16f}, {2.39f, 0.22f}, {2.42f, 0.29f}, {2.46f, 0.41f}, {2.49f, 0.57f}, {2.56f, 0.8f},
            {2.59f, 0.95f}, {2.69f, 0.96f}, {3.0f, 1}, {4.05f, 1}, {4.09f, 0.97f}, {4.16f, 0.95f}, {4.23f, 0.93f}, {4.26f, 0.9f},
            {4.29f, 0.86f}, {4.33f, 0.79f}, {4.36f, 0.74f}, {4.39f, 0.71f}, {4.43f, 0.64f}, {4.46f, 0.61f}, {4.49f, 0.55f},
            {4.53f, 0.5f}, {4.56f, 0.48f}, {4.59f, 0.45f}, {4.63f, 0.4f}, {4.66f, 0.36f}, {4.69f, 0.34f}, {4.73f, 0.3f},
            {4.76f, 0.27f}, {4.81f, 0.2f}, {4.86f, 0.15f}, {4.91f, 0.09f}, {4.96f, 0.07f}, {5.01f, 0.05f}, {5.06f, 0.03f},
            {5.1f, 0.02f}, {5.36f, 0.02f}, {5.41f, 0}};
    private static final float[][] SUB_A = {{0, 0}, {2.45f, 0}, {2.49f, 0.07f}, {2.56f, 0.18f}, {2.59f, 0.26f}, {2.66f, 0.39f},
            {2.72f, 0.48f}, {2.79f, 0.57f}, {2.86f, 0.64f}, {2.92f, 0.69f}, {3.0f, 0.71f}, {3.4f, 0.72f}, {3.49f, 0.79f},
            {3.56f, 0.87f}, {3.6f, 0.92f}, {3.86f, 0.95f}, {3.96f, 0.99f}, {4.0f, 1}, {4.2f, 1}, {4.23f, 0.99f}, {4.26f, 0.95f},
            {4.29f, 0.94f}, {4.33f, 0.87f}, {4.36f, 0.79f}, {4.39f, 0.77f}, {4.43f, 0.66f}, {4.49f, 0.54f}, {4.53f, 0.46f},
            {4.56f, 0.41f}, {4.59f, 0.38f}, {4.63f, 0.25f}, {4.66f, 0.2f}, {4.69f, 0.16f}, {4.73f, 0.14f}, {4.76f, 0.08f},
            {4.81f, 0.05f}, {4.91f, 0.03f}, {5.16f, 0}};
}
