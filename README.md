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

## Documentation

| File | What it holds |
|---|---|
| [`docs/HANDOVER.md`](docs/HANDOVER.md) | Everything a new maintainer needs that is not derivable from the code: build-environment quirks, the verification standard used below, tooling, deliberate refusals, known gaps |
| [`docs/PROGRESS.md`](docs/PROGRESS.md) | Per-feature verification log, with the measured numbers behind each claim, plus the pitfalls already fixed |
| [`docs/UI_PARITY.md`](docs/UI_PARITY.md) | Design tokens and screen structure extracted from the original app, and the deviations kept on purpose |
| [`docs/RELEASE.md`](docs/RELEASE.md) | Release build, signing, and what still needs a human |
| [`docs/UX_SPEC.md`](docs/UX_SPEC.md) | Behaviour checklist for the reading experience |
| `docs/reference/` | Decoded layouts, menus and vector drawables from the original APK — the ground truth behind `UI_PARITY.md` |
| `tools/` | Scripts that produced all of the above, plus the on-device regression harness |

## Layout of the source tree

```
app/src/main/java/com/openleaf/reader/
  data/     Room entities, DAOs, database
  reader/   Reading configuration and the page engine
  scan/     Library scanning (folder trees, archives)
  ui/       Compose screens: home, detail, settings, reader
tools/      Resource decoders, geometry measurement, device regression scripts
docs/       Handover, verification log, UI parity, release notes
docs/reference/  Decoded layouts / menus / drawables from the original APK
```

## Licence

MIT — see [LICENSE](LICENSE).
