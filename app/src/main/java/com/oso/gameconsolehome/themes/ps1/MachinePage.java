package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.KeyEvent;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.themes.ps1.Ps1Model.App;

import java.util.List;
import java.util.Locale;

/**
 * Machine Selection: one app at a time, as the game shows one car. Its maker sits where the car maker's logo
 * does, its name where the model's does, its icon where the car turns on the floor (reflected below it).
 * The strip at the bottom keeps GT1's Class (A to C, by how recently it was opened here), the drivetrain box
 * (its kind) and the power figure (its version). Left and right change app; Enter starts it.
 */
final class MachinePage implements Page {
    private static final int MAKER_RED = Color.rgb(196, 24, 24), ARROW = Color.rgb(205, 66, 18), KIND_BOX = Color.rgb(40, 196, 226);

    private final Nav nav;
    private final List<App> apps;
    private final Bitmap head;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();
    private final Turntable turntable = new Turntable();
    /** When the app on the turntable was put there (a new one starts three-quarter on). */
    private long shownAt = -1;
    private int at;

    MachinePage(Nav nav, List<App> apps) {
        this.nav = nav;
        this.apps = apps;
        head = nav.gt().image("ps1/qa_head_machine.png");
    }

    @Override public int music() { return R.raw.gt_arcade; }

    @Override
    public void draw(Canvas c, long now) {
        c.drawBitmap(head, 78, 0, null);
        Gt gt = nav.gt();
        if (apps.isEmpty()) {
            gt.nothing(c, 340, 300, 940, 480);
            return;
        }
        App a = apps.get(at);
        // under the strip's text, which the reflection runs behind as the car's does
        picture(c, a, now);
        PixelText px = gt.pixel;
        px.begin();
        px.text(Makers.publisher(a.pkg).toUpperCase(Locale.ROOT), 645, 200, 20, 1.25f, MAKER_RED, 0, Paint.Align.CENTER);
        String name = a.label;
        float size = 26;
        while (size > 14 && px.width(name, size, 1.3f) > 780) size -= 1;
        px.text(name, 645, 310, size, 1.3f, Color.rgb(236, 236, 236), Color.rgb(30, 30, 30), Paint.Align.CENTER);
        px.text("Class", 135, 668, 15, 1.2f, Color.rgb(150, 150, 150), Color.rgb(20, 20, 20), Paint.Align.LEFT);
        char cls = nav.data().history.recencyClass(a.pkg, System.currentTimeMillis());
        px.text(String.valueOf(cls), 276, 668, 20, 1.2f, Color.rgb(236, 236, 236), Color.rgb(20, 20, 20), Paint.Align.LEFT);
        if (!a.facts.version.isEmpty()) {
            String v = a.facts.version.length() > 9 ? a.facts.version.substring(0, 9) : a.facts.version;
            px.text(v, 537, 668, 16, 1.2f, Color.rgb(236, 236, 236), Color.rgb(20, 20, 20), Paint.Align.LEFT);
        }
        // the drivetrain box: its kind
        fill.setColor(KIND_BOX);
        c.drawRect(365, 630, 527, 671, fill);
        px.text(a.kind, 446, 666, 15, 1.2f, Color.rgb(10, 10, 10), 0, Paint.Align.CENTER);
        px.end(c);
        arrows(c);
    }

    private void arrows(Canvas c) {
        if (apps.size() < 2) return;
        fill.setColor(ARROW);
        arrow.rewind();
        arrow.moveTo(168, 266);
        arrow.lineTo(148, 282);
        arrow.lineTo(168, 298);
        arrow.close();
        arrow.moveTo(1127, 266);
        arrow.lineTo(1148, 282);
        arrow.lineTo(1127, 298);
        arrow.close();
        c.drawPath(arrow, fill);
    }

    /** The app's icon where the car stands, a chunky tile turning on the turntable, reflected in the floor. */
    private void picture(Canvas c, App a, long now) {
        Bitmap b = a.icon != null ? a.icon : a.banner;
        if (b == null) return;
        if (shownAt < 0) shownAt = now;
        turntable.draw(c, b, 645, 556, 560, 200, 0.14f, Turntable.angle(shownAt, now), true, 135);
    }

    @Override
    public boolean key(int code, long now) {
        if (apps.isEmpty()) return false;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                at = (at + apps.size() - 1) % apps.size();
                shownAt = -1;
                nav.sound(CURSOR);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                at = (at + 1) % apps.size();
                shownAt = -1;
                nav.sound(CURSOR);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                App a = apps.get(at);
                nav.sound(START);
                nav.launch(a.intent, a.pkg);
                return true;
            default:
                return false;
        }
    }
}
