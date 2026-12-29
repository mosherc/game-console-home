package com.oso.gameconsolehome.themes.n64;

/**
 * Curated 3D wall slots for app paintings inside Peach's Castle 1F (Main Foyer, Mezzanine Balcony,
 * and open adjacent painting rooms), verified against {@code castle_col.bin}. Every slot sits flush
 * against an unbroken solid castle wall with walkable floor directly in front and zero overlap over
 * any doorway opening.
 */
final class CastleLayout {
    static final float SPAWN_X = -10.24f, SPAWN_Y = -0.50f, SPAWN_Z = 7.6f, SPAWN_YAW = 180f;
    static final float TOAD_X = -5.6f, TOAD_Y = 0.0f, TOAD_Z = 5.4f, TOAD_YAW = -135f;
    static final float STAR_X = -14.9f, STAR_Y = 2.35f, STAR_Z = 5.4f;

    static final class Slot {
        final float x, y, z;
        /** Facing direction in degrees: 0 = +Z, +90 = +X, 180 = -Z, -90 = -X. */
        final float yawDeg;
        final float width, height;
        final float floorY;
        final String wing;
        /** Precomputed unit normal pointing out from the wall into the room. */
        final float nx, nz;

        Slot(float x, float y, float z, float yawDeg, float width, float height, float floorY, String wing) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yawDeg = yawDeg;
            this.width = width;
            this.height = height;
            this.floorY = floorY;
            this.wing = wing;
            double rad = Math.toRadians(yawDeg);
            this.nx = (float) Math.sin(rad);
            this.nz = (float) Math.cos(rad);
        }

        /** Position in front of the painting where Mario lands on warp or return from an app. */
        float frontX(float dist) { return x + nx * dist; }
        float frontZ(float dist) { return z + nz * dist; }
    }

    /**
     * Ordered by visual prominence from spawn on the sunburst carpet, verified door-free against
     * Peach's Castle collision geometry:
     * 0..1 flank the red grand staircase on solid angled marble walls (clear of CCM & WF doors);
     * 2..3 flank the 2F Star Door at the top of the grand stairs (leaving the Star Door open);
     * 4..5 line the wide 2F diagonal mezzanine sky-mural walls (visible from spawn & balcony);
     * 6..7 sit on the 2F far-left and far-right solid balcony back walls;
     * 8..11 line the elevated West & East side galleries (clear of Bob-omb & JRB doors);
     * 12..17 line the wide unbroken front-left and front-right diagonal gallery walls;
     * 18..21 sit inside the connected painting rooms (Bob-omb, Snow, Fortress).
     */
    static final Slot[] SLOTS = {
        // 0..1: Ground-floor grand staircase wings, on the wall the hedges leave clear ([-17.57..-15.35] and [-5.11..-2.89])
        new Slot(-16.51f, 2.55f,  -6.17f,  -45f, 2.6f, 2.6f,  0.00f, "Main Hall"),
        new Slot( -3.95f, 2.55f,  -6.17f,   45f, 2.6f, 2.6f,  0.00f, "Main Hall"),

        // 2..3: 2F Grand Balcony flanking the Star Door (solid walls [-15.35..-11.77] and [-8.69..-5.11])
        new Slot(-13.56f, 7.65f, -10.12f,    0f, 2.8f, 2.8f,  5.12f, "Grand Balcony"),
        new Slot( -6.90f, 7.65f, -10.12f,    0f, 2.8f, 2.8f,  5.12f, "Grand Balcony"),

        // 4..5: 2F wide diagonal mezzanine sky-mural walls ([-21.49..-15.35] and [-5.11..1.02])
        new Slot(-18.42f, 7.65f, -13.18f,  -45f, 3.2f, 3.2f,  5.12f, "West Balcony"),
        new Slot( -2.05f, 7.65f, -13.18f,   45f, 3.2f, 3.2f,  5.12f, "East Balcony"),

        // 6..7: 2F far balcony solid back walls ([-24.57..-21.49] and [1.02..4.10] at Z = -16.37)
        new Slot(-23.03f, 7.65f, -16.25f,    0f, 2.6f, 2.8f,  5.12f, "West Balcony"),
        new Slot(  2.56f, 8.65f, -16.25f,    0f, 2.6f, 2.8f,  6.14f, "East Balcony"),

        // 8..11: Elevated West & East side galleries (clear of Bob-omb door at Z=[-8.7..-7.2] & JRB door at Z=[-3.1..-1.5])
        new Slot(-30.58f, 4.55f,  -2.00f,   90f, 2.9f, 3.0f,  2.05f, "West Gallery"),
        new Slot( 10.12f, 4.55f,  -4.85f,  -90f, 2.9f, 3.0f,  2.05f, "East Gallery"),
        new Slot(-30.58f, 4.55f,  -5.45f,   90f, 2.9f, 3.0f,  2.05f, "West Gallery"),
        new Slot( 10.12f, 4.55f,  -8.35f,  -90f, 2.9f, 3.0f,  2.05f, "East Gallery"),

        // 12..17: Front-Left & Front-Right unbroken diagonal gallery walls
        new Slot(-23.80f, 2.55f,   6.85f,  135f, 3.2f, 3.2f,  0.00f, "West Hall"),
        new Slot(  3.30f, 2.55f,   6.85f, -135f, 3.2f, 3.2f,  0.00f, "East Hall"),
        new Slot(-20.50f, 2.55f,  10.15f,  135f, 3.2f, 3.2f,  0.00f, "West Hall"),
        new Slot(  0.00f, 2.55f,  10.15f, -135f, 3.2f, 3.2f,  0.00f, "East Hall"),
        new Slot(-17.20f, 2.55f,  13.45f,  135f, 3.2f, 3.2f,  0.00f, "West Hall"),
        new Slot( -3.30f, 2.55f,  13.45f, -135f, 3.2f, 3.2f,  0.00f, "East Hall"),

        // 18..21: Classic SM64 painting rooms: sized and centered to seal each exact 6.14x6.14 wall recess!
        new Slot(-52.10f, 7.17f,  -4.60f,   90f, 6.24f, 6.24f,  3.07f, "Bob-omb Room"),
        new Slot(-42.00f, 4.55f, -14.55f,    0f, 3.4f,  3.4f,   2.05f, "Bob-omb Room"),
        new Slot(-23.03f, 0.00f, -43.40f,    0f, 6.24f, 6.24f, -4.09f, "Snow Room"),
        new Slot(  2.56f, 1.03f, -44.92f,    0f, 6.24f, 6.24f, -3.06f, "Fortress Room"),
    };

    private CastleLayout() {}
}
