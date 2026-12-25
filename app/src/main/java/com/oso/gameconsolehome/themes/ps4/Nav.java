package com.oso.gameconsolehome.themes.ps4;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.LauncherSettings;
import com.oso.gameconsolehome.core.WatchNext;

/** What the PS4's home, pages and menus ask of the theme. */
interface Nav {
    enum Sound { MOVE, SELECT, BACK, MENU_OPEN, MENU_CLOSE }

    enum Power { REST, TURN_OFF, RESTART }

    void sound(Sound s);

    /** Shows a page over the home, or over the page that's open. */
    void open(Page page);

    /** Leaves the page that's open for what was under it. */
    void back();

    void launch(HomeItem it);

    void watch(WatchNext.Item it);

    /** One of AppActions' choices, made for this app. */
    void act(HomeItem it, String choice);

    void power(Power choice);

    boolean musicOn();

    void toggleMusic();

    LauncherSettings launcher();

    WatchNext watchNext();
}
