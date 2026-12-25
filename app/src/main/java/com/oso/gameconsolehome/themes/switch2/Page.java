package com.oso.gameconsolehome.themes.switch2;

import android.graphics.Canvas;

/** A page over the home, down to the rule above the foot. */
abstract class Page {
    /** The contents changed, or the page is showing again: read them afresh. */
    void refresh(Model model) { }

    abstract void draw(Canvas c, long now, float alpha);

    /** A press or a repeat; back is handled before it gets here. */
    abstract void key(int k, boolean first);

    /** Goes back within the page; false when there's nowhere, and so the page closes. */
    boolean back() { return false; }

    /** What the buttons do, the last first. */
    String[][] hints() { return new String[][] {Ui.OK, Ui.BACK}; }

    abstract boolean animating();
}
