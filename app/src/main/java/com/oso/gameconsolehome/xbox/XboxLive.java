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
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * The real Xbox profile, through OpenXBL (an unofficial Xbox Live API, https://xbl.io): gamertag, gamer
 * picture, gamerscore and how many friends are online. Fetched once a TV session (the profile hardly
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

    private static boolean fetch(Context c) throws Exception {
        JSONObject account = content(get("account"));
        JSONArray settings = account.getJSONArray("profileUsers").getJSONObject(0).getJSONArray("settings");
        String tag = null, score = null, pic = null;
        for (int i = 0; i < settings.length(); i++) {
            JSONObject s = settings.getJSONObject(i);
            switch (s.optString("id")) {
                case "Gamertag": tag = s.optString("value"); break;
                case "Gamerscore": score = s.optString("value"); break;
                case "GameDisplayPicRaw": pic = s.optString("value"); break;
                default: break;
            }
        }
        if (tag == null || tag.isEmpty()) return false;
        int online = 0;
        try {
            JSONArray people = content(get("friends")).optJSONArray("people");
            if (people != null) {
                for (int i = 0; i < people.length(); i++) {
                    if ("Online".equalsIgnoreCase(people.getJSONObject(i).optString("presenceState"))) online++;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "couldn't fetch friends", e);
        }
        int unlocked = 0;
        try {
            JSONArray titles = content(get("achievements")).optJSONArray("titles");
            if (titles != null) {
                for (int i = 0; i < titles.length(); i++) {
                    JSONObject a = titles.getJSONObject(i).optJSONObject("achievement");
                    if (a != null) unlocked += a.optInt("currentAchievements");
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "couldn't fetch achievements", e);
        }
        Bitmap picture = null;
        if (pic != null && !pic.isEmpty()) {
            String url = pic + (pic.contains("?") ? "&" : "?") + "format=png&w=128&h=128";
            byte[] b = read(open(url, false));
            picture = BitmapFactory.decodeByteArray(b, 0, b.length);
        }
        Gamer.save(c, tag, score != null ? score : "0", online, 0, unlocked, picture);
        Log.i(TAG, "signed in as " + tag + ", " + online + " friends online, " + unlocked + " achievements");
        return true;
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
