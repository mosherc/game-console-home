package com.oso.gameconsolehome.themes.gba;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.Process;
import android.util.Log;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.themes.gba.SlateportMap.MapId;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/**
 * Looping background music player for the GBA / Pokemon Emerald theme.
 *
 * <p>Decodes trimmed AAC tracks from {@code res/raw} to 16-bit stereo PCM on a background audio
 * thread and streams through {@link AudioTrack} with seamless intro-plus-loop wrapping, short
 * loop-seam crossfades, and smooth fade-out / fade-in transitions between overworld zones and
 * building interiors.
 */
final class GbaBgm {
    private static final String TAG = "GbaBgm";

    enum Zone {
        INTRO_1(R.raw.gba_bgm_intro1, 0, 1767744, 1767744, true),
        INTRO_2(R.raw.gba_bgm_intro2, 0, 763200, 763200, true),
        TITLE(R.raw.gba_bgm_title, 0, 4831250, 4833650, false),
        SLATEPORT(R.raw.gba_bgm_slateport, 168771, 4089879, 4092279, false),
        ROUTE_109(R.raw.gba_bgm_route104, 270997, 2088037, 2090437, false),
        CYCLING(R.raw.gba_bgm_cycling, 94080, 2442272, 2444672, false),
        POKECENTER(R.raw.gba_bgm_pokecenter, 218265, 1999129, 2001529, false),
        POKEMART(R.raw.gba_bgm_pokemart, 310511, 2195087, 2197487, false);

        final int rawResId;
        final int loopStartFrame;
        final int loopEndFrame;
        final int validFrames;
        final boolean oneShot;

        Zone(int rawResId, int loopStartFrame, int loopEndFrame, int validFrames, boolean oneShot) {
            this.rawResId = rawResId;
            this.loopStartFrame = loopStartFrame;
            this.loopEndFrame = loopEndFrame;
            this.validFrames = validFrames;
            this.oneShot = oneShot;
        }
    }

    static Zone zoneFor(MapId map, int playerY, boolean onBike) {
        if (map == MapId.PC || map == MapId.PC2) return Zone.POKECENTER;
        if (map == MapId.MART) return Zone.POKEMART;
        if (map == MapId.SHOUSE) return Zone.ROUTE_109;
        if (map == MapId.EXT && onBike) return Zone.CYCLING;
        if (map == MapId.MUSEUM || map == MapId.HARBOR) return Zone.SLATEPORT;
        return playerY >= 60 ? Zone.ROUTE_109 : Zone.SLATEPORT;
    }

    private static final float BASE_VOLUME = 0.36f;
    private static final float DUCK_LEVEL = 0.25f;
    private static final int SAMPLE_RATE = 48000;
    private static final int CHANNELS = 2;
    private static final int CHUNK_FRAMES = 1024;
    private static final int XFADE_FRAMES = 960; // 20 ms crossfade across loop seam
    private static final float FADE_IN_SEC = 0.32f;
    private static final float FADE_OUT_SEC = 0.28f;

    private static final class DecodedTrack {
        final Zone zone;
        final int sampleRate;
        final int channels;
        final short[] pcm;
        final int loopStart;
        final int loopEnd;
        final int totalFrames;

        DecodedTrack(Zone zone, int sampleRate, int channels, short[] pcm,
                     int loopStart, int loopEnd, int totalFrames) {
            this.zone = zone;
            this.sampleRate = sampleRate;
            this.channels = channels;
            this.pcm = pcm;
            this.loopStart = loopStart;
            this.loopEnd = loopEnd;
            this.totalFrames = totalFrames;
        }
    }

    private final Context appCtx;
    private final Object lock = new Object();
    private final Thread worker;

    private boolean active;
    private boolean ducked;
    private boolean released;
    private Zone desiredZone;
    private boolean forceImmediate;

    private DecodedTrack current;
    private int framePos;
    private int xfadePos = -1;
    private float fadeGain;
    private float duckGain = 1f;
    private AudioTrack audioTrack;

    GbaBgm(Context ctx) {
        this.appCtx = ctx.getApplicationContext();
        this.worker = new Thread(this::runLoop, "GbaBgm");
        this.worker.setDaemon(true);
        this.worker.start();
    }

    void setZone(MapId map, int playerY, boolean onBike) {
        setDirectZone(zoneFor(map, playerY, onBike));
    }

    void setDirectZone(Zone next) {
        synchronized (lock) {
            if (released || desiredZone == next) return;
            desiredZone = next;
            lock.notifyAll();
        }
    }

    /** Immediately cuts to a zone from frame 0 with zero fade-out lag (used for intro/title cuts). */
    void playImmediateZone(Zone next) {
        synchronized (lock) {
            if (released) return;
            desiredZone = next;
            forceImmediate = true;
            active = true;
            lock.notifyAll();
        }
    }

    void setActive(boolean active) {
        synchronized (lock) {
            if (released || this.active == active) return;
            this.active = active;
            lock.notifyAll();
        }
    }

    void setDucked(boolean ducked) {
        synchronized (lock) {
            if (released || this.ducked == ducked) return;
            this.ducked = ducked;
            lock.notifyAll();
        }
    }

    void release() {
        synchronized (lock) {
            if (released) return;
            released = true;
            active = false;
            lock.notifyAll();
        }
        try {
            worker.join(400);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private void runLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        short[] mixBuf = new short[CHUNK_FRAMES * CHANNELS];
        try {
            while (true) {
                boolean wantActive;
                boolean wantDucked;
                Zone wantZone;
                boolean wantImmediate;
                synchronized (lock) {
                    while (!released && (!active || desiredZone == null)
                            && (current == null || fadeGain <= 0.001f)) {
                        pauseAndFlushTrack();
                        fadeGain = 0f;
                        lock.wait();
                    }
                    if (released) break;
                    wantActive = active;
                    wantDucked = ducked;
                    wantZone = desiredZone;
                    wantImmediate = forceImmediate;
                    forceImmediate = false;
                }

                // If paused before fading to zero, stop cleanly immediately.
                if (!wantActive) {
                    fadeGain = 0f;
                    pauseAndFlushTrack();
                    continue;
                }

                // Zone transition: fade out current track before switching to the new zone.
                if (wantZone != null && (wantImmediate || current == null || current.zone != wantZone)) {
                    if (!wantImmediate && current != null && fadeGain > 0.001f && audioTrack != null) {
                        writeChunk(mixBuf, false, wantDucked);
                        continue;
                    }
                    pauseAndFlushTrack();
                    DecodedTrack decoded = decodeZone(wantZone);
                    synchronized (lock) {
                        if (released) break;
                        // Discard if another zone or pause arrived during decode.
                        if (!active || desiredZone != wantZone) {
                            current = null;
                            continue;
                        }
                        current = decoded;
                        framePos = 0;
                        xfadePos = -1;
                        fadeGain = (wantImmediate || wantZone.oneShot) ? 1f : 0f;
                    }
                    if (decoded == null) {
                        // Avoid busy spin if decode fails.
                        synchronized (lock) {
                            desiredZone = null;
                        }
                        continue;
                    }
                }

                if (current == null) continue;
                ensureTrack(current.sampleRate, current.channels);
                if (audioTrack == null) {
                    synchronized (lock) {
                        active = false;
                    }
                    continue;
                }
                if (audioTrack.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) {
                    audioTrack.play();
                }
                writeChunk(mixBuf, true, wantDucked);
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } finally {
            releaseTrack();
            current = null;
        }
    }

    private void writeChunk(short[] buf, boolean fadeUp, boolean wantDucked) {
        DecodedTrack tr = current;
        if (tr == null || audioTrack == null) return;

        int ch = tr.channels;
        int frames = CHUNK_FRAMES;
        if (buf.length < frames * ch) {
            buf = new short[frames * ch];
        }

        float targetFade = fadeUp ? 1f : 0f;
        float fadeStep = fadeUp
                ? 1f / (FADE_IN_SEC * tr.sampleRate)
                : 1f / (FADE_OUT_SEC * tr.sampleRate);
        float targetDuck = wantDucked ? DUCK_LEVEL : 1f;
        float duckStep = 1f / (0.35f * tr.sampleRate);

        short[] pcm = tr.pcm;
        int loopStart = tr.loopStart;
        int loopEnd = tr.loopEnd;
        int totalFrames = tr.totalFrames;

        for (int f = 0; f < frames; f++) {
            if (fadeGain < targetFade) {
                fadeGain = Math.min(targetFade, fadeGain + fadeStep);
            } else if (fadeGain > targetFade) {
                fadeGain = Math.max(targetFade, fadeGain - fadeStep);
            }
            if (duckGain < targetDuck) {
                duckGain = Math.min(targetDuck, duckGain + duckStep);
            } else if (duckGain > targetDuck) {
                duckGain = Math.max(targetDuck, duckGain - duckStep);
            }

            float vol = BASE_VOLUME * fadeGain * duckGain;
            if (tr.zone.oneShot && framePos >= totalFrames) {
                for (int c = 0; c < ch; c++) {
                    buf[f * ch + c] = 0;
                }
                continue;
            }
            int base = framePos * ch;
            boolean doXfade = !tr.zone.oneShot && xfadePos >= 0 && xfadePos < XFADE_FRAMES
                    && (loopEnd + xfadePos) < totalFrames;
            float alpha = doXfade ? (xfadePos / (float) XFADE_FRAMES) : 1f;
            int contBase = doXfade ? (loopEnd + xfadePos) * ch : 0;

            for (int c = 0; c < ch; c++) {
                float sample = pcm[base + c];
                if (doXfade) {
                    sample = pcm[contBase + c] * (1f - alpha) + sample * alpha;
                }
                int scaled = Math.round(sample * vol);
                if (scaled > Short.MAX_VALUE) scaled = Short.MAX_VALUE;
                else if (scaled < Short.MIN_VALUE) scaled = Short.MIN_VALUE;
                buf[f * ch + c] = (short) scaled;
            }

            if (doXfade) xfadePos++;
            else xfadePos = -1;

            framePos++;
            if (!tr.zone.oneShot && framePos >= loopEnd) {
                framePos = loopStart;
                xfadePos = 0;
            }
        }

        int n = frames * ch;
        int written = 0;
        while (written < n) {
            synchronized (lock) {
                if (released || (!active && fadeUp)) return;
            }
            int w = audioTrack.write(buf, written, n - written, AudioTrack.WRITE_BLOCKING);
            if (w <= 0) break;
            written += w;
        }
    }

    private void ensureTrack(int sampleRate, int channels) {
        if (audioTrack != null
                && audioTrack.getSampleRate() == sampleRate
                && audioTrack.getChannelCount() == channels
                && audioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
            return;
        }
        releaseTrack();
        int channelMask = channels == 1 ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
        int minBytes = AudioTrack.getMinBufferSize(sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT);
        int bufBytes = Math.max(minBytes, CHUNK_FRAMES * channels * 2 * 4);
        AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelMask)
                        .build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufBytes)
                .build();
        if (t.getState() != AudioTrack.STATE_INITIALIZED) {
            Log.w(TAG, "AudioTrack init failed");
            t.release();
            return;
        }
        audioTrack = t;
    }

    private void pauseAndFlushTrack() {
        if (audioTrack == null) return;
        try {
            if (audioTrack.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                audioTrack.pause();
            }
            audioTrack.flush();
        } catch (IllegalStateException ignored) {
        }
    }

    private void releaseTrack() {
        if (audioTrack == null) return;
        try {
            audioTrack.pause();
            audioTrack.flush();
            audioTrack.release();
        } catch (IllegalStateException ignored) {
        }
        audioTrack = null;
    }

    private DecodedTrack decodeZone(Zone zone) {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        try (AssetFileDescriptor afd = appCtx.getResources().openRawResourceFd(zone.rawResId)) {
            extractor.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            int trackIdx = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat fmt = extractor.getTrackFormat(i);
                String mime = fmt.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    trackIdx = i;
                    format = fmt;
                    break;
                }
            }
            if (trackIdx < 0 || format == null) {
                Log.w(TAG, "No audio track in " + zone);
                return null;
            }
            extractor.selectTrack(trackIdx);

            String mime = format.getString(MediaFormat.KEY_MIME);
            int sampleRate = format.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                    ? format.getInteger(MediaFormat.KEY_SAMPLE_RATE) : SAMPLE_RATE;
            int channels = format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : CHANNELS;
            int encoderDelay = format.containsKey(MediaFormat.KEY_ENCODER_DELAY)
                    ? format.getInteger(MediaFormat.KEY_ENCODER_DELAY) : -1;

            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(format, null, null, 0);
            codec.start();

            short[] out = new short[(zone.validFrames + 4096) * channels];
            int outShorts = 0;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean sawInputEos = false;
            boolean sawOutputEos = false;

            while (!sawOutputEos) {
                synchronized (lock) {
                    if (released) return null;
                }
                if (!sawInputEos) {
                    int inIdx = codec.dequeueInputBuffer(5000);
                    if (inIdx >= 0) {
                        ByteBuffer inBuf = codec.getInputBuffer(inIdx);
                        int read = inBuf != null ? extractor.readSampleData(inBuf, 0) : -1;
                        if (read < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            sawInputEos = true;
                        } else {
                            long pts = extractor.getSampleTime();
                            codec.queueInputBuffer(inIdx, 0, read, pts, 0);
                            extractor.advance();
                        }
                    }
                }

                int outIdx = codec.dequeueOutputBuffer(info, 5000);
                if (outIdx >= 0) {
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEos = true;
                    }
                    ByteBuffer outBuf = codec.getOutputBuffer(outIdx);
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset);
                        outBuf.limit(info.offset + info.size);
                        int countShorts = info.size / 2;
                        if (outShorts + countShorts > out.length) {
                            out = Arrays.copyOf(out, Math.max(out.length * 2, outShorts + countShorts));
                        }
                        outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(out, outShorts, countShorts);
                        outShorts += countShorts;
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat outFmt = codec.getOutputFormat();
                    if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    }
                    if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    }
                }
            }

            int decodedFrames = outShorts / channels;
            int skipFrames = 0;
            if (encoderDelay > 0 && decodedFrames > zone.validFrames + encoderDelay / 2) {
                skipFrames = encoderDelay;
            } else if (encoderDelay < 0 && decodedFrames >= zone.validFrames + 1800) {
                skipFrames = Math.min(2112, decodedFrames - zone.validFrames);
            }
            int usableFrames = decodedFrames - skipFrames;
            short[] trimmed;
            if (skipFrames > 0) {
                trimmed = Arrays.copyOfRange(out, skipFrames * channels, decodedFrames * channels);
            } else if (out.length == decodedFrames * channels) {
                trimmed = out;
            } else {
                trimmed = Arrays.copyOf(out, decodedFrames * channels);
            }

            int loopEnd = Math.min(zone.loopEndFrame, usableFrames - 1);
            int loopStart = Math.min(zone.loopStartFrame, Math.max(0, loopEnd - sampleRate));
            Log.i(TAG, "Decoded " + zone + " rate=" + sampleRate + " ch=" + channels
                    + " decoded=" + decodedFrames + " valid=" + zone.validFrames
                    + " encDelay=" + encoderDelay + " skip=" + skipFrames
                    + " loop=" + loopStart + ".." + loopEnd);
            return new DecodedTrack(zone, sampleRate, channels, trimmed, loopStart, loopEnd, usableFrames);
        } catch (Exception e) {
            Log.w(TAG, "Failed to decode " + zone, e);
            return null;
        } finally {
            if (codec != null) {
                try {
                    codec.stop();
                } catch (IllegalStateException ignored) {
                }
                codec.release();
            }
            extractor.release();
        }
    }
}
