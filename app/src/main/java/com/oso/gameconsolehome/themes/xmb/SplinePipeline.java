package com.oso.gameconsolehome.themes.xmb;

/**
 * The XMB wave's displacement texture, computed on the CPU each frame.
 *
 * A Java port of linkev/PlayStation-3-XMB (ps3xmbwave/spline-reverse.js, MIT License, (c) 2025 Mart),
 * as adapted in MaXMB's wavegl.js: a reverse-engineered take on the PS3's spline.elf that builds a table
 * of spline coefficients, runs it through an 8-iteration kernel, and evaluates a cubic B-spline per row.
 * Allocation-free per frame.
 */
final class SplinePipeline {
    private static final int TABLE = 0x169;
    private static final int ITERS = 8;
    private static final int B380 = 0x2200;
    private static final float[] NORM_A = {0.39584f, -0.0052389996f, -0.58664495f, 0.189007f};
    private static final float[] NORM_B = {-0.003751f, -0.57536095f, 0.161975f, 0.417137f};
    private static final int[] R37 = {0x00, 0x11, 0x22, 0x33};

    // Tuning (MaXMB's REAL_WAVE_DEFAULTS, retuned from linkev against PS3 captures).
    static final float FLOW_SPEED = 0.18f, TENSION = 0.12f, DAMPING = 0.0001f, LENGTH = 0.306001f,
            SPACING = 407.658f, TIME_STEP = 1f, BAND_AMP = 0.2f, BAND_FREQ2 = 7f, BAND_AMP2 = 0.025f,
            TRAVEL_SPEED1 = 0.25f, TRAVEL_AMP1 = 0.014f, TRAVEL_SPEED2 = 0.15f, TRAVEL_AMP2 = 0.008f,
            PERTURBATION = 0.0998587f, PERTURBATION_SCALE = 0.07f, WAVE_COS_AMP = 0.09f, WAVE_BIAS = -0.1f,
            WAVE_HEIGHT = 0.5f, SOFT_CLIP = 0.22f, BLEND = 0.45f, DESCRIPTOR = 0.7f, MOTION = 0.65f,
            KERNEL_GAIN = 0.04f, NORMALIZE_GAIN = 0.08f, PHASE_STEP = 0.45f, INDEX_JITTER = 0.006f,
            TEMPORAL = 0.84f, FFD1X = 1.5f, FFD2X = 2.82755f, FFD_OFFSET_Y = -0.469999f, FRESNEL_SCALE = 1.3f;
    private static final int SEED = 1337;

    private final byte[] b380 = new byte[B380];
    private final float[] b300 = new float[4];
    private final float[] coeffs = new float[TABLE * 16];
    private final float[] table = new float[TABLE * 4];
    private final float[] packed = new float[ITERS * 8 * 4];
    private final float[] packedPrev = new float[ITERS * 8 * 4];
    private final float[] cp = new float[28];
    private final float[] v0 = new float[4], v1 = new float[4], v2 = new float[4], v3 = new float[4];
    private final float[][] stores = new float[8][4];
    private final float[] idx = new float[4];

    SplinePipeline() {
        for (int i = 0; i < B380; i++) {
            float f = i / (float) B380;
            double wave = Math.sin((f * 97.0) * (0.3 + LENGTH)) * 0.5
                    + Math.sin((f * 211.0) * (0.15 + TENSION * 3.0)) * 0.3
                    + Math.sin((f * 17.0) * (0.2 + PERTURBATION_SCALE * 2.0)) * 0.2;
            double noise = hash01(i * 13.37 + SEED * 0.01) * 2.0 - 1.0;
            double v = clamp01((wave * DESCRIPTOR + noise * 0.35 + 1.0) * 0.5);
            b380[i] = (byte) (int) (v * 255);
        }
        b300[0] = DAMPING;
        b300[1] = LENGTH;
        b300[2] = TENSION;
        b300[3] = SPACING * 0.001f;
    }

    private static double clamp01(double v) { return Math.max(0, Math.min(1, v)); }
    private static double fract(double v) { return v - Math.floor(v); }
    private static double hash01(double x) { return fract(Math.sin(x) * 43758.5453123); }

    private void buildTable(float time) {
        int stride = 0x130;
        double phase = time * FLOW_SPEED * TIME_STEP * MOTION;
        for (int entry = 0; entry < TABLE; entry++) {
            int entryBase = entry * 16, descBase = (entry * stride) % B380;
            for (int blk = 0; blk < 4; blk++) {
                for (int lane = 0; lane < 4; lane++) {
                    int byteIdx = (descBase + blk * 0x10 + lane * 4 + (entry % 7)) % B380;
                    double b = (b380[byteIdx] & 0xff) / 255.0;
                    double harmonic = Math.sin(entry * 0.07 + blk * 0.91 + lane * 1.37 + phase * 0.23);
                    coeffs[entryBase + blk * 4 + lane] = (float) ((b * 2 - 1) * 0.75 + harmonic * 0.25);
                }
            }
        }
        for (int i = 0; i < TABLE; i++) {
            int c = i * 16, t = i * 4;
            for (int lane = 0; lane < 4; lane++) {
                float raw = coeffs[c + lane] * b300[0] + coeffs[c + 4 + lane] * b300[1]
                        + coeffs[c + 8 + lane] * b300[2] + coeffs[c + 12 + lane] * b300[3];
                float denomAbs = Math.max(Math.abs(NORM_B[lane]), 0.05f);
                float denom = NORM_B[lane] < 0 ? -denomAbs : denomAbs;
                table[t + lane] = (float) Math.tanh((raw - NORM_A[lane]) / denom * NORMALIZE_GAIN);
            }
        }
    }

    private void sample(float idxF, float[] out) {
        int i0 = ((int) Math.floor(idxF)) % TABLE, i1 = (i0 + 1) % TABLE;
        float t = (float) (idxF - Math.floor(idxF));
        for (int k = 0; k < 4; k++) out[k] = table[i0 * 4 + k] * (1 - t) + table[i1 * 4 + k] * t;
    }

    private static void mix(float[] a, float[] b, float t, float[] out) {
        for (int k = 0; k < 4; k++) out[k] = a[k] * (1 - t) + b[k] * t;
    }

    private void runKernel(float time) {
        for (int iter = 0; iter < ITERS; iter++) {
            double phase = time * PHASE_STEP + iter * 0.37;
            for (int lane = 0; lane < 4; lane++) {
                int word = (R37[lane] + iter * 0x13) & 0xff;
                int base = (19 * ((word >> 4) & 0xff) + (word & 0xf)) % TABLE;
                double off = Math.sin(phase + lane * 0.77) * INDEX_JITTER * TABLE;
                double v = (base + off) % TABLE;
                idx[lane] = (float) (v < 0 ? v + TABLE : v);
            }
            sample(idx[0], v0); sample(idx[1], v1); sample(idx[2], v2); sample(idx[3], v3);
            float mixA = (float) (0.5 + 0.5 * Math.sin(phase * 0.7));
            float mixB = (float) (0.5 + 0.5 * Math.cos(phase * 0.9));
            mix(v0, v1, mixA, stores[0]);
            mix(v1, v2, mixB, stores[1]);
            mix(v2, v3, mixA, stores[2]);
            mix(v3, v0, mixB, stores[3]);
            for (int k = 0; k < 4; k++) {
                stores[4][k] = v1[k] - v0[k];
                stores[5][k] = v2[k] - v1[k];
                stores[6][k] = v3[k] - v2[k];
                stores[7][k] = v0[k] - v3[k];
            }
            for (int s = 0; s < 8; s++) System.arraycopy(stores[s], 0, packed, (iter * 8 + s) * 4, 4);
        }
        for (int i = 0; i < packed.length; i++) {
            float sm = packedPrev[i] * TEMPORAL + packed[i] * (1 - TEMPORAL);
            packed[i] = sm;
            packedPrev[i] = sm;
        }
    }

    private float evalSpline(float u) {
        int n = cp.length - 3;
        float s = Math.max(0, Math.min(u * n, n - 1e-6f));
        int seg = (int) s;
        float t = s - seg, t2 = t * t, t3 = t2 * t;
        return ((1 - 3 * t + 3 * t2 - t3) / 6) * cp[seg] + ((4 - 6 * t2 + 3 * t3) / 6) * cp[seg + 1]
                + ((1 + 3 * t + 3 * t2 - 3 * t3) / 6) * cp[seg + 2] + (t3 / 6) * cp[seg + 3];
    }

    /** Fill out (width * height floats, row-major) with the displacement for this moment. */
    void write(float time, float[] out, int width, int height) {
        buildTable(time);
        runKernel(time);
        int kvCount = ITERS * 8;
        float flow = time * FLOW_SPEED * TIME_STEP;
        for (int row = 0; row < height; row++) {
            float z = (row / (float) Math.max(1, height - 1)) * 2 - 1;
            float rowPhase = flow * 0.25f + z * 1.7f;
            for (int i = 0; i < cp.length; i++) {
                float x = i / (float) (cp.length - 1);
                float kvf = row * 0.93f + i * 0.61f + flow * 0.35f;
                int kv0 = (((int) Math.floor(kvf)) % kvCount + kvCount) % kvCount, kv1 = (kv0 + 1) % kvCount;
                float kt = (float) (kvf - Math.floor(kvf));
                int k0 = kv0 * 4, k1 = kv1 * 4;
                float kx = packed[k0] * (1 - kt) + packed[k1] * kt;
                float ky = packed[k0 + 1] * (1 - kt) + packed[k1 + 1] * kt;
                float kz = packed[k0 + 2] * (1 - kt) + packed[k1 + 2] * kt;
                float kw = packed[k0 + 3] * (1 - kt) + packed[k1 + 3] * kt;
                double reCore = (kx * 0.45 + ky * 0.25 + kz * 0.2 + kw * 0.1) * KERNEL_GAIN
                        + Math.sin(rowPhase + x * 6.2) * BAND_AMP
                        + Math.cos(z * BAND_FREQ2 + x * 4.8 + flow * 0.09) * BAND_AMP2;
                double legacy = Math.sin((x * Math.PI * 1.3 + z * 0.8) - flow * TRAVEL_SPEED1) * TRAVEL_AMP1 * TENSION
                        + Math.sin((x * Math.PI * 2.8 - z * 1.2) + flow * TRAVEL_SPEED2) * TRAVEL_AMP2
                        + PERTURBATION * PERTURBATION_SCALE
                        * Math.sin((x * (4.0 + LENGTH * 2.0) + z * 4.0 - flow * 0.6) * (SPACING * 0.01));
                cp[i] = (float) (reCore * BLEND + legacy * (1.0 - BLEND));
            }
            int rowBase = row * width;
            for (int xi = 0; xi < width; xi++) out[rowBase + xi] = evalSpline(xi / (float) Math.max(1, width - 1));
        }
    }
}
