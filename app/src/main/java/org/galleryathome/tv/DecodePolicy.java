package org.galleryathome.tv;

/**
 * The downloaded file controls quality. Select the smallest decoder sample
 * needed to stay within the bitmap budget, independently of viewport or zoom.
 */
final class DecodePolicy {
    static final int MAX_EDGE = 4096;
    private static final long MAX_BYTES = 64L * 1024 * 1024;

    private DecodePolicy() {}

    static int sample(int width, int height, long heap) {
        if (width <= 0 || height <= 0 || width >= 65536 || height >= 65536 || heap < 20)
            throw new IllegalArgumentException("Invalid bitmap bounds or memory budget");
        long budget = Math.min(MAX_BYTES, heap / 5);
        int sample = 1;
        while (true) {
            int w = (width + sample - 1) / sample;
            int h = (height + sample - 1) / sample;
            if (w <= MAX_EDGE && h <= MAX_EDGE && 4L * w * h <= budget) return sample;
            sample *= 2;
        }
    }
}
