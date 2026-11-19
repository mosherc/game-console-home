package com.oso.gameconsolehome.themes.ps2;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * A small polyhedron drawn in perspective on a Canvas: the boot's towers, the System Configuration rods
 * and cubes. Camera space has x right, y down and z into the screen; the camera sits at the origin.
 */
final class Solid {
    /** How a solid's faces are painted. */
    static final class Look {
        int fill;
        /** Glass draws its far faces too, behind the near ones; anything else culls them. */
        boolean glass;
        /** Glass faces as a frame: the inner part of each face (this fraction of it) is left darker. */
        float frame;
        int inner;

        /** No outlines: a solid's edges show only where its faces' shading changes, as the console's do. */
        Look(int fill, boolean glass) {
            this.fill = fill;
            this.glass = glass;
        }
    }

    /** The light's direction: from the upper left and the viewer, into the scene. */
    private static final float LX = 0.45f, LY = 0.7f, LZ = 0.55f;

    final float[] verts;
    final int[][] faces;
    private final float[] cam, scr;
    private final float[] normalZ;
    private final Path path = new Path();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Solid(float[] verts, int[][] faces) {
        this.verts = verts;
        this.faces = faces;
        cam = new float[verts.length];
        scr = new float[verts.length / 3 * 2];
        normalZ = new float[faces.length];
        path.setFillType(Path.FillType.EVEN_ODD);
    }

    /** A box centred on its origin, w by h by d. */
    static Solid box(float w, float h, float d) {
        float x = w / 2, y = h / 2, z = d / 2;
        float[] v = {
                -x, -y, -z,  x, -y, -z,  x, y, -z,  -x, y, -z,
                -x, -y, z,   x, -y, z,   x, y, z,   -x, y, z};
        int[][] f = {{0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7}, {1, 5, 6, 2}, {4, 5, 1, 0}, {3, 2, 6, 7}};
        return new Solid(v, f);
    }

    /** A hexagonal prism along y, centred on its origin: radius r (centre to corner), length len. */
    static Solid hexRod(float r, float len) {
        float[] v = new float[36];
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i;
            float x = (float) Math.cos(a) * r, z = (float) Math.sin(a) * r;
            v[i * 3] = x; v[i * 3 + 1] = -len / 2; v[i * 3 + 2] = z;
            v[18 + i * 3] = x; v[18 + i * 3 + 1] = len / 2; v[18 + i * 3 + 2] = z;
        }
        int[][] f = new int[8][];
        for (int i = 0; i < 6; i++) {
            int j = (i + 1) % 6;
            f[i] = new int[] {i, j, 6 + j, 6 + i};
        }
        f[6] = new int[] {5, 4, 3, 2, 1, 0};
        f[7] = new int[] {6, 7, 8, 9, 10, 11};
        return new Solid(v, f);
    }

    /**
     * Places the solid: rotation m (row major 3 x 3, model to camera), then the offset, then projects it
     * with focal length f about (cx, cy). Returns false when any corner is behind the camera.
     */
    boolean place(float[] m, float ox, float oy, float oz, float f, float cx, float cy) {
        for (int i = 0; i < verts.length; i += 3) {
            float x = verts[i], y = verts[i + 1], z = verts[i + 2];
            float X = m[0] * x + m[1] * y + m[2] * z + ox;
            float Y = m[3] * x + m[4] * y + m[5] * z + oy;
            float Z = m[6] * x + m[7] * y + m[8] * z + oz;
            if (Z < 1e-3f) return false;
            cam[i] = X; cam[i + 1] = Y; cam[i + 2] = Z;
            int k = i / 3 * 2;
            scr[k] = cx + f * X / Z;
            scr[k + 1] = cy + f * Y / Z;
        }
        return true;
    }

    /** A face: its outline on screen, its centre there, and how squarely it meets the light. */
    interface FaceVisitor { void face(Path outline, float x, float y, float light); }

    /**
     * After place(): each face turned toward the camera (front) or away from it, for drawing faces some
     * other way (glass that bends what's behind it, and shows its far edges through).
     */
    void faces(boolean front, FaceVisitor v) {
        centre();
        for (int i = 0; i < faces.length; i++) {
            if ((facing(faces[i]) < 0) != front) continue;
            int[] f = faces[i];
            float x = 0, y = 0;
            for (int k : f) { x += scr[k * 2]; y += scr[k * 2 + 1]; }
            path.rewind();
            outline(f, 1);
            v.face(path, x / f.length, y / f.length, lightOf(f));
        }
    }

    /**
     * After place(): a face's corners on screen (x, y pairs in the face's own order, eight floats for a box
     * face), for mapping a picture onto it. Returns whether the face is turned toward the camera.
     */
    boolean corners(int face, float[] out) {
        centre();
        int[] f = faces[face];
        for (int j = 0; j < f.length; j++) {
            out[j * 2] = scr[f[j] * 2];
            out[j * 2 + 1] = scr[f[j] * 2 + 1];
        }
        return facing(f) < 0;
    }

    /** The placed solid's centre on screen. */
    void screenCentre(float f, float cx, float cy, float[] out) {
        centre();
        out[0] = cx + f * sc[0] / sc[2];
        out[1] = cy + f * sc[1] / sc[2];
    }

    private void centre() {
        sc[0] = sc[1] = sc[2] = 0;
        int n = cam.length / 3;
        for (int i = 0; i < cam.length; i += 3) { sc[0] += cam[i]; sc[1] += cam[i + 1]; sc[2] += cam[i + 2]; }
        sc[0] /= n; sc[1] /= n; sc[2] /= n;
    }

    /** Draws the placed solid; alpha scales the look's own. */
    void draw(Canvas c, Look look, float alpha) {
        if (alpha <= 0.004f) return;
        centre();
        for (int i = 0; i < faces.length; i++) normalZ[i] = facing(faces[i]);
        if (look.glass) {
            for (int i = 0; i < faces.length; i++) if (normalZ[i] >= 0) face(c, i, look, alpha, true);
        }
        for (int i = 0; i < faces.length; i++) if (normalZ[i] < 0) face(c, i, look, alpha, false);
    }

    /**
     * Whether a face turns away from the camera: positive when it does. The solids are convex and centred
     * on their origin, so a face's outward direction is from the solid's centre to the face's.
     */
    private float facing(int[] f) {
        centre(f, fc);
        return (fc[0] - sc[0]) * fc[0] + (fc[1] - sc[1]) * fc[1] + (fc[2] - sc[2]) * fc[2];
    }

    private final float[] fc = new float[3], sc = new float[3];

    private void centre(int[] f, float[] out) {
        out[0] = out[1] = out[2] = 0;
        for (int v : f) { out[0] += cam[v * 3]; out[1] += cam[v * 3 + 1]; out[2] += cam[v * 3 + 2]; }
        out[0] /= f.length; out[1] /= f.length; out[2] /= f.length;
    }

    private void face(Canvas c, int i, Look look, float alpha, boolean back) {
        int[] f = faces[i];
        float light = lightOf(f);
        float shade = back ? 0.5f : 0.55f + 0.65f * light;
        int col = scale(look.fill, shade, alpha * (back ? 0.6f : 1));
        path.rewind();
        outline(f, 1);
        if (look.frame > 0) outline(f, look.frame);
        fill.setColor(col);
        c.drawPath(path, fill);
        if (look.frame > 0 && Color.alpha(look.inner) > 0) {
            path.rewind();
            outline(f, look.frame);
            fill.setColor(scale(look.inner, back ? 0.8f : 1, alpha));
            c.drawPath(path, fill);
        }
    }

    /** The face's polygon, shrunk toward its centre by k (1 is the face itself). */
    private void outline(int[] f, float k) {
        float mx = 0, my = 0;
        if (k != 1) {
            for (int v : f) { mx += scr[v * 2]; my += scr[v * 2 + 1]; }
            mx /= f.length;
            my /= f.length;
        }
        for (int j = 0; j < f.length; j++) {
            float x = scr[f[j] * 2], y = scr[f[j] * 2 + 1];
            if (k != 1) { x = mx + (x - mx) * k; y = my + (y - my) * k; }
            if (j == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
    }

    /** How squarely the face meets the light, 0 to 1. */
    private float lightOf(int[] f) {
        centre(f, fc);
        float nx = fc[0] - sc[0], ny = fc[1] - sc[1], nz = fc[2] - sc[2];
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len == 0) return 0;
        float dot = (nx * -LX + ny * -LY + nz * -LZ) / len;
        return Math.max(0, Math.min(1, dot));
    }

    private static int scale(int c, float k, float alpha) {
        return Color.argb(Math.round(Math.min(255, Color.alpha(c) * alpha)),
                Math.min(255, Math.round(Color.red(c) * k)),
                Math.min(255, Math.round(Color.green(c) * k)),
                Math.min(255, Math.round(Color.blue(c) * k)));
    }

    /** The solid's centre depth, for drawing far things first. */
    float depth() {
        float z = 0;
        for (int i = 2; i < cam.length; i += 3) z += cam[i];
        return z / (cam.length / 3f);
    }

    // ---------------------------------------------------------------- rotations

    static float[] rotX(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return new float[] {1, 0, 0, 0, c, -s, 0, s, c};
    }

    static float[] rotY(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return new float[] {c, 0, s, 0, 1, 0, -s, 0, c};
    }

    static float[] rotZ(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return new float[] {c, -s, 0, s, c, 0, 0, 0, 1};
    }

    /** Rotation by a about the unit axis (x, y, z). */
    static float[] rotAxis(float x, float y, float z, float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a), t = 1 - c;
        return new float[] {
                t * x * x + c, t * x * y - s * z, t * x * z + s * y,
                t * x * y + s * z, t * y * y + c, t * y * z - s * x,
                t * x * z - s * y, t * y * z + s * x, t * z * z + c};
    }

    static float[] mul(float[] a, float[] b) {
        float[] r = new float[9];
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
        return r;
    }

    /** out = m applied to (x, y, z). */
    static void apply(float[] m, float x, float y, float z, float[] out) {
        out[0] = m[0] * x + m[1] * y + m[2] * z;
        out[1] = m[3] * x + m[4] * y + m[5] * z;
        out[2] = m[6] * x + m[7] * y + m[8] * z;
    }
}
