package com.oso.gameconsolehome.themes.n64;

import android.content.Context;
import android.graphics.Bitmap;
import android.opengl.GLES30;
import android.opengl.Matrix;
import android.util.Log;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Full 60 FPS GLES3 renderer for the Nintendo 64 theme. Renders two seamless 3D stages:
 * 1) Boot stage: the spinning 3D Nintendo 64 "N" logo on black, followed by the 3D SUPER MARIO logo.
 * 2) World stage: Peach's Castle 1F (main lobby + connected painting rooms), animated rigged Mario,
 *    waving Toad, floating Power Star, contact shadows, and ornate gold-framed rippling App Paintings.
 */
final class N64Renderer {
    private static final String TAG = "N64Renderer";

    private static final String SCENE_VERT =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec3 aNorm;\n" +
            "layout(location=2) in vec2 aUV;\n" +
            "layout(location=3) in vec4 aCol;\n" +
            "layout(location=4) in uvec4 aJoints;\n" +
            "layout(location=5) in vec4 aWeights;\n" +
            "uniform mat4 uView;\n" +
            "uniform mat4 uProj;\n" +
            "uniform mat4 uModel;\n" +
            "uniform int uUseSkin;\n" +
            "layout(std140) uniform Bones { mat4 joints[" + N64Mesh.MAX_JOINTS + "]; };\n" +
            "out vec2 vUV;\n" +
            "out vec4 vCol;\n" +
            "out vec3 vNorm;\n" +
            "void main(){\n" +
            "  vec4 pos = vec4(aPos, 1.0);\n" +
            "  vec3 nrm = aNorm;\n" +
            "  if (uUseSkin != 0) {\n" +
            "    mat4 sk = aWeights.x * joints[aJoints.x] + aWeights.y * joints[aJoints.y]\n" +
            "            + aWeights.z * joints[aJoints.z] + aWeights.w * joints[aJoints.w];\n" +
            "    pos = sk * pos;\n" +
            "    nrm = mat3(sk) * nrm;\n" +
            "  }\n" +
            "  vUV = aUV;\n" +
            "  vCol = aCol;\n" +
            "  vNorm = mat3(uModel) * nrm;\n" +
            "  gl_Position = uProj * uView * uModel * pos;\n" +
            "}\n";

    private static final String SCENE_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in vec2 vUV;\n" +
            "in vec4 vCol;\n" +
            "in vec3 vNorm;\n" +
            "uniform sampler2D uTex;\n" +
            "uniform int uHasTex;\n" +
            "uniform vec4 uBaseColor;\n" +
            "uniform float uAlphaCutoff;\n" +
            "uniform float uLit;\n" +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  vec4 tex = uHasTex != 0 ? texture(uTex, vUV) : vec4(1.0);\n" +
            "  if (uAlphaCutoff > 0.0 && tex.a < uAlphaCutoff) discard;\n" +
            // glTF baseColorFactor and COLOR_0 are linear; convert to sRGB for display while keeping textures crisp
            "  vec3 linBase = uBaseColor.rgb * vCol.rgb;\n" +
            "  vec3 srgbBase = pow(max(linBase, vec3(0.0)), vec3(1.0 / 2.2));\n" +
            "  vec3 col = tex.rgb * srgbBase;\n" +
            "  if (uLit > 0.01) {\n" +
            "    vec3 n = normalize(vNorm);\n" +
            "    vec3 l1 = normalize(vec3(0.45, 0.82, 0.35));\n" +
            "    float d = 0.56 + 0.48 * max(dot(n, l1), 0.0);\n" +
            "    col *= mix(1.0, d, uLit);\n" +
            "  }\n" +
            "  float a = tex.a * uBaseColor.a * vCol.a;\n" +
            "  frag = vec4(col, a);\n" +
            "}\n";

    private static final String LOGO_VERT =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec3 aNorm;\n" +
            "layout(location=2) in vec3 aCol;\n" +
            "uniform mat4 uView;\n" +
            "uniform mat4 uProj;\n" +
            "uniform mat4 uModel;\n" +
            "out vec3 vNorm;\n" +
            "out vec3 vCol;\n" +
            "out vec3 vPos;\n" +
            "void main(){\n" +
            "  vec4 wp = uModel * vec4(aPos, 1.0);\n" +
            "  vPos = wp.xyz;\n" +
            "  vNorm = mat3(uModel) * aNorm;\n" +
            "  vCol = aCol;\n" +
            "  gl_Position = uProj * uView * wp;\n" +
            "}\n";

    private static final String LOGO_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in vec3 vNorm;\n" +
            "in vec3 vCol;\n" +
            "in vec3 vPos;\n" +
            "uniform float uFade;\n" +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  vec3 n = normalize(vNorm);\n" +
            // Official N64 z_title.c sTitleLights: ambient 0.40, key (69,69,69) -> (0.577, 0.577, 0.577)
            "  vec3 l = normalize(vec3(0.577, 0.577, 0.577));\n" +
            "  vec3 v = normalize(vec3(0.0, 3.0, 6.0) - vPos);\n" +
            "  vec3 h = normalize(l + v);\n" +
            "  float diff = 0.42 + 0.60 * max(dot(n, l), 0.0);\n" +
            "  float spec = pow(max(dot(n, h), 0.0), 32.0) * 0.24;\n" +
            "  vec3 col = (vCol * diff + vec3(spec)) * uFade;\n" +
            "  frag = vec4(col, 1.0);\n" +
            "}\n";

    private static final String SHADOW_VERT =
            "#version 300 es\n" +
            "layout(location=0) in vec2 aCorner;\n" +
            "uniform mat4 uView;\n" +
            "uniform mat4 uProj;\n" +
            "uniform vec4 uDisc;\n" + // x, y, z, radius
            "out vec2 vC;\n" +
            "void main(){\n" +
            "  vC = aCorner;\n" +
            "  gl_Position = uProj * uView * vec4(uDisc.x + aCorner.x * uDisc.w, uDisc.y, uDisc.z + aCorner.y * uDisc.w, 1.0);\n" +
            "}\n";

    private static final String SHADOW_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in vec2 vC;\n" +
            "uniform float uAlpha;\n" +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  float d = length(vC);\n" +
            "  float a = uAlpha * (1.0 - smoothstep(0.25, 1.0, d));\n" +
            "  frag = vec4(0.0, 0.0, 0.0, a);\n" +
            "}\n";

    private final Context ctx;
    private int sceneProg, uView, uProj, uModel, uUseSkin, uTex, uHasTex, uBaseColor, uAlphaCutoff, uLit;
    private int logoProg, lView, lProj, lModel, lFade;
    private int shadowProg, sView, sProj, sDisc, sAlpha, shadowVao;
    private int trapdoorVao;
    private int whiteTex;

    private final N64LogoMesh n64Logo = new N64LogoMesh();
    private final MarioHeadMesh marioHead = new MarioHeadMesh();
    private final PaintingRenderer paintings = new PaintingRenderer();
    private N64Mesh sm64Logo, castleLobby, roomBob, roomCcm, roomWf, roomPss, roomHall, roomBowser, castleDoor, mario, toad, star;
    private N64Gltf.Animation animIdleLeft, animIdleRight, animIdleCenter;
    private N64Gltf.Animation animWalk, animRun, animJump1, animJump2, animJump3, animFall, animDive, animStar;
    private N64Gltf.Animation toadStand, toadWave;

    private final int[] paintingTex = new int[CastleLayout.SLOTS.length];
    private final float[] view = new float[16], proj = new float[16], model = new float[16];
    private float aspect = 16f / 9f;
    private volatile boolean ready;

    N64Renderer(Context ctx) { this.ctx = ctx; }

    boolean isReady() { return ready; }

    void setup() throws Exception {
        sceneProg = N64Gl.link(SCENE_VERT, SCENE_FRAG);
        uView = GLES30.glGetUniformLocation(sceneProg, "uView");
        uProj = GLES30.glGetUniformLocation(sceneProg, "uProj");
        uModel = GLES30.glGetUniformLocation(sceneProg, "uModel");
        uUseSkin = GLES30.glGetUniformLocation(sceneProg, "uUseSkin");
        uTex = GLES30.glGetUniformLocation(sceneProg, "uTex");
        uHasTex = GLES30.glGetUniformLocation(sceneProg, "uHasTex");
        uBaseColor = GLES30.glGetUniformLocation(sceneProg, "uBaseColor");
        uAlphaCutoff = GLES30.glGetUniformLocation(sceneProg, "uAlphaCutoff");
        uLit = GLES30.glGetUniformLocation(sceneProg, "uLit");
        int bonesBlock = GLES30.glGetUniformBlockIndex(sceneProg, "Bones");
        GLES30.glUniformBlockBinding(sceneProg, bonesBlock, 0);

        logoProg = N64Gl.link(LOGO_VERT, LOGO_FRAG);
        lView = GLES30.glGetUniformLocation(logoProg, "uView");
        lProj = GLES30.glGetUniformLocation(logoProg, "uProj");
        lModel = GLES30.glGetUniformLocation(logoProg, "uModel");
        lFade = GLES30.glGetUniformLocation(logoProg, "uFade");

        shadowProg = N64Gl.link(SHADOW_VERT, SHADOW_FRAG);
        sView = GLES30.glGetUniformLocation(shadowProg, "uView");
        sProj = GLES30.glGetUniformLocation(shadowProg, "uProj");
        sDisc = GLES30.glGetUniformLocation(shadowProg, "uDisc");
        sAlpha = GLES30.glGetUniformLocation(shadowProg, "uAlpha");
        shadowVao = buildShadowQuad();
        trapdoorVao = buildBowserTrapdoor();

        whiteTex = N64Gl.whiteTexture();
        n64Logo.upload();
        marioHead.setup(ctx, "n64/mario_head.bin");
        paintings.setup();

        sm64Logo = loadMesh("n64/sm64_logo.glb", true);
        castleLobby = loadMesh("n64/castle_lobby.glb", true);
        roomBob = loadMesh("n64/castle_room_bob.glb", true);
        roomCcm = loadMesh("n64/castle_room_ccm.glb", true);
        roomWf = loadMesh("n64/castle_room_wf.glb", true);
        roomPss = loadMesh("n64/castle_room_pss.glb", true);
        roomHall = loadMesh("n64/castle_room_hall.glb", true);
        roomBowser = loadMesh("n64/castle_room_bowser.glb", true);
        castleDoor = loadMesh("n64/castle_door.glb", true);
        mario = loadMesh("n64/mario.glb", true);
        toad = loadMesh("n64/toad.glb", true);
        star = loadMesh("n64/star.glb", true);

        animIdleLeft = mario.animation("idle_left");
        animIdleRight = mario.animation("idle_right");
        animIdleCenter = mario.animation("idle_center");
        animWalk = mario.animation("walk");
        animRun = mario.animation("run");
        animJump1 = mario.animation("jump1");
        animJump2 = mario.animation("jump2");
        animJump3 = mario.animation("jump3");
        animFall = mario.animation("fall");
        animDive = mario.animation("dive");
        animStar = mario.animation("star");
        toadStand = toad.animation("stand");
        toadWave = toad.animation("wave");

        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glCullFace(GLES30.GL_BACK);
        ready = true;
        Log.i(TAG, "N64 GLES3 scene ready");
    }

    private N64Mesh loadMesh(String asset, boolean linear) throws Exception {
        try (InputStream in = ctx.getAssets().open(asset)) {
            N64Mesh m = new N64Mesh(N64Gltf.load(in));
            m.upload(linear);
            return m;
        }
    }

    void resize(int w, int h) {
        GLES30.glViewport(0, 0, w, h);
        aspect = h > 0 ? (float) w / h : 16f / 9f;
    }

    void setPaintingBitmap(int slotIdx, Bitmap bmp) {
        if (slotIdx < 0 || slotIdx >= paintingTex.length) return;
        if (paintingTex[slotIdx] != 0) {
            GLES30.glDeleteTextures(1, paintingTex, slotIdx);
            paintingTex[slotIdx] = 0;
        }
        if (bmp != null) {
            paintingTex[slotIdx] = PaintingRenderer.uploadBitmap(bmp);
            bmp.recycle();
        }
    }

    // ---------------------------------------------------------------- Stage 1: N64 & SM64 Logo Intro

    /**
     * Renders the boot sequence:
     * 0.00..3.30s: Official Nintendo 64 startup animation measured from zeldaret/oot z_title.c:
     *   30-deg FOV camera looking down from (0, 3.0, 6.0) at 26.57 deg, 3D "N" on the left beside
     *   the shimmering electric-blue NINTENDO 64 wordmark, steady pure Y-axis spin at 98.9 deg/s,
     *   smooth fade-in (1.15s) -> hold (1.10s) -> fade-out (1.05s).
     * 3.30..5.45s: Real 3D SUPER MARIO logo zooming/tilting in ("It's-a me, Mario!").
     */
    void drawIntro(float elapsedSec) {
        GLES30.glClearColor(0f, 0f, 0f, 1f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);

        if (elapsedSec < 3.30f) {
            float t = elapsedSec;
            // Smooth black fade-in (1.15s) -> full hold (1.10s) -> fade-out (1.05s), matching z_title.c
            float fade = t < 1.15f ? (t / 1.15f)
                    : t > 2.25f ? Math.max(0f, (3.30f - t) / 1.05f)
                    : 1f;
            // Official z_title.c camera: FOV 30 deg, eye (0, 150, 300) looking at (0, 0, 0) -> 26.57 deg pitch
            Matrix.perspectiveM(proj, 0, 30f, aspect, 0.2f, 60f);
            Matrix.setLookAtM(view, 0, 0f, 3.6f, 7.2f, 0f, 0f, 0f, 0f, 1f, 0f);

            // Pure, steady Y-axis spin at 98.88 deg/s (sTitleRotY += 300 at 60fps in z_title.c)
            float yaw = 34f + t * 98.88f;

            Matrix.setIdentityM(model, 0);
            Matrix.translateM(model, 0, -1.96f, -0.02f, 0f);
            Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f);
            Matrix.scaleM(model, 0, 0.68f, 0.68f, 0.68f);

            GLES30.glUseProgram(logoProg);
            GLES30.glUniformMatrix4fv(lView, 1, false, view, 0);
            GLES30.glUniformMatrix4fv(lProj, 1, false, proj, 0);
            GLES30.glUniformMatrix4fv(lModel, 1, false, model, 0);
            GLES30.glUniform1f(lFade, fade);
            n64Logo.draw();
        } else {
            Matrix.perspectiveM(proj, 0, 38f, aspect, 0.2f, 60f);
            Matrix.setLookAtM(view, 0, 0f, 0.35f, 6.4f, 0f, 0f, 0f, 0f, 1f, 0f);
            float t = elapsedSec - 3.30f;
            float enter = Math.min(1f, t / 0.55f);
            float bounce = enter < 1f
                    ? (float) (1.0 - Math.pow(1.0 - enter, 3.0)) * (1.0f + 0.08f * (float) Math.sin(enter * Math.PI))
                    : 1.0f;
            float scale = 0.50f * bounce;
            float yaw = (float) Math.sin(t * 2.1) * 9f;
            float pitch = -6f + (float) Math.cos(t * 1.6) * 3f;

            Matrix.setIdentityM(model, 0);
            Matrix.translateM(model, 0, 0f, -0.75f, 0f);
            Matrix.rotateM(model, 0, pitch, 1f, 0f, 0f);
            Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f);
            Matrix.scaleM(model, 0, scale, scale, scale);

            GLES30.glUseProgram(sceneProg);
            GLES30.glUniformMatrix4fv(uView, 1, false, view, 0);
            GLES30.glUniformMatrix4fv(uProj, 1, false, proj, 0);
            GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0);
            GLES30.glUniform1f(uLit, 0.9f);
            sm64Logo.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
        }
    }

    MarioHeadMesh marioHead() { return marioHead; }
    float aspect() { return aspect; }

    /**
     * Renders the interactive Super Mario 64 title screen: repeating tiled SUPER MARIO 64 wallpaper
     * behind Giles Goddard's floating, stretchable 3D Mario Head tracking the gloved hand cursor.
     */
    void drawMarioHead(float timeSec, float handX, float handY, float dt) {
        GLES30.glClearColor(0.95f, 0.93f, 0.85f, 1f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        // 1. Classic repeating pastel SUPER MARIO 64 tiled wallpaper
        marioHead.drawBackground(aspect, timeSec);

        // 2. Step elastic spring-mass deformation & upload vertices
        marioHead.stepAndUpload(dt, handX, handY, aspect);

        // 3. Draw 3D Goddard Mario Head centered with gentle breathing bob & cursor-tracking turn
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);

        Matrix.perspectiveM(proj, 0, 34f, aspect, 0.2f, 40f);
        Matrix.setLookAtM(view, 0, 0f, 0.08f, 5.75f, 0f, 0.02f, 0f, 0f, 1f, 0f);

        float bob = (float) Math.sin(timeSec * 2.1) * 0.045f;
        float yaw = handX * 16f + (float) Math.sin(timeSec * 1.15) * 4.5f;
        float pitch = -handY * 11f + (float) Math.cos(timeSec * 0.95) * 2.5f;

        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, 0f, 0.08f + bob, 0f);
        Matrix.rotateM(model, 0, pitch, 1f, 0f, 0f);
        Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f);
        Matrix.scaleM(model, 0, 0.95f, 0.95f, 0.95f);

        GLES30.glUseProgram(logoProg);
        GLES30.glUniformMatrix4fv(lView, 1, false, view, 0);
        GLES30.glUniformMatrix4fv(lProj, 1, false, proj, 0);
        GLES30.glUniformMatrix4fv(lModel, 1, false, model, 0);
        GLES30.glUniform1f(lFade, 1.0f);
        marioHead.drawHead();
        GLES30.glEnable(GLES30.GL_CULL_FACE);
    }

    // ---------------------------------------------------------------- Stage 2: Peach's Castle World

    static final class FrameState {
        float timeSec;
        float camX, camY, camZ;
        float lookX, lookY, lookZ;
        float marioX, marioY, marioZ, marioYawDeg, marioPitchDeg, marioFloorY;
        float marioScale = 0.30f;
        int marioAnim; // 0 idle, 1 walk, 2 run, 3 jump1, 4 jump2, 5 fall, 6 dive, 7 star, 8 jump3
        float marioAnimTime;
        boolean marioVisible = true;
        boolean toadWaving;
        int activePaintingCount;
        int focusedSlot = -1;
        int ripplingSlot = -1;
        float rippleTime;
        float rippleAmp;
        float rippleU = 0.5f, rippleV = 0.5f;
    }

    void drawWorld(FrameState st) {
        // Warm castle sky blue background (visible through stained glass / skylight)
        GLES30.glClearColor(0.35f, 0.62f, 0.94f, 1f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);

        Matrix.perspectiveM(proj, 0, 52f, aspect, 0.45f, 130f);
        Matrix.setLookAtM(view, 0, st.camX, st.camY, st.camZ, st.lookX, st.lookY, st.lookZ, 0f, 1f, 0f);

        // 1. Peach's Castle Lobby + Open Painting Rooms (vertex-lit N64 textures)
        GLES30.glUseProgram(sceneProg);
        GLES30.glUniformMatrix4fv(uView, 1, false, view, 0);
        GLES30.glUniformMatrix4fv(uProj, 1, false, proj, 0);
        Matrix.setIdentityM(model, 0);
        GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0);
        GLES30.glUniform1f(uLit, 0.0f); // Castle uses authentic N64 baked vertex colors
        castleLobby.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
        roomBob.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
        roomCcm.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
        roomWf.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
        roomPss.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
        roomHall.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
        roomBowser.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);

        // Closed 3D Peach's Castle Star Doors in all 5 archways leading outside Area 1
        GLES30.glUniform1f(uLit, 0.72f);
        // 1) 2F Top-of-Stairs Center Star Door (X=[-11.77..-8.69], Y=[5.12..7.70], Z=-10.55)
        drawStarDoor(-10.24f, 5.12f, -10.55f, 0f, 0.52f, 0.258f, 0.22f);
        // 2) 1F East Gallery JRB Star Door (Z=[-3.06..-1.53], Y=[2.05..4.61], X=10.50)
        drawStarDoor(10.50f, 2.05f, -2.30f, -90f, 0.28f, 0.255f, 0.20f);
        // 3) 1F Front Entrance Castle Door behind spawn (X=[-13.3..-7.2], Y=[0..4.1], Z=15.65)
        drawStarDoor(-10.24f, 0.0f, 15.65f, 180f, 1.06f, 0.415f, 0.24f);
        // 4) Courtyard Exit Star Door at back of castle_room_hall (X=[-11.0..-9.5], Y=[-1.01..1.54], Z=-51.35)
        drawStarDoor(-10.25f, -1.01f, -51.35f, 0f, 0.28f, 0.258f, 0.20f);
        // 5) Basement Key Star Door at bottom of basement stairs (X=[-11.8..-8.7], Y=[-10.74..-8.18], Z=9.05)
        drawStarDoor(-10.25f, -10.74f, 9.05f, 180f, 0.52f, 0.258f, 0.22f);
        GLES30.glUniform1f(uLit, 0.0f);

        // Closed red-carpeted Bowser Trapdoor slab covering the pit in castle_room_bowser (Y = 7.17)
        drawBowserTrapdoor();

        // 2. Ornate Gold-Framed App Paintings (with watery SM64 ripple shader!)
        int count = Math.min(st.activePaintingCount, CastleLayout.SLOTS.length);
        for (int i = 0; i < count; i++) {
            int tex = paintingTex[i];
            if (tex == 0) continue;
            CastleLayout.Slot sl = CastleLayout.SLOTS[i];
            boolean isFocused = (i == st.focusedSlot);
            boolean isRippling = (i == st.ripplingSlot && st.rippleAmp > 0.005f);
            float rAmp = isRippling ? st.rippleAmp : (isFocused ? 0.14f : 0.0f);
            float rTime = isRippling ? st.rippleTime : st.timeSec * 0.65f;
            float rU = isRippling ? st.rippleU : 0.5f;
            float rV = isRippling ? st.rippleV : 0.5f;
            paintings.drawPainting(view, proj, sl, tex, rTime, rAmp, rU, rV, isFocused ? 1f : 0f);
        }

        // 3. Contact shadows on floor under Mario & Toad
        if (st.marioVisible) {
            float heightAbove = Math.max(0f, st.marioY - st.marioFloorY);
            float rad = Math.max(0.28f, 0.62f - heightAbove * 0.06f);
            float alpha = Math.max(0.14f, 0.48f - heightAbove * 0.07f);
            drawShadow(st.marioX, st.marioFloorY + 0.03f, st.marioZ, rad, alpha);
        }
        drawShadow(CastleLayout.TOAD_X, CastleLayout.TOAD_Y + 0.03f, CastleLayout.TOAD_Z, 0.52f, 0.42f);

        // 4. Characters & Spinning Power Star (with directional N64 lighting)
        GLES30.glUseProgram(sceneProg);
        GLES30.glUniformMatrix4fv(uView, 1, false, view, 0);
        GLES30.glUniformMatrix4fv(uProj, 1, false, proj, 0);
        GLES30.glUniform1f(uLit, 0.85f);

        // Floating Power Star above the sunburst carpet
        Matrix.setIdentityM(model, 0);
        float bob = (float) Math.sin(st.timeSec * 2.4) * 0.22f;
        Matrix.translateM(model, 0, CastleLayout.STAR_X, CastleLayout.STAR_Y + bob, CastleLayout.STAR_Z);
        Matrix.rotateM(model, 0, st.timeSec * 72f, 0f, 1f, 0f);
        Matrix.scaleM(model, 0, 0.28f, 0.28f, 0.28f);
        GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0);
        star.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);

        // Toad standing beside the sunburst
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, CastleLayout.TOAD_X, CastleLayout.TOAD_Y, CastleLayout.TOAD_Z);
        Matrix.rotateM(model, 0, CastleLayout.TOAD_YAW, 0f, 1f, 0f);
        Matrix.scaleM(model, 0, 0.30f, 0.30f, 0.30f);
        GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0);
        toad.pose(st.toadWaving ? toadWave : toadStand, st.timeSec);
        toad.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);

        // Mario!
        if (st.marioVisible) {
            Matrix.setIdentityM(model, 0);
            Matrix.translateM(model, 0, st.marioX, st.marioY, st.marioZ);
            Matrix.rotateM(model, 0, st.marioYawDeg, 0f, 1f, 0f);
            if (Math.abs(st.marioPitchDeg) > 0.1f) {
                Matrix.rotateM(model, 0, st.marioPitchDeg, 1f, 0f, 0f);
            }
            Matrix.scaleM(model, 0, st.marioScale, st.marioScale, st.marioScale);
            GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0);
            poseMario(st.marioAnim, st.marioAnimTime);
            mario.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
        }
    }

    /**
     * Poses Mario cleanly: in SM64, idle is a continuous 3-part head look sequence
     * (195 center->left, 196 left->right, 197 right->center) so chaining them eliminates head snap;
     * jump/fall/dive are one-shot animations clamped to their final frame.
     */
    private void poseMario(int id, float t) {
        if (id == 0) {
            float dL = animIdleLeft != null ? animIdleLeft.duration : 0.967f;
            float dR = animIdleRight != null ? animIdleRight.duration : 0.967f;
            float dC = animIdleCenter != null ? animIdleCenter.duration : 0.967f;
            float cycle = dL + dR + dC;
            float ct = cycle > 0f ? ((t * 0.85f) % cycle + cycle) % cycle : 0f;
            if (ct < dL) mario.pose(animIdleLeft, ct, false);
            else if (ct < dL + dR) mario.pose(animIdleRight, ct - dL, false);
            else mario.pose(animIdleCenter, ct - dL - dR, false);
            return;
        }
        boolean loop = (id == 1 || id == 2 || id == 7);
        mario.pose(pickMarioAnim(id), t, loop);
    }

    private N64Gltf.Animation pickMarioAnim(int id) {
        switch (id) {
            case 1: return animWalk;
            case 2: return animRun;
            case 3: return animJump1;
            case 4: return animJump2;
            case 5: return animFall;
            case 6: return animDive;
            case 7: return animStar;
            case 8: return animJump3 != null ? animJump3 : animJump2;
            default: return animIdleLeft;
        }
    }

    private void drawStarDoor(float cx, float y, float cz, float yawDeg, float sx, float sy, float sz) {
        if (castleDoor == null) return;
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, cx, y, cz);
        Matrix.rotateM(model, 0, yawDeg, 0f, 1f, 0f);
        Matrix.scaleM(model, 0, sx, sy, sz);
        // castle_door.glb spans X=[-2.34..3.82] (center +0.74); recenter horizontally into the archway
        Matrix.translateM(model, 0, -0.74f, 0f, 0f);
        GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0);
        castleDoor.draw(uTex, uHasTex, uBaseColor, uAlphaCutoff, uUseSkin, whiteTex);
    }

    private void drawBowserTrapdoor() {
        Matrix.setIdentityM(model, 0);
        GLES30.glUseProgram(logoProg);
        GLES30.glUniformMatrix4fv(lView, 1, false, view, 0);
        GLES30.glUniformMatrix4fv(lProj, 1, false, proj, 0);
        GLES30.glUniformMatrix4fv(lModel, 1, false, model, 0);
        GLES30.glUniform1f(lFade, 1.0f);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glBindVertexArray(trapdoorVao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 12);
        GLES30.glBindVertexArray(0);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
    }

    /**
     * Builds the closed red-carpeted trapdoor slab (with subtle dark-wood trim border) that sits
     * flush at Y=7.17 over Bowser's Trapdoor pit in castle_room_bowser.glb.
     */
    private static int buildBowserTrapdoor() {
        // Pit corners at Y=7.17: p0=(-59.83,-42.87), p1=(-55.48,-38.53), p2=(-50.42,-43.59), p3=(-54.76,-47.94)
        float y = 7.175f;
        float[] p0 = {-59.85f, y, -42.87f}, p1 = {-55.48f, y, -38.51f};
        float[] p2 = {-50.40f, y, -43.59f}, p3 = {-54.76f, y, -47.96f};
        float cx = -55.125f, cz = -43.232f;
        // Inner red carpet inset (82% of pit) over dark-oak frame border
        float s = 0.84f;
        float[] i0 = {cx + (p0[0] - cx) * s, y + 0.008f, cz + (p0[2] - cz) * s};
        float[] i1 = {cx + (p1[0] - cx) * s, y + 0.008f, cz + (p1[2] - cz) * s};
        float[] i2 = {cx + (p2[0] - cx) * s, y + 0.008f, cz + (p2[2] - cz) * s};
        float[] i3 = {cx + (p3[0] - cx) * s, y + 0.008f, cz + (p3[2] - cz) * s};

        float[] wood = {0.32f, 0.19f, 0.09f};
        float[] carpet = {0.62f, 0.08f, 0.07f};
        float[] v = new float[12 * 9];
        int k = 0;
        float[][][] tris = {
            {p0, p1, p2, wood}, {p0, p2, p3, wood},
            {i0, i1, i2, carpet}, {i0, i2, i3, carpet}
        };
        for (float[][] t : tris) {
            for (int m = 0; m < 3; m++) {
                v[k++] = t[m][0]; v[k++] = t[m][1]; v[k++] = t[m][2];
                v[k++] = 0f; v[k++] = 1f; v[k++] = 0f;
                v[k++] = t[3][0]; v[k++] = t[3][1]; v[k++] = t[3][2];
            }
        }
        FloatBuffer fb = ByteBuffer.allocateDirect(v.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(v).position(0);
        int[] ids = new int[2];
        GLES30.glGenVertexArrays(1, ids, 0);
        GLES30.glGenBuffers(1, ids, 1);
        GLES30.glBindVertexArray(ids[0]);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[1]);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, v.length * 4, fb, GLES30.GL_STATIC_DRAW);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 36, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 36, 12);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, 36, 24);
        GLES30.glBindVertexArray(0);
        return ids[0];
    }

    private void drawShadow(float x, float y, float z, float radius, float alpha) {
        GLES30.glUseProgram(shadowProg);
        GLES30.glUniformMatrix4fv(sView, 1, false, view, 0);
        GLES30.glUniformMatrix4fv(sProj, 1, false, proj, 0);
        GLES30.glUniform4f(sDisc, x, y, z, radius);
        GLES30.glUniform1f(sAlpha, alpha);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);
        GLES30.glDepthMask(false);
        GLES30.glBindVertexArray(shadowVao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);
        GLES30.glBindVertexArray(0);
        GLES30.glDepthMask(true);
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
    }

    private static int buildShadowQuad() {
        float[] c = {-1, -1, 1, -1, -1, 1, 1, 1};
        FloatBuffer fb = ByteBuffer.allocateDirect(c.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(c).position(0);
        int[] ids = new int[2];
        GLES30.glGenVertexArrays(1, ids, 0);
        GLES30.glGenBuffers(1, ids, 1);
        GLES30.glBindVertexArray(ids[0]);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[1]);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, c.length * 4, fb, GLES30.GL_STATIC_DRAW);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0);
        GLES30.glBindVertexArray(0);
        return ids[0];
    }
}
