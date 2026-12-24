package com.oso.gameconsolehome.themes.ps2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import com.oso.gameconsolehome.core.Idle;
import com.oso.gameconsolehome.core.IntroTime;
import com.oso.gameconsolehome.core.Tween;
import com.oso.gameconsolehome.core.WatchNext;
import com.oso.gameconsolehome.themes.ps2.Ps2Model.Device;
import com.oso.gameconsolehome.themes.ps2.Ps2Model.Save;
import com.oso.gameconsolehome.themes.ps2.Ps2Model.Setting;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;

/**
 * The PlayStation 2's system menu (OSDSYS): the startup's towers, the main menu's ring of lights, the
 * Browser (devices, a memory card's saves, an opened save), System Configuration with its crystal clock,
 * and Version Information. Drawn in a 1280 x 720 space laid out from console captures.
 * The theme shows it through a CRT ({@link Crt}).
 * Every change of screen goes through black, as the console's do, except the ones that don't on the
 * console either (the main menu's own words, and System Configuration growing out of the ring).
 */
final class Ps2View extends View {
    interface Listener {
        void move();

        void enter();

        void back();

        /** System Configuration's item changed. */
        void cube();

        void openDisc(Device d);

        void start(Save s);

        void verb(Save s, String verb);

        void setting(Setting s);

        /** The startup reached the menu (played through or skipped). */
        void introDone();
    }

    enum Screen { BOOT, MAIN, VERSION, DEVICES, CARD, SAVE, CONFIG, OPTIONS }

    static final float W = 1280, H = 720;
    /** Ink, sampled from captures: title yellow, cursor cyan, values white, the unchosen word grey. */
    private static final int YELLOW = Color.rgb(224, 232, 74), CYAN = Color.rgb(70, 200, 245), WHITE = Color.rgb(236, 236, 240),
            GREY = Color.rgb(96, 96, 100), DIM = Color.rgb(150, 150, 156);
    private static final int X_BLUE = Color.rgb(129, 151, 236), O_RED = Color.rgb(232, 80, 94), T_GREEN = Color.rgb(63, 196, 142),
            S_PINK = Color.rgb(239, 138, 217);
    /** Main menu: the words' centre and baselines, and where the ring sits beside each. */
    private static final float MENU_X = 864, RING_X = 525;
    private static final float[] MENU_Y = {355, 407};
    /** Where the crystal clock (and the ring in it) sits. */
    private static final float CRYSTAL_X = 520, CRYSTAL_Y = 360;
    private static final float HINT_Y = 672;
    private static final float TEXT_SCALE = 0.86f;
    private static final int GRID_COLS = 5, GRID_ROWS = 4;
    /** A memory card standing in the device row: its size in world units and its face's in layout pixels. */
    private static final float CARD_W = 0.815f, CARD_H = 0.605f, CARD_T = 0.11f, FACE_W = 140, FACE_H = 104;
    /**
     * How far back the cards lean (radians): nearly upright, so the camera above sees the top of the slab
     * as well as its face; the chosen one sways this far either way.
     */
    private static final float CARD_TILT = 0.12f, CARD_SWAY = 0.4f;
    /** A disc in the device row: its width and how high it hangs over the floor. */
    private static final float DISC = 0.82f, DISC_UP = 0.3f;

    private final Listener listener;
    private final WatchNext watchNext;
    private final Typeface face;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint add = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final Matrix matrix = new Matrix();
    private final Camera camera = new Camera();
    private final Stage stage = new Stage();
    private final Solid card = Solid.box(CARD_W, CARD_H, CARD_T);
    private final Solid.Look cardSides = new Solid.Look(Color.rgb(46, 46, 48), false);
    private final float[] spot = new float[3], cardCorners = new float[8];
    private final Orbs orbs = new Orbs();
    private final Towers towers = new Towers();
    private final Crystal crystal = new Crystal();
    private final Backdrops grounds = new Backdrops();
    private final Bitmap bloom;
    /** Made once: a card's face, a disc's sheen, the dark well behind the crystal clock, the clocks. */
    private final Shader cardFace = new LinearGradient(0, -52, 0, 52, Color.rgb(78, 78, 78), Color.rgb(44, 44, 44), Shader.TileMode.CLAMP);
    private final Shader bookmarkCardFace = new LinearGradient(0, -52, 0, 52, Color.rgb(122, 92, 42), Color.rgb(58, 42, 22), Shader.TileMode.CLAMP);
    private final Shader discSheen = new SweepGradient(0, 0,
            new int[] {Color.rgb(40, 50, 120), Color.rgb(170, 175, 200), Color.rgb(80, 200, 220), Color.rgb(200, 120, 220),
                    Color.rgb(40, 50, 120), Color.rgb(180, 180, 200), Color.rgb(40, 50, 120)}, null);
    private final Shader dvdSheen = new SweepGradient(0, 0,
            new int[] {Color.rgb(170, 118, 28), Color.rgb(245, 222, 130), Color.rgb(210, 120, 200), Color.rgb(95, 210, 240),
                    Color.rgb(170, 118, 28), Color.rgb(245, 210, 120), Color.rgb(170, 118, 28)}, null);
    private final Shader well = new RadialGradient(CRYSTAL_X, CRYSTAL_Y, 300, Color.argb(150, 8, 6, 18), 0, Shader.TileMode.CLAMP);
    private final Shader updownShade = new LinearGradient(0, -22, 0, 22, Color.rgb(240, 240, 245), Color.rgb(120, 120, 130),
            Shader.TileMode.CLAMP);
    private final SimpleDateFormat dayFormat = new SimpleDateFormat("yyyy/MM/dd", Locale.US),
            saveFormat = new SimpleDateFormat("yyyy/MM/dd   H:mm:ss", Locale.US);
    private final SimpleDateFormat clock24 = new SimpleDateFormat("HH:mm:ss", Locale.US), clock12 = new SimpleDateFormat("h:mm:ss", Locale.US);
    private final Date date = new Date();
    private final float big, mid, small, hintSize, sceSize;

    private Screen screen = Screen.MAIN;
    private long enteredAt, bootAt;
    /** The screen going (through black), and when it started going; the screen after the black. */
    private Screen next;
    private long outAt, outMs, holdMs, inMs;
    /** Main menu and Version Information swap words in place: the screen whose words are leaving. */
    private Screen swapFrom;
    private long swapAt;
    /** The main menu came back from black: the lights gather before the words. */
    private boolean gathering;
    private boolean pressed, display;

    final Tween curtain = new Tween();

    // ---------------------------------------------------------------- content

    private List<Device> devices = new ArrayList<>();
    private List<Setting> config = new ArrayList<>(), options = new ArrayList<>();
    private String[][] version = new String[0][];
    private int menu, device, save, top, verb, verbScroll, item, option, versionRow;
    private static final int VERB_VISIBLE = 4;
    private final List<String> verbs = new ArrayList<>();
    private final Tween itemScroll = new Tween();
    private int itemFrom;
    private String freeSpace = "";

    Ps2View(Context c, Listener l, WatchNext watchNext) {
        super(c);
        listener = l;
        this.watchNext = watchNext;
        face = font(c);
        text.setTypeface(face);
        outline.setTypeface(face);
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeJoin(Paint.Join.ROUND);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        add.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        // measured on captures, then set a little smaller to sit comfortably on a big TV
        big = fit("System Configuration", 617) * TEXT_SCALE;
        mid = fit("Memory Card (PS2)/1", 450) * TEXT_SCALE;
        small = fit("Version Information", 300) * TEXT_SCALE;
        hintSize = fit("Enter", 120) * TEXT_SCALE;
        // 352 px of the capture's 640, bold, before the stretch
        text.setFakeBoldText(true);
        sceSize = fit(SCE, 704 / STRETCH);
        text.setFakeBoldText(false);
        bloom = bloomSprite();
        curtain.set(0);
        itemScroll.set(1);
        orbs.place(RING_X, MENU_Y[0] - 10);
        setFocusable(true);
    }

    private static Typeface font(Context c) {
        try {
            return Typeface.createFromAsset(c.getAssets(), "xmb/fonts/rodin.ttf");
        } catch (RuntimeException e) {
            return Typeface.SANS_SERIF;
        }
    }

    /** The size that keeps s within width, no larger than size. */
    private float fitTo(String s, float size, float width) {
        text.setTextSize(size);
        float w = text.measureText(s);
        return w <= width ? size : size * width / w;
    }

    private float fit(String sample, float width) {
        text.setTextSize(100);
        return 100 * width / text.measureText(sample);
    }

    /** Shows these devices, keeping the pointer on the device and save it was on where they're still there. */
    void setDevices(List<Device> d) {
        Device wasDevice = currentDevice();
        Save wasSave = currentSave();
        devices = d;
        device = keep(d, wasDevice, device, (a, b) -> a.kind == b.kind && a.name.equals(b.name));
        Device now = currentDevice();
        if (now != null) save = keep(now.saves, wasSave, save, (a, b) -> a.pkg.equals(b.pkg) && a.label.equals(b.label));
        clampSave();
        Save nowSave = currentSave();
        boolean same = wasSave != null && nowSave != null && wasSave.pkg.equals(nowSave.pkg) && wasSave.label.equals(nowSave.label);
        if (screen == Screen.SAVE && !same) screen = Screen.CARD;
        invalidate();
    }

    /** Where was is in the new list, or the old index held to the list's end. */
    private static <T> int keep(List<T> list, T was, int index, BiPredicate<T, T> same) {
        if (was != null) for (int i = 0; i < list.size(); i++) if (same.test(list.get(i), was)) return i;
        return Math.max(0, Math.min(index, list.size() - 1));
    }

    void setSettings(List<Setting> c, List<Setting> o) {
        config = c;
        options = o;
        item = Math.min(item, Math.max(0, c.size() - 1));
        option = Math.min(option, Math.max(0, o.size() - 1));
    }

    void setVersion(String[][] rows) { version = rows; }

    void setFreeSpace(String s) { freeSpace = s; }

    private Device currentDevice() { return devices.isEmpty() ? null : devices.get(Math.min(device, devices.size() - 1)); }

    private Save currentSave() {
        Device d = currentDevice();
        return d == null || d.saves.isEmpty() ? null : d.saves.get(Math.min(save, d.saves.size() - 1));
    }

    private void clampSave() {
        Device d = currentDevice();
        int n = d == null ? 0 : d.saves.size();
        save = Math.max(0, Math.min(save, n - 1));
        int row = save / GRID_COLS;
        if (row < top) top = row;
        if (row >= top + GRID_ROWS) top = row - GRID_ROWS + 1;
        top = Math.max(0, top);
    }

    // ---------------------------------------------------------------- flow

    /** The startup, from the top. */
    void playIntro() {
        screen = Screen.BOOT;
        bootAt = enteredAt = SystemClock.uptimeMillis();
        next = null;
        orbs.alpha = 0;
        orbs.gather = 0;
        orbs.spread = 1;
        menu = 0;
        orbs.place(RING_X, MENU_Y[0] - 10);
        invalidate();
    }

    /** Leave the startup for the menu, the lights gathering as they would have. */
    void skipIntro() {
        if (screen != Screen.BOOT) return;
        bootAt = Math.min(bootAt, SystemClock.uptimeMillis() - 7000);
        invalidate();
    }

    private void go(Screen to, long out, long hold, long in) {
        if (next != null) return;
        next = to;
        outAt = SystemClock.uptimeMillis();
        outMs = out;
        holdMs = hold;
        inMs = in;
        invalidate();
    }

    /** Switch now, starting the screen's own entrance. */
    private void enter(Screen to, long now) {
        Screen from = screen;
        screen = to;
        enteredAt = now;
        if (to == Screen.MAIN) {
            gathering = from != Screen.VERSION && from != Screen.BOOT;
            if (gathering) {
                orbs.place(RING_X, MENU_Y[menu] - 10);
                orbs.spread = 1;
                orbs.gather = 0;
                orbs.alpha = 0;
            }
        }
        if (to == Screen.CONFIG && from == Screen.MAIN) orbs.moveTo(CRYSTAL_X, CRYSTAL_Y, now);
        if (to == Screen.CONFIG && from == Screen.OPTIONS) enteredAt = now - 2000;
        if (to == Screen.OPTIONS) enteredAt = now - 2000;
        if (to == Screen.SAVE) {
            verb = 0;
            verbScroll = 0;
            Save s = currentSave();
            verbs.clear();
            verbs.add(s != null && s.watchNext != null ? "Play" : "Start");
            if (s != null && s.watchNext == null) {
                if (s.appQueue != null) {
                    int lim = Math.min(2, s.appQueue.size());
                    for (int i = 0; i < lim; i++) verbs.add("Resume: " + s.appQueue.get(i).title);
                }
                for (String v : com.oso.gameconsolehome.core.AppActions.choices(s.removable)) verbs.add(v);
            }
        }
    }

    /** The veil over the picture now (black between screens), and the switch at the middle. */
    private float veil(long now) {
        if (next == null) return 0;
        long e = now - outAt;
        if (e < outMs) return e / (float) outMs;
        if (screen != next) enter(next, outAt + outMs + holdMs);
        if (e < outMs + holdMs) return 1;
        if (e < outMs + holdMs + inMs) return 1 - (e - outMs - holdMs) / (float) inMs;
        next = null;
        return 0;
    }

    // ---------------------------------------------------------------- input

    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (screen == Screen.BOOT) {
            if (down && e.getRepeatCount() == 0) skipIntro();
            return true;
        }
        if (next != null) return true;
        if (display) {
            if (down && e.getRepeatCount() == 0) {
                display = false;
                invalidate();
            }
            return true;
        }
        if (isEnter(k)) {
            if (down && e.getRepeatCount() == 0) pressed = true;
            if (!down && pressed) {
                pressed = false;
                if (!e.isCanceled()) confirm();
            }
            return true;
        }
        if (!down) return k != KeyEvent.KEYCODE_HOME;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP: return arrow(0, -1);
            case KeyEvent.KEYCODE_DPAD_DOWN: return arrow(0, 1);
            case KeyEvent.KEYCODE_DPAD_LEFT: return arrow(-1, 0);
            case KeyEvent.KEYCODE_DPAD_RIGHT: return arrow(1, 0);
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE:
                back();
                return true;
            case KeyEvent.KEYCODE_MENU: case KeyEvent.KEYCODE_BUTTON_Y: case KeyEvent.KEYCODE_PROG_GREEN:
                triangle();
                return true;
            case KeyEvent.KEYCODE_BUTTON_X: case KeyEvent.KEYCODE_PROG_YELLOW:
                if (screen == Screen.CONFIG || screen == Screen.OPTIONS) {
                    display = true;
                    invalidate();
                }
                return true;
            default:
                return false;
        }
    }

    private static boolean isEnter(int k) {
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_BUTTON_A
                || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    private boolean arrow(int dx, int dy) {
        long now = SystemClock.uptimeMillis();
        switch (screen) {
            case MAIN: {
                int to = Math.max(0, Math.min(1, menu + dy));
                if (to != menu) {
                    menu = to;
                    orbs.moveTo(RING_X, MENU_Y[menu] - 10, now);
                    listener.move();
                }
                break;
            }
            case VERSION: {
                int to = Math.max(0, Math.min(version.length - 1, versionRow + dy));
                if (to != versionRow) {
                    versionRow = to;
                    listener.move();
                }
                break;
            }
            case DEVICES: {
                int to = Math.max(0, Math.min(devices.size() - 1, device + dx));
                if (to != device) {
                    device = to;
                    save = 0;
                    top = 0;
                    listener.move();
                }
                break;
            }
            case CARD: {
                Device d = currentDevice();
                if (d == null || d.saves.isEmpty()) break;
                int col = save % GRID_COLS, to = save;
                if (dx != 0 && col + dx >= 0 && col + dx < GRID_COLS) to = save + dx;
                if (dy != 0) to = save + dy * GRID_COLS;
                if (to >= 0 && to < d.saves.size() && to != save) {
                    save = to;
                    clampSave();
                    listener.move();
                }
                break;
            }
            case SAVE: {
                int to = Math.max(0, Math.min(verbs.size() - 1, verb + dy));
                if (to != verb) {
                    verb = to;
                    if (verb < verbScroll) verbScroll = verb;
                    if (verb >= verbScroll + VERB_VISIBLE) verbScroll = verb - VERB_VISIBLE + 1;
                    listener.move();
                }
                break;
            }
            case CONFIG:
            case OPTIONS: {
                List<Setting> l = screen == Screen.CONFIG ? config : options;
                if (l.isEmpty()) break;
                int at = screen == Screen.CONFIG ? item : option;
                if (dy != 0) {
                    int to = Math.floorMod(at + dy, l.size());
                    itemFrom = at;
                    if (screen == Screen.CONFIG) item = to;
                    else option = to;
                    itemScroll.set(0);
                    itemScroll.to(dy, 267, Tween.EASE);
                    listener.cube();
                } else {
                    Setting s = l.get(at);
                    if (s.choices != null) {
                        s.choice = Math.floorMod(s.choice + dx, s.choices.length);
                        listener.move();
                    }
                }
                break;
            }
            default:
                break;
        }
        invalidate();
        return true;
    }

    private void confirm() {
        switch (screen) {
            case MAIN:
                listener.enter();
                if (menu == 0) go(Screen.DEVICES, 800, 300, 550);
                else enter(Screen.CONFIG, SystemClock.uptimeMillis());
                break;
            case VERSION:
                break;
            case DEVICES: {
                Device d = currentDevice();
                if (d == null) break;
                listener.enter();
                if (d.kind == Device.Kind.DISC) listener.openDisc(d);
                else go(Screen.CARD, 250, 150, 400);
                break;
            }
            case CARD: {
                Save s = currentSave();
                if (s != null) {
                    listener.enter();
                    listener.start(s);
                }
                break;
            }
            case SAVE: {
                Save s = currentSave();
                if (s == null) break;
                listener.enter();
                String v = verbs.get(verb);
                if (v.equals("Start") || v.equals("Play")) listener.start(s);
                else listener.verb(s, v);
                break;
            }
            case CONFIG:
                if (!config.isEmpty()) {
                    listener.enter();
                    listener.setting(config.get(item));
                }
                break;
            case OPTIONS:
                if (!options.isEmpty()) {
                    listener.enter();
                    listener.setting(options.get(option));
                }
                break;
            default:
                break;
        }
        invalidate();
    }

    private void back() {
        long now = SystemClock.uptimeMillis();
        switch (screen) {
            case VERSION:
                listener.back();
                swap(Screen.MAIN, now);
                break;
            case DEVICES:
                listener.back();
                go(Screen.MAIN, 450, 300, 1);
                break;
            case CARD:
                listener.back();
                go(Screen.DEVICES, 250, 150, 400);
                break;
            case SAVE:
                listener.back();
                go(Screen.CARD, 250, 150, 400);
                break;
            case CONFIG:
                listener.back();
                go(Screen.MAIN, 600, 300, 1);
                break;
            case OPTIONS:
                listener.back();
                go(Screen.CONFIG, 250, 150, 400);
                break;
            default:
                break;
        }
    }

    private void triangle() {
        long now = SystemClock.uptimeMillis();
        switch (screen) {
            case MAIN:
                listener.enter();
                versionRow = 0;
                swap(Screen.VERSION, now);
                break;
            case CARD:
                if (currentSave() != null) {
                    listener.enter();
                    go(Screen.SAVE, 250, 150, 400);
                }
                break;
            case CONFIG:
                listener.enter();
                go(Screen.OPTIONS, 250, 150, 400);
                break;
            default:
                break;
        }
    }

    /** Main menu and Version Information: the ring stays, only the words change. */
    private void swap(Screen to, long now) {
        swapFrom = screen;
        swapAt = now;
        enter(to, now);
        invalidate();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        curtain.step(now);
        itemScroll.step(now);
        float veil = veil(now);
        canvas.drawColor(Color.BLACK);
        canvas.save();
        canvas.scale(getWidth() / W, getHeight() / H);
        switch (screen) {
            case BOOT: drawBoot(canvas, now); break;
            case MAIN: case VERSION: drawMenu(canvas, now, veil); break;
            case DEVICES: drawDevices(canvas, now); break;
            case CARD: drawCard(canvas, now, 1); break;
            case SAVE: drawSave(canvas, now); break;
            case CONFIG: case OPTIONS: drawConfig(canvas, now); break;
        }
        float black = Math.max(veil, curtain.value);
        if (black > 0) canvas.drawColor(Color.argb(Math.round(255 * Math.min(1, black)), 0, 0, 0));
        canvas.restore();
        Idle.nextFrame(this, curtain);
    }

    // ------------------------------------------------ the startup

    private static final String SCE = "Sony Computer Entertainment";
    /** A 4:3 picture stretched across a 16:9 screen. */
    private static final float STRETCH = 4 / 3f;

    private void drawBoot(Canvas c, long now) {
        float t = IntroTime.at((now - bootAt) / 1000f);
        // the towers are drawn in the console's 640 x 480 and stretched to the screen, as a PS2 fills a 16:9 set
        if (Towers.showing(t)) {
            c.save();
            c.scale(W / 640f, H / 480f);
            towers.draw(c, t, getWidth() / 640f, getHeight() / 480f);
            c.restore();
        }
        // the maker's name, measured on the capture: in from 2.4 s to 2.7 s, out from 4.5 s to 4.7 s
        float words = ramp(t, 2.4f, 2.7f) * (1 - ramp(t, 4.5f, 4.7f));
        if (words > 0) {
            text.setFakeBoldText(true);
            text.setTextScaleX(STRETCH);
            outline.setTextScaleX(STRETCH);
            label(c, SCE, 632, 366, sceSize, WHITE, words, Paint.Align.CENTER);
            text.setTextScaleX(1);
            outline.setTextScaleX(1);
            text.setFakeBoldText(false);
        }
        // the lights: sparks in the dark that find each other and make the ring
        orbs.alpha = ramp(t, 6.1f, 6.6f);
        orbs.gather = ease(ramp(t, 6.3f, 8.25f));
        orbs.trails = orbs.gather;
        orbs.draw(c, now);
        float menuWords = ramp(t, 8.3f, 8.6f);
        if (menuWords > 0) {
            drawMainWords(c, menuWords);
            hint(c, 'x', "Enter", 450, menuWords);
            hint(c, 't', "Version", 1025, menuWords);
        }
        if (t >= 8.6f) {
            screen = Screen.MAIN;
            enteredAt = now - 2000;
            gathering = false;
            orbs.alpha = orbs.gather = orbs.trails = 1;
            listener.introDone();
        }
    }

    // ------------------------------------------------ main menu and Version Information

    private void drawMenu(Canvas c, long now, float veil) {
        long e = now - enteredAt;
        float words = 1;
        if (gathering && screen == Screen.MAIN) {
            orbs.alpha = ramp(e, 0, 400);
            orbs.gather = ease(ramp(e, 0, 1100));
            orbs.trails = orbs.gather;
            words = ramp(e, 850, 1250);
            if (e > 1250) gathering = false;
        }
        // leaving for the Browser: the ring pulls in and goes out
        if (next == Screen.DEVICES) {
            float p = Math.min(1, veil * 1.1f);
            orbs.spread = 1 - 0.7f * p;
            orbs.alpha = 1 - p;
        } else if (!gathering) {
            orbs.spread = 1;
            orbs.alpha = 1;
        }
        orbs.draw(c, now);
        float in = 1, out = 0;
        if (swapFrom != null) {
            long s = now - swapAt;
            out = 1 - ramp(s, 0, 220);
            in = ramp(s, 220, 480);
            if (s > 480) swapFrom = null;
        }
        if (swapFrom != null && out > 0) {
            if (swapFrom == Screen.MAIN) drawMainWords(c, out);
            else drawVersionWords(c, out);
        }
        float a = words * in;
        if (screen == Screen.MAIN) {
            drawMainWords(c, a);
            hint(c, 'x', "Enter", 450, a);
            hint(c, 't', "Version", 1025, a);
        } else {
            drawVersionWords(c, a);
            hint(c, 'o', "Back", 450, a);
        }
    }

    private void drawMainWords(Canvas c, float a) {
        label(c, "Browser", MENU_X, MENU_Y[0], big, menu == 0 ? CYAN : GREY, a, Paint.Align.CENTER);
        label(c, "System Configuration", MENU_X, MENU_Y[1], big, menu == 1 ? CYAN : GREY, a, Paint.Align.CENTER);
    }

    private void drawVersionWords(Canvas c, float a) {
        label(c, "Version Information", 890, 262, small, YELLOW, a, Paint.Align.CENTER);
        for (int i = 0; i < version.length; i++) {
            float y = 340 + i * 36;
            boolean on = i == versionRow;
            label(c, version[i][0], 878, y, small, on ? CYAN : DIM, a, Paint.Align.RIGHT);
            label(c, version[i][1], 904, y, Math.min(small, fitTo(version[i][1], small, W - 40 - 904)), on ? CYAN : WHITE, a,
                    Paint.Align.LEFT);
        }
    }

    // ------------------------------------------------ Browser

    private void drawDevices(Canvas c, long now) {
        grounds.draw(c, grounds.fog, 1);
        label(c, "PS2", 50, 100, mid, WHITE, 1, Paint.Align.LEFT);
        Device cur = currentDevice();
        if (cur != null) {
            deviceName(c, cur.name, 1235, 100, YELLOW);
            if (!cur.sub.isEmpty()) label(c, cur.sub, 1235, 140, mid * 0.82f, YELLOW, 1, Paint.Align.RIGHT);
        }
        int n = devices.size();
        float gap = n <= 3 ? 310 : 220;
        float x0 = W / 2 - (n - 1) * gap / 2;
        // more than fit: the row slides to keep the chosen one on screen
        if ((n - 1) * gap > 980) {
            x0 = 150;
            float at = x0 + device * gap;
            if (at > 1130) x0 -= at - 1130;
        }
        // the row stands on the Browser's floor: placed in layout pixels where its middle is, then on the floor
        float unit = stage.project(0, CARD_H / 2, Stage.DEVICE_Z, spot);
        for (int i = 0; i < n; i++) {
            Device d = devices.get(i);
            float x = (x0 + i * gap - Stage.CX) / unit;
            boolean on = i == device;
            if (d.kind == Device.Kind.CARD) drawMemoryCard(c, x, on ? CARD_SWAY * (float) Math.sin(now % 6000 / 6000.0 * Math.PI * 2) : 0, d.bookmarks);
            else drawDisc(c, x, on, d.dvd, now);
            if (on) {
                float s = stage.project(x, CARD_H / 2, Stage.DEVICE_Z, spot);
                glow(c, spot[0], spot[1] + 4, 175 * s / unit, 0.9f + 0.1f * (float) Math.sin(now / 300.0));
            }
        }
        hint(c, 'x', "Enter", 450, 1);
        hint(c, 'o', "Back", 693, 1);
    }

    /** "Memory Card (PS2)/1", with "(PS2)" set smaller, right-aligned at x. */
    private void deviceName(Canvas c, String name, float x, float y, int colour) {
        int at = name.indexOf("(PS2)");
        if (at < 0) {
            label(c, name, x, y, mid, colour, 1, Paint.Align.RIGHT);
            return;
        }
        String a = name.substring(0, at), b = "(PS2)", d = name.substring(at + 5);
        text.setTextSize(mid);
        float wa = text.measureText(a), wd = text.measureText(d);
        text.setTextSize(mid * 0.72f);
        float wb = text.measureText(b);
        float left = x - wa - wb - wd;
        label(c, a, left, y, mid, colour, 1, Paint.Align.LEFT);
        label(c, b, left + wa, y, mid * 0.72f, colour, 1, Paint.Align.LEFT);
        label(c, d, left + wa + wb, y, mid, colour, 1, Paint.Align.LEFT);
    }

    /**
     * The PS2 memory card on the floor at x, leaning back and turned yaw: a dark slab, its top and sides lit
     * as the camera above sees them, its face (notch and label recess) mapped onto the front.
     */
    private void drawMemoryCard(Canvas c, float x, float yaw, boolean bookmarks) {
        Stage.toCamera(x, CARD_H / 2, Stage.DEVICE_Z, spot);
        if (!card.place(Stage.standing(CARD_TILT, yaw), spot[0], spot[1], spot[2], Stage.F, Stage.CX, Stage.CY)) return;
        card.draw(c, cardSides, 1);
        // the box's first face is its front
        if (!card.corners(0, cardCorners) || !stage.onto(cardCorners, FACE_W, FACE_H, matrix)) return;
        c.save();
        c.concat(matrix);
        float w = FACE_W, h = FACE_H;
        fill.setShader(bookmarks ? bookmarkCardFace : cardFace);
        rect.set(-w / 2, -h / 2, w / 2, h / 2);
        c.drawRect(rect, fill);
        fill.setShader(null);
        fill.setColor(Color.rgb(36, 36, 36));
        rect.set(-w / 2 + 10, 2, w / 2 - 10, h / 2 - 12);
        c.drawRoundRect(rect, 3, 3, fill);
        line.setStrokeWidth(1.5f);
        line.setColor(Color.argb(90, 255, 255, 255));
        c.drawLine(-w / 2 + 10, 2, w / 2 - 10, 2, line);
        path.rewind();
        path.moveTo(-14, -h / 2 + 2);
        path.lineTo(14, -h / 2 + 2);
        path.lineTo(0, -h / 2 + 12);
        path.close();
        fill.setColor(Color.rgb(30, 30, 30));
        c.drawPath(path, fill);
        c.restore();
    }

    /** A disc hung flat over the floor at x: silver (or gold DVD-Video) with sheen and hub; turns while chosen. */
    private void drawDisc(Canvas c, float x, boolean spinning, boolean dvd, long now) {
        float r = 70;
        if (!stage.flat(x, DISC_UP, Stage.DEVICE_Z, DISC, DISC, 2 * r, 2 * r, matrix)) return;
        c.save();
        c.concat(matrix);
        float turn = spinning ? now % 4000 / 4000f * 360 : 0;
        c.rotate(turn);
        fill.setShader(dvd ? dvdSheen : discSheen);
        c.drawCircle(0, 0, r, fill);
        fill.setShader(null);
        fill.setColor(dvd ? Color.argb(150, 38, 22, 8) : Color.argb(140, 10, 10, 30));
        c.drawCircle(0, 0, r * 0.36f, fill);
        fill.setColor(Color.rgb(20, 20, 20));
        c.drawCircle(0, 0, r * 0.12f, fill);
        line.setStrokeWidth(dvd ? 2.5f : 1.5f);
        line.setColor(dvd ? Color.argb(200, 255, 232, 145) : Color.argb(110, 255, 255, 255));
        c.drawCircle(0, 0, r, line);
        c.restore();
    }

    private void drawCard(Canvas c, long now, float alpha) {
        grounds.draw(c, grounds.fog, 1);
        Device d = currentDevice();
        if (d == null) return;
        deviceNameLeft(c, d.name, 50, 100, alpha);
        label(c, freeSpace, 50, 138, mid * 0.85f, WHITE, alpha, Paint.Align.LEFT);
        Save cur = currentSave();
        if (cur != null) {
            float titleSize = fitTo(cur.title[0], mid, 720);
            label(c, cur.title[0], 1235, 100, titleSize, YELLOW, alpha, Paint.Align.RIGHT);
            if (!cur.title[1].isEmpty()) {
                float subSize = fitTo(cur.title[1], mid * 0.85f, 720);
                label(c, cur.title[1], 1235, 143, subSize, YELLOW, alpha, Paint.Align.RIGHT);
            }
        }
        if (d.saves.isEmpty()) {
            label(c, "No data", W / 2, 380, mid, WHITE, alpha, Paint.Align.CENTER);
        } else {
            int first = top * GRID_COLS;
            // the saves stand in rows on the floor, back row first
            for (int i = first; i < Math.min(d.saves.size(), first + GRID_COLS * GRID_ROWS); i++) {
                int slot = i - first;
                float x = slot % GRID_COLS - (GRID_COLS - 1) / 2f, z = Stage.GRID_BACK - slot / GRID_COLS;
                boolean on = i == save;
                drawStandingIcon(c, d.saves.get(i), x, z, on, now, alpha);
                if (on && alpha >= 1) {
                    float s = stage.project(x, Stage.ICON / 2, z, spot);
                    glow(c, spot[0], spot[1] + 0.25f * s * Stage.ICON, 1.5f * s * Stage.ICON,
                            0.85f + 0.15f * (float) Math.sin(now / 280.0));
                }
            }
            int rows = (d.saves.size() + GRID_COLS - 1) / GRID_COLS;
            if (top > 0) arrowHead(c, W / 2, 128, true, alpha);
            if (top + GRID_ROWS < rows) arrowHead(c, W / 2, 618, false, alpha);
        }
        if (alpha >= 1) {
            hint(c, 'x', "Enter", 450, 1);
            hint(c, 'o', "Back", 693, 1);
            if (cur != null) hint(c, 't', "Options", 1020, 1);
        }
    }

    private void deviceNameLeft(Canvas c, String name, float x, float y, float alpha) {
        int at = name.indexOf("(PS2)");
        if (at < 0) {
            label(c, name, x, y, mid, WHITE, alpha, Paint.Align.LEFT);
            return;
        }
        String a = name.substring(0, at), d = name.substring(at + 5);
        text.setTextSize(mid);
        float wa = text.measureText(a);
        text.setTextSize(mid * 0.72f);
        float wb = text.measureText("(PS2)");
        label(c, a, x, y, mid, WHITE, alpha, Paint.Align.LEFT);
        label(c, "(PS2)", x + wa, y, mid * 0.72f, WHITE, alpha, Paint.Align.LEFT);
        label(c, d, x + wa + wb, y, mid, WHITE, alpha, Paint.Align.LEFT);
    }

    /**
     * An app's icon standing in for a save's 3D icon: the chosen one turns, as only the chosen one does. A
     * flat icon would vanish edge on, so it swings to and fro instead of spinning round.
     */
    private Bitmap saveArt(Save s) {
        if (s.watchNext != null && watchNext != null) {
            Bitmap art = watchNext.art(s.watchNext);
            if (art != null) return art;
        }
        return s.icon;
    }

    private void drawIcon(Canvas c, Save s, float x, float y, float size, boolean turning, long now, float alpha) {
        Bitmap bmp = saveArt(s);
        if (bmp == null) return;
        c.save();
        c.translate(x, y);
        if (turning) {
            float deg = 55 * (float) Math.sin(now % 4000 / 4000.0 * Math.PI * 2);
            camera.save();
            camera.rotateY(deg);
            camera.getMatrix(matrix);
            camera.restore();
            c.concat(matrix);
        }
        rect.set(-size / 2, -size / 2, size / 2, size / 2);
        img.setAlpha(Math.round(255 * alpha));
        WatchNext.drawCover(c, bmp, rect, img);
        c.restore();
    }

    /**
     * A save's icon standing on the floor at (x, z), upright and leaning away as the camera above sees it;
     * the chosen one swings to and fro about the upright (a flat icon would vanish edge on).
     */
    private void drawStandingIcon(Canvas c, Save s, float x, float z, boolean turning, long now, float alpha) {
        Bitmap bmp = saveArt(s);
        if (bmp == null) return;
        float yaw = turning ? (float) Math.toRadians(55 * Math.sin(now % 4000 / 4000.0 * Math.PI * 2)) : 0;
        int w = 160, h = 160;
        if (!stage.upright(x, Stage.ICON / 2, z, Stage.ICON, Stage.ICON, yaw, w, h, matrix)) return;
        c.save();
        c.concat(matrix);
        img.setAlpha(Math.round(255 * alpha));
        rect.set(-w / 2f, -h / 2f, w / 2f, h / 2f);
        WatchNext.drawCover(c, bmp, rect, img);
        c.restore();
    }

    private void drawSave(Canvas c, long now) {
        // the card behind, faint, under the save's own colours
        drawCard(c, now, 0.32f);
        Save s = currentSave();
        Device d = currentDevice();
        if (s == null || d == null) return;
        Backdrops.corners(c, s.corners(), 0.78f, img);
        img.setShader(null);
        img.setAlpha(255);
        drawIcon(c, s, 330, 445, 190, true, now, 1);
        deviceNameCentred(c, d.name, 865, 122);
        label(c, s.title[0], 865, 180, fitTo(s.title[0], mid * 1.05f, 680), YELLOW, 1, Paint.Align.CENTER);
        float y = 232;
        if (!s.title[1].isEmpty()) {
            label(c, s.title[1], 865, y, fitTo(s.title[1], mid * 0.9f, 680), YELLOW, 1, Paint.Align.CENTER);
            y += 52;
        } else {
            y += 4;
        }
        if (s.updated > 0) {
            date.setTime(s.updated);
            String when = saveFormat.format(date);
            label(c, when, 865, y, mid * 0.9f, WHITE, 1, Paint.Align.CENTER);
            y += 38;
        }
        if (s.sizeKb > 0) label(c, NumberFormat.getIntegerInstance(Locale.US).format(s.sizeKb) + " KB", 865, y, mid * 0.9f, WHITE, 1,
                Paint.Align.CENTER);
        int vEnd = Math.min(verbs.size(), verbScroll + VERB_VISIBLE);
        if (verbScroll > 0) arrowHead(c, 865, 378, true, 1);
        for (int i = verbScroll; i < vEnd; i++) {
            boolean on = i == verb;
            String v = verbs.get(i);
            float baseSize = on ? big * 0.92f : big * 0.82f;
            float fitted = fitTo(v, baseSize, 660);
            label(c, v, 865, 418 + (i - verbScroll) * 54, fitted, on ? CYAN : WHITE, 1, Paint.Align.CENTER);
        }
        if (vEnd < verbs.size()) arrowHead(c, 865, 418 + VERB_VISIBLE * 54 - 22, false, 1);
        hint(c, 'x', "Enter", 450, 1);
        hint(c, 'o', "Back", 693, 1);
    }

    private void deviceNameCentred(Canvas c, String name, float cx, float y) {
        text.setTextSize(mid);
        float w = text.measureText(name.replace("(PS2)", ""));
        text.setTextSize(mid * 0.72f);
        w += name.contains("(PS2)") ? text.measureText("(PS2)") : 0;
        deviceNameLeft(c, name, cx - w / 2, y, 1);
    }

    // ------------------------------------------------ System Configuration

    private void drawConfig(Canvas c, long now) {
        long e = now - enteredAt;
        long wall = System.currentTimeMillis();
        boolean opts = screen == Screen.OPTIONS;
        float ground = ramp(e, 260, 900);
        grounds.draw(c, grounds.nebula, ground);
        // a dark well behind the clock
        fill.setShader(well);
        fill.setAlpha(Math.round(255 * ground));
        c.drawRect(0, 0, W, H, fill);
        fill.setShader(null);
        float grow = ease(ramp(e, 100, 860));
        float cubes = opts || display ? 0 : ease(ramp(e, 980, 1650));
        orbs.spread = 0.9f;
        orbs.alpha = 1;
        orbs.gather = 1;
        crystal.draw(c, CRYSTAL_X, CRYSTAL_Y, grow, 0, -1, wall);
        orbs.draw(c, now);
        crystal.draw(c, CRYSTAL_X, CRYSTAL_Y, 0, cubes, item % 5, wall);
        // the main menu's words, leaving
        if (e < 260 && !opts) drawMainWords(c, 1 - e / 260f);
        if (display) return;
        float words = ramp(e, 1450, 1700);
        if (words <= 0) return;
        date.setTime(wall);
        label(c, dayFormat.format(date), 50, 92, mid * 0.95f, WHITE, words, Paint.Align.LEFT);
        String clock = (android.text.format.DateFormat.is24HourFormat(getContext()) ? clock24 : clock12).format(date);
        label(c, clock, 1237, 92, mid * 0.95f, WHITE, words, Paint.Align.RIGHT);
        List<Setting> l = opts ? options : config;
        label(c, opts ? "Options" : "System Configuration", MENU_X, 312, big, YELLOW, words, Paint.Align.CENTER);
        if (!l.isEmpty()) {
            int at = opts ? option : item;
            float p = itemScroll.to == 0 ? 1 : Math.abs(itemScroll.value);
            float dir = Math.signum(itemScroll.to);
            if (p < 1) drawSetting(c, l.get(itemFrom), -dir * 40 * p, words * (1 - p), opts);
            drawSetting(c, l.get(at), dir * 40 * (1 - p), words * (p < 1 ? p : 1), opts);
            if (l.size() > 1) updown(c, 1212, 392, words);
        }
        hint(c, 's', "Display", 72, words);
        hint(c, 'x', "Enter", 450, words);
        hint(c, 'o', "Back", 693, words);
        if (!opts) hint(c, 't', "Options", 1020, words);
    }

    private void drawSetting(Canvas c, Setting s, float dy, float a, boolean opts) {
        if (a <= 0) return;
        label(c, s.label, MENU_X, 402 + dy, big, opts ? WHITE : CYAN, a, Paint.Align.CENTER);
        String v = s.shown();
        label(c, v, MENU_X, 468 + dy, big, opts || s.choices != null ? CYAN : WHITE, a, Paint.Align.CENTER);
        if (s.choices != null && s.choices.length > 1) {
            text.setTextSize(big);
            float half = text.measureText(v) / 2 + 34;
            triangleHead(c, MENU_X - half, 455 + dy, -1, a);
            triangleHead(c, MENU_X + half, 455 + dy, 1, a);
        }
    }

    // ---------------------------------------------------------------- pieces

    /** OSD text: plain, with the console's thin dark edge. */
    private void label(Canvas c, String s, float x, float y, float size, int colour, float alpha, Paint.Align align) {
        if (alpha <= 0.01f || s == null || s.isEmpty()) return;
        text.setTextSize(size);
        text.setTextAlign(align);
        text.setLetterSpacing(0.03f);
        outline.setTextSize(size);
        outline.setTextAlign(align);
        outline.setLetterSpacing(0.03f);
        outline.setFakeBoldText(text.isFakeBoldText());
        outline.setStrokeWidth(size * 0.09f);
        outline.setColor(Color.argb(Math.round(150 * alpha), 0, 0, 0));
        c.drawText(s, x + 1, y + 1, outline);
        text.setColor(colour);
        text.setAlpha(Math.round(255 * alpha));
        c.drawText(s, x, y, text);
    }

    /** A button hint: the outline glyph in its colour on a dark disc, then the word. */
    private void hint(Canvas c, char glyph, String word, float x, float alpha) {
        if (alpha <= 0.01f) return;
        float y = HINT_Y - 11, r = 15;
        fill.setShader(null);
        fill.setColor(Color.argb(Math.round(150 * alpha), 30, 30, 36));
        c.drawCircle(x, y, r + 3, fill);
        line.setStrokeWidth(3);
        int a = Math.round(255 * alpha);
        switch (glyph) {
            case 'x':
                line.setColor(X_BLUE);
                line.setAlpha(a);
                c.drawLine(x - r * 0.62f, y - r * 0.62f, x + r * 0.62f, y + r * 0.62f, line);
                c.drawLine(x - r * 0.62f, y + r * 0.62f, x + r * 0.62f, y - r * 0.62f, line);
                break;
            case 'o':
                line.setColor(O_RED);
                line.setAlpha(a);
                c.drawCircle(x, y, r * 0.66f, line);
                break;
            case 't':
                line.setColor(T_GREEN);
                line.setAlpha(a);
                path.rewind();
                path.moveTo(x, y - r * 0.7f);
                path.lineTo(x + r * 0.72f, y + r * 0.5f);
                path.lineTo(x - r * 0.72f, y + r * 0.5f);
                path.close();
                c.drawPath(path, line);
                break;
            default:
                line.setColor(S_PINK);
                line.setAlpha(a);
                c.drawRect(x - r * 0.58f, y - r * 0.58f, x + r * 0.58f, y + r * 0.58f, line);
                break;
        }
        label(c, word, x + r + 20, HINT_Y, hintSize, WHITE, alpha, Paint.Align.LEFT);
    }

    /** The blue scroll mark above or below the grid. */
    private void arrowHead(Canvas c, float x, float y, boolean up, float alpha) {
        fill.setShader(null);
        fill.setColor(Color.argb(Math.round(230 * alpha), 30, 70, 230));
        path.rewind();
        float s = up ? -1 : 1;
        path.moveTo(x - 18, y - 9 * s);
        path.lineTo(x + 18, y - 9 * s);
        path.lineTo(x, y + 11 * s);
        path.close();
        c.drawPath(path, fill);
    }

    /** The white left or right mark beside a choice. */
    private void triangleHead(Canvas c, float x, float y, int dir, float alpha) {
        fill.setShader(null);
        fill.setColor(Color.argb(Math.round(240 * alpha), 240, 240, 245));
        path.rewind();
        path.moveTo(x + dir * 13, y);
        path.lineTo(x - dir * 9, y - 15);
        path.lineTo(x - dir * 9, y + 15);
        path.close();
        c.drawPath(path, fill);
    }

    /** The silver up-and-down mark beside System Configuration's item. */
    private void updown(Canvas c, float x, float y, float alpha) {
        fill.setShader(updownShade);
        fill.setAlpha(Math.round(255 * alpha));
        path.rewind();
        path.moveTo(0, -24);
        path.lineTo(20, -4);
        path.lineTo(-20, -4);
        path.close();
        path.moveTo(-20, 4);
        path.lineTo(20, 4);
        path.lineTo(0, 24);
        path.close();
        c.save();
        c.translate(x, y);
        c.drawPath(path, fill);
        c.restore();
        fill.setShader(null);
    }

    /** The soft white light under whatever is chosen in the Browser. */
    private void glow(Canvas c, float x, float y, float size, float strength) {
        rect.set(x - size / 2, y - size * 0.4f, x + size / 2, y + size * 0.4f);
        add.setAlpha(Math.round(255 * Math.min(1, strength)));
        c.drawBitmap(bloom, null, rect, add);
    }

    private static Bitmap bloomSprite() {
        int s = 128;
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(s / 2f, s / 2f, s / 2f,
                new int[] {Color.argb(250, 255, 255, 240), Color.argb(150, 255, 255, 235), Color.argb(0, 255, 255, 230)},
                new float[] {0, 0.35f, 1}, Shader.TileMode.CLAMP));
        new Canvas(b).drawCircle(s / 2f, s / 2f, s / 2f, p);
        return b;
    }

    private static float ramp(float t, float from, float to) { return Math.max(0, Math.min(1, (t - from) / (to - from))); }

    private static float ramp(long t, long from, long to) { return Math.max(0, Math.min(1, (t - from) / (float) (to - from))); }

    private static float ease(float t) { return t * t * (3 - 2 * t); }
}
