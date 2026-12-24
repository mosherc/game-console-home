package com.oso.gameconsolehome.themes.gbc;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import com.oso.gameconsolehome.core.PokeMenu;
import com.oso.gameconsolehome.core.WatchNext;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pixel-exact Pokemon Crystal (Gen 2 GBC) dialogue boxes, menus, cursors, and 8x8 bitmap font
 * renderer. Supports both native 160 x 144 GBC LCD mode (inside GbcShell) and 320 x 180 full
 * widescreen mode.
 */
final class CrystalUi {
    static final int GLYPH_SZ = 8;
    private static final int BOX_BG = 0xFFF8F8F8;
    private static final int BOX_BORDER = 0xFF181818;
    private static final int BOX_INNER = 0xFF707888;
    private static final int SEL_BG = 0xFFD8E8F8;

    private final Bitmap fontBmp;
    private final Map<Character, Rect> glyphs = new HashMap<>();
    private final Paint bmpPaint = new Paint();
    private final Paint fillPaint = new Paint();
    private final RectF dstR = new RectF();

    CrystalUi(Context ctx) {
        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bmpPaint.setDither(false);
        fillPaint.setAntiAlias(false);
        fillPaint.setStyle(Paint.Style.FILL);

        AssetManager am = ctx.getAssets();
        fontBmp = loadAssetBitmap(am, "gbc/crystal_font.png");
        loadFontMetrics(am, "gbc/crystal_font.txt");
    }

    static Bitmap loadAssetBitmap(AssetManager am, String path) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        try (InputStream is = am.open(path)) {
            return BitmapFactory.decodeStream(is, null, opts);
        } catch (IOException e) {
            throw new IllegalStateException("Missing GBC asset: " + path, e);
        }
    }

    private void loadFontMetrics(AssetManager am, String path) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(am.open(path)))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length != 2) continue;
                char ch = (char) Integer.parseInt(parts[0]);
                int sx = Integer.parseInt(parts[1]);
                glyphs.put(ch, new Rect(sx, 0, sx + GLYPH_SZ, GLYPH_SZ));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Missing Crystal font metrics: " + path, e);
        }
    }

    /** Authentic Pokemon Crystal double-lined pixel box with notched corners. */
    void drawBox(Canvas c, int x, int y, int w, int h) {
        // White fill
        fillPaint.setColor(BOX_BG);
        c.drawRect(x + 1, y + 1, x + w - 1, y + h - 1, fillPaint);

        // Outer 1px black border with notched 1px corners
        fillPaint.setColor(BOX_BORDER);
        c.drawRect(x + 1, y, x + w - 1, y + 1, fillPaint);
        c.drawRect(x + 1, y + h - 1, x + w - 1, y + h, fillPaint);
        c.drawRect(x, y + 1, x + 1, y + h - 1, fillPaint);
        c.drawRect(x + w - 1, y + 1, x + w, y + h - 1, fillPaint);

        // Inner hairline accent frame + corner pixels (classic Gen 2 double frame)
        fillPaint.setColor(BOX_INNER);
        c.drawRect(x + 3, y + 2, x + w - 3, y + 3, fillPaint);
        c.drawRect(x + 3, y + h - 3, x + w - 3, y + h - 2, fillPaint);
        c.drawRect(x + 2, y + 3, x + 3, y + h - 3, fillPaint);
        c.drawRect(x + w - 3, y + 3, x + w - 2, y + h - 3, fillPaint);

        // Crisp dark corner squares
        fillPaint.setColor(BOX_BORDER);
        c.drawRect(x + 1, y + 1, x + 3, y + 3, fillPaint);
        c.drawRect(x + w - 3, y + 1, x + w - 1, y + 3, fillPaint);
        c.drawRect(x + 1, y + h - 3, x + 3, y + h - 1, fillPaint);
        c.drawRect(x + w - 3, y + h - 3, x + w - 1, y + h - 1, fillPaint);
    }

    int measureText(String text) {
        if (text == null || text.isEmpty()) return 0;
        return sanitizeText(text).length() * GLYPH_SZ;
    }

    void drawText(Canvas c, String text, int x, int y) {
        if (text == null || text.isEmpty()) return;
        String clean = sanitizeText(text);
        int cx = x;
        for (int i = 0; i < clean.length(); i++) {
            char ch = clean.charAt(i);
            if (ch != ' ') {
                Rect g = glyphs.get(ch);
                if (g == null) g = glyphs.get(Character.toUpperCase(ch));
                if (g != null) {
                    dstR.set(cx, y, cx + GLYPH_SZ, y + GLYPH_SZ);
                    c.drawBitmap(fontBmp, g, dstR, bmpPaint);
                }
            }
            cx += GLYPH_SZ;
        }
    }

    void drawGlyph(Canvas c, char ch, int x, int y) {
        Rect g = glyphs.get(ch);
        if (g == null) return;
        dstR.set(x, y, x + GLYPH_SZ, y + GLYPH_SZ);
        c.drawBitmap(fontBmp, g, dstR, bmpPaint);
    }

    static String sanitizeText(String raw) {
        if (raw == null) return "";
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == '\u00e9' || ch == '\u00c9') {
                out.append('\u00e9');
            } else if (ch == '\u2014' || ch == '\u2013') {
                out.append('-');
            } else if (ch == '\u2018' || ch == '\u2019') {
                out.append('\'');
            } else if (ch == '\u201c' || ch == '\u201d') {
                out.append('"');
            } else if (ch > 127) {
                String norm = Normalizer.normalize(String.valueOf(ch), Normalizer.Form.NFD);
                for (int j = 0; j < norm.length(); j++) {
                    char base = norm.charAt(j);
                    if (base >= 32 && base < 127) out.append(base);
                }
            } else if (ch >= 32) {
                out.append(ch);
            }
        }
        return out.toString();
    }

    List<String> wrapText(String text, int maxCols) {
        String clean = sanitizeText(text);
        List<String> lines = new ArrayList<>();
        String[] words = clean.split("\\s+");
        StringBuilder cur = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (cur.length() == 0) {
                cur.append(w.length() > maxCols ? w.substring(0, maxCols) : w);
            } else if (cur.length() + 1 + w.length() <= maxCols) {
                cur.append(' ').append(w);
            } else {
                lines.add(cur.toString());
                cur.setLength(0);
                cur.append(w.length() > maxCols ? w.substring(0, maxCols) : w);
            }
        }
        if (cur.length() > 0) lines.add(cur.toString());
        if (lines.isEmpty()) lines.add("");
        return lines;
    }

    void drawDialogue(Canvas c, int screenW, int screenH, List<String> pageLines,
                      int revealedChars, boolean complete, long nowMs) {
        int margin = screenW <= 160 ? 2 : 8;
        int w = screenW - margin * 2;
        int h = 38;
        int x = margin;
        int y = screenH - h - 2;
        drawBox(c, x, y, w, h);

        int rem = revealedChars;
        int tx = x + 6;
        int ty = y + 7;
        for (int i = 0; i < Math.min(2, pageLines.size()); i++) {
            String line = pageLines.get(i);
            String vis = rem >= line.length() ? line : line.substring(0, Math.max(0, rem));
            drawText(c, vis, tx, ty + i * 13);
            rem -= line.length();
            if (rem <= 0) break;
        }

        if (complete && ((nowMs / 240) % 2 == 0)) {
            drawGlyph(c, '\u25BC', x + w - 13, y + h - 13);
        }
    }

    void drawMenu(Canvas c, int screenW, int screenH, PokeMenu.Page page, int sel, int scrollTop) {
        List<PokeMenu.Item> items = page.items;
        String title = page.title, footerHint = page.footer;
        boolean wide = page.wide;
        boolean compact = screenW <= 160;
        int rowH = compact ? 12 : (wide ? 16 : 13);
        int maxRows = compact ? (wide ? 7 : 8) : (wide ? 7 : 10);
        int visRows = Math.max(1, Math.min(maxRows, items.isEmpty() ? 1 : items.size()));
        int headerH = (title != null && !title.isEmpty()) ? 16 : 5;
        int footerH = (!compact && footerHint != null && !footerHint.isEmpty()) ? 14 : 5;
        int w;
        if (compact) {
            w = wide ? (screenW - 6) : 114;
        } else {
            w = wide ? 228 : 132;
        }
        int h = Math.min(screenH - 6, headerH + visRows * rowH + footerH);
        int x = screenW - w - (compact ? 3 : 6);
        int y = compact ? Math.max(3, (screenH - h) / 2) : Math.max(4, (screenH - h) / 2);

        drawBox(c, x, y, w, h);

        int innerX = x + 6;
        int curY = y + 5;
        if (title != null && !title.isEmpty()) {
            String countStr = items.isEmpty() ? "" : (sel + 1) + "/" + items.size();
            int countW = measureText(countStr);
            int maxTitleChars = Math.max(1, (w - 14 - countW) / GLYPH_SZ);
            drawText(c, clipChars(title, maxTitleChars), innerX, curY);
            if (!countStr.isEmpty()) {
                drawText(c, countStr, x + w - 6 - countW, curY);
            }
            curY += 10;
            fillPaint.setColor(0xFFC0C8D4);
            c.drawRect(x + 4, curY, x + w - 4, curY + 1, fillPaint);
            curY += 2;
        }

        if (items.isEmpty()) {
            drawText(c, "(None)", innerX + 8, curY + 2);
        } else {
            int end = Math.min(items.size(), scrollTop + maxRows);
            for (int idx = scrollTop; idx < end; idx++) {
                PokeMenu.Item item = items.get(idx);
                int rowY = curY + (idx - scrollTop) * rowH;
                boolean isSel = (idx == sel);
                int textY = rowY + (rowH - GLYPH_SZ) / 2;
                if (isSel) {
                    fillPaint.setColor(SEL_BG);
                    c.drawRect(x + 4, rowY, x + w - 4, rowY + rowH - 1, fillPaint);
                    drawGlyph(c, '\u25B6', innerX, textY);
                }

                int textX = innerX + 9;
                if (!compact && wide && item.icon != null) {
                    int iconSize = 12;
                    int iconY = rowY + (rowH - iconSize) / 2;
                    dstR.set(textX, iconY, textX + iconSize, iconY + iconSize);
                    c.drawBitmap(item.icon, null, dstR, bmpPaint);
                    textX += iconSize + 4;
                }

                int badgeW = 0;
                if (item.badge != null && !item.badge.isEmpty()) {
                    badgeW = measureText(item.badge) + 4;
                    drawText(c, item.badge, x + w - 6 - measureText(item.badge), textY);
                }

                int maxChars = Math.max(1, (x + w - 6 - badgeW - textX) / GLYPH_SZ);
                drawText(c, clipChars(item.label, maxChars), textX, textY);
            }
        }

        if (!compact && footerHint != null && !footerHint.isEmpty()) {
            fillPaint.setColor(0xFFC0C8D4);
            c.drawRect(x + 4, y + h - 14, x + w - 4, y + h - 13, fillPaint);
            int maxFoot = Math.max(1, (w - 12) / GLYPH_SZ);
            drawText(c, clipChars(footerHint, maxFoot), innerX, y + h - 11);
        }
    }

    void drawLocationBanner(Canvas c, int screenW, String label, String timeTag, float alpha) {
        if (alpha <= 0.01f || label == null || label.isEmpty()) return;
        String text = (timeTag != null && !timeTag.isEmpty() && screenW > 160)
                ? (label + " " + timeTag) : label;
        int maxChars = Math.max(4, (screenW - 20) / GLYPH_SZ);
        text = clipChars(text, maxChars);
        int w = measureText(text) + 14;
        int h = 18;
        int slideY = Math.round(-h * (1f - alpha)) + 3;
        c.saveLayerAlpha(2, slideY - 1, 2 + w + 4, slideY + h + 2, Math.round(alpha * 255));
        drawBox(c, 3, slideY, w, h);
        drawText(c, text, 10, slideY + 5);
        c.restore();
    }

    /** Authentic GBC Pokemon Crystal Pokégear WATCH radio screen (160x144 or 320x180). */
    void drawPokeGear(Canvas c, int screenW, int screenH, PokeMenu.Watch watch, WatchNext watchNext) {
        List<WatchNext.Item> items = watch.items;
        int sel = watch.sel, scrollTop = watch.scroll;
        String filterLabel = watch.filterLabel();
        boolean compact = screenW <= 160;
        // Classic Crystal Pokégear blue-slate hardware screen
        fillPaint.setColor(0xFF284878);
        c.drawRect(0, 0, screenW, screenH, fillPaint);

        // Top Pokégear tab bar (MAP | TEL | WATCH | CLK)
        fillPaint.setColor(0xFF182848);
        c.drawRect(0, 0, screenW, 18, fillPaint);
        fillPaint.setColor(0xFFF8D048);
        c.drawRect(0, 17, screenW, 19, fillPaint);

        // Highlighted WATCH tab box
        fillPaint.setColor(0xFFF8E890);
        c.drawRect(4, 2, 62, 16, fillPaint);
        drawText(c, "WATCH", 12, 5);

        // Channel/filter pill
        String ch = "<" + clipChars(filterLabel.toUpperCase(java.util.Locale.US), compact ? 7 : 12) + ">";
        fillPaint.setColor(0xFFD8E8F8);
        int chW = measureText(ch) + 6;
        c.drawRect(66, 2, Math.min(screenW - 4, 66 + chW), 16, fillPaint);
        drawText(c, ch, 69, 5);

        if (!compact) {
            String cnt = items.isEmpty() ? "0/0" : ((sel + 1) + "/" + items.size());
            fillPaint.setColor(0xFFF8F8F8);
            int cw = measureText(cnt) + 8;
            c.drawRect(screenW - cw - 4, 2, screenW - 4, 16, fillPaint);
            drawText(c, cnt, screenW - cw, 5);
        }

        if (compact) {
            // 160x144 native GBC layout: Top tuned show box + bottom queue list
            drawBox(c, 3, 21, screenW - 6, 54);
            if (!items.isEmpty() && sel >= 0 && sel < items.size()) {
                WatchNext.Item cur = items.get(sel);
                int px = 8, py = 26, pw = 52, ph = 30;
                fillPaint.setColor(0xFF181828);
                c.drawRect(px - 1, py - 1, px + pw + 1, py + ph + 1, fillPaint);
                Bitmap art = watchNext != null ? watchNext.art(cur) : null;
                dstR.set(px, py, px + pw, py + ph);
                if (art != null) {
                    WatchNext.drawCover(c, art, dstR, bmpPaint);
                } else {
                    fillPaint.setColor(cur.accentColor());
                    c.drawRect(dstR, fillPaint);
                }
                int tx = px + pw + 5;
                int maxC = Math.max(1, (screenW - 8 - tx) / GLYPH_SZ);
                drawText(c, clipChars(cur.title, maxC), tx, 27);
                String meta = cur.appLabel.isEmpty() ? cur.typeLabel() : cur.appLabel;
                drawText(c, clipChars(meta, maxC), tx, 38);
                String sub = cur.subtitle();
                if (!sub.isEmpty()) drawText(c, watchMeta(cur, maxC), tx, 49);
                float pct = cur.progress();
                if (pct > 0f) {
                    int bx = 8, by = 64, bw = screenW - 16;
                    fillPaint.setColor(0xFF404858);
                    c.drawRect(bx, by, bx + bw, by + 5, fillPaint);
                    fillPaint.setColor(0xFF38B858);
                    c.drawRect(bx + 1, by + 1, bx + 1 + Math.max(1, Math.round((bw - 2) * pct)), by + 4, fillPaint);
                }
            } else {
                drawText(c, "NO SIGNAL", 42, 42);
            }

            drawBox(c, 3, 77, screenW - 6, 64);
            int maxRows = 4, rowH = 13;
            int end = Math.min(items.size(), scrollTop + maxRows);
            for (int i = scrollTop; i < end; i++) {
                WatchNext.Item it = items.get(i);
                int ry = 82 + (i - scrollTop) * rowH;
                boolean isSel = (i == sel);
                if (isSel) {
                    fillPaint.setColor(SEL_BG);
                    c.drawRect(7, ry - 1, screenW - 7, ry + rowH - 2, fillPaint);
                    drawGlyph(c, '\u25B6', 8, ry + 1);
                }
                int maxC = Math.max(1, (screenW - 26) / GLYPH_SZ);
                drawText(c, clipChars(it.title, maxC), 18, ry + 1);
            }
            if (scrollTop > 0) drawGlyph(c, '^', screenW / 2 - 4, 78);
            if (end < items.size()) drawGlyph(c, 'v', screenW / 2 - 4, 134);
        } else {
            // 320x180 widescreen GBC layout: Left tuned list + right radio preview card
            int lx = 5, ly = 22, lw = 178, lh = 138;
            drawBox(c, lx, ly, lw, lh);
            int maxRows = 8, rowH = 15;
            if (items.isEmpty()) {
                drawText(c, "NO SIGNAL", lx + 12, ly + 14);
            } else {
                int end = Math.min(items.size(), scrollTop + maxRows);
                for (int i = scrollTop; i < end; i++) {
                    WatchNext.Item it = items.get(i);
                    int ry = ly + 8 + (i - scrollTop) * rowH;
                    boolean isSel = (i == sel);
                    if (isSel) {
                        fillPaint.setColor(SEL_BG);
                        c.drawRect(lx + 4, ry, lx + lw - 4, ry + rowH - 1, fillPaint);
                        drawGlyph(c, '\u25B6', lx + 6, ry + 3);
                    }
                    int maxC = Math.max(1, (lw - 24) / GLYPH_SZ);
                    drawText(c, clipChars(it.title, maxC), lx + 16, ry + 3);
                }
                if (scrollTop > 0) drawGlyph(c, '^', lx + lw / 2 - 4, ly + 1);
                if (end < items.size()) drawGlyph(c, 'v', lx + lw / 2 - 4, ly + lh - 9);
            }

            int rx = 187, ry = 22, rw = screenW - rx - 5, rh = 138;
            drawBox(c, rx, ry, rw, rh);
            if (!items.isEmpty() && sel >= 0 && sel < items.size()) {
                WatchNext.Item cur = items.get(sel);
                int px = rx + 8, py = ry + 8, pw = rw - 16, ph = 62;
                fillPaint.setColor(0xFF181828);
                c.drawRect(px - 1, py - 1, px + pw + 1, py + ph + 1, fillPaint);
                Bitmap art = watchNext != null ? watchNext.art(cur) : null;
                dstR.set(px, py, px + pw, py + ph);
                if (art != null) {
                    WatchNext.drawCover(c, art, dstR, bmpPaint);
                } else {
                    fillPaint.setColor(cur.accentColor());
                    c.drawRect(dstR, fillPaint);
                }
                int maxC = Math.max(1, pw / GLYPH_SZ);
                drawText(c, clipChars(cur.title, maxC), px, py + ph + 6);
                if (!cur.appLabel.isEmpty()) {
                    drawText(c, clipChars(cur.appLabel, maxC), px, py + ph + 18);
                }
                String sub = cur.subtitle();
                if (!sub.isEmpty()) {
                    drawText(c, watchMeta(cur, maxC), px, py + ph + 30);
                }
                float pct = cur.progress();
                if (pct > 0f) {
                    int bx = px, by = ry + rh - 14, bw = pw;
                    fillPaint.setColor(0xFF404858);
                    c.drawRect(bx, by, bx + bw, by + 6, fillPaint);
                    fillPaint.setColor(0xFF38B858);
                    c.drawRect(bx + 1, by + 1, bx + 1 + Math.max(1, Math.round((bw - 2) * pct)), by + 5, fillPaint);
                }
            }

            // Bottom hint box
            drawBox(c, 5, screenH - 18, screenW - 10, 16);
            drawText(c, "OK:PLAY  L/R:APP  B:BACK", 14, screenH - 14);
        }
    }

    void drawHintPill(Canvas c, int screenW, int screenH, String hint) {
        if (hint == null || hint.isEmpty()) return;
        int maxChars = Math.max(4, (screenW - 14) / GLYPH_SZ);
        String text = clipChars(hint, maxChars);
        int w = measureText(text) + 10;
        int h = 12;
        int x = screenW - w - 3;
        int y = screenH - h - 2;
        fillPaint.setColor(0xD8182030);
        c.drawRect(x - 1, y - 1, x + w + 1, y + h + 1, fillPaint);
        fillPaint.setColor(BOX_BG);
        c.drawRect(x, y, x + w, y + h, fillPaint);
        drawText(c, text, x + 5, y + 2);
    }

    /** Episode and time left, in the longest form that fits. */
    private static String watchMeta(WatchNext.Item show, int maxChars) {
        String full = show.subtitle(), brief = full.replace(" left", "");
        for (String form : new String[]{full, brief, brief.replace(" \u00B7 ", " ")}) {
            if (sanitizeText(form).length() <= maxChars) return sanitizeText(form);
        }
        String episode = show.episodeLabel();
        return clipChars(episode.isEmpty() ? brief : episode, maxChars);
    }

    private static String clipChars(String s, int maxChars) {
        String clean = sanitizeText(s);
        if (clean.length() <= maxChars) return clean;
        if (maxChars <= 2) return clean.substring(0, maxChars);
        return clean.substring(0, maxChars - 2) + "..";
    }
}
