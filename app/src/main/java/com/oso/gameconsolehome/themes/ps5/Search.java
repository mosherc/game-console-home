package com.oso.gameconsolehome.themes.ps5;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.animation.LinearInterpolator;

import com.oso.gameconsolehome.core.HomeItem;
import com.oso.gameconsolehome.core.Keys;
import com.oso.gameconsolehome.core.Lettering;
import com.oso.gameconsolehome.core.Spring;
import com.oso.gameconsolehome.core.SstType;
import com.oso.gameconsolehome.core.Tween;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Search: the field across the top, what matches as a row of tiles under it, and the console's on-screen
 * keyboard docked at the foot. With nothing typed the row shows what was opened last.
 */
final class Search {
    interface Listener {
        void sound(Home.Sound s);

        void open(HomeItem it);
    }

    private static final float LEFT = 172, RIGHT = 1748;
    private static final float FIELD_T = 92, FIELD_B = 168, FIELD_TEXT_X = 250, FIELD_BASELINE = 143;
    private static final float HEADING_BASELINE = 262, TILE_T = 296, TILE = 190, TILE_PITCH = 212, NAME_GAP = 44;
    /** The keyboard: keys in a grid of ten columns, the panel padded round them. */
    private static final float KEY_W = 86, KEY_H = 74, KEY_GAP = 10, PAD = 24, KB_B = 1040, KEY_RADIUS = 10;
    private static final String[] ROWS = {"1234567890", "qwertyuiop", "asdfghjkl'", "zxcvbnm,.-"};
    /** The bottom row: what each key does and how many columns it spans. */
    private static final int SPACE = 0, DELETE = 1, DONE = 2;
    private static final String[] BOTTOM = {"Space", "Delete", "Done"};
    private static final int[] BOTTOM_SPAN = {5, 2, 3};
    private static final int COLUMNS = 10, KEY_ROWS = ROWS.length + 1, MAX_LENGTH = 40;
    private static final int BACKDROP = Color.rgb(16, 17, 21), PANEL = Color.rgb(30, 31, 36), KEY = Color.rgb(52, 54, 60);
    private static final int FIELD = Color.argb(34, 255, 255, 255), INK = Color.rgb(24, 24, 27);

    private final Ps5Ui ui;
    private final Tiles tiles;
    private final Listener listener;
    private final Paint field, placeholder, heading, name, key, keyFocused, small, smallFocused, glow = new Paint();
    private final Tween fade = new Tween();
    private final Spring scroll = new Spring(Spring.ROW);
    private final StringBuilder query = new StringBuilder();
    private List<HomeItem> all = new ArrayList<>(), results = new ArrayList<>();
    private boolean open, inResults, recent;
    private int row = 1, col, result;

    Search(SstType type, Ps5Ui ui, Tiles tiles, Listener listener) {
        this.ui = ui;
        this.tiles = tiles;
        this.listener = listener;
        field = Lettering.style(type.light, 36, Color.WHITE);
        placeholder = Lettering.style(type.light, 36, Ps5Ui.DIM);
        heading = Lettering.style(type.medium, 28, Color.WHITE);
        name = Lettering.style(type.light, 26, Color.WHITE);
        key = Lettering.style(type.light, 34, Color.WHITE);
        key.setTextAlign(Paint.Align.CENTER);
        keyFocused = new Paint(key);
        keyFocused.setColor(INK);
        small = Lettering.style(type.light, 27, Color.WHITE);
        small.setTextAlign(Paint.Align.CENTER);
        smallFocused = new Paint(small);
        smallFocused.setColor(INK);
        glow.setShader(new RadialGradient(1500, 120, 1000, Color.argb(46, 120, 132, 165), Color.TRANSPARENT, Shader.TileMode.CLAMP));
    }

    boolean isOpen() { return open; }

    boolean animating() { return fade.value != fade.to || scroll.moving(); }

    /** Opens empty, on the keyboard's q; items are everything that can be opened, the most recent first. */
    void open(List<HomeItem> items) {
        all = items;
        query.setLength(0);
        open = true;
        inResults = false;
        row = 1;
        col = 0;
        filter();
        fade.to(1, 200, new LinearInterpolator());
        listener.sound(Home.Sound.SELECT);
    }

    /** New contents while open: the same query runs again over them. */
    void set(List<HomeItem> items) {
        all = items;
        if (open) filter();
    }

    void hide() {
        open = false;
        fade.to(0, 200, new LinearInterpolator());
    }

    private void filter() {
        String q = query.toString().trim().toLowerCase(Locale.ROOT);
        List<HomeItem> starts = new ArrayList<>(), contains = new ArrayList<>();
        recent = q.isEmpty() && !all.isEmpty() && all.get(0).lastOpened > 0;
        for (HomeItem it : all) {
            // nothing typed: what was opened, which leads the list, else everything
            if (recent && it.lastOpened <= 0) break;
            String label = it.label.toLowerCase(Locale.ROOT);
            if (q.isEmpty() || label.startsWith(q) || label.contains(" " + q)) starts.add(it);
            else if (label.contains(q)) contains.add(it);
        }
        starts.addAll(contains);
        results = starts;
        result = 0;
        scroll.to(0);
        if (results.isEmpty()) inResults = false;
    }

    // ---------------------------------------------------------------- drawing

    void draw(Canvas c, long now) {
        fade.step(now);
        float a = fade.value;
        if (a <= 0) return;
        scroll.step(now);
        ui.box(c, 0, 0, Ps5View.W, Ps5View.H, 0, BACKDROP, a);
        glow.setAlpha(Math.round(255 * a));
        c.drawRect(0, 0, Ps5View.W, Ps5View.H, glow);
        fieldBox(c, a);
        results(c, a);
        keyboard(c, a);
    }

    private void fieldBox(Canvas c, float a) {
        float h = FIELD_B - FIELD_T;
        ui.box(c, LEFT, FIELD_T, RIGHT, FIELD_B, h / 2, FIELD, a);
        ui.search(c, LEFT + 42, (FIELD_T + FIELD_B) / 2 + 2, Color.WHITE, a);
        if (query.length() == 0) {
            Lettering.text(c, "Search for games and apps", FIELD_TEXT_X, FIELD_BASELINE, placeholder, a);
        } else {
            String q = query.toString();
            Lettering.text(c, q, FIELD_TEXT_X, FIELD_BASELINE, field, a);
            // the caret, while the keyboard has focus
            if (!inResults) {
                float x = FIELD_TEXT_X + field.measureText(q) + 4;
                ui.box(c, x, FIELD_BASELINE - 32, x + 2.5f, FIELD_BASELINE + 8, 0, Color.WHITE, a);
            }
        }
    }

    private void results(Canvas c, float a) {
        String title = recent ? "Recently opened" : results.isEmpty() ? "No results" : "Games and Apps";
        Lettering.text(c, title, LEFT, HEADING_BASELINE, heading, a);
        c.save();
        c.translate(-scroll.value * TILE_PITCH, 0);
        for (int i = 0; i < results.size(); i++) {
            float l = LEFT + i * TILE_PITCH;
            if (l - scroll.value * TILE_PITCH > Ps5View.W) break;
            HomeItem it = results.get(i);
            tiles.draw(c, it, l, TILE_T, TILE, a);
            if (inResults && i == result) {
                ui.ring(c, l, TILE_T, l + TILE, TILE_T + TILE, TILE * Tiles.RADIUS, a);
                Lettering.text(c, Lettering.fit(it.label, name, TILE_PITCH * 2), l, TILE_T + TILE + NAME_GAP, name, a);
            }
        }
        c.restore();
    }

    private void keyboard(Canvas c, float a) {
        float w = COLUMNS * KEY_W + (COLUMNS - 1) * KEY_GAP, h = KEY_ROWS * KEY_H + (KEY_ROWS - 1) * KEY_GAP;
        float left = (Ps5View.W - w) / 2, top = KB_B - h;
        ui.box(c, left - PAD, top - PAD, left + w + PAD, KB_B + PAD, 20, PANEL, a);
        for (int r = 0; r < KEY_ROWS; r++) {
            float t = top + r * (KEY_H + KEY_GAP);
            int keys = keysIn(r);
            for (int k = 0, column = 0; k < keys; k++) {
                int span = r < ROWS.length ? 1 : BOTTOM_SPAN[k];
                float l = left + column * (KEY_W + KEY_GAP), rr = l + span * KEY_W + (span - 1) * KEY_GAP;
                boolean f = !inResults && row == r && col == k;
                ui.box(c, l, t, rr, t + KEY_H, KEY_RADIUS, f ? Color.WHITE : KEY, a);
                float cx = (l + rr) / 2;
                if (r < ROWS.length) {
                    Lettering.text(c, String.valueOf(ROWS[r].charAt(k)), cx, t + KEY_H / 2 + 12, f ? keyFocused : key, a);
                } else {
                    Lettering.text(c, BOTTOM[k], cx, t + KEY_H / 2 + 10, f ? smallFocused : small, a);
                }
                column += span;
            }
        }
    }

    private static int keysIn(int r) { return r < ROWS.length ? COLUMNS : BOTTOM.length; }

    // ---------------------------------------------------------------- keys

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        int k = e.getKeyCode();
        boolean first = e.getRepeatCount() == 0;
        if (Keys.back(k)) {
            if (first) {
                listener.sound(Home.Sound.BACK);
                hide();
            }
        } else if (inResults) {
            resultsKey(k, first);
        } else {
            keyboardKey(k, first);
        }
        return true;
    }

    private void resultsKey(int k, boolean first) {
        if (k == KeyEvent.KEYCODE_DPAD_LEFT && result > 0) selectResult(result - 1);
        else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && result < results.size() - 1) selectResult(result + 1);
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN) move(() -> inResults = false);
        else if (Keys.ok(k) && first) {
            listener.sound(Home.Sound.SELECT);
            listener.open(results.get(result));
        }
    }

    private void keyboardKey(int k, boolean first) {
        if (k == KeyEvent.KEYCODE_DPAD_UP) {
            if (row > 0) move(() -> {
                col = toColumns(row, col, row - 1);
                row--;
            });
            else if (!results.isEmpty()) move(() -> inResults = true);
        } else if (k == KeyEvent.KEYCODE_DPAD_DOWN && row < KEY_ROWS - 1) {
            move(() -> {
                col = toColumns(row, col, row + 1);
                row++;
            });
        } else if (k == KeyEvent.KEYCODE_DPAD_LEFT && col > 0) {
            move(() -> col--);
        } else if (k == KeyEvent.KEYCODE_DPAD_RIGHT && col < keysIn(row) - 1) {
            move(() -> col++);
        } else if (Keys.ok(k)) {
            press(first);
        }
    }

    /** The key in row to under the middle of key col in row from, so up and down keep their place. */
    private static int toColumns(int from, int col, int to) {
        float centre = from < ROWS.length ? col + 0.5f : startOf(col) + BOTTOM_SPAN[col] / 2f;
        if (to < ROWS.length) return Math.min(COLUMNS - 1, (int) centre);
        for (int k = 0; k < BOTTOM.length; k++) if (centre < startOf(k) + BOTTOM_SPAN[k]) return k;
        return BOTTOM.length - 1;
    }

    private static int startOf(int bottomKey) {
        int s = 0;
        for (int k = 0; k < bottomKey; k++) s += BOTTOM_SPAN[k];
        return s;
    }

    /** A key pressed: held, letters repeat and Delete keeps deleting; Done only acts once. */
    private void press(boolean first) {
        if (row < ROWS.length) type(ROWS[row].charAt(col));
        else if (col == SPACE) type(' ');
        else if (col == DELETE) {
            if (query.length() == 0) return;
            query.setLength(query.length() - 1);
            filter();
            listener.sound(Home.Sound.MOVE);
        } else if (first) {
            if (results.isEmpty()) return;
            inResults = true;
            listener.sound(Home.Sound.SELECT);
        }
    }

    private void type(char ch) {
        if (query.length() >= MAX_LENGTH || (ch == ' ' && query.length() == 0)) return;
        query.append(ch);
        filter();
        listener.sound(Home.Sound.MOVE);
    }

    private void selectResult(int i) {
        result = i;
        // keep the selected tile on screen, scrolling once it passes the sixth
        scroll.to(Math.max(0, i - 5));
        listener.sound(Home.Sound.MOVE);
    }

    private void move(Runnable change) {
        change.run();
        listener.sound(Home.Sound.MOVE);
    }
}
