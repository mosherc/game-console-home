package com.oso.gameconsolehome.themes.ps4;

import android.graphics.Canvas;
import android.view.KeyEvent;

/** A page over the home, under its title: what's inside it, which scales as pages change while the frame fades. */
abstract class Page {
    final String title;

    Page(String title) { this.title = title; }

    /** The contents changed, or the page is showing again: read them afresh. */
    void refresh(Ps4Model model) { }

    abstract void draw(Canvas c, long now, float alpha);

    /** A press or a repeat; back and the menus are handled before it gets here. */
    abstract void key(int k, KeyEvent e);

    /** Goes back within the page; false when there's nowhere, and so the page closes. */
    boolean back() { return false; }

    abstract boolean animating();

    /** Whether it leaves the foot of the screen for the button hints and the player. */
    boolean hasFooter() { return true; }
}
