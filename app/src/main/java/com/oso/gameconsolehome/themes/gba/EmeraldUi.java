package com.oso.gameconsolehome.themes.gba;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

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
 * Pixel-exact Pokemon Emerald dialogue boxes, 9-patch menus, cursors, and bitmap font renderer
 * operating in logical 384 x 216 GBA TV coordinates.
 */
final class EmeraldUi {
    static final int SCREEN_W = 384, SCREEN_H = 216;
    private static final int BOX_BG = 0xFFF8F8F8;
    private static final int LINE_H = 15;
    private static final int GLYPH_DARK = 0xFF636363;
    private static final int GLYPH_SHAD = 0xFFCECECE;

    static final class MenuItem {
        final String label;
        final String badge;
        final Bitmap icon;
        final Object payload;

        MenuItem(String label, String badge, Bitmap icon, Object payload) {
            this.label = label;
            this.badge = badge;
            this.icon = icon;
            this.payload = payload;
        }
    }

    private static final class Glyph {
        final Rect src;
        final int adv;

        Glyph(int x, int y, int w, int h, int adv) {
            this.src = new Rect(x, y, x + w, y + h);
            this.adv = adv;
        }
    }

    private final Bitmap uiBmp;
    private final Bitmap fontBmp;
    private final Map<Character, Glyph> glyphs = new HashMap<>();
    private int spaceAdv = 4;

    private final Paint bmpPaint = new Paint();
    private final Paint fillPaint = new Paint();
    private final Rect srcR = new Rect();
    private final RectF dstR = new RectF();

    EmeraldUi(Context ctx) {
        bmpPaint.setFilterBitmap(false);
        bmpPaint.setAntiAlias(false);
        bmpPaint.setDither(false);
        fillPaint.setAntiAlias(false);
        fillPaint.setStyle(Paint.Style.FILL);

        AssetManager am = ctx.getAssets();
        uiBmp = loadAssetBitmap(am, "gba/emerald/ui.png");
        fontBmp = loadAssetBitmap(am, "gba/emerald/emerald_font.png");
        loadFontMetrics(am, "gba/emerald/emerald_font.txt");
    }

    static Bitmap loadAssetBitmap(AssetManager am, String path) {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        try (InputStream is = am.open(path)) {
            return BitmapFactory.decodeStream(is, null, opts);
        } catch (IOException e) {
            throw new IllegalStateException("Missing Emerald asset: " + path, e);
        }
    }

    private void loadFontMetrics(AssetManager am, String path) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(am.open(path)))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length != 6) continue;
                if ("SPACE".equals(parts[0])) {
                    spaceAdv = Integer.parseInt(parts[5]);
                    continue;
                }
                char ch = (char) Integer.parseInt(parts[0]);
                glyphs.put(ch, new Glyph(
                        Integer.parseInt(parts[1]),
                        Integer.parseInt(parts[2]),
                        Integer.parseInt(parts[3]),
                        Integer.parseInt(parts[4]),
                        Integer.parseInt(parts[5])
                ));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Missing Emerald font metrics: " + path, e);
        }
    }

    void drawNinePatch(Canvas c, int srcXOff, int x, int y, int w, int h) {
        int e = 8;
        int iw = Math.max(0, w - 2 * e);
        int ih = Math.max(0, h - 2 * e);

        // Fill crisp interior first so edges cleanly overlap interior margins
        fillPaint.setColor(BOX_BG);
        c.drawRect(x + 4, y + 4, x + w - 4, y + h - 4, fillPaint);

        // Corners
        blit(c, srcXOff + 0, 0, e, e, x, y, e, e);
        blit(c, srcXOff + 16, 0, e, e, x + w - e, y, e, e);
        blit(c, srcXOff + 0, 16, e, e, x, y + h - e, e, e);
        blit(c, srcXOff + 16, 16, e, e, x + w - e, y + h - e, e, e);

        // Edges
        if (iw > 0) {
            blit(c, srcXOff + 8, 0, e, e, x + e, y, iw, e);
            blit(c, srcXOff + 8, 16, e, e, x + e, y + h - e, iw, e);
        }
        if (ih > 0) {
            blit(c, srcXOff + 0, 8, e, e, x, y + e, e, ih);
            blit(c, srcXOff + 16, 8, e, e, x + w - e, y + e, e, ih);
        }
    }

    void drawMenuBox(Canvas c, int x, int y, int w, int h) {
        drawNinePatch(c, 0, x, y, w, h);
    }

    void drawSpeechBox(Canvas c, int x, int y, int w, int h) {
        drawNinePatch(c, 24, x, y, w, h);
    }

    private void blit(Canvas c, int sx, int sy, int sw, int sh, int dx, int dy, int dw, int dh) {
        srcR.set(sx, sy, sx + sw, sy + sh);
        dstR.set(dx, dy, dx + dw, dy + dh);
        c.drawBitmap(uiBmp, srcR, dstR, bmpPaint);
    }

    int measureText(String text) {
        if (text == null || text.isEmpty()) return 0;
        String clean = sanitizeText(text);
        int w = 0;
        for (int i = 0; i < clean.length(); i++) {
            w += charAdvance(clean.charAt(i));
        }
        return w;
    }

    void drawText(Canvas c, String text, int x, int y) {
        if (text == null || text.isEmpty()) return;
        String clean = sanitizeText(text);
        int cx = x;
        for (int i = 0; i < clean.length(); i++) {
            char ch = clean.charAt(i);
            if (ch == ' ') {
                cx += spaceAdv;
                continue;
            }
            Glyph g = glyphs.get(ch);
            if (g != null) {
                dstR.set(cx, y, cx + g.src.width(), y + g.src.height());
                c.drawBitmap(fontBmp, g.src, dstR, bmpPaint);
                cx += g.adv;
            } else {
                drawFallbackSymbol(c, ch, cx, y);
                cx += charAdvance(ch);
            }
        }
    }

    private int charAdvance(char ch) {
        if (ch == ' ') return spaceAdv;
        Glyph g = glyphs.get(ch);
        if (g != null) return g.adv;
        return 6;
    }

    private void drawFallbackSymbol(Canvas c, char ch, int x, int y) {
        // Minimal 2-pass pixel strokes for rare symbols (+, _, =, *) missing in the Emerald sheet
        if (ch == '+') {
            drawPixelStroke(c, x, y + 6, 5, 1);
            drawPixelStroke(c, x + 2, y + 4, 1, 5);
        } else if (ch == '_' || ch == '=') {
            drawPixelStroke(c, x, y + 10, 5, 1);
            if (ch == '=') drawPixelStroke(c, x, y + 7, 5, 1);
        } else {
            drawPixelStroke(c, x + 1, y + 6, 3, 2);
        }
    }

    private void drawPixelStroke(Canvas c, int x, int y, int w, int h) {
        fillPaint.setColor(GLYPH_SHAD);
        c.drawRect(x + 1, y + 1, x + 1 + w, y + 1 + h, fillPaint);
        fillPaint.setColor(GLYPH_DARK);
        c.drawRect(x, y, x + w, y + h, fillPaint);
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
            } else if (ch == '[') {
                out.append('(');
            } else if (ch == ']') {
                out.append(')');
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

    List<String> wrapText(String text, int maxWidth) {
        String clean = sanitizeText(text);
        List<String> lines = new ArrayList<>();
        String[] words = clean.split("\\s+");
        StringBuilder cur = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (cur.length() == 0) {
                cur.append(w);
            } else if (measureText(cur + " " + w) <= maxWidth) {
                cur.append(' ').append(w);
            } else {
                lines.add(cur.toString());
                cur.setLength(0);
                cur.append(w);
            }
        }
        if (cur.length() > 0) lines.add(cur.toString());
        if (lines.isEmpty()) lines.add("");
        return lines;
    }

    void drawDialogue(Canvas c, List<String> pageLines, int revealedChars, boolean complete, long nowMs) {
        int x = 8, y = 158, w = SCREEN_W - 16, h = 50;
        drawSpeechBox(c, x, y, w, h);

        int rem = revealedChars;
        int tx = x + 12;
        int ty = y + 9;
        int lastLineEndX = tx;
        int lastLineY = ty;
        for (int i = 0; i < Math.min(2, pageLines.size()); i++) {
            String line = pageLines.get(i);
            String vis = rem >= line.length() ? line : line.substring(0, Math.max(0, rem));
            drawText(c, vis, tx, ty + i * LINE_H);
            lastLineEndX = tx + measureText(vis) + 4;
            lastLineY = ty + i * LINE_H + 4;
            rem -= line.length();
            if (rem <= 0) break;
        }

        if (complete) {
            int bob = ((nowMs / 180) % 2 == 0) ? 0 : 2;
            int triX = Math.min(x + w - 18, lastLineEndX);
            blit(c, 48, 0, 8, 7, triX, lastLineY + bob, 8, 7);
        }
    }

    void drawMenu(Canvas c, String title, List<MenuItem> items, int sel, int scrollTop,
                  boolean wide, String footerHint) {
        int maxRows = wide ? 6 : Math.min(items.size(), 10);
        int rowH = wide ? 19 : 15;
        int headerH = (title != null && !title.isEmpty()) ? 22 : 8;
        int footerH = (footerHint != null && !footerHint.isEmpty()) ? 17 : 8;
        int contentH = Math.max(1, maxRows) * rowH;

        int w = wide ? 236 : 114;
        int h = Math.min(SCREEN_H - 12, headerH + contentH + footerH);
        int x = wide ? (SCREEN_W - w - 8) : (SCREEN_W - w - 6);
        int y = wide ? Math.max(6, (SCREEN_H - h) / 2 - 4) : 6;

        drawMenuBox(c, x, y, w, h);

        int innerX = x + 10;
        int curY = y + 7;
        if (title != null && !title.isEmpty()) {
            drawText(c, title, innerX, curY);
            if (!items.isEmpty()) {
                String countStr = (sel + 1) + "/" + items.size();
                drawText(c, countStr, x + w - 10 - measureText(countStr), curY);
            }
            curY += 13;
            fillPaint.setColor(0xFFD0D0DC);
            c.drawRect(x + 7, curY, x + w - 7, curY + 1, fillPaint);
            curY += 2;
        }

        if (items.isEmpty()) {
            drawText(c, "(None available)", innerX + 8, curY + 6);
        } else {
            int end = Math.min(items.size(), scrollTop + maxRows);
            for (int idx = scrollTop; idx < end; idx++) {
                MenuItem item = items.get(idx);
                int rowY = curY + (idx - scrollTop) * rowH;
                boolean isSel = (idx == sel);
                int cursorY = rowY + (rowH - 8) / 2;
                int rowTextY = cursorY - 1;
                if (isSel) {
                    fillPaint.setColor(0xFFE8EEF8);
                    c.drawRect(x + 7, rowY, x + w - 7, rowY + rowH - 1, fillPaint);
                    blit(c, 60, 0, 7, 10, innerX, cursorY, 7, 10);
                }

                int textX = innerX + 10;
                if (wide && item.icon != null) {
                    int iconSize = 14;
                    int iconY = rowY + (rowH - iconSize) / 2;
                    dstR.set(textX, iconY, textX + iconSize, iconY + iconSize);
                    c.drawBitmap(item.icon, null, dstR, bmpPaint);
                    textX += iconSize + 5;
                }

                int badgeW = 0;
                if (item.badge != null && !item.badge.isEmpty()) {
                    badgeW = measureText(item.badge) + 8;
                    drawText(c, item.badge, x + w - 10 - measureText(item.badge), rowTextY);
                }

                int maxLabelW = (x + w - 10 - badgeW) - textX;
                String clipped = clipToWidth(item.label, maxLabelW);
                drawText(c, clipped, textX, rowTextY);
            }
        }

        if (footerHint != null && !footerHint.isEmpty()) {
            fillPaint.setColor(0xFFD0D0DC);
            c.drawRect(x + 7, y + h - 17, x + w - 7, y + h - 16, fillPaint);
            drawText(c, footerHint, innerX, y + h - 15);
        }
    }

    private String clipToWidth(String text, int maxW) {
        String s = sanitizeText(text);
        if (measureText(s) <= maxW) return s;
        String ell = "...";
        int ellW = measureText(ell);
        StringBuilder sb = new StringBuilder();
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            int adv = charAdvance(ch);
            if (w + adv + ellW > maxW) break;
            sb.append(ch);
            w += adv;
        }
        sb.append(ell);
        return sb.toString();
    }

    void drawLocationBanner(Canvas c, String label, float alpha) {
        if (alpha <= 0.01f || label == null || label.isEmpty()) return;
        int w = Math.max(96, measureText(label) + 20);
        int h = 24;
        int slideY = Math.round(-h * (1f - alpha)) + 6;
        c.saveLayerAlpha(4, slideY - 2, 4 + w + 4, slideY + h + 4, Math.round(alpha * 255));
        drawMenuBox(c, 6, slideY, w, h);
        drawText(c, label, 16, slideY + 7);
        c.restore();
    }

    void drawStallTag(Canvas c, String tag, int cx, int y) {
        if (tag == null || tag.isEmpty()) return;
        int tw = measureText(tag);
        int pad = 3;
        int x0 = cx - tw / 2 - pad;
        int w = tw + pad * 2;
        fillPaint.setColor(0xE8324868);
        c.drawRect(x0 - 1, y - 2, x0 + w + 1, y + 12, fillPaint);
        fillPaint.setColor(0xFFF8F8F0);
        c.drawRect(x0, y - 1, x0 + w, y + 11, fillPaint);
        drawText(c, tag, cx - tw / 2, y + 1);
    }

    /** Authentic GBA Emerald PokéNav MATCH CALL Watch Next screen (384 x 216 logical). */
    void drawPokeNav(Canvas c, List<WatchNext.Item> items, int sel, int scrollTop,
                     String filterLabel, WatchNext watchNext) {
        // Teal metallic PokéNav backdrop
        fillPaint.setColor(0xFF144E4B);
        c.drawRect(0, 0, SCREEN_W, SCREEN_H, fillPaint);
        fillPaint.setColor(0xFF1D6A64);
        for (int y = 24; y < SCREEN_H - 18; y += 4) {
            c.drawRect(0, y, SCREEN_W, y + 1, fillPaint);
        }

        // Top PokéNav banner bar
        fillPaint.setColor(0xFF0E3A38);
        c.drawRect(0, 0, SCREEN_W, 23, fillPaint);
        fillPaint.setColor(0xFF4CD6B8);
        c.drawRect(0, 22, SCREEN_W, 24, fillPaint);

        // White pill for title + filter tab
        drawMenuBox(c, 4, 2, 166, 19);
        drawText(c, "POKENAV MATCH CALL", 13, 5);
        drawMenuBox(c, 174, 2, 134, 19);
        String filt = "< " + filterLabel + " >";
        drawText(c, clipToWidth(filt, 118), 182, 5);
        drawMenuBox(c, 312, 2, 68, 19);
        String cnt = items.isEmpty() ? "0/0" : ((sel + 1) + "/" + items.size());
        drawText(c, cnt, 312 + (68 - measureText(cnt)) / 2, 5);

        // Left queue box
        int lx = 6, ly = 27, lw = 214, lh = 166;
        drawMenuBox(c, lx, ly, lw, lh);
        int maxRows = 6, rowH = 24;
        if (items.isEmpty()) {
            drawText(c, "No shows queued.", lx + 14, ly + 18);
        } else {
            int end = Math.min(items.size(), scrollTop + maxRows);
            for (int i = scrollTop; i < end; i++) {
                WatchNext.Item item = items.get(i);
                int ry = ly + 10 + (i - scrollTop) * rowH;
                boolean isSel = (i == sel);
                if (isSel) {
                    fillPaint.setColor(0xFFD6F2EA);
                    c.drawRect(lx + 7, ry, lx + lw - 7, ry + rowH - 2, fillPaint);
                    blit(c, 60, 0, 7, 10, lx + 10, ry + 5, 7, 10);
                }
                String tag = item.timeLeft();
                if (tag.isEmpty()) tag = item.appLabel;
                tag = clipToWidth(tag, 54);
                int tagW = tag.isEmpty() ? 0 : measureText(tag) + 6;
                String title = clipToWidth(item.title, lw - 28 - tagW);
                drawText(c, title, lx + 20, ry + 3);
                if (!tag.isEmpty()) {
                    drawText(c, tag, lx + lw - 10 - measureText(tag), ry + 3);
                }
                float pct = item.progress();
                if (pct > 0f) {
                    int bx = lx + 20, by = ry + 18, bw = lw - 32;
                    fillPaint.setColor(0xFF98A8A8);
                    c.drawRect(bx, by, bx + bw, by + 2, fillPaint);
                    fillPaint.setColor(0xFF28A868);
                    c.drawRect(bx, by, bx + Math.max(2, Math.round(bw * pct)), by + 2, fillPaint);
                }
            }
            if (scrollTop > 0) blit(c, 48, 0, 8, 7, lx + lw / 2 - 4, ly + 2, 8, 7);
            if (end < items.size()) blit(c, 48, 0, 8, 7, lx + lw / 2 - 4, ly + lh - 9, 8, 7);
        }

        // Right detail card
        int rx = 224, ry = 27, rw = 154, rh = 166;
        drawMenuBox(c, rx, ry, rw, rh);
        if (!items.isEmpty() && sel >= 0 && sel < items.size()) {
            WatchNext.Item cur = items.get(sel);
            int px = rx + 10, py = ry + 10, pw = rw - 20, ph = 74;
            fillPaint.setColor(0xFF18242C);
            c.drawRect(px - 1, py - 1, px + pw + 1, py + ph + 1, fillPaint);
            Bitmap art = watchNext != null ? watchNext.art(cur) : null;
            dstR.set(px, py, px + pw, py + ph);
            if (art != null) {
                WatchNext.drawCover(c, art, dstR, bmpPaint);
            } else {
                int ac = cur.accentColor();
                fillPaint.setColor(Color.rgb(Color.red(ac) / 2 + 20, Color.green(ac) / 2 + 24, Color.blue(ac) / 2 + 30));
                c.drawRect(dstR, fillPaint);
                String badge = cur.typeLabel();
                drawText(c, badge, px + Math.max(4, (pw - measureText(badge)) / 2), py + ph / 2 - 6);
            }
            int ty = py + ph + 6;
            List<String> wrapped = wrapText(cur.title, pw);
            for (int i = 0; i < Math.min(2, wrapped.size()); i++) {
                drawText(c, wrapped.get(i), px, ty + i * 14);
            }
            int metaY = ty + Math.min(2, wrapped.size()) * 14 + 3;
            if (!cur.appLabel.isEmpty()) {
                drawText(c, clipToWidth(cur.appLabel, pw), px, metaY);
                metaY += 13;
            }
            String sub = cur.subtitle();
            if (!sub.isEmpty() && metaY < ry + rh - 22) {
                drawText(c, clipToWidth(sub, pw), px, metaY);
            }
            float pct = cur.progress();
            if (pct > 0f) {
                int bx = px, by = ry + rh - 14, bw = pw;
                fillPaint.setColor(0xFF485858);
                c.drawRect(bx, by, bx + bw, by + 5, fillPaint);
                fillPaint.setColor(0xFF38C878);
                c.drawRect(bx + 1, by + 1, bx + 1 + Math.max(1, Math.round((bw - 2) * pct)), by + 4, fillPaint);
            }
        }

        // Bottom hint strip (crisp flat bar so text clears borders cleanly)
        fillPaint.setColor(0xFF0E3A38);
        c.drawRect(0, SCREEN_H - 19, SCREEN_W, SCREEN_H, fillPaint);
        fillPaint.setColor(0xFF4CD6B8);
        c.drawRect(6, SCREEN_H - 17, SCREEN_W - 6, SCREEN_H - 2, fillPaint);
        fillPaint.setColor(BOX_BG);
        c.drawRect(7, SCREEN_H - 16, SCREEN_W - 7, SCREEN_H - 3, fillPaint);
        drawText(c, "OK: Resume   Left/Right: Filter App   Back: Close", 14, SCREEN_H - 15);
    }

    void drawHintPill(Canvas c, String hint) {
        if (hint == null || hint.isEmpty()) return;
        int tw = measureText(hint);
        int w = tw + 12;
        int x = SCREEN_W - w - 6;
        int y = SCREEN_H - 18;
        fillPaint.setColor(0xAA182438);
        c.drawRect(x - 1, y - 1, x + w + 1, y + 14, fillPaint);
        fillPaint.setColor(Color.WHITE);
        c.drawRect(x, y, x + w, y + 13, fillPaint);
        drawText(c, hint, x + 6, y + 2);
    }
}
