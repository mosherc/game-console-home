package com.oso.gameconsolehome.core;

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

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Music that loops as a game's does: an introduction, then a stretch that repeats without a seam. Tracks
 * are decoded whole (from res/raw) and mixed on a thread of their own, so a loop can land on an exact
 * frame, one track can fade into the next, and a one-shot can start in step with a picture.
 */
public class LoopPlayer {
    private static final String TAG = "LoopPlayer";
    private static final float DUCK_LEVEL = 0.25f, DUCK_SEC = 0.35f, SILENT = 0.001f;
    private static final int CHUNK_FRAMES = 1024;
    /** 20 ms, mixed across the loop's seam. */
    private static final int SEAM_FRAMES = 960;
    /** What AAC encoders put before the first sample, for a file that doesn't say. */
    private static final int USUAL_DELAY = 2112;

    /** A piece of music in res/raw; its frames are counted from where the music itself starts. */
    public static final class Track {
        final int rawResId, loopStart, loopEnd, frames;
        final boolean looping;

        private Track(int rawResId, boolean looping, int loopStart, int loopEnd, int frames) {
            this.rawResId = rawResId;
            this.looping = looping;
            this.loopStart = loopStart;
            this.loopEnd = loopEnd;
            this.frames = frames;
        }

        public static Track loop(int rawResId, int loopStart, int loopEnd, int frames) {
            return new Track(rawResId, true, loopStart, loopEnd, frames);
        }

        public static Track once(int rawResId, int frames) { return new Track(rawResId, false, 0, frames, frames); }
    }

    private static final class Pcm {
        final Track track;
        final short[] samples;
        final int sampleRate, channels, loopStart, loopEnd, frames;

        Pcm(Track track, short[] samples, int sampleRate, int channels, int frames) {
            this.track = track;
            this.samples = samples;
            this.sampleRate = sampleRate;
            this.channels = channels;
            this.frames = frames;
            loopEnd = Math.min(track.loopEnd, frames);
            loopStart = track.loopStart < loopEnd ? track.loopStart : 0;
        }
    }

    private final Context context;
    private final float volume, fadeInSec, fadeOutSec;
    private final Object lock = new Object();
    private final Map<Track, Pcm> preloaded = new HashMap<>();
    private final Thread worker;

    // what's wanted, guarded by lock
    private boolean active, ducked, released, cut, finished;
    private Track wanted;
    private int generation;

    // the worker's own
    private Pcm current;
    private int currentGeneration, frame, tailFrames;
    /** The frame past the loop's end that is fading out under its start, or -1. */
    private int seamFrame = -1;
    private float fade, duck = 1;
    private short[] mix = new short[0];
    private AudioTrack out;

    protected LoopPlayer(Context c, float volume, float fadeInSec, float fadeOutSec) {
        context = c.getApplicationContext();
        this.volume = volume;
        this.fadeInSec = fadeInSec;
        this.fadeOutSec = fadeOutSec;
        worker = new Thread(this::run, TAG);
        worker.setDaemon(true);
        worker.start();
    }

    /** Decodes tracks ahead of time, so they start the moment they're asked for. */
    protected final void preload(Track... tracks) {
        Thread t = new Thread(() -> {
            for (Track track : tracks) {
                synchronized (lock) {
                    if (released || preloaded.containsKey(track)) continue;
                }
                Pcm pcm = decode(track);
                synchronized (lock) {
                    if (pcm != null && !released) preloaded.put(track, pcm);
                }
            }
        }, TAG + "Preload");
        t.setDaemon(true);
        t.start();
    }

    /** Plays a track: now and from its start, or faded in once the one playing has faded out. */
    protected final void play(Track track, boolean now) {
        synchronized (lock) {
            if (released || !now && wanted == track && !finished) return;
            wanted = track;
            cut = now;
            generation++;
            finished = false;
            lock.notifyAll();
        }
    }

    public final void stop(boolean now) {
        synchronized (lock) {
            if (released) return;
            wanted = null;
            cut = now;
            generation++;
            lock.notifyAll();
        }
    }

    /** Off pauses at once; on again fades back in from there. */
    public final void setActive(boolean on) {
        synchronized (lock) {
            if (released || active == on) return;
            active = on;
            lock.notifyAll();
        }
    }

    public final void setDucked(boolean on) {
        synchronized (lock) {
            if (!released) ducked = on;
        }
    }

    public final void release() {
        synchronized (lock) {
            if (released) return;
            released = true;
            active = false;
            wanted = null;
            preloaded.clear();
            lock.notifyAll();
        }
        try {
            worker.join(400);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ---------------------------------------------------------------- the worker

    private void run() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        try {
            while (step()) { }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            closeOut();
            current = null;
        }
    }

    /** One chunk of sound, or one change of track; false once released. */
    private boolean step() throws InterruptedException {
        Track track;
        boolean now, on;
        int gen;
        synchronized (lock) {
            while (!released && (!active || wanted == null || finished) && (current == null || fade <= SILENT || cut)) {
                silence();
                if (wanted == null) current = null;
                lock.wait();
            }
            if (released) return false;
            on = active;
            track = wanted;
            now = cut;
            gen = generation;
        }
        if (!on) {
            silence();
            return true;
        }
        boolean change = current == null || current.track != track || now && currentGeneration != gen;
        if (change) {
            if (!now && current != null && fade > SILENT && out != null) {
                write(false);
                return true;
            }
            silence();
            if (track == null) {
                current = null;
                return true;
            }
            if (!load(track, now, gen)) return true;
        }
        openOut();
        if (out == null) {
            setActive(false);
            return true;
        }
        if (out.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) out.play();
        write(true);
        return true;
    }

    /** Makes a track the current one; false if it can't be read, or something else was asked for meanwhile. */
    private boolean load(Track track, boolean now, int gen) {
        Pcm pcm;
        synchronized (lock) {
            pcm = preloaded.get(track);
        }
        if (pcm == null) pcm = decode(track);
        synchronized (lock) {
            current = null;
            if (released || !active || generation != gen) return false;
            if (pcm == null) {
                wanted = null;
                return false;
            }
            current = pcm;
            currentGeneration = gen;
            frame = tailFrames = 0;
            seamFrame = -1;
            finished = false;
            fade = now ? 1 : 0;
            cut = false;
            return true;
        }
    }

    private void write(boolean fadeUp) {
        Pcm p = current;
        int ch = p.channels;
        if (mix.length != CHUNK_FRAMES * ch) mix = new short[CHUNK_FRAMES * ch];
        float fadeStep = 1 / ((fadeUp ? fadeInSec : fadeOutSec) * p.sampleRate), duckStep = 1 / (DUCK_SEC * p.sampleRate);
        float duckTo;
        synchronized (lock) {
            duckTo = ducked ? DUCK_LEVEL : 1;
        }
        for (int f = 0; f < CHUNK_FRAMES; f++) {
            fade = approach(fade, fadeUp ? 1 : 0, fadeStep);
            duck = approach(duck, duckTo, duckStep);
            if (frame >= p.loopEnd && p.track.looping) {
                seamFrame = frame;
                frame = p.loopStart;
            }
            if (frame >= p.loopEnd) {
                Arrays.fill(mix, f * ch, mix.length, (short) 0);
                tailFrames += CHUNK_FRAMES - f;
                break;
            }
            float in = seamFrame < 0 ? 1 : (frame - p.loopStart) / (float) SEAM_FRAMES;
            if (in >= 1 || seamFrame >= p.frames) seamFrame = -1;
            float gain = volume * fade * duck;
            for (int c = 0; c < ch; c++) {
                float s = p.samples[frame * ch + c];
                if (seamFrame >= 0) s = p.samples[seamFrame * ch + c] * (1 - in) + s * in;
                mix[f * ch + c] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(s * gain)));
            }
            if (seamFrame >= 0) seamFrame++;
            frame++;
        }
        out.write(mix, 0, mix.length, AudioTrack.WRITE_BLOCKING);
        // a one-shot is over once silence has pushed the last of it out of the buffer
        if (tailFrames >= out.getBufferSizeInFrames()) {
            synchronized (lock) {
                if (generation == currentGeneration) finished = true;
            }
            fade = 0;
        }
    }

    private static float approach(float v, float to, float step) {
        return v < to ? Math.min(to, v + step) : Math.max(to, v - step);
    }

    // ---------------------------------------------------------------- output

    private void openOut() {
        if (out != null && out.getSampleRate() == current.sampleRate && out.getChannelCount() == current.channels) return;
        closeOut();
        int mask = current.channels == 1 ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
        int min = AudioTrack.getMinBufferSize(current.sampleRate, mask, AudioFormat.ENCODING_PCM_16BIT);
        try {
            out = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(current.sampleRate)
                            .setChannelMask(mask)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(Math.max(min * 2, CHUNK_FRAMES * current.channels * 2 * 4))
                    .build();
        } catch (RuntimeException e) {
            Log.w(TAG, "no audio output", e);
        }
    }

    private void silence() {
        fade = 0;
        if (out == null) return;
        if (out.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) out.pause();
        out.flush();
    }

    private void closeOut() {
        if (out == null) return;
        silence();
        out.release();
        out = null;
    }

    // ---------------------------------------------------------------- decoding

    private Pcm decode(Track track) {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        try (AssetFileDescriptor file = context.getResources().openRawResourceFd(track.rawResId)) {
            extractor.setDataSource(file.getFileDescriptor(), file.getStartOffset(), file.getLength());
            MediaFormat format = selectAudio(extractor);
            if (format == null) return null;
            int delay = format.containsKey(MediaFormat.KEY_ENCODER_DELAY) ? format.getInteger(MediaFormat.KEY_ENCODER_DELAY) : -1;
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, null, null, 0);
            codec.start();

            int channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            short[] pcm = new short[(track.frames + 8192) * channels];
            int length = 0;
            boolean allIn = false, allOut = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            while (!allOut) {
                synchronized (lock) {
                    if (released) return null;
                }
                if (!allIn) allIn = feed(extractor, codec);
                int i = codec.dequeueOutputBuffer(info, 10_000);
                if (i < 0) continue;
                ByteBuffer b = codec.getOutputBuffer(i);
                if (b != null && info.size > 0) {
                    b.position(info.offset).limit(info.offset + info.size);
                    int n = info.size / 2;
                    if (length + n > pcm.length) pcm = Arrays.copyOf(pcm, Math.max(pcm.length * 2, length + n));
                    b.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm, length, n);
                    length += n;
                }
                codec.releaseOutputBuffer(i, false);
                allOut = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
            }
            MediaFormat decoded = codec.getOutputFormat();
            channels = decoded.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            int total = length / channels, skip = leadIn(total, track.frames, delay);
            int frames = Math.min(total - skip, track.frames);
            Log.i(TAG, context.getResources().getResourceEntryName(track.rawResId) + ": " + total + " frames, "
                    + track.frames + " wanted, delay " + delay + ", skipped " + skip);
            if (frames <= 0) return null;
            return new Pcm(track, Arrays.copyOfRange(pcm, skip * channels, (skip + frames) * channels),
                    decoded.getInteger(MediaFormat.KEY_SAMPLE_RATE), channels, frames);
        } catch (Exception e) {
            Log.w(TAG, "can't decode " + track.rawResId, e);
            return null;
        } finally {
            if (codec != null) codec.release();
            extractor.release();
        }
    }

    /**
     * The encoder's silence before the music, which must go for loops to land. Some decoders have already
     * cut it, which shows in how many frames come out.
     */
    private static int leadIn(int decoded, int wanted, int delay) {
        int extra = decoded - wanted;
        if (delay >= 0) return extra > delay / 2 ? delay : 0;
        return extra >= USUAL_DELAY * 7 / 8 ? Math.min(USUAL_DELAY, extra) : 0;
    }

    private static MediaFormat selectAudio(MediaExtractor extractor) {
        for (int i = 0; i < extractor.getTrackCount(); i++) {
            MediaFormat f = extractor.getTrackFormat(i);
            String mime = f.getString(MediaFormat.KEY_MIME);
            if (mime == null || !mime.startsWith("audio/")) continue;
            extractor.selectTrack(i);
            return f;
        }
        return null;
    }

    /** Hands the decoder its next piece; true once that was the last. */
    private static boolean feed(MediaExtractor extractor, MediaCodec codec) {
        int i = codec.dequeueInputBuffer(10_000);
        if (i < 0) return false;
        ByteBuffer b = codec.getInputBuffer(i);
        int n = b != null ? extractor.readSampleData(b, 0) : -1;
        if (n < 0) {
            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            return true;
        }
        codec.queueInputBuffer(i, 0, n, extractor.getSampleTime(), 0);
        extractor.advance();
        return false;
    }
}
