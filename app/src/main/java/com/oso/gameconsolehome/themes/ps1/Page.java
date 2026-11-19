package com.oso.gameconsolehome.themes.ps1;

import android.content.Intent;
import android.graphics.Canvas;

/** One of Gran Turismo's screens, drawn in the 1280 x 720 layout. */
interface Page {
    void draw(Canvas c, long now);

    /** A remote key (KeyEvent.KEYCODE_...) pressed while this page shows; true if it used it. */
    boolean key(int code, long now);

    /** The track this page plays (0 for silence). */
    default int music() { return 0; }

    /** How long the page fades in from black after the cut (0 for a plain cut). */
    default long fadeInMs() { return 0; }

    /** What pages can ask of the screen that shows them. */
    interface Nav {
        /** Cut through black to page (it goes on the stack). */
        void go(Page page);

        /** Back to the page before (back from the first page does nothing). */
        void back();

        /** Back to the first page of the stack (the title). */
        void home();

        void sound(int which);

        void launch(Intent intent, String fallbackPkg);

        Ps1Data data();

        Gt gt();
    }

    /** The sounds pages ask for. */
    int CURSOR = 0, CONFIRM = 1, BACK = 2, MAP_CURSOR = 3, BUY = 4, START = 5, START_TEST = 6;
}
