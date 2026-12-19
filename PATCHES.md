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

## Crossfade on iOS: upstream behaviour, gap fixes only

The crossfade is upstream's own (the tail player that carries the outgoing track while the main
player moves on), not a reimplementation. Three small changes remove the audible gap at the
crossing; nothing else about playback is touched:

1. **`VlcPlayerEngine.swift`** — the audio session category is set once per process instead of on
   every `play()`. A crossfade starts two players in the same instant (the tail resumes, the main
   player opens the next track), and re-setting the category there renegotiates the audio route
   while audio is already playing. The session is still activated on every play, which is cheap and
   a no-op when it is already active.
2. **`CrossfadeService.kt`** — the outgoing track keeps playing at full volume on the tail until the
   new track is really playing (state `PLAYING` and its own position moved on). Only then do the two
   equal-power ramps start, and the tail's fade-out runs from the point the new track started, so
   the ramp does not jump. Before, the tail faded out on a timer whether or not the incoming stream
   had opened, which is the hole you hear.
3. **`CrossfadeService.kt`** — the tail engine is torn down only once its fade is over *and* the new
   track is playing, and it is always released exactly once (a quick fade if the transition was cut
   short). Destroying a second audio output mid-transition is a click.

`CROSSFADE_PREPARE_LEAD` goes from 6 s to 10 s so the tail's own stream is buffered before it parks
at the crossing.

Also included from the earlier cover work: `CoverStore.kt` and the `LocalCovers` / `LocalMediaCacheRepository` /
`LocalMediaModels` / `LocalTrackTags` changes, so artwork behaves exactly as in the build that was
confirmed working.
