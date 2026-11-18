package com.oso.gameconsolehome.xbox;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.io.File;

/**
 * The player every Xbox theme shows. The real Xbox profile when one has been fetched ({@link XboxLive}),
 * kept on the TV between sessions; until then a made-up one. Themes read it as they draw, so a fetch
 * shows up without rebuilding anything.
 */
public final class Gamer {
    private static final String PREFS = "gamer", PIC_FILE = "gamerpic.png";
    private static final String DEFAULT_TAG = "XxN00bSl4yerxX", DEFAULT_SCORE = "42069";

    private static volatile String tag = DEFAULT_TAG, score = DEFAULT_SCORE;
    private static volatile int friendsOnline, messages, achievements;
    private static volatile Bitmap picture;
    private static Bitmap fallbackPicture;

    private Gamer() { }

    public static String tag() { return tag; }

    public static String score() { return score; }

    public static int friendsOnline() { return friendsOnline; }

    public static int messages() { return messages; }

    /** Achievements unlocked, across every game. */
    public static int achievements() { return achievements; }

    /** The real gamer picture once fetched; the dashboard's default green rings until then. */
    public static Bitmap picture() {
        Bitmap p = picture;
        if (p != null) return p;
        if (fallbackPicture == null) fallbackPicture = defaultPicture();
        return fallbackPicture;
    }

    /** The profile kept from the last fetch, if there was one. Call once at startup. */
    public static void load(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        tag = p.getString("tag", DEFAULT_TAG);
        score = p.getString("score", DEFAULT_SCORE);
        friendsOnline = p.getInt("friendsOnline", 0);
        messages = p.getInt("messages", 0);
        achievements = p.getInt("achievements", 0);
        File pic = new File(c.getFilesDir(), PIC_FILE);
        if (pic.exists()) picture = BitmapFactory.decodeFile(pic.getPath());
    }

    /** A freshly fetched profile: shown at once and kept for the next session. pic may be null. */
    static void save(Context c, String newTag, String newScore, int online, int unread, int unlocked, Bitmap pic) {
        tag = newTag;
        score = newScore;
        friendsOnline = online;
        messages = unread;
        achievements = unlocked;
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("tag", newTag).putString("score", newScore)
                .putInt("friendsOnline", online).putInt("messages", unread)
                .putInt("achievements", unlocked).apply();
        if (pic != null) {
            picture = pic;
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(new File(c.getFilesDir(), PIC_FILE))) {
                pic.compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (java.io.IOException ignored) {
                // shown this session anyway; fetched again next time
            }
        }
    }

    /** The default gamer picture: green rings, like the dashboard's own. */
    private static Bitmap defaultPicture() {
        Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(10, 32, 70, new int[] {Color.rgb(196, 238, 120), Color.rgb(96, 170, 40), Color.rgb(40, 110, 20)},
                new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 64, 64, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(Color.argb(70, 255, 255, 255));
        for (int r = 14; r < 80; r += 11) c.drawCircle(4, 32, r, p);
        return b;
    }
}
