package org.galleryathome.tv;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** A byte-limited LRU of completed, compressed files shared by display and look-ahead workers. */
final class ImageDisk {
    // A public contact for image providers, shared by all installations.
    static final String USER_AGENT = "GalleryAtHomeTV/1.2.1 "
            + "(https://github.com/niwaka-ame/gallery-at-home; Android TV; noncommercial art viewer)";

    interface Cancel {
        boolean cancelled();
    }
    interface Check {
        boolean image(File file);
    }
    private final File root;
    private final Object[] stripes = new Object[37];
    private final Map<String, Long> backoff = new ConcurrentHashMap<>();
    private volatile long limit;
    private volatile int generation;
    private volatile long bytes;
    private static final long MiB = 1024L * 1024L;
    ImageDisk(File dir, int mb) {
        root = dir;
        root.mkdirs();
        limit = mb * MiB;
        for (int i = 0; i < stripes.length; i++) stripes[i] = new Object();
        File[] files = root.listFiles();
        if (files != null)
            for (File f : files)
                if (f.getName().endsWith(".part")) f.delete();
        trim();
    }
    long used() { return bytes; }
    synchronized void budget(int mb) {
        limit = mb * MiB;
        trim();
    }
    synchronized void discard(File bad) {
        long n = bad.length();
        if (bad.delete()) bytes = Math.max(0, bytes - n);
    }
    synchronized void clear() {
        generation++;
        File[] list = root.listFiles();
        if (list != null)
            for (File f : list)
                if (f.getName().endsWith(".img")) f.delete();
        trim();
    }
    private synchronized void trim() {
        File[] files = root.listFiles();
        if (files == null) {
            bytes = 0;
            return;
        }
        long n = 0;
        for (File f : files)
            if (f.getName().endsWith(".img")) n += f.length();
        if (n > limit) {
            Map<File, Long> age = new HashMap<>();
            for (File f : files) age.put(f, f.lastModified());
            Arrays.sort(files, (a, b) -> Long.compare(age.get(a), age.get(b)));
            for (File f : files)
                if (n > limit && f.getName().endsWith(".img")) {
                    long size = f.length();
                    if (f.delete()) n -= size;
                }
        }
        bytes = n;
    }
    private File path(String url) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(url.getBytes("UTF-8"));
            StringBuilder s = new StringBuilder();
            for (byte b : hash) s.append(Integer.toHexString(256 + (b & 255)).substring(1));
            return new File(root, s + ".img");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
    File cached(String url) {
        File dst = path(url);
        if (!dst.isFile()) return null;
        dst.setLastModified(System.currentTimeMillis());
        return dst;
    }
    static boolean trusted(URL url) {
        if (!"https".equals(url.getProtocol()) || url.getUserInfo() != null) return false;
        String h = url.getHost().toLowerCase(Locale.US);
        for (String suffix : new String[] {"metmuseum.org", "clevelandart.org", "micr.io",
                     "rijksmuseum.nl", "staedelmuseum.de", "nasjonalmuseet.no", "wikimedia.org"})
            if (h.equals(suffix) || h.endsWith("." + suffix)) return true;
        return false;
    }
    private HttpURLConnection request(String uri, Cancel cancel) throws IOException {
        URL url = new URL(uri);
        for (int n = 0; n < 5; n++) {
            if (!trusted(url) || cancel.cancelled()) throw new IOException("Unavailable");
            Long until = backoff.get(url.getHost());
            if (until != null && until > System.currentTimeMillis())
                throw new IOException("Retry later");
            HttpURLConnection c = (HttpURLConnection) url.openConnection();
            boolean success = false;
            try {
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(7500);
                c.setReadTimeout(14000);
                c.setRequestProperty("User-Agent", USER_AGENT);
                c.setRequestProperty(
                        "Accept", "image/jpeg,image/webp,image/png,image/*;q=0.9,*/*;q=0.5");
                int status = c.getResponseCode();
                if (status == 200) {
                    success = true;
                    return c;
                }
                if (status == 429 || status == 503) {
                    long secs = Math.max(60, Math.min(86400, c.getHeaderFieldInt("Retry-After", 60)));
                    backoff.put(url.getHost(), System.currentTimeMillis() + secs * 1000L);
                }
                String to = c.getHeaderField("Location");
                if (to == null || status < 300 || status >= 400)
                    throw new IOException("HTTP " + status);
                url = new URL(url, to);
            } finally {
                if (!success) c.disconnect();
            }
        }
        throw new IOException("Too many redirects");
    }
    File obtain(String uri, Cancel task, Check check) throws IOException {
        int gen = generation;
        File dest = path(uri);
        synchronized (stripes[(uri.hashCode() & 0x7fffffff) % stripes.length]) {
            if (gen != generation || task.cancelled()) return null;
            File hit = cached(uri);
            if (hit != null) return hit;
            HttpURLConnection con = request(uri, task);
            File tmp = null;
            try {
                long max = uri.contains("staedelmuseum.de/") ? 88 * MiB : 42 * MiB;
                long expected = con.getContentLength();
                if (expected > max
                        || con.getContentType() != null && con.getContentType().startsWith("text/"))
                    throw new IOException("Unsupported response");
                root.mkdirs();
                tmp = File.createTempFile("incoming", ".part", root);
                long total = 0;
                try (InputStream in = new BufferedInputStream(con.getInputStream(), 32768);
                        OutputStream out = new BufferedOutputStream(new FileOutputStream(tmp))) {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        if (task.cancelled() || generation != gen) return null;
                        if ((total += n) > max) throw new IOException("Oversized file");
                        out.write(buf, 0, n);
                    }
                }
                if ((expected > 0 && expected != total) || !check.image(tmp))
                    throw new IOException("Incomplete or invalid image");
                synchronized (this) {
                    if (task.cancelled() || generation != gen) return null;
                    if (!tmp.renameTo(dest)) throw new IOException("Cannot store image");
                    tmp = null;
                    bytes += total;
                    if (bytes > limit) trim();
                }
                return dest;
            } finally {
                if (tmp != null) tmp.delete();
                con.disconnect();
            }
        }
    }
}
