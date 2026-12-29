package com.oso.gameconsolehome.avatar;

/** Column-major 4x4 helpers for GLES3 renderers, filling gaps in {@link android.opengl.Matrix}. */
public final class Mat {
    private Mat() { }

    /** Compose translation, rotation (quaternion x,y,z,w) and scale into a column-major 4x4. */
    public static void trs(float[] m, float[] t, float[] q, float[] s) {
        float x = q[0], y = q[1], z = q[2], w = q[3];
        float x2 = x + x, y2 = y + y, z2 = z + z;
        float xx = x * x2, xy = x * y2, xz = x * z2;
        float yy = y * y2, yz = y * z2, zz = z * z2;
        float wx = w * x2, wy = w * y2, wz = w * z2;
        m[0] = (1 - (yy + zz)) * s[0];
        m[1] = (xy + wz) * s[0];
        m[2] = (xz - wy) * s[0];
        m[3] = 0;
        m[4] = (xy - wz) * s[1];
        m[5] = (1 - (xx + zz)) * s[1];
        m[6] = (yz + wx) * s[1];
        m[7] = 0;
        m[8] = (xz + wy) * s[2];
        m[9] = (yz - wx) * s[2];
        m[10] = (1 - (xx + yy)) * s[2];
        m[11] = 0;
        m[12] = t[0];
        m[13] = t[1];
        m[14] = t[2];
        m[15] = 1;
    }

    /** A rough TRS decomposition (used only if a node is given as a matrix). */
    public static void decompose(float[] m, float[] t, float[] q, float[] s) {
        t[0] = m[12];
        t[1] = m[13];
        t[2] = m[14];
        float sx = len(m[0], m[1], m[2]), sy = len(m[4], m[5], m[6]), sz = len(m[8], m[9], m[10]);
        s[0] = sx;
        s[1] = sy;
        s[2] = sz;
        float[] r = {m[0] / sx, m[1] / sx, m[2] / sx, m[4] / sy, m[5] / sy, m[6] / sy, m[8] / sz, m[9] / sz, m[10] / sz};
        float tr = r[0] + r[4] + r[8];
        if (tr > 0) {
            float f = (float) Math.sqrt(tr + 1) * 2;
            q[3] = 0.25f * f;
            q[0] = (r[5] - r[7]) / f;
            q[1] = (r[6] - r[2]) / f;
            q[2] = (r[1] - r[3]) / f;
        } else if (r[0] > r[4] && r[0] > r[8]) {
            float f = (float) Math.sqrt(1 + r[0] - r[4] - r[8]) * 2;
            q[3] = (r[5] - r[7]) / f;
            q[0] = 0.25f * f;
            q[1] = (r[3] + r[1]) / f;
            q[2] = (r[6] + r[2]) / f;
        } else if (r[4] > r[8]) {
            float f = (float) Math.sqrt(1 + r[4] - r[0] - r[8]) * 2;
            q[3] = (r[6] - r[2]) / f;
            q[0] = (r[3] + r[1]) / f;
            q[1] = 0.25f * f;
            q[2] = (r[7] + r[5]) / f;
        } else {
            float f = (float) Math.sqrt(1 + r[8] - r[0] - r[4]) * 2;
            q[3] = (r[1] - r[3]) / f;
            q[0] = (r[6] + r[2]) / f;
            q[1] = (r[7] + r[5]) / f;
            q[2] = 0.25f * f;
        }
    }

    public static void lerp3(float[] out, float[] a, int ai, float[] b, int bi, float u) {
        out[0] = a[ai] + (b[bi] - a[ai]) * u;
        out[1] = a[ai + 1] + (b[bi + 1] - a[ai + 1]) * u;
        out[2] = a[ai + 2] + (b[bi + 2] - a[ai + 2]) * u;
    }

    /** Normalised quaternion lerp (shortest path), good enough at animation frame rates. */
    public static void nlerpQuat(float[] out, float[] a, int ai, float[] b, int bi, float u) {
        float ax = a[ai], ay = a[ai + 1], az = a[ai + 2], aw = a[ai + 3];
        float bx = b[bi], by = b[bi + 1], bz = b[bi + 2], bw = b[bi + 3];
        if (ax * bx + ay * by + az * bz + aw * bw < 0) {
            bx = -bx;
            by = -by;
            bz = -bz;
            bw = -bw;
        }
        float x = ax + (bx - ax) * u, y = ay + (by - ay) * u, z = az + (bz - az) * u, w = aw + (bw - aw) * u;
        float inv = 1f / (float) Math.sqrt(x * x + y * y + z * z + w * w);
        out[0] = x * inv;
        out[1] = y * inv;
        out[2] = z * inv;
        out[3] = w * inv;
    }

    private static float len(float x, float y, float z) { return (float) Math.sqrt(x * x + y * y + z * z); }
}
