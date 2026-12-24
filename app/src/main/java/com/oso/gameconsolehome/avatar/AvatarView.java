package com.oso.gameconsolehome.avatar;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewGroup;

/**
 * A transparent TextureView that renders the skinned Xbox avatar on its own GL thread: the idle plays on
 * a loop, and now and then a one-off clip (the prop animation) plays before returning to idle.
 * The host positions and shows/hides the view; nothing is drawn while it is hidden.
 */
public final class AvatarView extends TextureView implements TextureView.SurfaceTextureListener {
    private static final String TAG = "AvatarView";

    private final AvatarRenderer renderer;
    private final String idleName, flourishName;
    private RenderThread thread;
    private int placedW, placedH;

    public AvatarView(Context ctx, String asset, String idleName, String flourishName) {
        super(ctx);
        this.renderer = new AvatarRenderer(ctx, asset);
        this.idleName = idleName;
        this.flourishName = flourishName;
        setOpaque(false);
        setSurfaceTextureListener(this);
    }

    /** Sits over the dashboard's figure each frame, at the same place and alpha; it renders only while shown. */
    public void place(float alpha, float x, float y, float w, float h) {
        boolean show = alpha > 0.02f && w > 1 && h > 1;
        RenderThread t = thread;
        if (t != null) t.active = show;
        if (!show) {
            if (getVisibility() != INVISIBLE) setVisibility(INVISIBLE);
            return;
        }
        int iw = Math.round(w), ih = Math.round(h);
        if (iw != placedW || ih != placedH) {
            placedW = iw;
            placedH = ih;
            // layout can't change during a draw pass, so apply it next frame
            post(() -> {
                ViewGroup.LayoutParams lp = getLayoutParams();
                lp.width = iw;
                lp.height = ih;
                setLayoutParams(lp);
            });
        }
        setX(x);
        setY(y);
        setAlpha(Math.min(1, alpha));
        if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
        thread = new RenderThread(st, w, h);
        thread.start();
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
        RenderThread t = thread;
        if (t != null) t.resize(w, h);
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        RenderThread t = thread;
        thread = null;
        if (t == null) return true;
        // the thread may be mid-frame on this texture, so it lets go of it once it has stopped
        t.finish();
        return !t.isAlive();
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) { }

    private final class RenderThread extends Thread {
        private final SurfaceTexture surfaceTexture;
        private volatile boolean running = true;
        volatile boolean active = true;
        private volatile int w, h, pendingW, pendingH;

        RenderThread(SurfaceTexture st, int w, int h) {
            super("AvatarGL");
            this.surfaceTexture = st;
            this.w = pendingW = w;
            this.h = pendingH = h;
        }

        void resize(int nw, int nh) {
            pendingW = nw;
            pendingH = nh;
        }

        void finish() {
            running = false;
        }

        /** Nanoseconds of idle before the next prop flourish: a comfortable 30 to 50 seconds. */
        private long floGap(java.util.Random rnd) {
            return (30_000L + rnd.nextInt(20_000)) * 1_000_000L;
        }

        @Override
        public void run() {
            EGLDisplay display = EGL14.EGL_NO_DISPLAY;
            EGLContext context = EGL14.EGL_NO_CONTEXT;
            EGLSurface surface = EGL14.EGL_NO_SURFACE;
            Surface win = null;
            try {
                display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
                int[] ver = new int[2];
                EGL14.eglInitialize(display, ver, 0, ver, 1);
                int[] cfgAttr = {
                        EGL14.EGL_RENDERABLE_TYPE, 0x40, // EGL_OPENGL_ES3_BIT_KHR
                        EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                        EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                        EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 16,
                        EGL14.EGL_NONE};
                EGLConfig[] cfg = new EGLConfig[1];
                int[] num = new int[1];
                EGL14.eglChooseConfig(display, cfgAttr, 0, cfg, 0, 1, num, 0);
                context = EGL14.eglCreateContext(display, cfg[0], EGL14.EGL_NO_CONTEXT,
                        new int[] {EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE}, 0);
                win = new Surface(surfaceTexture);
                surface = EGL14.eglCreateWindowSurface(display, cfg[0], win, new int[] {EGL14.EGL_NONE}, 0);
                EGL14.eglMakeCurrent(display, surface, surface, context);
                renderer.setup();
                renderer.resize(w, h);
                Gltf.Animation idle = renderer.animation(idleName);
                Gltf.Animation flo = flourishName != null ? renderer.animation(flourishName) : null;

                java.util.Random rnd = new java.util.Random();
                long start = System.nanoTime(), floStart = 0;
                long nextFlo = start + floGap(rnd);
                boolean playingFlo = false, wasPaused = false;
                while (running) {
                    if (!active) {
                        try {
                            Thread.sleep(60);
                        } catch (InterruptedException ignored) { }
                        wasPaused = true;
                        continue;
                    }
                    long now = System.nanoTime();
                    if (wasPaused) {
                        // resume with a fresh idle; don't fire the flourish straight away
                        wasPaused = false;
                        start = now;
                        playingFlo = false;
                        nextFlo = now + floGap(rnd);
                    }
                    if (pendingW != w || pendingH != h) {
                        w = pendingW;
                        h = pendingH;
                        renderer.resize(w, h);
                    }
                    // the prop clip is an occasional treat; the idle plays most of the time
                    if (!playingFlo && flo != null && now >= nextFlo) {
                        playingFlo = true;
                        floStart = now;
                    }
                    Gltf.Animation clip;
                    float t;
                    if (playingFlo) {
                        t = (now - floStart) / 1e9f;
                        if (t >= flo.duration) {
                            playingFlo = false;
                            start = now;
                            nextFlo = now + floGap(rnd);
                            clip = idle;
                            t = 0;
                        } else {
                            clip = flo;
                        }
                    } else {
                        clip = idle;
                        t = (now - start) / 1e9f;
                    }
                    renderer.drawFrame(clip, t, w, h, playingFlo);
                    if (!EGL14.eglSwapBuffers(display, surface)) break;
                }
            } catch (Throwable e) {
                Log.e(TAG, "avatar render thread stopped", e);
            } finally {
                if (display != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                    if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface);
                    if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context);
                    EGL14.eglTerminate(display);
                }
                if (win != null) win.release();
                if (!running) surfaceTexture.release();
            }
        }
    }
}
