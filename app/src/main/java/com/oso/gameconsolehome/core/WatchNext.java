package com.oso.gameconsolehome.core;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.util.LruCache;

import androidx.core.content.ContextCompat;

import com.oso.gameconsolehome.BuildConfig;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Android TV Watch Next ("Continue Watching" / "Up Next") and per-app preview rows.
 * Queries {@code content://android.media.tv/watch_next_program} (and {@code preview_program}
 * for per-app queues) off the main thread, caches scaled poster artwork, and degrades cleanly
 * to empty lists when permission is missing or no apps have published searchable rows.
 */
public final class WatchNext {
    private static final String TAG = "WatchNext";
    public static final Uri URI_WATCH_NEXT = Uri.parse("content://android.media.tv/watch_next_program");
    public static final Uri URI_PREVIEW = Uri.parse("content://android.media.tv/preview_program");

    public static final int TYPE_CONTINUE = 0;
    public static final int TYPE_NEXT = 1;
    public static final int TYPE_NEW = 2;
    public static final int TYPE_WATCHLIST = 3;
    public static final int TYPE_PREVIEW = 4;

    private static final int ART_MAX_PX = 480;
    private static final int TIMEOUT_MS = 8_000;
    private static final long MIN_REFRESH_GAP_MS = 1500;
    private static final int MAX_ITEMS = 24;
    private static final int MAX_PER_APP = 12;

    public static final class Item {
        public final long id;
        public final String packageName;
        public final String appLabel;
        public final String title;
        public final String episodeTitle;
        public final String seasonNumber;
        public final String episodeNumber;
        public final String description;
        public final int watchNextType;
        public final long positionMs;
        public final long durationMs;
        public final long lastEngagementMs;
        public final String posterUri;
        public final String intentUri;
        public final boolean fromPreview;

        public Item(long id, String packageName, String appLabel, String title, String episodeTitle,
                    String seasonNumber, String episodeNumber, String description, int watchNextType,
                    long positionMs, long durationMs, long lastEngagementMs,
                    String posterUri, String intentUri, boolean fromPreview) {
            this.id = id;
            this.packageName = packageName != null ? packageName : "";
            this.appLabel = appLabel != null ? appLabel : "";
            this.title = title != null ? title : "";
            this.episodeTitle = episodeTitle != null ? episodeTitle : "";
            this.seasonNumber = seasonNumber != null ? seasonNumber : "";
            this.episodeNumber = episodeNumber != null ? episodeNumber : "";
            this.description = description != null ? description : "";
            this.watchNextType = watchNextType;
            this.positionMs = Math.max(0L, positionMs);
            this.durationMs = Math.max(0L, durationMs);
            this.lastEngagementMs = lastEngagementMs;
            this.posterUri = posterUri != null ? posterUri : "";
            this.intentUri = intentUri != null ? intentUri : "";
            this.fromPreview = fromPreview;
        }

        public String typeLabel() {
            switch (watchNextType) {
                case TYPE_CONTINUE: return "CONTINUE";
                case TYPE_NEXT: return "UP NEXT";
                case TYPE_NEW: return "NEW";
                case TYPE_WATCHLIST: return "WATCHLIST";
                case TYPE_PREVIEW: return "FEATURED";
                default: return "UP NEXT";
            }
        }

        public String episodeLabel() {
            boolean hasS = !seasonNumber.isEmpty();
            boolean hasE = !episodeNumber.isEmpty();
            String se = (hasS && hasE) ? ("S" + seasonNumber + " E" + episodeNumber)
                    : hasE ? ("Ep " + episodeNumber) : "";
            if (!se.isEmpty()) {
                if (title.toLowerCase(Locale.US).contains(se.toLowerCase(Locale.US))) {
                    return !episodeTitle.isEmpty() && !episodeTitle.equalsIgnoreCase(title) ? episodeTitle : "";
                }
                return se;
            }
            if (!episodeTitle.isEmpty() && !episodeTitle.equalsIgnoreCase(title)) return episodeTitle;
            return "";
        }

        public String timeLeft() {
            if (durationMs <= 0) return "";
            long remMs = positionMs > 0 && positionMs < durationMs ? (durationMs - positionMs) : durationMs;
            long mins = Math.max(1L, Math.round(remMs / 60_000.0));
            String suffix = positionMs > 0 && positionMs < durationMs ? " left" : "";
            if (mins >= 60) {
                long h = mins / 60;
                long m = mins % 60;
                return m > 0 ? (h + "h " + m + "m" + suffix) : (h + "h" + suffix);
            }
            return mins + "m" + suffix;
        }

        public float progress() {
            if (durationMs <= 0 || positionMs <= 0) return 0f;
            float p = (float) positionMs / (float) durationMs;
            return Math.max(0f, Math.min(1f, p));
        }

        public String subtitle() {
            StringBuilder sb = new StringBuilder();
            String ep = episodeLabel();
            String left = timeLeft();
            if (!ep.isEmpty()) sb.append(ep);
            if (!left.isEmpty()) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(left);
            }
            if (sb.length() == 0 && !appLabel.isEmpty()) return appLabel;
            return sb.toString();
        }

        public String appAndMeta() {
            StringBuilder sb = new StringBuilder();
            if (!appLabel.isEmpty()) sb.append(appLabel);
            String sub = subtitle();
            if (!sub.isEmpty() && !sub.equals(appLabel)) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(sub);
            }
            return sb.toString();
        }

        public Intent launchIntent(Catalog catalog) {
            if (!intentUri.isEmpty()) {
                try {
                    Intent parsed = Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME);
                    if (parsed != null) {
                        // another app wrote this: it may open a screen, but not one of ours, nor be lent our files
                        String to = parsed.getComponent() != null ? parsed.getComponent().getPackageName() : parsed.getPackage();
                        if (BuildConfig.APPLICATION_ID.equals(to)) return appIntent(catalog);
                        parsed.setSelector(null);
                        parsed.removeFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
                        if (parsed.getPackage() == null && parsed.getComponent() == null && !packageName.isEmpty()) {
                            parsed.setPackage(packageName);
                        }
                        return parsed;
                    }
                } catch (URISyntaxException ignored) {
                }
                Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(intentUri));
                if (!packageName.isEmpty()) view.setPackage(packageName);
                return view;
            }
            return appIntent(catalog);
        }

        private Intent appIntent(Catalog catalog) {
            return catalog != null ? catalog.launchIntentFor(packageName) : null;
        }

        public int accentColor() {
            String p = packageName.toLowerCase(Locale.US);
            if (p.contains("wbd") || p.contains("hbo")) return 0xFFA855F7;
            if (p.contains("disney")) return 0xFF38BDF8;
            if (p.contains("apple")) return 0xFFE5E7EB;
            if (p.contains("hulu")) return 0xFF22C55E;
            if (p.contains("amazon") || p.contains("prime")) return 0xFF00A8E1;
            if (p.contains("peacock")) return 0xFFFACC15;
            if (p.contains("cbs") || p.contains("paramount")) return 0xFF3B82F6;
            if (p.contains("youtube") || p.contains("tizentube")) return 0xFFEF4444;
            if (p.contains("vlc")) return 0xFFFB923C;
            if (p.contains("espn")) return 0xFFDC2626;
            if (p.contains("dropout") || p.contains("vhx")) return 0xFFFACC15;
            int h = Math.abs(title.hashCode());
            int[] palette = {0xFF38BDF8, 0xFFA855F7, 0xFF22C55E, 0xFFF59E0B, 0xFFEC4899, 0xFF6366F1};
            return palette[h % palette.length];
        }

        public String key() {
            return packageName + "|" + id + "|" + title;
        }
    }

    private final Context appContext;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService queryExec = Executors.newSingleThreadExecutor(r -> new Thread(r, "WatchNextQuery"));
    private final ExecutorService artExec = Executors.newFixedThreadPool(2, r -> new Thread(r, "WatchNextArt"));
    private final LruCache<String, Bitmap> artCache = new LruCache<String, Bitmap>(32) {
        @Override protected int sizeOf(String key, Bitmap value) { return 1; }
    };
    private final Set<String> artPending = Collections.synchronizedSet(new HashSet<>());
    private final Set<String> artFailed = Collections.synchronizedSet(new HashSet<>());

    private final HiddenApps hidden;
    private volatile List<Item> queue = Collections.emptyList();
    /** The queue without hidden apps' shows, and the hidden apps and queue it was made from. */
    private List<Item> shown = Collections.emptyList(), shownFrom = Collections.emptyList();
    private Set<String> shownWithout = Collections.emptySet();
    private volatile Map<String, List<Item>> byPackage = Collections.emptyMap();
    private volatile boolean demoMode, released;
    private volatile Runnable onArtLoaded;
    private long lastRefreshAt;
    private Runnable pendingRefresh = () -> { };

    public WatchNext(Context c, HiddenApps hidden) {
        this.appContext = c.getApplicationContext();
        this.hidden = hidden;
    }

    public static final String PERM_READ_TV_LISTINGS = "android.permission.READ_TV_LISTINGS";

    public static boolean hasPermission(Context c) {
        return ContextCompat.checkSelfPermission(c, PERM_READ_TV_LISTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public boolean isEmpty() {
        return all().isEmpty();
    }

    /** Every app's shows, the last watched first, without those of apps hidden from Home. */
    public List<Item> all() {
        Set<String> without = hidden.all();
        if (shownFrom == queue && shownWithout.equals(without)) return shown;
        List<Item> keep = new ArrayList<>();
        for (Item i : queue) if (!without.contains(i.packageName)) keep.add(i);
        shown = Collections.unmodifiableList(keep);
        shownFrom = queue;
        shownWithout = new HashSet<>(without);
        return shown;
    }

    public List<Item> forPackage(String pkg) {
        String real = Catalog.realPackage(pkg);
        if (real == null || real.isEmpty()) return Collections.emptyList();
        List<Item> list = byPackage.get(real);
        return list != null ? list : Collections.emptyList();
    }

    public boolean hasAnyForPackage(String pkg) {
        return !forPackage(pkg).isEmpty();
    }

    public void setArtListener(Runnable onArt) {
        onArtLoaded = onArt;
    }

    /** The launcher is going away: stop the loaders and let go of it. */
    public void release() {
        released = true;
        onArtLoaded = null;
        main.removeCallbacksAndMessages(null);
        queryExec.shutdownNow();
        artExec.shutdownNow();
    }

    public void setDemoMode(boolean on, Catalog catalog, Runnable onChanged) {
        demoMode = on;
        if (on) {
            List<Item> demo = buildDemoItems(catalog);
            applyLoaded(demo, Collections.emptyList(), onChanged, true);
        } else {
            lastRefreshAt = 0;
            refresh(catalog, onChanged);
        }
    }

    public void refresh(Catalog catalog, Runnable onChanged) {
        if (released) return;
        if (demoMode) {
            applyLoaded(buildDemoItems(catalog), Collections.emptyList(), onChanged, false);
            return;
        }
        long now = android.os.SystemClock.uptimeMillis();
        main.removeCallbacks(pendingRefresh);
        long wait = lastRefreshAt + MIN_REFRESH_GAP_MS - now;
        if (lastRefreshAt > 0 && wait > 0) {
            // an app writes its rows one by one: the last change of a burst still has to be read
            pendingRefresh = () -> refresh(catalog, onChanged);
            main.postDelayed(pendingRefresh, wait);
            return;
        }
        lastRefreshAt = now;
        artFailed.clear();   // a poster that failed while the TV was offline gets another try
        Map<String, String> labels = appLabels(catalog);
        queryExec.execute(() -> {
            List<Item> watchNext = queryTable(URI_WATCH_NEXT, false, labels);
            List<Item> preview = queryTable(URI_PREVIEW, true, labels);
            Log.i(TAG, "loaded watch_next=" + watchNext.size() + " preview=" + preview.size()
                    + " perm=" + hasPermission(appContext));
            main.post(() -> {
                if (!released) applyLoaded(watchNext, preview, onChanged, false);
            });
        });
    }

    private void applyLoaded(List<Item> watchNext, List<Item> preview, Runnable onChanged, boolean force) {
        List<Item> sorted = new ArrayList<>();
        Set<String> seenQueue = new HashSet<>();
        List<Item> raw = new ArrayList<>(watchNext);
        raw.sort((a, b) -> {
            int c = Long.compare(b.lastEngagementMs, a.lastEngagementMs);
            if (c != 0) return c;
            return Long.compare(b.id, a.id);
        });
        for (Item item : raw) {
            if (seenQueue.add(item.packageName + "|" + dedupKey(item))) {
                sorted.add(item);
                if (sorted.size() >= MAX_ITEMS) break;
            }
        }

        Map<String, List<Item>> map = new LinkedHashMap<>();
        Map<String, Set<String>> seenPerPkg = new HashMap<>();
        for (Item item : raw) {
            if (item.packageName.isEmpty()) continue;
            List<Item> list = map.computeIfAbsent(item.packageName, k -> new ArrayList<>());
            Set<String> seen = seenPerPkg.computeIfAbsent(item.packageName, k -> new HashSet<>());
            if (list.size() < MAX_PER_APP && seen.add(dedupKey(item))) {
                list.add(item);
            }
        }
        for (Item item : preview) {
            if (item.packageName.isEmpty()) continue;
            List<Item> list = map.computeIfAbsent(item.packageName, k -> new ArrayList<>());
            Set<String> seen = seenPerPkg.computeIfAbsent(item.packageName, k -> new HashSet<>());
            if (list.size() < MAX_PER_APP && seen.add(dedupKey(item))) {
                list.add(item);
            }
        }

        Map<String, List<Item>> frozenMap = new HashMap<>();
        for (Map.Entry<String, List<Item>> e : map.entrySet()) {
            frozenMap.put(e.getKey(), Collections.unmodifiableList(e.getValue()));
        }

        boolean changed = force || !sameList(queue, sorted) || !sameMap(byPackage, frozenMap);
        queue = Collections.unmodifiableList(sorted);
        byPackage = Collections.unmodifiableMap(frozenMap);
        if (changed && onChanged != null) onChanged.run();
    }

    private static boolean sameList(List<Item> a, List<Item> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            Item x = a.get(i), y = b.get(i);
            if (!x.key().equals(y.key()) || x.positionMs != y.positionMs || !x.posterUri.equals(y.posterUri)) return false;
        }
        return true;
    }

    private static boolean sameMap(Map<String, List<Item>> a, Map<String, List<Item>> b) {
        if (a.size() != b.size()) return false;
        for (Map.Entry<String, List<Item>> e : a.entrySet()) {
            List<Item> other = b.get(e.getKey());
            if (other == null || !sameList(e.getValue(), other)) return false;
        }
        return true;
    }

    /** The same show, though it may have been watched further since. */
    public static boolean same(Item a, Item b) {
        return a == b || a != null && b != null && a.packageName.equals(b.packageName) && dedupKey(a).equals(dedupKey(b));
    }

    private static String dedupKey(Item item) {
        if (!item.intentUri.isEmpty()) return item.intentUri;
        return item.title.toLowerCase(Locale.US) + "|" + item.episodeLabel().toLowerCase(Locale.US);
    }

    /** Copied on the main thread, which also re-sorts the catalog's list, for the query thread to read. */
    private static Map<String, String> appLabels(Catalog catalog) {
        Map<String, String> labels = new HashMap<>();
        if (catalog != null) {
            for (Catalog.App a : catalog.apps) if (!TextUtils.isEmpty(a.label)) labels.put(a.pkg, a.label);
        }
        return labels;
    }

    private List<Item> queryTable(Uri uri, boolean fromPreview, Map<String, String> labels) {
        List<Item> out = new ArrayList<>();
        ContentResolver cr = appContext.getContentResolver();
        try (Cursor cur = cr.query(uri, null, null, null, null)) {
            if (cur == null) return out;
            int cId = cur.getColumnIndex("_id");
            int cPkg = cur.getColumnIndex("package_name");
            int cTitle = cur.getColumnIndex("title");
            int cEpTitle = cur.getColumnIndex("episode_title");
            int cSeason = cur.getColumnIndex("season_display_number");
            int cEpisode = cur.getColumnIndex("episode_display_number");
            int cDesc = cur.getColumnIndex("short_description");
            int cType = cur.getColumnIndex("watch_next_type");
            int cPos = cur.getColumnIndex("last_playback_position_millis");
            int cDur = cur.getColumnIndex("duration_millis");
            int cEng = cur.getColumnIndex("last_engagement_time_utc_millis");
            int cPoster = cur.getColumnIndex("poster_art_uri");
            int cThumb = cur.getColumnIndex("thumbnail_uri");
            int cIntent = cur.getColumnIndex("intent_uri");
            int cBrowsable = cur.getColumnIndex("browsable");

            PackageManager pm = appContext.getPackageManager();
            Map<String, String> labelCache = new HashMap<>(labels);
            Map<String, Boolean> enabledCache = new HashMap<>();

            while (cur.moveToNext()) {
                if (cBrowsable >= 0 && !cur.isNull(cBrowsable) && cur.getInt(cBrowsable) == 0) continue;
                String title = str(cur, cTitle);
                if (title.isEmpty()) continue;
                String pkg = str(cur, cPkg);
                if (!pkg.isEmpty() && !isEnabledApp(pm, pkg, enabledCache)) continue;
                String appLabel = resolveAppLabel(pkg, pm, labelCache);
                String poster = str(cur, cPoster);
                if (poster.isEmpty()) poster = str(cur, cThumb);
                int type = fromPreview ? TYPE_PREVIEW : (cType >= 0 && !cur.isNull(cType) ? cur.getInt(cType) : TYPE_NEXT);
                out.add(new Item(
                        lng(cur, cId),
                        pkg,
                        appLabel,
                        title,
                        str(cur, cEpTitle),
                        str(cur, cSeason),
                        str(cur, cEpisode),
                        str(cur, cDesc),
                        type,
                        lng(cur, cPos),
                        lng(cur, cDur),
                        lng(cur, cEng),
                        poster,
                        str(cur, cIntent),
                        fromPreview
                ));
            }
        } catch (SecurityException e) {
            Log.w(TAG, "no permission to query " + uri + ": " + e.getMessage());
        } catch (Exception e) {
            Log.w(TAG, "failed querying " + uri, e);
        }
        return out;
    }

    private static boolean isEnabledApp(PackageManager pm, String pkg, Map<String, Boolean> cache) {
        Boolean hit = cache.get(pkg);
        if (hit != null) return hit;
        boolean ok = false;
        try {
            ok = pm.getApplicationInfo(pkg, 0).enabled;
        } catch (Exception ignored) {
        }
        cache.put(pkg, ok);
        return ok;
    }

    private static String resolveAppLabel(String pkg, PackageManager pm, Map<String, String> cache) {
        if (pkg.isEmpty()) return "";
        String hit = cache.get(pkg);
        if (hit != null) return hit;
        String label = "";
        try {
            CharSequence cs = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            if (cs != null) label = cs.toString();
        } catch (Exception ignored) {
        }
        if (label.isEmpty()) {
            int dot = pkg.lastIndexOf('.');
            label = dot >= 0 && dot + 1 < pkg.length() ? pkg.substring(dot + 1) : pkg;
        }
        cache.put(pkg, label);
        return label;
    }

    private static String str(Cursor c, int idx) {
        if (idx < 0 || c.isNull(idx)) return "";
        String s = c.getString(idx);
        return s != null ? s.trim() : "";
    }

    private static long lng(Cursor c, int idx) {
        return idx >= 0 && !c.isNull(idx) ? c.getLong(idx) : 0L;
    }

    /** Returns cached poster art if loaded, or triggers async load and returns null for now. */
    public Bitmap art(Item item) {
        if (released || item == null || item.posterUri.isEmpty()) return null;
        String uri = item.posterUri;
        Bitmap cached = artCache.get(uri);
        if (cached != null) return cached;
        if (artFailed.contains(uri) || !artPending.add(uri)) return null;
        artExec.execute(() -> {
            Bitmap bmp = loadBitmap(uri);
            artPending.remove(uri);
            if (bmp != null) {
                artCache.put(uri, bmp);
                Runnable cb = onArtLoaded;
                if (cb != null) main.post(cb);
            } else {
                artFailed.add(uri);
            }
        });
        return null;
    }

    private Bitmap loadBitmap(String uriStr) {
        try {
            byte[] bytes;
            if (uriStr.startsWith("http://") || uriStr.startsWith("https://")) {
                HttpURLConnection h = (HttpURLConnection) new URL(uriStr).openConnection();
                h.setConnectTimeout(TIMEOUT_MS);
                h.setReadTimeout(TIMEOUT_MS);
                h.setInstanceFollowRedirects(true);
                try {
                    if (h.getResponseCode() / 100 != 2) return null;
                    bytes = readStream(h.getInputStream());
                } finally {
                    h.disconnect();
                }
            } else {
                try (InputStream in = appContext.getContentResolver().openInputStream(Uri.parse(uriStr))) {
                    if (in == null) return null;
                    bytes = readStream(in);
                }
            }
            if (bytes == null || bytes.length == 0) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            if (maxDim <= 0) return null;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, maxDim / ART_MAX_PX)));
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
            if (bmp == null) return null;
            int longSide = Math.max(bmp.getWidth(), bmp.getHeight());
            if (longSide > ART_MAX_PX) {
                float s = (float) ART_MAX_PX / longSide;
                Bitmap scaled = Bitmap.createScaledBitmap(
                        bmp, Math.max(1, Math.round(bmp.getWidth() * s)),
                        Math.max(1, Math.round(bmp.getHeight() * s)), true);
                if (scaled != bmp) bmp.recycle();
                bmp = scaled;
            }
            return bmp;
        } catch (Exception e) {
            Log.d(TAG, "art fetch failed for " + uriStr + ": " + e.getMessage());
            return null;
        }
    }

    private static byte[] readStream(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int total = 0;
        for (int n; (n = in.read(buf)) > 0; ) {
            total += n;
            if (total > 4 * 1024 * 1024) return null;
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    /** Draws a bitmap center-cropped to fill {@code dst}. */
    public static void drawCover(Canvas g, Bitmap bmp, RectF dst, Paint paint) {
        if (bmp == null || bmp.isRecycled() || dst.width() <= 0 || dst.height() <= 0) return;
        float bw = bmp.getWidth(), bh = bmp.getHeight();
        float dstAspect = dst.width() / dst.height();
        float bmpAspect = bw / bh;
        Rect src;
        if (bmpAspect > dstAspect) {
            int sw = Math.max(1, Math.round(bh * dstAspect));
            int sx = Math.max(0, (bmp.getWidth() - sw) / 2);
            src = new Rect(sx, 0, sx + sw, bmp.getHeight());
        } else {
            int sh = Math.max(1, Math.round(bw / dstAspect));
            int sy = Math.max(0, (bmp.getHeight() - sh) / 2);
            src = new Rect(0, sy, bmp.getWidth(), sy + sh);
        }
        g.drawBitmap(bmp, src, dst, paint);
    }

    private static List<Item> buildDemoItems(Catalog catalog) {
        long now = System.currentTimeMillis();
        String maxPkg = pickPkg(catalog, "com.wbd.stream", "com.hbo.hbonow");
        String applePkg = pickPkg(catalog, "com.apple.atve.androidtv.appletv");
        String disneyPkg = pickPkg(catalog, "com.disney.disneyplus");
        String huluPkg = pickPkg(catalog, "com.hulu.livingroomplus");
        String vlcPkg = pickPkg(catalog, "org.videolan.vlc");
        List<Item> out = new ArrayList<>();
        out.add(new Item(101, maxPkg, labelOf(catalog, maxPkg, "Max"),
                "The Last of Us", "Day One", "2", "4", "Joel and Ellie travel across Seattle.",
                TYPE_CONTINUE, 36 * 60_000L, 58 * 60_000L, now - 10_000L, "", "", false));
        out.add(new Item(102, applePkg, labelOf(catalog, applePkg, "Apple TV"),
                "Severance", "Chikhai Bardo", "2", "7", "Mark uncovers what lies below the severed floor.",
                TYPE_NEXT, 0L, 49 * 60_000L, now - 20_000L, "", "", false));
        out.add(new Item(103, disneyPkg, labelOf(catalog, disneyPkg, "Disney+"),
                "Andor", "Sagrona Teema", "2", "2", "Cassian navigates a fractured rebel cell.",
                TYPE_NEW, 9 * 60_000L, 47 * 60_000L, now - 30_000L, "", "", false));
        out.add(new Item(104, huluPkg, labelOf(catalog, huluPkg, "Hulu"),
                "Shogun", "Crimson Sky", "1", "8", "Toranaga prepares his next move in Edo.",
                TYPE_CONTINUE, 24 * 60_000L, 61 * 60_000L, now - 40_000L, "", "", false));
        out.add(new Item(105, maxPkg, labelOf(catalog, maxPkg, "Max"),
                "The Pitt", "7:00 P.M.", "1", "12", "Night shift pressure rises in Pittsburgh.",
                TYPE_NEXT, 0L, 52 * 60_000L, now - 50_000L, "", "", false));
        out.add(new Item(106, vlcPkg, labelOf(catalog, vlcPkg, "VLC"),
                "Interstellar.mkv", "", "", "", "Local video file",
                TYPE_CONTINUE, 74 * 60_000L, 169 * 60_000L, now - 60_000L, "", "", false));
        return out;
    }

    private static String pickPkg(Catalog catalog, String... candidates) {
        if (catalog != null) {
            for (String p : candidates) {
                if (catalog.app(p) != null) return p;
            }
        }
        return candidates[0];
    }

    private static String labelOf(Catalog catalog, String pkg, String fallback) {
        if (catalog != null) {
            Catalog.App a = catalog.app(pkg);
            if (a != null && !TextUtils.isEmpty(a.label)) return a.label;
        }
        return fallback;
    }
}
