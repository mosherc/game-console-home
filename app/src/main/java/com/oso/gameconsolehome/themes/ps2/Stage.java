package com.oso.gameconsolehome.themes.ps2;

import android.graphics.Matrix;

/**
 * The Browser's floor, seen as the console shows it: from above and in front, so what stands on it leans
 * away, the far rows smaller and closer together. Fitted to a capture's save grid (in the 1280 x 720 layout:
 * rows at 225, 301, 386 and 483, columns 151 apart at the back and 181 at the front), which puts the camera
 * 31.6 degrees down.
 *
 * World units: x right, up from the floor, z along the floor away from the camera's foot; a column is one
 * unit wide and a row one unit deep. Solids placed here use Solid's camera space (x right, y down, z ahead).
 */
final class Stage {
    static final float F = 2314.5f, CX = 640, CY = 360;
    /** The camera's height over the floor. */
    static final float HEIGHT = 7.555f;
    /** The save grid: the back row's distance, and its icons' size (they stand on the floor). */
    static final float GRID_BACK = 13.52f, ICON = 0.62f;
    /** The device row's distance (the cards' centres land where the console's do). */
    static final float DEVICE_Z = 11.38f;
    private static final float PITCH = (float) Math.toRadians(31.62);
    private static final float SIN = (float) Math.sin(PITCH), COS = (float) Math.cos(PITCH);

    private final float[] corner = new float[3], at = new float[12], src = new float[8], dst = new float[8];

    /** Camera space of a world point: out = x, y down, depth. */
    static void toCamera(float x, float up, float z, float[] out) {
        out[0] = x;
        out[1] = (HEIGHT - up) * COS - z * SIN;
        out[2] = z * COS + (HEIGHT - up) * SIN;
    }

    /** A world point on screen (out = x, y), and how many layout pixels a unit there spans. */
    float project(float x, float up, float z, float[] out) {
        toCamera(x, up, z, corner);
        out[0] = CX + F * corner[0] / corner[2];
        out[1] = CY + F * corner[1] / corner[2];
        return F / corner[2];
    }

    /**
     * The rotation turning a solid standing here into camera space: turned yaw about its own upright, then
     * tipped back by tilt (its top away from the camera).
     */
    static float[] standing(float tilt, float yaw) {
        return Solid.mul(Solid.rotX(PITCH - tilt), Solid.rotY(yaw));
    }

    /**
     * Fills m to map a w x h picture (origin at its centre) onto an upright card, width by height world
     * units, centred at (x, up, z) and turned yaw about the upright. Returns false if it's edge on.
     */
    boolean upright(float x, float up, float z, float width, float height, float yaw, float w, float h, Matrix m) {
        float c = (float) Math.cos(yaw) * width / 2, s = (float) Math.sin(yaw) * width / 2, half = height / 2;
        corners(x - c, up + half, z + s, x + c, up + half, z - s, x + c, up - half, z - s, x - c, up - half, z + s);
        return map(w, h, m);
    }

    /** As upright, for a picture lying on the floor's plane at height up, width by depth, its top edge away. */
    boolean flat(float x, float up, float z, float width, float depth, float w, float h, Matrix m) {
        float hw = width / 2, hd = depth / 2;
        corners(x - hw, up, z + hd, x + hw, up, z + hd, x + hw, up, z - hd, x - hw, up, z - hd);
        return map(w, h, m);
    }

    private void corners(float ax, float ay, float az, float bx, float by, float bz,
                         float cx, float cy, float cz, float dx, float dy, float dz) {
        at[0] = ax; at[1] = ay; at[2] = az; at[3] = bx; at[4] = by; at[5] = bz;
        at[6] = cx; at[7] = cy; at[8] = cz; at[9] = dx; at[10] = dy; at[11] = dz;
    }

    /** Maps a w x h picture's corners (top left, top right, bottom right, bottom left) onto the corners set. */
    private boolean map(float w, float h, Matrix m) {
        for (int i = 0; i < 4; i++) {
            toCamera(at[i * 3], at[i * 3 + 1], at[i * 3 + 2], corner);
            if (corner[2] < 0.1f) return false;
            dst[i * 2] = CX + F * corner[0] / corner[2];
            dst[i * 2 + 1] = CY + F * corner[1] / corner[2];
        }
        return onto(dst, w, h, m);
    }

    /** Fills m to map a w x h picture (origin at its centre) onto corners on screen (top left first, clockwise). */
    boolean onto(float[] corners, float w, float h, Matrix m) {
        src[0] = -w / 2; src[1] = -h / 2;
        src[2] = w / 2;  src[3] = -h / 2;
        src[4] = w / 2;  src[5] = h / 2;
        src[6] = -w / 2; src[7] = h / 2;
        return m.setPolyToPoly(src, 0, corners, 0, 4);
    }
}
