package com.oso.gameconsolehome.themes.xmb;

import android.content.Context;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.LocalDateTime;
import java.time.YearMonth;

/**
 * The PS3's month and time-of-day background ("Original" colour), as a 16 x 9 picture.
 *
 * Ported from MaXMB (src/js/ps3wave/monthbg.js, MIT, MaxiBono): measurements of the console's background
 * every half hour, four times a month, kept as 20 shared pictures (a mean plus 20 components) and how much
 * of each every moment takes. assets/xmb/monthbg.bin holds the decoded floats:
 * int32 R, N, T, Q; float mu[N]; float basis[R*N]; float coef[Q*T*R].
 */
public final class MonthBg {
    public static final int W = 16, H = 9;
    private static MonthBg instance;

    private final int R, N, T, Q;
    private final float[] mu, basis, coef;

    private MonthBg(Context c) throws IOException {
        try (InputStream in = c.getAssets().open("xmb/monthbg.bin")) {
            byte[] all = readAll(in);
            ByteBuffer b = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
            R = b.getInt(); N = b.getInt(); T = b.getInt(); Q = b.getInt();
            mu = new float[N]; basis = new float[R * N]; coef = new float[Q * T * R];
            b.asFloatBuffer().get(mu);
            b.position(16 + N * 4);
            b.asFloatBuffer().get(basis);
            b.position(16 + N * 4 + R * N * 4);
            b.asFloatBuffer().get(coef);
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(1 << 18);
        byte[] buf = new byte[1 << 16];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        return out.toByteArray();
    }

    public static synchronized MonthBg get(Context c) {
        if (instance == null) {
            try {
                instance = new MonthBg(c.getApplicationContext());
            } catch (IOException e) {
                throw new IllegalStateException("monthbg.bin missing", e);
            }
        }
        return instance;
    }

    /** Month as 0-12 with the day folded in (9.5 is mid-October). */
    public static float monthOf(LocalDateTime t) {
        int days = YearMonth.of(t.getYear(), t.getMonthValue()).lengthOfMonth();
        return (t.getMonthValue() - 1) + (t.getDayOfMonth() - 1 + (t.getHour() + t.getMinute() / 60f) / 24f) / days;
    }

    public static float dayFraction(LocalDateTime t) {
        return (t.getHour() * 60 + t.getMinute() + t.getSecond() / 60f) / 1440f;
    }

    /** 16 x 9 RGB, 0-255, top row first, into out (length 432). */
    public void compute(float month, float dayFrac, float[] out) {
        float q = ((month * 4) % Q + Q) % Q;
        int q0 = (int) Math.floor(q);
        float fq = q - q0;
        float t = (dayFrac * 1440f - 0.5f) / 30f;
        t = ((t % T) + T) % T;
        int t0 = (int) Math.floor(t);
        float ft = t - t0;
        float[] w = new float[R];
        add(w, q0, t0, (1 - fq) * (1 - ft));
        add(w, q0 + 1, t0, fq * (1 - ft));
        add(w, q0, t0 + 1, (1 - fq) * ft);
        add(w, q0 + 1, t0 + 1, fq * ft);
        for (int i = 0; i < N; i++) {
            float v = mu[i];
            for (int r = 0; r < R; r++) v += w[r] * basis[r * N + i];
            out[i] = Math.max(0, Math.min(255, v));
        }
    }

    private void add(float[] w, int qq, int tt, float k) {
        int j = ((qq % Q) * T + (tt % T)) * R;
        for (int r = 0; r < R; r++) w[r] += coef[j + r] * k;
    }
}
