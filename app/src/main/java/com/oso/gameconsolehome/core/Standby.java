package com.oso.gameconsolehome.core;

import android.content.ComponentName;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.animation.LinearInterpolator;

/**
 * A console's power menu on a launcher, which can't switch the TV off: rest mode ends in the TV's screen saver,
 * turning off goes dark until a key brings the console back through its boot, and a restart does so by itself.
 */
public final class Standby {
    /** How long a restart stays dark before the boot. */
    private static final long RESTART_MS = 2500;
    private static final long FALL_MS = 500, WAKE_MS = 700;

    private final Theme.Host host;
    private final Curtain curtain;
    private final Music music;
    private final Runnable boot;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable powerOnLater = this::powerOn;
    /** The screen is dark: what a key does then (null while awake). */
    private Runnable asleep;

    /** boot: plays the theme's intro. */
    public Standby(Theme.Host host, Curtain curtain, Music music, Runnable boot) {
        this.host = host;
        this.curtain = curtain;
        this.music = music;
        this.boot = boot;
    }

    public boolean asleep() { return asleep != null; }

    /** Rest mode has been chosen: keys do nothing while the theme shows it going; then call screenSaver. */
    public void rest() {
        music.pause();
        asleep = () -> { };
    }

    /** The picture has gone: the TV's screen saver takes over, or without one the screen stays dark. */
    public void screenSaver() {
        curtain.drop();
        Intent dream = new Intent(Intent.ACTION_MAIN).setComponent(
                new ComponentName("com.android.systemui", "com.android.systemui.Somnambulator"));
        if (host.launch(dream, null)) asleep = null;
        else asleep = this::wake;
    }

    public void turnOff() {
        music.pause();
        asleep = this::powerOn;
        curtain.to(1, FALL_MS, Tween.EASE);
    }

    public void restart() {
        music.pause();
        asleep = () -> { };
        curtain.to(1, FALL_MS, Tween.EASE);
        main.postDelayed(powerOnLater, RESTART_MS);
    }

    /** Back from rest mode with no screen saver: the home as it was. */
    private void wake() {
        asleep = null;
        curtain.touch();
        music.resume();
        curtain.to(0, WAKE_MS, new LinearInterpolator());
    }

    /** On again after turning off or restarting: the boot, then the home. */
    private void powerOn() {
        asleep = null;
        main.removeCallbacks(powerOnLater);
        // silence first, so resuming starts no track before the boot's sound
        music.play(0);
        music.resume();
        boot.run();
    }

    /** The menu is on screen: back from the screen saver, an app or the TV's own standby, so awake again. */
    public void shown() { asleep = null; }

    public void hidden() { main.removeCallbacks(powerOnLater); }

    /** Takes every key while the screen is dark, a first press waking it if it can. */
    public boolean takes(KeyEvent e) {
        if (asleep == null) return false;
        if (Keys.pressed(e)) asleep.run();
        return true;
    }
}
