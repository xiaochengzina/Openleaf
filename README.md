# Openleaf

An offline comic / image-novel reader for Android. Local files only — no network
permission, no accounts, no licence checks, no feature limits.

## Features

Verified on an Android 14 emulator (see [`docs/PROGRESS.md`](docs/PROGRESS.md) for
how each line was checked):

* **Sources** — image folders, ZIP/CBZ, PDF, image-based EPUB. Selected through
  the system file picker (SAF), so external SD cards and other providers work.
* **Reading modes** — continuous vertical strip, horizontal left-to-right and
  right-to-left paging.
* **Paging input** — tap regions (left/right or either diagonal, with the
  up/down swap), swipe, volume keys, and chapter rollover at both ends.
* **Zoom** — double tap or long press around the finger as anchor, drag to pan,
  tap to reset; the pan clamp is derived from the real content size, so a page
  taller than the screen can still be dragged to its end.
* **Image pipeline** — white-edge trimming (downsampled measurement, optional
  side protection and 10% per-edge cap), long-strip splitting into display
  pages, prefetch window, original-size decoding, memory cache keyed by every
  setting that changes pixels.
* **Library** — shelves, favourites, bookmarks with jump, search, per-comic
  history, resume position, and a detail page with the chapter list.
* **Settings** — global reading configuration plus app-level options (light/dark,
  skip detail, toolbar on open, cache budget with usage display and cleanup).

Not supported: text-only EPUB reflow, MOBI/CBR, and network sources — this app
holds no `INTERNET` permission.

## Status

Usable offline reader. The remaining gaps are tracked in
[`docs/PROGRESS.md`](docs/PROGRESS.md); release signing and build notes live in
[`docs/RELEASE.md`](docs/RELEASE.md).

## Requirements

* JDK 17
* Android SDK: `platform-tools`, `platforms;android-35`, `build-tools;35.0.0`
* `minSdk 29`, `targetSdk 35`

Create `local.properties` with your SDK path:

```
sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
```

Then:

```
./gradlew :app:assembleDebug
```

## Layout of the source tree

```
app/src/main/java/com/openleaf/reader/
  data/     Room entities, DAOs, database
  reader/   Reading configuration and the page engine
  scan/     Library scanning (folder trees, archives)
  ui/       Compose screens: home, detail, settings, reader
docs/       UX parity checklist and extracted design tokens
```

## Licence

MIT — see [LICENSE](LICENSE).
