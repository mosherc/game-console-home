package com.oso.gameconsolehome.themes.n64;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

import com.oso.gameconsolehome.core.Tween;

import java.util.List;

/**
 * 2D Canvas overlay for the Nintendo 64 theme using authentic Super Mario 64 typefaces:
 * - {@code UltraMario66.ttf} for chunky tilted HUD words ("PAUSE", "START", counters, "64")
 * - {@code Kingdom_Hand.otf} for tall narrow SM64 pause menu & dialog box lettering
 * Renders boot wordmarks, the Mario Head title screen with gloved hand & live stretch prompts,
 * Peach's Castle HUD with Lakitu camera icon and remote key hints, and both authentic SM64 Pause
 * Menu layouts (floating Course-style main pause + compact centered Castle-style translucent box).
 */
final class N64OverlayView extends View {
    final Tween curtain = new Tween();

    static final int MENU_STYLE_COURSE = 0;      // Floating white SM64 options over 3D castle (SM64_Pause_Course.png)
    static final int MENU_STYLE_CASTLE_BOX = 1;  // Compact centered translucent-black box with ▲/▼ outside (SM64_Pause_Castle.png)

    static final class MenuRow {
        final String title;
        final String detail;
        final boolean starred;
        final int tag;

        MenuRow(String title, String detail, boolean starred, int tag) {
            this.title = title;
            this.detail = detail;
            this.starred = starred;
            this.tag = tag;
        }
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dlgTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bootTxt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path starPath = new Path();
    private final Path irisPath = new Path();
    private final Path triPath = new Path();
    private final RectF rf = new RectF();

    // Stage state
    private int stage = N64WorldView.STAGE_WORLD;
    private float bootElapsed;

    // Mario Head title screen state
    private float handX = 0.02f, handY = -0.02f;
    private boolean handGrabbing, handOverFace, handOverStart;
    private float headTime;

    // World HUD state
    private int appCount, watchNextCount;
    private boolean closeCameraMode;
    private String focusTitle, focusBadge, focusWing, focusHint;
    private float irisOpen = 1f;
    private float whiteFlash = 0f;
    private String toastText;
    private long toastUntilMs;

    // Authentic SM64 Pause Menu state
    private boolean menuOpen;
    private int menuStyle = MENU_STYLE_COURSE;
    private String menuTitle = "PAUSE";
    private String menuHeaderLine;
    private String menuSubLine;
    private boolean menuHasTabs;
    private String menuFooter;
    private List<MenuRow> menuRows;
    private int menuSel;

    N64OverlayView(Context ctx) {
        super(ctx);
        Typeface hud = N64Fonts.hud(ctx);
        Typeface dlg = N64Fonts.dialog(ctx);

        hudTxt.setTypeface(hud);
        hudStroke.setTypeface(hud);
        hudStroke.setStyle(Paint.Style.STROKE);
        hudStroke.setStrokeJoin(Paint.Join.ROUND);

        dlgTxt.setTypeface(dlg);
        bootTxt.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    void setStage(int s) {
        stage = s;
        invalidate();
    }

    void setBootProgress(float elapsed) {
        bootElapsed = elapsed;
        invalidate();
    }

    void setHeadState(float hx, float hy, boolean grabbing, boolean overFace,
            boolean overStart, float iris, float tSec) {
        handX = hx;
        handY = hy;
        handGrabbing = grabbing;
        handOverFace = overFace;
        handOverStart = overStart;
        irisOpen = iris;
        headTime = tSec;
        whiteFlash = 0f;
        invalidate();
    }

    void setCounts(int apps, int watchNext) {
        appCount = apps;
        watchNextCount = watchNext;
        invalidate();
    }

    void setCloseCameraMode(boolean close) {
        closeCameraMode = close;
        invalidate();
    }

    void setWorldState(String title, String badge, String wing, String hint,
            float iris, float flash) {
        focusTitle = title;
        focusBadge = badge;
        focusWing = wing;
        focusHint = hint;
        irisOpen = iris;
        whiteFlash = flash;
        invalidate();
    }

    void showBanner(String msg) {
        toastText = msg;
        toastUntilMs = System.currentTimeMillis() + 2600;
        invalidate();
    }

    void setMenu(boolean open, int style, String title, String headerLine, String subLine,
            boolean hasTabs, String footer, List<MenuRow> rows, int sel) {
        menuOpen = open;
        menuStyle = style;
        menuTitle = title;
        menuHeaderLine = headerLine;
        menuSubLine = subLine;
        menuHasTabs = hasTabs;
        menuFooter = footer;
        menuRows = rows;
        menuSel = sel;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (stage == N64WorldView.STAGE_BOOT) {
            drawBootOverlay(c, w, h);
        } else if (stage == N64WorldView.STAGE_MARIO_HEAD) {
            drawMarioHeadOverlay(c, w, h);
            drawTransitions(c, w, h);
        } else {
            drawCastleHud(c, w, h);
            if (menuOpen) drawSm64PauseMenu(c, w, h);
            drawTransitions(c, w, h);
        }

        if (toastText != null) {
            long rem = toastUntilMs - System.currentTimeMillis();
            if (rem > 0) {
                drawToast(c, w, h, toastText, Math.min(1f, rem / 350f));
                postInvalidateDelayed(60);
            } else {
                toastText = null;
            }
        }

        boolean moving = curtain.step(SystemClock.uptimeMillis());
        if (curtain.value > 0.005f) {
            p.setColor(Color.argb(Math.round(Math.min(1f, curtain.value) * 255), 0, 0, 0));
            c.drawRect(0, 0, w, h, p);
        }
        if (moving) postInvalidateOnAnimation();
    }

    // ---------------------------------------------------------------- Stage 1: Boot Logos

    private void drawBootOverlay(Canvas c, int w, int h) {
        float sc = h / 1080f;
        if (bootElapsed < 3.30f) {
            float t = bootElapsed;
            // Exact fade-in / hold / fade-out envelope synced with the 3D spinning N64 "N" (z_title.c)
            float a = t < 1.15f ? (t / 1.15f)
                    : t > 2.25f ? Math.max(0f, (3.30f - t) / 1.05f)
                    : 1f;
            if (a > 0.01f) {
                int alpha = Math.round(a * 255);
                // Placed cleanly right beside the spinning 3D "N" (matching z_title.c x=97..289, y=94..126)
                float leftX = w * 0.405f;
                float midY = h * 0.535f;
                bootTxt.setTextSize(92f * sc);
                bootTxt.setLetterSpacing(0.08f);
                bootTxt.setTextAlign(Paint.Align.LEFT);

                // Animated scrolling electric-cyan/cobalt sheen (z_title.c PrimColor 170,255,255 + EnvColor 0,0,255)
                float shift = (t * 420f * sc) % (520f * sc);
                LinearGradient sheen = new LinearGradient(
                        leftX - 260f * sc + shift, midY - 80f * sc,
                        leftX + 260f * sc + shift, midY + 40f * sc,
                        new int[] {0xFF0028E8, 0xFF3890FF, 0xFFAAFFFF, 0xFF2870FF, 0xFF0020D8},
                        new float[] {0f, 0.28f, 0.50f, 0.72f, 1f},
                        Shader.TileMode.REPEAT);

                // Soft cobalt-blue energy glow behind "NINTENDO 64"
                bootTxt.setShader(null);
                bootTxt.setColor(Color.argb(Math.round(a * 110), 0, 56, 255));
                c.drawText("NINTENDO 64", leftX + 4f * sc, midY + 5f * sc, bootTxt);
                c.drawText("NINTENDO 64", leftX - 3f * sc, midY - 2f * sc, bootTxt);

                // Shimmering cyan-blue foreground lettering
                bootTxt.setShader(sheen);
                bootTxt.setAlpha(alpha);
                c.drawText("NINTENDO 64", leftX, midY, bootTxt);
                bootTxt.setShader(null);
                bootTxt.setAlpha(255);

                // Small ® mark beside "64"
                float wordW = bootTxt.measureText("NINTENDO 64");
                bootTxt.setTextSize(28f * sc);
                bootTxt.setLetterSpacing(0f);
                bootTxt.setColor(Color.argb(alpha, 130, 215, 255));
                c.drawText("®", leftX + wordW + 4f * sc, midY - 46f * sc, bootTxt);
            }
        } else {
            float t = bootElapsed - 3.30f;
            float a = Math.min(1f, t / 0.30f);
            if (bootElapsed > 5.00f) a *= Math.max(0f, (5.45f - bootElapsed) / 0.45f);
            int alpha = Math.round(a * 255);
            drawHudText(c, "64", w * 0.5f, h * 0.77f, 114f * sc,
                    Color.argb(alpha, 255, 224, 48), Color.argb(alpha, 24, 24, 36), Paint.Align.CENTER);
            drawDialogText(c, "©1996 NINTENDO", w * 0.5f, h * 0.88f, 38f * sc,
                    Color.argb(alpha, 120, 228, 255), Paint.Align.CENTER);
            if (bootElapsed > 5.00f) {
                float fadeOut = Math.min(1f, (bootElapsed - 5.00f) / 0.45f);
                p.setColor(Color.argb(Math.round(fadeOut * 255), 0, 0, 0));
                c.drawRect(0, 0, w, h, p);
            }
        }
    }

    // ---------------------------------------------------------------- Stage 2: Draggy Mario Head

    private void drawMarioHeadOverlay(Canvas c, int w, int h) {
        float sc = h / 1080f;

        // Authentic SM64 bottom-left multicolor "START" in UltraMario66 (from SM64_IntroScreen_PAL.png)
        int[] startCols = {0xFF2AE828, 0xFFFF58C4, 0xFFFF9A18, 0xFF28B8FF, 0xFFFF58C4};
        float startCx = w * 0.16f;
        float startY = h * 0.87f;
        float pulse = handOverStart ? 1.10f : (0.95f + 0.05f * (float) Math.sin(headTime * 5.0));
        c.save();
        c.scale(pulse, pulse, startCx, startY - 24f * sc);
        drawSm64Word(c, "START", startCx, startY, 72f * sc, startCols);
        c.restore();
        if (handOverStart) {
            drawWhiteTriangle(c, startCx - 148f * sc, startY - 26f * sc, 16f * sc, 1);
        }

        // Unmistakable bottom remote-hint strip in Kingdom Hand
        String bottomHint = handGrabbing
                ? "ARROWS: STRETCH MARIO!   •   OK: LET GO (BOING!)   •   BACK: ENTER CASTLE"
                : "ARROWS: MOVE HAND   •   OK ON FACE: GRAB & STRETCH   •   START / BACK: ENTER CASTLE";
        drawHintBar(c, w, h, bottomHint, sc);

        // White gloved Mario hand cursor + live contextual tag right beside the glove!
        float cx = (handX * 0.5f + 0.5f) * w;
        float cy = (0.5f - handY * 0.5f) * h;
        drawMarioGlove(c, cx, cy, 40f * sc, handGrabbing);

        String tag = handGrabbing ? "ARROWS: STRETCH   •   OK: LET GO"
                : handOverStart ? "OK: ENTER CASTLE"
                : handOverFace ? "OK: GRAB FACE"
                : null;
        if (tag != null) {
            dlgTxt.setTextSize(28f * sc);
            float tw = dlgTxt.measureText(tag) + 34f * sc;
            float th = 42f * sc;
            float bx = cx + 48f * sc;
            if (bx + tw > w - 32f * sc) bx = cx - 48f * sc - tw;
            float by = Math.max(24f * sc, Math.min(h - 110f * sc, cy - th * 0.5f));
            p.setColor(handGrabbing ? 0xCC164A1E : 0xB8000000);
            c.drawRect(bx, by, bx + tw, by + th, p);
            drawDialogText(c, tag, bx + tw * 0.5f, by + th * 0.72f, 28f * sc,
                    handGrabbing ? 0xFFFFEE66 : 0xFFFFFFFF, Paint.Align.CENTER);
        }
    }

    /** Draws Mario's iconic white gloved hand cursor (open hand or closed pinching fist). */
    private void drawMarioGlove(Canvas c, float x, float y, float r, boolean grabbing) {
        c.save();
        c.translate(x, y);
        if (grabbing) c.scale(0.92f, 0.92f);

        p.setColor(0x66000000);
        c.drawCircle(5f, 7f, r * 0.88f, p);

        stroke.setColor(0xFF181822);
        stroke.setStrokeWidth(Math.max(3f, r * 0.13f));

        if (grabbing) {
            p.setColor(0xFFFFFFFF);
            rf.set(-r * 0.72f, -r * 0.62f, r * 0.72f, r * 0.72f);
            c.drawRoundRect(rf, r * 0.42f, r * 0.42f, p);
            c.drawRoundRect(rf, r * 0.42f, r * 0.42f, stroke);
            for (int i = -1; i <= 1; i++) {
                float fx = i * r * 0.34f;
                c.drawCircle(fx, -r * 0.34f, r * 0.24f, p);
                c.drawCircle(fx, -r * 0.34f, r * 0.24f, stroke);
            }
            rf.set(-r * 0.58f, -r * 0.10f, r * 0.34f, r * 0.42f);
            c.drawRoundRect(rf, r * 0.22f, r * 0.22f, p);
            c.drawRoundRect(rf, r * 0.22f, r * 0.22f, stroke);
        } else {
            p.setColor(0xFFFFFFFF);
            float[] fx = {-r * 0.44f, -r * 0.14f, r * 0.16f, r * 0.45f};
            float[] fy = {-r * 0.72f, -r * 0.92f, -r * 0.88f, -r * 0.64f};
            for (int i = 0; i < 4; i++) {
                rf.set(fx[i] - r * 0.17f, fy[i], fx[i] + r * 0.17f, r * 0.12f);
                c.drawRoundRect(rf, r * 0.16f, r * 0.16f, p);
                c.drawRoundRect(rf, r * 0.16f, r * 0.16f, stroke);
            }
            c.save();
            c.rotate(-36f, -r * 0.55f, r * 0.10f);
            rf.set(-r * 0.94f, -r * 0.14f, -r * 0.32f, r * 0.26f);
            c.drawRoundRect(rf, r * 0.18f, r * 0.18f, p);
            c.drawRoundRect(rf, r * 0.18f, r * 0.18f, stroke);
            c.restore();

            rf.set(-r * 0.62f, -r * 0.22f, r * 0.62f, r * 0.78f);
            c.drawRoundRect(rf, r * 0.36f, r * 0.36f, p);
            c.drawRoundRect(rf, r * 0.36f, r * 0.36f, stroke);

            stroke.setStrokeWidth(Math.max(2f, r * 0.08f));
            c.drawLine(-r * 0.20f, r * 0.05f, -r * 0.26f, r * 0.42f, stroke);
            c.drawLine(0f, r * 0.02f, 0f, r * 0.44f, stroke);
            c.drawLine(r * 0.20f, r * 0.05f, r * 0.26f, r * 0.42f, stroke);
        }
        c.restore();
    }

    // ---------------------------------------------------------------- Stage 3: Peach's Castle HUD

    private void drawCastleHud(Canvas c, int w, int h) {
        float sc = h / 1080f;
        float padX = 64f * sc;
        float topY = 86f * sc;

        // Top-left: Mario Cap badge + SM64 HUD "x" + warm orange-gold app count (UltraMario66)
        drawCapBadge(c, padX + 26f * sc, topY - 18f * sc, 26f * sc);
        drawHudText(c, "X", padX + 64f * sc, topY - 2f * sc, 42f * sc, 0xFFB8C4E8, 0xE0141828, Paint.Align.LEFT);
        drawHudText(c, String.valueOf(appCount), padX + 108f * sc, topY, 50f * sc,
                0xFFFFA818, 0xE0581800, Paint.Align.LEFT);

        // Top-right: Golden Power Star + warm orange-gold count (UltraMario66)
        float starRight = w - padX;
        int starVal = watchNextCount > 0 ? watchNextCount : appCount;
        String starStr = String.valueOf(starVal);
        drawHudText(c, starStr, starRight, topY, 50f * sc,
                0xFFFFA818, 0xE0581800, Paint.Align.RIGHT);
        hudTxt.setTextSize(50f * sc);
        float numW = hudTxt.measureText(starStr);
        drawStarIcon(c, starRight - numW - 38f * sc, topY - 19f * sc, 26f * sc, 0xFFFFD428);

        // Bottom-right Lakitu / Mario camera icon (always visible, just like SM64!)
        drawCameraBadge(c, w - padX - 42f * sc, h - 78f * sc, 28f * sc, closeCameraMode);

        // Unpaused world controls & painting dialog plaque
        if (!menuOpen) {
            if (focusTitle != null) {
                float pw = Math.min(w * 0.50f, 680f * sc);
                float ph = 122f * sc;
                float px = (w - pw) * 0.5f;
                float py = h - ph - 82f * sc;

                p.setColor(0x94000000);
                c.drawRect(px, py, px + pw, py + ph, p);

                String meta = (focusBadge != null ? focusBadge : "")
                        + (focusWing != null && !focusWing.isEmpty() ? "  •  " + focusWing : "");
                if (!meta.isEmpty()) {
                    drawDialogText(c, meta.toUpperCase(), w * 0.5f, py + 32f * sc, 26f * sc,
                            0xFFFFE44C, Paint.Align.CENTER);
                }
                drawDialogText(c, focusTitle.toUpperCase(), w * 0.5f, py + 76f * sc, 44f * sc,
                        0xFFFFFFFF, Paint.Align.CENTER);
                if (focusHint != null) {
                    drawDialogText(c, focusHint.toUpperCase(), w * 0.5f, py + 109f * sc, 25f * sc,
                            0xFFE6ECFF, Paint.Align.CENTER);
                }
            }
            drawHintBar(c, w, h, "D-PAD: WALK   •   OK: JUMP   •   BACK / MENU: PAUSE", sc);
        }
    }

    // ---------------------------------------------------------------- Authentic SM64 Pause Menu

    private void drawSm64PauseMenu(Canvas c, int w, int h) {
        float sc = h / 1080f;
        // Authentic SM64 shade_screen() from ingame_menu.c: gentle full-screen dark tint so
        // white Kingdom Hand text pops crisply over even the brightest castle wall or painting.
        p.setColor(0x6E000000);
        c.drawRect(0, 0, w, h, p);

        int[] pauseCols = {0xFFFFE21C, 0xFFFF4618, 0xFF9EA8FF, 0xFF2CE228, 0xFFFF58C0};

        if (menuStyle == MENU_STYLE_COURSE) {
            // Modeled directly on SM64_Pause_Course.png:
            // Floating crisp white Kingdom Hand text right over the unfaded 3D Peach's Castle,
            // with chunky multicolor PAUSE header above and pure white ▶ cursor!
            float headerY = h * 0.21f;
            drawSm64Word(c, menuTitle != null ? menuTitle : "PAUSE", w * 0.5f, headerY, 82f * sc, pauseCols);

            float textLeft = w * 0.33f;
            float y = headerY + 70f * sc;
            if (menuHeaderLine != null && !menuHeaderLine.isEmpty()) {
                drawDialogText(c, menuHeaderLine.toUpperCase(), textLeft, y, 42f * sc, 0xFFFFFFFF, Paint.Align.LEFT);
                y += 46f * sc;
            }
            if (menuSubLine != null && !menuSubLine.isEmpty()) {
                drawStarIcon(c, textLeft + 14f * sc, y - 13f * sc, 15f * sc, 0xFFFFFFFF);
                drawDialogText(c, menuSubLine.toUpperCase(), textLeft + 44f * sc, y, 36f * sc, 0xFFFFFFFF, Paint.Align.LEFT);
                y += 66f * sc;
            } else {
                y += 28f * sc;
            }

            if (menuRows != null) {
                float optLeft = w * 0.37f;
                float rowH = 56f * sc;
                for (int i = 0; i < menuRows.size(); i++) {
                    MenuRow row = menuRows.get(i);
                    boolean sel = (i == menuSel);
                    if (sel) {
                        drawWhiteTriangle(c, optLeft - 32f * sc, y - 13f * sc, 16f * sc, 1);
                    }
                    String line = row.title.toUpperCase();
                    if (row.detail != null && !row.detail.isEmpty()) {
                        line = line + "   " + row.detail.toUpperCase();
                    }
                    drawDialogText(c, line, optLeft, y, 42f * sc,
                            sel ? 0xFFFFFFFF : 0xFFE6E6E6, Paint.Align.LEFT);
                    y += rowH;
                }
            }
        } else {
            // Modeled directly on SM64_Pause_Castle.png:
            // Multicolor PAUSE above a COMPACT centered translucent-black box (max 5 rows)
            // with pure white ▲ and ▼ triangles hovering OUTSIDE the top and bottom edges!
            float headerY = h * 0.26f;
            drawSm64Word(c, menuTitle != null ? menuTitle : "PAUSE", w * 0.5f, headerY, 82f * sc, pauseCols);

            float rowH = 58f * sc;
            int total = menuRows == null ? 0 : menuRows.size();
            int visible = Math.min(5, Math.max(1, total));
            boolean hasHead = menuHeaderLine != null && !menuHeaderLine.isEmpty();
            float headPad = hasHead ? 68f * sc : 22f * sc;
            float boxH = headPad + visible * rowH + 26f * sc;
            float boxW = Math.min(w * 0.52f, 700f * sc);
            float boxX = (w - boxW) * 0.5f;
            float boxTop = headerY + 58f * sc;
            float boxBot = boxTop + boxH;

            p.setColor(0x88000000);
            c.drawRect(boxX, boxTop, boxX + boxW, boxBot, p);

            float listTop = boxTop + 20f * sc;
            if (hasHead) {
                float ty = boxTop + 48f * sc;
                drawDialogText(c, menuHeaderLine.toUpperCase(), w * 0.5f, ty, 38f * sc,
                        0xFFFFFFFF, Paint.Align.CENTER);
                if (menuHasTabs) {
                    float dx = Math.min(boxW * 0.34f, 210f * sc);
                    drawWhiteTriangle(c, w * 0.5f - dx, ty - 12f * sc, 13f * sc, -1);
                    drawWhiteTriangle(c, w * 0.5f + dx, ty - 12f * sc, 13f * sc, 1);
                }
                listTop = boxTop + headPad;
            }

            if (total == 0) {
                drawDialogText(c, "NONE", w * 0.5f, listTop + 36f * sc, 36f * sc,
                        0xFFE0E0E0, Paint.Align.CENTER);
            } else {
                int start = Math.max(0, Math.min(menuSel - visible / 2, total - visible));
                int end = Math.min(total, start + visible);

                // Authentic white ▲ / ▼ triangles OUTSIDE the translucent box (SM64_Pause_Castle.png)
                if (start > 0) drawWhiteTriangleVertical(c, w * 0.5f, boxTop - 22f * sc, 15f * sc, -1);
                if (end < total) drawWhiteTriangleVertical(c, w * 0.5f, boxBot + 22f * sc, 15f * sc, 1);

                for (int i = start; i < end; i++) {
                    MenuRow row = menuRows.get(i);
                    float ry = listTop + (i - start) * rowH;
                    boolean sel = (i == menuSel);
                    if (sel) {
                        drawWhiteTriangle(c, boxX + 38f * sc, ry + rowH * 0.48f, 15f * sc, 1);
                    }
                    float textY = ry + rowH * 0.68f;
                    float textX = boxX + 70f * sc;
                    if (row.starred) {
                        drawStarIcon(c, textX + 10f * sc, ry + rowH * 0.48f, 13f * sc, 0xFFFFFFFF);
                        textX += 32f * sc;
                    }
                    drawDialogText(c, trim(row.title.toUpperCase(), 26), textX, textY, 38f * sc,
                            sel ? 0xFFFFFFFF : 0xFFDADADA, Paint.Align.LEFT);
                    if (row.detail != null && !row.detail.isEmpty()) {
                        drawDialogText(c, row.detail.toUpperCase(), boxX + boxW - 28f * sc, textY, 30f * sc,
                                sel ? 0xFFFFE44C : 0xFFC2C2C2, Paint.Align.RIGHT);
                    }
                }
            }
        }

        if (menuFooter != null && !menuFooter.isEmpty()) {
            drawHintBar(c, w, h, menuFooter, sc);
        }
    }

    // ---------------------------------------------------------------- Star Iris & Painting Flash

    private void drawTransitions(Canvas c, int w, int h) {
        if (whiteFlash > 0.01f) {
            p.setColor(Color.argb(Math.round(Math.min(1f, whiteFlash) * 255), 255, 255, 255));
            c.drawRect(0, 0, w, h, p);
        }
        if (irisOpen < 0.995f) {
            float maxR = (float) Math.hypot(w, h) * 0.85f;
            float r = maxR * irisOpen;
            irisPath.reset();
            irisPath.setFillType(Path.FillType.EVEN_ODD);
            irisPath.addRect(0, 0, w, h, Path.Direction.CW);
            if (r > 2f) {
                buildStar(starPath, w * 0.5f, h * 0.5f, r, r * 0.44f);
                irisPath.addPath(starPath);
            }
            p.setColor(0xFF000000);
            c.drawPath(irisPath, p);
        }
    }

    // ---------------------------------------------------------------- Drawing Primitives

    private void drawHintBar(Canvas c, int w, int h, String text, float sc) {
        dlgTxt.setTextSize(26f * sc);
        float tw = dlgTxt.measureText(text) + 46f * sc;
        float bh = 40f * sc;
        float bx = (w - tw) * 0.5f;
        float by = h - bh - 18f * sc;
        p.setColor(0x88000000);
        c.drawRect(bx, by, bx + tw, by + bh, p);
        drawDialogText(c, text, w * 0.5f, by + bh * 0.72f, 26f * sc, 0xFFF2F6FF, Paint.Align.CENTER);
    }

    private void drawToast(Canvas c, int w, int h, String text, float alpha) {
        float sc = h / 1080f;
        int a = Math.round(alpha * 255);
        String up = text.toUpperCase();
        dlgTxt.setTextSize(32f * sc);
        float tw = dlgTxt.measureText(up) + 64f * sc;
        float th = 54f * sc;
        float x = (w - tw) * 0.5f;
        float y = 108f * sc;
        p.setColor(Color.argb(Math.round(alpha * 195), 0, 0, 0));
        c.drawRect(x, y, x + tw, y + th, p);
        dlgTxt.setTextAlign(Paint.Align.CENTER);
        dlgTxt.setColor(Color.argb(a, 0, 0, 0));
        c.drawText(up, w * 0.5f + 2f, y + th * 0.70f + 2f, dlgTxt);
        dlgTxt.setColor(Color.argb(a, 255, 240, 128));
        c.drawText(up, w * 0.5f, y + th * 0.70f, dlgTxt);
    }

    /** Authentic tall narrow SM64 dialog / pause menu lettering (Kingdom Hand) with crisp drop shadow. */
    private void drawDialogText(Canvas c, String s, float x, float y, float size, int color, Paint.Align align) {
        dlgTxt.setTextAlign(align);
        dlgTxt.setTextSize(size);
        int a = Color.alpha(color);
        dlgTxt.setColor(Color.argb(Math.round(a * 0.92f), 0, 0, 0));
        c.drawText(s, x + 3f, y + 3f, dlgTxt);
        dlgTxt.setColor(color);
        c.drawText(s, x, y, dlgTxt);
    }

    /** Chunky SM64 HUD font (UltraMario66) with bold outline and drop shadow. */
    private void drawHudText(Canvas c, String s, float x, float y, float size,
            int fill, int outline, Paint.Align align) {
        hudStroke.setTextAlign(align);
        hudStroke.setTextSize(size);
        hudStroke.setStrokeWidth(size * 0.14f);
        hudStroke.setColor(outline);
        c.drawText(s, x + size * 0.04f, y + size * 0.05f, hudStroke);
        c.drawText(s, x, y, hudStroke);

        hudTxt.setTextAlign(align);
        hudTxt.setTextSize(size);
        hudTxt.setColor(fill);
        c.drawText(s, x, y, hudTxt);
    }

    /** Draws a chunky, playfully tilted multicolor SM64 word ("PAUSE" or "START") in UltraMario66. */
    private void drawSm64Word(Canvas c, String text, float cx, float y, float size, int[] cols) {
        hudTxt.setTextSize(size);
        hudTxt.setLetterSpacing(0.06f);
        float total = hudTxt.measureText(text);
        float x = cx - total * 0.5f;
        hudStroke.setTextAlign(Paint.Align.LEFT);
        hudStroke.setTextSize(size);
        hudStroke.setStrokeWidth(size * 0.14f);
        hudTxt.setTextAlign(Paint.Align.LEFT);
        float[] tilts = {-6f, 4f, -4f, 5f, -5f, 3f, -4f};
        for (int i = 0; i < text.length(); i++) {
            String ch = text.substring(i, i + 1);
            float cw = hudTxt.measureText(ch);
            c.save();
            c.rotate(tilts[i % tilts.length], x + cw * 0.5f, y - size * 0.35f);
            hudStroke.setColor(0xE0080A14);
            c.drawText(ch, x + size * 0.05f, y + size * 0.07f, hudStroke);
            hudStroke.setColor(0xEEFFFFFF);
            c.drawText(ch, x - size * 0.02f, y - size * 0.03f, hudStroke);
            hudTxt.setColor(cols[i % cols.length]);
            c.drawText(ch, x, y, hudTxt);
            c.restore();
            x += cw;
        }
        hudTxt.setLetterSpacing(0f);
    }

    private void drawCapBadge(Canvas c, float cx, float cy, float r) {
        p.setColor(0xFFD81E1E);
        c.drawCircle(cx, cy, r, p);
        stroke.setColor(0xFF180808);
        stroke.setStrokeWidth(3f);
        c.drawCircle(cx, cy, r, stroke);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx, cy, r * 0.58f, p);
        hudTxt.setTextAlign(Paint.Align.CENTER);
        hudTxt.setTextSize(r * 0.90f);
        hudTxt.setColor(0xFFD81E1E);
        c.drawText("M", cx, cy + r * 0.34f, hudTxt);
    }

    /** Draws the iconic bottom-right SM64 camera + Lakitu/Mario badge from SM64_Pause_Castle.png. */
    private void drawCameraBadge(Canvas c, float cx, float cy, float r, boolean marioCam) {
        // Movie camera icon (left)
        float camX = cx - r * 1.15f;
        p.setColor(0xDD1A1E2A);
        rf.set(camX - r * 0.65f, cy - r * 0.35f, camX + r * 0.45f, cy + r * 0.45f);
        c.drawRoundRect(rf, r * 0.16f, r * 0.16f, p);
        // Twin film reels on top
        c.drawCircle(camX - r * 0.35f, cy - r * 0.55f, r * 0.28f, p);
        c.drawCircle(camX + r * 0.15f, cy - r * 0.55f, r * 0.28f, p);
        p.setColor(0xFFD4DCF0);
        c.drawCircle(camX - r * 0.35f, cy - r * 0.55f, r * 0.11f, p);
        c.drawCircle(camX + r * 0.15f, cy - r * 0.55f, r * 0.11f, p);
        // Lens cone
        triPath.reset();
        triPath.moveTo(camX + r * 0.42f, cy + r * 0.05f);
        triPath.lineTo(camX + r * 0.82f, cy - r * 0.28f);
        triPath.lineTo(camX + r * 0.82f, cy + r * 0.38f);
        triPath.close();
        p.setColor(0xDD1A1E2A);
        c.drawPath(triPath, p);

        // Right icon: Mario cap (up-close camera) or Lakitu (normal camera)
        float headX = cx + r * 0.65f;
        if (marioCam) {
            drawCapBadge(c, headX, cy, r * 0.72f);
        } else {
            // Lakitu face (golden yellow head + thick black goggles + cute white lens shine)
            p.setColor(0xFFF6B418);
            c.drawCircle(headX, cy, r * 0.72f, p);
            stroke.setColor(0xFF181410);
            stroke.setStrokeWidth(2.6f);
            c.drawCircle(headX, cy, r * 0.72f, stroke);
            // Goggle frames
            p.setColor(0xFF181410);
            c.drawCircle(headX - r * 0.25f, cy - r * 0.08f, r * 0.28f, p);
            c.drawCircle(headX + r * 0.25f, cy - r * 0.08f, r * 0.28f, p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(headX - r * 0.25f, cy - r * 0.08f, r * 0.16f, p);
            c.drawCircle(headX + r * 0.25f, cy - r * 0.08f, r * 0.16f, p);
            p.setColor(0xFF101018);
            c.drawCircle(headX - r * 0.22f, cy - r * 0.08f, r * 0.08f, p);
            c.drawCircle(headX + r * 0.28f, cy - r * 0.08f, r * 0.08f, p);
        }
    }

    private void drawStarIcon(Canvas c, float cx, float cy, float r, int color) {
        buildStar(starPath, cx, cy, r, r * 0.46f);
        p.setColor(color);
        c.drawPath(starPath, p);
        stroke.setColor(0xCC5A3600);
        stroke.setStrokeWidth(2.2f);
        c.drawPath(starPath, stroke);
    }

    private void drawWhiteTriangle(Canvas c, float cx, float cy, float r, int dir) {
        triPath.reset();
        triPath.moveTo(cx - dir * r * 0.55f, cy - r * 0.85f);
        triPath.lineTo(cx + dir * r * 0.85f, cy);
        triPath.lineTo(cx - dir * r * 0.55f, cy + r * 0.85f);
        triPath.close();
        p.setColor(0xBB000000);
        c.save(); c.translate(2.5f, 2.5f); c.drawPath(triPath, p); c.restore();
        p.setColor(0xFFFFFFFF);
        c.drawPath(triPath, p);
    }

    private void drawWhiteTriangleVertical(Canvas c, float cx, float cy, float r, int dir) {
        triPath.reset();
        triPath.moveTo(cx - r, cy - dir * r * 0.5f);
        triPath.lineTo(cx + r, cy - dir * r * 0.5f);
        triPath.lineTo(cx, cy + dir * r * 0.7f);
        triPath.close();
        p.setColor(0xBB000000);
        c.save(); c.translate(2f, 2f); c.drawPath(triPath, p); c.restore();
        p.setColor(0xFFFFFFFF);
        c.drawPath(triPath, p);
    }

    private static void buildStar(Path out, float cx, float cy, float rOuter, float rInner) {
        out.reset();
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2.0 + i * Math.PI / 5.0;
            float r = (i % 2 == 0) ? rOuter : rInner;
            float x = cx + (float) Math.cos(ang) * r;
            float y = cy + (float) Math.sin(ang) * r;
            if (i == 0) out.moveTo(x, y); else out.lineTo(x, y);
        }
        out.close();
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
