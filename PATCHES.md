# Local-library cover-art fixes (iOS)

This repository is a build source tree for an **unsigned iOS IPA** of
[Spotube](https://github.com/team-spotube/spotube), based on upstream tag `v6.2.0`
(commit `8fbb86ea430c663362832a790f60914e2371fe5b`), with four small changes:

1. **`LocalCovers.ios.kt`** — `encodeLocalCoverThumbnail` now downscales covers to a 480 px JPEG
   through the existing `coverThumbnail` pipeline instead of returning `null` for anything above
   512 KB. Large embedded artwork no longer disappears from the library.
2. **`LocalMediaCacheRepository.kt`** — `MAX_PERSISTED_COVER_BYTES` raised from 2 MB to 4 MB, so
   roughly twice as many tracks keep their artwork in the persisted index.
3. **`DownloadManager.kt`** — each download is written into an album sub-folder, and the local media
   index is refreshed as soon as a download completes (iOS has no filesystem watcher, so new files
   used to wait for the 15-30 minute periodic scan).
4. **`iosApp/Info.plist`** — `UIFileSharingEnabled` and `LSSupportsOpeningDocumentsInPlace`, so the
   app's Documents folder is visible in the Files app.

Everything else is upstream Spotube, licensed AGPL-3.0 (see `LICENSE`).

The IPA produced by `.github/workflows/build-ios.yml` is **unsigned**. Sideload it with your own
Apple ID (Sideloadly / AltStore); a free Apple ID signing expires after 7 days and must be redone.
