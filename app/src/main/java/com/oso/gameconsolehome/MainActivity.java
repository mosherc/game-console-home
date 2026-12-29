package com.oso.gameconsolehome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.oso.gameconsolehome.themes.blades.BladesTheme;
import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HiddenApps;
import com.oso.gameconsolehome.core.KeyboardHelp;
import com.oso.gameconsolehome.core.KeyboardInput;
import com.oso.gameconsolehome.core.Session;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.xbox.Gamer;
import com.oso.gameconsolehome.xbox.XboxLive;
import com.oso.gameconsolehome.themes.gba.GbaTheme;
import com.oso.gameconsolehome.themes.gbc.GbcTheme;
import com.oso.gameconsolehome.themes.metro.MetroTheme;
import com.oso.gameconsolehome.themes.n64.N64Theme;
import com.oso.gameconsolehome.themes.nxe.NxeTheme;
import com.oso.gameconsolehome.themes.ps1.Ps1Theme;
import com.oso.gameconsolehome.themes.ps4.Ps4Theme;
import com.oso.gameconsolehome.themes.ps5.Ps5Theme;
import com.oso.gameconsolehome.themes.ps2.Ps2Theme;
import com.oso.gameconsolehome.themes.switch2.Switch2Theme;
import com.oso.gameconsolehome.themes.wii.WiiTheme;
import com.oso.gameconsolehome.themes.xmb.XmbTheme;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The launcher: the Home activity that hosts one console theme at a time. It owns what every theme shares
 * (the session and its theme rotation, the apps and inputs, launching) and hands the screen to the theme.
 */
public class MainActivity extends Activity implements Theme.Host {
    /** A built theme: its id, its name in theme pickers, and how to make one. */
    private static final class Entry {
        final String id, title;
        final Supplier<Theme> make;

        Entry(String id, String title, Supplier<Theme> make) {
            this.id = id;
            this.title = title;
            this.make = make;
        }
    }

    /** Every theme, in rotation order: by system, then by release. */
    private static final List<Entry> REGISTRY = Arrays.asList(
            new Entry(Ps1Theme.ID, Ps1Theme.TITLE, Ps1Theme::new),
            new Entry(Ps2Theme.ID, Ps2Theme.TITLE, Ps2Theme::new),
            new Entry(XmbTheme.ID, XmbTheme.TITLE, XmbTheme::new),
            new Entry(Ps4Theme.ID, Ps4Theme.TITLE, Ps4Theme::new),
            new Entry(Ps5Theme.ID, Ps5Theme.TITLE, Ps5Theme::new),
            new Entry(BladesTheme.ID, BladesTheme.TITLE, BladesTheme::new),
            new Entry(NxeTheme.ID, NxeTheme.TITLE, NxeTheme::new),
            new Entry(MetroTheme.ID, MetroTheme.TITLE, MetroTheme::new),
            new Entry(N64Theme.ID, N64Theme.TITLE, N64Theme::new),
            new Entry(GbcTheme.ID, GbcTheme.TITLE, GbcTheme::new),
            new Entry(GbaTheme.ID, GbaTheme.TITLE, GbaTheme::new),
            new Entry(WiiTheme.ID, WiiTheme.TITLE, WiiTheme::new),
            new Entry(Switch2Theme.ID, Switch2Theme.TITLE, Switch2Theme::new));
    private static final List<String[]> THEMES = new ArrayList<>();
    static {
        for (Entry e : REGISTRY) THEMES.add(new String[] {e.id, e.title});
    }

    private static final long APPS_SETTLE_MS = 400;

    private final Handler main = new Handler(Looper.getMainLooper());
    private static final String ASKED_WATCH_NEXT = "askedWatchNext";

    private FrameLayout frame;
    private KeyboardHelp keyboardHelp;
    private AppHistory appHistory;
    private Catalog catalog;
    private WatchNext watchNext;
    private Session session;
    private HiddenApps hidden;
    private Theme theme;
    private boolean started, launchedApp, catalogReordered, watchNextObserverRegistered;

    private final ContentObserver watchNextObserver = new ContentObserver(main) {
        @Override
        public void onChange(boolean selfChange) {
            refreshWatchNext();
        }
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                session.screenOff();
                return;
            }
            boolean fresh = session.screenOn();
            if (!started) return;
            if (fresh) {
                refreshXboxProfile();
                refreshWatchNext();
                ensureTheme();
                if (session.takeIntro()) theme.playIntro(); else theme.onScreenOn();
            } else {
                refreshWatchNext();
                theme.onScreenOn();
            }
        }
    };

    /**
     * Apps installed, updated or removed, and apps on adopted USB storage once the drive mounts. One update
     * sends several of these, and each reload draws every app's banner again, so a burst reloads once.
     */
    private final BroadcastReceiver appsReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            main.removeCallbacks(reloadCatalog);
            main.postDelayed(reloadCatalog, APPS_SETTLE_MS);
        }
    };
    private final Runnable reloadCatalog = () -> {
        loadCatalog();
        if (theme != null) theme.onCatalogChanged();
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        frame = new FrameLayout(this);
        FrameLayout root = new FrameLayout(this);
        root.addView(frame);
        keyboardHelp = new KeyboardHelp(this);
        root.addView(keyboardHelp);
        setContentView(root);
        hidden = new HiddenApps(this);
        appHistory = new AppHistory(this);
        Gamer.load(this);
        loadCatalog();
        watchNext = new WatchNext(this, hidden);
        watchNext.setArtListener(this::invalidateActiveView);
        registerWatchNextObserver();
        List<String> rotation = new ArrayList<>();
        for (String[] t : THEMES) rotation.add(t[0]);
        session = new Session(this, rotation);
        IntentFilter screen = new IntentFilter(Intent.ACTION_SCREEN_ON);
        screen.addAction(Intent.ACTION_SCREEN_OFF);
        ContextCompat.registerReceiver(this, screenReceiver, screen, ContextCompat.RECEIVER_NOT_EXPORTED);
        IntentFilter pk = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        pk.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pk.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pk.addDataScheme("package");
        ContextCompat.registerReceiver(this, appsReceiver, pk, ContextCompat.RECEIVER_NOT_EXPORTED);
        IntentFilter ext = new IntentFilter(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE);
        ext.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE);
        ContextCompat.registerReceiver(this, appsReceiver, ext, ContextCompat.RECEIVER_NOT_EXPORTED);
        ensureTheme();
        refreshXboxProfile();
        refreshWatchNext();
    }

    private void registerWatchNextObserver() {
        try {
            getContentResolver().registerContentObserver(WatchNext.URI_WATCH_NEXT, true, watchNextObserver);
            getContentResolver().registerContentObserver(WatchNext.URI_PREVIEW, true, watchNextObserver);
            watchNextObserverRegistered = true;
        } catch (Exception ignored) {
        }
    }

    private void invalidateActiveView() {
        if (frame != null) invalidateTree(frame);
    }

    private static void invalidateTree(View v) {
        v.invalidate();
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                invalidateTree(vg.getChildAt(i));
            }
        }
    }

    private void refreshWatchNext() {
        if (watchNext == null) return;
        watchNext.refresh(catalog, () -> {
            if (theme != null) theme.onWatchNextChanged();
            invalidateActiveView();
        });
    }

    /** Once a TV session (and at launch): the real Xbox profile, if there's a key for it. */
    private void refreshXboxProfile() {
        XboxLive.refresh(this, () -> {
            if (theme != null) theme.onCatalogChanged();
            frame.invalidate();
        });
    }

    private void loadCatalog() {
        Set<String> hidden = new HashSet<>(Arrays.asList(getResources().getStringArray(R.array.hidden_packages)));
        catalog = Catalog.load(this, hidden, appHistory);
    }

    /** Show the session's theme, if it isn't the one showing. Returns true if a new theme was created. */
    private boolean ensureTheme() { return ensureTheme(false); }

    /** fresh: make the theme anew even if it's the one showing (picking the current theme restarts it). */
    private boolean ensureTheme(boolean fresh) {
        String id = session.theme();
        if (!fresh && theme != null && theme.id().equals(id)) return false;
        if (theme != null) {
            if (started) theme.onHidden();
            theme.onDestroy();
        }
        theme = create(id);
        frame.removeAllViews();
        frame.addView(theme.createView(this));
        return true;
    }

    static Theme create(String id) {
        for (Entry e : REGISTRY) if (e.id.equals(id)) return e.make.get();
        return REGISTRY.get(0).make.get();
    }

    @Override
    protected void onStart() {
        super.onStart();
        PowerManager pm = getSystemService(PowerManager.class);
        session.catchUp(pm == null || pm.isInteractive());
        if (catalog.hasPackageChanges(this)) {
            loadCatalog();
            catalogReordered = true;
        }
        boolean recreated = ensureTheme();
        boolean reordered = catalogReordered;
        catalogReordered = false;
        started = true;
        if (reordered && !recreated) theme.onCatalogChanged();
        refreshWatchNext();
        theme.onShown(launchedApp);
        launchedApp = false;
        if (session.takeIntro()) theme.playIntro(); else askForWatchNext();
    }

    /** Asks once to read other apps' Watch Next shows, when no intro is playing: a no is never asked about again. */
    private void askForWatchNext() {
        SharedPreferences p = getSharedPreferences("launcher", MODE_PRIVATE);
        if (WatchNext.hasPermission(this) || p.getBoolean(ASKED_WATCH_NEXT, false)) return;
        p.edit().putBoolean(ASKED_WATCH_NEXT, true).apply();
        requestPermissions(new String[] {WatchNext.PERM_READ_TV_LISTINGS}, 0);
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (!watchNextObserverRegistered) registerWatchNextObserver();
        refreshWatchNext();
    }

    /**
     * Home pressed while Home is showing. Debug builds also take
     * {@code adb shell am start -n com.oso.gameconsolehome/.MainActivity --ez intro true} to replay the intro,
     * and {@code --es theme <id>} to switch theme.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (!BuildConfig.DEBUG || theme == null) return;
        String id = intent.getStringExtra("theme");
        if (intent.hasExtra("watch_next_demo")) {
            watchNext.setDemoMode(intent.getBooleanExtra("watch_next_demo", false), catalog, () -> {
                if (theme != null) theme.onWatchNextChanged();
                if (frame != null) frame.invalidate();
            });
        }
        if (id != null) switchTheme(id);
        else if (intent.getBooleanExtra("intro", false)) theme.playIntro();
    }

    @Override
    protected void onStop() {
        started = false;
        theme.onHidden();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(screenReceiver);
        unregisterReceiver(appsReceiver);
        main.removeCallbacksAndMessages(null);
        if (watchNextObserverRegistered) {
            getContentResolver().unregisterContentObserver(watchNextObserver);
            watchNextObserverRegistered = false;
        }
        watchNext.release();
        if (theme != null) theme.onDestroy();
        super.onDestroy();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (KeyboardInput.fromKeyboard(e)) {
            if (keyboardControls(e)) return true;
            e = KeyboardInput.translate(e);
        }
        if (theme != null && theme.dispatchKey(e)) return true;
        return super.dispatchKeyEvent(e);
    }

    /**
     * H shows the keyboard's controls and any key hides them; the first time a keyboard is used, a hint
     * says so. True if the key was used up here.
     */
    private boolean keyboardControls(KeyEvent e) {
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (keyboardHelp.showing()) {
            if (down && e.getRepeatCount() == 0) keyboardHelp.hide();
            return true;
        }
        if (e.getKeyCode() == KeyboardInput.HELP) {
            if (down && e.getRepeatCount() == 0) keyboardHelp.show();
            return true;
        }
        SharedPreferences p = getSharedPreferences("keyboard", MODE_PRIVATE);
        if (down && !p.getBoolean("hinted", false)) {
            p.edit().putBoolean("hinted", true).apply();
            toast("Using a keyboard? Press H to see its controls.");
        }
        return false;
    }

    // ---------------------------------------------------------------- Theme.Host

    @Override public Context context() { return this; }

    @Override public Catalog catalog() { return catalog; }

    @Override public WatchNext watchNext() { return watchNext; }

    @Override public HiddenApps hiddenApps() { return hidden; }

    @Override public AppHistory.SortMode appSort() { return appHistory.sortMode(); }

    @Override
    public void setAppSort(AppHistory.SortMode mode) {
        appHistory.setSortMode(mode);
        catalog.sortApps(appHistory);
        if (theme != null) theme.onCatalogChanged();
    }

    @Override public List<String[]> themes() { return THEMES; }

    static List<String[]> themeList() { return THEMES; }

    @Override
    public void switchTheme(String id) {
        session.pick(id);
        ensureTheme(true);
        if (started) {
            theme.onShown(false);
            theme.playIntro();
        }
    }

    @Override
    public boolean launch(Intent intent, String fallbackPkg) {
        String launchedPkg;
        try {
            if (intent == null) throw new ActivityNotFoundException();
            startActivity(new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            launchedPkg = packageOf(intent, fallbackPkg);
        } catch (ActivityNotFoundException | SecurityException e) {
            Intent fb = fallbackPkg != null ? catalog.launchIntentFor(fallbackPkg) : null;
            if (fb == null) return false;
            try {
                startActivity(fb.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                launchedPkg = packageOf(fb, fallbackPkg);
            } catch (ActivityNotFoundException | SecurityException e2) {
                return false;
            }
        }
        if (launchedPkg != null && catalog.app(launchedPkg) != null) {
            appHistory.opened(launchedPkg);
            catalog.sortApps(appHistory);
            catalogReordered = true;
        }
        launchedApp = true;
        return true;
    }

    private String packageOf(Intent intent, String fallbackPkg) {
        if (fallbackPkg != null && catalog != null && catalog.app(fallbackPkg) != null) {
            return fallbackPkg;
        }
        if (intent != null) {
            if (intent.getComponent() != null) return intent.getComponent().getPackageName();
            if (intent.getPackage() != null) return intent.getPackage();
        }
        return fallbackPkg;
    }

    @Override
    public void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }
}
