package com.oso.gameconsolehome.core;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.SurfaceTexture;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * A theme's boot video, played over its menu from an asset. The player is prepared at once, alongside
 * the surface (the decoder takes a moment to start), and starts once both are ready. When it ends, or is
 * skipped, or never reports its end within the timeout, it dissolves away and the theme takes over.
 */
public final class IntroVideo {
    public interface Listener {
        /** The last frame is up and about to dissolve: put the menu's first state behind it. */
        void onDissolve(boolean skipped);

        /** Gone. */
        void onDone(boolean skipped);
    }

    private static final String TAG = "IntroVideo";
    private final Context ctx;
    private final FrameLayout root;
    private final String asset;
    private final long timeoutMs, dissolveMs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private TextureView video;
    private MediaPlayer player;
    private boolean prepared, surfaceReady;
    private long startedAt;

    public IntroVideo(Context ctx, FrameLayout root, String asset, long timeoutMs, long dissolveMs) {
        this.ctx = ctx;
        this.root = root;
        this.asset = asset;
        this.timeoutMs = timeoutMs;
        this.dissolveMs = dissolveMs;
    }

    public boolean playing() { return video != null; }

    public void play(Listener l) {
        stop();
        listener = l;
        prepare();
        video = new TextureView(ctx);
        video.setOpaque(false);
        video.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                if (player == null) return;
                player.setSurface(new Surface(st));
                surfaceReady = true;
                startWhenReady();
            }

            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }

            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                release();
                return true;
            }

            @Override public void onSurfaceTextureUpdated(SurfaceTexture st) { }
        });
        root.addView(video, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        main.postDelayed(timeout, timeoutMs);
    }

    /** A key during the video skips it. */
    public void skip() {
        if (video == null) return;
        if (player != null) player.pause();
        end(true);
    }

    /** Gone at once, without the listener (the menu was hidden mid-video). */
    public void stop() {
        main.removeCallbacks(timeout);
        release();
        if (video != null) {
            video.animate().cancel();
            root.removeView(video);
            video = null;
        }
    }

    private final Runnable timeout = () -> { if (video != null) end(false); };

    private void prepare() {
        prepared = surfaceReady = false;
        startedAt = SystemClock.uptimeMillis();
        try (AssetFileDescriptor fd = ctx.getAssets().openFd(asset)) {
            MediaPlayer p = new MediaPlayer();
            p.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build());
            p.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            p.setOnPreparedListener(mp -> {
                prepared = true;
                startWhenReady();
            });
            p.setOnInfoListener((mp, what, extra) -> {
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    Log.i(TAG, asset + ": first frame after " + (SystemClock.uptimeMillis() - startedAt) + " ms");
                }
                return false;
            });
            p.setOnCompletionListener(mp -> end(false));
            p.setOnErrorListener((mp, what, extra) -> {
                Log.w(TAG, asset + ": error " + what + "/" + extra);
                end(false);
                return true;
            });
            player = p;
            p.prepareAsync();
        } catch (Exception e) {
            Log.w(TAG, "can't play " + asset, e);
            main.post(() -> end(false));
        }
    }

    private void startWhenReady() {
        if (player != null && prepared && surfaceReady) player.start();
    }

    private void end(boolean skipped) {
        if (video == null || video.getTag() != null) return;
        Log.i(TAG, asset + (skipped ? ": skipped" : ": ends"));
        main.removeCallbacks(timeout);
        video.setTag("leaving");
        Listener l = listener;
        if (l != null) l.onDissolve(skipped);
        TextureView leaving = video;
        leaving.animate().alpha(0).setDuration(dissolveMs).withEndAction(() -> {
            release();
            root.removeView(leaving);
            if (video == leaving) video = null;
            if (l != null) l.onDone(skipped);
        }).start();
    }

    private void release() {
        if (player != null) {
            try { player.release(); } catch (RuntimeException ignored) { }
            player = null;
        }
    }
}
