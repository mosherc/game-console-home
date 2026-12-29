package com.oso.gameconsolehome.themes.n64;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.TextureView;

import java.util.ArrayDeque;
import java.util.Queue;

/**
 * Hosts the 60 FPS GLES3 render thread for all Super Mario 64 stages:
 * 1) Boot logos (spinning 3D N64 "N" logo -> 3D SUPER MARIO 64 logo + "It's-a me, Mario!")
 * 2) Interactive 3D Goddard Mario Head ("draggy face" title screen with gloved hand & spring physics)
 * 3) Peach's Castle 3D world with Mario movement, jumping, Lakitu/Mario camera, and painting dives.
 */
final class N64WorldView extends TextureView implements TextureView.SurfaceTextureListener {
    private static final String TAG = "N64WorldView";

    static final int STAGE_BOOT = 0;
    static final int STAGE_MARIO_HEAD = 1;
    static final int STAGE_WORLD = 2;

    interface Listener {
        void onBootAudioCue(int cue); // 0 = N64 chime, 1 = "It's-a me, Mario!"
        void onStageChanged(int stage);
        void onBootProgress(float elapsedSec);
        void onHeadHudChanged(float handX, float handY, boolean grabbing, boolean overFace,
                boolean overStart, float irisOpen, float timeSec);
        void onHeadBoingSfx();
        void onEnterCastleFromHead();
        void onWorldHudChanged(int focusedSlot, boolean nearToad, float irisOpen, float whiteFlash);
        void onJumpSfx(int combo);
        void onStepSfx();
        void onCameraSfx();
        void onTalkToad();
        void onPaintingDiveStarted(int slotIdx);
        void onPaintingLaunchReady(int slotIdx);
    }

    private static final float BOOT_DURATION = 5.45f;
    private static final float MARIO_RADIUS = 0.58f;
    private static final float GRAVITY = 36.0f;
    private static final float MAX_SPEED = 11.5f;

    private final Context ctx;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final N64Renderer renderer;
    private CastleCollision collision;

    private RenderThread thread;
    private volatile boolean active = true;
    private volatile boolean pausedForMenu = false;
    private volatile boolean closeCameraMode = false;

    // Key hold state
    private volatile boolean kUp, kDown, kLeft, kRight;
    private volatile boolean pendingJump;
    private volatile float pendingCamSnapDeg;
    private volatile boolean pendingCamRecenter;
    private volatile int activePaintingCount;

    // Stage state
    private volatile int stage = STAGE_WORLD;
    private volatile float bootElapsed;
    private boolean firedBootCue, firedMarioCue;

    // Mario Head draggy-face input state (supports BOTH TV-remote OK toggle-grab AND gamepad hold-and-drag!)
    private volatile float handX = 0.02f, handY = -0.02f;
    private volatile boolean okHeldOnHead;
    private volatile boolean headGrabToggled;
    private volatile boolean pendingGrabToggle, pendingGrabRelease;
    private volatile boolean pendingEnterCastleFromHead;
    private long headOkDownMs;
    private boolean headDraggedWhileHeld;

    // Pending painting bitmap uploads for GL thread
    private final Queue<PendingTex> pendingUploads = new ArrayDeque<>();
    private final Object uploadLock = new Object();

    private static final class PendingTex {
        final int slot;
        final Bitmap bmp;
        PendingTex(int slot, Bitmap bmp) { this.slot = slot; this.bmp = bmp; }
    }

    // Pending teleport in Peach's Castle
    private final Object warpLock = new Object();
    private boolean hasWarp;
    private float warpX, warpY, warpZ, warpYaw, warpCamYaw;
    private boolean warpOpenIris;

    N64WorldView(Context ctx, Listener listener) {
        super(ctx);
        this.ctx = ctx;
        this.listener = listener;
        this.renderer = new N64Renderer(ctx);
        setOpaque(true);
        setSurfaceTextureListener(this);
    }

    void setActive(boolean on) {
        active = on;
        if (!on) clearKeys();
    }

    void setPausedForMenu(boolean paused) {
        pausedForMenu = paused;
        if (paused) clearKeys();
    }

    void setCloseCameraMode(boolean close) { closeCameraMode = close; }
    boolean isCloseCameraMode() { return closeCameraMode; }

    void clearKeys() {
        kUp = kDown = kLeft = kRight = false;
        pendingJump = false;
        if (okHeldOnHead || headGrabToggled) {
            okHeldOnHead = false;
            headGrabToggled = false;
            pendingGrabRelease = true;
        }
    }

    int stage() { return stage; }

    /** Starts the full Super Mario 64 intro: N64 3D logo -> SM64 3D logo -> Mario Head screen. */
    void startFullIntro() {
        clearKeys();
        stage = STAGE_BOOT;
        bootElapsed = 0f;
        firedBootCue = false;
        firedMarioCue = false;
        requestWarp(CastleLayout.SPAWN_X, CastleLayout.SPAWN_Y, CastleLayout.SPAWN_Z,
                CastleLayout.SPAWN_YAW, CastleLayout.SPAWN_YAW, false);
        main.post(() -> listener.onStageChanged(STAGE_BOOT));
    }

    /** Jumps directly to the interactive 3D Mario Head ("draggy face") title screen. */
    void openMarioHeadScreen() {
        clearKeys();
        handX = 0.02f; handY = -0.02f;
        headGrabToggled = false;
        pendingEnterCastleFromHead = false;
        stage = STAGE_MARIO_HEAD;
        if (renderer.isReady()) renderer.marioHead().resetDeformation();
        main.post(() -> listener.onStageChanged(STAGE_MARIO_HEAD));
    }

    /** Skips the boot logo straight to the Mario Head title screen (just like pressing A in SM64). */
    void skipBootToMarioHead() {
        if (stage != STAGE_BOOT) return;
        openMarioHeadScreen();
    }

    /** Transitions from the Mario Head title screen into Peach's Castle with a star iris wipe. */
    void enterCastleFromHead() {
        if (stage != STAGE_MARIO_HEAD || pendingEnterCastleFromHead) return;
        clearKeys();
        pendingEnterCastleFromHead = true;
        main.post(listener::onEnterCastleFromHead);
    }

    void setActivePaintingCount(int count) {
        activePaintingCount = Math.max(0, Math.min(count, CastleLayout.SLOTS.length));
    }

    void queuePaintingBitmap(int slotIdx, Bitmap bmp) {
        synchronized (uploadLock) { pendingUploads.add(new PendingTex(slotIdx, bmp)); }
    }

    void warpToSpawn(boolean openIris) {
        requestWarp(CastleLayout.SPAWN_X, CastleLayout.SPAWN_Y, CastleLayout.SPAWN_Z,
                CastleLayout.SPAWN_YAW, CastleLayout.SPAWN_YAW, openIris);
    }

    void warpInFrontOfSlot(int slotIdx, boolean openIris) {
        if (slotIdx < 0 || slotIdx >= CastleLayout.SLOTS.length) {
            warpToSpawn(openIris);
            return;
        }
        CastleLayout.Slot sl = CastleLayout.SLOTS[slotIdx];
        float yawFacingPainting = (sl.yawDeg + 180f) % 360f;
        requestWarp(sl.frontX(3.2f), sl.floorY, sl.frontZ(3.2f), yawFacingPainting, yawFacingPainting, openIris);
    }

    private void requestWarp(float x, float y, float z, float marioYaw, float camYaw, boolean openIris) {
        synchronized (warpLock) {
            warpX = x; warpY = y; warpZ = z;
            warpYaw = marioYaw; warpCamYaw = camYaw;
            warpOpenIris = openIris;
            hasWarp = true;
        }
    }

    /**
     * Key handling on the interactive 3D Mario Head screen.
     * Supports BOTH TV remotes (tap OK on Mario's face to grab, move Arrows to stretch, tap OK again
     * to let go with Boing!) and gamepads/keyboards (hold OK + Arrows to stretch, release to Boing!).
     * Pressing Start/Back/Menu, or tapping OK on the bottom-left START wordmark, enters Peach's Castle.
     */
    boolean handleMarioHeadKey(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean up = e.getAction() == KeyEvent.ACTION_UP;
        boolean first = down && e.getRepeatCount() == 0;

        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_W:
                kUp = down;
                if (down && (okHeldOnHead || headGrabToggled)) headDraggedWhileHeld = true;
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_S:
                kDown = down;
                if (down && (okHeldOnHead || headGrabToggled)) headDraggedWhileHeld = true;
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_A:
                kLeft = down;
                if (down && (okHeldOnHead || headGrabToggled)) headDraggedWhileHeld = true;
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_D:
                kRight = down;
                if (down && (okHeldOnHead || headGrabToggled)) headDraggedWhileHeld = true;
                return true;
            case KeyEvent.KEYCODE_BUTTON_START:
            case KeyEvent.KEYCODE_TAB:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (first) enterCastleFromHead();
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_SPACE:
                if (first) {
                    if (isOverStartButton(handX, handY)) {
                        enterCastleFromHead();
                        return true;
                    }
                    okHeldOnHead = true;
                    headOkDownMs = SystemClock.uptimeMillis();
                    if (headGrabToggled) {
                        // Second tap of OK releases the grabbed feature with elastic Boing!
                        headGrabToggled = false;
                        pendingGrabRelease = true;
                    } else {
                        headDraggedWhileHeld = false;
                        pendingGrabToggle = true;
                    }
                } else if (up && okHeldOnHead) {
                    long heldMs = SystemClock.uptimeMillis() - headOkDownMs;
                    okHeldOnHead = false;
                    // If user held OK and dragged simultaneously (gamepad/keyboard), release on key-up!
                    if (headGrabToggled && headDraggedWhileHeld && heldMs >= 260) {
                        headGrabToggled = false;
                        pendingGrabRelease = true;
                    }
                }
                return true;
            default:
                return false;
        }
    }

    private static boolean isOverStartButton(float hx, float hy) {
        return hx < -0.36f && hy < -0.52f;
    }

    /** Key handling inside Peach's Castle 3D world. */
    boolean handleWorldKey(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean first = down && e.getRepeatCount() == 0;

        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_W:
                kUp = down; return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_S:
                kDown = down; return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_A:
                kLeft = down; return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_D:
                kRight = down; return true;
            case KeyEvent.KEYCODE_BUTTON_L1:
            case KeyEvent.KEYCODE_Q:
                if (first) pendingCamSnapDeg -= 45f;
                return true;
            case KeyEvent.KEYCODE_BUTTON_R1:
            case KeyEvent.KEYCODE_E:
                if (first) pendingCamSnapDeg += 45f;
                return true;
            case KeyEvent.KEYCODE_BUTTON_Y:
                if (first) pendingCamRecenter = true;
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_SPACE:
                if (first) pendingJump = true;
                return true;
            default:
                return false;
        }
    }

    // ---------------------------------------------------------------- TextureView lifecycle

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
        t.finish();
        return !t.isAlive();
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) { }

    // ---------------------------------------------------------------- GL + 60 Hz Simulation Thread

    private final class RenderThread extends Thread {
        private final SurfaceTexture surfaceTexture;
        private volatile boolean running = true;
        private volatile int w, h, pendingW, pendingH;

        // Mario Head title screen state
        private float headTime = 0f;
        private float headIris = 0f;
        private float headIrisVel = 0f;
        private int lastStage = -1;

        // Mario castle physics state
        private float mx = CastleLayout.SPAWN_X, my = CastleLayout.SPAWN_Y, mz = CastleLayout.SPAWN_Z;
        private float mvx, mvy, mvz;
        private float mYaw = CastleLayout.SPAWN_YAW;
        private float mPitch = 0f;
        private float floorY = CastleLayout.SPAWN_Y;
        private boolean grounded = true;
        private int jumpCombo = 0;
        private float landTimer = 1.0f;
        // Recent D-pad direction memory so TV remote users can lift thumb off arrow -> tap OK for a directional jump!
        private float lastMoveX = 0f, lastMoveZ = -1f;
        private float lastMoveTimer = 0f;
        private float stepAccum = 0f;
        private float animTime = 0f;
        private int lastAnim = 0;

        // Lakitu camera state
        private float camYaw = CastleLayout.SPAWN_YAW;
        private float camTargetYaw = CastleLayout.SPAWN_YAW;
        private float camX, camY, camZ;
        private float lookX, lookY, lookZ;
        private boolean camInit = false;

        // Painting dive state
        private int divingSlot = -1;
        private float diveTimer = 0f;
        private float diveStartX, diveStartY, diveStartZ;
        private boolean diveLaunchSent = false;
        private int ripplingSlot = -1;
        private float rippleTime = 0f;
        private float rippleAmp = 0f;

        // World iris & flash
        private float iris = 1f;
        private float irisVel = 0f;
        private float whiteFlash = 0f;

        private int lastHudSlot = -2;
        private boolean lastHudToad = false;
        private float lastHudIris = -1f, lastHudFlash = -1f;
        private float totalTime = 0f;

        private final N64Renderer.FrameState frame = new N64Renderer.FrameState();
        private final float[] tmpPos = new float[3];

        RenderThread(SurfaceTexture st, int w, int h) {
            super("N64GL");
            this.surfaceTexture = st;
            this.w = pendingW = w;
            this.h = pendingH = h;
        }

        void resize(int nw, int nh) { pendingW = nw; pendingH = nh; }
        void finish() { running = false; }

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
                        EGL14.EGL_RENDERABLE_TYPE, 0x40,
                        EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                        EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                        EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 24,
                        EGL14.EGL_NONE};
                EGLConfig[] cfg = new EGLConfig[1];
                int[] num = new int[1];
                EGL14.eglChooseConfig(display, cfgAttr, 0, cfg, 0, 1, num, 0);
                if (num[0] == 0) {
                    cfgAttr[13] = 16;
                    EGL14.eglChooseConfig(display, cfgAttr, 0, cfg, 0, 1, num, 0);
                }
                context = EGL14.eglCreateContext(display, cfg[0], EGL14.EGL_NO_CONTEXT,
                        new int[] {EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE}, 0);
                win = new Surface(surfaceTexture);
                surface = EGL14.eglCreateWindowSurface(display, cfg[0], win, new int[] {EGL14.EGL_NONE}, 0);
                EGL14.eglMakeCurrent(display, surface, surface, context);

                collision = CastleCollision.load(ctx, "n64/castle_col.bin");
                renderer.setup();
                renderer.resize(w, h);

                long prevNs = System.nanoTime();
                while (running) {
                    if (!active) {
                        try { Thread.sleep(50); } catch (InterruptedException ignored) { }
                        prevNs = System.nanoTime();
                        continue;
                    }
                    long nowNs = System.nanoTime();
                    float dt = Math.min(0.05f, Math.max(0.001f, (nowNs - prevNs) / 1e9f));
                    prevNs = nowNs;

                    if (pendingW != w || pendingH != h) {
                        w = pendingW; h = pendingH;
                        renderer.resize(w, h);
                    }
                    drainPaintingUploads();

                    int curStage = stage;
                    if (curStage != lastStage) {
                        lastStage = curStage;
                        if (curStage == STAGE_MARIO_HEAD) {
                            headTime = 0f;
                            headIris = 0f;
                            headIrisVel = 2.6f; // Classic SM64 Star Iris open onto Mario's head
                            renderer.marioHead().resetDeformation();
                        } else if (curStage == STAGE_WORLD) {
                            iris = 0f;
                            irisVel = 1.95f;
                            camInit = false;
                        }
                    }

                    if (curStage == STAGE_BOOT) {
                        stepBoot(dt);
                        renderer.drawIntro(bootElapsed);
                    } else if (curStage == STAGE_MARIO_HEAD) {
                        stepMarioHead(dt);
                        renderer.drawMarioHead(headTime, handX, handY, dt);
                    } else {
                        stepWorld(dt);
                        renderer.drawWorld(frame);
                    }

                    if (!EGL14.eglSwapBuffers(display, surface)) break;
                }
            } catch (Throwable t) {
                Log.e(TAG, "N64 render loop stopped", t);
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

        private void drainPaintingUploads() {
            while (true) {
                PendingTex pt;
                synchronized (uploadLock) { pt = pendingUploads.poll(); }
                if (pt == null) break;
                renderer.setPaintingBitmap(pt.slot, pt.bmp);
            }
        }

        private void stepBoot(float dt) {
            if (!firedBootCue) {
                firedBootCue = true;
                main.post(() -> listener.onBootAudioCue(0));
            }
            bootElapsed += dt;
            if (!firedMarioCue && bootElapsed >= 3.30f) {
                firedMarioCue = true;
                main.post(() -> listener.onBootAudioCue(1));
            }
            final float e = bootElapsed;
            main.post(() -> listener.onBootProgress(e));
            if (bootElapsed >= BOOT_DURATION) {
                stage = STAGE_MARIO_HEAD;
                handX = 0.02f; handY = -0.02f;
                headGrabToggled = false;
                pendingEnterCastleFromHead = false;
                main.post(() -> listener.onStageChanged(STAGE_MARIO_HEAD));
            }
        }

        private void stepMarioHead(float dt) {
            headTime += dt;
            float speed = 1.18f;
            float moveX = ((kRight ? 1f : 0f) - (kLeft ? 1f : 0f)) * speed * dt;
            float moveY = ((kUp ? 1f : 0f) - (kDown ? 1f : 0f)) * speed * dt;
            if (moveX != 0f || moveY != 0f) {
                handX = Math.max(-0.88f, Math.min(0.88f, handX + moveX));
                handY = Math.max(-0.86f, Math.min(0.86f, handY + moveY));
                if (okHeldOnHead || headGrabToggled) headDraggedWhileHeld = true;
            }

            MarioHeadMesh hm = renderer.marioHead();
            if (pendingGrabToggle) {
                pendingGrabToggle = false;
                if (hm.beginGrab(handX, handY, renderer.aspect())) {
                    headGrabToggled = true;
                } else {
                    // Tapped OK off in empty space away from Mario's face -> enter Peach's Castle
                    headGrabToggled = false;
                    enterCastleFromHead();
                }
            }
            if (pendingGrabRelease) {
                pendingGrabRelease = false;
                boolean wasGrabbing = hm.isGrabbing();
                hm.releaseGrab();
                if (wasGrabbing) {
                    main.post(listener::onHeadBoingSfx);
                }
            }

            if (pendingEnterCastleFromHead) {
                headIrisVel = -2.4f;
                headIris = Math.max(0f, headIris + headIrisVel * dt);
                if (headIris <= 0.005f) {
                    pendingEnterCastleFromHead = false;
                    stage = STAGE_WORLD;
                    requestWarp(CastleLayout.SPAWN_X, CastleLayout.SPAWN_Y, CastleLayout.SPAWN_Z,
                            CastleLayout.SPAWN_YAW, CastleLayout.SPAWN_YAW, true);
                    main.post(() -> listener.onStageChanged(STAGE_WORLD));
                }
            } else if (headIrisVel != 0f) {
                headIris = Math.max(0f, Math.min(1f, headIris + headIrisVel * dt));
                if (headIris >= 1f) headIrisVel = 0f;
            }

            final float hx = handX, hy = handY, hi = headIris, ht = headTime;
            final boolean gr = hm.isGrabbing();
            final boolean overFace = !gr && hm.isOverFace(hx, hy, renderer.aspect());
            final boolean overStart = !gr && isOverStartButton(hx, hy);
            main.post(() -> listener.onHeadHudChanged(hx, hy, gr, overFace, overStart, hi, ht));
        }

        private void stepWorld(float dt) {
            totalTime += dt;

            synchronized (warpLock) {
                if (hasWarp) {
                    mx = warpX; my = warpY; mz = warpZ;
                    mvx = mvy = mvz = 0f;
                    mYaw = warpYaw;
                    camYaw = camTargetYaw = warpCamYaw;
                    floorY = warpY;
                    grounded = true;
                    divingSlot = -1;
                    diveTimer = 0f;
                    diveLaunchSent = false;
                    whiteFlash = 0f;
                    camInit = false;
                    if (warpOpenIris) {
                        iris = 0f;
                        irisVel = 2.1f;
                    } else {
                        iris = 1f;
                        irisVel = 0f;
                    }
                    hasWarp = false;
                }
            }

            if (irisVel != 0f) {
                iris = Math.max(0f, Math.min(1f, iris + irisVel * dt));
                if (iris <= 0f || iris >= 1f) irisVel = 0f;
            }

            if (rippleAmp > 0.002f) {
                rippleTime += dt;
                rippleAmp *= (float) Math.pow(0.28, dt);
            } else {
                rippleAmp = 0f;
            }

            float snap = pendingCamSnapDeg;
            if (snap != 0f) {
                pendingCamSnapDeg = 0f;
                camTargetYaw = normDeg(camTargetYaw + snap);
                main.post(listener::onCameraSfx);
            }
            if (pendingCamRecenter) {
                pendingCamRecenter = false;
                camTargetYaw = mYaw;
                main.post(listener::onCameraSfx);
            }

            int focusedSlot = findFocusedPainting();
            boolean nearToad = isNearToad();

            if (divingSlot >= 0) {
                stepPaintingDive(dt);
            } else if (!pausedForMenu) {
                stepMario(dt, focusedSlot, nearToad);
            }

            updateCamera(dt);

            frame.timeSec = totalTime;
            frame.camX = camX; frame.camY = camY; frame.camZ = camZ;
            frame.lookX = lookX; frame.lookY = lookY; frame.lookZ = lookZ;
            frame.marioX = mx; frame.marioY = my; frame.marioZ = mz;
            frame.marioYawDeg = mYaw;
            frame.marioFloorY = floorY;
            frame.marioVisible = divingSlot < 0 || diveTimer < 0.34f;
            frame.marioScale = divingSlot >= 0 ? 0.30f * Math.max(0.05f, 1f - Math.max(0f, (diveTimer - 0.14f) / 0.22f)) : 0.30f;
            frame.marioAnim = pickAnimId();
            float targetPitch = (frame.marioAnim == 2 && grounded) ? 10.5f : 0f;
            mPitch += (targetPitch - mPitch) * Math.min(1f, 12f * dt);
            frame.marioPitchDeg = mPitch;
            if (frame.marioAnim != lastAnim) {
                lastAnim = frame.marioAnim;
                animTime = 0f;
            }
            if (!pausedForMenu) animTime += dt * animSpeed(frame.marioAnim);
            frame.marioAnimTime = animTime;
            frame.toadWaving = !pausedForMenu && (nearToad || (Math.sin(totalTime * 0.7) > 0.35));
            frame.activePaintingCount = activePaintingCount;
            frame.focusedSlot = divingSlot >= 0 ? divingSlot : focusedSlot;
            frame.ripplingSlot = ripplingSlot;
            frame.rippleTime = rippleTime;
            frame.rippleAmp = rippleAmp;

            int hudSlot = divingSlot >= 0 ? divingSlot : focusedSlot;
            boolean hudToad = divingSlot < 0 && nearToad;
            if (hudSlot != lastHudSlot || hudToad != lastHudToad
                    || Math.abs(iris - lastHudIris) > 0.008f
                    || Math.abs(whiteFlash - lastHudFlash) > 0.008f) {
                lastHudSlot = hudSlot;
                lastHudToad = hudToad;
                lastHudIris = iris;
                lastHudFlash = whiteFlash;
                final int fs = hudSlot;
                final boolean nt = hudToad;
                final float ir = iris, wf = whiteFlash;
                main.post(() -> listener.onWorldHudChanged(fs, nt, ir, wf));
            }
        }

        private void stepMario(float dt, int focusedSlot, boolean nearToad) {
            if (lastMoveTimer > 0f) lastMoveTimer = Math.max(0f, lastMoveTimer - dt);

            if (pendingJump) {
                pendingJump = false;
                if (grounded && nearToad && focusedSlot < 0) {
                    main.post(listener::onTalkToad);
                    return;
                }
                if (focusedSlot >= 0 && canDiveInto(focusedSlot)) {
                    beginPaintingDive(focusedSlot);
                    return;
                }
                if (grounded) {
                    float curSpd = (float) Math.hypot(mvx, mvz);
                    boolean hadMotion = curSpd > 1.8f || lastMoveTimer > 0f;
                    // TV remote ergonomics: if the user lifted their thumb off a D-pad arrow within
                    // the last 0.45s to tap OK, launch Mario forward in that direction instead of hopping in place.
                    if (lastMoveTimer > 0f && curSpd < 9.2f) {
                        mvx = lastMoveX * 9.4f;
                        mvz = lastMoveZ * 9.4f;
                        mYaw = (float) Math.toDegrees(Math.atan2(lastMoveX, lastMoveZ));
                    }
                    if (landTimer < 0.48f && hadMotion) {
                        jumpCombo = (jumpCombo + 1) % 3;
                    } else {
                        jumpCombo = 0;
                    }
                    mvy = jumpCombo == 2 ? 16.0f : jumpCombo == 1 ? 14.0f : 12.2f;
                    grounded = false;
                    final int c = jumpCombo;
                    main.post(() -> listener.onJumpSfx(c));
                }
            }

            float inF = (kUp ? 1f : 0f) - (kDown ? 1f : 0f);
            float inR = (kRight ? 1f : 0f) - (kLeft ? 1f : 0f);
            float mag = (float) Math.hypot(inF, inR);
            if (mag > 0.01f) {
                inF /= mag;
                inR /= mag;
                double rad = Math.toRadians(camYaw);
                float fwdX = (float) Math.sin(rad), fwdZ = (float) Math.cos(rad);
                float rightX = -fwdZ, rightZ = fwdX;
                float wantX = fwdX * inF + rightX * inR;
                float wantZ = fwdZ * inF + rightZ * inR;
                lastMoveX = wantX;
                lastMoveZ = wantZ;
                lastMoveTimer = 0.45f;
                float accel = grounded ? 42f : 18f;
                mvx += (wantX * MAX_SPEED - mvx) * Math.min(1f, accel * dt);
                mvz += (wantZ * MAX_SPEED - mvz) * Math.min(1f, accel * dt);
                float targetYaw = (float) Math.toDegrees(Math.atan2(wantX, wantZ));
                mYaw = approachDeg(mYaw, targetYaw, 520f * dt);
                if (Math.abs(inR) > 0.15f) {
                    camTargetYaw = normDeg(camTargetYaw - inR * 108f * dt);
                }
            } else {
                // Keep air momentum gliding cleanly so directional jumps on TV remotes cover real distance
                float drag = grounded ? 11.5f : 1.35f;
                mvx *= Math.max(0f, 1f - drag * dt);
                mvz *= Math.max(0f, 1f - drag * dt);
                if (Math.hypot(mvx, mvz) < 0.08f) { mvx = 0f; mvz = 0f; }
            }

            float nx = mx + mvx * dt;
            float nz = mz + mvz * dt;
            if (!grounded) mvy -= GRAVITY * dt;
            float ny = my + mvy * dt;

            tmpPos[0] = nx; tmpPos[1] = ny; tmpPos[2] = nz;
            // Waist-level cylinder (0.58..1.45) matching SM64 find_wall_collisions so stairs never snag toes
            collision.resolveWalls(tmpPos, MARIO_RADIUS, 0.58f, 1.45f);
            nx = tmpPos[0]; nz = tmpPos[2];

            float fy = collision.floorHeight(nx, nz, my, grounded ? 1.15f : 0.45f);
            if (fy == Float.NEGATIVE_INFINITY) {
                nx = mx; nz = mz;
                fy = floorY;
            }
            floorY = fy;
            if (ny <= fy) {
                ny = fy;
                if (!grounded && mvy < -4f) {
                    landTimer = 0f;
                    main.post(listener::onStepSfx);
                }
                mvy = 0f;
                grounded = true;
            } else if (grounded && ny - fy < 0.65f) {
                ny = fy;
                mvy = 0f;
            } else {
                grounded = false;
            }
            if (grounded) landTimer += dt;

            mx = nx; my = ny; mz = nz;

            float spd = (float) Math.hypot(mvx, mvz);
            if (grounded && spd > 2.2f) {
                stepAccum += spd * dt;
                if (stepAccum >= 3.1f) {
                    stepAccum = 0f;
                    main.post(listener::onStepSfx);
                }
            } else {
                stepAccum = 0f;
            }

            if (!grounded && focusedSlot >= 0) {
                CastleLayout.Slot sl = CastleLayout.SLOTS[focusedSlot];
                float dx = mx - sl.x, dz = mz - sl.z;
                float distToPlane = dx * sl.nx + dz * sl.nz;
                float tangent = Math.abs(-dx * sl.nz + dz * sl.nx);
                if (distToPlane > -0.6f && distToPlane < 1.9f && tangent < sl.width * 0.52f
                        && my + 0.9f > sl.y - sl.height * 0.55f && my < sl.y + sl.height * 0.55f) {
                    beginPaintingDive(focusedSlot);
                }
            }
        }

        private boolean canDiveInto(int slotIdx) {
            CastleLayout.Slot sl = CastleLayout.SLOTS[slotIdx];
            float dx = mx - sl.x, dz = mz - sl.z;
            float distPlane = dx * sl.nx + dz * sl.nz;
            float tangent = Math.abs(-dx * sl.nz + dz * sl.nx);
            float maxDist = sl.width > 4.5f ? 7.2f : 5.6f;
            return distPlane > 0.05f && distPlane < maxDist && tangent < sl.width * 0.78f
                    && Math.abs(my - sl.floorY) < 2.6f;
        }

        private void beginPaintingDive(int slotIdx) {
            divingSlot = slotIdx;
            diveTimer = 0f;
            diveLaunchSent = false;
            diveStartX = mx; diveStartY = my; diveStartZ = mz;
            mvx = mvy = mvz = 0f;
            CastleLayout.Slot sl = CastleLayout.SLOTS[slotIdx];
            mYaw = (sl.yawDeg + 180f) % 360f;
            ripplingSlot = slotIdx;
            rippleTime = 0f;
            rippleAmp = 1.0f;
            final int s = slotIdx;
            main.post(() -> listener.onPaintingDiveStarted(s));
        }

        private void stepPaintingDive(float dt) {
            diveTimer += dt;
            CastleLayout.Slot sl = CastleLayout.SLOTS[divingSlot];
            float p = Math.min(1f, diveTimer / 0.34f);
            mx = diveStartX + (sl.x - diveStartX) * p;
            mz = diveStartZ + (sl.z - diveStartZ) * p;
            float targetY = sl.y - 0.35f;
            my = diveStartY + (targetY - diveStartY) * p + (float) Math.sin(p * Math.PI) * 1.15f;

            if (diveTimer < 0.42f) {
                rippleAmp = Math.max(rippleAmp, 0.95f * (1f - diveTimer * 0.8f));
            }
            if (diveTimer > 0.24f && diveTimer < 0.52f) {
                float f = (diveTimer - 0.24f) / 0.28f;
                whiteFlash = (float) Math.sin(f * Math.PI) * 0.92f;
            } else {
                whiteFlash = 0f;
            }
            if (diveTimer > 0.36f) {
                iris = Math.max(0f, 1f - (diveTimer - 0.36f) / 0.24f);
            }
            if (!diveLaunchSent && diveTimer >= 0.62f) {
                diveLaunchSent = true;
                final int s = divingSlot;
                main.post(() -> listener.onPaintingLaunchReady(s));
            }
        }

        private int findFocusedPainting() {
            int count = Math.min(activePaintingCount, CastleLayout.SLOTS.length);
            int best = -1;
            float bestScore = Float.MAX_VALUE;
            double mRad = Math.toRadians(mYaw);
            float mfx = (float) Math.sin(mRad), mfz = (float) Math.cos(mRad);
            for (int i = 0; i < count; i++) {
                CastleLayout.Slot sl = CastleLayout.SLOTS[i];
                if (Math.abs(my - sl.floorY) > 2.6f) continue;
                float dx = mx - sl.x, dz = mz - sl.z;
                float distPlane = dx * sl.nx + dz * sl.nz;
                float maxDist = sl.width > 4.5f ? 7.2f : 5.4f;
                if (distPlane < 0.0f || distPlane > maxDist) continue;
                float tangent = Math.abs(-dx * sl.nz + dz * sl.nx);
                if (tangent > sl.width * 0.72f) continue;
                float dot = -(mfx * sl.nx + mfz * sl.nz);
                if (dot < -0.25f) continue;
                float score = distPlane + tangent * 0.7f - dot * 1.4f;
                if (score < bestScore) {
                    bestScore = score;
                    best = i;
                }
            }
            return best;
        }

        private boolean isNearToad() {
            float dx = mx - CastleLayout.TOAD_X;
            float dz = mz - CastleLayout.TOAD_Z;
            return Math.abs(my - CastleLayout.TOAD_Y) < 1.5f && (dx * dx + dz * dz) < 3.1f * 3.1f;
        }

        private void updateCamera(float dt) {
            camYaw = approachDeg(camYaw, camTargetYaw, 260f * dt);
            double rad = Math.toRadians(camYaw);
            boolean closeFrame = closeCameraMode || divingSlot >= 0 || frame.focusedSlot >= 0;
            float dist = divingSlot >= 0 ? 5.2f : closeFrame ? 5.2f : 7.4f;
            float height = divingSlot >= 0 ? 2.3f : closeFrame ? 2.2f : 3.25f;
            float wantX = mx - (float) Math.sin(rad) * dist;
            float wantZ = mz - (float) Math.cos(rad) * dist;
            float wantY = Math.max(floorY + 1.6f, my + height);

            // 3-ray fan (center + left/right frustum shoulders) so neither camera center nor
            // frustum corners can ever clip behind 1st or 2nd floor walls.
            collision.clipCameraRay(mx, my + 1.65f, mz, wantX, wantY, wantZ, tmpPos);
            wantX = tmpPos[0]; wantY = tmpPos[1]; wantZ = tmpPos[2];
            collision.resolveWalls(tmpPos, 0.95f, -0.35f, 0.95f);
            wantX = tmpPos[0]; wantZ = tmpPos[2];

            float tgtX = mx + (float) Math.sin(rad) * 1.8f;
            float tgtY = my + 1.65f;
            float tgtZ = mz + (float) Math.cos(rad) * 1.8f;

            if (!camInit) {
                camX = wantX; camY = wantY; camZ = wantZ;
                lookX = tgtX; lookY = tgtY; lookZ = tgtZ;
                camInit = true;
            } else {
                float k = Math.min(1f, 8.5f * dt);
                camX += (wantX - camX) * k;
                camY += (wantY - camY) * k;
                camZ += (wantZ - camZ) * k;
                lookX += (tgtX - lookX) * Math.min(1f, 12f * dt);
                lookY += (tgtY - lookY) * Math.min(1f, 12f * dt);
                lookZ += (tgtZ - lookZ) * Math.min(1f, 12f * dt);
            }
        }

        private int pickAnimId() {
            if (divingSlot >= 0) return 6;
            if (!grounded) {
                if (jumpCombo == 2 && mvy > -4.0f) return 8;
                if (mvy > 1.0f) return jumpCombo >= 1 ? 4 : 3;
                return 5;
            }
            float spd = (float) Math.hypot(mvx, mvz);
            if (spd > 6.8f) return 2;
            if (spd > 0.6f) return 1;
            return 0;
        }

        private float animSpeed(int anim) {
            float spd = (float) Math.hypot(mvx, mvz);
            // Authentic SM64 stride scaling from mario_actions_moving.c: accel = forwardVel / 4.0f
            // (72-frame run cycle at 8x completes one full left-right stride in ~0.30s)
            float sm64Accel = (spd / MAX_SPEED) * 7.8f;
            switch (anim) {
                case 2: return Math.max(4.8f, Math.min(7.8f, sm64Accel));
                case 1: return Math.max(2.4f, Math.min(5.2f, sm64Accel));
                case 3: return 1.45f;
                case 6: return 1.35f;
                case 8: return 1.35f;
                default: return 1.0f;
            }
        }
    }

    private static float normDeg(float a) {
        a %= 360f;
        return a < 0 ? a + 360f : a;
    }

    private static float approachDeg(float cur, float target, float maxDelta) {
        float d = ((target - cur + 540f) % 360f) - 180f;
        if (Math.abs(d) <= maxDelta) return normDeg(target);
        return normDeg(cur + Math.signum(d) * maxDelta);
    }
}
