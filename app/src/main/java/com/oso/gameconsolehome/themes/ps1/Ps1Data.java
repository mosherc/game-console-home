package com.oso.gameconsolehome.themes.ps1;

import android.content.Intent;

import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.Maker;

import java.util.ArrayList;
import java.util.List;

/** Everything the TV gives Gran Turismo's screens, rebuilt when apps or inputs change. */
final class Ps1Data {
    /** Every app shown (not hidden), in the launcher's order. */
    final List<App> apps = new ArrayList<>();
    /** The makers with the most apps, for the map's dealer spots (at most ten). */
    final List<Maker> makers = new ArrayList<>();
    final List<Catalog.Input> inputs = new ArrayList<>();
    Intent liveTv;
    String liveTvFallbackPkg;
    /** Free storage, in megabytes (the credits). */
    long freeMb;
    /** The last app opened from here (My Car), or "" for none. */
    String lastApp = "";
    /** When each app was last opened from here. */
    LaunchHistory history;
    /** Shared Watch Next store for cross-app and per-app queues. */
    WatchNext watchNext;
    Catalog catalog;
}
