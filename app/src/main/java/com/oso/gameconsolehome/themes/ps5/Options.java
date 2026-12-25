package com.oso.gameconsolehome.themes.ps5;

import com.oso.gameconsolehome.core.AppActions;
import com.oso.gameconsolehome.core.HomeItem;

import java.util.ArrayList;
import java.util.List;

/** A tile's options menu, wherever the tile is (the home's row, a library): AppActions' choices in a Panel. */
final class Options {
    interface Actor {
        void sound(Home.Sound s);

        /** One of AppActions' choices, made for this item. */
        void act(HomeItem it, String choice);
    }

    private Options() {}

    /** Only apps have options; the inputs, Live TV and the theme's own pages don't. */
    static boolean has(HomeItem it) { return it.kind == HomeItem.Kind.APP; }

    /** Opens the menu for it with its top-left at (left, y), or with above, its bottom-left there. */
    static void open(Panel menu, HomeItem it, Actor actor, float left, float y, boolean above) {
        // Delete first as the console lists it; Hide set apart at the end, where the console keeps its toggle
        List<String> choices = new ArrayList<>();
        if (it.removable) choices.add(AppActions.DELETE);
        choices.add(AppActions.INFO);
        choices.add(AppActions.HIDE);
        List<Panel.Row> rows = new ArrayList<>();
        for (String ch : choices) rows.add(new Panel.Row(ch, null, null, ch.equals(AppActions.HIDE)));
        Panel.Listener l = new Panel.Listener() {
            @Override public void sound(Home.Sound s) { actor.sound(s); }

            @Override
            public void chosen(int i) {
                actor.sound(Home.Sound.MENU_CLOSE);
                actor.act(it, choices.get(i));
            }

            @Override public void dismissed() { actor.sound(Home.Sound.MENU_CLOSE); }
        };
        if (above) menu.openAbove(null, rows, 0, left, y, l);
        else menu.open(null, rows, 0, left, y, l);
        actor.sound(Home.Sound.MENU_OPEN);
    }
}
