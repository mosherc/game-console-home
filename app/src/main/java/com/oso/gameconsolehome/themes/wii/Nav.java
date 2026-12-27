package com.oso.gameconsolehome.themes.wii;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.LauncherSettings;
import com.oso.gameconsolehome.core.WatchNext;

/** What the menu and its pages ask of the theme. */
interface Nav {
    /** HOVER is the hand reaching a button and LABEL its name popping up; OPEN and CLOSE are a channel's zoom. */
    enum Sound { HOVER, LABEL, SELECT, BACK, CLICK, PAGE, OPEN, CLOSE, BOARD, ALERT, HOME, HOME_CLOSE, STARTUP }

    enum Power { SLEEP, TURN_OFF, RESTART }

    void sound(Sound s);

    void ask(Dialog.Question question);

    /** A channel's banner, from its place among them. */
    void openChannel(int index);

    void openBoard();

    void openPage(Page page);

    /** The console's own menu again, from a banner, the board or the last page open. */
    void back();

    void launch(HomeItem it);

    void watch(WatchNext.Item it);

    /** One of AppActions' choices, made for this app. */
    void act(HomeItem it, String choice);

    /** Back on the menu from the SD card, which is where hidden apps are. */
    void restore(HomeItem it);

    void power(Power choice);

    LauncherSettings launcher();

    WatchNext watchNext();
}
