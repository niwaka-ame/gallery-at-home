package org.galleryathome.tv;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Decoding and disk IO run on workers. A superseded request cannot change the view. */
final class Pictures {
    static final class Frame {
        final Bitmap bitmap;
        final String source;
        final boolean fallback;

        Frame(Bitmap bitmap, String source, boolean fallback) {
            this.bitmap = bitmap;
            this.source = source;
            this.fallback = fallback;
        }
    }
    interface Result {
        void display(Frame frame);
    }
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor front = pool(2), ahead = pool(1), small = pool(2);
    private final ExecutorService maintenance = Executors.newSingleThreadExecutor();
    final ImageDisk disk;
    private final AssetManager assets;
    private final Runnable repaint;
    private final LruCache<String, Bitmap> tiles;
    private final HashSet<String> pending = new HashSet<>();
    private volatile boolean ended;
    private volatile int token, previewToken;
    private final long heap = Runtime.getRuntime().maxMemory();
    final Bitmap cover;
    private static ThreadPoolExecutor pool(int n) {
        return new ThreadPoolExecutor(n, n, 15, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
    }
    Pictures(Context context, int budget, Runnable refresh) {
        assets = context.getAssets();
        repaint = refresh;
        disk = new ImageDisk(new File(context.getCacheDir(), "paintings"), budget);
        tiles = new LruCache<String, Bitmap>(
                (int) Math.min(23L * 1024 * 1024, Math.max(8L * 1024 * 1024, heap / 8))) {
            @Override
            protected int sizeOf(String k, Bitmap b) {
                return b.getAllocationByteCount();
            }
        };
        cover = asset("cover.jpg");
    }
    private Bitmap asset(String name) {
        try (InputStream s = assets.open(name)) {
            return BitmapFactory.decodeStream(s);
        } catch (IOException | OutOfMemoryError e) {
            return null;
        }
    }
    Bitmap tile(String id) {
        if (id == null) return null;
        Bitmap b = tiles.get(id);
        if (b == null && !ended && pending.add(id)) {
            small.execute(() -> {
                Bitmap loaded = asset("thumbs/" + id + ".webp");
                main.post(() -> {
                    pending.remove(id);
                    if (!ended && loaded != null) {
                        tiles.put(id, loaded);
                        repaint.run();
                    }
                });
            });
        }
        return b;
    }
    void releaseTiles() { tiles.evictAll(); }
    private static BitmapFactory.Options dimensions(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        return o;
    }
    private static boolean valid(File f) {
        BitmapFactory.Options o = dimensions(f);
        return o.outWidth >= 32 && o.outHeight >= 32 && o.outWidth < 65536 && o.outHeight < 65536;
    }
    /** One native decode for browsing, autoplay and zoom. Canvas performs the fit. */
    private Bitmap decode(File file, ImageDisk.Cancel stale) {
        BitmapFactory.Options o = dimensions(file);
        if (o.outWidth < 1 || o.outHeight < 1 || o.outWidth >= 65536 || o.outHeight >= 65536
                || stale.cancelled()) return null;
        o.inJustDecodeBounds = false;
        o.inSampleSize = DecodePolicy.sample(o.outWidth, o.outHeight, heap);
        o.inScaled = false;
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        for (int attempt = 0; attempt < 2 && !stale.cancelled(); attempt++) {
            try {
                Bitmap raw = BitmapFactory.decodeFile(file.getPath(), o);
                if (raw == null) return null;
                if (stale.cancelled()) {
                    raw.recycle();
                    return null;
                }
                return raw;
            } catch (OutOfMemoryError lowMemory) {
                o.inSampleSize *= 2;
            } catch (RuntimeException invalid) {
                return null;
            }
        }
        return null;
    }
    static List<String> options(Catalogue.Work w, int q) {
        return Renditions.select(w.museum, w.web, w.large, w.w, w.h, w.bytes, q);
    }
    private static Set<String> usable(Catalogue.Work w, int q) {
        return Renditions.cachedCandidates(w.museum, w.web, w.large, w.w, w.h, w.bytes, q);
    }
    static boolean satisfies(Catalogue.Work w, int q, String source) {
        return source != null && usable(w, q).contains(source);
    }
    private Frame load(Catalogue.Work w, int q, int ticket) {
        ImageDisk.Cancel stale = () -> ended || ticket != token;
        List<String> plan = options(w, q);
        for (String url : usable(w, q)) {
            if (stale.cancelled()) return null;
            File saved = disk.cached(url);
            if (saved != null) {
                Bitmap b = decode(saved, stale);
                if (b != null) return new Frame(b, url, false);
                if (!valid(saved)) disk.discard(saved);
            }
        }
        for (String url : plan) {
            if (stale.cancelled()) return null;
            try {
                File f = disk.obtain(url, stale, Pictures::valid);
                if (f != null && !stale.cancelled()) {
                    Bitmap b = decode(f, stale);
                    if (b != null) return new Frame(b, url, !url.equals(plan.get(0)));
                }
            } catch (IOException | RuntimeException ignored) {
            }
        }
        // An offline TV can still use a smaller copy.
        Set<String> smaller = new LinkedHashSet<>();
        for (int n = q - 1; n >= 0; n--) smaller.addAll(options(w, n));
        for (String url : smaller) {
            if (stale.cancelled()) return null;
            File f = disk.cached(url);
            if (f != null) {
                Bitmap b = decode(f, stale);
                if (b != null) return new Frame(b, url, true);
            }
        }
        return null;
    }
    void show(Catalogue.Work w, int q, Result cb) {
        int t = ++token;
        front.getQueue().clear();
        front.execute(() -> {
            Frame result = load(w, q, t);
            main.post(() -> {
                if (!ended && token == t) cb.display(result);
                else if (result != null) result.bitmap.recycle();
            });
        });
    }
    void prefetch(List<Catalogue.Work> list, int q) {
        int t = ++previewToken;
        ahead.getQueue().clear();
        ahead.execute(() -> {
            ImageDisk.Cancel cancelled = () -> ended || t != previewToken;
            for (Catalogue.Work w : list) {
                if (cancelled.cancelled()) break;
                boolean cached = false;
                for (String url : usable(w, q))
                    if (disk.cached(url) != null) {
                        cached = true;
                        break;
                    }
                if (!cached) try {
                        disk.obtain(options(w, q).get(0), cancelled, Pictures::valid);
                    } catch (IOException | RuntimeException ignored) {
                    }
            }
        });
    }
    void pausePrefetch() {
        previewToken++;
        ahead.getQueue().clear();
    }
    void stop() {
        token++;
        pausePrefetch();
        front.getQueue().clear();
    }
    void resize(int mb) {
        maintenance.execute(() -> {
            disk.budget(mb);
            main.post(repaint);
        });
    }
    void clear() {
        stop();
        maintenance.execute(() -> {
            disk.clear();
            main.post(repaint);
        });
    }
    void close() {
        ended = true;
        stop();
        releaseTiles();
        for (ExecutorService e : new ExecutorService[] {small, front, ahead, maintenance})
            e.shutdownNow();
    }
}
