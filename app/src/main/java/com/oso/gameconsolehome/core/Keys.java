package com.oso.gameconsolehome.core;

import android.view.KeyEvent;

/** The buttons a console's menu knows, as a TV remote, a controller or a keyboard sends them. */
public final class Keys {
    private Keys() {}

    public static boolean ok(int k) {
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
                || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
    }

    public static boolean back(int k) { return k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_BUTTON_B; }

    /** The Options button: the controller's Start, a remote's menu key, or X on a keyboard. */
    public static boolean options(int k) {
        return k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_BUTTON_START || k == KeyEvent.KEYCODE_BUTTON_X;
    }

    /** The PS button, as a controller, a remote or a keyboard's G sends it. */
    public static boolean guide(int k) {
        return k == KeyEvent.KEYCODE_BUTTON_MODE || k == KeyEvent.KEYCODE_GUIDE || k == KeyEvent.KEYCODE_PROG_YELLOW;
    }

    /** The first press of a key, not its repeats or its release. */
    public static boolean pressed(KeyEvent e) { return e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0; }
}
