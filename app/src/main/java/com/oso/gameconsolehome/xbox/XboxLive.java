package com.oso.gameconsolehome.xbox;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.oso.gameconsolehome.BuildConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * The real Xbox profile, through OpenXBL (an unofficial Xbox Live API, https://xbl.io): gamertag, gamer
 * picture, gamerscore, bio, friends (with their pictures and what they're doing) and the Xbox 360 games
 * played (with box art and achievement progress). Fetched once a TV session (the profile hardly
 * changes) with the personal API key in local.properties ({@code openxbl.key=...}); with no key nothing is
 * fetched and the themes keep the made-up gamer.
 */
public final class XboxLive {
    private static final String TAG = "XboxLive", API = "https://api.xbl.io/v2/";
    private static final int TIMEOUT_MS = 10_000;
    private static boolean fetching;

    private XboxLive() { }

    public static boolean configured() { return !BuildConfig.OPENXBL_KEY.isEmpty(); }

    /** Fetches the profile in the background; onChanged runs on the main thread once it's in. */
    public static synchronized void refresh(Context c, Runnable onChanged) {
        if (!configured() || fetching) return;
        fetching = true;
        Context app = c.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try {
                if (fetch(app)) main.post(onChanged);
            } catch (Exception e) {
                Log.w(TAG, "couldn't fetch the Xbox profile; keeping the last one", e);
            } finally {
                synchronized (XboxLive.class) {
                    fetching = false;
                }
            }
        }, "XboxLive").start();
    }

    /** Friend pictures and box art are kept at most this many pixels on their long side. */
    private static final int PIC_PX = 128, ART_PX = 320;

    private static boolean fetch(Context c) throws Exception {
        JSONObject account = content(get("account"));
        JSONArray settings = account.getJSONArray("profileUsers").getJSONObject(0).getJSONArray("settings");
        JSONObject out = new JSONObject();
        String pic = null;
        for (int i = 0; i < settings.length(); i++) {
            JSONObject s = settings.getJSONObject(i);
            String v = s.optString("value");
            switch (s.optString("id")) {
                case "Gamertag": out.put("tag", v); break;
                case "Gamerscore": out.put("score", v); break;
                case "GameDisplayPicRaw": pic = v; break;
                case "Bio": out.put("bio", v); break;
                case "Location": out.put("location", v); break;
                case "AccountTier": out.put("tier", v); break;
                default: break;
            }
        }
        if (out.optString("tag").isEmpty()) return false;
        File dir = Gamer.dir(c);
        out.put("pic", image(pic, dir, "me.png", PIC_PX));
        int online = 0;
        try {
            online = friends(dir, out);
        } catch (Exception e) {
            Log.w(TAG, "couldn't fetch friends", e);
        }
        out.put("friendsOnline", online);
        try {
            games(dir, out);
        } catch (Exception e) {
            Log.w(TAG, "couldn't fetch games", e);
        }
        // write it whole, then swap it in, so a half-written profile is never read
        File tmp = new File(dir, "profile.tmp");
        java.nio.file.Files.write(tmp.toPath(), out.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (!tmp.renameTo(Gamer.profileFile(c))) throw new IOException("can't save the profile");
        Gamer.load(c);
        Log.i(TAG, "signed in as " + Gamer.tag() + ", " + online + " friends online, " + Gamer.friends().size()
                + " friends, " + Gamer.games().size() + " 360 games, " + Gamer.achievements() + " achievements");
        return true;
    }

    /** Friends, those online first, each with their picture; returns how many are online. */
    private static int friends(File dir, JSONObject out) throws Exception {
        JSONArray people = content(get("friends")).optJSONArray("people");
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; people != null && i < people.length(); i++) list.add(people.getJSONObject(i));
        list.sort((x, y) -> {
            boolean a = online(x), b = online(y);
            if (a != b) return a ? -1 : 1;
            return x.optString("gamertag").compareToIgnoreCase(y.optString("gamertag"));
        });
        JSONArray fa = new JSONArray();
        int online = 0;
        for (JSONObject p : list) {
            if (online(p)) online++;
            JSONObject f = new JSONObject();
            f.put("tag", p.optString("gamertag"));
            f.put("presence", p.optString("presenceText"));
            f.put("score", p.optString("gamerScore"));
            f.put("online", online(p));
            f.put("pic", image(p.optString("displayPicRaw"), dir, "f_" + p.optString("xuid") + ".png", PIC_PX));
            fa.put(f);
        }
        out.put("friends", fa);
        return online;
    }

    private static boolean online(JSONObject p) { return "Online".equalsIgnoreCase(p.optString("presenceState")); }

    /** The Xbox 360 games, the most recently played first, with box art; and achievements over every game. */
    private static void games(File dir, JSONObject out) throws Exception {
        JSONArray titles = content(get("achievements")).optJSONArray("titles");
        List<JSONObject> x360 = new ArrayList<>();
        int unlocked = 0;
        for (int i = 0; titles != null && i < titles.length(); i++) {
            JSONObject t = titles.getJSONObject(i);
            JSONObject a = t.optJSONObject("achievement");
            if (a != null) unlocked += a.optInt("currentAchievements");
            JSONArray dev = t.optJSONArray("devices");
            if (dev != null && dev.toString().contains("Xbox360")) x360.add(t);
        }
        out.put("achievements", unlocked);
        x360.sort((p, q) -> lastPlayed(q).compareTo(lastPlayed(p)));
        JSONArray ga = new JSONArray();
        for (JSONObject t : x360) {
            JSONObject a = t.optJSONObject("achievement");
            JSONObject g = new JSONObject();
            g.put("name", t.optString("name"));
            g.put("lastPlayed", lastPlayed(t));
            if (a != null) {
                g.put("achievements", a.optInt("currentAchievements"));
                g.put("totalAchievements", a.optInt("totalAchievements"));
                g.put("gamerscore", a.optInt("currentGamerscore"));
                g.put("totalGamerscore", a.optInt("totalGamerscore"));
            }
            g.put("art", image(boxArt(t), dir, "g_" + t.optString("titleId") + ".png", ART_PX));
            ga.put(g);
        }
        out.put("games", ga);
    }

    private static String lastPlayed(JSONObject t) {
        JSONObject h = t.optJSONObject("titleHistory");
        return h != null ? h.optString("lastTimePlayed") : "";
    }

    /** The game's box art if it has one, else its tile. */
    private static String boxArt(JSONObject t) {
        JSONArray images = t.optJSONArray("images");
        for (int i = 0; images != null && i < images.length(); i++) {
            JSONObject im = images.optJSONObject(i);
            if (im != null && "BoxArt".equals(im.optString("type"))) return im.optString("url");
        }
        return t.optString("displayImage");
    }

    /**
     * Downloads a picture, shrinks it to px on its long side and keeps it as name in dir; returns name,
     * or "" if there's none. One that's already there is kept: pictures and box art don't change.
     */
    private static String image(String url, File dir, String name, int px) {
        if (url == null || url.isEmpty()) return "";
        File f = new File(dir, name);
        if (f.exists()) return name;
        try {
            // older art sits on a host whose certificate only covers its -ssl twin
            url = url.replace("http://images-eds.xboxlive.com", "https://images-eds-ssl.xboxlive.com");
            if (url.startsWith("http://")) url = "https://" + url.substring(7);
            if (url.contains("xboxlive.com/image")) {
                // gamer pictures are padded into a box and need its size; everything comes as PNG
                if (url.contains("mode=")) url += "&w=" + px + "&h=" + px;
                if (!url.contains("format=")) url += "&format=png";
            }
            byte[] b = read(open(url, false));
            Bitmap bmp = BitmapFactory.decodeByteArray(b, 0, b.length);
            if (bmp == null) return "";
            float s = Math.min(1f, (float) px / Math.max(bmp.getWidth(), bmp.getHeight()));
            if (s < 1) {
                Bitmap small = Bitmap.createScaledBitmap(bmp, Math.round(bmp.getWidth() * s), Math.round(bmp.getHeight() * s), true);
                bmp.recycle();
                bmp = small;
            }
            try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
            }
            bmp.recycle();
            return name;
        } catch (Exception e) {
            Log.w(TAG, "couldn't fetch a picture", e);
            return "";
        }
    }

    /** OpenXBL wraps most answers in {"content": ...}; some come bare. */
    private static JSONObject content(JSONObject o) {
        JSONObject inner = o.optJSONObject("content");
        return inner != null ? inner : o;
    }

    private static JSONObject get(String path) throws IOException, org.json.JSONException {
        return new JSONObject(new String(read(open(API + path, true)), java.nio.charset.StandardCharsets.UTF_8));
    }

    private static HttpURLConnection open(String url, boolean api) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(TIMEOUT_MS);
        h.setReadTimeout(TIMEOUT_MS);
        if (api) {
            h.setRequestProperty("X-Authorization", BuildConfig.OPENXBL_KEY);
            h.setRequestProperty("Accept", "application/json");
            h.setRequestProperty("Accept-Language", "en-US");
        }
        if (h.getResponseCode() / 100 != 2) {
            int code = h.getResponseCode();
            h.disconnect();
            throw new IOException("HTTP " + code + " from " + (api ? url : "the picture"));
        }
        return h;
    }

    private static byte[] read(HttpURLConnection h) throws IOException {
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            h.disconnect();
        }
    }
}
