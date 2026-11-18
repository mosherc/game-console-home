package com.oso.gameconsolehome.core;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/**
 * The keyboard's controls, over whichever theme is showing: a plain card in the middle of the screen,
 * shown with H and gone with any key. Drawn in a 1280 x 720 space and scaled to the screen.
 */
public final class KeyboardHelp extends View {
    private static final float W = 1280, H = 720, CARD_W = 620, ROW = 40, PAD = 36;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF rect = new RectF();

    public KeyboardHelp(Context c) {
        super(c);
        setVisibility(GONE);
        setAlpha(0);
    }

    public boolean showing() { return getVisibility() == VISIBLE; }

    public void show() {
        setVisibility(VISIBLE);
        animate().alpha(1).setDuration(160).withEndAction(null).start();
    }

    public void hide() {
        animate().alpha(0).setDuration(140).withEndAction(() -> setVisibility(GONE)).start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float k = Math.min(getWidth() / W, getHeight() / H);
        canvas.drawColor(Color.argb(150, 0, 0, 0));
        canvas.save();
        canvas.translate((getWidth() - W * k) / 2, (getHeight() - H * k) / 2);
        canvas.scale(k, k);
        String[][] rows = KeyboardInput.CONTROLS;
        float cardH = PAD * 2 + 56 + rows.length * ROW;
        float left = (W - CARD_W) / 2, top = (H - cardH) / 2;
        fill.setColor(Color.argb(240, 28, 31, 36));
        rect.set(left, top, left + CARD_W, top + cardH);
        canvas.drawRoundRect(rect, 18, 18, fill);
        text.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        text.setTextSize(26);
        text.setColor(Color.WHITE);
        canvas.drawText("Keyboard controls", left + PAD, top + PAD + 26, text);
        float y = top + PAD + 56 + 28;
        for (String[] r : rows) {
            text.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            text.setTextSize(19);
            text.setColor(Color.rgb(180, 220, 120));
            canvas.drawText(r[0], left + PAD, y, text);
            text.setTypeface(Typeface.DEFAULT);
            text.setColor(Color.rgb(225, 228, 232));
            canvas.drawText(r[1], left + PAD + 230, y, text);
            y += ROW;
        }
        canvas.restore();
    }
}
