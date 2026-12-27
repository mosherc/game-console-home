package com.oso.gameconsolehome.themes.wii;

import android.graphics.PointF;

/** Something on the console that has the remote: a part of the menu, a page, a dialog. */
interface Screen {
    /** A press or a repeat. */
    void key(int k, boolean first);

    /** Where the hand goes for what has the focus. */
    void point(PointF at);
}
