package com.oso.gameconsolehome.xbox;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The player every Xbox theme shows: the real Xbox profile once one has been fetched ({@link XboxLive}),
 * kept on the TV between sessions (in the app's files, under xbox/); until then a made-up one. Themes
 * read it as they draw, so a fetch shows up without anything else changing.
 */
public final class Gamer {
    private static final String TAG = "Gamer", DIR = "xbox", PROFILE = "profile.json";
    private static final String DEFAULT_TAG = "XxN00bSl4yerxX", DEFAULT_SCORE = "42069";

    /** A friend: gamertag, picture, and what they're up to ("Online", "Last seen 2h ago: Halo 3"). */
    public static final class Friend {
        public final String tag, presence, score;
        public final boolean online;
        private final File pic;
        private Bitmap bitmap;

        Friend(String tag, String presence, String score, boolean online, File pic) {
            this.tag = tag;
            this.presence = presence;
            this.score = score;
            this.online = online;
            this.pic = pic;
        }

        /** Their gamer picture (read from the TV's copy the first time it's wanted), or the default. */
        public Bitmap picture() {
            if (bitmap == null) bitmap = decode(pic);
            return bitmap != null ? bitmap : Gamer.defaultPicture();
        }
    }

    /** A game played, with how far through its achievements the player got. */
    public static final class Game {
        public final String name, lastPlayed;
        public final int achievements, totalAchievements, gamerscore, totalGamerscore;
        private final File art;
        private Bitmap bitmap;

        Game(String name, String lastPlayed, int achievements, int totalAchievements, int gamerscore,
             int totalGamerscore, File art) {
            this.name = name;
            this.lastPlayed = lastPlayed;
            this.achievements = achievements;
            this.totalAchievements = totalAchievements;
            this.gamerscore = gamerscore;
            this.totalGamerscore = totalGamerscore;
            this.art = art;
        }

        /** Its box art (read from the TV's copy the first time it's wanted), or null. */
        public Bitmap art() {
            if (bitmap == null) bitmap = decode(art);
            return bitmap;
        }

        /** "33 of 50 achievements, 520 of 1000 G". */
        public String progress() {
            return achievements + " of " + totalAchievements + " achievements, " + gamerscore + " of " + totalGamerscore + " G";
        }
    }

    private static volatile String tag = DEFAULT_TAG, score = DEFAULT_SCORE, bio = "", location = "", tier = "";
    private static volatile int friendsOnline, messages, achievements;
    private static volatile Bitmap picture;
    private static volatile List<Friend> friends = Collections.emptyList();
    private static volatile List<Game> games = Collections.emptyList();
    private static Bitmap fallbackPicture;

    private Gamer() { }

    public static String tag() { return tag; }

    public static String score() { return score; }

    public static int friendsOnline() { return friendsOnline; }

    public static int messages() { return messages; }

    /** Achievements unlocked, across every game. */
    public static int achievements() { return achievements; }

    public static String bio() { return bio; }

    public static String location() { return location; }

    /** "Gold", "Silver"... or empty. */
    public static String tier() { return tier; }

    /** Friends, those online first. Empty until a profile is fetched. */
    public static List<Friend> friends() { return friends; }

    /** Xbox 360 games played, the most recent first. Empty until a profile is fetched. */
    public static List<Game> games() { return games; }

    /** The real gamer picture once fetched; the dashboard's default green rings until then. */
    public static Bitmap picture() {
        Bitmap p = picture;
        return p != null ? p : defaultPicture();
    }

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), DIR);
        if (!d.isDirectory() && !d.mkdirs()) Log.w(TAG, "can't make " + d);
        return d;
    }

    static File profileFile(Context c) { return new File(dir(c), PROFILE); }

    /** The profile kept from the last fetch, if there was one. At startup, and again after each fetch. */
    public static void load(Context c) {
        File f = profileFile(c);
        if (!f.exists()) return;
        try {
            JSONObject o = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            File d = dir(c);
            List<Friend> fl = new ArrayList<>();
            JSONArray fa = o.optJSONArray("friends");
            for (int i = 0; fa != null && i < fa.length(); i++) {
                JSONObject x = fa.getJSONObject(i);
                fl.add(new Friend(x.optString("tag"), x.optString("presence"), x.optString("score"),
                        x.optBoolean("online"), file(d, x.optString("pic"))));
            }
            List<Game> gl = new ArrayList<>();
            JSONArray ga = o.optJSONArray("games");
            for (int i = 0; ga != null && i < ga.length(); i++) {
                JSONObject x = ga.getJSONObject(i);
                gl.add(new Game(x.optString("name"), x.optString("lastPlayed"), x.optInt("achievements"),
                        x.optInt("totalAchievements"), x.optInt("gamerscore"), x.optInt("totalGamerscore"),
                        file(d, x.optString("art"))));
            }
            tag = o.optString("tag", DEFAULT_TAG);
            score = o.optString("score", DEFAULT_SCORE);
            bio = o.optString("bio");
            location = o.optString("location");
            tier = o.optString("tier");
            friendsOnline = o.optInt("friendsOnline");
            messages = o.optInt("messages");
            achievements = o.optInt("achievements");
            Bitmap pic = decode(file(d, o.optString("pic")));
            if (pic != null) picture = pic;
            friends = Collections.unmodifiableList(fl);
            games = Collections.unmodifiableList(gl);
        } catch (Exception e) {
            Log.w(TAG, "couldn't read the saved Xbox profile", e);
        }
    }

    private static File file(File dir, String name) { return name == null || name.isEmpty() ? null : new File(dir, name); }

    /** 16-bit colour: pictures and box art are opaque, and there can be a hundred and fifty of them. */
    private static final BitmapFactory.Options OPAQUE = new BitmapFactory.Options();
    static {
        OPAQUE.inPreferredConfig = Bitmap.Config.RGB_565;
    }

    private static Bitmap decode(File f) { return f != null && f.exists() ? BitmapFactory.decodeFile(f.getPath(), OPAQUE) : null; }

    /** The default gamer picture: green rings, like the dashboard's own. */
    static synchronized Bitmap defaultPicture() {
        if (fallbackPicture != null) return fallbackPicture;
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
        fallbackPicture = b;
        return b;
    }
}
