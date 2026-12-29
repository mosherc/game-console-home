package com.oso.gameconsolehome.themes.n64;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import com.oso.gameconsolehome.avatar.Mat;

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
 * glTF 2.0 / GLB loader for Super Mario 64 assets exported from Nostalgia64: supports skinned and
 * static meshes, normalized unsigned-short COLOR_0 vertex colors, NORMAL, TEXCOORD_0, baseColorFactor,
 * alphaMode (OPAQUE/MASK/BLEND), doubleSided, and per-texture sampler wrap modes.
 */
final class N64Gltf {
    static final int ALPHA_OPAQUE = 0, ALPHA_MASK = 1, ALPHA_BLEND = 2;

    static final class Primitive {
        int material = -1;
        int count;
        int vertexCount;
        boolean indices32;
        ByteBuffer position, normal, texcoord, color, joints, weights, indices;
    }

    static final class Mesh {
        final List<Primitive> primitives = new ArrayList<>();
    }

    static final class Node {
        String name;
        int[] children = new int[0];
        int mesh = -1, skin = -1;
        final float[] t = {0, 0, 0};
        final float[] r = {0, 0, 0, 1};
        final float[] s = {1, 1, 1};
    }

    static final class Skin {
        int[] joints;
        float[][] inverseBind;
    }

    static final class Sampler {
        float[] input;
        float[] output;
        int stride;
        boolean step;
    }

    static final class Channel {
        int node;
        int path; // 0 T, 1 R, 2 S
        Sampler sampler;
    }

    static final class Animation {
        String name;
        float duration;
        final List<Channel> channels = new ArrayList<>();
    }

    static final class TextureInfo {
        int image = -1;
        int wrapS = 10497; // GL_REPEAT
        int wrapT = 10497;
    }

    static final class Material {
        int texture = -1;
        final float[] baseColor = {1f, 1f, 1f, 1f};
        int alphaMode = ALPHA_OPAQUE;
        boolean doubleSided;
    }

    Node[] nodes;
    Skin[] skins;
    Mesh[] meshes;
    Material[] materials;
    TextureInfo[] textures;
    Bitmap[] images;
    Animation[] animations;
    int[] sceneRoots;

    static N64Gltf load(InputStream in) throws Exception {
        byte[] all = readAll(in);
        ByteBuffer b = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
        if (b.getInt() != 0x46546C67) throw new IllegalArgumentException("not a GLB");
        b.getInt();
        b.getInt();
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
        return new N64Gltf(json, bin);
    }

    private final JSONObject j;
    private final ByteBuffer bin;
    private final JSONArray accessors, bufferViews;

    private N64Gltf(JSONObject json, byte[] binBytes) throws Exception {
        j = json;
        bin = ByteBuffer.wrap(binBytes).order(ByteOrder.LITTLE_ENDIAN);
        accessors = j.getJSONArray("accessors");
        bufferViews = j.getJSONArray("bufferViews");
        parseNodes();
        parseSkins();
        parseTextures();
        parseMaterials();
        parseImages();
        parseMeshes();
        parseAnimations();
        JSONObject scene = j.getJSONArray("scenes").getJSONObject(j.optInt("scene", 0));
        sceneRoots = ints(scene.getJSONArray("nodes"));
    }

    private ByteBuffer viewRaw(int accessor, int compBytes, int comps) throws Exception {
        JSONObject a = accessors.getJSONObject(accessor);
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

    /** Reads COLOR_0 (float, ushort, or ubyte, VEC3 or VEC4) as RGBA float[4] per vertex. */
    private ByteBuffer readColorRGBA(int accessor) throws Exception {
        JSONObject a = accessors.getJSONObject(accessor);
        int ct = a.getInt("componentType");
        int comps = "VEC3".equals(a.getString("type")) ? 3 : 4;
        int count = a.getInt("count");
        int compBytes = ct == 5126 ? 4 : ct == 5123 ? 2 : 1;
        ByteBuffer raw = viewRaw(accessor, compBytes, comps);
        ByteBuffer out = ByteBuffer.allocateDirect(count * 16).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < count; i++) {
            float[] c = {1f, 1f, 1f, 1f};
            for (int k = 0; k < comps; k++) {
                if (ct == 5126) c[k] = raw.getFloat();
                else if (ct == 5123) c[k] = (raw.getShort() & 0xFFFF) / 65535f;
                else c[k] = (raw.get() & 0xFF) / 255f;
            }
            out.putFloat(c[0]).putFloat(c[1]).putFloat(c[2]).putFloat(c[3]);
        }
        out.position(0);
        return out;
    }

    /** Reads JOINTS_0 (ubyte or ushort) as ubyte[4] per vertex. */
    private ByteBuffer readJointsUByte(int accessor) throws Exception {
        JSONObject a = accessors.getJSONObject(accessor);
        int ct = a.getInt("componentType");
        if (ct == 5121) return viewRaw(accessor, 1, 4);
        int count = a.getInt("count");
        ByteBuffer raw = viewRaw(accessor, 2, 4);
        ByteBuffer out = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < count * 4; i++) out.put((byte) (raw.getShort() & 0xFF));
        out.position(0);
        return out;
    }

    private float[] floats(int accessor, int comps) throws Exception {
        ByteBuffer b = viewRaw(accessor, 4, comps);
        float[] out = new float[b.capacity() / 4];
        b.asFloatBuffer().get(out);
        return out;
    }

    private int accessorCount(int accessor) throws Exception {
        return accessors.getJSONObject(accessor).getInt("count");
    }

    private JSONObject accessor(int i) throws Exception { return accessors.getJSONObject(i); }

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
                Mat.decompose(floatsOf(o.getJSONArray("matrix")), n.t, n.r, n.s);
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

    private void parseTextures() throws Exception {
        JSONArray texArr = j.optJSONArray("textures");
        JSONArray sampArr = j.optJSONArray("samplers");
        textures = new TextureInfo[texArr == null ? 0 : texArr.length()];
        for (int i = 0; i < textures.length; i++) {
            JSONObject o = texArr.getJSONObject(i);
            TextureInfo t = new TextureInfo();
            t.image = o.optInt("source", -1);
            if (t.image < 0) {
                JSONObject ext = o.optJSONObject("extensions");
                if (ext != null) {
                    JSONObject webp = ext.optJSONObject("EXT_texture_webp");
                    if (webp != null) t.image = webp.optInt("source", -1);
                }
            }
            int si = o.optInt("sampler", -1);
            if (si >= 0 && sampArr != null && si < sampArr.length()) {
                JSONObject s = sampArr.getJSONObject(si);
                t.wrapS = s.optInt("wrapS", 10497);
                t.wrapT = s.optInt("wrapT", 10497);
            }
            textures[i] = t;
        }
    }

    private void parseMaterials() throws Exception {
        JSONArray a = j.optJSONArray("materials");
        materials = new Material[a == null ? 0 : a.length()];
        for (int i = 0; i < materials.length; i++) {
            JSONObject o = a.getJSONObject(i);
            Material m = new Material();
            m.doubleSided = o.optBoolean("doubleSided", false);
            String am = o.optString("alphaMode", "OPAQUE");
            m.alphaMode = "MASK".equals(am) ? ALPHA_MASK : "BLEND".equals(am) ? ALPHA_BLEND : ALPHA_OPAQUE;
            JSONObject pbr = o.optJSONObject("pbrMetallicRoughness");
            if (pbr != null) {
                if (pbr.has("baseColorFactor")) copy(pbr.getJSONArray("baseColorFactor"), m.baseColor);
                if (pbr.has("baseColorTexture")) {
                    m.texture = pbr.getJSONObject("baseColorTexture").getInt("index");
                }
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
                prim.position = viewRaw(at.getInt("POSITION"), 4, 3);
                if (at.has("NORMAL")) prim.normal = viewRaw(at.getInt("NORMAL"), 4, 3);
                if (at.has("TEXCOORD_0")) prim.texcoord = viewRaw(at.getInt("TEXCOORD_0"), 4, 2);
                if (at.has("COLOR_0")) prim.color = readColorRGBA(at.getInt("COLOR_0"));
                if (at.has("JOINTS_0")) prim.joints = readJointsUByte(at.getInt("JOINTS_0"));
                if (at.has("WEIGHTS_0")) prim.weights = viewRaw(at.getInt("WEIGHTS_0"), 4, 4);
                int ia = pr.getInt("indices");
                prim.count = accessorCount(ia);
                prim.indices32 = accessor(ia).getInt("componentType") == 5125;
                prim.indices = viewRaw(ia, prim.indices32 ? 4 : 2, 1);
                m.primitives.add(prim);
            }
            meshes[i] = m;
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

    Animation animationNamed(String exactOrContains) {
        String wanted = exactOrContains.toLowerCase(Locale.ROOT);
        for (Animation a : animations) if (a.name.equalsIgnoreCase(wanted)) return a;
        for (Animation a : animations) if (a.name.toLowerCase(Locale.ROOT).contains(wanted)) return a;
        return null;
    }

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
        ByteArrayOutputStream o = new ByteArrayOutputStream(1 << 18);
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        return o.toByteArray();
    }
}
