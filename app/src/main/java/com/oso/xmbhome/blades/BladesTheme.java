package com.oso.xmbhome.blades;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.graphics.SurfaceTexture;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import com.oso.xmbhome.BrowserActivity;
import com.oso.xmbhome.R;
import com.oso.xmbhome.core.AppActions;
import com.oso.xmbhome.core.Catalog;
import com.oso.xmbhome.core.HoverMusic;
import com.oso.xmbhome.core.Idle;
import com.oso.xmbhome.core.Sfx;
import com.oso.xmbhome.core.Theme;
import com.oso.xmbhome.core.Tween;

import java.util.ArrayList;
import java.util.List;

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

    private TextureView video;
    private MediaPlayer player;

    @Override public String id() { return ID; }

    @Override public String title() { return TITLE; }

    @Override
    public View createView(Host h) {
        host = h;
        ctx = h.context();
        prefs = ctx.getSharedPreferences("blades", Context.MODE_PRIVATE);
        root = new FrameLayout(ctx);
        root.setBackgroundColor(Color.BLACK);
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
        guide.setPlayer(view.gamertag, view.gamerscore, view.gamerpic);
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

        Blade market = new Blade("marketplace", "marketplace", "Marketplace", MARKETPLACE);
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

        Blade live = new Blade("live", "xbox live", "Xbox LIVE", LIVE);
        live.bandTones = LIVE_BANDS;
        live.bodyColor = Color.rgb(224, 174, 68);
        live.card = gamerCard();
        live.selected = -1;
        live.logo = Blade.Logo.LIVE;
        live.liveTile = true;
        live.rows.add(row("Messages", "live_mail.png", LIVE_PITCH, this::noLive));
        live.rows.add(row("Friends", "live_friends.png", LIVE_PITCH, this::noLive));
        live.rows.add(row("Chat and IM", "live_chat.png", LIVE_PITCH, this::noLive));
        blades.add(live);

        Blade games = new Blade("games", "games", "Games", GAMES);
        games.bandTones = GAMES_BANDS;
        games.bodyColor = Color.rgb(77, 176, 68);
        games.card = gamerCard();
        games.selected = -1;
        games.logo = Blade.Logo.XBOX360;
        games.empty = "Consoles and games you add show up here.";
        Blade media = new Blade("media", "media", "Media", MEDIA);
        media.bandTones = MEDIA_BANDS;
        media.bodyColor = Color.rgb(84, 140, 210);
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
            if (in.game) pinnable(r, "input:" + in.id);
            (in.game ? games : media).rows.add(r);
        }
        // apps: games to Games; video, then music, then the rest to Media
        List<Blade.Row> video = new ArrayList<>(), audio = new ArrayList<>(), other = new ArrayList<>();
        for (Catalog.App a : cat.apps) {
            if (host.hiddenApps().contains(a.pkg)) continue;
            Blade.Row r = appRow(a);
            switch (a.kind) {
                case GAME: pinnable(r, "app:" + a.pkg); games.rows.add(r); break;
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
        Blade.Row inTray = trayRow(games);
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

    private Blade.Row trayRow(Blade games) {
        String key = prefs.getString("tray", null);
        for (Blade.Row r : games.rows) {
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
        Blade s = new Blade("system", "system", "System", SYSTEM);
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
            Blade.Row r = new Blade.Row(t[1], null, id.equals(ID) ? "The theme you're using." : "Switch to this theme until the TV turns off.");
            r.value = () -> id.equals(ID) ? "Current" : null;
            r.action = () -> { if (!id.equals(ID)) host.switchTheme(id); };
            themes.children.add(r);
        }
        s.rows.add(themes);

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

    private Blade.Row appRow(Catalog.App a) {
        Blade.Row r = new Blade.Row(a.label, null, "Press A to start " + a.label + ".");
        r.art = a.banner != null ? a.banner : a.icon;
        r.pkg = a.pkg;
        r.removable = a.removable;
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
    private android.graphics.Bitmap consoleArt(String console) {
        if (!"ps4".equals(console) && !"ps5".equals(console)) return null;
        try (java.io.InputStream in = ctx.getAssets().open("xmb/icons/icon_" + console + ".png")) {
            return android.graphics.BitmapFactory.decodeStream(in);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private void noLive() { notice("Xbox LIVE isn't", "available on this TV."); }

    /** An Xbox 360-style notification at the bottom of the screen. */
    private void notice(String line1, String line2) { view.notify(line1, line2, false); }

    /** X (Menu on a remote, or holding A) on an app: Information, Delete, Hide. */
    private Blade.Row optionsFor(Blade.Row r) {
        if (r.pkg == null) return null;
        Blade.Row o = new Blade.Row(r.title, null, null);
        o.children = new ArrayList<>();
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
            releasePlayer();
            removeVideo();
            introRunning = false;
            view.playOpen();
        }
        String id = view.currentId();
        if (id != null) prefs.edit().putString("blade", id).apply();
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        releasePlayer();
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
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && video != null) {
                if (player != null) player.pause();
                endVideo(true);
            }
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

    /** The gamer card, as a stop above a blade's rows: A on it opens the Guide, as the console's did. */
    private Blade.Row gamerCard() {
        Blade.Row r = new Blade.Row(view.gamertag, null, "Your gamer card.\nPress A to open the Xbox Guide.");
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
     * ends on), then the shutters part onto Xbox LIVE. Any key skips the video.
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
        releasePlayer();
        removeVideo();
        // the decoder takes a moment to start, so the player is prepared at once, alongside the surface
        prepareVideo();
        video = new TextureView(ctx);
        video.setOpaque(false);
        video.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                if (player == null) return;
                player.setSurface(new Surface(st));
                surfaceReady = true;
                startWhenReady();
            }

            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }

            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                releasePlayer();
                return true;
            }

            @Override public void onSurfaceTextureUpdated(SurfaceTexture st) { }
        });
        root.addView(video, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        main.postDelayed(videoTimeout, VIDEO_TIMEOUT_MS);
    }

    private final Runnable videoTimeout = () -> { if (video != null) endVideo(false); };
    private boolean prepared, surfaceReady;
    private long introAt;

    private void prepareVideo() {
        prepared = surfaceReady = false;
        introAt = android.os.SystemClock.uptimeMillis();
        try (AssetFileDescriptor fd = ctx.getAssets().openFd(BOOT_VIDEO)) {
            MediaPlayer p = new MediaPlayer();
            p.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build());
            p.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            p.setOnPreparedListener(mp -> {
                prepared = true;
                startWhenReady();
            });
            p.setOnInfoListener((mp, what, extra) -> {
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    Log.i(TAG, "boot video's first frame after " + (android.os.SystemClock.uptimeMillis() - introAt) + " ms");
                }
                return false;
            });
            p.setOnCompletionListener(mp -> endVideo(false));
            p.setOnErrorListener((mp, what, extra) -> {
                Log.w(TAG, "boot video error " + what + "/" + extra);
                endVideo(false);
                return true;
            });
            player = p;
            p.prepareAsync();
        } catch (Exception e) {
            Log.w(TAG, "can't play the boot video", e);
            main.post(() -> endVideo(false));
        }
    }

    /**
     * Plays once both the player and the surface are ready. The black curtain stays up behind the video
     * until it ends: the closed shutters must not show before the first frame.
     */
    private void startWhenReady() {
        if (player != null && prepared && surfaceReady) player.start();
    }

    /** The video is done (or skipped): it dissolves, then the shutters part. */
    private void endVideo(boolean skipped) {
        if (video == null || video.getTag() != null) return;
        Log.i(TAG, skipped ? "boot video skipped" : "boot video ends");
        main.removeCallbacks(videoTimeout);
        video.setTag("leaving");
        view.curtain.set(0);
        view.holdClosed();
        TextureView leaving = video;
        leaving.animate().alpha(0).setDuration(DISSOLVE_MS).withEndAction(() -> {
            releasePlayer();
            removeVideo();
            if (!shown && !introRunning) return;
            view.playOpen();
            sfx.play(closeSound);
            main.postDelayed(() -> {
                introRunning = false;
                idle.reset();
            }, BladesView.OPEN_MS);
            main.postDelayed(() -> {
                if (!shown) return;
                view.notify(view.gamertag, "signed in", true);
            }, BladesView.OPEN_MS + 300);
        }).start();
    }

    private void removeVideo() {
        if (video != null) {
            video.animate().cancel();
            root.removeView(video);
            video = null;
        }
    }

    private void releasePlayer() {
        if (player != null) {
            try { player.release(); } catch (RuntimeException ignored) { }
            player = null;
        }
    }
}
