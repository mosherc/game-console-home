package com.oso.gameconsolehome.themes.xmb;

import android.content.Context;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.os.SystemClock;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.time.LocalDateTime;
import java.util.Random;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * The XMB background: the month and time-of-day colour, the wave and the sparkles, drawn with OpenGL ES 3.
 *
 * The wave and sparkles are linkev/PlayStation-3-XMB (MIT, (c) 2025 Mart) as adapted and retuned against
 * PS3 captures in MaXMB's wavegl.js (MIT, MaxiBono): a 100 x 100 mesh displaced by {@link SplinePipeline},
 * lit at its edges by a Fresnel term; additive point-sprite sparkles that ride the wave's centre line.
 * The background is {@link MonthBg} ("Original"), or a fixed month's colour.
 */
final class WaveRenderer implements GLSurfaceView.Renderer {
    private static final String TAG = "XmbWave";
    private static final int STEX_W = 256, STEX_H = 64, GRID = 100, BG_W = 64, BG_H = 36, WAVE_PTS = 24;

    // MaXMB REAL_WAVE_DEFAULTS / COMPLEX_EXTRA_DEFAULTS
    private static final float FFD1Y = 1.00077f, FFD1Z = 1f, FFD2Y = 1.27579f, FFD2Z = 2.88782f,
            FFD_Y_AMP = 0.06f, FFD_Z_AMP = 0.01f, Z_DETAIL = 0.08f, FRESNEL_POWER = 3f, OPACITY = 0.65f,
            BRIGHTNESS = 0.98f, POS_Y = -0.2f, TILT = 0.1f, THICKNESS = 1.9f, COS_FREQ = 1f, FILL = 0.2f,
            EDGE_SOFT = 0.6f, TINT_BOOST = 1.45f, TINT_WHITE = 0.35f;
    // MaXMB REAL_PARTICLE_DEFAULTS
    private static final int PARTICLES = 450;
    private static final float PT_SIZE_BASE = 3.6f, PT_SIZE_VAR = 6f, PT_POS_Y = 0.1f, PT_SPREAD_Y = 1.1f;

    private final Context context;
    private final SplinePipeline spline = new SplinePipeline();
    private final float[] splineData = new float[STEX_W * STEX_H];
    private final FloatBuffer splineBuf = ByteBuffer.allocateDirect(STEX_W * STEX_H * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final float[] waveY = new float[WAVE_PTS];
    private final long t0 = SystemClock.uptimeMillis();

    private int bgProg, waveProg, ptProg, bgVao, gridVao, gridCount, ptVao, splineTex, bgTex;
    private int w = 1, h = 1;

    // background state, written on the UI thread, read on the GL thread
    private volatile int fixedMonth = -1;         // -1: Original (month and time), 0-11: that month's colour
    private volatile boolean bgDirty = true;
    private long bgComputedAt;
    private final float[] grid16 = new float[MonthBg.W * MonthBg.H * 3];
    private final ByteBuffer bgPixels = ByteBuffer.allocateDirect(BG_W * BG_H * 3).order(ByteOrder.nativeOrder());
    private volatile float tintR = 0.8f, tintG = 0.85f, tintB = 1f;
    private volatile int iconTint = 0xFFD8E4F0;

    // intro controls (UI thread): background brightness / saturation, wave brightness / saturation
    volatile float bgK = 1, bgSat = 1, waveK = 1, waveSat = 1;
    /** Use the Original colour regardless of the chosen one (the boot intro always shows it). */
    volatile boolean forceOriginal;

    WaveRenderer(Context c) { context = c.getApplicationContext(); }

    void setFixedMonth(int m) { fixedMonth = m; bgDirty = true; }

    void setForceOriginal(boolean on) { forceOriginal = on; bgDirty = true; }

    /** A light colour from the background, for the menu's icons (0xAARRGGBB). */
    int iconTint() { return iconTint; }

    // ------------------------------------------------------------------ GL setup

    /** Set when the GPU refused the shaders: the menu stays usable over a plain dark background. */
    private volatile boolean failed;

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        try {
            setup();
            failed = false;
        } catch (RuntimeException e) {
            Log.e(TAG, "wave disabled", e);
            failed = true;
        }
    }

    private void setup() {
        locs.clear();   // a new context has new programs
        bgProg = link(
                "#version 300 es\nprecision highp float; in vec2 aPos; out vec2 vUv;\n"
                        + "void main(){ vUv=vec2(aPos.x*0.5+0.5,1.0-(aPos.y*0.5+0.5)); gl_Position=vec4(aPos,0.0,1.0); }",
                "#version 300 es\nprecision highp float; in vec2 vUv; out vec4 oColor; uniform sampler2D uBg; uniform float uK; uniform float uSat;\n"
                        + "void main(){ vec3 c=texture(uBg,vUv).rgb; float l=dot(c,vec3(0.2126,0.7152,0.0722));"
                        + " oColor=vec4(clamp(mix(vec3(l),c,uSat)*uK,0.0,1.0),1.0); }");
        waveProg = link(
                "#version 300 es\nprecision highp float;\n"
                        + "in vec2 aPos; uniform sampler2D uSplineTex; uniform float uTime;\n"
                        + "uniform float flowSpeed; uniform float tension; uniform float damping; uniform float uLength;\n"
                        + "uniform float spacing; uniform float perturbation; uniform float perturbationScale; uniform float timeStep;\n"
                        + "uniform float waveCosAmp; uniform float waveBias; uniform float waveHeightScale; uniform float waveSoftClip;\n"
                        + "uniform float ffdYAmp; uniform float ffdZAmp; uniform float zDetailScale;\n"
                        + "uniform vec3 ffdScale1; uniform vec3 ffdScale2; uniform vec3 ffdOffset;\n"
                        + "uniform float posY; uniform float tilt; uniform float thickness; uniform float cosFrequency;\n"
                        + "out vec3 vPos; out float vEdge;\n"
                        + "void main(){\n"
                        + "  vec3 p=vec3(aPos.x,0.0,aPos.y); vec2 uv=(aPos+1.0)*0.5; p.y=texture(uSplineTex,uv).r;\n"
                        + "  vec3 ffd1=p*ffdScale1+ffdOffset; vec3 ffd2=p*ffdScale2+ffdOffset;\n"
                        + "  p.y+=sin(ffd1.x+uTime*flowSpeed)*ffdYAmp; p.z+=cos(ffd2.z+uTime*flowSpeed)*ffdZAmp;\n"
                        + "  float baseWave=cos(p.x*cosFrequency-uTime*0.5*timeStep)*waveCosAmp+waveBias; baseWave*=(1.0-damping);\n"
                        + "  baseWave+=tension*sin(p.x*uLength+uTime*flowSpeed*timeStep*0.25);\n"
                        + "  float structured=perturbation*perturbationScale*(\n"
                        + "    sin((p.x*uLength*6.0+p.z*0.5)*spacing*0.01+uTime*flowSpeed*timeStep*0.7)*0.5 +\n"
                        + "    sin((p.x*uLength*10.0-p.z*0.8)*spacing*0.005-uTime*flowSpeed*timeStep*0.35)*0.25);\n"
                        + "  float totalWave=(baseWave+structured)*waveHeightScale;\n"
                        + "  totalWave=waveSoftClip*tanh(totalWave/max(waveSoftClip,1e-4)); p.y-=totalWave;\n"
                        + "  vec2 uv2=uv; uv2.x=fract(uv2.x-uTime*flowSpeed*0.04*timeStep); p.z-=texture(uSplineTex,uv2).r*zDetailScale;\n"
                        + "  p.y=p.y*thickness+posY+p.x*tilt;\n"
                        + "  gl_Position=vec4(p.xy,0.0,1.0); vPos=p; vEdge=aPos.y; }",
                "#version 300 es\nprecision highp float;\n"
                        + "in vec3 vPos; in float vEdge; out vec4 oColor;\n"
                        + "uniform float opacity; uniform float brightness; uniform float fresnelPower; uniform float fresnelScale;\n"
                        + "uniform vec3 uTint; uniform float fill; uniform float edgeSoft; uniform float uK; uniform float uSat;\n"
                        + "void main(){\n"
                        + "  vec3 dx=dFdx(vPos); vec3 dy=dFdy(vPos); vec3 N=normalize(cross(dx,dy));\n"
                        + "  float F=fresnelScale*pow(max(1.0+dot(vec3(0.0,0.0,-1.0),N),0.0),fresnelPower);\n"
                        + "  float edge=edgeSoft>0.0 ? 1.0-smoothstep(1.0-edgeSoft,1.0,abs(vEdge)) : 1.0;\n"
                        + "  float l=dot(uTint,vec3(0.2126,0.7152,0.0722)); vec3 c=clamp(mix(vec3(l),uTint,uSat)*uK,0.0,1.0);\n"
                        + "  oColor=vec4(c, clamp((F+fill)*opacity*brightness*edge,0.0,1.0)); }");
        ptProg = link(
                "#version 300 es\nprecision highp float;\n"
                        + "in vec3 aSeed; uniform float uTime; uniform float flowSpeed; uniform float ratio;\n"
                        + "uniform float ptSizeBase; uniform float ptSizeVar; uniform float uPosY; uniform float uSpreadY;\n"
                        + "uniform float uWaveY[" + WAVE_PTS + "]; out float vAlpha;\n"
                        + "void main(){\n"
                        + "  gl_PointSize=aSeed.z*ptSizeVar+ptSizeBase; float time=uTime*flowSpeed;\n"
                        + "  float x=fract(time*(aSeed.x-0.5)/15.0+aSeed.y*50.0)*2.0-1.0;\n"
                        + "  float y=sin(sign(aSeed.y)*time*(aSeed.y+1.5)/4.0+aSeed.x*100.0)/((6.0-aSeed.x*4.0*aSeed.y)/ratio);\n"
                        + "  float opVar=mix(sin(time*(aSeed.x+0.5)*12.0+aSeed.y*10.0),sin(time*(aSeed.y+1.5)*6.0+aSeed.x*4.0),y*0.5+0.5)*aSeed.x+aSeed.y;\n"
                        + "  vAlpha=opVar*opVar*(1.0-fract(aSeed.x+time*0.00285));\n"
                        + "  float fi=(x+1.0)*0.5*float(" + (WAVE_PTS - 1) + "); int i0=int(floor(fi)); int i1=min(i0+1," + (WAVE_PTS - 1) + ");\n"
                        + "  float wy=mix(uWaveY[i0],uWaveY[i1],fi-floor(fi));\n"
                        + "  gl_Position=vec4(x,wy+y*uSpreadY+uPosY,0.0,1.0); }",
                "#version 300 es\nprecision highp float;\n"
                        + "in float vAlpha; out vec4 oColor; uniform float uK;\n"
                        + "void main(){ vec2 c=gl_PointCoord*2.0-1.0; float d=dot(c,c); if(d>1.0) discard;\n"
                        + "  float a=vAlpha*(1.0-d)*(1.0-d); oColor=vec4(vec3(clamp(a*uK,0.0,1.0)),a); }");

        bgVao = quad(bgProg);
        buildGrid();
        buildParticles();

        int[] t = new int[2];
        GLES30.glGenTextures(2, t, 0);
        splineTex = t[0];
        bgTex = t[1];
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, splineTex);
        texParams();
        // R16F filters linearly on every GLES 3 GPU (R32F needs OES_texture_float_linear)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_R16F, STEX_W, STEX_H, 0, GLES30.GL_RED, GLES30.GL_FLOAT, null);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bgTex);
        texParams();
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGB8, BG_W, BG_H, 0, GLES30.GL_RGB, GLES30.GL_UNSIGNED_BYTE, null);
        bgDirty = true;
    }

    private static void texParams() {
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
        w = Math.max(1, width);
        h = Math.max(1, height);
        GLES30.glViewport(0, 0, w, h);
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void onDrawFrame(GL10 unused) {
        if (!failed) {
            try {
                draw();
                return;
            } catch (RuntimeException e) {
                Log.e(TAG, "wave disabled", e);
                failed = true;
            }
        }
        GLES30.glClearColor(0.02f, 0.03f, 0.08f, 1f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
    }

    private void draw() {
        float time = (SystemClock.uptimeMillis() - t0) / 1000f;
        long now = SystemClock.uptimeMillis();
        if (bgDirty || now - bgComputedAt > 30_000) updateBackground(now);

        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glUseProgram(bgProg);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bgTex);
        GLES30.glUniform1i(loc(bgProg, "uBg"), 0);
        GLES30.glUniform1f(loc(bgProg, "uK"), bgK);
        GLES30.glUniform1f(loc(bgProg, "uSat"), bgSat);
        GLES30.glBindVertexArray(bgVao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);

        if (waveK <= 0.001f) { GLES30.glBindVertexArray(0); return; }

        spline.write(time, splineData, STEX_W, STEX_H);
        splineBuf.position(0);
        splineBuf.put(splineData).position(0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, splineTex);
        GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, STEX_W, STEX_H, GLES30.GL_RED, GLES30.GL_FLOAT, splineBuf);

        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);
        GLES30.glUseProgram(waveProg);
        GLES30.glUniform1i(loc(waveProg, "uSplineTex"), 0);
        GLES30.glUniform1f(loc(waveProg, "uTime"), time);
        u(waveProg, "flowSpeed", SplinePipeline.FLOW_SPEED);
        u(waveProg, "tension", SplinePipeline.TENSION);
        u(waveProg, "damping", SplinePipeline.DAMPING);
        u(waveProg, "uLength", SplinePipeline.LENGTH);
        u(waveProg, "spacing", SplinePipeline.SPACING);
        u(waveProg, "perturbation", SplinePipeline.PERTURBATION);
        u(waveProg, "perturbationScale", SplinePipeline.PERTURBATION_SCALE);
        u(waveProg, "timeStep", SplinePipeline.TIME_STEP);
        u(waveProg, "waveCosAmp", SplinePipeline.WAVE_COS_AMP);
        u(waveProg, "waveBias", SplinePipeline.WAVE_BIAS);
        u(waveProg, "waveHeightScale", SplinePipeline.WAVE_HEIGHT);
        u(waveProg, "waveSoftClip", SplinePipeline.SOFT_CLIP);
        u(waveProg, "ffdYAmp", FFD_Y_AMP);
        u(waveProg, "ffdZAmp", FFD_Z_AMP);
        u(waveProg, "zDetailScale", Z_DETAIL);
        GLES30.glUniform3f(loc(waveProg, "ffdScale1"), SplinePipeline.FFD1X, FFD1Y, FFD1Z);
        GLES30.glUniform3f(loc(waveProg, "ffdScale2"), SplinePipeline.FFD2X, FFD2Y, FFD2Z);
        GLES30.glUniform3f(loc(waveProg, "ffdOffset"), 0f, SplinePipeline.FFD_OFFSET_Y, 0f);
        u(waveProg, "posY", POS_Y);
        u(waveProg, "tilt", TILT);
        u(waveProg, "thickness", THICKNESS);
        u(waveProg, "cosFrequency", COS_FREQ);
        u(waveProg, "opacity", OPACITY);
        u(waveProg, "brightness", BRIGHTNESS);
        u(waveProg, "fresnelPower", FRESNEL_POWER);
        u(waveProg, "fresnelScale", SplinePipeline.FRESNEL_SCALE);
        u(waveProg, "fill", FILL);
        u(waveProg, "edgeSoft", EDGE_SOFT);
        u(waveProg, "uK", waveK);
        u(waveProg, "uSat", waveSat);
        GLES30.glUniform3f(loc(waveProg, "uTint"), tintR, tintG, tintB);
        GLES30.glBindVertexArray(gridVao);
        GLES30.glDrawElements(GLES30.GL_TRIANGLE_STRIP, gridCount, GLES30.GL_UNSIGNED_SHORT, 0);

        computeWaveLine(time);
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE);
        GLES30.glUseProgram(ptProg);
        float scale = h / 1080f;
        u(ptProg, "uTime", time);
        u(ptProg, "flowSpeed", SplinePipeline.FLOW_SPEED);
        u(ptProg, "ratio", Math.max(1f, Math.min(w / (float) h, 2f)) * 0.375f);
        u(ptProg, "ptSizeBase", PT_SIZE_BASE * scale);
        u(ptProg, "ptSizeVar", PT_SIZE_VAR * scale);
        u(ptProg, "uPosY", PT_POS_Y);
        u(ptProg, "uSpreadY", PT_SPREAD_Y);
        u(ptProg, "uK", waveK);
        GLES30.glUniform1fv(loc(ptProg, "uWaveY"), WAVE_PTS, waveY, 0);
        GLES30.glBindVertexArray(ptVao);
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, PARTICLES);
        GLES30.glBindVertexArray(0);
    }

    /** The wave's centre line (row z = 0), evaluated as the vertex shader does, for the sparkles to ride. */
    private void computeWaveLine(float time) {
        int mid = STEX_H / 2;
        float flow = SplinePipeline.FLOW_SPEED, ts = SplinePipeline.TIME_STEP;
        for (int i = 0; i < WAVE_PTS; i++) {
            float x = i / (float) (WAVE_PTS - 1) * 2 - 1;
            int tx = Math.min(STEX_W - 1, Math.round((x + 1) * 0.5f * (STEX_W - 1)));
            float py = splineData[mid * STEX_W + tx];
            py += (float) Math.sin(x * SplinePipeline.FFD1X + time * flow) * FFD_Y_AMP;
            double base = Math.cos(x * COS_FREQ - time * 0.5 * ts) * SplinePipeline.WAVE_COS_AMP + SplinePipeline.WAVE_BIAS;
            base *= (1 - SplinePipeline.DAMPING);
            base += SplinePipeline.TENSION * Math.sin(x * SplinePipeline.LENGTH + time * flow * ts * 0.25);
            double structured = SplinePipeline.PERTURBATION * SplinePipeline.PERTURBATION_SCALE * (
                    Math.sin((x * SplinePipeline.LENGTH * 6) * SplinePipeline.SPACING * 0.01 + time * flow * ts * 0.7) * 0.5
                            + Math.sin((x * SplinePipeline.LENGTH * 10) * SplinePipeline.SPACING * 0.005 - time * flow * ts * 0.35) * 0.25);
            double total = (base + structured) * SplinePipeline.WAVE_HEIGHT;
            total = SplinePipeline.SOFT_CLIP * Math.tanh(total / SplinePipeline.SOFT_CLIP);
            py -= (float) total;
            waveY[i] = py * THICKNESS + POS_Y + x * TILT;
        }
    }

    // ------------------------------------------------------------------ background colour

    private void updateBackground(long now) {
        bgDirty = false;
        bgComputedAt = now;
        LocalDateTime t = LocalDateTime.now();
        int m = forceOriginal ? -1 : fixedMonth;
        float month = m < 0 ? MonthBg.monthOf(t) : m + 0.5f;
        MonthBg.get(context).compute(month, MonthBg.dayFraction(t), grid16);
        // stretch 16 x 9 smoothly (bilinear between cell centres) to 64 x 36; the GPU filters the rest
        bgPixels.position(0);
        for (int y = 0; y < BG_H; y++) {
            float gy = Math.max(0, Math.min(MonthBg.H - 1, (y + 0.5f) * MonthBg.H / BG_H - 0.5f));
            int y0 = (int) gy, y1 = Math.min(MonthBg.H - 1, y0 + 1);
            float fy = smooth(gy - y0);
            for (int x = 0; x < BG_W; x++) {
                float gx = Math.max(0, Math.min(MonthBg.W - 1, (x + 0.5f) * MonthBg.W / BG_W - 0.5f));
                int x0 = (int) gx, x1 = Math.min(MonthBg.W - 1, x0 + 1);
                float fx = smooth(gx - x0);
                for (int ch = 0; ch < 3; ch++) {
                    float a = grid16[(y0 * MonthBg.W + x0) * 3 + ch], b = grid16[(y0 * MonthBg.W + x1) * 3 + ch];
                    float c = grid16[(y1 * MonthBg.W + x0) * 3 + ch], d = grid16[(y1 * MonthBg.W + x1) * 3 + ch];
                    float v = (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
                    bgPixels.put((byte) Math.round(Math.max(0, Math.min(255, v))));
                }
            }
        }
        bgPixels.position(0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bgTex);
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1);
        GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, BG_W, BG_H, GLES30.GL_RGB, GLES30.GL_UNSIGNED_BYTE, bgPixels);

        // wave tint (MaXMB's "Auto"): the background's brighter end, brightened and mixed toward white
        float[] top = rowMean(0), bottom = rowMean(MonthBg.H - 1);
        float[] hi = luma(top) > luma(bottom) ? top : bottom;
        float r = Math.min(1, hi[0] / 255f * TINT_BOOST), g = Math.min(1, hi[1] / 255f * TINT_BOOST), b = Math.min(1, hi[2] / 255f * TINT_BOOST);
        tintR = r + (1 - r) * TINT_WHITE;
        tintG = g + (1 - g) * TINT_WHITE;
        tintB = b + (1 - b) * TINT_WHITE;
        // icons: the same hue, lighter (the console's "Original" icon colour follows the background)
        float k = 0.62f;
        int ir = Math.round((r + (1 - r) * k) * 255), ig = Math.round((g + (1 - g) * k) * 255), ib = Math.round((b + (1 - b) * k) * 255);
        iconTint = 0xFF000000 | (ir << 16) | (ig << 8) | ib;
    }

    private static float smooth(float t) { return t * t * (3 - 2 * t); }

    private float[] rowMean(int row) {
        float[] m = new float[3];
        for (int x = 0; x < MonthBg.W; x++) for (int c = 0; c < 3; c++) m[c] += grid16[(row * MonthBg.W + x) * 3 + c];
        for (int c = 0; c < 3; c++) m[c] /= MonthBg.W;
        return m;
    }

    private static float luma(float[] c) { return 0.2126f * c[0] + 0.7152f * c[1] + 0.0722f * c[2]; }

    // ------------------------------------------------------------------ geometry

    private int quad(int prog) {
        int[] v = new int[1], b = new int[1];
        GLES30.glGenVertexArrays(1, v, 0);
        GLES30.glBindVertexArray(v[0]);
        GLES30.glGenBuffers(1, b, 0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, b[0]);
        FloatBuffer fb = floats(new float[] {-1, -1, 1, -1, -1, 1, 1, 1});
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, 32, fb, GLES30.GL_STATIC_DRAW);
        int pos = GLES30.glGetAttribLocation(prog, "aPos");
        GLES30.glEnableVertexAttribArray(pos);
        GLES30.glVertexAttribPointer(pos, 2, GLES30.GL_FLOAT, false, 0, 0);
        GLES30.glBindVertexArray(0);
        return v[0];
    }

    private void buildGrid() {
        int strips = GRID - 1, per = GRID * 2;
        float[] verts = new float[strips * per * 2];
        int vi = 0;
        for (int y = 0; y < strips; y++) {
            for (int x = 0; x < GRID; x++) {
                float fx = x / (float) (GRID - 1) * 2 - 1;
                verts[vi++] = fx; verts[vi++] = (y + 1) / (float) (GRID - 1) * 2 - 1;
                verts[vi++] = fx; verts[vi++] = y / (float) (GRID - 1) * 2 - 1;
            }
        }
        short[] idx = new short[strips * (per + 2) - 2];
        int ii = 0, base = 0;
        for (int s = 0; s < strips; s++) {
            if (s > 0) { idx[ii++] = (short) (base - 1); idx[ii++] = (short) base; }
            for (int i = 0; i < per; i++) idx[ii++] = (short) (base + i);
            base += per;
        }
        gridCount = ii;
        int[] v = new int[1], b = new int[2];
        GLES30.glGenVertexArrays(1, v, 0);
        GLES30.glBindVertexArray(v[0]);
        GLES30.glGenBuffers(2, b, 0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, b[0]);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.length * 4, floats(verts), GLES30.GL_STATIC_DRAW);
        int pos = GLES30.glGetAttribLocation(waveProg, "aPos");
        GLES30.glEnableVertexAttribArray(pos);
        GLES30.glVertexAttribPointer(pos, 2, GLES30.GL_FLOAT, false, 8, 0);
        ShortBuffer sb = ByteBuffer.allocateDirect(ii * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
        sb.put(idx, 0, ii).position(0);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, b[1]);
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, ii * 2, sb, GLES30.GL_STATIC_DRAW);
        GLES30.glBindVertexArray(0);
        gridVao = v[0];
    }

    private void buildParticles() {
        Random rnd = new Random(45);
        float[] seeds = new float[PARTICLES * 3];
        for (int i = 0; i < PARTICLES; i++) {
            seeds[i * 3] = rnd.nextFloat();
            seeds[i * 3 + 1] = rnd.nextFloat();
            seeds[i * 3 + 2] = (float) Math.pow(rnd.nextFloat(), 8) + 0.1f;
        }
        int[] v = new int[1], b = new int[1];
        GLES30.glGenVertexArrays(1, v, 0);
        GLES30.glBindVertexArray(v[0]);
        GLES30.glGenBuffers(1, b, 0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, b[0]);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, seeds.length * 4, floats(seeds), GLES30.GL_STATIC_DRAW);
        int seed = GLES30.glGetAttribLocation(ptProg, "aSeed");
        GLES30.glEnableVertexAttribArray(seed);
        GLES30.glVertexAttribPointer(seed, 3, GLES30.GL_FLOAT, false, 0, 0);
        GLES30.glBindVertexArray(0);
        ptVao = v[0];
    }

    // ------------------------------------------------------------------ helpers

    private static FloatBuffer floats(float[] a) {
        FloatBuffer fb = ByteBuffer.allocateDirect(a.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(a).position(0);
        return fb;
    }

    /** Uniform locations, looked up once per program (GL thread only). */
    private final android.util.SparseArray<java.util.HashMap<String, Integer>> locs = new android.util.SparseArray<>();

    private int loc(int prog, String name) {
        java.util.HashMap<String, Integer> m = locs.get(prog);
        if (m == null) { m = new java.util.HashMap<>(); locs.put(prog, m); }
        Integer l = m.get(name);
        if (l == null) { l = GLES30.glGetUniformLocation(prog, name); m.put(name, l); }
        return l;
    }

    private void u(int prog, String name, float v) { GLES30.glUniform1f(loc(prog, name), v); }

    private static int compile(int type, String src) {
        int s = GLES30.glCreateShader(type);
        GLES30.glShaderSource(s, src);
        GLES30.glCompileShader(s);
        int[] ok = new int[1];
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES30.glGetShaderInfoLog(s);
            GLES30.glDeleteShader(s);
            throw new IllegalStateException("shader: " + log);
        }
        return s;
    }

    private static int link(String vs, String fs) {
        int p = GLES30.glCreateProgram();
        int v = compile(GLES30.GL_VERTEX_SHADER, vs), f = compile(GLES30.GL_FRAGMENT_SHADER, fs);
        GLES30.glAttachShader(p, v);
        GLES30.glAttachShader(p, f);
        GLES30.glLinkProgram(p);
        GLES30.glDeleteShader(v);
        GLES30.glDeleteShader(f);
        int[] ok = new int[1];
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES30.glGetProgramInfoLog(p);
            Log.e(TAG, "link failed: " + log);
            throw new IllegalStateException("link: " + log);
        }
        return p;
    }
}
