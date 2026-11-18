package com.oso.xmbhome.avatar;

import android.content.Context;
import android.opengl.GLES30;
import android.opengl.Matrix;
import android.util.Log;

import java.io.InputStream;

/**
 * Draws the skinned avatar: compiles the skinning program, frames the camera to the figure, and renders
 * one frame of an animation at a time. Unlit, textured, with an alpha-tested cutout for hair; the clear
 * is transparent so the figure composites over whatever is behind the view.
 */
public final class AvatarRenderer {
    private static final String TAG = "AvatarRenderer";

    private static final String VERT =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec2 aUV;\n" +
            "layout(location=2) in uvec4 aJoints;\n" +
            "layout(location=3) in vec4 aWeights;\n" +
            "uniform mat4 uView;\n" +
            "uniform mat4 uProj;\n" +
            "uniform mat4 uModel;\n" +
            "layout(std140) uniform Bones { mat4 joints[" + AvatarModel.MAX_JOINTS + "]; };\n" +
            "out vec2 vUV;\n" +
            "void main(){\n" +
            "  mat4 sk = aWeights.x*joints[aJoints.x] + aWeights.y*joints[aJoints.y]\n" +
            "          + aWeights.z*joints[aJoints.z] + aWeights.w*joints[aJoints.w];\n" +
            "  vUV = aUV;\n" +
            "  gl_Position = uProj * uView * uModel * sk * vec4(aPos, 1.0);\n" +
            "}\n";

    private static final String FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in vec2 vUV;\n" +
            "uniform sampler2D uTex;\n" +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  vec4 c = texture(uTex, vUV);\n" +
            "  if (c.a < 0.5) discard;\n" +
            // the baked textures come out washed and bright; a gamma lift adds back contrast and depth
            "  vec3 col = pow(c.rgb, vec3(1.42));\n" +
            "  frag = vec4(col, 1.0);\n" +
            "}\n";

    private final Context ctx;
    private final String asset;
    private AvatarModel model;
    private int program, uView, uProj, uModel, uTex;
    private final float[] view = new float[16], proj = new float[16], modelMat = new float[16];
    private float minY, maxY, radius, dist;
    /** Tuning: vertical field of view, how loosely the figure is framed, and the camera's aim/height. */
    private float fovy = 20f, fit = 1.32f, aimBias = 0.5f, eyeBias = 0.1f;
    /** Degrees the figure is turned about its vertical axis to face the camera. */
    private float faceYaw = 0f;

    public AvatarRenderer(Context ctx, String asset) {
        this.ctx = ctx;
        this.asset = asset;
    }

    /** Compiles the program and uploads the model. Must run with a current GL context. */
    public void setup() throws Exception {
        try (InputStream in = ctx.getAssets().open(asset)) {
            Gltf g = Gltf.load(in);
            model = new AvatarModel(g);
        }
        program = link(VERT, FRAG);
        uView = GLES30.glGetUniformLocation(program, "uView");
        uProj = GLES30.glGetUniformLocation(program, "uProj");
        uModel = GLES30.glGetUniformLocation(program, "uModel");
        uTex = GLES30.glGetUniformLocation(program, "uTex");
        int bones = GLES30.glGetUniformBlockIndex(program, "Bones");
        GLES30.glUniformBlockBinding(program, bones, 0);
        model.upload();
        float[] b = model.bounds();          // {minY, maxY, radius}
        minY = b[0];
        maxY = b[1];
        radius = b[2];
        reframe();
        Log.i(TAG, "bounds minY=" + minY + " maxY=" + maxY + " radius=" + radius + " dist=" + dist);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glCullFace(GLES30.GL_BACK);
    }

    /** Distance that fits the figure's height into the vertical field of view, with a margin. */
    private void reframe() {
        float extent = (maxY - minY) * fit;
        dist = extent * 0.5f / (float) Math.tan(Math.toRadians(fovy) * 0.5);
    }

    public void resize(int w, int h) {
        GLES30.glViewport(0, 0, w, h);
        float aspect = h == 0 ? 1 : (float) w / h;
        Matrix.perspectiveM(proj, 0, fovy, aspect, Math.max(0.01f, dist * 0.1f), dist * 4f);
    }

    public void setCamera(float fovy, float fit, float aimBias, float eyeBias) {
        this.fovy = fovy;
        this.fit = fit;
        this.aimBias = aimBias;
        this.eyeBias = eyeBias;
        reframe();
    }

    public Gltf.Animation animation(String nameContains) {
        return model == null ? null : model.animation(nameContains);
    }

    /** Renders one frame of the animation at time t (seconds). The caller clears and swaps. */
    public void drawFrame(Gltf.Animation anim, float t, int w, int h) {
        drawFrame(anim, t, w, h, false);
    }

    /** As above; includeProp draws the carryable (the horse) too, for the Warhorse clip. */
    public void drawFrame(Gltf.Animation anim, float t, int w, int h, boolean includeProp) {
        GLES30.glClearColor(0, 0, 0, 0);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        if (model == null) return;
        GLES30.glUseProgram(program);
        float aimY = minY + (maxY - minY) * aimBias;
        float eyeY = minY + (maxY - minY) * (aimBias + eyeBias);
        Matrix.setLookAtM(view, 0, 0, eyeY, dist, 0, aimY, 0, 0, 1, 0);
        Matrix.setIdentityM(modelMat, 0);
        Matrix.rotateM(modelMat, 0, faceYaw, 0, 1, 0);
        GLES30.glUniformMatrix4fv(uView, 1, false, view, 0);
        GLES30.glUniformMatrix4fv(uProj, 1, false, proj, 0);
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMat, 0);
        model.pose(anim, t);
        model.draw(uTex, includeProp);
    }

    public void setFaceYaw(float deg) { faceYaw = deg; }

    // ---------------------------------------------------------------- program

    private static int link(String vs, String fs) {
        int v = compile(GLES30.GL_VERTEX_SHADER, vs);
        int f = compile(GLES30.GL_FRAGMENT_SHADER, fs);
        int p = GLES30.glCreateProgram();
        GLES30.glAttachShader(p, v);
        GLES30.glAttachShader(p, f);
        GLES30.glLinkProgram(p);
        int[] ok = new int[1];
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES30.glGetProgramInfoLog(p);
            GLES30.glDeleteProgram(p);
            throw new RuntimeException("link failed: " + log);
        }
        GLES30.glDeleteShader(v);
        GLES30.glDeleteShader(f);
        return p;
    }

    private static int compile(int type, String src) {
        int s = GLES30.glCreateShader(type);
        GLES30.glShaderSource(s, src);
        GLES30.glCompileShader(s);
        int[] ok = new int[1];
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES30.glGetShaderInfoLog(s);
            GLES30.glDeleteShader(s);
            Log.e(TAG, "shader compile failed: " + log);
            throw new RuntimeException("compile failed: " + log);
        }
        return s;
    }
}
