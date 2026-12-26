package org.galleryathome.tv;

import static android.view.KeyEvent.*;
import static org.galleryathome.tv.GalleryView.*;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import java.io.*;

/** Optional Android TV regression check. No code from this file is shipped in the app. */
public final class RenderCheck extends Instrumentation {
    private final Bundle result = new Bundle();
    private Activity activity;
    private GalleryView view;
    private boolean busy;
    private Shot last;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        start();
    }

    // Optional offline copies of the three catalogue images, in a disposable emulator.
    private void seedCache() throws IOException {
        AssetManager assets = getContext().getAssets();
        File dir = new File(getTargetContext().getCacheDir(), "paintings");
        dir.mkdirs();
        for (String file : assets.list("seed")) {
            File dst = new File(dir, file);
            if (dst.exists()) continue;
            try (InputStream in = assets.open("seed/" + file);
                    OutputStream out = new FileOutputStream(dst)) {
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
        }
    }

    private void startGallery() {
        Intent i = new Intent(getTargetContext(), MainActivity.class);
        activity = startActivitySync(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        long until = SystemClock.uptimeMillis() + 45000;
        while (view == null && SystemClock.uptimeMillis() < until) {
            runOnMainSync(() -> {
                ViewGroup root = activity.findViewById(android.R.id.content);
                View child = root.getChildAt(0);
                if (child instanceof GalleryView && child.getWidth() > 0) view = (GalleryView) child;
            });
            if (view == null) SystemClock.sleep(100);
        }
        if (view == null) throw new AssertionError("Could not start gallery");
        result.putString("screen", view.getWidth() + "x" + view.getHeight());
        runOnMainSync(() -> {
            // Change the test session only. Do not write settings or favourites.
            view.settings[LOOKAHEAD] = 0;
            view.settings[INTERVAL] = 5;
            view.settings[QUALITY] = Renditions.MAXIMUM;
        });
    }

    private void press(int key) {
        activity.dispatchKeyEvent(new KeyEvent(ACTION_DOWN, key));
        activity.dispatchKeyEvent(new KeyEvent(ACTION_UP, key));
    }

    private void waitLoaded() {
        long until = SystemClock.uptimeMillis() + 60000;
        do {
            runOnMainSync(() -> busy = view.wait);
            if (!busy) return;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < until);
        throw new AssertionError("Image timed out");
    }

    // Capture the centre of the rendered view, away from captions and controls.
    private static final class Shot {
        final Bitmap src;
        final int screen, zoom;
        final boolean playing, pending;
        final int[] pixels = new int[400 * 400];
        Shot(GalleryView v) {
            src = v.photo;
            screen = v.screen;
            zoom = v.zoomIndex;
            playing = v.play;
            pending = v.wait;
            Bitmap b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.translate(200 - v.getWidth() / 2, 200 - v.getHeight() / 2);
            v.draw(c);
            b.getPixels(pixels, 0, 400, 0, 0, 400, 400);
            b.recycle();
        }
        int changes(Shot other) {
            int n = 0;
            for (int i = 0; i < pixels.length; i++)
                if (pixels[i] != other.pixels[i]) n++;
            return n;
        }
    }

    private Shot capture() {
        runOnMainSync(() -> last = new Shot(view));
        return last;
    }

    private void check(String id) {
        runOnMainSync(() -> view.open(view.all(), id, true));
        waitLoaded();
        Shot autoplay = capture();
        if (autoplay.src == null || !autoplay.playing || autoplay.screen != VIEW
                || Math.max(autoplay.src.getWidth(), autoplay.src.getHeight()) <= 1280)
            throw new AssertionError("Need a full-size painting in autoplay for " + id);
        runOnMainSync(() -> {
            press(KEYCODE_DPAD_CENTER);
            press(KEYCODE_DPAD_DOWN);
            press(KEYCODE_DPAD_DOWN);
            press(KEYCODE_DPAD_CENTER);
        });
        waitLoaded();
        Shot detail = capture();
        if (detail.screen != DETAIL || detail.zoom != 1) throw new AssertionError("Explore did not open");
        runOnMainSync(() -> {
            press(KEYCODE_DPAD_RIGHT);
            // Capture on the same frame as 4x -> 1x, before any asynchronous replacement.
            for (int j = 0; j < 4; j++) press(KEYCODE_DPAD_CENTER);
            last = new Shot(view);
        });
        Shot instant = last;
        waitLoaded();
        SystemClock.sleep(2600);
        Shot stable = capture();
        runOnMainSync(() -> press(KEYCODE_BACK));
        waitLoaded();
        Shot back = capture();
        int a = autoplay.changes(instant), b = instant.changes(stable), c = instant.changes(back);
        boolean same = autoplay.src == detail.src && detail.src == instant.src
                && instant.src == stable.src && stable.src == back.src;
        result.putString(id, autoplay.src.getWidth() + "x" + autoplay.src.getHeight()
                + " changed pixels " + a + "/" + b + "/" + c + ", same bitmap " + same);
        if (instant.screen != DETAIL || instant.zoom != 0 || instant.pending || back.screen != VIEW
                || back.playing || !same || a + b + c != 0)
            throw new AssertionError("Zoom or rendering changed for " + id);
        runOnMainSync(() -> view.leavePainting());
    }

    @Override public void onStart() {
        try {
            seedCache();
            startGallery();
            check("AIC-1933.433");
            check("AIC-1954.326");
            check("MET-436535");
            runOnMainSync(() -> activity.finish());
            finish(Activity.RESULT_OK, result);
        } catch (Throwable e) {
            result.putString("error", android.util.Log.getStackTraceString(e));
            finish(Activity.RESULT_CANCELED, result);
        }
    }
}
