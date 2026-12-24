package com.oso.gameconsolehome.themes.nxe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.Colours;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.xbox.Banners;
import com.oso.gameconsolehome.xbox.Gamer;
import com.oso.gameconsolehome.xbox.XboxNotice;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The New Xbox Experience (2008): channels listed down the left, the current one's panes receding to the
 * right in perspective, the avatar standing among them. Up and down change channel, left and right move
 * along its panes. Measured on a capture card recording of dashboard 2.0.7371, in a 1280 x 720 space.
 */
final class NxeView extends View {
    interface Listener {
        void onPane();

        void onChannel();

        void onSelect(Pane p);

        void onBack();

        void onOptions(Pane p);

        void onNotify();

        /** Each frame: where the live avatar should stand (view pixels), and its alpha. */
        void onAvatar(float alpha, float x, float y, float w, float h);
    }

    static final float W = 1280, H = 720;
    /** The front pane, and how far the next channel's row sits below this one's. */
    private static final float PANE_X = 96, PANE_W = 420, PANE_H = 320;
    /**
     * A row arriving (measured at 10 fps on a capture): the old row fades where it is, a blank beat, the
     * front pane fades up, then each pane behind it slides out from behind the one in front, one by one.
     */
    private static final long LEAVE_MS = 180, GAP_MS = 60, FRONT_MS = 150, NEXT_AT_MS = 110, NEXT_EVERY_MS = 90,
            SLIDE_MS = 220;
    /** The row in depth, front to back: each pane's scale, right edge and vertical centre. */
    private static final float[] DEPTH_S = {1, 0.743f, 0.594f, 0.48f, 0.41f, 0.36f, 0.32f, 0.29f};
    private static final float[] DEPTH_R = {516, 828, 1010, 1133, 1220, 1285, 1340, 1390};
    private static final float[] DEPTH_Y = {408, 401.5f, 395, 393, 392, 391, 390, 390};
    /** The channel list, by distance from the current one (above is negative): baseline, size and alpha. */
    private static final float[] LIST_D = {-5, -4, -3, -2, -1, 0, 1};
    private static final float[] LIST_Y = {58, 80, 107, 135, 170, 218, 262};
    private static final float[] LIST_A = {0, 0.32f, 0.55f, 0.8f, 0.92f, 1, 0};
    private final float[] listSize = new float[LIST_D.length];
    /** Where the avatar stands: its feet, between the second and third panes. */
    private static final float AVATAR_X = 788, AVATAR_FEET = 548, AVATAR_VIEW_W = 380, AVATAR_VIEW_H = 400;

    private final Listener listener;
    private final WatchNext watchNext;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF rect = new RectF();
    private final Map<String, Bitmap> assets = new HashMap<>();
    private final Map<String, Bitmap> glass = new HashMap<>();
    private final Typeface face;
    private final float titleSize, subSize, counterSize, legendSize, tagSize, cardSize;
    private final XboxNotice notices;
    /** A green pane, in its own 420 x 320 space: lime above, deep green below, a yellow glow top right. */
    private final Shader paneShade = new LinearGradient(0, 0, 0, PANE_H,
            new int[] {Color.rgb(176, 222, 30), Color.rgb(122, 194, 22), Color.rgb(68, 138, 12), Color.rgb(20, 54, 4)},
            new float[] {0, 0.45f, 0.8f, 1}, Shader.TileMode.CLAMP);
    private final Shader paneGlow = new RadialGradient(PANE_W * 0.95f, 0, 300,
            new int[] {Color.argb(170, 246, 250, 70), Color.argb(0, 246, 250, 70)}, null, Shader.TileMode.CLAMP);
    private final Shader artShade = new LinearGradient(0, PANE_H * 0.55f, 0, PANE_H,
            new int[] {0, 0xC0000000}, null, Shader.TileMode.CLAMP);
    private final Shader floorShine = new LinearGradient(0, PANE_H, 0, PANE_H + 70,
            new int[] {Color.argb(70, 120, 180, 30), 0}, null, Shader.TileMode.CLAMP);

    /** The channels on screen: the dashboard's, or its path into a library. */
    private List<Channel> channels = new ArrayList<>();
    private int current;
    /** The list's position: the current channel's index, animated. */
    private final Tween list = new Tween();
    /** Black over everything: launching an app, the screen saver, the boot. */
    final Tween curtain = new Tween();
    private boolean longFired, pressed;
    static final class DetailAction {
        final String label;
        final Runnable run;

        DetailAction(String label, Runnable run) {
            this.label = label;
            this.run = run;
        }
    }

    private static final class DetailsModal {
        final Pane app;
        final List<DetailAction> actions;
        final List<WatchNext.Item> queue;
        final java.util.function.Consumer<WatchNext.Item> onPlay;
        boolean onQueue;
        int actionSel, queueSel, queueScroll;

        DetailsModal(Pane app, List<DetailAction> actions, List<WatchNext.Item> queue,
                     java.util.function.Consumer<WatchNext.Item> onPlay) {
            this.app = app;
            this.actions = actions;
            this.queue = queue;
            this.onPlay = onPlay;
            this.onQueue = !queue.isEmpty();
        }
    }

    private DetailsModal details;

    /** The row fading out, and when; when the current row started (or starts) coming in. */
    private Channel leaving;
    private long leftAt, revealAt;

    NxeView(Context c, Listener l, WatchNext watchNext) {
        super(c);
        listener = l;
        this.watchNext = watchNext;
        face = font(c, "metro/fonts/selawik.ttf");
        // fitted so each sample string measures what it does on the capture
        String[] names = {"Inside Xbox", "Inside Xbox", "Friends", "Video Marketplace", "Game Marketplace", "My Xbox", "My Xbox"};
        float[] widths = {85, 85, 60, 189, 260, 155, 155};
        for (int i = 0; i < names.length; i++) listSize[i] = fit(names[i], widths[i]);
        titleSize = fit("Open Tray", 118);
        subSize = fit("13.9 GB free", 106);
        counterSize = fit("1 of 8", 49);
        legendSize = fit("Select", 52);
        tagSize = fit("Conexant 01", 160);
        cardSize = fit("Conexant 01", 120);
        notices = new XboxNotice(face, name -> asset("blades/icons/" + name + ".png"), listener::onNotify);
        line.setStyle(Paint.Style.STROKE);
        list.set(0);
        curtain.set(0);
        setFocusable(true);
    }

    Typeface face() { return face; }

    private static Typeface font(Context c, String path) {
        try {
            return Typeface.createFromAsset(c.getAssets(), path);
        } catch (RuntimeException e) {
            return Typeface.SANS_SERIF;
        }
    }

    private float fit(String sample, float width) {
        text.setTypeface(face);
        text.setTextSize(100);
        return 100 * width / text.measureText(sample);
    }

    // ---------------------------------------------------------------- model

    /** Replaces the channels, keeping each one's focus and the current one if it's still there. */
    void setChannels(List<Channel> next, String startId) {
        String was = channels.isEmpty() ? null : channels.get(current).id;
        for (Channel c : next) keepFocus(c);
        channels = next;
        current = indexOf(next, was);
        if (current < 0) current = Math.max(0, indexOf(next, startId));
        lockedBelow = -1;
        list.set(current);
        invalidate();
    }

    /** As above with a library open, itself built again; without the channel it came from, it closes. */
    void setChannels(List<Channel> next, String startId, Channel lib) {
        String parent = channels.get(lockedBelow).id;
        int below = indexOf(next, parent);
        keepFocus(lib);
        setChannels(next, below >= 0 ? parent : startId);
        if (below < 0) return;
        channels = withLibrary(below, lib);
        lockedBelow = below;
        current = below + 1;
        list.set(current);
    }

    private void keepFocus(Channel c) {
        for (Channel old : channels) if (old.id.equals(c.id)) c.keepFocus(old);
        c.scroll.set(c.focus);
    }

    /** The channels down to this one, then the library. */
    private List<Channel> withLibrary(int below, Channel lib) {
        List<Channel> shown = new ArrayList<>(channels.subList(0, below + 1));
        shown.add(lib);
        return shown;
    }

    private static int indexOf(List<Channel> l, String id) {
        if (id != null) for (int i = 0; i < l.size(); i++) if (l.get(i).id.equals(id)) return i;
        return -1;
    }

    /** Opens a library (or an app's options): its row comes up below the current channel's name. */
    void openLibrary(Channel lib) {
        lib.scroll.set(lib.focus);
        channels = withLibrary(current, lib);
        lockedBelow = current;
        leave(channels.get(current));
        current++;
        list.to(current, 420, Tween.EASE);
        invalidate();
    }

    boolean inLibrary() { return lockedBelow >= 0; }

    /** Back out of a library to the channel it was opened from, on the dashboard's own channels. */
    void closeLibrary(List<Channel> base) {
        if (lockedBelow < 0) return;
        String parent = channels.get(lockedBelow).id;
        Channel lib = channels.get(current);
        setChannels(base, parent);
        leave(lib);
        list.set(current + 1);
        list.to(current, 380, Tween.EASE);
        invalidate();
    }

    void showChannel(String id) {
        for (int i = 0; i < channels.size(); i++) {
            if (channels.get(i).id.equals(id)) {
                if (i != current) leave(channels.get(current));
                current = i;
                list.to(i, 420, Tween.EASE);
                invalidate();
                return;
            }
        }
    }

    Pane focused() { return channels.isEmpty() ? null : channels.get(current).focused(); }

    void notify(String line1, String line2, boolean signIn) {
        notices.post(line1, line2, signIn, SystemClock.uptimeMillis());
        invalidate();
    }

    void openDetails(Pane app, List<DetailAction> actions, List<WatchNext.Item> queue,
                     java.util.function.Consumer<WatchNext.Item> onPlay) {
        details = new DetailsModal(app, actions, queue, onPlay);
        invalidate();
    }

    void closeDetails(boolean sound) {
        if (details == null) return;
        details = null;
        if (sound) listener.onBack();
        invalidate();
    }

    // ---------------------------------------------------------------- input

    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (details != null) return detailsKey(k, down, e.getRepeatCount());
        if (channels.isEmpty()) return false;
        if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_BUTTON_A) {
            Pane p = focused();
            // a press that began elsewhere (the Guide, which acts on key down) isn't a select here
            if (down && e.getRepeatCount() == 0) {
                longFired = false;
                pressed = true;
            }
            // held: the options, as the Menu button would
            if (down && e.getRepeatCount() > 0 && !longFired && p != null && p.pkg != null) {
                longFired = true;
                listener.onOptions(p);
            }
            if (!down) {
                if (pressed && !longFired && !e.isCanceled() && p != null) listener.onSelect(p);
                pressed = false;
            }
            return true;
        }
        if (!down) return k != KeyEvent.KEYCODE_HOME;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return movePane(-1);
            case KeyEvent.KEYCODE_DPAD_RIGHT: return movePane(1);
            case KeyEvent.KEYCODE_DPAD_UP: return moveChannel(-1);
            case KeyEvent.KEYCODE_DPAD_DOWN: return moveChannel(1);
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE:
                listener.onBack();
                return true;
            case KeyEvent.KEYCODE_MENU: case KeyEvent.KEYCODE_BUTTON_X: case KeyEvent.KEYCODE_BUTTON_Y: {
                Pane p = focused();
                if (p != null && p.pkg != null) listener.onOptions(p);
                return true;
            }
            default:
                return false;
        }
    }

    private boolean detailsKey(int k, boolean down, int repeat) {
        if (!down) return k != KeyEvent.KEYCODE_HOME;
        DetailsModal d = details;
        if (d == null) return false;
        switch (k) {
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE:
                closeDetails(true);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (d.onQueue && !d.actions.isEmpty()) {
                    d.onQueue = false;
                    listener.onPane();
                    invalidate();
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (!d.onQueue && !d.queue.isEmpty()) {
                    d.onQueue = true;
                    listener.onPane();
                    invalidate();
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (d.onQueue) {
                    if (d.queueSel > 0) {
                        d.queueSel--;
                        if (d.queueSel < d.queueScroll) d.queueScroll = d.queueSel;
                        listener.onPane();
                        invalidate();
                    }
                } else if (d.actionSel > 0) {
                    d.actionSel--;
                    listener.onPane();
                    invalidate();
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (d.onQueue) {
                    if (d.queueSel < d.queue.size() - 1) {
                        d.queueSel++;
                        int vis = 4;
                        if (d.queueSel >= d.queueScroll + vis) d.queueScroll = d.queueSel - vis + 1;
                        listener.onPane();
                        invalidate();
                    }
                } else if (d.actionSel < d.actions.size() - 1) {
                    d.actionSel++;
                    listener.onPane();
                    invalidate();
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_BUTTON_A:
                if (repeat > 0) return true;
                if (d.onQueue && d.queueSel < d.queue.size()) {
                    d.onPlay.accept(d.queue.get(d.queueSel));
                } else if (!d.onQueue && d.actionSel < d.actions.size()) {
                    d.actions.get(d.actionSel).run.run();
                }
                return true;
            default:
                return true;
        }
    }

    private boolean movePane(int d) {
        Channel c = channels.get(current);
        int to = c.focus + d;
        if (to < 0 || to >= c.panes.size()) return true;
        c.focus = to;
        c.scroll.to(to, 260, Tween.EASE);
        listener.onPane();
        invalidate();
        return true;
    }

    /** Up and down through the channels; a library's path can only be left with Back. */
    private boolean moveChannel(int d) {
        int to = current + d;
        if (to < 0 || to >= channels.size() || locked(to)) return true;
        leave(channels.get(current));
        current = to;
        list.to(to, 420, Tween.EASE);
        listener.onChannel();
        invalidate();
        return true;
    }

    /** The current row fades out where it is and the next comes in after it. */
    private void leave(Channel c) {
        long now = SystemClock.uptimeMillis();
        leaving = c;
        leftAt = now;
        revealAt = now + LEAVE_MS + GAP_MS;
    }

    /** Brings the current row in pane by pane, as on arriving at the dashboard. */
    void reveal() {
        leaving = null;
        revealAt = SystemClock.uptimeMillis();
        invalidate();
    }

    private boolean locked(int to) { return lockedBelow >= 0 && to <= lockedBelow; }

    /** While a library is open the channels above it are only its path, not somewhere to go. */
    private int lockedBelow = -1;

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        boolean anim = list.step(now) | curtain.step(now) | notices.active();
        for (Channel c : channels) anim |= c.scroll.step(now);
        float k = getWidth() / W;
        if (curtain.value >= 1 || channels.isEmpty()) {
            canvas.drawColor(Color.BLACK);
        } else {
            canvas.save();
            canvas.scale(k, getHeight() / H);
            drawBackground(canvas);
            if (leaving != null) {
                float out = (now - leftAt) / (float) LEAVE_MS;
                if (out < 1) drawRow(canvas, leaving, 1 - out, -1, k);
                else leaving = null;
            }
            long t = now - revealAt;
            long end = revealEnd(channels.get(current));
            if (t >= 0) drawRow(canvas, channels.get(current), 1, t < end ? t : -1, k);
            anim |= leaving != null || t < end;
            drawList(canvas, k);
            drawCounter(canvas, k);
            drawHeader(canvas, k);
            if (details != null) drawDetailsModal(canvas, k);
            drawLegend(canvas, k);
            notices.draw(canvas, now, k);
            canvas.restore();
        }
        if (curtain.value > 0.001f && curtain.value < 1) {
            fill.setColor(Color.argb(Math.round(curtain.value * 255), 0, 0, 0));
            canvas.drawRect(0, 0, getWidth(), getHeight(), fill);
        }
        reportAvatar();
        if (anim) postInvalidateOnAnimation();
    }

    private void reportAvatar() {
        float sx = getWidth() / W, sy = getHeight() / H;
        float a = details != null ? 0f : (1 - curtain.value);
        // the renderer puts the floor FLOOR up from the view's bottom
        float bottom = AVATAR_FEET + com.oso.gameconsolehome.avatar.AvatarRenderer.FLOOR * AVATAR_VIEW_H;
        listener.onAvatar(a, (AVATAR_X - AVATAR_VIEW_W / 2) * sx, (bottom - AVATAR_VIEW_H) * sy,
                AVATAR_VIEW_W * sx, AVATAR_VIEW_H * sy);
    }

    private void drawBackground(Canvas canvas) {
        Bitmap bg = asset("nxe/bg/dash.webp");
        rect.set(0, 0, W, H);
        if (bg != null) canvas.drawBitmap(bg, null, rect, img);
        else canvas.drawColor(Color.rgb(96, 160, 30));
    }

    /** When the last pane of a row coming in has settled, in ms from its start. */
    private static long revealEnd(Channel c) {
        int behind = Math.min(c.panes.size(), c.boxes ? BOX_S.length : DEPTH_S.length) - 1;
        return behind <= 0 ? FRONT_MS : NEXT_AT_MS + (behind - 1) * NEXT_EVERY_MS + SLIDE_MS;
    }

    /**
     * A channel's panes, the farthest first. t: ms since the row started coming in (front pane fading up,
     * the rest sliding out from behind it in turn), or below 0 for a row simply shown.
     */
    private void drawRow(Canvas canvas, Channel c, float alpha, long t, float k) {
        float s = c.scroll.value;
        int n = c.panes.size();
        if (n == 0) return;
        int first = Math.max(0, (int) Math.floor(s) - 1);
        int last = Math.min(n - 1, (int) Math.ceil(s) + (c.boxes ? BOX_S.length : DEPTH_S.length) - 1);
        for (int i = last; i >= first; i--) {
            float rel = i - s, a = alpha;
            if (t >= 0) {
                int j = i - c.focus;
                if (j < 0) continue;
                if (j == 0) {
                    a *= Math.min(1, t / (float) FRONT_MS);
                } else {
                    float u = (t - NEXT_AT_MS - (j - 1) * NEXT_EVERY_MS) / (float) SLIDE_MS;
                    if (u <= 0) continue;
                    u = Math.min(1, u);
                    u = 1 - (1 - u) * (1 - u);
                    // out from behind the pane in front of it
                    rel = (j - 1) + u;
                    a *= Math.min(1, u * 3);
                }
            }
            if (c.boxes) drawCase(canvas, c.panes.get(i), rel, a);
            else drawPane(canvas, c.panes.get(i), rel, a, k);
        }
    }

    /**
     * The shelf of game cases (Marketplace's Arcade, measured on a capture): the front case, then each
     * further back smaller and overlapping the last, all on one centre line.
     */
    private static final float BOX_W = 232, BOX_H = 306, BOX_X = 104;
    private static final float[] BOX_S = {1, 0.876f, 0.758f, 0.706f, 0.627f, 0.575f, 0.536f, 0.497f, 0.457f, 0.418f, 0.392f};
    private static final float[] BOX_R = {336, 532, 686, 794, 890, 962, 1024, 1080, 1136, 1200, 1248};
    private static final float BOX_CY = 390, CASE_EDGE = 4, CASE_DEPTH = 10;

    private void drawCase(Canvas canvas, Pane p, float rel, float alpha) {
        float scale, right, a = alpha;
        if (rel >= 0) {
            if (rel > BOX_S.length - 1) return;
            scale = interp(rel, BOX_S);
            right = interp(rel, BOX_R);
            float far = BOX_S.length - 1 - rel;
            if (far < 1) a *= far;
        } else {
            scale = 1 - 0.06f * rel;
            right = BOX_X + BOX_W + rel * 260;
            a *= Math.max(0, 1 + rel * 1.4f);
        }
        if (a <= 0.01f) return;
        float w = BOX_W * scale, h = BOX_H * scale;
        float left = right - w, top = BOX_CY - h / 2;
        if (left > W) return;
        int ai = Math.round(255 * a);
        canvas.save();
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        // the case's edge, turned a little away, then its white rim (the cover carries the Xbox 360 band)
        fill.setColor(Colours.scaleAlpha(Color.rgb(170, 174, 176), ai));
        caseEdge.rewind();
        caseEdge.moveTo(BOX_W, 0);
        caseEdge.lineTo(BOX_W + CASE_DEPTH, CASE_DEPTH * 0.6f);
        caseEdge.lineTo(BOX_W + CASE_DEPTH, BOX_H - CASE_DEPTH * 0.6f);
        caseEdge.lineTo(BOX_W, BOX_H);
        caseEdge.close();
        canvas.drawPath(caseEdge, fill);
        fill.setColor(Colours.scaleAlpha(Color.rgb(238, 240, 240), ai));
        canvas.drawRect(0, 0, BOX_W, BOX_H, fill);
        rect.set(CASE_EDGE, CASE_EDGE, BOX_W - CASE_EDGE, BOX_H - CASE_EDGE);
        Bitmap b = p.art != null ? p.art : p.game != null ? p.game.art() : null;
        canvas.save();
        canvas.clipRect(rect);
        if (b != null) {
            // a cover fills its case; anything else (an app's banner) sits on its own edge colour
            float sw = rect.width(), sh = rect.height();
            float s = p.game != null ? Math.max(sw / b.getWidth(), sh / b.getHeight()) : Banners.halfFill(b, sw, sh);
            if (p.game == null) {
                if (!p.fillKnown) {
                    p.fill = Banners.edgeColour(b);
                    p.fillKnown = true;
                }
                fill.setColor(Colours.scaleAlpha(p.fill, ai));
                canvas.drawRect(rect, fill);
            }
            float bw = b.getWidth() * s, bh = b.getHeight() * s;
            img.setAlpha(ai);
            caseRect.set(rect.centerX() - bw / 2, rect.centerY() - bh / 2, rect.centerX() + bw / 2, rect.centerY() + bh / 2);
            canvas.drawBitmap(b, null, caseRect, img);
            img.setAlpha(255);
        } else {
            // a console or anything without art: the theme's green, with its glass icon
            fill.setShader(paneShade);
            fill.setAlpha(ai);
            canvas.drawRect(rect, fill);
            fill.setShader(null);
            Bitmap g = p.icon != null ? glassIcon(p.icon) : null;
            if (g != null) {
                float gw = 140, gh = gw * g.getHeight() / g.getWidth();
                img.setAlpha(ai);
                caseRect.set(BOX_W / 2 - gw / 2, 70, BOX_W / 2 + gw / 2, 70 + gh);
                canvas.drawBitmap(g, null, caseRect, img);
                img.setAlpha(255);
            }
        }
        canvas.restore();
        canvas.restore();
    }

    private final android.graphics.Path caseEdge = new android.graphics.Path();
    private final RectF caseRect = new RectF();

    /** One pane at a depth rel (0 the front, 1 the next back, below 0 leaving off the left). */
    private void drawPane(Canvas canvas, Pane p, float rel, float alpha, float k) {
        float scale, right, cy, a = alpha;
        if (rel >= 0) {
            if (rel > DEPTH_S.length - 1) return;
            scale = interp(rel, DEPTH_S);
            right = interp(rel, DEPTH_R);
            cy = interp(rel, DEPTH_Y);
            // the farthest fade in as they come into the row
            float far = DEPTH_S.length - 1 - rel;
            if (far < 1) a *= far;
        } else {
            // sliding off to the left, a touch nearer, fading
            scale = 1 - 0.08f * rel;
            right = PANE_X + PANE_W + rel * 470;
            cy = DEPTH_Y[0];
            a *= Math.max(0, 1 + rel * 1.4f);
        }
        if (a <= 0.01f) return;
        float w = PANE_W * scale, h = PANE_H * scale;
        float left = right - w, top = cy - h / 2;
        if (left > W) return;
        int ai = Math.round(255 * a);
        canvas.save();
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        // its sheen on the floor below it
        fill.setShader(floorShine);
        fill.setAlpha(ai);
        canvas.drawRect(0, PANE_H, PANE_W, PANE_H + 70, fill);
        fill.setShader(null);
        switch (p.kind) {
            case ART: drawArt(canvas, p, ai, k * scale); break;
            case GAMER_CARD: drawCard(canvas, p, ai, k * scale); break;
            case FRIEND: drawFriend(canvas, p, ai, k * scale); break;
            default: drawGreen(canvas, p, ai, k * scale); break;
        }
        // a hairline of light along the top edge
        line.setStrokeWidth(1.5f);
        line.setColor(Color.argb(Math.round(70 * a), 255, 255, 255));
        canvas.drawLine(1, 0.75f, PANE_W - 1, 0.75f, line);
        canvas.restore();
    }

    private void drawGreenBase(Canvas canvas, int alpha) {
        fill.setShader(paneShade);
        fill.setAlpha(alpha);
        canvas.drawRect(0, 0, PANE_W, PANE_H, fill);
        fill.setShader(paneGlow);
        canvas.drawRect(0, 0, PANE_W, PANE_H, fill);
        fill.setShader(null);
        // the theme's faint rings
        line.setStrokeWidth(2);
        line.setColor(Color.argb(alpha * 22 / 255, 255, 255, 255));
        for (float r = 26; r < 90; r += 20) canvas.drawCircle(34, 238, r, line);
        for (float r = 16; r < 50; r += 15) canvas.drawCircle(372, 88, r, line);
    }

    private void drawGreen(Canvas canvas, Pane p, int alpha, float k) {
        drawGreenBase(canvas, alpha);
        Bitmap g = p.icon != null ? glassIcon(p.icon) : null;
        if (g != null) {
            // the icon, about half the pane's height, its reflection below fading into the pane
            float box = 170, sc = box / GLASS_BOX;
            float gw = g.getWidth() * sc, gh = g.getHeight() * sc;
            rect.set(PANE_W / 2 - gw / 2, 50, PANE_W / 2 + gw / 2, 50 + gh);
            img.setAlpha(alpha);
            canvas.drawBitmap(g, null, rect, img);
            img.setAlpha(255);
        }
        drawLabel(canvas, p.title, p.subtitle, alpha, k);
    }

    private void drawArt(Canvas canvas, Pane p, int alpha, float k) {
        Bitmap wnArt = (p.watchNext != null && watchNext != null) ? watchNext.art(p.watchNext) : null;
        Bitmap b = wnArt != null ? wnArt : (p.art != null ? p.art : p.game != null ? p.game.art() : null);
        if (b == null) {
            drawGreen(canvas, p, alpha, k);
            if (p.watchNext != null && p.watchNext.progress() > 0f) drawPaneProgress(canvas, p.watchNext.progress(), alpha);
            return;
        }
        if (wnArt != null) {
            rect.set(0, 0, PANE_W, PANE_H);
            img.setAlpha(alpha);
            WatchNext.drawCover(canvas, b, rect, img);
            img.setAlpha(255);
        } else {
            if (!p.fillKnown) {
                p.fill = Banners.edgeColour(b);
                p.fillKnown = true;
            }
            fill.setColor(p.fill);
            fill.setAlpha(alpha);
            canvas.drawRect(0, 0, PANE_W, PANE_H, fill);
            float s = Banners.halfFill(b, PANE_W, PANE_H);
            float bw = b.getWidth() * s, bh = b.getHeight() * s;
            canvas.save();
            canvas.clipRect(0, 0, PANE_W, PANE_H);
            rect.set((PANE_W - bw) / 2, (PANE_H - bh) / 2, (PANE_W + bw) / 2, (PANE_H + bh) / 2);
            img.setAlpha(alpha);
            canvas.drawBitmap(b, null, rect, img);
            img.setAlpha(255);
            canvas.restore();
        }
        fill.setShader(artShade);
        fill.setAlpha(alpha);
        canvas.drawRect(0, PANE_H * 0.50f, PANE_W, PANE_H, fill);
        fill.setShader(null);
        drawLabel(canvas, p.title, p.subtitle, alpha, k);
        if (p.watchNext != null && p.watchNext.progress() > 0f) {
            drawPaneProgress(canvas, p.watchNext.progress(), alpha);
        }
    }

    private void drawPaneProgress(Canvas canvas, float pct, int alpha) {
        float h = 6f, y = PANE_H - h;
        fill.setColor(Colours.scaleAlpha(0x88000000, alpha));
        canvas.drawRect(0, y, PANE_W, PANE_H, fill);
        fill.setColor(Colours.scaleAlpha(0xFF7BC832, alpha));
        canvas.drawRect(0, y, PANE_W * Math.max(0f, Math.min(1f, pct)), PANE_H, fill);
    }

    /** The signed-in gamer's card: tag and score at the top, the last game played, then "Xbox LIVE". */
    private void drawCard(Canvas canvas, Pane p, int alpha, float k) {
        drawGreenBase(canvas, alpha);
        text.setTypeface(face);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(Colours.scaleAlpha(Color.WHITE, alpha));
        text.setTextSize(cardSize);
        XboxNotice.sharp(canvas, text, Gamer.tag(), 16, 38, k);
        text.setTextSize(cardSize * 0.85f);
        XboxNotice.sharp(canvas, text, Gamer.score(), 16, 68, k);
        Bitmap g = asset("nxe/icons/gscore.png");
        if (g != null) {
            float x = 16 + text.measureText(Gamer.score()) + 5;
            rect.set(x, 52, x + 18, 70);
            img.setAlpha(alpha);
            canvas.drawBitmap(g, null, rect, img);
        }
        text.setTextSize(subSize * 0.85f);
        text.setColor(Colours.scaleAlpha(0xD8FFFFFF, alpha));
        XboxNotice.sharp(canvas, text, "Latest Games", 16, 108, k);
        // the last three games played, their box art side by side
        float x = 16;
        img.setAlpha(alpha);
        java.util.List<Gamer.Game> games = Gamer.games();
        for (int i = 0; i < Math.min(3, games.size()); i++) {
            Bitmap b = games.get(i).art();
            if (b == null) continue;
            float w = 66f * b.getWidth() / b.getHeight();
            rect.set(x, 118, x + w, 184);
            canvas.drawBitmap(b, null, rect, img);
            x += w + 6;
        }
        if (games.isEmpty() && p.art != null) {
            rect.set(16, 118, 76, 178);
            canvas.drawBitmap(p.art, null, rect, img);
        }
        img.setAlpha(255);
        drawLabel(canvas, p.title, p.subtitle, alpha, k);
    }

    /** A friend: their gamer picture, framed, above their gamertag and what they're doing. */
    private void drawFriend(Canvas canvas, Pane p, int alpha, float k) {
        drawGreenBase(canvas, alpha);
        Gamer.Friend f = p.friend;
        float s = 150, l = (PANE_W - s) / 2, t = 44;
        fill.setColor(Colours.scaleAlpha(0x60FFFFFF, alpha));
        canvas.drawRect(l - 4, t - 4, l + s + 4, t + s + 4, fill);
        rect.set(l, t, l + s, t + s);
        img.setAlpha(alpha);
        canvas.drawBitmap(f.picture(), null, rect, img);
        img.setAlpha(255);
        if (f.online) {
            // the online dot, at the picture's corner
            fill.setColor(Colours.scaleAlpha(Color.rgb(140, 230, 40), alpha));
            canvas.drawCircle(l + s - 2, t + s - 2, 11, fill);
            fill.setColor(Colours.scaleAlpha(Color.WHITE, alpha));
            canvas.drawCircle(l + s - 2, t + s - 2, 5, fill);
        }
        drawLabel(canvas, p.title, p.subtitle, alpha, k);
    }

    private void drawLabel(Canvas canvas, String title, String sub, int alpha, float k) {
        if (title == null) return;
        text.setTypeface(face);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(Colours.scaleAlpha(Color.WHITE, alpha));
        text.setTextSize(titleSize);
        float base = sub != null ? PANE_H - 52 : PANE_H - 45;
        XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, title, PANE_W - 36), 18, base, k);
        if (sub != null) {
            text.setTextSize(subSize);
            text.setColor(Colours.scaleAlpha(0xE0FFFFFF, alpha));
            XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, sub, PANE_W - 36), 18, base + 26, k);
        }
    }

    /** The channel names, the current one big with a bullet, those above it smaller and fainter. */
    private void drawList(Canvas canvas, float k) {
        text.setTypeface(face);
        text.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < channels.size(); i++) {
            float d = i - list.value;
            if (d <= LIST_D[0] || d >= LIST_D[LIST_D.length - 1]) continue;
            float a = interp(d, LIST_D, LIST_A), y = interp(d, LIST_D, LIST_Y);
            if (a <= 0.01f) continue;
            text.setTextSize(interp(d, LIST_D, listSize));
            text.setColor(Colours.scaleAlpha(Color.WHITE, Math.round(255 * a)));
            XboxNotice.sharp(canvas, text, channels.get(i).title, 96, y, k);
            float near = 1 - Math.abs(d);
            if (near > 0) {
                fill.setColor(Colours.scaleAlpha(Color.WHITE, Math.round(255 * near)));
                canvas.drawRect(83, y - 20, 92, y - 11, fill);
            }
        }
    }

    /** "1 of 8", under the front pane. */
    private void drawCounter(Canvas canvas, float k) {
        Channel c = channels.get(current);
        if (c.panes.size() < 2) return;
        text.setTypeface(face);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(counterSize);
        // dark grey on the bright floor, as the console
        float a = 1 - Math.min(1, Math.abs(current - list.value) * 2);
        text.setColor(Colours.scaleAlpha(Color.rgb(84, 90, 84), Math.round(255 * a)));
        String count = (c.focus + 1) + " of " + c.panes.size();
        if (c.boxes) {
            // under the front case: "8 of 20 | Castle Crashers | Arcade Game"
            Pane f = c.focused();
            String line = count + "  |  " + f.title + (f.type != null ? "  |  " + f.type : "");
            XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, line, 900), 104, 566, k);
            return;
        }
        XboxNotice.sharp(canvas, text, count, 96, 594, k);
    }

    /** Signed in: the gamertag, gamerscore and gamer picture, top right. */
    private void drawHeader(Canvas canvas, float k) {
        Channel cur = channels.isEmpty() ? null : channels.get(current);
        if (cur != null && cur.heading != null) {
            // a shelf's heading, where the gamer would be
            text.setTypeface(face);
            text.setTextAlign(Paint.Align.RIGHT);
            text.setColor(Color.WHITE);
            text.setTextSize(tagSize);
            XboxNotice.sharp(canvas, text, cur.heading, 1196, 80, k);
            if (cur.subheading != null) {
                text.setTextSize(subSize);
                XboxNotice.sharp(canvas, text, cur.subheading, 1196, 108, k);
            }
            return;
        }
        rect.set(1120, 64, 1184, 128);
        canvas.drawBitmap(Gamer.picture(), null, rect, img);
        text.setTypeface(face);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(Color.WHITE);
        text.setTextSize(tagSize);
        XboxNotice.sharp(canvas, text, Gamer.tag(), 1110, 90, k);
        Bitmap g = asset("nxe/icons/gscore.png");
        float x = 1110;
        if (g != null) {
            rect.set(x - 20, 103, x, 123);
            canvas.drawBitmap(g, null, rect, img);
            x -= 25;
        }
        XboxNotice.sharp(canvas, text, Gamer.score(), x, 120, k);
    }

    /** Authentic 2008 NXE Game/App Details modal card: art + actions on left, scrollable Up Next queue on right. */
    private void drawDetailsModal(Canvas canvas, float k) {
        DetailsModal d = details;
        if (d == null) return;
        // Dim the dashboard behind the modal
        fill.setColor(0xB80A0D10);
        canvas.drawRect(0, 0, W, H, fill);

        float l = 136, t = 96, r = 1144, b = 610;
        // Outer dark glass card with crisp NXE silver rim & green top accent bar
        fill.setColor(0xEE181E24);
        rect.set(l, t, r, b);
        canvas.drawRoundRect(rect, 10, 10, fill);
        fill.setColor(0xFF6AB81E);
        canvas.drawRect(l, t, r, t + 6, fill);
        line.setStrokeWidth(2f);
        line.setColor(0x88D0D8DC);
        canvas.drawRoundRect(rect, 10, 10, line);

        // Left column: app art + title + vertical action list
        float leftX = l + 28, leftW = 310;
        float artH = 162;
        rect.set(leftX, t + 28, leftX + leftW, t + 28 + artH);
        if (d.app.art != null) {
            img.setAlpha(255);
            WatchNext.drawCover(canvas, d.app.art, rect, img);
        } else {
            fill.setColor(0xFF284818);
            canvas.drawRect(rect, fill);
        }
        line.setStrokeWidth(1.5f);
        line.setColor(0x66FFFFFF);
        canvas.drawRect(rect, line);

        text.setTypeface(face);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(Color.WHITE);
        text.setTextSize(28f);
        XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, d.app.title, leftW), leftX, t + 224, k);
        text.setTextSize(17f);
        text.setColor(0xFF9CD85A);
        String countTxt = d.queue.isEmpty() ? "App Details" : (d.queue.size() + " Up Next");
        XboxNotice.sharp(canvas, text, countTxt, leftX, t + 250, k);

        float actY = t + 274;
        float actH = 44f, actGap = 8f;
        for (int i = 0; i < d.actions.size() && actY + actH <= b - 18; i++) {
            boolean sel = !d.onQueue && i == d.actionSel;
            rect.set(leftX, actY, leftX + leftW, actY + actH);
            fill.setColor(sel ? 0xFF6AB81E : 0x33FFFFFF);
            canvas.drawRoundRect(rect, 5, 5, fill);
            if (sel) {
                line.setStrokeWidth(2f);
                line.setColor(Color.WHITE);
                canvas.drawRoundRect(rect, 5, 5, line);
            }
            text.setTextSize(20f);
            text.setColor(Color.WHITE);
            XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, d.actions.get(i).label, leftW - 28), leftX + 14, actY + 29, k);
            actY += actH + actGap;
        }

        // Vertical divider
        float divX = leftX + leftW + 26;
        line.setStrokeWidth(1.5f);
        line.setColor(0x38FFFFFF);
        canvas.drawLine(divX, t + 26, divX, b - 24, line);

        // Right column: scrollable Up Next queue for this app
        float rx = divX + 24, rw = r - rx - 28;
        text.setTextSize(22f);
        text.setColor(0xFFE8F0E8);
        String qHeader = d.queue.isEmpty() ? "Up Next" : ("Up Next in " + d.app.title);
        XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, qHeader, rw - 70), rx, t + 50, k);
        if (!d.queue.isEmpty()) {
            text.setTextAlign(Paint.Align.RIGHT);
            text.setTextSize(17f);
            text.setColor(0xAAFFFFFF);
            XboxNotice.sharp(canvas, text, (d.queueSel + 1) + " of " + d.queue.size(), r - 28, t + 50, k);
            text.setTextAlign(Paint.Align.LEFT);
        }

        if (d.queue.isEmpty()) {
            text.setTextSize(19f);
            text.setColor(0x99FFFFFF);
            XboxNotice.sharp(canvas, text, "No Up Next items from this app right now.", rx, t + 104, k);
            return;
        }

        int vis = 4;
        float rowTop = t + 72, rowH = 104f, rowGap = 10f;
        int end = Math.min(d.queue.size(), d.queueScroll + vis);
        for (int i = d.queueScroll; i < end; i++) {
            WatchNext.Item item = d.queue.get(i);
            float ry = rowTop + (i - d.queueScroll) * (rowH + rowGap);
            boolean sel = d.onQueue && i == d.queueSel;
            rect.set(rx, ry, rx + rw, ry + rowH);
            fill.setColor(sel ? 0x5576C424 : 0x22FFFFFF);
            canvas.drawRoundRect(rect, 6, 6, fill);
            if (sel) {
                line.setStrokeWidth(2.2f);
                line.setColor(0xFF9BE842);
                canvas.drawRoundRect(rect, 6, 6, line);
            }
            float thumbW = 152, thumbH = 86;
            rect.set(rx + 10, ry + 9, rx + 10 + thumbW, ry + 9 + thumbH);
            Bitmap art = watchNext != null ? watchNext.art(item) : null;
            if (art != null) {
                img.setAlpha(255);
                WatchNext.drawCover(canvas, art, rect, img);
            } else {
                int ac = item.accentColor();
                fill.setColor(Color.argb(210, Color.red(ac) / 3 + 22, Color.green(ac) / 3 + 26, Color.blue(ac) / 3 + 32));
                canvas.drawRect(rect, fill);
            }
            if (item.progress() > 0f) {
                fill.setColor(0x88000000);
                canvas.drawRect(rx + 10, ry + 9 + thumbH - 5, rx + 10 + thumbW, ry + 9 + thumbH, fill);
                fill.setColor(0xFF8BE032);
                canvas.drawRect(rx + 10, ry + 9 + thumbH - 5, rx + 10 + thumbW * item.progress(), ry + 9 + thumbH, fill);
            }
            float tx = rx + thumbW + 24, tw = rw - thumbW - 36;
            text.setTextSize(22f);
            text.setColor(Color.WHITE);
            XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, item.title, tw), tx, ry + 40, k);
            String sub = item.subtitle();
            if (sub.isEmpty()) sub = item.typeLabel();
            text.setTextSize(17f);
            text.setColor(0xCCDAE6D8);
            XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, sub, tw), tx, ry + 68, k);
            if (!item.description.isEmpty()) {
                text.setTextSize(15f);
                text.setColor(0x99FFFFFF);
                XboxNotice.sharp(canvas, text, XboxNotice.ellipsize(text, item.description, tw), tx, ry + 90, k);
            }
        }
        if (d.queueScroll > 0) {
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(15f);
            text.setColor(0xCCFFFFFF);
            XboxNotice.sharp(canvas, text, "▲", rx + rw / 2, rowTop - 6, k);
            text.setTextAlign(Paint.Align.LEFT);
        }
        if (d.queueScroll + vis < d.queue.size()) {
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(15f);
            text.setColor(0xCCFFFFFF);
            XboxNotice.sharp(canvas, text, "▼", rx + rw / 2, b - 10, k);
            text.setTextAlign(Paint.Align.LEFT);
        }
    }

    /** A Select, B Back (in a library or details), and Y Up Next & Details on app panes. */
    private void drawLegend(Canvas canvas, float k) {
        float x = legend(canvas, k, 100, "a", "Select");
        if (details != null) {
            x = legend(canvas, k, x + 26, "b", "Back");
            return;
        }
        if (lockedBelow >= 0) x = legend(canvas, k, x + 26, "b", "Back");
        Pane f = focused();
        if (f != null && f.pkg != null) {
            boolean hasWn = watchNext != null && watchNext.hasAnyForPackage(f.pkg);
            legend(canvas, k, x + 26, "y", hasWn ? "Up Next & Details (Hold A)" : "Details (Hold A)");
        }
    }

    private float legend(Canvas canvas, float k, float x, String button, String label) {
        Bitmap b = asset("nxe/icons/" + button + ".png");
        if (b != null) {
            rect.set(x, 640, x + 22, 662);
            canvas.drawBitmap(b, null, rect, img);
        }
        text.setTypeface(face);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(legendSize);
        text.setColor(Color.WHITE);
        XboxNotice.sharp(canvas, text, label, x + 32, 657, k);
        return x + 32 + text.measureText(label);
    }

    // ---------------------------------------------------------------- the glass icons

    /** Glass icons are drawn at this size (a square box), then scaled onto the panes. */
    private static final int GLASS_BOX = 256;

    /**
     * An icon in the NXE's glass: white at the top, taking the pane's green toward the bottom, with its
     * reflection beneath. Made once per icon.
     */
    private Bitmap glassIcon(String name) {
        if (glass.containsKey(name)) return glass.get(name);
        Bitmap icon = asset("metro/icons/" + name + ".png");
        Bitmap out = null;
        if (icon != null) {
            float s = Math.min((float) GLASS_BOX / icon.getWidth(), (float) GLASS_BOX / icon.getHeight());
            int iw = Math.round(icon.getWidth() * s), ih = Math.round(icon.getHeight() * s);
            int refl = Math.round(ih * 0.45f);
            out = Bitmap.createBitmap(GLASS_BOX, GLASS_BOX + refl, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            float ox = (GLASS_BOX - iw) / 2f, oy = GLASS_BOX - ih;
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            rect.set(ox, oy, ox + iw, oy + ih);
            c.drawBitmap(icon, null, rect, p);
            // the glass: green creeping up from the bottom, only where the icon is
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
            p.setShader(new LinearGradient(0, oy, 0, oy + ih,
                    new int[] {Color.argb(0, 200, 240, 60), Color.argb(40, 200, 240, 60), Color.argb(150, 150, 210, 30)},
                    new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP));
            c.drawRect(0, oy, GLASS_BOX, oy + ih, p);
            p.setShader(null);
            p.setXfermode(null);
            // the reflection: the icon upside down below it, fading out
            c.save();
            c.translate(0, GLASS_BOX * 2f);
            c.scale(1, -1);
            p.setAlpha(60);
            rect.set(ox, oy, ox + iw, oy + ih);
            c.drawBitmap(icon, null, rect, p);
            c.restore();
            p.setAlpha(255);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            p.setShader(new LinearGradient(0, GLASS_BOX, 0, GLASS_BOX + refl,
                    new int[] {Color.WHITE, 0}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, GLASS_BOX, GLASS_BOX, GLASS_BOX + refl, p);
        }
        glass.put(name, out);
        return out;
    }

    // ---------------------------------------------------------------- helpers

    Bitmap asset(String path) {
        if (assets.containsKey(path)) return assets.get(path);
        Bitmap b;
        try (InputStream in = getContext().getAssets().open(path)) {
            b = BitmapFactory.decodeStream(in);
        } catch (Exception e) {
            b = null;
        }
        assets.put(path, b);
        return b;
    }

    /** Piecewise-linear lookup of ys at x over evenly spaced stops 0, 1, 2... */
    private static float interp(float x, float[] ys) {
        if (x <= 0) return ys[0];
        int i = (int) x;
        if (i >= ys.length - 1) return ys[ys.length - 1];
        return ys[i] + (ys[i + 1] - ys[i]) * (x - i);
    }

    private static float interp(float x, float[] xs, float[] ys) {
        if (x <= xs[0]) return ys[0];
        for (int i = 0; i < xs.length - 1; i++) {
            if (x <= xs[i + 1]) return ys[i] + (ys[i + 1] - ys[i]) * (x - xs[i]) / (xs[i + 1] - xs[i]);
        }
        return ys[ys.length - 1];
    }
}
