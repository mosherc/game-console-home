package com.oso.gameconsolehome;

import android.accessibilityservice.AccessibilityService;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Keys that need the whole system, not just the launcher. The remote's Settings key used to open the
 * stock launcher's panel, which only a privileged system app may provide; with the stock launcher
 * disabled this maps the key to TV Settings. And a computer keyboard's Esc is Back in every app (TV
 * Settings and others don't take Esc), so a keyboard alone can always find its way out.
 */
public class KeyHelperService extends AccessibilityService {
    @Override
    protected boolean onKeyEvent(KeyEvent e) {
        // no remote or controller sends Esc, so it's always a keyboard's
        if (e.getKeyCode() == KeyEvent.KEYCODE_ESCAPE) {
            if (e.getAction() == KeyEvent.ACTION_UP) performGlobalAction(GLOBAL_ACTION_BACK);
            return true;
        }
        if (e.getKeyCode() != KeyEvent.KEYCODE_SETTINGS) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            } catch (ActivityNotFoundException ignored) {
                return false;
            }
        }
        return true;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }
}
