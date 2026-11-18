package com.oso.gameconsolehome.core;

import android.view.InputDevice;
import android.view.KeyEvent;

/**
 * A computer keyboard as a controller, for every theme: its keys are translated to the remote and
 * gamepad keys the themes already understand. Only events from a typing keyboard are touched, so a TV
 * remote or a game controller works exactly as before, side by side with one.
 */
public final class KeyboardInput {
    /** What each key does, for the controls overlay: {keys, action}. */
    public static final String[][] CONTROLS = {
            {"Arrow keys", "Move"},
            {"Enter  /  Space", "Select  (A)"},
            {"Esc  /  Backspace", "Back  (B)"},
            {"G", "Guide"},
            {"X", "X button  (options)"},
            {"Y", "Y button"},
            {"M", "Menu"},
            {"Q  /  E", "Previous  /  next  (LB / RB)"},
            {"Tab", "Start"},
            {"H", "Show or hide these controls"}};

    /** The key that shows the controls. */
    public static final int HELP = KeyEvent.KEYCODE_H;

    private KeyboardInput() { }

    /** True for a full typing keyboard (a Mac's, a USB or Bluetooth one), not a remote or a gamepad. */
    public static boolean fromKeyboard(KeyEvent e) {
        InputDevice d = e.getDevice();
        return d != null && d.getKeyboardType() == InputDevice.KEYBOARD_TYPE_ALPHABETIC
                && (e.getSource() & InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD;
    }

    /** The event as the controller key it stands for, or the event itself if the key means nothing extra. */
    public static KeyEvent translate(KeyEvent e) {
        int to = map(e.getKeyCode());
        if (to == e.getKeyCode()) return e;
        return new KeyEvent(e.getDownTime(), e.getEventTime(), e.getAction(), to, e.getRepeatCount(),
                e.getMetaState(), e.getDeviceId(), e.getScanCode(), e.getFlags(), e.getSource());
    }

    private static int map(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_SPACE: case KeyEvent.KEYCODE_NUMPAD_ENTER: return KeyEvent.KEYCODE_ENTER;
            case KeyEvent.KEYCODE_ESCAPE: case KeyEvent.KEYCODE_DEL: return KeyEvent.KEYCODE_BACK;
            case KeyEvent.KEYCODE_G: return KeyEvent.KEYCODE_BUTTON_MODE;
            case KeyEvent.KEYCODE_X: return KeyEvent.KEYCODE_BUTTON_X;
            case KeyEvent.KEYCODE_Y: return KeyEvent.KEYCODE_BUTTON_Y;
            case KeyEvent.KEYCODE_M: return KeyEvent.KEYCODE_MENU;
            case KeyEvent.KEYCODE_Q: return KeyEvent.KEYCODE_BUTTON_L1;
            case KeyEvent.KEYCODE_E: return KeyEvent.KEYCODE_BUTTON_R1;
            case KeyEvent.KEYCODE_TAB: return KeyEvent.KEYCODE_BUTTON_START;
            default: return k;
        }
    }
}
