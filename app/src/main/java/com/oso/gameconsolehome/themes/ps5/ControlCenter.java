package com.oso.gameconsolehome.themes.ps5;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.Tween;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * The Control Center, on the PS button: the home dimmed behind a row of cards (here the two things last played)
 * and a strip of controls along the foot, Power at its end opening the power menu. Measured on the 2020 reveal
 * in 1080p: focus opens on the first card, which grows from 359 x 400 to 436 x 524 from its bottom-left corner.
 */
final class ControlCenter {
    interface Listener {
        void sound(Home.Sound s);

        void open(Ps5Model.Item it);

        /** One of the strip's controls other than Power: HOME, MUSIC, SOUND or ACCESSORIES. */
        void use(int control);

        boolean musicOn();

        /** A choice on the power menu: REST, TURN_OFF or RESTART. */
        void power(int choice);
    }

    static final int HOME = 0, MUSIC = 1, SOUND = 2, ACCESSORIES = 3, POWER = 4;
    static final int REST = 0, TURN_OFF = 1, RESTART = 2;
    private static final String[] LABELS = {"Home", "Music", "Sound", "Accessories", "Power"};
    private static final int CARDS = 2;

    /** The strip, centred on the screen as the console centres its own. */
    private static final float STRIP_Y = 1011, PITCH = 112, LABEL_BASELINE = 958;
    private static final float DISC_R = 28, HALO_R = 33, HALO_W = 3;
    private static final int HALO = Color.argb(77, 255, 255, 255), INK = Color.rgb(34, 35, 40);
    private static final float CARD_L = 84, CARD_B = 888, CARD_GAP = 17, CARD_RADIUS = 14;
    private static final float CARD_W = 359, CARD_H = 400, FOCUS_W = 436, FOCUS_H = 524;
    private static final float BADGE = 48, BADGE_IN = 18, TEXT_X = 26, SUB_UP = 70, TITLE_UP = 25;
    /** A banner sits inset in its card, under the badge, at 16:9. */
    private static final float THUMB_IN = 24, THUMB_TOP = 78;
    /** Where the art pack's backdrops put their mark, which a tall card crops to. */
    private static final float ART_FOCUS = 0.72f;
    /** Cards grow in from a little smaller as the Control Center opens. */
    private static final float POP = 0.06f;
    private static final int CARD_TOP = Color.rgb(27, 28, 33), CARD_BOTTOM = Color.rgb(21, 22, 27);
    private static final int CARD_RING = Color.argb(150, 255, 255, 255);
    /** The power menu: its right edge and foot, over the strip's end. */
    private static final float POWER_LEFT = 1138, POWER_BOTTOM = 882;
    /** The strip's other controls while the power menu is up. */
    private static final float DIMMED = 0.42f;

    private final Ps5Ui ui;
    private final Tiles tiles;
    private final Panel power;
    private final Listener listener;
    private final AssetManager assets;
    private final Executor worker;
    private final Runnable redraw;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Paint label, sub, title, dim = new Paint(Paint.DITHER_FLAG), plate = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG),
            shade = new Paint(Paint.ANTI_ALIAS_FLAG), slash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Tween fade = new Tween();
    private final Tween[] grow = {new Tween(), new Tween()};
    /** Each item's picture for its card: the art pack's backdrop, decoded small. */
    private final Map<String, Bitmap> pictures = new HashMap<>();
    private final List<Panel.Row> powerRows;
    private List<Ps5Model.Item> recent = new ArrayList<>();
    private boolean open, onCards;
    private int control, cardIndex;

    ControlCenter(Ps5Type type, Ps5Ui ui, Tiles tiles, AssetManager assets, Executor worker, Runnable redraw, Listener listener) {
        this.ui = ui;
        this.tiles = tiles;
        this.assets = assets;
        this.worker = worker;
        this.redraw = redraw;
        this.listener = listener;
        power = new Panel(type, ui);
        label = Ps5Type.style(type.light, 22, Color.WHITE);
        label.setTextAlign(Paint.Align.CENTER);
        sub = Ps5Type.style(type.light, 24, Color.argb(200, 255, 255, 255));
        title = Ps5Type.style(type.medium, 28.5f, Color.WHITE);
        // the home behind dims most at the top and foot, least over the middle (measured against the home)
        dim.setShader(new LinearGradient(0, 0, 0, Ps5View.H,
                new int[] {black(0.82f), black(0.84f), black(0.7f), black(0.56f), black(0.55f), black(0.66f), black(0.93f), black(1)},
                new float[] {0, 0.15f, 0.2f, 0.27f, 0.59f, 0.65f, 0.76f, 0.86f}, Shader.TileMode.CLAMP));
        slash.setStrokeCap(Paint.Cap.ROUND);
        powerRows = Arrays.asList(
                new Panel.Row("Enter Rest Mode", "Charge controllers, download updates, and suspend your games. "
                        + "Don't unplug the AC power cord while in rest mode.", (c, x, y, ink, a) -> ui.power(c, x, y, 40, ink, a), false),
                new Panel.Row("Turn Off PS5", "Close all games and apps, and turn off your PS5. "
                        + "Select this before unplugging the AC power cord.", (c, x, y, ink, a) -> ui.ring(c, x, y, 40, ink, a), false),
                new Panel.Row("Restart PS5", "Close all games and apps, and restart your PS5.",
                        (c, x, y, ink, a) -> ui.spinner(c, x, y, 40, ink, a), false));
    }

    private static int black(float a) { return Color.argb(Math.round(255 * a), 0, 0, 0); }

    /** The PS button, as a controller, a remote or a keyboard's G sends it. */
    static boolean guide(int k) {
        return k == KeyEvent.KEYCODE_BUTTON_MODE || k == KeyEvent.KEYCODE_GUIDE || k == KeyEvent.KEYCODE_PROG_YELLOW;
    }

    boolean isOpen() { return open; }

    /** How far open, 0 to 1, as it fades in and out. */
    float shown() { return fade.value; }

    boolean animating() {
        return fade.value != fade.to || power.animating() || grow[0].value != grow[0].to || grow[1].value != grow[1].to;
    }

    /** Opens on the first card, or on Home with nothing played yet. */
    void open(List<Ps5Model.Item> recent) {
        this.recent = recent.subList(0, Math.min(CARDS, recent.size()));
        for (Ps5Model.Item it : this.recent) load(it);
        open = true;
        onCards = !this.recent.isEmpty();
        cardIndex = 0;
        control = HOME;
        for (int i = 0; i < CARDS; i++) grow[i].set(onCards && i == 0 ? 1 : 0);
        fade.to(1, 200, new DecelerateInterpolator());
        listener.sound(Home.Sound.CC_OPEN);
    }

    /** Closes it; quietly when something else is taking the screen. */
    void close(boolean sound) {
        if (!open) return;
        open = false;
        if (power.isOpen()) power.close();
        fade.to(0, 150, new LinearInterpolator());
        if (sound) listener.sound(Home.Sound.CC_CLOSE);
    }

    // ---------------------------------------------------------------- drawing

    void draw(Canvas c, long now) {
        fade.step(now);
        float a = fade.value;
        if (a <= 0) return;
        float p = power.shown();
        dim.setAlpha(Math.round(255 * a));
        c.drawRect(0, 0, Ps5View.W, Ps5View.H, dim);
        cards(c, now, a * (1 - p));
        strip(c, a, p);
        power.draw(c, now);
    }

    private void cards(Canvas c, long now, float a) {
        if (a <= 0 || recent.isEmpty()) return;
        c.save();
        float s = 1 - POP * (1 - fade.value);
        c.scale(s, s, CARD_L, CARD_B);
        float left = CARD_L;
        for (int i = 0; i < recent.size(); i++) {
            grow[i].step(now);
            float g = grow[i].value, w = Boot.lerp(CARD_W, FOCUS_W, g), h = Boot.lerp(CARD_H, FOCUS_H, g);
            card(c, recent.get(i), left, CARD_B - h, w, h, onCards && i == cardIndex && open, a);
            left += w + CARD_GAP;
        }
        c.restore();
    }

    private void card(Canvas c, Ps5Model.Item it, float l, float t, float w, float h, boolean focused, float a) {
        float rr = l + w, b = t + h;
        r.set(l, t, rr, b);
        Bitmap picture = pictures.get(it.key);
        if (picture != null) {
            // a picture fills the card, darkened at its foot under the text
            tiles.picture(c, picture, r, CARD_RADIUS, a, ART_FOCUS);
            shade.setShader(new LinearGradient(0, b - 200, 0, b, Color.TRANSPARENT, Color.argb(190, 0, 0, 0), Shader.TileMode.CLAMP));
            shade.setAlpha(Math.round(255 * a));
            c.drawRoundRect(r, CARD_RADIUS, CARD_RADIUS, shade);
        } else {
            plate.setShader(new LinearGradient(0, t, 0, b, CARD_TOP, CARD_BOTTOM, Shader.TileMode.CLAMP));
            plate.setAlpha(Math.round(255 * a));
            c.drawRoundRect(r, CARD_RADIUS, CARD_RADIUS, plate);
            float tw = w - 2 * THUMB_IN, th = tw * 9 / 16, tt = t + THUMB_TOP;
            if (it.banner != null) {
                r.set(l + THUMB_IN, tt, l + THUMB_IN + tw, tt + th);
                tiles.picture(c, it.banner, r, 6, a);
            } else {
                float side = Math.min(th, 150);
                tiles.draw(c, it, l + w / 2 - side / 2, tt + (th - side) / 2, side, a);
            }
        }
        ui.box(c, l + BADGE_IN, t + BADGE_IN, l + BADGE_IN + BADGE, t + BADGE_IN + BADGE, 8, Color.WHITE, a);
        float bx = l + BADGE_IN + BADGE / 2, by = t + BADGE_IN + BADGE / 2;
        if (it.game) ui.controller(c, bx, by + 1, 30, INK, a);
        else ui.play(c, bx + 2, by, 22, INK, a);
        Ps5Type.text(c, "Recently played", l + TEXT_X, b - SUB_UP, sub, a);
        Ps5Type.text(c, Ps5Type.fit(it.label, title, w - 2 * TEXT_X), l + TEXT_X, b - TITLE_UP, title, a);
        if (focused) ui.outline(c, l, t, rr, b, CARD_RADIUS, 3, CARD_RING, a);
    }

    /** The controls; p is how far the power menu is up, which dims the rest and hides the label. */
    private void strip(Canvas c, float a, float p) {
        float first = Ps5View.W / 2 - (LABELS.length - 1) * PITCH / 2;
        for (int i = 0; i < LABELS.length; i++) {
            float x = first + i * PITCH;
            boolean focused = !onCards && i == control && open;
            float disc = focused ? 1 - p : 0, ia = a * (i == POWER ? 1 : Boot.lerp(1, DIMMED, p));
            if (disc > 0) {
                ui.box(c, x - DISC_R, STRIP_Y - DISC_R, x + DISC_R, STRIP_Y + DISC_R, DISC_R, Color.WHITE, a * disc);
                ui.outline(c, x - HALO_R, STRIP_Y - HALO_R, x + HALO_R, STRIP_Y + HALO_R, HALO_R, HALO_W, HALO, a * disc);
                Ps5Type.text(c, LABELS[i], x, LABEL_BASELINE, label, a * disc);
            }
            int ink = disc > 0.5f ? INK : Color.WHITE;
            glyph(c, i, x, ink, ia);
        }
    }

    private void glyph(Canvas c, int i, float x, int ink, float a) {
        switch (i) {
            case HOME: ui.home(c, x, STRIP_Y, ink, a); break;
            case MUSIC:
                ui.note(c, x, STRIP_Y, ink, a);
                // music off: struck through, over a keyline so the stroke reads across the note
                if (!listener.musicOn()) {
                    slash.setStrokeWidth(8);
                    slash.setColor(ink == INK ? Color.WHITE : Color.BLACK);
                    slash.setAlpha(Math.round(255 * a));
                    c.drawLine(x - 17, STRIP_Y - 17, x + 17, STRIP_Y + 17, slash);
                    slash.setStrokeWidth(3);
                    slash.setColor(ink);
                    slash.setAlpha(Math.round(255 * a));
                    c.drawLine(x - 17, STRIP_Y - 17, x + 17, STRIP_Y + 17, slash);
                }
                break;
            case SOUND: ui.speaker(c, x, STRIP_Y, ink, a); break;
            case ACCESSORIES: ui.accessories(c, x, STRIP_Y, ink, a); break;
            default: ui.power(c, x, STRIP_Y, 38, ink, a);
        }
    }

    // ---------------------------------------------------------------- keys

    boolean key(KeyEvent e) {
        if (power.isOpen()) return power.key(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode();
        boolean first = e.getRepeatCount() == 0;
        if (Home.back(k)) {
            if (first) close(true);
        } else if (onCards) {
            if (k == KeyEvent.KEYCODE_DPAD_LEFT && cardIndex > 0) focusCard(cardIndex - 1);
            else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && cardIndex < recent.size() - 1) focusCard(cardIndex + 1);
            else if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
                onCards = false;
                grow[cardIndex].to(0, 180, Tween.EASE);
                listener.sound(Home.Sound.MOVE);
            } else if (Home.ok(k) && first) {
                Ps5Model.Item it = recent.get(cardIndex);
                close(false);
                listener.sound(Home.Sound.SELECT);
                listener.open(it);
            }
        } else if (k == KeyEvent.KEYCODE_DPAD_LEFT && control > 0) {
            control--;
            listener.sound(Home.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && control < POWER) {
            control++;
            listener.sound(Home.Sound.MOVE);
        } else if (k == KeyEvent.KEYCODE_DPAD_UP && !recent.isEmpty()) {
            onCards = true;
            grow[cardIndex].to(1, 180, Tween.EASE);
            listener.sound(Home.Sound.MOVE);
        } else if (Home.ok(k) && first) {
            choose();
        }
        return true;
    }

    private void focusCard(int i) {
        grow[cardIndex].to(0, 180, Tween.EASE);
        cardIndex = i;
        grow[i].to(1, 180, Tween.EASE);
        listener.sound(Home.Sound.MOVE);
    }

    private void choose() {
        if (control == POWER) {
            power.openAbove("Power", powerRows, 0, POWER_LEFT, POWER_BOTTOM, new Panel.Listener() {
                @Override public void sound(Home.Sound s) { listener.sound(s); }

                @Override
                public void chosen(int i) {
                    close(false);
                    listener.sound(Home.Sound.SELECT);
                    listener.power(i);
                }

                @Override public void dismissed() { listener.sound(Home.Sound.MENU_CLOSE); }
            });
            listener.sound(Home.Sound.MENU_OPEN);
            return;
        }
        listener.sound(Home.Sound.SELECT);
        // Home, Sound and Accessories leave the Control Center; Music toggles in place, as the console's card does
        if (control != MUSIC) close(false);
        listener.use(control);
    }

    // ---------------------------------------------------------------- pictures

    /** The art pack's backdrop for a card, at half size; without one the card shows the banner inset. */
    private void load(Ps5Model.Item it) {
        if (pictures.containsKey(it.key)) return;
        pictures.put(it.key, null);
        String path = Hero.ART + Hero.safe(it.key) + "/bg.jpg";
        worker.execute(() -> {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap b;
            try (InputStream in = assets.open(path)) {
                b = BitmapFactory.decodeStream(in, null, o);
            } catch (IOException e) {
                return;
            }
            if (b == null) return;
            main.post(() -> {
                pictures.put(it.key, b);
                redraw.run();
            });
        });
    }
}
