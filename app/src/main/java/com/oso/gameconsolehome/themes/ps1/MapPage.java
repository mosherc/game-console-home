package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.KeyEvent;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.Maker;

import java.util.List;
import java.util.Locale;

/**
 * Gran Turismo mode's city map, the hub after the title: the game's own aerial map (cleaned of its dealers,
 * which are redrawn as the TV's app makers), the yellow pointer and EXIT. The pointer jumps to the nearest
 * place in the direction pressed (a remote has no analogue stick) and glides there as the game's does; Enter
 * goes in. Unused dealer spots are left off. The city's music plays.
 */
final class MapPage implements Page {
    /** A place: its badge's top left (as drawn on the game's map) and, for dealers, the label's centre and top. */
    private static final class Spot {
        final float x, y, labelX, labelTop;
        final int music;

        Spot(float x, float y, float labelX, float labelTop, int music) {
            this.x = x;
            this.y = y;
            this.labelX = labelX;
            this.labelTop = labelTop;
            this.music = music;
        }

        float cx() { return x + 32; }

        float cy() { return y + 27; }
    }

    /** The ten dealers, in reading order (top left to bottom right), each with its own music. */
    private static final Spot[] DEALERS = {
            new Spot(573, 47, 605, 117, R.raw.gt_dealer_chrysler),
            new Spot(904, 64, 939, 134, R.raw.gt_dealer_tvr),
            new Spot(246, 72, 280, 142, R.raw.gt_dealer_aston),
            new Spot(732, 162, 758, 233, R.raw.gt_dealer_toyota),
            new Spot(336, 205, 369, 271, R.raw.gt_dealer_mazda),
            new Spot(960, 214, 995, 284, R.raw.gt_dealer_mitsu),
            new Spot(885, 345, 917, 415, R.raw.gt_dealer_honda),
            new Spot(388, 362, 422, 431, R.raw.gt_dealer_nissan),
            new Spot(394, 539, 420, 608, R.raw.gt_dealer_subaru),
            new Spot(782, 580, 815, 650, R.raw.gt_dealer_chevy),
    };
    /** The other places, drawn on the map as the game has them: Machine Test, Home, Car Wash, License, Go Race, EXIT, plus Video Shop. */
    static final int MACHINE_TEST = 0, HOME = 1, CAR_WASH = 2, LICENSE = 3, GO_RACE = 4, EXIT = 5, VIDEO_SHOP = 6;
    /** What the left column's icons also ask for: the map itself, and Load/Save (the console's themes). */
    static final int MAP = 7, LOAD_SAVE = 8;
    private static final Spot[] PLACES = {
            new Spot(185, 270, 0, 0, 0), new Spot(565, 290, 0, 0, 0), new Spot(197, 440, 0, 0, 0),
            new Spot(828, 458, 0, 0, 0), new Spot(622, 470, 0, 0, 0), new Spot(1067, 617, 0, 0, 0),
            new Spot(1058, 378, 1090, 448, R.raw.gt_home),
    };
    /** Where the pointer's tip rests on a place, from its badge's top left; how long a jump takes. */
    private static final float TIP_X = 40, TIP_Y = 34;
    private static final long GLIDE_MS = 150;

    interface Opener {
        void dealer(Maker m, int music);

        void place(int which);
    }

    private final Nav nav;
    private final Opener opener;
    private final Bitmap plate, badge;
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Gt.Style label;
    /** The spot under the pointer: 0-9 dealers, 10+ places. */
    private int at = 10 + HOME;
    private float fromX, fromY;
    private long movedAt = -1;

    MapPage(Nav nav, Opener opener) {
        this.nav = nav;
        this.opener = opener;
        plate = nav.gt().image("ps1/map_plate.webp");
        badge = nav.gt().image("ps1/map_badge.png");
        label = new Gt.Style(nav.gt().bold, 27, 1.44f, 2.2f, Color.rgb(173, 173, 175));
    }

    @Override public int music() { return R.raw.gt_city; }

    private int dealers() { return Math.min(DEALERS.length, nav.data().makers.size()); }

    private Spot spot(int i) { return i < 10 ? DEALERS[i] : PLACES[i - 10]; }

    private boolean hasVideoShop() { return nav.data().watchNext != null && !nav.data().watchNext.isEmpty(); }

    private boolean present(int i) {
        if (i < 10) return i < dealers();
        if (i - 10 == VIDEO_SHOP) return hasVideoShop();
        return true;
    }

    @Override
    public void draw(Canvas c, long now) {
        c.drawBitmap(plate, 0, 0, image);
        Gt gt = nav.gt();
        List<Maker> makers = nav.data().makers;
        for (int i = 0; i < dealers(); i++) {
            Spot s = DEALERS[i];
            c.drawBitmap(badge, s.x - 1, s.y - 1, image);
            String name = gt.fit(makers.get(i).name.toUpperCase(Locale.US), label, 260);
            // the game's labels: light grey with a dark edge and a shadow below right
            gt.text(c, name, s.labelX + 2, s.labelTop + 22, label.colour(Color.rgb(10, 10, 10)), Paint.Align.CENTER);
            gt.text(c, name, s.labelX, s.labelTop + 20, label, Paint.Align.CENTER);
        }
        if (hasVideoShop()) {
            Spot vs = PLACES[VIDEO_SHOP];
            c.drawBitmap(badge, vs.x - 1, vs.y - 1, image);
            String name = "VIDEO SHOP";
            gt.text(c, name, vs.labelX + 2, vs.labelTop + 22, label.colour(Color.rgb(10, 10, 10)), Paint.Align.CENTER);
            gt.text(c, name, vs.labelX, vs.labelTop + 20, label.colour(Color.rgb(245, 212, 92)), Paint.Align.CENTER);
        }
        if (!present(at)) at = 10 + HOME;
        Spot s = spot(at);
        float x = s.x + TIP_X, y = s.y + TIP_Y;
        if (movedAt >= 0) {
            float k = Math.min(1, (now - movedAt) / (float) GLIDE_MS);
            k = 1 - (1 - k) * (1 - k);
            x = fromX + (x - fromX) * k;
            y = fromY + (y - fromY) * k;
            if (k >= 1) movedAt = -1;
        }
        gt.pointer(c, x, y);
    }

    @Override
    public boolean key(int code, long now) {
        int dx = 0, dy = 0;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: dx = -1; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dx = 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: dy = -1; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dy = 1; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                nav.sound(CONFIRM);
                if (at < 10) opener.dealer(nav.data().makers.get(at), DEALERS[at].music);
                else opener.place(at - 10);
                return true;
            default:
                return false;
        }
        int n = 10 + PLACES.length;
        float[] xs = new float[n], ys = new float[n];
        boolean[] present = new boolean[n];
        for (int i = 0; i < n; i++) {
            xs[i] = spot(i).cx();
            ys[i] = spot(i).cy();
            present[i] = present(i);
        }
        int next = Pointer.next(xs, ys, present, at, dx, dy);
        if (next != at) {
            Spot s = spot(at);
            fromX = s.x + TIP_X;
            fromY = s.y + TIP_Y;
            movedAt = now;
            at = next;
            nav.sound(MAP_CURSOR);
        }
        return true;
    }

}
