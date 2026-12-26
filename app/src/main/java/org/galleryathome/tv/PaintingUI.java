package org.galleryathome.tv;

import static org.galleryathome.tv.Catalogue.*;
import static org.galleryathome.tv.GalleryView.*;

import android.graphics.*;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import java.util.*;

/** All geometry is in a 1920 x 1080 design space. The focus indicator follows the remote. */
final class PaintingUI {
    private static final int BG = 0xff101718, PANEL = 0xff172223, INK = 0xff121c1c, ON = 0xfffaf6ec,
                             GOLD = 0xfff1cb91, GOLD_LIGHT = 0xffffdc9f, SOFT = 0xffbfcbc8,
                             MID = 0xff90a3a1, BORDER = 0xff364546, OFF = 0xff768684, DARK = 0xff030505;
    private static final Typeface FONT = Typeface.create("sans-serif", 0),
                                  STRONG = Typeface.create("sans-serif-medium", 0),
                                  DISPLAY = Typeface.create("serif", 0),
                                  ITALIC = Typeface.create("serif", Typeface.ITALIC);
    private final GalleryView g;
    private final TextPaint p =
            new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.FILTER_BITMAP_FLAG);
    private Canvas c;
    PaintingUI(GalleryView view) { g = view; }
    private void box(float x, float y, float w, float h, int colour, float radius) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(colour);
        c.drawRoundRect(x, y, x + w, y + h, radius, radius, p);
    }
    private void ring(float x, float y, float w, float h, int colour, float radius, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(colour);
        c.drawRoundRect(x, y, x + w, y + h, radius, radius, p);
        p.setStyle(Paint.Style.FILL);
    }
    private void line(float a, float b, float x, float y, int color, float thick) {
        p.setStrokeWidth(thick);
        p.setColor(color);
        c.drawLine(a, b, x, y, p);
    }
    private void font(Typeface face, float size, int color) {
        p.setTypeface(face);
        p.setTextSize(size);
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
    }
    private float measure(String s, Typeface f, float size) {
        font(f, size, ON);
        return p.measureText(s);
    }
    private void text(String s, float x, float y, float size, Typeface face, int color) {
        font(face, size, color);
        c.drawText(s, x, y, p);
    }
    private void right(String s, float x, float y, float size, Typeface face, int color) {
        text(s, x - measure(s, face, size), y, size, face, color);
    }
    private void centre(String s, float x, float y, float size, Typeface face, int color) {
        text(s, x - measure(s, face, size) / 2, y, size, face, color);
    }
    private void fit(String s, float x, float y, float width, float size, Typeface face, int color) {
        font(face, size, color);
        if (p.measureText(s) > width)
            p.setTextSize(Math.max(.85f * size, width * size / p.measureText(s)));
        c.drawText(TextUtils.ellipsize(s, p, width, TextUtils.TruncateAt.END).toString(), x, y, p);
    }
    private void cap(String s, float x, float y, int col) {
        p.setLetterSpacing(.115f);
        text(s.toUpperCase(Locale.UK), x, y, 21, STRONG, col);
        p.setLetterSpacing(0);
    }
    private List<String> lines(String s, float width, float size, Typeface face) {
        ArrayList<String> out = new ArrayList<>();
        font(face, size, ON);
        s = s.trim();
        while (!s.isEmpty()) {
            int n = Math.max(1, p.breakText(s, true, width, null));
            if (n < s.length()) {
                int space = s.lastIndexOf(' ', n);
                if (space > n / 3) n = space;
            }
            out.add(s.substring(0, n).trim());
            s = s.substring(n).trim();
        }
        return out;
    }
    private float paragraph(String s, float x, float y, float w, float size, float lead, Typeface face,
            int colour, int limit) {
        List<String> words = lines(s, w, size, face);
        for (int i = 0; i < Math.min(words.size(), limit); i++) {
            String v = words.get(i);
            if (i == limit - 1 && words.size() > limit)
                v = TextUtils.ellipsize(v + "…", p, w, TextUtils.TruncateAt.END).toString();
            text(v, x, y, size, face, colour);
            y += lead;
        }
        return y;
    }
    private void shade(float x, float y, float w, float h, boolean vertical, int start, int end) {
        p.setColor(0xffffffff);
        p.setShader(new LinearGradient(
                x, y, vertical ? x : x + w, vertical ? y + h : y, start, end, Shader.TileMode.CLAMP));
        c.drawRect(x, y, x + w, y + h, p);
        p.setShader(null);
    }
    private void image(Bitmap b, float x, float y, float w, float h, boolean cover, float align) {
        if (b == null || b.isRecycled()) return;
        float sx = w / b.getWidth(), sy = h / b.getHeight(),
              s = cover ? Math.max(sx, sy) : Math.min(sx, sy);
        float ww = b.getWidth() * s, hh = b.getHeight() * s;
        float left = x + (w - ww) * .5f, top = y + (h - hh) * align;
        c.save();
        c.clipRect(x, y, x + w, y + h);
        p.setColor(Color.WHITE);
        c.drawBitmap(b, null, new RectF(left, top, left + ww, top + hh), p);
        c.restore();
    }
    private void heart(float x, float y, float size, boolean on, int col) {
        c.save();
        c.translate(x, y);
        c.scale(size / 32, size / 32);
        Path path = new Path();
        path.moveTo(16, 29);
        path.cubicTo(13, 26, 1, 18, 1, 10);
        path.cubicTo(1, 0, 12, 0, 16, 7);
        path.cubicTo(20, 0, 31, 0, 31, 10);
        path.cubicTo(31, 18, 19, 26, 16, 29);
        path.close();
        p.setStyle(on ? Paint.Style.FILL : Paint.Style.STROKE);
        p.setStrokeWidth(2.6f);
        p.setColor(col);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }
    private void triangle(float x, float y, float s, int color) {
        Path path = new Path();
        path.moveTo(x, y - s);
        path.lineTo(x + s * 1.58f, y);
        path.lineTo(x, y + s);
        path.close();
        p.setColor(color);
        c.drawPath(path, p);
    }
    private void chevron(float x, float y, int col) {
        line(x - 5, y - 9, x + 4, y, col, 3);
        line(x + 4, y, x - 5, y + 9, col, 3);
    }
    private void gear(float x, float y, int color) {
        c.save();
        c.translate(x, y);
        p.setColor(color);
        p.setStrokeWidth(4);
        p.setStyle(Paint.Style.STROKE);
        c.drawCircle(0, 0, 13, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(0, 0, 4, p);
        for (int i = 0; i < 8; i++) {
            box(-2.8f, -19, 5.6f, 7, color, 1);
            c.rotate(45);
        }
        c.restore();
    }
    private void hit(float x, float y, float w, float h, Runnable r) {
        g.hits.add(new Hot(new RectF(x, y, x + w, y + h), r));
    }
    private void button(float x, float y, float w, float h, String s, boolean focus, boolean play,
            Runnable action) {
        box(x, y, w, h, focus ? GOLD_LIGHT : 0xee1b2728, 11);
        if (!focus) ring(x, y, w, h, 0xff50615e, 11, 1.8f);
        int ink = focus ? INK : ON;
        float size = h >= 74 ? 28 : 25;
        float l = x + (w - measure(s, STRONG, size) - (play ? 37 : 0)) / 2;
        if (play) {
            triangle(l, y + h / 2, 12, ink);
            l += 37;
        }
        text(s, l, y + h / 2 + size * .35f, size, STRONG, ink);
        hit(x, y, w, h, action);
    }
    void draw(Canvas canvas) {
        c = canvas;
        c.drawColor(DARK);
        c.save();
        float scale = g.scale();
        c.translate(g.getWidth() * .5f - 960 * scale, g.getHeight() * .5f - 540 * scale);
        c.scale(scale, scale);
        c.clipRect(0, 0, 1920, 1080);
        c.drawColor(BG);
        if (g.showing())
            painting();
        else if (g.screen == PREFS)
            settings();
        else if (g.screen == LIST)
            list();
        else {
            header();
            if (g.tab == 5)
                list();
            else
                collection();
        }
        if (g.picker >= 0) {
            g.hits.clear();
            dialog();
        }
        if (g.messageUntil > SystemClock.uptimeMillis() && g.picker < 0) {
            float width = Math.min(1650, measure(g.message, STRONG, 26) + 72);
            float base = g.screen == INFO || g.screen == CREDIT ? 990 : 980;
            box(960 - width / 2, base - 51, width, 75, 0xf01a2627, 12);
            centre(g.message, 960, base - 3, 26, STRONG, ON);
        }
        c.restore();
    }
    private void header() {
        box(83, 53, 8, 33, GOLD, 1);
        box(99, 45, 8, 49, GOLD, 1);
        box(115, 53, 8, 33, GOLD, 1);
        text("Gallery at Home", 148, 83, 39, DISPLAY, ON);
        float x = 603;
        for (int i = 0; i < 6; i++) {
            String label = TABS_TEXT[i];
            float w = measure(label, STRONG, 28) + 52 + (i == 5 ? 39 : 0);
            boolean active = g.tab == i, focused = active && g.cursor == TABS && !g.gear;
            if (focused)
                box(x, 37, w, 66, GOLD, 12);
            else if (active)
                box(x + 24, 107, w - 48, 4, GOLD, 2);
            int color = focused ? INK : active ? GOLD : SOFT;
            if (i == 5) heart(x + 25, 57, 29, g.favourites.ids.size() > 0, color);
            text(label, x + 26 + (i == 5 ? 39 : 0), 80, 28, STRONG, color);
            int idx = i;
            hit(x, 30, w, 82, () -> g.selectTab(idx));
            x += w + 16;
        }
        boolean f = g.cursor == TABS && g.gear;
        if (f) box(1766, 36, 72, 68, GOLD, 14);
        gear(1802, 70, f ? INK : ON);
        hit(1760, 30, 85, 84, g::pref);
        line(0, 136, 1920, 136, BORDER, 1.4f);
    }
    private void hero() {
        box(0, 138, 1920, 459, PANEL, 0);
        image(g.pics.cover, 670, 138, 1250, 459, true, .49f);
        shade(665, 404, 1256, 193, true, 0x00061112, 0x90061112);
        shade(665, 138, 550, 459, false, PANEL, 0x00172223);
        cap("1,450 paintings     /     50 rooms", 85, 217, GOLD);
        text("The Permanent", 80, 316, 84, DISPLAY, ON);
        text("Collection", 80, 406, 84, ITALIC, GOLD);
        int at = g.cursor == ACTIONS ? g.action : -1;
        button(85, 465, 306, 77, "Play highlights", at == 0, true, () -> g.useAction(0));
        button(410, 465, 246, 77, "All paintings", at == 1, false, () -> g.useAction(1));
        if (at == 2) ring(1122, 161, 714, 408, GOLD_LIGHT, 12, 6);
        Work painting = g.data.works.get(g.data.hero);
        p.setShadowLayer(7, 0, 3, Color.BLACK);
        right(painting.title, 1806, 509, 32, DISPLAY, ON);
        right(painting.artist, 1806, 548, 25, STRONG, GOLD_LIGHT);
        p.clearShadowLayer();
        hit(1000, 152, 870, 418, () -> g.useAction(2));
    }
    private void footer(String left, String right) {
        line(83, 975, 1837, 975, BORDER, 1.7f);
        text(left, 83, 1025, 24, FONT, SOFT);
        right(right, 1837, 1025, 24, STRONG, GOLD);
    }
    private String pages(int pos, int total) {
        int page = Math.max(0, pos) / 10;
        return (page * 10 + 1) + "–" + Math.min(total, (page + 1) * 10) + "  /  "
                + String.format(Locale.UK, "%,d", total);
    }
    private void collection() {
        List<Route> cat = g.category();
        boolean main = g.tab == 0 && g.cursor < 5;
        int start = main ? 0 : Math.max(0, g.cursor) / 10 * 10;
        if (main) {
            hero();
            text("Rooms", 83, 662, 42, DISPLAY, ON);
            right("01–05   /   50", 1836, 658, 25, STRONG, SOFT);
        } else {
            text(TABS_TEXT[g.tab], 81, 225, 60, DISPLAY, ON);
            String sub = g.cursor >= 0
                    ? cat.get(g.cursor).desc
                    : new String[] {"Explore the collection, room by room.",
                              "Follow an artist across the collection.",
                              "Find a subject that catches your eye.", "Visit a collection by city.",
                              "Choose a curated walk or see every painting.", ""}[g.tab];
            fit(sub, 84, 278, 1710, 26, FONT, SOFT);
            right(pages(g.cursor, cat.size()), 1836, 222, 26, STRONG, GOLD);
        }
        int end = Math.min(cat.size(), start + (main ? 5 : 10));
        for (int i = start; i < end; i++) {
            int n = i - start;
            Route r = cat.get(i);
            String desc =
                    (g.tab == 0 ? "Room " + String.format(Locale.UK, "%02d", i + 1) + "   ·   " : "")
                    + String.format(Locale.UK, "%,d paintings", r.ids.size());
            if (g.tab == 3) desc = r.desc.split("  ·  ")[0] + "   ·   " + desc;
            card(84 + (n % 5) * 356, main ? 692 : 322 + (n / 5) * 321, main ? 174 : 196, i, r.cover,
                    r.title, desc, true);
        }
        footer("Arrows to browse     ·     OK to open     ·     Back to return",
                g.cursor == TABS && g.gear ? "Settings" : "Channel + / −    Skip a page");
    }
    private void card(
            float x, float y, float height, int i, String id, String title, String sub, boolean crop) {
        boolean active = g.cursor == i;
        final float width = 328;
        if (active) ring(x - 7, y - 7, width + 14, height + 14, GOLD_LIGHT, 12, 5);
        box(x, y, width, height, DARK, 7);
        Bitmap b = g.pics.tile(id);
        if (b != null) {
            Path edge = new Path();
            edge.addRoundRect(x, y, x + width, y + height, 6, 6, Path.Direction.CW);
            c.save();
            c.clipPath(edge);
            image(b, x, y, width, height, crop, crop ? .38f : .5f);
            c.restore();
        }
        if (!crop && g.saved.contains(id)) {
            box(x + width - 54, y + 9, 45, 43, 0xc5071011, 9);
            heart(x + width - 45, y + 18, 27, true, GOLD_LIGHT);
        }
        fit(title, x, y + height + 43, width, 27, STRONG, active ? GOLD_LIGHT : ON);
        fit(sub, x, y + height + 77, width, 23, FONT, SOFT);
        hit(x - 4, y - 4, width + 8, height + 90, () -> g.selectCard(i));
    }
    private void list() {
        Route r = g.activeList();
        boolean fav = g.favouriteList();
        int total = r.ids.size();
        if (total == 0) {
            heart(923, 353, 74, false, GOLD);
            centre("Your favourite paintings", 960, 529, 64, DISPLAY, ON);
            centre("Press Down while viewing a painting to save it here.", 960, 610, 33, FONT, SOFT);
            centre("You can also choose Add to favourites from its label.", 960, 658, 28, FONT, SOFT);
            footer("Browse with Left and Right", "0 paintings");
            return;
        }
        float y = fav ? 229 : 124;
        if (!fav) {
            String section = g.tab == 0 && g.rootCursor < 0 ? "Tours" : TABS_TEXT[g.tab];
            cap(section + "   /   "
                            + (g.tab == 0 && g.rootCursor >= 0
                                            ? "Room " + (g.rootCursor + 1) + "   /   "
                                            : "")
                            + String.format(Locale.UK, "%,d paintings", total),
                    84, 69, GOLD);
            hit(62, 20, 590, 70, g::back);
        }
        fit(r.title, 82, y, 844, fav ? 57 : 52, DISPLAY, ON);
        int a = g.cursor == ACTIONS ? g.action : -1;
        button(1014, y - 52, 245, 69, "Play", a == 0, true, () -> g.useAction(0));
        button(1276, y - 52, 257, 69, g.value(ORDER), a == 1, false, () -> g.useAction(1));
        button(1550, y - 52, 285, 69, g.value(INTERVAL), a == 2, false, () -> g.useAction(2));
        int start = Math.max(0, g.cursor) / 10 * 10;
        Work w = g.cursor >= 0 ? g.data.works.get(r.ids.get(g.cursor)) : null;
        if (fav) {
            fit(w == null ? r.desc : w.title + "   ·   " + w.artist, 84, 286, 1740, 26, FONT, SOFT);
        } else {
            paragraph(r.desc, 84, 185, 1730, 27, 35, FONT, SOFT, 2);
            cap(w == null ? "Choose a painting" : g.tab == 0 ? w.section : w.room, 84, 279, GOLD);
            if (w != null) fit(w.title, 772, 279, 1063, 27, STRONG, ON);
        }
        for (int i = start; i < Math.min(total, start + 10); i++) {
            int n = i - start;
            Work v = g.data.works.get(r.ids.get(i));
            card(84 + (n % 5) * 356, 326 + (n / 5) * 320, 195, i, v.id, v.title, v.artist, false);
        }
        footer("OK to open     ·     Channel + / − to skip a page     ·     Back to return",
                pages(g.cursor, total));
    }
    private void painting() {
        c.drawColor(DARK);
        Work w = g.current();
        boolean detail = g.screen == DETAIL, info = g.screen == INFO || g.screen == CREDIT;
        float width = info ? 1054 : 1920;
        Bitmap b = g.photo != null ? g.photo
                                   : (w.id.equals(g.data.hero) ? g.pics.cover : g.pics.tile(w.id));
        float ar = b == null ? w.w / (float) w.h : b.getWidth() / (float) b.getHeight();
        float W = Math.min(width, 1080 * ar), H = W / ar;
        if (detail) {
            W *= ZOOMS[g.zoomIndex];
            H *= ZOOMS[g.zoomIndex];
            g.maxPanX = Math.max(0, (W - width) / 2);
            g.maxPanY = Math.max(0, (H - 1080) / 2);
            g.panX = Math.max(-g.maxPanX, Math.min(g.maxPanX, g.panX));
            g.panY = Math.max(-g.maxPanY, Math.min(g.maxPanY, g.panY));
        }
        float left = (width - W) / 2, top = (1080 - H) / 2;
        if (b != null && !info && (!detail || g.zoomIndex == 0)) {
            // Centre on whole physical pixels so an odd-width image isn't blurred by
            // an extra half-pixel interpolation on the Canvas.
            float scale = g.scale();
            int dw = Math.round(W * scale), dh = Math.round(H * scale);
            float px = ((g.getWidth() - dw) / 2 - (g.getWidth() * .5f - 960 * scale)) / scale;
            float py = ((g.getHeight() - dh) / 2 - (g.getHeight() * .5f - 540 * scale)) / scale;
            p.setColor(Color.WHITE);
            c.drawBitmap(b, null, new RectF(px, py, px + dw / scale, py + dh / scale), p);
        } else if (b != null) {
            image(b, left + (detail ? g.panX : 0), top + (detail ? g.panY : 0), W, H, false, .5f);
        }
        if (info) {
            hit(0, 0, width, 1080, g::back);
            box(width, 0, 1920 - width, 1080, PANEL, 0);
            if (g.screen == INFO)
                label(w);
            else
                credits(w);
            return;
        }
        if (detail) {
            box(77, 54, 163, 74, 0xcc0b1416, 12);
            centre(String.format(Locale.UK, "%.1f×", ZOOMS[g.zoomIndex]), 159, 103, 32, STRONG, ON);
            if (W > width || H > 1080) {
                float scale = Math.min(182 / W, 121 / H), x = 1816 - W * scale, y = 996 - H * scale;
                box(x, y, W * scale, H * scale, 0xbb091516, 2);
                ring(x, y, W * scale, H * scale, SOFT, 2, 2);
                ring(x + Math.max(0, -left - g.panX) * scale, y + Math.max(0, -top - g.panY) * scale,
                        Math.min(width, W) * scale, Math.min(1080, H) * scale, GOLD_LIGHT, 2, 4);
            }
            hit(0, 0, 1920, 1080, g::zoom);
            hit(30, 30, 260, 150, g::back);
        } else {
            caption(w, left, top);
            if (g.saved.contains(w.id)) {
                box(1778, 54, 67, 63, 0x9a080e0e, 12);
                heart(1793, 68, 37, true, GOLD);
            }
            hit(0, 0, 450, 1080, () -> g.move(-1));
            hit(450, 0, 1020, 1080, g::info);
            hit(1470, 0, 450, 1080, () -> g.move(1));
            hit(1712, 16, 208, 155, g::heart);
        }
        if ((g.wait || g.reduced || g.photo == null) && g.messageUntil <= SystemClock.uptimeMillis()) {
            String s = g.wait         ? (detail ? "Loading detail…" : "Loading…")
                    : g.photo == null ? "Preview only"
                                      : "Available resolution";
            float sw = measure(s, STRONG, 22) + 44;
            box(78, 965, sw, 52, 0xc0061011, 10);
            text(s, 100, 999, 22, STRONG, SOFT);
        }
    }
    private void caption(Work w, float margin, float top) {
        float x = 76, y = 88;
        float free = margin - x - 26;
        boolean beside = free > 212;
        float width = beside ? free : 930;
        List<String> title = lines(w.title, width, 37, DISPLAY),
                     artist = lines(w.artist, width, 27, STRONG);
        if (beside
                && (title.size() > 4 || artist.size() > 2 || wordTooWide(w.title, width, 37, DISPLAY)
                        || wordTooWide(w.artist, width, 27, STRONG))) {
            beside = false;
            width = 930;
            title = lines(w.title, width, 37, DISPLAY);
            artist = lines(w.artist, width, 27, STRONG);
        }
        float bottom = 52 + title.size() * 44 + artist.size() * 34 + 19, max = 0;
        for (String t : title) max = Math.max(max, measure(t, DISPLAY, 37));
        for (String a : artist) max = Math.max(max, measure(a, STRONG, 27));
        if (!beside && top < bottom + 10 && margin < x + max + 16)
            box(x - 21, 42, max + 42, bottom - 30, 0xb5061011, 9);
        p.setShadowLayer(5, 0, 2, 0x99000000);
        for (String t : title) {
            text(t, x, y, 37, DISPLAY, ON);
            y += 44;
        }
        y -= 2;
        for (String a : artist) {
            text(a, x, y, 27, STRONG, GOLD_LIGHT);
            y += 34;
        }
        p.clearShadowLayer();
    }
    private boolean wordTooWide(String t, float max, float size, Typeface face) {
        for (String s : t.split(" "))
            if (measure(s, face, size) > max) return true;
        return false;
    }
    private void label(Work w) {
        final float x = 1110, W = 733;
        cap("Room " + String.format(Locale.UK, "%02d", w.roomNo), x, 69, GOLD);
        right((g.walk.index + 1) + " / " + g.walk.size(), 1840, 69, 24, STRONG, SOFT);
        String by = w.artist + "   ·   " + w.date;
        float size = 1;
        while (size > .76f) {
            float height = 50 * lines(w.title, W, 44 * size, DISPLAY).size()
                    + 35 * lines(by, W, 29 * size, STRONG).size()
                    + 30 * lines(w.medium, W, 24 * size, FONT).size()
                    + 38 * lines(w.note, W, 30 * size, DISPLAY).size();
            if (height * size < 294) break;
            size -= .05f;
        }
        float baseline = paragraph(w.title, x, 130, W, 44 * size, 50 * size, DISPLAY, ON, 4) + 1;
        baseline = paragraph(by, x, baseline, W, 29 * size, 35 * size, STRONG, GOLD, 3) + 1;
        baseline = paragraph(w.medium, x, baseline, W, 24 * size, 30 * size, FONT, SOFT, 3);
        baseline = paragraph(w.note, x, baseline + 14, W, 30 * size, 38 * size, DISPLAY, ON, 3) + 11;
        fit(w.place, x, baseline, W, 25, STRONG, SOFT);
        String[] rows = g.infoLabels();
        for (int i = 0; i < rows.length; i++) {
            String v = i == 2 ? "Best available"
                    : i == 3  ? g.value(ORDER)
                    : i == 4  ? g.value(INTERVAL)
                    : i == 5  ? Renditions.LABEL[g.tier()]
                              : "";
            int idx = i;
            row(x - 12, 475 + i * 68, W + 15, 61, rows[i], v, g.infoItem == i, true,
                    () -> g.useInfo(idx));
        }
        right("Back   ·   Return to the painting", 1843, 1041, 22, FONT, MID);
    }
    private void credits(Work w) {
        float x = 1110, W = 722;
        cap("About the image", x, 77, GOLD);
        float y = paragraph(w.title, x, 145, W, 40, 47, DISPLAY, ON, 3);
        y = paragraph(w.credit, x, y + 8, W, 26, 33, FONT, ON, 5);
        y = paragraph(w.provider + "   ·   " + w.licence, x, y + 7, W, 25, 31, STRONG, GOLD, 2);
        y = paragraph("Resized for display. Thumbnails use WebP. Menu covers can show a detail. Full "
                      + "view shows the whole painting.",
                x, y + 8, W, 24, 30, FONT, SOFT, 3);
        List<String> labels = g.sourceLabels();
        if (g.sourceItem < labels.size() - 1)
            paragraph(g.link(g.sourceItem), x, y + 15, W, 21, 25, FONT, SOFT, 5);
        for (int i = 0; i < labels.size(); i++) {
            int n = i;
            row(x - 10, 1005 - (labels.size() - i) * 72, W + 22, 64, labels.get(i),
                    i < labels.size() - 1 ? "Open link" : "", i == g.sourceItem, true,
                    () -> g.useSource(n));
        }
        text("External links require a browser.", x, 1040, 22, FONT, MID);
    }
    private void row(float x, float y, float w, float h, String label, String desc, boolean focus,
            boolean available, Runnable run) {
        if (focus) box(x, y, w, h, GOLD_LIGHT, 10);
        int fg = !available ? OFF : focus ? INK : ON;
        int secondary = !available ? OFF : focus ? INK : GOLD;
        float sz = h > 75 ? 30 : 27;
        fit(label, x + 21, y + h / 2 + sz * .34f, w - 90 - measure(desc, FONT, sz - 2), sz, STRONG, fg);
        if (!desc.isEmpty()) right(desc, x + w - 60, y + h / 2 + sz * .34f, sz - 2, FONT, secondary);
        if (available) {
            chevron(x + w - 28, y + h / 2, secondary);
            hit(x, y, w, h, run);
        }
    }
    private void settings() {
        float x = 84;
        cap("Gallery at Home", x, 102, GOLD);
        text("Settings", x - 3, 199, 76, DISPLAY, ON);
        String[] explanation = {"In order follows the gallery hanging. Reverse starts at the end. "
                                + "Random shows each painting once before shuffling again.",
                "Choose how long each painting stays on screen during autoplay.",
                "Standard requests a 1080p image even on a 720p screen. Choose Data saver for "
                + "slower connections or Maximum for the best available detail.",
                "Recently viewed images are kept on this TV. When the cache fills, the least recently "
                + "used files are removed first.",
                "Load paintings in advance for smoother transitions. Choose Off to limit extra data "
                + "use.",
                "Remove downloaded paintings from this device. The catalogue, thumbnails and "
                + "favourites will stay here.",
                "See how to move around the gallery, save favourites and explore a painting with the "
                + "remote."};
        image(g.pics.cover, x, 285, 670, 327, true, .45f);
        text(ENTRY[g.settingsItem], x, 704, 42, DISPLAY, GOLD);
        paragraph(explanation[g.settingsItem], x, 765, 678, 29, 40, FONT, SOFT, 5);
        for (int i = 0; i < ENTRY.length; i++) {
            int n = i;
            String v = i < CLEAR ? g.value(i)
                    : i == CLEAR ? String.format(Locale.UK, "%.1f MB", g.pics.disk.used() / 1048576.0)
                                 : "";
            row(838, 227 + 103 * i, 992, 85, ENTRY[i], v, g.settingsItem == i, true, () -> g.choose(n));
        }
        footer("Back to the gallery", "Settings are saved on this TV");
        hit(32, 970, 450, 100, g::back);
    }
    private void dialog() {
        box(0, 0, 1920, 1080, 0xb3000506, 0);
        hit(0, 0, 1920, 1080, g::back);
        int k = g.picker;
        if (k == HELP) {
            box(378, 104, 1164, 870, PANEL, 24);
            hit(378, 104, 1164, 870, () -> {});
            text("Remote guide", 448, 206, 54, DISPLAY, ON);
            String[][] tips = {{"Left and Right", "Move between paintings"},
                    {"OK", "Open the label and controls"},
                    {"Up", "Play or pause the current selection"},
                    {"Down", "Save or remove a favourite"}, {"Channel + / −", "Skip a page in a grid"},
                    {"Explore details", "Pan with arrows. Press OK to zoom."},
                    {"Back", "Return one step"}};
            for (int j = 0; j < tips.length; j++) {
                text(tips[j][0], 451, 300 + 76 * j, 30, STRONG, GOLD);
                text(tips[j][1], 782, 300 + 76 * j, 28, FONT, ON);
            }
            button(448, 833, 250, 72, "Done", true, false, g::back);
            return;
        }
        String[] choices = CHOICES[k];
        String note = k == QUALITY ? "This controls the source image. Larger files can improve fine "
                                     + "detail on smaller screens and use more data."
                : k == CLEAR       ? "Your thumbnails and favourites will be kept."
                : k == ORDER       ? "Random plays each painting once before starting a fresh shuffle."
                                   : "";
        float h = 202 + choices.length * 89 + (note.isEmpty() ? 0 : 106), y = (1080 - h) / 2;
        box(528, y, 864, h, PANEL, 20);
        hit(528, y, 864, h, () -> {});
        text(ENTRY[k], 589, y + 88, 48, DISPLAY, ON);
        for (int i = 0; i < choices.length; i++) {
            boolean chosen = i == g.settings[k];
            int idx = i;
            String v = chosen && k != CLEAR ? "Current" : "";
            row(583, y + 136 + 89 * i, 755, 76, choices[i], v, g.choice == i, true, () -> g.commit(idx));
        }
        if (!note.isEmpty())
            paragraph(note, 597, y + 169 + 89 * choices.length, 716, 24, 32, FONT, SOFT, 3);
    }
}
