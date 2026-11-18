package com.oso.gameconsolehome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.os.SystemClock;
import android.util.Log;
import android.view.Surface;

/**
 * Debug builds only: times how long a video takes from a new MediaPlayer to its first rendered frame,
 * muted and offscreen, so boot videos can be compared without taking over the TV.
 *
 * {@code adb shell am broadcast -a com.oso.gameconsolehome.PROBE_VIDEO -p com.oso.gameconsolehome --es asset blades/boot.webm}
 * (or {@code --es file /sdcard/...}); the result is logged under DebugVideoProbe.
 */
public final class DebugVideoProbe extends BroadcastReceiver {
    private static final String TAG = "DebugVideoProbe";

    @Override
    public void onReceive(Context c, Intent i) {
        PendingResult done = goAsync();
        String asset = i.getStringExtra("asset"), file = i.getStringExtra("file");
        long t0 = SystemClock.uptimeMillis();
        SurfaceTexture st = new SurfaceTexture(false);
        Surface surface = new Surface(st);
        MediaPlayer p = new MediaPlayer();
        Runnable finish = () -> {
            p.release();
            surface.release();
            st.release();
            done.finish();
        };
        try {
            if (asset != null) {
                try (AssetFileDescriptor fd = c.getAssets().openFd(asset)) {
                    p.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
                }
            } else {
                p.setDataSource(file);
            }
            p.setVolume(0, 0);
            p.setSurface(surface);
            p.setOnPreparedListener(mp -> {
                Log.i(TAG, (asset != null ? asset : file) + ": prepared after " + (SystemClock.uptimeMillis() - t0) + " ms");
                mp.start();
            });
            p.setOnInfoListener((mp, what, extra) -> {
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    Log.i(TAG, (asset != null ? asset : file) + ": first frame after " + (SystemClock.uptimeMillis() - t0) + " ms");
                    finish.run();
                }
                return false;
            });
            p.setOnErrorListener((mp, what, extra) -> {
                Log.w(TAG, "error " + what + "/" + extra);
                finish.run();
                return true;
            });
            p.prepareAsync();
        } catch (Exception e) {
            Log.w(TAG, "can't probe", e);
            finish.run();
        }
    }
}
