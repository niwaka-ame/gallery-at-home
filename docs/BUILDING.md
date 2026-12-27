# Building Gallery at Home

[Back to the gallery](../README.md)

The app is written in Java and uses the Android SDK directly. The build runs offline once you have the SDK and a JDK. The repository includes the catalogue, launcher graphics, cover and all 1,450 WebP thumbnails.

## Build and install

Tested on Linux with Bash, JDK 21, Android SDK Platform 36 and Build Tools 36.0.0. The tests use Python 3. Set `JAVA_HOME` if your JDK is outside your usual path.

```sh
git clone https://github.com/niwaka-ame/gallery-at-home.git
cd gallery-at-home
export ANDROID_HOME="$HOME/Android/Sdk"
# Skip this command if the SDK packages are already installed.
sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools"
bash build.sh
bash tests/run.sh
```

The output is `build/Gallery-at-Home.apk`. Open it from the TV's file manager or install it on a connected development device.

```sh
export PATH="$ANDROID_HOME/platform-tools:$PATH"
adb install -r build/Gallery-at-Home.apk
adb shell am start -n org.galleryathome.tv/.MainActivity
```

The default build creates a development key at `~/.android/gallery-at-home-debug.p12` on its first run. Keep that key for future updates to your own build. Development and official release signatures are different. Use a separate device or emulator to avoid losing favourites on a TV that already has an official installation.

The test suite checks the catalogue, credit records, thumbnail contents, playback order, favourites, cache eviction, memory limits and the five quality choices for every work. When the APK exists it also compares its assets with the source files.

## How images reach the screen

The thumbnail archives in [artwork/thumbnails](../artwork/thumbnails) group the original WebP files by museum. The JDK extracts them into a temporary directory at build time. The APK contains the individual images under `assets/thumbs/`. The device can show the grids immediately, even offline.

Full views use the provider URLs in [collection.json](../app/src/main/assets/collection.json). The viewer looks in its local cache first. Larger cached sources can satisfy requests for smaller images. A lower quality setting can reduce bandwidth when the provider offers multiple sizes.

Since 1.2, autoplay, full view and Explore use the same decoded bitmap whenever the source is the same. Android Canvas fits it to the display. Returning from 4× to 1× recentres the view without starting a second decode. The decoder limits the longest edge to 4,096 pixels and its target allocation to one fifth of the process heap, capped at 64 MiB. On allocation failure it retries once at a smaller size.

## Testing the return to 1× on Android TV

Use a separate 1280 × 720 Android TV emulator with a development build installed and the default development keystore. The optional test uses normal app downloads or cached files. To test offline, pass an absolute directory path to `tests/android/build.sh` containing the three original JPEGs from the catalogue's `large` URLs named `AIC-1933.433.jpg`, `AIC-1954.326.jpg` and `MET-436535.jpg`. The test APK stays separate from the app.

```sh
bash tests/android/build.sh
"$ANDROID_HOME/build-tools/36.0.0/apksigner" sign \
  --ks "$HOME/.android/gallery-at-home-debug.p12" --ks-pass pass:android \
  --out build/render-test.apk build/render-test-unsigned.apk
adb install -r build/render-test.apk
adb shell am instrument -w org.galleryathome.test/org.galleryathome.tv.RenderCheck
```

The test opens three Van Gogh paintings at Maximum. It pans in Explore, cycles from 1.5× through 4× back to 1×, then compares a central 400 × 400 patch drawn by the Android view. The three counts compare autoplay with the immediate 1× frame, that frame with the settled view after at least 2.6 seconds, and that frame with paused full view after Back. Each work should report `0/0/0` and `same bitmap true`, with a final instrumentation code of `-1`. This checks the app's drawing code. Display processing on a particular TV or projector needs a separate visual check.

## Project guide

The package is `org.galleryathome.tv`. The Java sources live under `app/src/main/java/org/galleryathome/tv/`.

| File | Purpose |
| --- | --- |
| MainActivity.java | TV activity, display mode and lifecycle |
| GalleryView.java | Focus, remote commands, playback timing, favourite IDs and preferences |
| PaintingUI.java | Gallery, cards, captions, label, zoom map and dialogs |
| Catalogue.java | Artwork records and ordered routes |
| Walk.java | Playback order, shuffle history and look-ahead |
| Renditions.java | Image service and resolution choices |
| DecodePolicy.java | Select the largest native decode within memory and texture limits |
| Pictures.java | Background decoding, thumbnails, prefetch and stale request cancellation |
| ImageDisk.java | HTTPS requests, redirects, throttling and cache eviction |

## Editing the collection

For a label or route correction, edit [collection.json](../app/src/main/assets/collection.json) directly. The five arrays in `groups` contain rooms, artists, genres, museums and tours. Keep artwork IDs stable so existing favourites still resolve. Run `python3 tools/credits.py` if you change metadata that appears in the credit list. Run the build and tests again to check the result.

To change an individual preview, extract the current files into the ignored build directory, edit the relevant WebP and repack. The packer sorts entries and uses fixed timestamps so unrelated archives stay unchanged.

```sh
mkdir -p build
for archive in "$PWD"/artwork/thumbnails/*.zip; do
  (cd build && jar xf "$archive")
done
# Make the change in build/thumbs/ before repacking.
python3 tools/pack_thumbnails.py
```

For a full reimport, the optional curator tools take a separate directory with `catalogue.json` and `previews/`. This overwrites the compiled catalogue and artwork. It requires Node.js with `sharp` installed. The normal app build skips this step.

```sh
node tools/catalogue.cjs /path/to/extracted/catalogue
python3 tools/pack_thumbnails.py
node tools/identity.cjs
python3 tools/credits.py
```

## Signing an update

A fork can supply its own `GALLERY_KEYSTORE`, `GALLERY_ALIAS` and `GALLERY_PASSWORD` to the default build. Keep private credentials outside the repository.

For an official release, increment the version code, update the version name in the manifest and set the same version in `ImageDisk.USER_AGENT`. Keep the application ID unchanged. The release command checks the certificate against the public fingerprint below. The signing material stays with the maintainer.

```sh
bash build.sh --release /private/path/keystore.p12 /private/path/password.txt
bash tests/run.sh
```

The release certificate’s SHA-256 fingerprint is `53501c3fa7511bf59b6ed5f196b77842c1bd66a5df7f89f2a5b314c9a481df37`.
