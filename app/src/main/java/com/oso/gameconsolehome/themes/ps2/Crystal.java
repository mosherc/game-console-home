package com.oso.gameconsolehome.themes.ps2;

import android.graphics.Canvas;
import android.graphics.Color;

import java.util.Calendar;

/**
 * System Configuration's crystal clock: twelve glass hexagonal rods set around the ring of lights like the
 * hours of a dial, the whole wheel tilting with the time (as imsaud.me's recreation does), the rod of the
 * current hour lit cyan; and five glass cubes tumbling down the left, one of them blue for the item in view.
 */
final class Crystal {
    /** Rod geometry about the ring, in ring radii (measured on captures): centre distance, length, radius. */
    private static final float ROD_AT = 2.55f, ROD_LEN = 2.15f, ROD_R = 0.27f;
    private static final float F = 900, DEPTH = 900;
    /** The cubes' places about the wheel's centre, and how long each takes to turn over. */
    private static final float[][] CUBES = {{-110, -205}, {-350, -82}, {-100, 22}, {-330, 152}, {-112, 262}};
    private static final float[] CUBE_SECONDS = {14, 11, 16, 13, 10};
    private static final float[][] CUBE_AXES = {{1, 1, 0}, {-1, 1, 1}, {1, 0, -1}, {0, -1, 1}, {1, -1, 1}};
    private static final float CUBE = 92;

    private final Solid[] rods = new Solid[12];
    private final Solid[] cubes = new Solid[5];
    private final Solid.Look rod, hourRod, cube, blueCube;
    private final Integer[] order = new Integer[12];
    private final float[] p = new float[3];

    Crystal() {
        float r = Orbs.R;
        for (int i = 0; i < rods.length; i++) {
            rods[i] = Solid.hexRod(ROD_R * r, ROD_LEN * r);
            order[i] = i;
        }
        for (int i = 0; i < cubes.length; i++) cubes[i] = Solid.box(CUBE, CUBE, CUBE);
        rod = new Solid.Look(Color.argb(140, 80, 150, 240), Color.argb(200, 190, 230, 255), true);
        hourRod = new Solid.Look(Color.argb(190, 40, 230, 255), Color.argb(230, 200, 255, 255), true);
        cube = new Solid.Look(Color.argb(150, 205, 200, 235), Color.argb(200, 240, 240, 255), true);
        cube.frame = 0.62f;
        cube.inner = Color.argb(70, 20, 16, 40);
        blueCube = new Solid.Look(Color.argb(215, 40, 130, 255), Color.argb(230, 150, 220, 255), true);
        blueCube.frame = 0.62f;
        blueCube.inner = Color.argb(150, 20, 90, 230);
    }

    /**
     * Draws the wheel about (cx, cy): grow 0 to 1 bursts the rods out of the ring; cubes 0 to 1 brings the
     * cubes in; blue picks the cube that is lit (-1 for none).
     */
    void draw(Canvas c, float cx, float cy, float grow, float cubesIn, int blue, long wall) {
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(wall);
        int hour = now.get(Calendar.HOUR) % 12;
        float seconds = now.get(Calendar.SECOND) + now.get(Calendar.MILLISECOND) / 1000f;
        double hand = Math.toRadians(30 * hour);
        float[] wheel = Solid.mul(Solid.mul(Solid.rotX((float) Math.toRadians(-20)), Solid.rotY((float) Math.toRadians(15))),
                Solid.rotAxis((float) Math.sin(hand), (float) -Math.cos(hand), 0, (float) (seconds / 60 * Math.PI * 2)));
        if (grow > 0) drawRods(c, cx, cy, grow, hour, wheel, wall);
        if (cubesIn > 0) drawCubes(c, cx, cy, cubesIn, blue, wall);
    }

    private final float[] depth = new float[12];

    private void drawRods(Canvas c, float cx, float cy, float grow, int hour, float[] wheel, long wall) {
        float r = Orbs.R;
        float spin = (float) (wall % 20_000L / 20_000.0 * Math.PI * 2);
        float[][] m = new float[12][];
        float[][] at = new float[12][];
        for (int i = 0; i < 12; i++) {
            float a = (float) Math.toRadians(30 * i);
            // a rod points out from the centre; it spins slowly about its own length
            float[] local = Solid.mul(Solid.rotZ(a), Solid.rotY(spin));
            m[i] = Solid.mul(wheel, local);
            float dist = (ROD_AT * grow + 0.4f * (1 - grow)) * r;
            Solid.apply(wheel, (float) -Math.sin(-a) * dist, (float) -Math.cos(a) * dist, 0, p);
            at[i] = new float[] {p[0], p[1], p[2] + DEPTH};
            depth[i] = at[i][2];
        }
        java.util.Arrays.sort(order, (x, y) -> Float.compare(depth[y], depth[x]));
        for (Integer idx : order) {
            int i = idx;
            Solid s = rods[i];
            float k = Math.max(0.05f, grow);
            float[] scaled = scale(m[i], k);
            if (!s.place(scaled, at[i][0], at[i][1], at[i][2], F, cx, cy)) continue;
            s.draw(c, i == hour ? hourRod : rod, Math.min(1, grow * 1.4f));
        }
    }

    private void drawCubes(Canvas c, float cx, float cy, float in, int blue, long wall) {
        for (int i = 0; i < cubes.length; i++) {
            float[] ax = CUBE_AXES[i];
            float len = (float) Math.sqrt(ax[0] * ax[0] + ax[1] * ax[1] + ax[2] * ax[2]);
            float turn = (float) (wall % (long) (CUBE_SECONDS[i] * 1000) / (CUBE_SECONDS[i] * 1000.0) * Math.PI * 2);
            float[] m = scale(Solid.rotAxis(ax[0] / len, ax[1] / len, ax[2] / len, turn), in);
            if (!cubes[i].place(m, CUBES[i][0], CUBES[i][1], DEPTH - 120, F, cx, cy)) continue;
            cubes[i].draw(c, i == blue ? blueCube : cube, in);
        }
    }

    private static float[] scale(float[] m, float k) {
        float[] r = new float[9];
        for (int i = 0; i < 9; i++) r[i] = m[i] * k;
        return r;
    }
}
