package org.galleryathome.tv;

import java.util.*;
import java.net.URI;
import java.nio.file.*;

/** Runs production source selection and bitmap budget checks on a host JDK. */
public final class QualityTest {
    static void check(boolean pass, String what) {
        if (!pass) throw new AssertionError(what);
    }

    static void decodePolicy() {
        long heap = 192L * 1024 * 1024;
        check(DecodePolicy.sample(2834, 2250, heap) == 1, "The Poet's Garden preserves brushwork");
        check(DecodePolicy.sample(3811, 2809, heap) == 2, "safe sample for The Harvesters");
        check(DecodePolicy.sample(3811, 2809, 256L * 1024 * 1024) == 1, "ample memory");
        check(DecodePolicy.sample(1774, 2250, heap) == 1, "Van Gogh portrait");
        check(DecodePolicy.sample(600, 442, heap) == 1, "small web image");
        check(DecodePolicy.sample(4096, 4096, 512L * 1024 * 1024) == 1, "texture bound");
        check(DecodePolicy.sample(4097, 800, 512L * 1024 * 1024) == 2, "wide image");
        int[] sizes = {1, 30, 720, 1080, 1280, 1919, 2250, 2834, 3840, 4096, 4097, 9001, 65535};
        for (int mib : new int[]{32, 64, 96, 128, 192, 256, 512}) {
            long bytes = mib * 1024L * 1024L;
            for (int w : sizes) for (int h : sizes) {
                int n = DecodePolicy.sample(w, h, bytes);
                check(n > 0 && (n & (n - 1)) == 0, "native power-of-two sampling");
                check(fits(w, h, n, bytes), "safe decoded bitmap");
                if (n > 1) check(!fits(w, h, n / 2, bytes), "avoid unnecessary sampling");
            }
        }
    }

    static boolean fits(int w, int h, int sample, long heap) {
        int dw = (int) Math.ceil(w / (double) sample);
        int dh = (int) Math.ceil(h / (double) sample);
        return Math.max(dw, dh) <= 4096 && 4L * dw * dh <= Math.min(64L << 20, heap / 5);
    }

    public static void main(String[] args) throws Exception {
        decodePolicy();
        int count = 0, met = 0, matches = 0;
        for (String row : Files.readAllLines(Paths.get(args[0]))) {
            String[] v = row.split("\t");
            String id=v[0], provider=v[1], web=v[2], full=v[3];
            int w = Integer.parseInt(v[4]), h = Integer.parseInt(v[5]);
            long bytes = Long.parseLong(v[6]);
            String[] preferred = new String[5];
            for (int q = 0; q < 5; q++) {
                List<String> urls = Renditions.select(provider, web, full, w, h, bytes, q);
                preferred[q] = urls.get(0);
                for (String u : urls) {
                    check(ImageDisk.trusted(URI.create(u).toURL()), id + " host");
                    check(!u.toLowerCase(Locale.ROOT).matches(".*\\.tiff?$"), id + " raw TIFF");
                }
                check(urls.contains(web), id + " fallback");
            }
            if (provider.equals("MET")) {
                met++;
                check(preferred[0].equals(web) && preferred[1].equals(full), id + " Met web sizing");
            }
            if (web.contains("960px-") && !preferred[1].equals(full)) {
                int target = Math.min(w, Renditions.fittedWidth(w,h,1));
                int at = preferred[1].indexOf("px-");
                int left = at;
                while (left > 0 && Character.isDigit(preferred[1].charAt(left-1))) left--;
                int actual = Integer.parseInt(preferred[1].substring(left, at));
                check(actual >= target && actual <= w, id + " undersized Commons request");
            }
            if (preferred[1].equals(preferred[4])) matches++;
            List<String> cache = new ArrayList<>(Renditions.cachedCandidates(
                    provider, web, full, w, h, bytes, Renditions.SAVER));
            check(cache.get(0).equals(preferred[4]), id + " best cached image first");
            check(cache.containsAll(Arrays.asList(preferred)), id + " reuse higher cached quality");
            count++;
        }
        check(count == 1450 && met == 362, "collection coverage");
        System.out.println("Bitmap budget and all " + (5*count) + " quality requests passed. Standard and "
                + "Maximum start with the same source for " + matches + " paintings.");
    }
}
