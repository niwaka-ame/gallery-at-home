package org.galleryathome.tv;

import java.util.*;

/**
 * Quality describes the requested source. It never limits what can be selected on a display.
 * Dimensions describe the web image except for Commons, where they describe the original.
 */
final class Renditions {
    static final int SAVER = 0, STANDARD = 1, MAXIMUM = 4;
    static final int[] WIDTH = {1280, 1920, 2560, 3840, 6144};
    static final int[] HEIGHT = {720, 1080, 1440, 2160, 6144};
    static final String[] LABEL = {"720p", "1080p", "1440p", "4K", "Maximum"};
    private static final int[] COMMONS = {330, 500, 960, 1280, 1920, 3840};

    static int fittedWidth(int w, int h, int level) {
        return (int) Math.min(WIDTH[level], ((long) HEIGHT[level] * w + h - 1) / h);
    }

    // Round UP to the nearest sufficient preset without requesting a blown-up original.
    private static void commons(Set<String> out, String small, String full, int w, int h,
            long length, int level) {
        int target = level == MAXIMUM ? w : Math.min(w, fittedWidth(w, h, level));
        String lower = full.toLowerCase(Locale.ROOT);
        boolean nativeImage = lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".png") || lower.endsWith(".webp");
        boolean safe = nativeImage && length > 0 && length < 22_000_000L
                && (long) w * h < 48_000_000L;
        if (!small.contains("960px-")) {
            // A handful of modest JPEGs have no separate web rendition.
            if (safe) out.add(full);
            return;
        }
        int at = 0;
        while (at + 1 < COMMONS.length && COMMONS[at] < target && COMMONS[at + 1] <= w) at++;
        if (safe && (target == w || COMMONS[at] < target)) out.add(full);
        out.add(small.replace("960px-", COMMONS[at] + "px-"));
        if (at > 0 && COMMONS[at] > 960)
            out.add(small.replace("960px-", COMMONS[at - 1] + "px-"));
    }

    static List<String> select(
            String provider, String small, String full, int w, int h, long length, int level) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (provider.equals("RMA")) {
            out.add(full.replace("/max/", "/!" + WIDTH[level] + "," + HEIGHT[level] + "/"));
            if (level == MAXIMUM) out.add(full.replace("/max/", "/!3840,2160/"));
        } else if (small.contains(".wikimedia.org/")) {
            commons(out, small, full, w, h, length, level);
        } else if (level != SAVER && (level == MAXIMUM || w < fittedWidth(w, h, level))) {
            // A museum's fixed web preview can be far smaller than its name suggests.
            out.add(full);
        }
        out.add(small);
        return new ArrayList<>(out);
    }

    // Always try the highest cached source first, even if a cheaper variant is cached too.
    static Set<String> cachedCandidates(String provider, String small, String full, int w, int h,
            long length, int level) {
        Set<String> result = new LinkedHashSet<>();
        for (int n = MAXIMUM; n >= level; n--)
            result.add(select(provider, small, full, w, h, length, n).get(0));
        return result;
    }
}
