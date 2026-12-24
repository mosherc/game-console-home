package com.oso.gameconsolehome.themes.gbc;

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
import com.oso.gameconsolehome.themes.gbc.GoldenrodMap.MapId;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/**
 * Audio engine for Game Boy Color / Pokemon Crystal music.
 *
 * <p>Decodes trimmed AAC tracks from {@code res/raw} to 16-bit stereo PCM on a background audio
 * thread and streams through {@link AudioTrack}. Supports exact-sync one-shot intro tracks
 * ({@link Track#INTRO_1}, {@link Track#INTRO_2}) as well as seamless looping tracks
 * ({@link Track#TITLE}, {@link Track#GOLDENROD}, {@link Track#POKECENTER}).
 */
final class GbcBgm {
    private static final String TAG = "GbcBgm";

    enum Track {
        INTRO_1(R.raw.gbc_bgm_intro1, false, 0, 723992, 723992),
        INTRO_2(R.raw.gbc_bgm_intro2, false, 0, 926318, 926318),
        TITLE(R.raw.gbc_bgm_title, true, 0, 3468620, 3471020),
        GOLDENROD(R.raw.gbc_bgm_goldenrod, true, 42240, 1737569, 1739969),
        BICYCLE(R.raw.gbc_bgm_bicycle, true, 157440, 1507644, 1510044),
        POKECENTER(R.raw.gbc_bgm_pokecenter, true, 24000, 1487992, 1490392),
        GYM(R.raw.gbc_bgm_gym, true, 24000, 1716702, 1719102),
        MAGNET_TRAIN(R.raw.gbc_bgm_magnet_train, true, 0, 328820, 331220);

        final int rawResId;
        final boolean looping;
        final int loopStartFrame;
        final int loopEndFrame;
        final int validFrames;

        Track(int rawResId, boolean looping, int loopStartFrame, int loopEndFrame, int validFrames) {
            this.rawResId = rawResId;
            this.looping = looping;
            this.loopStartFrame = loopStartFrame;
            this.loopEndFrame = loopEndFrame;
            this.validFrames = validFrames;
        }
    }

    static Track trackForState(MapId map, boolean onBike, boolean ridingTrain) {
        if (ridingTrain) return Track.MAGNET_TRAIN;
        if (map == MapId.PC) return Track.POKECENTER;
        if (map == MapId.GYM) return Track.GYM;
        if (map == MapId.EXT && onBike) return Track.BICYCLE;
        return Track.GOLDENROD;
    }

    private static final float BASE_VOLUME = 0.42f;
    private static final float DUCK_LEVEL = 0.25f;
    private static final int SAMPLE_RATE = 48000;
    private static final int CHANNELS = 2;
    private static final int CHUNK_FRAMES = 1024;
    private static final int XFADE_FRAMES = 960; // 20 ms crossfade across loop seam
    private static final float FADE_IN_SEC = 0.30f;
    private static final float FADE_OUT_SEC = 0.26f;

    private static final class DecodedTrack {
        final Track track;
        final int sampleRate;
        final int channels;
        final short[] pcm;
        final int loopStart;
        final int loopEnd;
        final int totalFrames;

        DecodedTrack(Track track, int sampleRate, int channels, short[] pcm,
                     int loopStart, int loopEnd, int totalFrames) {
            this.track = track;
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
    private final Map<Track, DecodedTrack> introCache = new EnumMap<>(Track.class);
    private final Thread worker;

    private boolean active;
    private boolean ducked;
    private boolean released;
    private Track desiredTrack;
    private boolean cutImmediate;
    private int playGeneration;

    private DecodedTrack current;
    private int currentGeneration;
    private int framePos;
    private int xfadePos = -1;
    private boolean finishedOneShot;
    private float fadeGain;
    private float duckGain = 1f;
    private AudioTrack audioTrack;

    GbcBgm(Context ctx) {
        this.appCtx = ctx.getApplicationContext();
        this.worker = new Thread(this::runLoop, "GbcBgm");
        this.worker.setDaemon(true);
        this.worker.start();
    }

    /** Pre-decodes the two short intro tracks in the background so playback has zero latency. */
    void preloadIntro() {
        Thread t = new Thread(() -> {
            for (Track tr : new Track[]{Track.INTRO_1, Track.INTRO_2}) {
                synchronized (lock) {
                    if (released || introCache.containsKey(tr)) continue;
                }
                DecodedTrack d = decodeTrack(tr);
                if (d != null) {
                    synchronized (lock) {
                        if (!released) introCache.put(tr, d);
                    }
                }
            }
        }, "GbcBgmPreload");
        t.setDaemon(true);
        t.start();
    }

    /** Starts a track, either immediately (hard cut, no fade-in) or with smooth crossfade. */
    void play(Track track, boolean immediate) {
        synchronized (lock) {
            if (released) return;
            if (!immediate && desiredTrack == track && !finishedOneShot) return;
            desiredTrack = track;
            cutImmediate = immediate;
            playGeneration++;
            finishedOneShot = false;
            lock.notifyAll();
        }
    }

    void setWorldState(MapId map, boolean onBike, boolean ridingTrain) {
        play(trackForState(map, onBike, ridingTrain), false);
    }

    void stop(boolean immediate) {
        synchronized (lock) {
            if (released) return;
            desiredTrack = null;
            cutImmediate = immediate;
            playGeneration++;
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
            desiredTrack = null;
            introCache.clear();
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
                boolean wantCut;
                Track wantTrack;
                int wantGen;
                synchronized (lock) {
                    while (!released && (!active || desiredTrack == null || finishedOneShot)
                            && (current == null || fadeGain <= 0.001f || cutImmediate)) {
                        pauseAndFlushTrack();
                        fadeGain = 0f;
                        if (desiredTrack == null) current = null;
                        lock.wait();
                    }
                    if (released) break;
                    wantActive = active;
                    wantDucked = ducked;
                    wantTrack = desiredTrack;
                    wantCut = cutImmediate;
                    wantGen = playGeneration;
                }

                if (!wantActive) {
                    fadeGain = 0f;
                    pauseAndFlushTrack();
                    continue;
                }

                if (wantTrack == null) {
                    if (wantCut || current == null || fadeGain <= 0.001f || audioTrack == null) {
                        fadeGain = 0f;
                        pauseAndFlushTrack();
                        current = null;
                    } else {
                        writeChunk(mixBuf, false, wantDucked);
                    }
                    continue;
                }

                boolean needSwitch = (current == null || current.track != wantTrack
                        || (wantCut && currentGeneration != wantGen));
                if (needSwitch) {
                    if (!wantCut && current != null && fadeGain > 0.001f && audioTrack != null) {
                        writeChunk(mixBuf, false, wantDucked);
                        continue;
                    }
                    pauseAndFlushTrack();
                    DecodedTrack decoded;
                    synchronized (lock) {
                        decoded = introCache.get(wantTrack);
                    }
                    if (decoded == null) {
                        decoded = decodeTrack(wantTrack);
                    }
                    synchronized (lock) {
                        if (released) break;
                        if (!active || desiredTrack != wantTrack || playGeneration != wantGen) {
                            current = null;
                            continue;
                        }
                        current = decoded;
                        currentGeneration = wantGen;
                        framePos = 0;
                        xfadePos = -1;
                        finishedOneShot = false;
                        fadeGain = wantCut ? 1f : 0f;
                        cutImmediate = false;
                    }
                    if (decoded == null) {
                        synchronized (lock) {
                            desiredTrack = null;
                        }
                        continue;
                    }
                }

                if (current == null || finishedOneShot) continue;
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
        boolean looping = tr.track.looping;

        int writtenFrames = 0;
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
            float gain = BASE_VOLUME * fadeGain * duckGain;

            if (framePos >= loopEnd) {
                if (looping) {
                    xfadePos = framePos;
                    framePos = loopStart;
                } else {
                    synchronized (lock) {
                        finishedOneShot = true;
                        fadeGain = 0f;
                    }
                    break;
                }
            }

            int base = framePos * ch;
            if (xfadePos >= 0) {
                int xAge = framePos - loopStart;
                if (xAge < 0 || xAge >= XFADE_FRAMES || xfadePos >= totalFrames) {
                    xfadePos = -1;
                    for (int c = 0; c < ch; c++) {
                        buf[f * ch + c] = clamp16(pcm[base + c] * gain);
                    }
                } else {
                    float t = xAge / (float) XFADE_FRAMES;
                    int xBase = xfadePos * ch;
                    for (int c = 0; c < ch; c++) {
                        float mixed = pcm[xBase + c] * (1f - t) + pcm[base + c] * t;
                        buf[f * ch + c] = clamp16(mixed * gain);
                    }
                    xfadePos++;
                }
            } else {
                for (int c = 0; c < ch; c++) {
                    buf[f * ch + c] = clamp16(pcm[base + c] * gain);
                }
            }

            framePos++;
            writtenFrames++;
        }

        if (writtenFrames > 0) {
            try {
                audioTrack.write(buf, 0, writtenFrames * ch, AudioTrack.WRITE_BLOCKING);
            } catch (IllegalStateException ignored) {
                pauseAndFlushTrack();
            }
        }
    }

    private static short clamp16(float v) {
        if (v >= 32767f) return 32767;
        if (v <= -32768f) return -32768;
        return (short) Math.round(v);
    }

    private void ensureTrack(int sampleRate, int channels) {
        if (audioTrack != null) {
            if (audioTrack.getSampleRate() == sampleRate && audioTrack.getChannelCount() == channels) {
                return;
            }
            releaseTrack();
        }
        int channelMask = channels == 1
                ? AudioFormat.CHANNEL_OUT_MONO
                : AudioFormat.CHANNEL_OUT_STEREO;
        int minBuf = AudioTrack.getMinBufferSize(sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT);
        int bufBytes = Math.max(minBuf * 2, CHUNK_FRAMES * channels * 2 * 4);
        try {
            audioTrack = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setChannelMask(channelMask)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build())
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
        } catch (RuntimeException e) {
            Log.w(TAG, "Failed to create AudioTrack", e);
            audioTrack = null;
        }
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
            if (audioTrack.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                audioTrack.pause();
            }
            audioTrack.flush();
            audioTrack.release();
        } catch (IllegalStateException ignored) {
        }
        audioTrack = null;
    }

    private DecodedTrack decodeTrack(Track track) {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        try (AssetFileDescriptor afd = appCtx.getResources().openRawResourceFd(track.rawResId)) {
            if (afd == null) return null;
            extractor.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            int trackIdx = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    trackIdx = i;
                    format = f;
                    break;
                }
            }
            if (trackIdx < 0 || format == null) return null;
            extractor.selectTrack(trackIdx);

            String mime = format.getString(MediaFormat.KEY_MIME);
            int sampleRate = format.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                    ? format.getInteger(MediaFormat.KEY_SAMPLE_RATE) : SAMPLE_RATE;
            int channels = format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : CHANNELS;
            int encoderDelay = format.containsKey(MediaFormat.KEY_ENCODER_DELAY)
                    ? Math.max(0, format.getInteger(MediaFormat.KEY_ENCODER_DELAY)) : 0;

            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(format, null, null, 0);
            codec.start();

            int expectedSamples = (track.validFrames + 8192) * channels;
            short[] pcm = new short[Math.max(expectedSamples, 65536)];
            int pcmLen = 0;

            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false;
            boolean outputDone = false;

            while (!outputDone) {
                synchronized (lock) {
                    if (released) return null;
                }
                if (!inputDone) {
                    int inIdx = codec.dequeueInputBuffer(10_000);
                    if (inIdx >= 0) {
                        ByteBuffer inBuf = codec.getInputBuffer(inIdx);
                        int read = inBuf != null ? extractor.readSampleData(inBuf, 0) : -1;
                        if (read < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            codec.queueInputBuffer(inIdx, 0, read, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }

                int outIdx = codec.dequeueOutputBuffer(info, 10_000);
                if (outIdx >= 0) {
                    if (info.size > 0) {
                        ByteBuffer outBuf = codec.getOutputBuffer(outIdx);
                        if (outBuf != null) {
                            outBuf.position(info.offset);
                            outBuf.limit(info.offset + info.size);
                            int samples = info.size / 2;
                            if (pcmLen + samples > pcm.length) {
                                pcm = Arrays.copyOf(pcm, Math.max(pcm.length * 2, pcmLen + samples));
                            }
                            outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm, pcmLen, samples);
                            pcmLen += samples;
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true;
                    }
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

            int decodedFrames = pcmLen / channels;
            int trimStart = Math.min(encoderDelay, Math.max(0, decodedFrames - 1));
            int availFrames = decodedFrames - trimStart;
            int totalFrames = Math.min(availFrames, track.validFrames);
            if (totalFrames <= 0) return null;

            short[] trimmed = Arrays.copyOfRange(pcm, trimStart * channels, (trimStart + totalFrames) * channels);
            int loopStart = Math.min(track.loopStartFrame, Math.max(0, totalFrames - 1));
            int loopEnd = Math.min(track.loopEndFrame, totalFrames);
            if (loopEnd <= loopStart) {
                loopStart = 0;
                loopEnd = totalFrames;
            }
            return new DecodedTrack(track, sampleRate, channels, trimmed, loopStart, loopEnd, totalFrames);
        } catch (Exception e) {
            Log.w(TAG, "Failed to decode " + track, e);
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
