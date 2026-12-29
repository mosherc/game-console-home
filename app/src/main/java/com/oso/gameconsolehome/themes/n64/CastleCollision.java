package com.oso.gameconsolehome.themes.n64;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * SM64-style 3D triangle collision for Peach's Castle 1F, loaded from {@code assets/n64/castle_col.bin}.
 * Resolves vertical floor heights (including smooth climbing on the grand central stairs and side steps)
 * and horizontal sphere-vs-wall pushout so Mario never clips out of the castle.
 */
final class CastleCollision {
    private final float[] floorV; // 9 floats per triangle
    private final float[] wallV;  // 9 floats per triangle
    private final float[] wallN;  // 3 floats (unit normal) per wall triangle
    private final int numFloors, numWalls;

    private CastleCollision(float[] floorV, float[] wallV) {
        this.floorV = floorV;
        this.wallV = wallV;
        this.numFloors = floorV.length / 9;
        this.numWalls = wallV.length / 9;
        this.wallN = new float[numWalls * 3];
        for (int i = 0; i < numWalls; i++) {
            int o = i * 9;
            float ux = wallV[o + 3] - wallV[o], uy = wallV[o + 4] - wallV[o + 1], uz = wallV[o + 5] - wallV[o + 2];
            float vx = wallV[o + 6] - wallV[o], vy = wallV[o + 7] - wallV[o + 1], vz = wallV[o + 8] - wallV[o + 2];
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len > 1e-6f) {
                wallN[i * 3] = nx / len;
                wallN[i * 3 + 1] = ny / len;
                wallN[i * 3 + 2] = nz / len;
            }
        }
    }

    static CastleCollision load(Context ctx, String asset) throws Exception {
        byte[] bytes;
        try (InputStream in = ctx.getAssets().open(asset)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(65536);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            bytes = out.toByteArray();
        }
        ByteBuffer b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int nf = b.getInt();
        int nw = b.getInt();
        float[] fv = new float[nf * 9];
        float[] wv = new float[nw * 9];
        b.asFloatBuffer().get(fv);
        b.position(8 + nf * 36);
        b.asFloatBuffer().get(wv);
        return new CastleCollision(fv, wv);
    }

    /**
     * Returns the highest walkable floor Y at (x, z) that is at or below {@code refY + maxStepUp},
     * or {@code Float.NEGATIVE_INFINITY} if no floor lies underneath.
     */
    float floorHeight(float x, float z, float refY, float maxStepUp) {
        float limit = refY + maxStepUp;
        float best = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < numFloors; i++) {
            int o = i * 9;
            float x0 = floorV[o], z0 = floorV[o + 2];
            float x1 = floorV[o + 3], z1 = floorV[o + 5];
            float x2 = floorV[o + 6], z2 = floorV[o + 8];

            // Fast AABB reject in XZ
            if (x < Math.min(x0, Math.min(x1, x2)) - 0.02f || x > Math.max(x0, Math.max(x1, x2)) + 0.02f) continue;
            if (z < Math.min(z0, Math.min(z1, z2)) - 0.02f || z > Math.max(z0, Math.max(z1, z2)) + 0.02f) continue;

            float d = (z1 - z2) * (x0 - x2) + (x2 - x1) * (z0 - z2);
            if (Math.abs(d) < 1e-6f) continue;
            float a = ((z1 - z2) * (x - x2) + (x2 - x1) * (z - z2)) / d;
            float b = ((z2 - z0) * (x - x2) + (x0 - x2) * (z - z2)) / d;
            float c = 1f - a - b;
            if (a >= -0.002f && b >= -0.002f && c >= -0.002f) {
                float y = a * floorV[o + 1] + b * floorV[o + 4] + c * floorV[o + 7];
                if (y <= limit && y > best) best = y;
            }
        }
        return best;
    }

    /**
     * Pushes a horizontal cylinder (centered at pos[0], pos[1]+height*0.5, pos[2] with given radius)
     * out of any castle walls it penetrates. Runs two iterations for crisp corner sliding.
     */
    void resolveWalls(float[] pos, float radius, float bodyBottomOffset, float bodyTopOffset) {
        float yLo = pos[1] + bodyBottomOffset;
        float yHi = pos[1] + bodyTopOffset;
        float r2 = radius * radius;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < numWalls; i++) {
                int o = i * 9;
                float y0 = wallV[o + 1], y1 = wallV[o + 4], y2 = wallV[o + 7];
                float tMinY = Math.min(y0, Math.min(y1, y2));
                float tMaxY = Math.max(y0, Math.max(y1, y2));
                if (tMaxY < yLo || tMinY > yHi) continue;

                float x0 = wallV[o], z0 = wallV[o + 2];
                float x1 = wallV[o + 3], z1 = wallV[o + 5];
                float x2 = wallV[o + 6], z2 = wallV[o + 8];
                if (pos[0] < Math.min(x0, Math.min(x1, x2)) - radius
                        || pos[0] > Math.max(x0, Math.max(x1, x2)) + radius) continue;
                if (pos[2] < Math.min(z0, Math.min(z1, z2)) - radius
                        || pos[2] > Math.max(z0, Math.max(z1, z2)) + radius) continue;

                // Closest point on triangle in XZ (using its longest horizontal edge span)
                float nx = wallN[i * 3], nz = wallN[i * 3 + 2];
                float nl = (float) Math.hypot(nx, nz);
                if (nl < 1e-4f) continue;
                nx /= nl;
                nz /= nl;

                float dist = (pos[0] - x0) * nx + (pos[2] - z0) * nz;
                // Authentic SM64 one-sided wall pushout: ignore backfaces so underside staircase
                // walls and step backs never block Mario while climbing stairs.
                if (dist <= -0.18f || dist >= radius) continue;

                // Check projection onto the wall's horizontal span (tangent = (-nz, nx))
                float tx = -nz, tz = nx;
                float s0 = x0 * tx + z0 * tz;
                float s1 = x1 * tx + z1 * tz;
                float s2 = x2 * tx + z2 * tz;
                float sMin = Math.min(s0, Math.min(s1, s2));
                float sMax = Math.max(s0, Math.max(s1, s2));
                float sp = pos[0] * tx + pos[2] * tz;

                if (sp >= sMin - 0.05f && sp <= sMax + 0.05f) {
                    float push = radius - dist;
                    pos[0] += nx * push;
                    pos[2] += nz * push;
                } else if (dist > -0.05f) {
                    // Corner push from nearest endpoint (front side only)
                    float clamped = Math.max(sMin, Math.min(sMax, sp));
                    float ex = clamped * tx + (x0 * nx + z0 * nz) * nx;
                    float ez = clamped * tz + (x0 * nx + z0 * nz) * nz;
                    float dx = pos[0] - ex, dz = pos[2] - ez;
                    float d2 = dx * dx + dz * dz;
                    if (d2 > 1e-6f && d2 < r2) {
                        float d = (float) Math.sqrt(d2);
                        float push = radius - d;
                        pos[0] += (dx / d) * push;
                        pos[2] += (dz / d) * push;
                    }
                }
            }
        }
    }

    /**
     * Clips a camera ray from Mario's head ({@code fromX, fromY, fromZ}) to the desired camera
     * position ({@code toX, toY, toZ}) against all castle walls (both sides) so Lakitu's camera
     * never clips behind 2nd-floor balcony walls, pillars, or narrow corridor walls.
     */
    void clipCameraRay(float fromX, float fromY, float fromZ,
            float toX, float toY, float toZ, float[] outPos) {
        float dx = toX - fromX, dz = toZ - fromZ;
        float rayLen = (float) Math.hypot(dx, dz);
        float yLo = Math.min(fromY, toY) - 0.30f;
        float yHi = Math.max(fromY, toY) + 0.45f;
        float minT = 1.0f;
        if (rayLen > 0.1f) {
            // Cast 3 parallel rays (center + left/right frustum shoulders) so the camera's side edges
            // never peek behind nearby walls when Mario turns left or right.
            float px = -dz / rayLen, pz = dx / rayLen;
            float[] sideOffsets = {0f, -0.62f, 0.62f};
            for (float so : sideOffsets) {
                float fx = fromX + px * so, fz = fromZ + pz * so;
                float txEnd = toX + px * so, tzEnd = toZ + pz * so;
                float minX = Math.min(fx, txEnd) - 0.2f, maxX = Math.max(fx, txEnd) + 0.2f;
                float minZ = Math.min(fz, tzEnd) - 0.2f, maxZ = Math.max(fz, tzEnd) + 0.2f;
                for (int i = 0; i < numWalls; i++) {
                    int o = i * 9;
                    float y0 = wallV[o + 1], y1 = wallV[o + 4], y2 = wallV[o + 7];
                    if (Math.max(y0, Math.max(y1, y2)) < yLo || Math.min(y0, Math.min(y1, y2)) > yHi) continue;

                    float x0 = wallV[o], z0 = wallV[o + 2];
                    float x1 = wallV[o + 3], z1 = wallV[o + 5];
                    float x2 = wallV[o + 6], z2 = wallV[o + 8];
                    if (Math.max(x0, Math.max(x1, x2)) < minX || Math.min(x0, Math.min(x1, x2)) > maxX) continue;
                    if (Math.max(z0, Math.max(z1, z2)) < minZ || Math.min(z0, Math.min(z1, z2)) > maxZ) continue;

                    float nx = wallN[i * 3], nz = wallN[i * 3 + 2];
                    float nl = (float) Math.hypot(nx, nz);
                    if (nl < 1e-4f) continue;
                    nx /= nl; nz /= nl;

                    float denom = dx * nx + dz * nz;
                    if (Math.abs(denom) < 1e-4f) continue;
                    float t = ((x0 - fx) * nx + (z0 - fz) * nz) / denom;
                    if (t <= 0.04f || t >= minT) continue;

                    float hx = fx + dx * t;
                    float hz = fz + dz * t;
                    float tx = -nz, tz = nx;
                    float s0 = x0 * tx + z0 * tz;
                    float s1 = x1 * tx + z1 * tz;
                    float s2 = x2 * tx + z2 * tz;
                    float sp = hx * tx + hz * tz;
                    if (sp >= Math.min(s0, Math.min(s1, s2)) - 0.08f
                            && sp <= Math.max(s0, Math.max(s1, s2)) + 0.08f) {
                        minT = t;
                    }
                }
            }
        }
        if (minT < 1.0f) {
            // Pull back 0.95 world units in front of the wall so the near plane never clips into stone
            float safeT = Math.max(0.16f, minT - 0.95f / Math.max(0.95f, rayLen));
            outPos[0] = fromX + dx * safeT;
            outPos[1] = fromY + (toY - fromY) * Math.max(0.45f, safeT);
            outPos[2] = fromZ + dz * safeT;
        } else {
            outPos[0] = toX;
            outPos[1] = toY;
            outPos[2] = toZ;
        }
    }
}
