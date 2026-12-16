# Coverage — RYTHM FINAL (feat/rythm-final)

Status legend:
- **DONE** — implemented and backed by a build/test/lint result in this tree.
- **DONE (UI, no device)** — implementation is in place; device/runtime evidence is
  blocked, listed in the evidence column.
- **BLOCKED** — cannot be completed in this environment or by the owner's locked
  answers; reason is stated. It is not silently substituted.
- **DEFERRED** — owner explicitly deferred it (landscape Up Next, light theme).

Source of truth: the supplied Stitch design folder and the repo design notes
(`docs/design/DIFF.md`, `SPEC_UPNEXT.md`, `SLEEP_TIMER.md`, `CINEMA_PLAYER.md`).
Protected screens: `NowPlayingScreen.kt` and the Sleep Timer sheet are upstream and
were not modified by this branch.

## Final pass

| Area / state / interaction | Design or requirement | Implementation | Status | Evidence / gap |
|---|---|---|---|---|
| Up Next sheet: modal sheet, back, “Rythm · Offline Queue” badge, shuffle | 1a keep sheet, 2b/3b dark palette and header | `ui/player/UpNextSheet.kt` header/badge/shuffle; `PlayerEvent.ToggleShuffle` | DONE (UI, no device) | compile/test/lint/assemble green; no emulator |
| Up Next: Now Playing card, play/pause, quality when metadata exists | 4b/5a card and row geometry | `NowPlayingCard`, `PlayPauseButton`, `qualityLabel` from `currentSong` bitrate/MIME | DONE (UI, no device) | build/test green; no device; per-row quality absent by design |
| Up Next: upcoming-only rows, tap jump, swipe-remove, handle drag reorder, shuffle-off-only | Preserve queue behaviours | `DismissibleQueueRow`, `QueueRow`, `UpNextLogic.upcomingIndices`, `PlayerEvent.JumpToQueue/RemoveQueueItem/MoveQueueItem` | DONE (UI, no device) | build/test green; gestures not device-tested |
| Up Next: 60dp/12dp rows, grabber, idle “Nothing playing” card, fontScale >= 1.3 two-row header | 5a/8a new design geometry and empty states | constants, grabber, idle card, two-row header | DONE (UI, no device) | build/test green; no screenshots/font-scale device run |
| Up Next: “Playing from …” line | HTML does not show it | removed from the sheet | DONE (UI, no device) | build/test green |
| Edit Playlist: dedicated screen, name/description, cover picker/collage | 6a dedicated screen | `ui/playlists/EditPlaylistScreen.kt`, photo picker, 2x2 collage | DONE (UI, no device) | compile/test/lint/assemble green; no device |
| Edit Playlist: drag reorder, remove, dirty Save/Cancel, delete confirmation | 6a/5a | `PlaylistEditLogic.move/remove/canSave`, `PlaylistEditLogic.dragTarget`, `SongRow` drag handle, `EditPlaylistRow`, delete `AlertDialog` | DONE (UI, no device) | 4 unit tests in `PlaylistEditLogicTest` (including index clamping); device flow not run |
| Edit Playlist: empty/loading states | design empty states | initialization guard, empty text, loading text | DONE (UI, no device) | build/test green; device not run |
| Edit Playlist data: description column, Room v3 migration, replace/reorder, save flow | brief §0, non-destructive migration | `Entities.kt`, `Models.kt`, `RythmDatabase` v3 + `MIGRATION_2_3`, DAO `replaceItems/reorder`, repository `updateDetails/replaceItems`, `PlaylistViewModel.SavePlaylist` | DONE (code), BLOCKED (device migration) | schema `3.json` committed; migration not run on an existing install (no emulator) |
| Playlists list/detail: create/rename/delete/undo, add/remove/reorder songs, sort, artwork, duplicates, grid/list | existing playlists core | existing `PlaylistScreen`/`PlaylistViewModel` + edit entry point | DONE (no regression) | full build/tests/lint; edit hook compiles |
| Library, search, mini player, queue, now-playing dock | existing core | unchanged except Up Next/Edit Playlist | DONE (no regression) | full build/tests/lint; no device |
| Sleep Timer sheet | upstream implementation | not modified (protected) | DONE upstream | build/tests/lint; no device |
| Now Playing portrait / landscape / cinema / full-bleed variants | upstream implementations | `NowPlayingScreen.kt` and related player UI not modified | DONE upstream | build/tests/lint; no device |
| Lyrics | design/roadmap item | no lyrics UI in this tree | BLOCKED | not implemented in this pass; recorded as a known gap |
| Files/Folders browser | design/roadmap item | fifth Library tab `LibraryTab.FOLDERS` with derived `Folder` model, `FolderLogic` grouping/sorting, `FolderList`, folder detail filtering/sorting, and `folder_count_*` strings | DONE (UI, no device) | `FolderLogicTest` (3); device not run; derived folders, no file browser UI |
| Artist artwork | design/roadmap item | `Artist.artworkUri` passthrough from MediaStore, `Artwork` inline image, `ArtistHeader`, and artwork in `ArtistDetail` | DONE (UI, no device) | build/tests/lint/assemble green; real MediaStore URI not device-tested |
| Light theme | owner answer 3b: dark only | dark palette; light theme not pursued | DEFERRED | owner locked dark-only |
| Landscape Up Next | owner answer 2: not now | portrait sheet only | DEFERRED | owner locked deferral |
| Screenshots: portrait/landscape, fontScale 1.3/2.0, 1/3/30 tracks, empty queue | brief deliverable | no harness/device run | BLOCKED | fresh AVD exits with “131072x1 screen size is bogus” under TCG; `adb` never boot-completes |
| Signed release APK + debug APK | brief deliverable | `assembleDebug`, `assembleRelease` | DONE | debug 27,376,632 B; release 3,930,129 B; release verified v2-signed, CN=Rythm, SHA-256 `1716a02f…276209` |
| Pull request | brief deliverable | branch `feat/rythm-final` | DONE after push | PR link recorded in `docs/PROGRESS.md` |

## Build evidence

- `compileDebugKotlin` — BUILD SUCCESSFUL.
- `testDebugUnitTest` — 82 tests, 0 failures, 0 errors, 0 skipped.
- `lintDebug` — BUILD SUCCESSFUL, 0 errors (warnings only: deprecations, unused
  strings, KTX suggestions).
- `assembleDebug` — BUILD SUCCESSFUL; `app-debug.apk` 27,377,836 bytes.
- `assembleRelease` — BUILD SUCCESSFUL; `app-release.apk` 3,931,333 bytes; v2-signed.
- `git ls-files | grep -E '\.(apk|jks|keystore)$|keystore.properties|local.properties'`
  — clean.
- Emulator: not bootable in this environment. Fresh AVD `rythm_final` (API 36,
  x86_64, pixel_7) with `ANDROID_I_WANT_MY_TCG=yes` exits with
  “your 131072x1 screen size is bogus. expect trouble”; `adb` shows no
  boot-completed device. This blocks device screenshots, the Room v3 migration run,
  and device gesture/font-scale checks. No screenshot was faked or edited.

## Honest limitations

- Visual match to every design screen is not claimed; no image inspection was
  possible without a device.
- The Room v3 migration is code-complete and schema-exported but not runtime-tested
  on an existing install.
- Edit Playlist drag/remove/delete and the Up Next gestures are code-reviewed and
  unit-tested for the pure logic, but not device-tested.
- Lyrics remain a known gap; Files/Folders and artist artwork are implemented as
  derived folders and MediaStore artwork passthrough, but neither is device-tested.
- Edit Playlist drag reorder is unit-tested for index clamping; the tactile
  drag feel and the visual row movement are not device-tested.