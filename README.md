# Gallery at Home

Explore **1,450 paintings from 12 museums** on Android TV. Pick a room with your remote, settle in for a slideshow, or pause to follow a brushstroke up close.

**[Download the Android TV APK](https://github.com/niwaka-ame/gallery-at-home/releases/download/v1.2.1/Gallery-at-Home-1.2.1.apk)** · [v1.2.1 pre-release notes](https://github.com/niwaka-ame/gallery-at-home/releases/tag/v1.2.1) · [SHA-256 checksum](https://github.com/niwaka-ame/gallery-at-home/releases/download/v1.2.1/Gallery-at-Home-1.2.1.apk.sha256)

![Gallery at Home on Android TV, with Monet’s The Cliff Walk at Pourville above the first five rooms](docs/home.png)

[Get started](#get-started) · [Remote controls](#remote-controls) · [Picture quality](#picture-quality) · [Build and test](docs/BUILDING.md) · [Artwork credits](CREDITS.csv)

## Where to begin

**For a first visit**, press **OK** on **Play highlights**. You’ll see one painting from each of the 50 rooms. At the default 30 seconds per painting, the tour lasts about 25 minutes.

**For a slower evening**, open **Tours → A Day in Paint**. Follow the light through 48 paintings, from the mist on the Oise at dawn to fireflies over the Uji River by moonlight.

**For a closer look**, open **Artists → Vincent van Gogh** and find *Wheat Field with Cypresses*. Look at the way the wheat bends, then follow the clouds back across the sky. Press **OK → Explore details** to move around the painting.

![Duccio’s Madonna and Child in full view. The painting keeps its proportions, with the title and artist in the left margin.](docs/view.png)

Each painting comes with a short note on what to look for, a link to the museum record and image credits. Browse by room, featured artist, genre or museum. Save the ones you keep coming back to and play **Favourites** as a tour of your own.

## Get started

Gallery at Home 1.2.1 runs on Android TV and Google TV devices with Android 6.0 or later. A directional pad, OK and Back are enough to explore the whole gallery.

- **First visit** — Download the APK above and open it with a file manager on the TV, or use ADB from a connected computer. The app appears in the TV launcher.
- **Updating from a signed 1.1 or 1.2 installation?** Install the APK over the existing app to keep your favourites and settings.
- **Building from this repository?** Follow the [build guide](docs/BUILDING.md). The catalogue and all 1,450 thumbnails are included. No museum API keys are needed.

The app stays awake during autoplay. Leaving it pauses playback. It runs as a regular TV app and leaves your system screensaver settings alone.

## Remote controls

| While viewing a painting | Action |
| --- | --- |
| Left / Right | Previous or next painting |
| Up or Play/Pause | Start or pause autoplay |
| Down | Add to or remove from Favourites |
| OK | Pause and open the label, looking note and controls |
| OK → Explore details | Use the arrows to pan and OK to cycle through 1.5×, 2×, 3×, 4× and 1× |
| Back | Leave Explore or return one step |

In a grid, use **Channel + / −** or the page buttons to skip a page. Open the settings cog to choose **In order**, **Reverse** or **Random**, and set the interval from 10 seconds to 5 minutes. Random shows each work once before reshuffling.

## Picture quality

**Standard** requests a 1080p image, even on a 720p screen. Choose **Data saver** on a slow connection or **Maximum** for the finest available detail. High and Ultra target 1440p and 4K. These settings control the source image. The TV keeps its usual display mode and the whole painting stays in proportion.

<details>
<summary>Image settings, offline browsing and data use</summary>

![The five picture quality options on a 720p display](docs/quality.png)

- The catalogue and previews work offline. Full views load directly from museum image services or Wikimedia Commons over HTTPS. Available sizes vary by painting.
- **Explore details** can fetch a larger file for one painting. Returning to 1× keeps that image on screen. The next painting uses your usual setting.
- The app keeps 250 or 500 MiB of recently viewed images on the TV. Clearing this cache keeps your favourites. A higher-quality copy already in the cache can be used without another download.
- By default the app fetches the next two paintings in advance. Set **Prefetch** to **Off** to limit background downloads.
- If a full image is unavailable, open its label and choose **Retry full image**. A saved copy or the bundled preview remains available.

</details>

## The collection

The 50 rooms include *Windows and letters*, *Painting in Japan*, *Monet and the river* and *The long northern evening*. You can also browse 96 featured artists, 10 genres and 11 museum selections. The Musée Carnavalet and Petit Palais share the Paris Musées selection.

The other collections come from The Metropolitan Museum of Art, the Cleveland Museum of Art, the Rijksmuseum, the Städel Museum, Birmingham Museums, the Art Institute of Chicago, the National Gallery of Denmark, The National Museum in Oslo, Nationalmuseum in Stockholm and the Finnish National Gallery.

## Privacy

No account, advertising or analytics. Favourites and settings stay on the TV. Image requests identify the app by name, version and public project URL. The same identifier is used on every TV running that version.

## Software licence

The original application code, build scripts, tools and tests are licensed under the [GNU General Public License, version 3 only](LICENSE) (`GPL-3.0-only`). See [NOTICE](NOTICE) for copyright and scope.

The [v1.2.1 pre-release](https://github.com/niwaka-ame/gallery-at-home/blob/v1.2.1/LICENSE) predates this change and retains its original MIT licence.

## Artwork credits

Gallery at Home is an independent, non-commercial project. Artworks, reproductions and imported catalogue records retain their own terms. [CREDITS.csv](CREDITS.csv) lists each source, credit line, recorded rights and changes. On the TV, choose **OK → Credits and sources**.

The catalogue records 626 CC0 images, 724 public-domain designations and 100 CC BY 4.0 images. Please keep the linked credits, photographer names, licence notices and descriptions of changes with any images you reuse.

The home screen features a detail from Claude Monet’s *The Cliff Walk at Pourville* (Art Institute of Chicago, 1933.443, via Wikimedia Commons). The full-view example shows Duccio di Buoninsegna’s *Madonna and Child* (The Metropolitan Museum of Art, 2004.442).
