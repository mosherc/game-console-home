package com.oso.gameconsolehome.themes.n64;

import android.opengl.GLES30;
import android.opengl.GLUtils;
import android.opengl.Matrix;

import com.oso.gameconsolehome.avatar.Mat;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;

/**
 * GLES3 GPU representation of a loaded {@link N64Gltf}: uploads VAOs, textures (with wrap modes),
 * vertex colors, normals, and skinning UBOs, solves animations per frame, and draws opaque/mask/blend passes.
 */
final class N64Mesh {
    static final int MAX_JOINTS = 64;

    private final N64Gltf g;
    private int[] vao, ebo, texOfPrim, countOfPrim, typeOfPrim, skinOfPrim, alphaOfPrim;
    private boolean[] doubleSidedOfPrim, hasTexOfPrim;
    private float[][] baseColorOfPrim;
    private int[] texHandles;
    private int[] skinUbo;
    private final int[] parent;
    private final float[][] curT, curR, curS, global;
    private final float[] local = new float[16], tmp = new float[16];
    private final float[][] skinData;
    private final FloatBuffer[] skinUpload;
    private boolean posedOnce;

    N64Mesh(N64Gltf g) {
        this.g = g;
        parent = new int[g.nodes.length];
        Arrays.fill(parent, -1);
        for (int n = 0; n < g.nodes.length; n++) for (int c : g.nodes[n].children) parent[c] = n;
        curT = new float[g.nodes.length][];
        curR = new float[g.nodes.length][];
        curS = new float[g.nodes.length][];
        global = new float[g.nodes.length][16];
        for (int n = 0; n < g.nodes.length; n++) {
            curT[n] = g.nodes[n].t.clone();
            curR[n] = g.nodes[n].r.clone();
            curS[n] = g.nodes[n].s.clone();
        }
        skinData = new float[g.skins.length][];
        skinUpload = new FloatBuffer[g.skins.length];
        for (int s = 0; s < g.skins.length; s++) {
            int floats = Math.min(MAX_JOINTS, g.skins[s].joints.length) * 16;
            skinData[s] = new float[floats];
            skinUpload[s] = ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        }
    }

    N64Gltf.Animation animation(String name) { return g.animationNamed(name); }

    void upload(boolean linearFilter) {
        texHandles = new int[g.textures.length];
        boolean[] texOpaque = new boolean[g.textures.length];
        if (texHandles.length > 0) GLES30.glGenTextures(texHandles.length, texHandles, 0);
        for (int i = 0; i < g.textures.length; i++) {
            N64Gltf.TextureInfo ti = g.textures[i];
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texHandles[i]);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER,
                    linearFilter ? GLES30.GL_LINEAR_MIPMAP_LINEAR : GLES30.GL_LINEAR_MIPMAP_NEAREST);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER,
                    linearFilter ? GLES30.GL_LINEAR : GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, glWrap(ti.wrapS));
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, glWrap(ti.wrapT));
            if (ti.image >= 0 && ti.image < g.images.length && g.images[ti.image] != null) {
                android.graphics.Bitmap bmp = g.images[ti.image];
                texOpaque[i] = isBitmapOpaque(bmp);
                GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0);
                GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
            }
        }
        for (int i = 0; i < g.images.length; i++) {
            if (g.images[i] != null) {
                g.images[i].recycle();
                g.images[i] = null;
            }
        }

        int nPrim = 0;
        for (N64Gltf.Node node : g.nodes) {
            if (node.mesh >= 0) nPrim += g.meshes[node.mesh].primitives.size();
        }
        vao = new int[nPrim];
        ebo = new int[nPrim];
        texOfPrim = new int[nPrim];
        hasTexOfPrim = new boolean[nPrim];
        countOfPrim = new int[nPrim];
        typeOfPrim = new int[nPrim];
        skinOfPrim = new int[nPrim];
        alphaOfPrim = new int[nPrim];
        doubleSidedOfPrim = new boolean[nPrim];
        baseColorOfPrim = new float[nPrim][4];

        GLES30.glGenVertexArrays(nPrim, vao, 0);
        GLES30.glGenBuffers(nPrim, ebo, 0);

        int pi = 0;
        for (int n = 0; n < g.nodes.length; n++) {
            N64Gltf.Node node = g.nodes[n];
            if (node.mesh < 0) continue;
            for (N64Gltf.Primitive prim : g.meshes[node.mesh].primitives) {
                GLES30.glBindVertexArray(vao[pi]);
                // loc 0: POSITION (vec3)
                attrib(0, 3, GLES30.GL_FLOAT, prim.position, false);
                // loc 1: NORMAL (vec3)
                attrib(1, 3, GLES30.GL_FLOAT, prim.normal != null ? prim.normal : defaultNormal(prim.vertexCount), false);
                // loc 2: TEXCOORD_0 (vec2)
                attrib(2, 2, GLES30.GL_FLOAT, prim.texcoord != null ? prim.texcoord : defaultUV(prim.vertexCount), false);
                // loc 3: COLOR_0 (vec4)
                attrib(3, 4, GLES30.GL_FLOAT, prim.color != null ? prim.color : defaultColor(prim.vertexCount), false);
                // loc 4: JOINTS_0 (uvec4)
                attrib(4, 4, GLES30.GL_UNSIGNED_BYTE, prim.joints != null ? prim.joints : defaultJoints(prim.vertexCount), true);
                // loc 5: WEIGHTS_0 (vec4)
                attrib(5, 4, GLES30.GL_FLOAT, prim.weights != null ? prim.weights : defaultWeights(prim.vertexCount), false);

                GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo[pi]);
                prim.indices.position(0);
                GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, prim.indices.capacity(), prim.indices, GLES30.GL_STATIC_DRAW);
                GLES30.glBindVertexArray(0);

                countOfPrim[pi] = prim.count;
                typeOfPrim[pi] = prim.indices32 ? GLES30.GL_UNSIGNED_INT : GLES30.GL_UNSIGNED_SHORT;
                skinOfPrim[pi] = node.skin;
                if (prim.material >= 0 && prim.material < g.materials.length) {
                    N64Gltf.Material mat = g.materials[prim.material];
                    hasTexOfPrim[pi] = mat.texture >= 0 && mat.texture < texHandles.length;
                    texOfPrim[pi] = hasTexOfPrim[pi] ? texHandles[mat.texture] : 0;
                    int am = mat.alphaMode;
                    // Nostalgia64 pre-bakes Mario's cap/face decals into opaque RGB WebP textures with BLEND flag;
                    // promote truly opaque textures to OPAQUE so depth testing stays exact.
                    if (am == N64Gltf.ALPHA_BLEND && hasTexOfPrim[pi]
                            && texOpaque[mat.texture] && mat.baseColor[3] >= 0.99f) {
                        am = N64Gltf.ALPHA_OPAQUE;
                    }
                    alphaOfPrim[pi] = am;
                    doubleSidedOfPrim[pi] = mat.doubleSided;
                    System.arraycopy(mat.baseColor, 0, baseColorOfPrim[pi], 0, 4);
                } else {
                    baseColorOfPrim[pi][0] = baseColorOfPrim[pi][1] = baseColorOfPrim[pi][2] = baseColorOfPrim[pi][3] = 1f;
                }
                pi++;
            }
        }

        skinUbo = new int[g.skins.length];
        if (g.skins.length > 0) {
            GLES30.glGenBuffers(g.skins.length, skinUbo, 0);
            for (int s = 0; s < g.skins.length; s++) {
                GLES30.glBindBuffer(GLES30.GL_UNIFORM_BUFFER, skinUbo[s]);
                GLES30.glBufferData(GLES30.GL_UNIFORM_BUFFER, MAX_JOINTS * 16 * 4, null, GLES30.GL_DYNAMIC_DRAW);
            }
            GLES30.glBindBuffer(GLES30.GL_UNIFORM_BUFFER, 0);
        }
        pose(null, 0f);
    }

    void pose(N64Gltf.Animation anim, float t) {
        pose(anim, t, true);
    }

    void pose(N64Gltf.Animation anim, float t, boolean loop) {
        if (anim == null && posedOnce) return;
        posedOnce = true;
        for (int n = 0; n < g.nodes.length; n++) {
            System.arraycopy(g.nodes[n].t, 0, curT[n], 0, 3);
            System.arraycopy(g.nodes[n].r, 0, curR[n], 0, 4);
            System.arraycopy(g.nodes[n].s, 0, curS[n], 0, 3);
        }
        if (anim != null) {
            float time;
            if (anim.duration <= 0f) {
                time = 0f;
            } else if (loop) {
                time = t % anim.duration;
                if (time < 0f) time += anim.duration;
            } else {
                time = Math.max(0f, Math.min(t, anim.duration));
            }
            float[] v4 = new float[4];
            for (N64Gltf.Channel ch : anim.channels) {
                sample(ch.sampler, time, v4);
                float[] dst = ch.path == 0 ? curT[ch.node] : ch.path == 1 ? curR[ch.node] : curS[ch.node];
                System.arraycopy(v4, 0, dst, 0, ch.path == 1 ? 4 : 3);
            }
        }
        for (int r : g.sceneRoots) computeGlobal(r);
        for (int s = 0; s < g.skins.length; s++) {
            N64Gltf.Skin sk = g.skins[s];
            float[] out = skinData[s];
            int count = Math.min(MAX_JOINTS, sk.joints.length);
            for (int k = 0; k < count; k++) {
                Matrix.multiplyMM(tmp, 0, global[sk.joints[k]], 0, sk.inverseBind[k], 0);
                System.arraycopy(tmp, 0, out, k * 16, 16);
            }
            FloatBuffer fb = skinUpload[s];
            fb.clear();
            fb.put(out).position(0);
            GLES30.glBindBuffer(GLES30.GL_UNIFORM_BUFFER, skinUbo[s]);
            GLES30.glBufferSubData(GLES30.GL_UNIFORM_BUFFER, 0, out.length * 4, fb);
        }
        GLES30.glBindBuffer(GLES30.GL_UNIFORM_BUFFER, 0);
    }

    private void computeGlobal(int n) {
        Mat.trs(local, curT[n], curR[n], curS[n]);
        if (parent[n] < 0) System.arraycopy(local, 0, global[n], 0, 16);
        else Matrix.multiplyMM(global[n], 0, global[parent[n]], 0, local, 0);
        for (int c : g.nodes[n].children) computeGlobal(c);
    }

    private static void sample(N64Gltf.Sampler s, float t, float[] out) {
        float[] in = s.input;
        if (in.length == 0) {
            out[0] = out[1] = out[2] = 0;
            out[3] = s.stride == 4 ? 1 : 0;
            return;
        }
        int hi = 0;
        while (hi < in.length && in[hi] < t) hi++;
        if (hi == 0) { copy(s.output, 0, out, s.stride); return; }
        if (hi >= in.length) { copy(s.output, (in.length - 1) * s.stride, out, s.stride); return; }
        int lo = hi - 1;
        float u = s.step ? 0 : (t - in[lo]) / (in[hi] - in[lo]);
        if (s.stride == 4) Mat.nlerpQuat(out, s.output, lo * 4, s.output, hi * 4, u);
        else Mat.lerp3(out, s.output, lo * 3, s.output, hi * 3, u);
    }

    private static void copy(float[] src, int off, float[] out, int n) {
        for (int i = 0; i < n; i++) out[i] = src[off + i];
    }

    void draw(int uTex, int uHasTex, int uBaseColor, int uAlphaCutoff, int uUseSkin, int whiteTex) {
        drawPass(N64Gltf.ALPHA_OPAQUE, uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
        drawPass(N64Gltf.ALPHA_MASK, uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
        drawPass(N64Gltf.ALPHA_BLEND, uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
    }

    private void drawPass(int passMode, int uTex, int uHasTex, int uBaseColor,
            int uAlphaCutoff, int uUseSkin, int whiteTex) {
        boolean isDecal = passMode != N64Gltf.ALPHA_OPAQUE;
        boolean isBlend = passMode == N64Gltf.ALPHA_BLEND;
        if (isDecal) {
            // Authentic N64 RDP ZMODE_DEC bias: keeps coplanar decals (like Peach's Castle sunburst
            // carpet on the checkered marble floor) crisp with zero z-fighting.
            GLES30.glDepthFunc(GLES30.GL_LEQUAL);
            GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL);
            GLES30.glPolygonOffset(-2.0f, -4.0f);
        }
        if (isBlend) {
            GLES30.glEnable(GLES30.GL_BLEND);
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);
            GLES30.glDepthMask(false);
        }
        for (int p = 0; p < vao.length; p++) {
            if (alphaOfPrim[p] != passMode) continue;

            if (doubleSidedOfPrim[p]) GLES30.glDisable(GLES30.GL_CULL_FACE);
            else GLES30.glEnable(GLES30.GL_CULL_FACE);

            int s = skinOfPrim[p];
            GLES30.glUniform1i(uUseSkin, s >= 0 ? 1 : 0);
            if (s >= 0) GLES30.glBindBufferBase(GLES30.GL_UNIFORM_BUFFER, 0, skinUbo[s]);

            float[] bc = baseColorOfPrim[p];
            GLES30.glUniform4f(uBaseColor, bc[0], bc[1], bc[2], bc[3]);
            GLES30.glUniform1i(uHasTex, hasTexOfPrim[p] ? 1 : 0);
            GLES30.glUniform1f(uAlphaCutoff, passMode == N64Gltf.ALPHA_MASK ? 0.45f : 0.0f);

            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, hasTexOfPrim[p] ? texOfPrim[p] : whiteTex);
            GLES30.glUniform1i(uTex, 0);

            GLES30.glBindVertexArray(vao[p]);
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, countOfPrim[p], typeOfPrim[p], 0);
        }
        GLES30.glBindVertexArray(0);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        if (isBlend) {
            GLES30.glDepthMask(true);
            GLES30.glDisable(GLES30.GL_BLEND);
        }
        if (isDecal) {
            GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL);
            GLES30.glPolygonOffset(0f, 0f);
            GLES30.glDepthFunc(GLES30.GL_LESS);
        }
    }

    private static int glWrap(int w) {
        if (w == 33071) return GLES30.GL_CLAMP_TO_EDGE;
        if (w == 33648) return GLES30.GL_MIRRORED_REPEAT;
        return GLES30.GL_REPEAT;
    }

    private static boolean isBitmapOpaque(android.graphics.Bitmap bmp) {
        if (!bmp.hasAlpha()) return true;
        int w = bmp.getWidth(), h = bmp.getHeight();
        if (w * h > 65536) return false;
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        for (int p : px) if ((p >>> 24) < 250) return false;
        return true;
    }

    private static void attrib(int loc, int comps, int type, ByteBuffer data, boolean integer) {
        int[] b = new int[1];
        GLES30.glGenBuffers(1, b, 0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, b[0]);
        data.position(0);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.capacity(), data, GLES30.GL_STATIC_DRAW);
        GLES30.glEnableVertexAttribArray(loc);
        if (integer) GLES30.glVertexAttribIPointer(loc, comps, type, 0, 0);
        else GLES30.glVertexAttribPointer(loc, comps, type, false, 0, 0);
    }

    private static ByteBuffer defaultNormal(int n) {
        ByteBuffer b = ByteBuffer.allocateDirect(n * 12).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < n; i++) b.putFloat(0).putFloat(1).putFloat(0);
        b.position(0);
        return b;
    }

    private static ByteBuffer defaultUV(int n) {
        ByteBuffer b = ByteBuffer.allocateDirect(n * 8).order(ByteOrder.LITTLE_ENDIAN);
        b.position(0);
        return b;
    }

    private static ByteBuffer defaultColor(int n) {
        ByteBuffer b = ByteBuffer.allocateDirect(n * 16).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < n; i++) b.putFloat(1).putFloat(1).putFloat(1).putFloat(1);
        b.position(0);
        return b;
    }

    private static ByteBuffer defaultJoints(int n) {
        ByteBuffer b = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.LITTLE_ENDIAN);
        b.position(0);
        return b;
    }

    private static ByteBuffer defaultWeights(int n) {
        ByteBuffer b = ByteBuffer.allocateDirect(n * 16).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < n; i++) b.putFloat(1).putFloat(0).putFloat(0).putFloat(0);
        b.position(0);
        return b;
    }
}
