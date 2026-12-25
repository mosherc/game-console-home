package com.oso.gameconsolehome.themes.switch2;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.LauncherSettings;
import com.oso.gameconsolehome.core.WatchNext;

/** What the home, its pages and its sheets ask of the theme. */
interface Nav {
    /** The dock's icons each have their own; LIMIT is the cursor at the end of its way. */
    enum Sound {
        MOVE, LIMIT, SELECT, BACK, HOME, LAUNCH, USER,
        ONLINE, CHAT, NEWS, SHOP, ALBUM, SHARE, CONTROLLERS, CARDS, SETTINGS, SLEEP
    }

    enum Power { SLEEP, TURN_OFF, RESTART }

    void sound(Sound s);

    void open(Page page);

    void back();

    void ask(Sheet.Question question);

    void launch(HomeItem it);

    void watch(WatchNext.Item it);

    /** One of AppActions' choices, made for this app. */
    void act(HomeItem it, String choice);

    void power(Power choice);

    /** The TV's app store. */
    void store();

    /** The TV's screen saver, where its photos are. */
    void album();

    void wear(Palette palette);

    LauncherSettings launcher();

    WatchNext watchNext();
}
