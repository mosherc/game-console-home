package com.oso.gameconsolehome.themes.n64;

import android.opengl.GLES30;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Exact 3D geometry of the iconic spinning Nintendo 64 "N" logo: four vertical corner pillars linked
 * by four slanted diagonal crossbars so it reads as a capital N from all four cardinal directions,
 * colored with the official Green (+Z/-Z outer), Blue (+X/-X outer), Red (inner vertical walls),
 * and Yellow (top/bottom caps and diagonal tops) palette.
 */
final class N64LogoMesh {
    private static final float[] GREEN  = {0.00f, 0.62f, 0.22f};
    private static final float[] BLUE   = {0.02f, 0.16f, 0.76f};
    private static final float[] RED    = {0.93f, 0.09f, 0.08f};
    private static final float[] YELLOW = {1.00f, 0.78f, 0.00f};

    private int vao, vbo, vertexCount;

    void upload() {
        List<Float> verts = new ArrayList<>();
        // Official slender 64-face N64 "N" cube proportions: outer [-1, 1], pillar thickness 0.36
        float R = 1.0f;
        float H = 1.00f;
        float W = 0.36f;
        float I = R - W; // inner coordinate 0.64

        // 1. Four vertical corner pillars:
        // Front-Left (-X, +Z): x in [-R, -I], z in [I, R]
        addPillar(verts, -R, -I, -H, H, I, R,
                GREEN, RED,   // +Z outer, -Z inner
                RED,   BLUE,  // +X inner, -X outer
                YELLOW, YELLOW);
        // Front-Right (+X, +Z): x in [I, R], z in [I, R]
        addPillar(verts, I, R, -H, H, I, R,
                GREEN, RED,   // +Z outer, -Z inner
                BLUE,  RED,   // +X outer, -X inner
                YELLOW, YELLOW);
        // Back-Right (+X, -Z): x in [I, R], z in [-R, -I]
        addPillar(verts, I, R, -H, H, -R, -I,
                RED,   GREEN, // +Z inner, -Z outer
                BLUE,  RED,   // +X outer, -X inner
                YELLOW, YELLOW);
        // Back-Left (-X, -Z): x in [-R, -I], z in [-R, -I]
        addPillar(verts, -R, -I, -H, H, -R, -I,
                RED,   GREEN, // +Z inner, -Z outer
                RED,   BLUE,  // +X inner, -X outer
                YELLOW, YELLOW);

        // 2. Four diagonal crossbars connecting top of left pillar to bottom of right pillar on each face
        float barRise = 0.46f; // crisp official diagonal thickness matching the 64-face N64 cube
        // Front (+Z face, z in [I, R]): top-left (-I, +H) down to bottom-right (+I, -H)
        addBarZ(verts, -I, I, I, R, H, H - barRise, -H + barRise, -H, GREEN, RED);
        // Back (-Z face, z in [-R, -I]): viewing from -Z, left is +X, right is -X
        addBarZ(verts, I, -I, -R, -I, H, H - barRise, -H + barRise, -H, RED, GREEN);
        // Right (+X face, x in [I, R]): viewing from +X, left is +Z, right is -Z
        addBarX(verts, I, R, I, -I, H, H - barRise, -H + barRise, -H, BLUE, RED);
        // Left (-X face, x in [-R, -I]): viewing from -X, left is -Z, right is +Z
        addBarX(verts, -R, -I, -I, I, H, H - barRise, -H + barRise, -H, RED, BLUE);

        vertexCount = verts.size() / 9; // pos(3) + normal(3) + color(3)
        float[] arr = new float[verts.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = verts.get(i);
        FloatBuffer fb = ByteBuffer.allocateDirect(arr.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(arr).position(0);

        int[] ids = new int[2];
        GLES30.glGenVertexArrays(1, ids, 0);
        GLES30.glGenBuffers(1, ids, 1);
        vao = ids[0];
        vbo = ids[1];
        GLES30.glBindVertexArray(vao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, arr.length * 4, fb, GLES30.GL_STATIC_DRAW);
        int stride = 9 * 4;
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 24);
        GLES30.glBindVertexArray(0);
    }

    void draw() {
        GLES30.glBindVertexArray(vao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount);
        GLES30.glBindVertexArray(0);
    }

    private static void addPillar(List<Float> v, float x0, float x1, float y0, float y1, float z0, float z1,
            float[] cPosZ, float[] cNegZ, float[] cPosX, float[] cNegX, float[] cTop, float[] cBot) {
        // +Z
        quad(v, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, cPosZ);
        // -Z
        quad(v, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, cNegZ);
        // +X
        quad(v, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, cPosX);
        // -X
        quad(v, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, cNegX);
        // +Y
        quad(v, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, cTop);
        // -Y
        quad(v, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, cBot);
    }

    /** Diagonal bar lying in a Z-slab [z0, z1], sloping from xA (high yAT/yAB) to xB (low yBT/yBB). */
    private static void addBarZ(List<Float> v, float xA, float xB, float z0, float z1,
            float yAT, float yAB, float yBT, float yBB, float[] cPosZ, float[] cNegZ) {
        // Front (+Z) and Back (-Z) faces
        float sign = xB > xA ? 1f : -1f;
        if (sign > 0) {
            quad(v, xA, yAB, z1, xB, yBB, z1, xB, yBT, z1, xA, yAT, z1, 0, 0, 1, cPosZ);
            quad(v, xB, yBB, z0, xA, yAB, z0, xA, yAT, z0, xB, yBT, z0, 0, 0, -1, cNegZ);
            // Slanted top (Yellow) & bottom (Yellow)
            float dx = xB - xA, dy = yBT - yAT;
            float len = (float) Math.hypot(dx, dy);
            float nx = -dy / len, ny = dx / len;
            quad(v, xA, yAT, z1, xB, yBT, z1, xB, yBT, z0, xA, yAT, z0, nx, ny, 0, YELLOW);
            quad(v, xB, yBB, z1, xA, yAB, z1, xA, yAB, z0, xB, yBB, z0, -nx, -ny, 0, YELLOW);
        } else {
            quad(v, xB, yBB, z1, xA, yAB, z1, xA, yAT, z1, xB, yBT, z1, 0, 0, 1, cPosZ);
            quad(v, xA, yAB, z0, xB, yBB, z0, xB, yBT, z0, xA, yAT, z0, 0, 0, -1, cNegZ);
            float dx = xA - xB, dy = yAT - yBT;
            float len = (float) Math.hypot(dx, dy);
            float nx = -dy / len, ny = dx / len;
            quad(v, xB, yBT, z1, xA, yAT, z1, xA, yAT, z0, xB, yBT, z0, nx, ny, 0, YELLOW);
            quad(v, xA, yAB, z1, xB, yBB, z1, xB, yBB, z0, xA, yAB, z0, -nx, -ny, 0, YELLOW);
        }
    }

    /** Diagonal bar lying in an X-slab [x0, x1], sloping from zA (high) to zB (low). */
    private static void addBarX(List<Float> v, float x0, float x1, float zA, float zB,
            float yAT, float yAB, float yBT, float yBB, float[] cPosX, float[] cNegX) {
        if (zB < zA) {
            quad(v, x1, yAB, zA, x1, yBB, zB, x1, yBT, zB, x1, yAT, zA, 1, 0, 0, cPosX);
            quad(v, x0, yBB, zB, x0, yAB, zA, x0, yAT, zA, x0, yBT, zB, -1, 0, 0, cNegX);
            float dz = zA - zB, dy = yAT - yBT;
            float len = (float) Math.hypot(dz, dy);
            float nz = -dy / len, ny = dz / len;
            quad(v, x1, yAT, zA, x1, yBT, zB, x0, yBT, zB, x0, yAT, zA, 0, ny, nz, YELLOW);
            quad(v, x1, yBB, zB, x1, yAB, zA, x0, yAB, zA, x0, yBB, zB, 0, -ny, -nz, YELLOW);
        } else {
            quad(v, x1, yBB, zB, x1, yAB, zA, x1, yAT, zA, x1, yBT, zB, 1, 0, 0, cPosX);
            quad(v, x0, yAB, zA, x0, yBB, zB, x0, yBT, zB, x0, yAT, zA, -1, 0, 0, cNegX);
            float dz = zB - zA, dy = yBT - yAT;
            float len = (float) Math.hypot(dz, dy);
            float nz = -dy / len, ny = dz / len;
            quad(v, x1, yBT, zB, x1, yAT, zA, x0, yAT, zA, x0, yBT, zB, 0, ny, nz, YELLOW);
            quad(v, x1, yAB, zA, x1, yBB, zB, x0, yBB, zB, x0, yAB, zA, 0, -ny, -nz, YELLOW);
        }
    }

    private static void quad(List<Float> v,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3,
            float nx, float ny, float nz, float[] c) {
        vert(v, x0, y0, z0, nx, ny, nz, c);
        vert(v, x1, y1, z1, nx, ny, nz, c);
        vert(v, x2, y2, z2, nx, ny, nz, c);
        vert(v, x0, y0, z0, nx, ny, nz, c);
        vert(v, x2, y2, z2, nx, ny, nz, c);
        vert(v, x3, y3, z3, nx, ny, nz, c);
    }

    private static void vert(List<Float> v, float x, float y, float z, float nx, float ny, float nz, float[] c) {
        v.add(x); v.add(y); v.add(z);
        v.add(nx); v.add(ny); v.add(nz);
        v.add(c[0]); v.add(c[1]); v.add(c[2]);
    }
}
