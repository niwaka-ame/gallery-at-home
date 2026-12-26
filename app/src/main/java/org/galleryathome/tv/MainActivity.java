package org.galleryathome.tv;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.widget.TextView;

public class MainActivity extends Activity {
    private GalleryView gallery;
    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        immersive();
        TextView loading = new TextView(this);
        loading.setText("Gallery at Home");
        loading.setTextSize(34);
        loading.setBackgroundColor(0xff101818);
        loading.setTextColor(0xfff0ce99);
        loading.setGravity(Gravity.CENTER);
        setContentView(loading);
        new Thread(() -> {
            try {
                Catalogue data = new Catalogue(getAssets());
                SharedPreferences preferences = getSharedPreferences("gallery", MODE_PRIVATE);
                Pictures photos = new Pictures(this, preferences.getInt("budget", 250), () -> {
                    if (gallery != null) gallery.postInvalidateOnAnimation();
                });
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        photos.close();
                        return;
                    }
                    gallery = new GalleryView(this, data, photos, preferences);
                    setContentView(gallery);
                    gallery.requestFocus();
                });
            } catch (Exception e) {
                Log.e("Gallery", "Could not open collection", e);
                runOnUiThread(()
                                      -> loading.setText("The catalogue could not be opened. Please "
                                                         + "reinstall the app."));
            }
        }, "catalogue").start();
        if (Build.VERSION.SDK_INT >= 33)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::back);
    }
    void back() {
        if (gallery == null || !gallery.back()) finish();
    }
    @Override
    public void onBackPressed() {
        back();
    }
    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }
    @Override
    public void onWindowFocusChanged(boolean yes) {
        super.onWindowFocusChanged(yes);
        if (yes) immersive();
    }
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE
                || k == KeyEvent.KEYCODE_BUTTON_B) {
            if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) back();
            return true;
        }
        if (gallery != null && gallery.key(e)) return true;
        return super.dispatchKeyEvent(e);
    }
    @Override
    public void onPause() {
        if (gallery != null) gallery.suspend();
        super.onPause();
    }
    @Override
    public void onResume() {
        super.onResume();
        immersive();
        if (gallery != null) gallery.resumeGallery();
    }
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (gallery != null && level >= TRIM_MEMORY_RUNNING_LOW) gallery.pics.releaseTiles();
    }
    @Override
    public void onDestroy() {
        if (gallery != null) gallery.close();
        super.onDestroy();
    }
    boolean open(String link) {
        if (!link.startsWith("https://")) return false;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link))
                            .addCategory(Intent.CATEGORY_BROWSABLE));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
