package com.oso.xmbhome.gba;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Synthesizes compact Game Boy Advance square-wave UI sound effects into the app cache
 * and plays them via SoundPool with zero runtime GC overhead.
 */
final class GbaSfx {
    private static final int SAMPLE_RATE = 22050;
    private final SoundPool pool;
    private final int blipId, confirmId, doorId, bumpId;

    GbaSfx(Context ctx) {
        pool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        File dir = new File(ctx.getCacheDir(), "gba_sfx");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        blipId = loadTone(dir, "blip.wav", new float[]{988f}, 24, 0.28f);
        confirmId = loadTone(dir, "confirm.wav", new float[]{784f, 1175f}, 45, 0.30f);
        doorId = loadTone(dir, "door.wav", new float[]{523f, 392f, 294f}, 42, 0.28f);
        bumpId = loadTone(dir, "bump.wav", new float[]{135f}, 75, 0.32f);
    }

    private int loadTone(File dir, String name, float[] freqs, int segMs, float amp) {
        File f = new File(dir, name);
        if (!f.exists()) {
            writeWav(f, freqs, segMs, amp);
        }
        return pool.load(f.getAbsolutePath(), 1);
    }

    void blip() { if (blipId != 0) pool.play(blipId, 0.35f, 0.35f, 1, 0, 1f); }

    void confirm() { if (confirmId != 0) pool.play(confirmId, 0.45f, 0.45f, 1, 0, 1f); }

    void door() { if (doorId != 0) pool.play(doorId, 0.45f, 0.45f, 1, 0, 1f); }

    void bump() { if (bumpId != 0) pool.play(bumpId, 0.35f, 0.35f, 1, 0, 1f); }

    void release() { pool.release(); }

    private static void writeWav(File dst, float[] freqs, int segMs, float amp) {
        int segSamples = SAMPLE_RATE * segMs / 1000;
        int totalSamples = segSamples * freqs.length;
        int dataBytes = totalSamples * 2;
        byte[] buf = new byte[44 + dataBytes];

        writeAscii(buf, 0, "RIFF");
        writeLe32(buf, 4, 36 + dataBytes);
        writeAscii(buf, 8, "WAVE");
        writeAscii(buf, 12, "fmt ");
        writeLe32(buf, 16, 16);
        writeLe16(buf, 20, 1); // PCM
        writeLe16(buf, 22, 1); // mono
        writeLe32(buf, 24, SAMPLE_RATE);
        writeLe32(buf, 28, SAMPLE_RATE * 2);
        writeLe16(buf, 32, 2);
        writeLe16(buf, 34, 16);
        writeAscii(buf, 36, "data");
        writeLe32(buf, 40, dataBytes);

        int idx = 44;
        for (int s = 0; s < freqs.length; s++) {
            float f = freqs[s];
            for (int i = 0; i < segSamples; i++) {
                double t = (double) i / SAMPLE_RATE;
                double env = 1.0 - (double) i / segSamples;
                double sq = Math.sin(2.0 * Math.PI * f * t) >= 0 ? 1.0 : -1.0;
                short val = (short) Math.round(sq * 32767.0 * amp * env);
                buf[idx++] = (byte) (val & 0xFF);
                buf[idx++] = (byte) ((val >> 8) & 0xFF);
            }
        }

        try (FileOutputStream fos = new FileOutputStream(dst)) {
            fos.write(buf);
        } catch (IOException ignored) { }
    }

    private static void writeAscii(byte[] b, int off, String s) {
        for (int i = 0; i < s.length(); i++) b[off + i] = (byte) s.charAt(i);
    }

    private static void writeLe16(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >> 8) & 0xFF);
    }

    private static void writeLe32(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >> 8) & 0xFF);
        b[off + 2] = (byte) ((v >> 16) & 0xFF);
        b[off + 3] = (byte) ((v >> 24) & 0xFF);
    }
}
