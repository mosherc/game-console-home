package com.oso.gameconsolehome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES30;
import android.util.Log;

import com.oso.gameconsolehome.avatar.AvatarRenderer;
import com.oso.gameconsolehome.avatar.Gltf;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Debug builds only: renders the avatar offscreen (an EGL pbuffer) to PNGs, so the skinned 3D render can
 * be checked without a TextureView on the TV. The normal SNAPSHOT can't see GL content.
 *
 * {@code adb shell am broadcast -a com.oso.gameconsolehome.AVATAR -p com.oso.gameconsolehome --es clip "standing around"
 * --es name av --ei frames 6}, then pull /sdcard/Android/data/com.oso.gameconsolehome/files/av*.png.
 */
public final class DebugAvatar extends BroadcastReceiver {
    private static final String TAG = "DebugAvatar";

    @Override
    public void onReceive(Context c, Intent i) {
        PendingResult done = goAsync();
        Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                render(app, i);
            } catch (Throwable e) {
                Log.e(TAG, "avatar dump failed", e);
            } finally {
                done.finish();
            }
        }).start();
    }

    private void render(Context app, Intent i) throws Exception {
        int w = i.getIntExtra("w", 420), h = i.getIntExtra("h", 760);
        int frames = i.getIntExtra("frames", 6);
        String clipName = i.getStringExtra("clip");
        if (clipName == null) clipName = "standing around";
        String name = i.getStringExtra("name");
        if (name == null) name = "avatar";
        float yaw = i.getFloatExtra("yaw", 0f);
        float fovy = i.getFloatExtra("fovy", 20f), fit = i.getFloatExtra("fit", 1.32f);
        float aim = i.getFloatExtra("aim", 0.5f), eye = i.getFloatExtra("eye", 0.1f);
        Log.i(TAG, "w=" + w + " h=" + h + " frames=" + frames + " clip=" + clipName + " name=" + name
                + " yaw=" + yaw + " fovy=" + fovy + " fit=" + fit + " aim=" + aim + " eye=" + eye);

        EGLDisplay display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] ver = new int[2];
        EGL14.eglInitialize(display, ver, 0, ver, 1);
        int[] cfgAttr = {EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_NONE};
        EGLConfig[] cfg = new EGLConfig[1];
        int[] num = new int[1];
        EGL14.eglChooseConfig(display, cfgAttr, 0, cfg, 0, 1, num, 0);
        EGLContext context = EGL14.eglCreateContext(display, cfg[0], EGL14.EGL_NO_CONTEXT,
                new int[] {EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE}, 0);
        EGLSurface surface = EGL14.eglCreatePbufferSurface(display, cfg[0],
                new int[] {EGL14.EGL_WIDTH, w, EGL14.EGL_HEIGHT, h, EGL14.EGL_NONE}, 0);
        EGL14.eglMakeCurrent(display, surface, surface, context);

        AvatarRenderer r = new AvatarRenderer(app, "xbox/avatar/avatar.glb");
        r.setup();
        r.setFaceYaw(yaw);
        r.setCamera(fovy, fit, aim, eye);
        r.resize(w, h);
        Gltf.Animation clip = r.animation(clipName);
        Log.i(TAG, "clip '" + clipName + "' -> " + (clip == null ? "null" : "dur " + clip.duration));
        float dur = clip != null ? clip.duration : 1;
        boolean prop = i.getBooleanExtra("prop", false);
        File dir = app.getExternalFilesDir(null);
        for (int f = 0; f < frames; f++) {
            float t = dur * f / frames;
            r.drawFrame(clip, t, w, h, prop);
            save(w, h, new File(dir, name + f + ".png"));
        }
        Log.i(TAG, "wrote " + frames + " frames to " + dir);
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
        EGL14.eglDestroySurface(display, surface);
        EGL14.eglDestroyContext(display, context);
        EGL14.eglTerminate(display);
    }

    private void save(int w, int h, File out) throws Exception {
        ByteBuffer buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());
        GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf);
        buf.rewind();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bmp.copyPixelsFromBuffer(buf);
        // GL origin is bottom-left; flip to top-left
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.postScale(1, -1, w / 2f, h / 2f);
        Bitmap flipped = Bitmap.createBitmap(bmp, 0, 0, w, h, m, false);
        try (FileOutputStream fo = new FileOutputStream(out)) {
            flipped.compress(Bitmap.CompressFormat.PNG, 100, fo);
        }
        bmp.recycle();
        flipped.recycle();
    }
}
