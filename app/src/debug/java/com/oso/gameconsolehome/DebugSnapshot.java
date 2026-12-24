package com.oso.gameconsolehome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.HardwareRenderer;
import android.graphics.PixelFormat;
import android.graphics.RecordingCanvas;
import android.graphics.RenderNode;
import android.hardware.HardwareBuffer;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

import com.oso.gameconsolehome.core.AppHistory;
import com.oso.gameconsolehome.core.Catalog;
import com.oso.gameconsolehome.core.HiddenApps;
import com.oso.gameconsolehome.core.IntroTime;
import com.oso.gameconsolehome.core.Theme;
import com.oso.gameconsolehome.core.WatchNext;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Collections;
import java.util.List;

import androidx.annotation.RequiresApi;

/**
 * Debug builds only: draws a theme offscreen, after a few remote keys, into a PNG, so a theme can be
 * checked without taking over the TV. Nothing is launched: the snapshot's host only logs.
 *
 * {@code adb shell am broadcast -a com.oso.gameconsolehome.SNAPSHOT -p com.oso.gameconsolehome --es theme x360blades
 * --es keys RIGHT,DOWN,CENTER --es name shot}, then pull /sdcard/Android/data/com.oso.gameconsolehome/files/shot.png.
 */
public final class DebugSnapshot extends BroadcastReceiver {
    private static final String TAG = "DebugSnapshot";
    private static final long KEY_GAP_MS = 1000, SETTLE_MS = 1500, FRAME_MS = 33;

    @Override
    public void onReceive(Context c, Intent i) {
        PendingResult done = goAsync();
        Context app = c.getApplicationContext();
        Catalog catalog = Catalog.load(app, Collections.emptySet());
        HiddenApps hidden = new HiddenApps(app);
        WatchNext watchNext = new WatchNext(app, hidden);
        Theme.Host host = new Theme.Host() {
            @Override public Context context() { return app; }
            @Override public Catalog catalog() { return catalog; }
            @Override public WatchNext watchNext() { return watchNext; }
            @Override public HiddenApps hiddenApps() { return hidden; }
            @Override public AppHistory.SortMode appSort() { return AppHistory.SortMode.LAST_OPENED; }
            @Override public void setAppSort(AppHistory.SortMode mode) { }
            @Override public List<String[]> themes() { return MainActivity.themeList(); }
            @Override public void switchTheme(String id) { Log.i(TAG, "would switch to " + id); }
            @Override public boolean launch(Intent intent, String fallbackPkg) { Log.i(TAG, "would open " + intent); return true; }
            @Override public void toast(String text) { Log.i(TAG, "toast: " + text); }
        };
        Theme theme = MainActivity.create(i.getStringExtra("theme"));
        View v = theme.createView(host);
        if (i.getBooleanExtra("watch_next_demo", false)) {
            watchNext.setDemoMode(true, catalog, theme::onWatchNextChanged);
        } else {
            watchNext.refresh(catalog, theme::onWatchNextChanged);
        }
        // "intro": capture the startup instead of the menu ("settle" picks the moment, or "at" fixes it in
        // seconds, for a theme that reads it, however slowly the frames come)
        String at = i.getStringExtra("at");
        if (at != null) System.setProperty(IntroTime.HELD_AT, at);
        else System.clearProperty(IntroTime.HELD_AT);
        if (i.getBooleanExtra("intro", false)) theme.playIntro();
        int w = i.getIntExtra("width", 1920), h = i.getIntExtra("height", 1080);
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(frame);
        String keys = i.getStringExtra("keys");
        String[] list = keys == null || keys.isEmpty() ? new String[0] : keys.split(",");
        long settle = i.getLongExtra("settle", SETTLE_MS);
        long start = SystemClock.uptimeMillis();
        long end = start + list.length * KEY_GAP_MS + settle;
        String name = i.getStringExtra("name");
        Handler main = new Handler(Looper.getMainLooper());
        // draw every frame, as the screen would, so time-driven animations run their course
        main.post(new Runnable() {
            int sent;

            @Override
            public void run() {
                long now = SystemClock.uptimeMillis();
                if (sent < list.length && now - start >= (sent + 1) * KEY_GAP_MS - KEY_GAP_MS / 2) {
                    int code = KeyEvent.keyCodeFromString("KEYCODE_" + list[sent].trim());
                    theme.dispatchKey(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0));
                    theme.dispatchKey(new KeyEvent(now, now + 40, KeyEvent.ACTION_UP, code, 0));
                    sent++;
                }
                // views shown since the last frame (an overlay opening) need laying out, as a window would
                if (v.isLayoutRequested()) {
                    v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                    v.layout(0, 0, w, h);
                }
                frame.eraseColor(0);
                v.draw(canvas);
                if (now < end) {
                    main.postDelayed(this, FRAME_MS);
                    return;
                }
                File out = new File(app.getExternalFilesDir(null), (name != null ? name : "snapshot") + ".png");
                try (FileOutputStream f = new FileOutputStream(out)) {
                    // "bare": the screen alone, without an overlay on top of it (a theme's CRT glass), for comparing
                    // against a clean recording
                    View subject = i.getBooleanExtra("bare", false) && v instanceof ViewGroup ? ((ViewGroup) v).getChildAt(0) : v;
                    if (subject != v) {
                        frame.eraseColor(0);
                        subject.draw(canvas);
                    }
                    Bitmap shot = i.getBooleanExtra("gpu", false) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                            ? gpuFrame(subject, w, h) : frame;
                    shot.compress(Bitmap.CompressFormat.PNG, 100, f);
                    Log.i(TAG, "saved " + out);
                } catch (Exception e) {
                    Log.w(TAG, "can't save", e);
                }
                System.clearProperty(IntroTime.HELD_AT);
                theme.onDestroy();
                watchNext.release();
                done.finish();
            }
        });
    }

    /**
     * The view's last frame drawn on the GPU, as the screen draws it, for what only the GPU does (a theme's
     * blurs and recorded layers); the frames before it are drawn in software.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private static Bitmap gpuFrame(View v, int w, int h) {
        RenderNode root = new RenderNode("snapshot");
        root.setPosition(0, 0, w, h);
        RecordingCanvas rc = root.beginRecording(w, h);
        v.draw(rc);
        root.endRecording();
        try (ImageReader reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 1,
                HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE | HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)) {
            HardwareRenderer renderer = new HardwareRenderer();
            renderer.setSurface(reader.getSurface());
            renderer.setContentRoot(root);
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw();
            try (Image image = reader.acquireNextImage(); HardwareBuffer buffer = image.getHardwareBuffer()) {
                Bitmap wrapped = Bitmap.wrapHardwareBuffer(buffer, null);
                return wrapped.copy(Bitmap.Config.ARGB_8888, false);
            } finally {
                renderer.destroy();
            }
        }
    }
}
