package com.oso.gameconsolehome.core;

import android.view.KeyEvent;

/** What a key means in the two Pokemon worlds, which share their walking directions. */
public final class PokeKeys {
    public static final int DOWN = 0, UP = 1, LEFT = 2, RIGHT = 3;

    private PokeKeys() {}

    /** The direction a key walks, or -1. */
    public static int direction(int key) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_S:
                return DOWN;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_W:
                return UP;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_A:
                return LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_D:
                return RIGHT;
            default:
                return -1;
        }
    }

    public static int opposite(int direction) {
        switch (direction) {
            case DOWN: return UP;
            case UP: return DOWN;
            case LEFT: return RIGHT;
            default: return LEFT;
        }
    }

    public static boolean isOk(int key) {
        return key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                || key == KeyEvent.KEYCODE_NUMPAD_ENTER || key == KeyEvent.KEYCODE_BUTTON_A
                || key == KeyEvent.KEYCODE_SPACE;
    }

    public static boolean isBack(int key) {
        return key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_ESCAPE
                || key == KeyEvent.KEYCODE_BUTTON_B;
    }

    /** Whatever opens the Start menu. */
    public static boolean isMenu(int key) {
        return key == KeyEvent.KEYCODE_MENU || key == KeyEvent.KEYCODE_GUIDE
                || key == KeyEvent.KEYCODE_BOOKMARK || key == KeyEvent.KEYCODE_BUTTON_Y
                || key == KeyEvent.KEYCODE_BUTTON_START || key == KeyEvent.KEYCODE_BUTTON_MODE
                || key == KeyEvent.KEYCODE_BUTTON_X || key == KeyEvent.KEYCODE_I
                || key == KeyEvent.KEYCODE_INFO || key == KeyEvent.KEYCODE_SETTINGS
                || key == KeyEvent.KEYCODE_MEDIA_TOP_MENU || key == KeyEvent.KEYCODE_TV_CONTENTS_MENU;
    }
}
