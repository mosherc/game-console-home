package com.oso.gameconsolehome.core;

import android.content.Intent;
import android.view.KeyEvent;
import android.view.View;

/**
 * One console's home screen: its intro and its menu. The launcher (the host) owns everything shared:
 * the session, the apps and inputs, settings links and launching; a theme only draws and navigates.
 */
public interface Theme {
    /** Everything a theme can ask of the launcher. */
    interface Host {
        android.content.Context context();
        Catalog catalog();
        /** Android TV Watch Next queue (cross-app and per-app). */
        WatchNext watchNext();
        /** Apps hidden from Home, shared by every theme. */
        HiddenApps hiddenApps();
        /** Current app sort order, persisted and shared across every theme. */
        AppHistory.SortMode appSort();
        /** Change the app sort order across all themes and refresh the current theme immediately. */
        void setAppSort(AppHistory.SortMode mode);
        /** Every theme the launcher has, in rotation order: {id, title}. */
        java.util.List<String[]> themes();
        /** Switch to another theme for the rest of this session (plays its intro). */
        void switchTheme(String id);
        /** Start an app, input or settings screen; false if nothing could open it. */
        boolean launch(Intent intent, String fallbackPkg);
        void toast(String text);
    }

    String id();

    /** Shown in theme pickers, e.g. "PlayStation 3". */
    String title();

    View createView(Host host);

    /** The menu is on screen again (start, or back from an app). */
    void onShown(boolean fromApp);

    void onHidden();

    void onDestroy();

    /** Play the power-on intro, then show the menu. */
    void playIntro();

    /** The screen came on while the menu was already showing (no new session). */
    void onScreenOn();

    boolean dispatchKey(KeyEvent e);

    /** Installed apps or inputs changed. */
    void onCatalogChanged();

    /** Watch Next queue or poster artwork changed. */
    default void onWatchNextChanged() { onCatalogChanged(); }
}
