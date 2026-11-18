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

/**
 * A transparent TextureView that renders the skinned Xbox avatar on its own GL thread: the idle plays on
 * a loop, and {@link #playFlourish} runs a one-off clip (the prop animation) before returning to idle.
 * The host positions and shows/hides the view; nothing is drawn while it is hidden.
 */
public final class AvatarView extends TextureView implements TextureView.SurfaceTextureListener {
    private static final String TAG = "AvatarView";

    private final AvatarRenderer renderer;
    private final String idleName, flourishName;
    private RenderThread thread;

    public AvatarView(Context ctx, String asset, String idleName, String flourishName) {
        super(ctx);
        this.renderer = new AvatarRenderer(ctx, asset);
        this.idleName = idleName;
        this.flourishName = flourishName;
        setOpaque(false);
        setSurfaceTextureListener(this);
    }

    /** Play the prop/flourish clip once, then fall back to the idle. Ignored until the model is ready. */
    public void playFlourish() {
        RenderThread t = thread;
        if (t != null) t.flourish = true;
    }

    /** Render only while active (the social pivot is showing); paused it does no GL work. */
    public void setRendering(boolean active) {
        RenderThread t = thread;
        if (t != null) t.active = active;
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
        if (t != null) t.finish();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) { }

    private final class RenderThread extends Thread {
        private final SurfaceTexture surfaceTexture;
        private volatile boolean running = true;
        volatile boolean active = true;
        private volatile int w, h, pendingW, pendingH;
        volatile boolean flourish;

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
                    if (!playingFlo && flo != null && (flourish || now >= nextFlo)) {
                        flourish = false;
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
            }
        }
    }
}
