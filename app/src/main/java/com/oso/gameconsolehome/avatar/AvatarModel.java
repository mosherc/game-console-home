package com.oso.gameconsolehome.avatar;

import android.opengl.GLES30;
import android.opengl.GLUtils;
import android.opengl.Matrix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * The avatar's GL resources and its pose solver. Each frame {@link #pose} walks the node hierarchy at a
 * time in an animation and builds one skinning-matrix palette per skin; {@link #draw} binds each mesh's
 * skin palette and textures and draws it. Unlit: the textures already carry the console's shading.
 */
final class AvatarModel {
    static final int MAX_JOINTS = 72;

    private final Gltf g;
    // GL handles, per primitive
    private int[] vao, ebo, texOfPrim, countOfPrim, typeOfPrim;
    private int[] skinOfPrim;
    private int[] imageTex;
    private int[] skinUbo;          // one UBO per skin
    private final int[] parent;
    // scratch pose state
    private final float[][] curT, curR, curS;
    private final float[][] global; // node -> column-major 4x4
    private final float[] local = new float[16], tmp = new float[16];
    private final float[][] skinData; // skin -> float[joints*16]
    private final FloatBuffer[] skinUpload; // the same, as GL takes it

    AvatarModel(Gltf g) {
        this.g = g;
        parent = new int[g.nodes.length];
        java.util.Arrays.fill(parent, -1);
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
            int floats = g.skins[s].joints.length * 16;
            skinData[s] = new float[floats];
            skinUpload[s] = ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        }
    }

    Gltf.Animation animation(String nameContains) { return g.animationNamed(nameContains); }

    // ---------------------------------------------------------------- GL upload

    /** Builds VAOs, element buffers, textures and per-skin uniform buffers. Call on the GL thread. */
    void upload() {
        imageTex = new int[g.images.length];
        GLES30.glGenTextures(imageTex.length, imageTex, 0);
        for (int i = 0; i < g.images.length; i++) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, imageTex[i]);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
            if (g.images[i] != null) {
                GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, g.images[i], 0);
                GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
                g.images[i].recycle();
            }
        }

        int nPrim = 0;
        for (Gltf.Mesh m : g.meshes) nPrim += m.primitives.size();
        // only mesh-bearing nodes are drawn; map each drawn primitive to its node/skin
        vao = new int[nPrim];
        ebo = new int[nPrim];
        texOfPrim = new int[nPrim];
        countOfPrim = new int[nPrim];
        typeOfPrim = new int[nPrim];
        skinOfPrim = new int[nPrim];
        GLES30.glGenVertexArrays(nPrim, vao, 0);
        GLES30.glGenBuffers(nPrim, ebo, 0);
        int pi = 0;
        for (int n = 0; n < g.nodes.length; n++) {
            Gltf.Node node = g.nodes[n];
            if (node.mesh < 0) continue;
            for (Gltf.Primitive prim : g.meshes[node.mesh].primitives) {
                GLES30.glBindVertexArray(vao[pi]);
                attrib(0, 3, GLES30.GL_FLOAT, prim.position, false, false);
                attrib(1, 2, GLES30.GL_FLOAT, prim.texcoord != null ? prim.texcoord : prim.position, false, false);
                attrib(2, 4, GLES30.GL_UNSIGNED_BYTE, prim.joints, true, false);
                attrib(3, 4, GLES30.GL_FLOAT, prim.weights, false, false);
                GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo[pi]);
                prim.indices.position(0);
                GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, prim.indices.capacity(), prim.indices, GLES30.GL_STATIC_DRAW);
                GLES30.glBindVertexArray(0);
                countOfPrim[pi] = prim.count;
                typeOfPrim[pi] = prim.indices32 ? GLES30.GL_UNSIGNED_INT : GLES30.GL_UNSIGNED_SHORT;
                texOfPrim[pi] = prim.material >= 0 && g.materials[prim.material].baseColorImage >= 0
                        ? imageTex[g.materials[prim.material].baseColorImage] : 0;
                skinOfPrim[pi] = node.skin;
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
        }
        GLES30.glBindBuffer(GLES30.GL_UNIFORM_BUFFER, 0);
    }

    private void attrib(int loc, int comps, int type, ByteBuffer data, boolean integer, boolean normalized) {
        int[] b = new int[1];
        GLES30.glGenBuffers(1, b, 0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, b[0]);
        data.position(0);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.capacity(), data, GLES30.GL_STATIC_DRAW);
        GLES30.glEnableVertexAttribArray(loc);
        if (integer) GLES30.glVertexAttribIPointer(loc, comps, type, 0, 0);
        else GLES30.glVertexAttribPointer(loc, comps, type, normalized, 0, 0);
    }

    // ---------------------------------------------------------------- pose

    /** Solves the skeleton for an animation at time t (seconds, looped) and uploads each skin's palette. */
    void pose(Gltf.Animation anim, float t) {
        for (int n = 0; n < g.nodes.length; n++) {
            System.arraycopy(g.nodes[n].t, 0, curT[n], 0, 3);
            System.arraycopy(g.nodes[n].r, 0, curR[n], 0, 4);
            System.arraycopy(g.nodes[n].s, 0, curS[n], 0, 3);
        }
        if (anim != null) {
            float time = anim.duration > 0 ? t % anim.duration : 0;
            float[] v4 = new float[4];
            for (Gltf.Channel ch : anim.channels) {
                sample(ch.sampler, time, v4);
                float[] dst = ch.path == 0 ? curT[ch.node] : ch.path == 1 ? curR[ch.node] : curS[ch.node];
                System.arraycopy(v4, 0, dst, 0, ch.path == 1 ? 4 : 3);
            }
        }
        for (int r : g.sceneRoots) computeGlobal(r);
        for (int s = 0; s < g.skins.length; s++) {
            Gltf.Skin sk = g.skins[s];
            float[] out = skinData[s];
            for (int k = 0; k < sk.joints.length; k++) {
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

    private static void sample(Gltf.Sampler s, float t, float[] out) {
        float[] in = s.input;
        if (in.length == 0) {
            out[0] = out[1] = out[2] = 0;
            out[3] = s.stride == 4 ? 1 : 0;
            return;
        }
        int hi = 0;
        while (hi < in.length && in[hi] < t) hi++;
        if (hi == 0) {
            copy(s.output, 0, out, s.stride);
            return;
        }
        if (hi >= in.length) {
            copy(s.output, (in.length - 1) * s.stride, out, s.stride);
            return;
        }
        int lo = hi - 1;
        float u = s.step ? 0 : (t - in[lo]) / (in[hi] - in[lo]);
        if (s.stride == 4) Mat.nlerpQuat(out, s.output, lo * 4, s.output, hi * 4, u);
        else Mat.lerp3(out, s.output, lo * 3, s.output, hi * 3, u);
    }

    private static void copy(float[] src, int off, float[] out, int n) {
        for (int i = 0; i < n; i++) out[i] = src[off + i];
    }

    // ---------------------------------------------------------------- draw

    /**
     * Binds each primitive's skin palette and texture and draws it. uBones is UBO binding point 0. The
     * carryable prop (any skin past the first) is drawn only when includeProp is set, so the figure stands
     * alone in the idle and gets its horse only during the Warhorse clip.
     */
    void draw(int uTex, int uGamma, float figureGamma, float propGamma, boolean includeProp) {
        for (int p = 0; p < vao.length; p++) {
            int s = skinOfPrim[p];
            if (s > 0 && !includeProp) continue;
            GLES30.glUniform1f(uGamma, s > 0 ? propGamma : figureGamma);
            if (s >= 0) GLES30.glBindBufferBase(GLES30.GL_UNIFORM_BUFFER, 0, skinUbo[s]);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texOfPrim[p]);
            GLES30.glUniform1i(uTex, 0);
            GLES30.glBindVertexArray(vao[p]);
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, countOfPrim[p], typeOfPrim[p], 0);
        }
        GLES30.glBindVertexArray(0);
    }

    /** The body skin's bounding box in bind pose, to frame the camera: {minY, maxY, radius}. */
    float[] bounds() {
        float minY = 1e9f, maxY = -1e9f, maxR = 0;
        for (int n = 0; n < g.nodes.length; n++) {
            Gltf.Node node = g.nodes[n];
            if (node.mesh < 0 || node.skin != 0) continue;
            for (Gltf.Primitive prim : g.meshes[node.mesh].primitives) {
                FloatBuffer fb = prim.position.asFloatBuffer();
                for (int i = 0; i < prim.vertexCount; i++) {
                    float x = fb.get(i * 3), y = fb.get(i * 3 + 1), z = fb.get(i * 3 + 2);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                    maxR = Math.max(maxR, (float) Math.sqrt(x * x + z * z));
                }
                break;
            }
        }
        return new float[] {minY, maxY, maxR};
    }
}
