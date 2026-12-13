# Progress

Status legend: `[ ]` not started · `[~]` in progress · `[x]` done and verified.

## Milestones

- [x] **M0 Foundation** — scaffold, version catalog, wrapper, `.gitignore`,
  README, AGENTS.md, docs, CI.
  - Verified (local, WSL, 13 Dec 2026): `./gradlew assembleDebug testDebugUnitTest lintDebug` PASS.
  - CI: GitHub Actions run 49097403595 on `feat/m0-foundation` — success, debug APK artifact uploaded.
- [~] **M1 Library** — permissions, MediaStore reader, four categories, detail screens.
  - Implemented: MediaStore reader with debounced ContentObserver, legacy genre join,
    tag fallbacks, IS_MUSIC/ringtone/alarm/short-clip filters, four category flows,
    permission explanation + Open Settings, empty/denied states, album/artist/genre details.
  - Verified: compiles and unit tests pass in local build.
  - Not verified: real device library population, permission prompt UX, refresh-on-new-file.
- [~] **M2 Playback** — service, controller, mini-player, Now Playing, notification, queue.
  - Implemented: `PlaybackService` (MediaSessionService + ExoPlayer, audio focus,
    becoming-noisy pause, session activity), `PlaybackController` (async MediaController),
    mini-player, Now Playing (seek/shuffle/repeat), queue built from category list.
  - Verified: compiles, unit tests for queue logic pass, release R8 build succeeds.
  - Not verified: background playback, notification/lock-screen controls, headset/BT buttons,
    swipe-away survival, unplug pause (no device).
- [~] **M3 Favourites** — row / Now Playing / Favourites sync, persisted.
  - Implemented: Room `favorite` entity/DAO/repository, toggle from library rows and Now Playing,
    Favourites screen, StateFlow-backed live sync.
  - Verified: compiles; DB schema exported (`app/schemas/.../1.json`).
  - Not verified: process-death persistence on device.
- [~] **M4 Playlists** — CRUD, undo, multi-select, reorder, play, shuffle, snapshots.
  - Implemented: Room playlist + playlist_item entities/DAOs, repository with duplicate skip,
    undo delete, reorder transaction, unavailable-song relink/snapshot handling,
    playlist list/detail UI, add-to-playlist from library rows, add-all-library action.
  - Verified: compiles; schema exported.
  - Not verified: restart/rescan survival, drag reorder UX (current UI uses up/down controls).
- [~] **M5 Hardening** — empty/error/loading, a11y, large font, rotation, 10k performance, R8.
  - Implemented: loading/empty/denied states, content descriptions on icon buttons,
    lazy lists with stable keys, R8+resource shrinking release build.
  - Verified: `assembleDebug testDebugUnitTest lintDebug bundleRelease` PASS locally.
  - Not verified: TalkBack pass, large-font layout, rotation/process-death manual pass,
    10k-song device performance.
- [~] **M6 Release prep** — AAB, signing docs, assets, `docs/play/`, Play checklist. Stop here.
  - Implemented: release signing config (keystore.properties/env, debug fallback for local test),
    `docs/RELEASE.md`, `docs/play/*` (privacy, data safety, foreground-service/audio justifications,
    store listing), `docs/PLAY_STORE_CHECKLIST.md`, assets placeholder.
  - Verified: `bundleRelease` produced locally (`app-release.aab`, signed with debug fallback).
  - Not verified: real upload keystore, Play Console steps, screenshots, 16 KB .so alignment on device artifact.

## Verification log

| What | How | Result |
|---|---|---|
| Toolchain | WSL user-space: Temurin JDK 21.0.13, Gradle 9.6.0, SDK platforms 36+37.2, build-tools 36.0.0 | OK |
| `assembleDebug testDebugUnitTest lintDebug` | local WSL, 13 Dec 2026 | PASS |
| `bundleRelease` (R8+shrink, debug-sign fallback) | local WSL, 13 Dec 2026 | PASS (`app-release.aab` produced) |
| Lint | `app/build/reports/lint-results-debug.*` | 0 errors, warnings only (deprecations) |
| CI | GitHub Actions run 49097403595 (`feat/m0-foundation`) | SUCCESS, debug APK artifact |
| Runtime/device checks | none (no device/emulator) | NOT RUN |

## Known gaps / honest notes

- No device/emulator runtime verification. Anything involving real MediaStore results,
  notification, lock-screen, headset/BT, audio focus, process death, rotation, or R8 runtime
  is unconfirmed.
- "Add to playlist" from library rows is wired; "play next/add to queue/multi-select/whole
  album-artist-genre add" UI actions are not fully exposed yet (repository support exists for add-all).
- Playlist reorder uses up/down controls (not drag handles) — functional but basic.
- Release AAB is debug-signed fallback (no keystore provided) — local test only, not uploadable.
- `libandroidx.graphics.path.so` is packaged; confirm 16 KB alignment before Play upload.

## Next step

Run on a real device/emulator: confirm M1-M4 acceptance checks, fix runtime issues, then
capture screenshots and complete M6 owner-side Play Console steps.
