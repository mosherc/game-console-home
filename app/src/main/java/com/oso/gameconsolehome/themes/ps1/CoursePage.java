package com.oso.gameconsolehome.themes.ps1;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.KeyEvent;

import com.oso.gameconsolehome.R;
import com.oso.gameconsolehome.core.Catalog;

import java.util.List;
import java.util.Locale;

/**
 * Course Selection: the TV's consoles (its HDMI inputs) as the game's courses. The course number and name are
 * the input's, the distance line its console, the track's outline a drawn circuit, the photo a panel naming
 * the port; GT1's record lines show the port and the device. Left and right change input; Enter opens it.
 */
final class CoursePage implements Page {
    private static final int LABEL = Color.rgb(175, 120, 205), VALUE = Color.rgb(228, 108, 30), TRACK = Color.rgb(226, 226, 30),
            WHITE = Color.rgb(236, 236, 236), EDGE = Color.rgb(20, 20, 20);

    private final Nav nav;
    private final Bitmap head;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path track = new Path(), arrows = new Path();
    private int at;

    CoursePage(Nav nav) {
        this.nav = nav;
        head = nav.gt().image("ps1/qa_head_course.png");
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        // a circuit in the outline's place: a long straight, a hairpin and sweepers, as the game draws its tracks
        track.moveTo(250, 285);
        track.lineTo(455, 285);
        track.cubicTo(520, 285, 515, 330, 470, 345);
        track.cubicTo(420, 362, 400, 400, 365, 405);
        track.cubicTo(335, 410, 335, 375, 310, 375);
        track.cubicTo(280, 375, 270, 430, 235, 430);
        track.cubicTo(190, 430, 170, 370, 182, 330);
        track.cubicTo(192, 298, 215, 285, 250, 285);
        track.close();
        arrows.moveTo(168, 200);
        arrows.lineTo(148, 216);
        arrows.lineTo(168, 232);
        arrows.close();
        arrows.moveTo(1127, 200);
        arrows.lineTo(1148, 216);
        arrows.lineTo(1127, 232);
        arrows.close();
    }

    @Override public int music() { return R.raw.gt_arcade; }

    private List<Catalog.Input> inputs() { return nav.data().inputs; }

    @Override
    public void draw(Canvas c, long now) {
        c.drawBitmap(head, 78, 0, null);
        Gt gt = nav.gt();
        List<Catalog.Input> inputs = inputs();
        if (inputs.isEmpty()) {
            gt.nothing(c, 340, 300, 940, 480);
            return;
        }
        at = Math.min(at, inputs.size() - 1);
        Catalog.Input in = inputs.get(at);
        String console = in.console != null && !in.console.isEmpty() ? in.console : in.title;
        String port = in.portLabel != null && !in.portLabel.isEmpty() ? in.portLabel : in.title;
        // the course number in its box
        line.setColor(WHITE);
        line.setStrokeWidth(3);
        c.drawRect(385, 164, 435, 206, line);
        PixelText px = gt.pixel;
        px.begin();
        px.text(String.valueOf(at + 1), 410, 203, 16, 1.2f, WHITE, EDGE, Paint.Align.CENTER);
        px.text(in.title.toUpperCase(Locale.ROOT), 442, 203, 16, 1.25f, WHITE, EDGE, Paint.Align.LEFT);
        px.text(console, 645, 246, 16, 1.25f, WHITE, EDGE, Paint.Align.CENTER);
        px.text("PORT", 135, 553, 11, 1.25f, LABEL, 0, Paint.Align.LEFT);
        px.text(port, 507, 553, 11, 1.25f, VALUE, 0, Paint.Align.LEFT);
        px.text("DEVICE", 135, 625, 11, 1.25f, LABEL, 0, Paint.Align.LEFT);
        px.text(console, 507, 625, 11, 1.25f, VALUE, 0, Paint.Align.LEFT);
        // the photo's place: a grey panel naming the port
        fill.setColor(Color.rgb(64, 64, 64));
        c.drawRect(590, 263, 1162, 505, fill);
        px.text(port, 876, 400, 22, 1.25f, Color.rgb(196, 196, 196), EDGE, Paint.Align.CENTER);
        px.end(c);
        line.setColor(TRACK);
        line.setStrokeWidth(5);
        c.drawPath(track, line);
        // the start: the chequered line and the arrow showing the way round
        fill.setColor(WHITE);
        for (int i = 0; i < 4; i++) for (int j = 0; j < 2; j++)
            if ((i + j) % 2 == 0) c.drawRect(352 + i * 8, 296 + j * 8, 360 + i * 8, 304 + j * 8, fill);
        line.setColor(WHITE);
        line.setStrokeWidth(3);
        c.drawLine(373, 292, 373, 262, line);
        c.drawLine(373, 262, 340, 262, line);
        if (inputs.size() > 1) {
            fill.setColor(Color.rgb(205, 66, 18));
            c.drawPath(arrows, fill);
        }
    }

    @Override
    public boolean key(int code, long now) {
        List<Catalog.Input> inputs = inputs();
        if (inputs.isEmpty()) return false;
        at = Math.min(at, inputs.size() - 1);
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_UP:
                at = (at + inputs.size() - 1) % inputs.size();
                nav.sound(CURSOR);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                at = (at + 1) % inputs.size();
                nav.sound(CURSOR);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                nav.sound(START);
                nav.launch(inputs.get(at).intent, null);
                return true;
            default:
                return false;
        }
    }
}
