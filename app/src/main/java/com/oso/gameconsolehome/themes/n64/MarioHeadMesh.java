package com.oso.gameconsolehome.themes.n64;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.opengl.GLES30;
import android.opengl.GLUtils;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

/**
 * The canonical Super Mario 64 title screen 3D Mario Head (Giles Goddard's libgoddard model, baked
 * from n64decomp/sm64) with real-time elastic spring-mass vertex stretching, eye tracking toward
 * the gloved hand cursor, and the classic repeating tiled SUPER MARIO 64 title wallpaper behind it.
 */
final class MarioHeadMesh {
    private static final String BG_VERT =
            "#version 300 es\n" +
            "layout(location=0) in vec2 aPos;\n" +
            "uniform float uAspect;\n" +
            "uniform float uTime;\n" +
            "out vec2 vUV;\n" +
            "void main(){\n" +
            "  vec2 p = aPos * 0.5 + 0.5;\n" +
            // Classic SM64 dark indigo 4x3 repeating SUPER MARIO 64 tile grid
            "  vUV = vec2(p.x * 4.0, (1.0 - p.y) * 3.0);\n" +
            "  gl_Position = vec4(aPos, 0.999, 1.0);\n" +
            "}\n";

    private static final String BG_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in vec2 vUV;\n" +
            "uniform sampler2D uTex;\n" +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  frag = texture(uTex, vUV);\n" +
            "}\n";

    private int vertCount, indexCount;
    private float[] bx, by, bz;       // rest positions
    private float[] nx, ny, nz;       // smooth rest normals
    private float[] cr, cg, cb;       // vertex colors
    private int[] partId;             // 0 face, 1 right eye, 2 left eye, 3 brows/mustache

    // Elastic deformation state per vertex
    private float[] dx, dy, dz;
    private float[] vx, vy, vz;

    // Active grab state
    private boolean grabbing;
    private float grabAnchorX, grabAnchorY, grabAnchorZ;
    private float grabStartCursorX, grabStartCursorY;
    private float[] grabWeight;

    // GPU buffers (pos3 + norm3 + col3 = 9 floats per vertex)
    private float[] interleaved;
    private FloatBuffer vboBuf;
    private int vao, vbo, ebo;

    // Repeating tiled SM64 title-screen wallpaper
    private int bgProg, bgAspect, bgTime, bgTexLoc, bgVao, bgTex;

    void setup(Context ctx, String asset) throws Exception {
        byte[] bytes;
        try (InputStream in = ctx.getAssets().open(asset)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(65536);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            bytes = out.toByteArray();
        }
        ByteBuffer b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        vertCount = b.getInt();
        int triCount = b.getInt();
        indexCount = triCount * 3;

        bx = new float[vertCount]; by = new float[vertCount]; bz = new float[vertCount];
        nx = new float[vertCount]; ny = new float[vertCount]; nz = new float[vertCount];
        cr = new float[vertCount]; cg = new float[vertCount]; cb = new float[vertCount];
        partId = new int[vertCount];
        dx = new float[vertCount]; dy = new float[vertCount]; dz = new float[vertCount];
        vx = new float[vertCount]; vy = new float[vertCount]; vz = new float[vertCount];
        grabWeight = new float[vertCount];

        for (int i = 0; i < vertCount; i++) {
            bx[i] = b.getFloat(); by[i] = b.getFloat(); bz[i] = b.getFloat();
            nx[i] = b.getFloat(); ny[i] = b.getFloat(); nz[i] = b.getFloat();
            cr[i] = b.getFloat(); cg[i] = b.getFloat(); cb[i] = b.getFloat();
            partId[i] = Math.round(b.getFloat());
        }
        short[] idx = new short[indexCount];
        b.asShortBuffer().get(idx);

        interleaved = new float[vertCount * 9];
        vboBuf = ByteBuffer.allocateDirect(interleaved.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        ShortBuffer eb = ByteBuffer.allocateDirect(idx.length * 2)
                .order(ByteOrder.nativeOrder()).asShortBuffer();
        eb.put(idx).position(0);

        int[] ids = new int[3];
        GLES30.glGenVertexArrays(1, ids, 0);
        GLES30.glGenBuffers(2, ids, 1);
        vao = ids[0]; vbo = ids[1]; ebo = ids[2];

        GLES30.glBindVertexArray(vao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
        packVertices(0f, 0f);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, interleaved.length * 4, vboBuf, GLES30.GL_DYNAMIC_DRAW);
        int stride = 9 * 4;
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 24);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo);
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, idx.length * 2, eb, GLES30.GL_STATIC_DRAW);
        GLES30.glBindVertexArray(0);

        setupBackground(ctx);
    }

    private void setupBackground(Context ctx) {
        bgProg = N64Gl.link(BG_VERT, BG_FRAG);
        bgAspect = GLES30.glGetUniformLocation(bgProg, "uAspect");
        bgTime = GLES30.glGetUniformLocation(bgProg, "uTime");
        bgTexLoc = GLES30.glGetUniformLocation(bgProg, "uTex");

        float[] q = {-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f};
        FloatBuffer fb = ByteBuffer.allocateDirect(q.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(q).position(0);
        int[] ids = new int[2];
        GLES30.glGenVertexArrays(1, ids, 0);
        GLES30.glGenBuffers(1, ids, 1);
        bgVao = ids[0];
        GLES30.glBindVertexArray(bgVao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[1]);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, q.length * 4, fb, GLES30.GL_STATIC_DRAW);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0);
        GLES30.glBindVertexArray(0);

        // Classic repeating quilted SUPER MARIO 64 tiled wallpaper
        Bitmap tile = createWallpaperTile(ctx);
        int[] t = new int[1];
        GLES30.glGenTextures(1, t, 0);
        bgTex = t[0];
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bgTex);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT);
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, tile, 0);
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
        tile.recycle();
    }

    /**
     * Generates the authentic SM64 title-screen wallpaper tile (measured from SM64_IntroScreen_PAL.png):
     * deep indigo/navy vignette square with chunky royal-blue "SUPER MARIO" and crimson "64" emboss.
     */
    private static Bitmap createWallpaperTile(Context ctx) {
        int S = 256;
        Bitmap bmp = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Deep indigo tile with darker seams matching the 4x3 quilted backdrop in SM64_IntroScreen_PAL.png
        p.setShader(new android.graphics.RadialGradient(S * 0.5f, S * 0.5f, S * 0.72f,
                0xFF201D5A, 0xFF0A0822, android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(0, 0, S, S, p);
        p.setShader(null);

        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setTypeface(N64Fonts.hud(ctx));
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTextScaleX(0.86f);

        // Embossed royal-blue "SUPER" / "MARIO" + deep crimson "64"
        txt.setTextSize(54f);
        txt.setColor(0xFF080A26);
        c.drawText("SUPER", S * 0.42f + 4f, S * 0.41f + 4f, txt);
        txt.setColor(0xFF284898);
        c.drawText("SUPER", S * 0.42f, S * 0.41f, txt);

        txt.setTextSize(62f);
        txt.setColor(0xFF080A26);
        c.drawText("MARIO", S * 0.42f + 4f, S * 0.73f + 4f, txt);
        txt.setColor(0xFF2C54AE);
        c.drawText("MARIO", S * 0.42f, S * 0.73f, txt);

        txt.setTextScaleX(0.92f);
        txt.setTextSize(52f);
        txt.setColor(0xFF1A060C);
        c.drawText("64", S * 0.84f + 3f, S * 0.56f + 3f, txt);
        txt.setColor(0xFFA01A14);
        c.drawText("64", S * 0.84f, S * 0.56f, txt);

        return bmp;
    }

    // ---------------------------------------------------------------- Interactive Stretch Physics

    /** Resets all face stretch displacements cleanly. */
    void resetDeformation() {
        grabbing = false;
        for (int i = 0; i < vertCount; i++) {
            dx[i] = dy[i] = dz[i] = 0f;
            vx[i] = vy[i] = vz[i] = 0f;
            grabWeight[i] = 0f;
        }
    }

    /** Maps cursor NDC (cx, cy) onto Mario's front-facing head plane (fov=34 deg, z=5.75 -> d~5.0). */
    private static float ndcToHeadX(float cx, float aspect) { return cx * 1.53f * aspect; }
    private static float ndcToHeadY(float cy) { return cy * 1.53f; }

    /** Returns true if cursor NDC (cx, cy) is currently hovering over Mario's front-facing head. */
    boolean isOverFace(float cx, float cy, float aspect) {
        float wx = ndcToHeadX(cx, aspect);
        float wy = ndcToHeadY(cy);
        for (int i = 0; i < vertCount; i++) {
            if (bz[i] < -0.15f) continue;
            float ex = (bx[i] + dx[i]) - wx;
            float ey = (by[i] + dy[i]) - wy;
            if (ex * ex + ey * ey <= 0.34f * 0.34f) return true;
        }
        return false;
    }

    /**
     * Begins grabbing Mario's face near screen-space cursor (cx, cy) in [-1, 1] (y up).
     * Returns true if the gloved hand touched a front-facing part of Mario's head.
     */
    boolean beginGrab(float cx, float cy, float aspect) {
        float wx = ndcToHeadX(cx, aspect);
        float wy = ndcToHeadY(cy);

        int best = -1;
        float bestDist2 = Float.MAX_VALUE;
        for (int i = 0; i < vertCount; i++) {
            if (bz[i] < -0.15f) continue; // prefer front-facing features (nose, cheeks, cap, ears, mustache)
            float ex = (bx[i] + dx[i]) - wx;
            float ey = (by[i] + dy[i]) - wy;
            float d2 = ex * ex + ey * ey;
            // Bias slightly toward forward-protruding features like Mario's nose & cheeks
            float score = d2 - bz[i] * 0.08f;
            if (score < bestDist2) {
                bestDist2 = score;
                best = i;
            }
        }
        if (best < 0) return false;
        float rdx = (bx[best] + dx[best]) - wx;
        float rdy = (by[best] + dy[best]) - wy;
        if (rdx * rdx + rdy * rdy > 0.42f * 0.42f) return false;

        grabbing = true;
        grabAnchorX = bx[best];
        grabAnchorY = by[best];
        grabAnchorZ = bz[best];
        grabStartCursorX = wx;
        grabStartCursorY = wy;

        // Precompute smooth Gaussian influence weights around the grab anchor
        float sigma2 = 2f * 0.44f * 0.44f;
        for (int i = 0; i < vertCount; i++) {
            float ex = bx[i] - grabAnchorX;
            float ey = by[i] - grabAnchorY;
            float ez = bz[i] - grabAnchorZ;
            float d2 = ex * ex + ey * ey + ez * ez;
            float w = (float) Math.exp(-d2 / sigma2);
            // Eyes deform slightly less than skin/nose/hat so they stay expressive
            if (partId[i] == 1 || partId[i] == 2) w *= 0.45f;
            grabWeight[i] = w > 0.015f ? w : 0f;
        }
        return true;
    }

    void releaseGrab() {
        grabbing = false;
    }

    boolean isGrabbing() { return grabbing; }

    /**
     * Advances the elastic spring-damper face simulation and uploads the deformed mesh to the GPU.
     */
    void stepAndUpload(float dt, float cursorX, float cursorY, float aspect) {
        float wx = ndcToHeadX(cursorX, aspect);
        float wy = ndcToHeadY(cursorY);
        float pullX = Math.max(-1.45f, Math.min(1.45f, (wx - grabStartCursorX) * 1.10f));
        float pullY = Math.max(-1.30f, Math.min(1.30f, (wy - grabStartCursorY) * 1.10f));
        float pullZ = Math.min(0.65f, (float) Math.hypot(pullX, pullY) * 0.45f);

        float kSpring = 150.0f;
        float damp = 6.4f;
        float subDt = Math.min(dt, 0.025f);

        for (int i = 0; i < vertCount; i++) {
            float w = grabbing ? grabWeight[i] : 0f;
            if (w > 0.01f) {
                float tx = pullX * w;
                float ty = pullY * w;
                float tz = pullZ * w;
                float follow = Math.min(1f, 22f * subDt);
                float ndx = dx[i] + (tx - dx[i]) * follow;
                float ndy = dy[i] + (ty - dy[i]) * follow;
                float ndz = dz[i] + (tz - dz[i]) * follow;
                vx[i] = (ndx - dx[i]) / Math.max(0.004f, subDt) * 0.35f;
                vy[i] = (ndy - dy[i]) / Math.max(0.004f, subDt) * 0.35f;
                vz[i] = (ndz - dz[i]) / Math.max(0.004f, subDt) * 0.35f;
                dx[i] = ndx; dy[i] = ndy; dz[i] = ndz;
            } else {
                // Damped harmonic oscillator snaps Mario's stretched nose/cheeks back with classic N64 wobble!
                float ax = -kSpring * dx[i] - damp * vx[i];
                float ay = -kSpring * dy[i] - damp * vy[i];
                float az = -kSpring * dz[i] - damp * vz[i];
                vx[i] += ax * subDt; vy[i] += ay * subDt; vz[i] += az * subDt;
                dx[i] += vx[i] * subDt; dy[i] += vy[i] * subDt; dz[i] += vz[i] * subDt;
                if (Math.abs(dx[i]) < 1e-4f && Math.abs(vx[i]) < 1e-3f) { dx[i] = vx[i] = 0f; }
                if (Math.abs(dy[i]) < 1e-4f && Math.abs(vy[i]) < 1e-3f) { dy[i] = vy[i] = 0f; }
                if (Math.abs(dz[i]) < 1e-4f && Math.abs(vz[i]) < 1e-3f) { dz[i] = vz[i] = 0f; }
            }
        }

        // Eye glance shift toward the gloved hand cursor
        float eyeOffX = Math.max(-0.045f, Math.min(0.045f, cursorX * 0.05f));
        float eyeOffY = Math.max(-0.040f, Math.min(0.040f, cursorY * 0.045f));
        packVertices(eyeOffX, eyeOffY);

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, interleaved.length * 4, vboBuf);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
    }

    private void packVertices(float eyeOffX, float eyeOffY) {
        int o = 0;
        for (int i = 0; i < vertCount; i++) {
            float ex = (partId[i] == 1 || partId[i] == 2) ? eyeOffX : 0f;
            float ey = (partId[i] == 1 || partId[i] == 2) ? eyeOffY : 0f;
            interleaved[o++] = bx[i] + dx[i] + ex;
            interleaved[o++] = by[i] + dy[i] + ey;
            interleaved[o++] = bz[i] + dz[i];
            interleaved[o++] = nx[i];
            interleaved[o++] = ny[i];
            interleaved[o++] = nz[i];
            interleaved[o++] = cr[i];
            interleaved[o++] = cg[i];
            interleaved[o++] = cb[i];
        }
        vboBuf.clear();
        vboBuf.put(interleaved).position(0);
    }

    void drawBackground(float aspect, float timeSec) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glUseProgram(bgProg);
        GLES30.glUniform1f(bgAspect, aspect);
        GLES30.glUniform1f(bgTime, timeSec);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bgTex);
        GLES30.glUniform1i(bgTexLoc, 0);
        GLES30.glBindVertexArray(bgVao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);
        GLES30.glBindVertexArray(0);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
    }

    void drawHead() {
        GLES30.glBindVertexArray(vao);
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0);
        GLES30.glBindVertexArray(0);
    }
}
