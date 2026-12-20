# Openleaf

An offline comic / image-novel reader for Android. Local files only — no network
permission, no accounts, no licence checks, no feature limits.

## Features (target)

* Libraries: image folders, ZIP/CBZ, PDF, EPUB (MOBI/CBR planned)
* Reading modes: continuous vertical scroll, horizontal LTR and RTL paging
* Long-strip splitting, white-edge trimming, prefetch tuning
* Zoom by double tap / long press with configurable anchor
* Click regions (left-right or diagonal), volume-key and mouse-wheel paging
* Per-comic and global reading configuration
* Shelves, tags, favourites, history, bookmarks, search, cache management
* Light / dark theme and accent colour

## Status

Early development. The project skeleton, data layer and reading configuration
model are in place; feature work is tracked by the checklist in
[`docs/UX_SPEC.md`](docs/UX_SPEC.md).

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
