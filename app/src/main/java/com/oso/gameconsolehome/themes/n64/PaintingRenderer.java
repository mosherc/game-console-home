package com.oso.gameconsolehome.themes.n64;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.opengl.GLES30;
import android.opengl.GLUtils;
import android.opengl.Matrix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Renders ornate gold-framed Super Mario 64 app paintings mounted on Peach's Castle walls.
 * Each painting's canvas is a 16x16 subdivided mesh driven by a watery ripple vertex + fragment
 * shader: gentle proximity shimmer as Mario approaches, and dramatic SM64 liquid ripples radiating
 * from the impact point when Mario jumps through the painting to launch the app.
 */
final class PaintingRenderer {
    private static final int GRID = 16;

    private static final String PAINTING_VERT =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec2 aUV;\n" +
            "uniform mat4 uView;\n" +
            "uniform mat4 uProj;\n" +
            "uniform mat4 uModel;\n" +
            "uniform float uRippleTime;\n" +
            "uniform float uRippleAmp;\n" +
            "uniform vec2 uRippleCenter;\n" +
            "out vec2 vUV;\n" +
            "out float vWave;\n" +
            "void main(){\n" +
            "  vec3 p = aPos;\n" +
            "  float d = length(aUV - uRippleCenter);\n" +
            "  float w = 0.0;\n" +
            "  if (uRippleAmp > 0.001) {\n" +
            "    float env = exp(-d * 2.2);\n" +
            "    w = sin(d * 22.0 - uRippleTime * 11.5) * uRippleAmp * env;\n" +
            "    p.z += w * 0.38;\n" +
            "  }\n" +
            "  vWave = w;\n" +
            "  vUV = aUV + vec2(w * 0.035, w * 0.025);\n" +
            "  gl_Position = uProj * uView * uModel * vec4(p, 1.0);\n" +
            "}\n";

    private static final String PAINTING_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in vec2 vUV;\n" +
            "in float vWave;\n" +
            "uniform sampler2D uTex;\n" +
            "uniform float uHighlight;\n" +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  vec2 uv = clamp(vUV, 0.004, 0.996);\n" +
            "  vec3 col = texture(uTex, uv).rgb;\n" +
            // Specular watery crest sheen when rippling, plus gentle warm focus glow
            "  float sheen = max(0.0, vWave) * 0.55;\n" +
            "  col += vec3(0.45, 0.72, 1.0) * sheen;\n" +
            "  col *= (1.0 + uHighlight * 0.16);\n" +
            "  frag = vec4(col, 1.0);\n" +
            "}\n";

    private static final String FRAME_VERT =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec3 aNorm;\n" +
            "layout(location=2) in vec3 aCol;\n" +
            "uniform mat4 uView;\n" +
            "uniform mat4 uProj;\n" +
            "uniform mat4 uModel;\n" +
            "out vec3 vNorm;\n" +
            "out vec3 vCol;\n" +
            "void main(){\n" +
            "  vNorm = mat3(uModel) * aNorm;\n" +
            "  vCol = aCol;\n" +
            "  gl_Position = uProj * uView * uModel * vec4(aPos, 1.0);\n" +
            "}\n";

    private static final String FRAME_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in vec3 vNorm;\n" +
            "in vec3 vCol;\n" +
            "uniform float uHighlight;\n" +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  vec3 n = normalize(vNorm);\n" +
            "  vec3 l = normalize(vec3(0.35, 0.85, 0.45));\n" +
            "  float diff = 0.52 + 0.48 * max(dot(n, l), 0.0);\n" +
            "  vec3 col = vCol * diff + vec3(0.28, 0.22, 0.06) * uHighlight;\n" +
            "  frag = vec4(col, 1.0);\n" +
            "}\n";

    private int canvasProg, cView, cProj, cModel, cTex, cRTime, cRAmp, cRCenter, cHi;
    private int frameProg, fView, fProj, fModel, fHi;
    private int canvasVao, canvasIdxCount;
    private int frameVao, frameVertCount;
    private final float[] modelMat = new float[16];

    void setup() {
        canvasProg = N64Gl.link(PAINTING_VERT, PAINTING_FRAG);
        cView = GLES30.glGetUniformLocation(canvasProg, "uView");
        cProj = GLES30.glGetUniformLocation(canvasProg, "uProj");
        cModel = GLES30.glGetUniformLocation(canvasProg, "uModel");
        cTex = GLES30.glGetUniformLocation(canvasProg, "uTex");
        cRTime = GLES30.glGetUniformLocation(canvasProg, "uRippleTime");
        cRAmp = GLES30.glGetUniformLocation(canvasProg, "uRippleAmp");
        cRCenter = GLES30.glGetUniformLocation(canvasProg, "uRippleCenter");
        cHi = GLES30.glGetUniformLocation(canvasProg, "uHighlight");

        frameProg = N64Gl.link(FRAME_VERT, FRAME_FRAG);
        fView = GLES30.glGetUniformLocation(frameProg, "uView");
        fProj = GLES30.glGetUniformLocation(frameProg, "uProj");
        fModel = GLES30.glGetUniformLocation(frameProg, "uModel");
        fHi = GLES30.glGetUniformLocation(frameProg, "uHighlight");

        buildCanvasGrid();
        buildFrameMesh();
    }

    /** Subdivided 16x16 quad in [-0.5, 0.5] x [-0.5, 0.5] at z = 0.04 facing +Z. */
    private void buildCanvasGrid() {
        int vertsPerSide = GRID + 1;
        float[] v = new float[vertsPerSide * vertsPerSide * 5];
        int vi = 0;
        for (int r = 0; r <= GRID; r++) {
            float fy = (float) r / GRID;
            float y = 0.5f - fy;
            for (int c = 0; c <= GRID; c++) {
                float fx = (float) c / GRID;
                float x = fx - 0.5f;
                v[vi++] = x;
                v[vi++] = y;
                v[vi++] = 0.04f;
                v[vi++] = fx;
                v[vi++] = fy;
            }
        }
        short[] idx = new short[GRID * GRID * 6];
        int ii = 0;
        for (int r = 0; r < GRID; r++) {
            for (int c = 0; c < GRID; c++) {
                int a = r * vertsPerSide + c;
                int b = a + 1;
                int d = a + vertsPerSide;
                int e = d + 1;
                idx[ii++] = (short) a; idx[ii++] = (short) d; idx[ii++] = (short) b;
                idx[ii++] = (short) b; idx[ii++] = (short) d; idx[ii++] = (short) e;
            }
        }
        canvasIdxCount = idx.length;

        FloatBuffer fb = ByteBuffer.allocateDirect(v.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(v).position(0);
        ShortBuffer sb = ByteBuffer.allocateDirect(idx.length * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
        sb.put(idx).position(0);

        int[] ids = new int[3];
        GLES30.glGenVertexArrays(1, ids, 0);
        GLES30.glGenBuffers(2, ids, 1);
        canvasVao = ids[0];
        GLES30.glBindVertexArray(canvasVao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[1]);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, v.length * 4, fb, GLES30.GL_STATIC_DRAW);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 20, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 20, 12);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ids[2]);
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, idx.length * 2, sb, GLES30.GL_STATIC_DRAW);
        GLES30.glBindVertexArray(0);
    }

    /** Ornate beveled golden wood frame around [-0.5, 0.5] x [-0.5, 0.5], sticking out to z = 0.14. */
    private void buildFrameMesh() {
        List<Float> v = new ArrayList<>();
        float[] goldBright = {0.92f, 0.72f, 0.22f};
        float[] goldDeep   = {0.58f, 0.38f, 0.10f};
        float[] woodBack   = {0.36f, 0.20f, 0.08f};
        float in = 0.495f, out = 0.595f, depth = 0.13f;

        // Top bar
        box(v, -out, out, in, out, 0f, depth, goldBright, goldDeep, woodBack);
        // Bottom bar
        box(v, -out, out, -out, -in, 0f, depth, goldBright, goldDeep, woodBack);
        // Left bar
        box(v, -out, -in, -in, in, 0f, depth, goldBright, goldDeep, woodBack);
        // Right bar
        box(v, in, out, -in, in, 0f, depth, goldBright, goldDeep, woodBack);
        // Inner dark trim lip
        float lip = 0.525f;
        box(v, -lip, lip, in - 0.01f, lip, 0.02f, depth + 0.025f, goldBright, goldDeep, woodBack);
        box(v, -lip, lip, -lip, -in + 0.01f, 0.02f, depth + 0.025f, goldBright, goldDeep, woodBack);

        frameVertCount = v.size() / 9;
        float[] arr = new float[v.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = v.get(i);
        FloatBuffer fb = ByteBuffer.allocateDirect(arr.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(arr).position(0);

        int[] ids = new int[2];
        GLES30.glGenVertexArrays(1, ids, 0);
        GLES30.glGenBuffers(1, ids, 1);
        frameVao = ids[0];
        GLES30.glBindVertexArray(frameVao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[1]);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, arr.length * 4, fb, GLES30.GL_STATIC_DRAW);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 36, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 36, 12);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, 36, 24);
        GLES30.glBindVertexArray(0);
    }

    private static void box(List<Float> v, float x0, float x1, float y0, float y1, float z0, float z1,
            float[] front, float[] side, float[] dark) {
        q(v, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, front);
        q(v, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, side);
        q(v, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, side);
        q(v, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, front);
        q(v, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, dark);
    }

    private static void q(List<Float> v,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3,
            float nx, float ny, float nz, float[] c) {
        pt(v, x0, y0, z0, nx, ny, nz, c); pt(v, x1, y1, z1, nx, ny, nz, c); pt(v, x2, y2, z2, nx, ny, nz, c);
        pt(v, x0, y0, z0, nx, ny, nz, c); pt(v, x2, y2, z2, nx, ny, nz, c); pt(v, x3, y3, z3, nx, ny, nz, c);
    }

    private static void pt(List<Float> v, float x, float y, float z, float nx, float ny, float nz, float[] c) {
        v.add(x); v.add(y); v.add(z); v.add(nx); v.add(ny); v.add(nz); v.add(c[0]); v.add(c[1]); v.add(c[2]);
    }

    void drawPainting(float[] view, float[] proj, CastleLayout.Slot slot, int texId,
            float rippleTime, float rippleAmp, float rippleU, float rippleV, float highlight) {
        Matrix.setIdentityM(modelMat, 0);
        Matrix.translateM(modelMat, 0, slot.x, slot.y, slot.z);
        Matrix.rotateM(modelMat, 0, slot.yawDeg, 0, 1, 0);
        Matrix.scaleM(modelMat, 0, slot.width, slot.height, 1f);

        // 1. Frame
        GLES30.glUseProgram(frameProg);
        GLES30.glUniformMatrix4fv(fView, 1, false, view, 0);
        GLES30.glUniformMatrix4fv(fProj, 1, false, proj, 0);
        GLES30.glUniformMatrix4fv(fModel, 1, false, modelMat, 0);
        GLES30.glUniform1f(fHi, highlight);
        GLES30.glBindVertexArray(frameVao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, frameVertCount);

        // 2. Subdivided rippling canvas
        GLES30.glUseProgram(canvasProg);
        GLES30.glUniformMatrix4fv(cView, 1, false, view, 0);
        GLES30.glUniformMatrix4fv(cProj, 1, false, proj, 0);
        GLES30.glUniformMatrix4fv(cModel, 1, false, modelMat, 0);
        GLES30.glUniform1f(cRTime, rippleTime);
        GLES30.glUniform1f(cRAmp, rippleAmp);
        GLES30.glUniform2f(cRCenter, rippleU, rippleV);
        GLES30.glUniform1f(cHi, highlight);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId);
        GLES30.glUniform1i(cTex, 0);
        GLES30.glBindVertexArray(canvasVao);
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, canvasIdxCount, GLES30.GL_UNSIGNED_SHORT, 0);
        GLES30.glBindVertexArray(0);
    }

    /** Uploads a generated painting bitmap to a GLES3 texture. */
    static int uploadBitmap(Bitmap bmp) {
        int[] tex = new int[1];
        GLES30.glGenTextures(1, tex, 0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0]);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0);
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
        return tex[0];
    }

    /**
     * Composes a rich 384x384 SM64-style square painting canvas for an Android TV app or input:
     * warm painterly sky/backdrop, crisp app artwork (ArtPack tile, Android TV banner, or icon),
     * subtle oil-canvas vignette, and a clean bottom ribbon with the app title.
     */
    static Bitmap composeCanvas(Context ctx, String label, String badge, Bitmap tile, Bitmap banner, Bitmap icon, int accent) {
        int S = 384;
        Bitmap out = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        // Rich painterly gradient background (tinted by app accent)
        int topCol = blendColor(accent, 0xFF1A2850, 0.35f);
        int botCol = blendColor(accent, 0xFF0B1024, 0.65f);
        p.setShader(new LinearGradient(0, 0, 0, S, topCol, botCol, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, S, S, p);
        p.setShader(null);

        if (tile != null) {
            drawCenterCrop(c, tile, new RectF(0, 0, S, S), p);
        } else if (banner != null) {
            // Draw blurred/darkened banner fill + crisp full banner centered
            p.setAlpha(95);
            drawCenterCrop(c, banner, new RectF(0, 0, S, S), p);
            p.setAlpha(255);
            float bw = S * 0.90f;
            float bh = bw * banner.getHeight() / Math.max(1f, banner.getWidth());
            float bx = (S - bw) * 0.5f;
            float by = (S - 72 - bh) * 0.5f + 8;
            Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
            sh.setColor(0x66000000);
            c.drawRoundRect(bx + 5, by + 7, bx + bw + 5, by + bh + 7, 14, 14, sh);
            c.drawBitmap(banner, null, new RectF(bx, by, bx + bw, by + bh), p);
        } else if (icon != null) {
            float is = S * 0.52f;
            float ix = (S - is) * 0.5f;
            float iy = (S - 74 - is) * 0.5f + 12;
            Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
            sh.setColor(0x55000000);
            c.drawRoundRect(ix + 6, iy + 8, ix + is + 6, iy + is + 8, 28, 28, sh);
            c.drawBitmap(icon, null, new RectF(ix, iy, ix + is, iy + is), p);
        } else {
            // Special portal / input emblem
            Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
            big.setColor(0xFFFFD84A);
            big.setTextSize(86f);
            big.setTypeface(N64Fonts.hud(ctx));
            big.setTextAlign(Paint.Align.CENTER);
            String glyph = badge != null && !badge.isEmpty() ? badge : "★";
            c.drawText(glyph, S * 0.5f, S * 0.48f, big);
        }

        // Bottom dark scrim + crisp readable title so every painting is legible from across the hall
        p.setShader(new LinearGradient(0, S - 118, 0, S, 0x00000000, 0xE6080C18, Shader.TileMode.CLAMP));
        c.drawRect(0, S - 118, S, S, p);
        p.setShader(null);

        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setTypeface(N64Fonts.dialog(ctx));
        txt.setTextAlign(Paint.Align.CENTER);
        String clean = label != null ? label.toUpperCase() : "";
        float ts = clean.length() > 14 ? 32f : 40f;
        txt.setTextSize(ts);
        // Drop shadow
        txt.setColor(0xE0000000);
        c.drawText(ellipsize(clean, 18), S * 0.5f + 2.5f, S - 24f + 2.5f, txt);
        txt.setColor(0xFFFFF4D2);
        c.drawText(ellipsize(clean, 18), S * 0.5f, S - 24f, txt);

        // Subtle inner gilded border line
        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(6f);
        border.setColor(0x66FFD26A);
        c.drawRect(3, 3, S - 3, S - 3, border);

        return out;
    }

    private static void drawCenterCrop(Canvas c, Bitmap src, RectF dst, Paint p) {
        float sw = src.getWidth(), sh = src.getHeight();
        float dw = dst.width(), dh = dst.height();
        float scale = Math.max(dw / sw, dh / sh);
        float cw = dw / scale, ch = dh / scale;
        int l = Math.round((sw - cw) * 0.5f);
        int t = Math.round((sh - ch) * 0.5f);
        c.drawBitmap(src, new Rect(l, t, l + Math.round(cw), t + Math.round(ch)), dst, p);
    }

    private static int blendColor(int a, int b, float t) {
        int ar = Color.red(a), ag = Color.green(a), ab = Color.blue(a);
        int br = Color.red(b), bg = Color.green(b), bb = Color.blue(b);
        return Color.rgb(
                Math.round(ar + (br - ar) * t),
                Math.round(ag + (bg - ag) * t),
                Math.round(ab + (bb - ab) * t));
    }

    private static String ellipsize(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
