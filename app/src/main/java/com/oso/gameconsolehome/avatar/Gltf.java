package com.oso.gameconsolehome.avatar;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A small glTF 2.0 / GLB reader, scoped to what 360sona's avatar export contains: one binary buffer,
 * skinned triangle meshes (float POSITION/NORMAL/TEXCOORD_0, unsigned-byte JOINTS_0, float WEIGHTS_0),
 * node TRS hierarchies, LINEAR/STEP animation samplers, and PNG textures embedded in buffer views. It
 * parses on a worker thread; {@link AvatarModel} turns the result into GL resources.
 */
public final class Gltf {
    static final class Primitive {
        int material = -1;
        int count;                 // index count
        ByteBuffer position, normal, texcoord, joints, weights, indices;
        boolean indices32;         // indices are UNSIGNED_INT (else UNSIGNED_SHORT)
        int vertexCount;
    }

    static final class Mesh {
        final List<Primitive> primitives = new ArrayList<>();
    }

    static final class Node {
        String name;
        int[] children = new int[0];
        int mesh = -1, skin = -1;
        final float[] t = {0, 0, 0};
        final float[] r = {0, 0, 0, 1}; // quaternion x,y,z,w
        final float[] s = {1, 1, 1};
    }

    static final class Skin {
        int[] joints;
        float[][] inverseBind;     // one float[16] per joint
    }

    /** One animated node's track for a property, sampled by time. */
    static final class Sampler {
        float[] input;             // times
        float[] output;            // values, stride 3 (T/S) or 4 (R)
        int stride;
        boolean step;
    }

    static final class Channel {
        int node;
        int path;                  // 0 T, 1 R, 2 S
        Sampler sampler;
    }

    public static final class Animation {
        public String name;
        public float duration;
        final List<Channel> channels = new ArrayList<>();
    }

    static final class Material {
        int baseColorImage = -1;
    }

    Node[] nodes;
    Skin[] skins;
    Mesh[] meshes;
    Material[] materials;
    Bitmap[] images;
    Animation[] animations;
    int[] sceneRoots;

    static Gltf load(InputStream in) throws Exception {
        byte[] all = readAll(in);
        ByteBuffer b = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
        if (b.getInt() != 0x46546C67) throw new IllegalArgumentException("not a GLB");
        b.getInt();                // version
        b.getInt();                // total length
        JSONObject json = null;
        byte[] bin = null;
        while (b.remaining() >= 8) {
            int len = b.getInt();
            int type = b.getInt();
            byte[] chunk = new byte[len];
            b.get(chunk);
            if (type == 0x4E4F534A) json = new JSONObject(new String(chunk, "UTF-8"));
            else if (type == 0x004E4942) bin = chunk;
        }
        if (json == null || bin == null) throw new IllegalArgumentException("GLB missing chunks");
        return new Gltf(json, bin);
    }

    private final JSONObject j;
    private final ByteBuffer bin;
    private final JSONArray accessors, bufferViews;

    private Gltf(JSONObject json, byte[] binBytes) throws Exception {
        j = json;
        bin = ByteBuffer.wrap(binBytes).order(ByteOrder.LITTLE_ENDIAN);
        accessors = j.getJSONArray("accessors");
        bufferViews = j.getJSONArray("bufferViews");
        parseNodes();
        parseSkins();
        parseMeshes();
        parseMaterials();
        parseImages();
        parseAnimations();
        JSONObject scene = j.getJSONArray("scenes").getJSONObject(j.optInt("scene", 0));
        sceneRoots = ints(scene.getJSONArray("nodes"));
    }

    // ---------------------------------------------------------------- accessors

    /** A buffer view's bytes as a little-endian ByteBuffer positioned at 0. */
    private ByteBuffer view(int accessor, int compBytes, int comps) throws Exception {
        JSONObject a = accessors.optJSONObject(accessor);
        int bv = a.getInt("bufferView");
        JSONObject v = bufferViews.getJSONObject(bv);
        int start = v.optInt("byteOffset", 0) + a.optInt("byteOffset", 0);
        int count = a.getInt("count");
        int stride = v.optInt("byteStride", 0);
        int elem = compBytes * comps;
        if (stride == 0) stride = elem;
        ByteBuffer out = ByteBuffer.allocateDirect(count * elem).order(ByteOrder.LITTLE_ENDIAN);
        byte[] tmp = new byte[elem];
        for (int i = 0; i < count; i++) {
            int p = start + i * stride;
            ((ByteBuffer) bin.duplicate().position(p)).get(tmp);
            out.put(tmp);
        }
        out.position(0);
        return out;
    }

    private float[] floats(int accessor, int comps) throws Exception {
        ByteBuffer b = view(accessor, 4, comps);
        float[] out = new float[b.capacity() / 4];
        b.asFloatBuffer().get(out);
        return out;
    }

    private int accessorCount(int accessor) throws Exception { return accessors.getJSONObject(accessor).getInt("count"); }

    private JSONObject accessor(int i) throws Exception { return accessors.getJSONObject(i); }

    // ---------------------------------------------------------------- sections

    private void parseNodes() throws Exception {
        JSONArray a = j.optJSONArray("nodes");
        nodes = new Node[a == null ? 0 : a.length()];
        for (int i = 0; i < nodes.length; i++) {
            JSONObject o = a.getJSONObject(i);
            Node n = new Node();
            n.name = o.optString("name", "");
            n.mesh = o.optInt("mesh", -1);
            n.skin = o.optInt("skin", -1);
            if (o.has("children")) n.children = ints(o.getJSONArray("children"));
            if (o.has("matrix")) {
                float[] m = floatsOf(o.getJSONArray("matrix"));
                Mat.decompose(m, n.t, n.r, n.s);
            } else {
                if (o.has("translation")) copy(o.getJSONArray("translation"), n.t);
                if (o.has("rotation")) copy(o.getJSONArray("rotation"), n.r);
                if (o.has("scale")) copy(o.getJSONArray("scale"), n.s);
            }
            nodes[i] = n;
        }
    }

    private void parseSkins() throws Exception {
        JSONArray a = j.optJSONArray("skins");
        skins = new Skin[a == null ? 0 : a.length()];
        for (int i = 0; i < skins.length; i++) {
            JSONObject o = a.getJSONObject(i);
            Skin s = new Skin();
            s.joints = ints(o.getJSONArray("joints"));
            float[] ibm = floats(o.getInt("inverseBindMatrices"), 16);
            s.inverseBind = new float[s.joints.length][16];
            for (int k = 0; k < s.joints.length; k++) System.arraycopy(ibm, k * 16, s.inverseBind[k], 0, 16);
            skins[i] = s;
        }
    }

    private void parseMeshes() throws Exception {
        JSONArray a = j.getJSONArray("meshes");
        meshes = new Mesh[a.length()];
        for (int i = 0; i < meshes.length; i++) {
            Mesh m = new Mesh();
            JSONArray prims = a.getJSONObject(i).getJSONArray("primitives");
            for (int p = 0; p < prims.length(); p++) {
                JSONObject pr = prims.getJSONObject(p);
                JSONObject at = pr.getJSONObject("attributes");
                Primitive prim = new Primitive();
                prim.material = pr.optInt("material", -1);
                prim.vertexCount = accessorCount(at.getInt("POSITION"));
                prim.position = view(at.getInt("POSITION"), 4, 3);
                if (at.has("NORMAL")) prim.normal = view(at.getInt("NORMAL"), 4, 3);
                if (at.has("TEXCOORD_0")) prim.texcoord = view(at.getInt("TEXCOORD_0"), 4, 2);
                prim.joints = view(at.getInt("JOINTS_0"), 1, 4);     // unsigned byte x4
                prim.weights = view(at.getInt("WEIGHTS_0"), 4, 4);
                int ia = pr.getInt("indices");
                prim.count = accessorCount(ia);
                int ct = accessor(ia).getInt("componentType");
                prim.indices32 = ct == 5125;
                prim.indices = view(ia, prim.indices32 ? 4 : 2, 1);
                m.primitives.add(prim);
            }
            meshes[i] = m;
        }
    }

    private void parseMaterials() throws Exception {
        JSONArray a = j.optJSONArray("materials");
        materials = new Material[a == null ? 0 : a.length()];
        for (int i = 0; i < materials.length; i++) {
            Material m = new Material();
            JSONObject pbr = a.getJSONObject(i).optJSONObject("pbrMetallicRoughness");
            if (pbr != null && pbr.has("baseColorTexture")) {
                int tex = pbr.getJSONObject("baseColorTexture").getInt("index");
                m.baseColorImage = j.getJSONArray("textures").getJSONObject(tex).getInt("source");
            }
            materials[i] = m;
        }
    }

    private void parseImages() throws Exception {
        JSONArray a = j.optJSONArray("images");
        images = new Bitmap[a == null ? 0 : a.length()];
        for (int i = 0; i < images.length; i++) {
            JSONObject o = a.getJSONObject(i);
            JSONObject v = bufferViews.getJSONObject(o.getInt("bufferView"));
            int off = v.optInt("byteOffset", 0), len = v.getInt("byteLength");
            byte[] png = new byte[len];
            ((ByteBuffer) bin.duplicate().position(off)).get(png);
            images[i] = BitmapFactory.decodeByteArray(png, 0, len);
        }
    }

    private void parseAnimations() throws Exception {
        JSONArray a = j.optJSONArray("animations");
        animations = new Animation[a == null ? 0 : a.length()];
        for (int i = 0; i < animations.length; i++) {
            JSONObject o = a.getJSONObject(i);
            Animation an = new Animation();
            an.name = o.optString("name", "anim" + i);
            JSONArray samp = o.getJSONArray("samplers");
            Sampler[] samplers = new Sampler[samp.length()];
            for (int s = 0; s < samplers.length; s++) {
                JSONObject so = samp.getJSONObject(s);
                Sampler sm = new Sampler();
                sm.input = floats(so.getInt("input"), 1);
                int outAcc = so.getInt("output");
                int comps = "VEC4".equals(accessor(outAcc).getString("type")) ? 4 : 3;
                sm.stride = comps;
                sm.output = floats(outAcc, comps);
                sm.step = "STEP".equals(so.optString("interpolation", "LINEAR"));
                samplers[s] = sm;
                an.duration = Math.max(an.duration, sm.input.length == 0 ? 0 : sm.input[sm.input.length - 1]);
            }
            JSONArray chans = o.getJSONArray("channels");
            for (int c = 0; c < chans.length(); c++) {
                JSONObject co = chans.getJSONObject(c);
                JSONObject tgt = co.getJSONObject("target");
                Channel ch = new Channel();
                ch.node = tgt.getInt("node");
                String path = tgt.getString("path");
                ch.path = path.equals("translation") ? 0 : path.equals("rotation") ? 1 : path.equals("scale") ? 2 : -1;
                if (ch.path < 0) continue;
                ch.sampler = samplers[co.getInt("sampler")];
                an.channels.add(ch);
            }
            animations[i] = an;
        }
    }

    Animation animationNamed(String nameContains) {
        String wanted = nameContains.toLowerCase(Locale.ROOT);
        for (Animation a : animations) if (a.name.toLowerCase(Locale.ROOT).contains(wanted)) return a;
        return null;
    }

    // ---------------------------------------------------------------- json helpers

    private static int[] ints(JSONArray a) {
        int[] out = new int[a.length()];
        for (int i = 0; i < out.length; i++) out[i] = a.optInt(i);
        return out;
    }

    private static float[] floatsOf(JSONArray a) {
        float[] out = new float[a.length()];
        for (int i = 0; i < out.length; i++) out[i] = (float) a.optDouble(i);
        return out;
    }

    private static void copy(JSONArray a, float[] dst) {
        for (int i = 0; i < dst.length && i < a.length(); i++) dst[i] = (float) a.optDouble(i);
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream(1 << 20);
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        return o.toByteArray();
    }
}
