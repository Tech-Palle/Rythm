# Progress

Status legend: `[ ]` not started · `[~]` in progress · `[x]` done and verified.

## Phase 3 checklist — Features 7–12 (`feat/player-ux-phase3`)

Spec: `docs/FEATURES_7_12.md`. Order is 7, 8, 9, 12, 10, 11 (dependencies first).

- [x] **Feature 7 — Floating mini player**
- [x] **Feature 8 — Swipe up to expand (`PlayerSheet`)**
- [x] **Feature 9 — Swipe to change track**
- [x] **Feature 12 — Favourites (extend what exists)**
- [x] **Feature 10 — Player action row and sleep timer**
- [x] **Feature 11 — Active button highlighting (`PlayerActionButton`)**
- [x] **Final — full verify, `docs/MANUAL_TEST.md`, docs update** (PR left to
  the owner by decision; device pass still open — see `docs/MANUAL_TEST.md`)

## Milestones

- [x] **M0 Foundation** — scaffold, version catalog, wrapper, `.gitignore`,
  README, AGENTS.md, docs, CI.
  - Verified (local, WSL, 13 Dec 2026): `./gradlew assembleDebug testDebugUnitTest lintDebug` PASS.
  - CI: GitHub Actions run 49097403595 on `feat/m0-foundation` — success, debug APK artifact uploaded.
- [x] **M1 Library** — permissions, MediaStore reader, four categories, detail screens.
  - Implemented: MediaStore reader with debounced ContentObserver, legacy genre join,
    tag fallbacks, IS_MUSIC/ringtone/alarm/short-clip filters, four category flows,
    permission explanation + clean Allow/Not now popup, Open Settings fallback,
    empty/denied states, album/artist/genre details.
  - Search: top bar has only a search toggle button; when active an OutlinedTextField
    appears in the content area below the tabs, and the query filters all four
    categories (songs/albums/artists/genres).
  - Tab swipe: horizontal swipe on the category content moves to the previous/next
    category.
  - Verified: compiles and unit tests pass in local build.
  - Not verified: real device library population, permission prompt UX, refresh-on-new-file.
- [x] **M2 Playback** — service, controller, mini-player, Now Playing, notification, queue.
  - Implemented: `PlaybackService` (MediaSessionService + ExoPlayer, audio focus,
    becoming-noisy pause, session activity), `PlaybackController` (async MediaController),
    mini-player, Now Playing (seek/shuffle/repeat), queue built from category list.
  - Verified: compiles, unit tests for queue logic pass, release R8 build succeeds.
  - Not verified: background playback, notification/lock-screen controls, headset/BT buttons,
    swipe-away survival, unplug pause (no device).
- [x] **M3 Favourites** — row / Now Playing / Favourites sync, persisted.
  - Implemented: Room `favorite` entity/DAO/repository, toggle from library rows and Now Playing,
    Favourites screen, StateFlow-backed live sync.
  - Verified: compiles; DB schema exported.
  - Not verified: process-death persistence on device.
- [x] **M4 Playlists** — CRUD, undo, multi-select, reorder, play, shuffle, snapshots.
  - Implemented: Room playlist + playlist_item entities/DAOs, repository with duplicate skip,
    undo delete, reorder transaction, unavailable-song relink/snapshot handling,
    playlist list/detail UI, add-to-playlist from library rows, add-all-library action.
  - Detail screen actions: Rename (clean edit-icon button + NameDialog), Sort songs,
    Remove duplicates (keeps first occurrence), Set artwork (system photo picker).
  - Playlist artwork persisted via new `artworkUri` column; Room DB version 1→2 with
    `MIGRATION_1_2` (no destructive migration).
  - List/Grid toggle for playlist songs (List/Grid button in the playlist top bar;
    3-column grid in grid mode).
  - Verified: compiles; schema exported (v2).
  - Not verified: restart/rescan survival, drag reorder UX (current UI uses up/down controls).
- [x] **M5 Hardening** — empty/error/loading, a11y, large font, rotation, 10k performance, R8.
  - Implemented: loading/empty/denied states, content descriptions on icon buttons,
    lazy lists with stable keys, R8+resource shrinking release build.
  - Verified: `assembleDebug testDebugUnitTest lintDebug bundleRelease` PASS locally.
  - Not verified: TalkBack pass, large-font layout, rotation/process-death manual pass,
    10k-song device performance.
- [x] **M6 Release prep** — AAB, signing docs, assets, `docs/PROGRESS.md`/`docs/DECISIONS.md`.
  - Implemented: release signing config (keystore.properties/env, debug fallback for local test),
    `docs/RELEASE.md`, `docs/play/*` (privacy, data safety, foreground-service/audio justifications,
    store listing), `docs/PLAY_STORE_CHECKLIST.md`, assets placeholder.
  - Verified: `bundleRelease` produced locally (`app-release.aab`, debug-signed fallback).
  - Not verified: real upload keystore, Play Console steps, screenshots, 16 KB .so alignment on device artifact.

## Phase 1 — UI overhaul (`feat/ui-overhaul`, 13 Dec 2026)

Six ordered commits implementing the phase brief (all MCQ defaults adopted):

1. `2a667f9` Reusable components with previews: `RythmTopBar` (collapsing
   `LargeTopAppBar`), `CountActionHeader`, `SortMenu`, uniform `SongRow`
   (6 previews: short/long title, missing artist, playing, unavailable, large font).
2. `b8eada3` Collapsing top bar + search icon wired into Library
   (`exitUntilCollapsedScrollBehavior` + nested scroll).
3. `fcca933` Count/action headers pinned under the tab row, per-tab sorting
   (locale-aware case-insensitive, asc/desc) persisted per tab in DataStore,
   Play all / Shuffle all.
4. `11c45fb` Uniform `SongRow` adopted in Library (heart/plus removed),
   overflow menu (Play next, Go to album/artist, Add to playlist, Details,
   Share, Delete), Details bottom sheet, Share via content URI, Delete via
   MediaStore per API level with favourites/playlists/queue cleanup.
5. `47af85b` Real search screen with grouped results; inline Library search
   removed (`ui/search/` package with its own ViewModel).
6. `81f6d00` Playlists + Favourites: collapsing bars, count headers, sorting
   (incl. playlist keys and favourites "date added" = favourited time),
   uniform rows (playlist detail keeps grid mode + move up/down in overflow).

- Docs: `docs/UI.md` describes components, sort matrix, menu and delete/share flows.
- Verified: `./gradlew assembleDebug testDebugUnitTest lintDebug` PASS after
  every commit (10 unit tests incl. 6 new `LibrarySortTest` cases; lint
  warnings only). PR into `main` opened and left unmerged for the owner.
- Not verified: any runtime/device behavior (no device available) — collapse
  feel, search focus/navigation, delete system dialogs (test with generated
  files under `/sdcard/Music` only), Play next, sort persistence across restarts.

## Player controls — plan (`feat/player-controls`, 13 Dec 2026)

Base: `main` (Phase 1 PR #2 `feat/ui-overhaul` merged; brief's
`feat/ui-library-redesign` is that same branch here). Orientation (read-only):
`PlaybackController` is the source of truth (`playQueue` Kotlin-shuffles via
`QueueLogic.buildQueue` *and* sets Media3 shuffle — to be redesigned);
`PlayerUiState` is published on listener events plus a 500 ms poll loop in
`PlayerViewModel`; `NowPlayingScreen` slider follows position via
`LaunchedEffect` (jitters while dragging), one Repeat icon for all modes, no
queue UI; `MiniPlayer` has no progress; `SongRow` has no playing indicator;
`formatDuration` (mm:ss / h:mm:ss) already exists in `ui/components/Formatting.kt`;
repeat persistence does not exist yet. Plan per feature (extend, never duplicate):

- **F1 Progress bar:** shared position `StateFlow` in controller ticked only
  while playing + collected (replaces poll loop); `ProgressSection` in
  `NowPlayingScreen` (drag preview, seek on release, disabled/`--:--` for zero
  duration, buffering spinner, reset per track); `isBuffering` in state;
  formatter tests.
- **F2 Shuffle All:** `PlaybackController.shuffleAll()` (items built on
  `Dispatchers.Default`, handed over once); queue kept in original order with
  Media3 `DefaultShuffleOrder(startIndex, …)` so shuffle-off restores order;
  `QueueSource` label stored with the queue, shown in player + Up Next.
- **F3 Repeat:** cycle/mapping pure functions in `QueueLogic` (+tests); mode
  persisted in DataStore (`SortPreferences`), applied on controller connect;
  RepeatOne icon for ONE, tinted when active.
- **F4 Up Next:** per-entry uid in `MediaItem` metadata extras; queue snapshot
  (`QueueEntry` list + playback order) in `PlayerUiState`; pure `UpNextLogic`
  (+tests); bottom sheet with Now Playing / Up Next, tap-to-jump, swipe-remove,
  drag-reorder only when shuffle is off.
- **F5 Mini-player progress:** 3 dp line at the mini-player bottom edge drawn
  in the draw phase from the shared position flow (animated, snaps to 0 on
  track change, no layout-height change).
- **F6 Equalizer:** `EqualizerIndicator` (infinite transition while playing,
  frozen bars when paused) integrated in `SongRow`; `isPlaying` hoisted once
  per screen, `isCurrent` computed per row; previews.

Status: implemented on `feat/player-controls` — F1 `bfc99c4`, F2 `6680fea`,
F3 `7b21645`, F4 `94e419f`, F5 `e96bf08`, F6 `4500230`, self-review `23bc6b9`,
build fixes `49b6658`. Verified: `:app:compileDebugKotlin
:app:compileDebugUnitTestKotlin` clean; `:app:testDebugUnitTest` PASS
(24 tests, 0 failures — incl. new `FormattingTest`, `RepeatModeTest`,
`UpNextLogicTest`); `assembleDebug lintDebug` PASS (warnings only, incl.
pre-existing ones). Manual device checks NOT RUN (`adb devices` empty).
Known limitation (out of scope): the queue is not persisted/restored after a
full process kill; controller rebind restores state from the service only.

## Now Playing morph (`feat/player-morph`, 14 Dec 2026)

Rebuilt the mini card → expanded player transition as one continuous,
gesture-driven interface (Gramophone-inspired, independently implemented —
no code or dependencies copied).

- `ui/player/PlayerGeometry.kt` — pure pixel geometry for the morph: floating
  mini card, expanded artwork slot (portrait and landscape), interpolated
  artwork size/corner/position (smoothstep/ease-out so the cover never
  overtakes the card), root-sized translated page, content alphas.
  Responsive to density, font scale, system insets and the measured
  navigation-bar height.
- `ui/player/PlayerMorphState.kt` — one 0..1 progress value: drag writes it
  directly (1:1 with the finger), release settles with `resolveSheetTarget`
  (35 % / 400 dp/s) on a no-bounce spring carrying velocity; `expand`,
  `collapse`, `snapTo` for restore.
- `ui/player/PlayerMorphModifiers.kt` — layout/draw modifiers that place the
  clipped card, the single artwork and the translated page; all read progress
  in layout/draw, so a drag does not recompose the tree.
- `PlayerSheet.kt` — one overlay above the Scaffold. Inside one clipped
  container: card surface (interpolated colour + corners), full page,
  single shared artwork, mini bar + progress line. Vertical drag and
  tap-to-expand sit on an ancestor of the content, so buttons keep their
  taps. Scrim only appears while expanding. Back collapses.
- `NowPlayingScreen.kt` — `NowPlayingContent` is the expanded page at root
  size; its artwork slot is empty and its swipe area only expresses the
  gesture. Layout positions come from the geometry.
- `MiniPlayer.kt` — `MiniPlayerContent` lays out only the mini bar (art slot,
  swipeable title, transport), because the surface and artwork are drawn by
  the sheet. Inset math unchanged (76 dp when visible).
- Extended `PlayerGestureConfig` / `PlayerSheetLogic` with the sheet spring,
  fade windows and `miniContentAlpha` / `expandedContentAlpha`.
- `RythmNavHost.kt` — root `Box`; `PlayerSheet` outside the `Scaffold`,
  nav-bar height measured via `onSizeChanged`, expansion reported so
  `LocalMiniPlayerInset` is 0 while expanded.

Tests: new `PlayerGeometryTest` (8 cases: both end states, page tracking,
alpha crossfade, intermediate monotonicity, landscape, short screen);
existing sheet/swipe/inset tests still pass.

Verified on the Pixel 10 Pro emulator (API 37, 3 generated tracks):
tap-to-expand, drag-follows-finger (mid-drag artwork centre matched the
finger-derived progress exactly), threshold and velocity settle, drag-down
collapse, expanded player covering the tab bar, track swipes on both the
mini title and the expanded artwork, mini transport taps not expanding the
player, and rotation while expanded. No crash-buffer entries.
Not verified: real-device feel/refresh rate, back gesture, large font, very
small screens (listed in `docs/MANUAL_TEST.md`).

## Verification log

| What | How | Result |
|---|---|---|
| Toolchain | WSL user-space: Temurin JDK 21.0.13, Gradle 9.6.0, SDK platforms 36+37.2, build-tools 36.0.0 | OK |
| `assembleDebug testDebugUnitTest lintDebug` | local WSL, 13 Dec 2026 | PASS |
| `assembleDebug testDebugUnitTest lintDebug bundleRelease` | local WSL, 13 Dec 2026 | PASS (debug APK + release AAB; lint 0 errors, warnings only) |
| Phase 1 UI overhaul (6 commits) | local WSL, 13 Dec 2026, `feat/ui-overhaul` | PASS after each commit (assemble + 10 unit tests + lint; warnings only) |
| Lint | `app/build/reports/lint-results-debug.*` | 0 errors, warnings only (deprecations) |
| CI | GitHub Actions run 49097403595 (`feat/m0-foundation`) | SUCCESS, debug APK artifact |
| Now Playing morph | local macOS `sh gradlew :app:compileDebugKotlin :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`, 14 Dec 2026 | PASS (lint warnings only) |
| Now Playing morph runtime | Pixel 10 Pro emulator, API 37, `-gpu host`, 3 generated tracks | PASS (see section above) |
| Runtime/device checks | physical device not used (existing install has a different signature; not wiped) | PARTIAL — emulator only |

## Known gaps / honest notes

- Device runtime is verified on the emulator only (Pixel 10 Pro, API 37, generated
  tracks). Real-hardware feel/refresh rate, notification, lock-screen, headset/BT,
  audio focus, process death and R8 runtime are still unconfirmed. The physical
  device already has an install signed with a different key; it was not wiped.
- Still missing from the P0–P3 roadmap: a Files/Folders browser, artist artwork
  (a deliberate placeholder is shown today), the circular sleep-timer dial
  (presets + custom minutes + end-of-track already work), and lyrics
  (plain and synced).
- Playlist reorder uses up/down controls (not drag handles) — functional but basic.
- Release AAB is debug-signed fallback (no keystore provided) — local test only, not uploadable.
- `libandroidx.graphics.path.so` is packaged; confirm 16 KB alignment before Play upload.

## Next step

Owner review of the morph branch, then the remaining roadmap: Files/Folders,
artist artwork, circular sleep timer, lyrics. On hardware, walk
`docs/MANUAL_TEST.md` (Delete/Share only with generated files under
`/sdcard/Music`), then capture screenshots and complete the M6 owner-side Play
Console steps.

## Now Playing full-player redesign (feat/ui-now-playing)

- [x] Stage 1 — design/reference docs + Stitch screens saved (approved)
- [x] Stage 2 — implemented, built/tested, screenshots captured, PR opened (not merged)
- [x] Spec-driven rework pass — SPEC/DIFF created from Stitch HTML, tokens/fonts added, Now Playing layout/sizes/spacing adjusted; compile+unit tests+assembleDebug+lintDebug pass. Emulator visual checkpoint screenshots not completed (headless AVD instability).

### Stage 1 structure summary (current)

- `ui/player/PlayerSheet.kt` hosts the mini<->full morph (0..1 `PlayerMorphState` + `PlayerGeometry`): one clipped card/scrim, one shared `AsyncImage` artwork, `MiniPlayerContent` when collapsed and `NowPlayingContent` when expanded (no second player screen/state).
- `ui/player/NowPlayingScreen.kt` owns the full-player page: `NowPlayingContent` receives geometry and lays out portrait (center knob, artwork swipe slot, controls) or landscape (art left, controls right, top-center knob).
- `PlayerControls` composes title/artist (basicMarquee), `ProgressSection` (position StateFlow slider + elapsed/total/buffering), `TransportRow` (shuffle/prev/play-pause/next/repeat), and `ActionRow` (sleep timer, up next, favourite) using existing `PlayerActionButton`/theme tokens.
- `ArtworkSwipeArea` is gesture-only over the shared artwork slot (horizontal next/prev intent via `TrackSwipeWindow` window logic); sheet drag/back collapse stays in `PlayerSheet`.
- State/data flow is unchanged: `PlayerViewModel` exposes `PlayerUiState`/`SleepTimerState`/`positionMs`; composables emit `PlayerEvent` to `PlaybackController` only (no playback/state logic in UI).
- Up Next and Sleep Timer remain separate sheets (`UpNextSheet.kt`, sleep sheet in `NowPlayingScreen.kt`) and are not to be redesigned in this task.

### Stage 2 notes
- Added artwork-tint color extraction (`PlayerColorLogic.kt` pure resolver + `PlayerArtworkColors.kt` Coil/Palette loader, 128px, Dispatchers.Default, per-song LruCache).
- Added `ui/theme/RythmMotion.kt` motion tokens (explicit specs; motionScheme not used).
- Full player (`NowPlayingScreen.kt`): art-forward background gradient tint crossfades on track/artwork change; play/pause is a larger focal FilledIconButton; collapse knob/action row/transport structure preserved.
- Tests: `PlayerColorLogicTest` added (fallback, dark/light contrast, empty swatches). 
- Device/emulator: headless API 36 emulator screenshots captured in `docs/design/screens/impl/` (portrait/landscape dark+light, font scale 1.3+2.0, two artworks, no-artwork case).

### Now Playing fix pass (custom seek bar / action row / shadow layer)
- [x] Custom seek bar: portrait 4dp/12dp/48dp, landscape 6dp/14dp; drag-to-seek commits on release; semantics + content description.
- [x] Portrait/landscape action row: `PlayerActionButton` layout variants (vertical/horizontal), 22/20dp icons, 12dp labels, item padding approximating the spec's 64dp items.
- [x] Landscape play/pause 64dp with onSurface container and 34dp icon.
- [x] `ArtworkFrame` 28dp shadow layer behind the artwork slot (does not alter morph geometry).
- [x] `assembleDebug testDebugUnitTest lintDebug` and `assembleRelease` PASS; signed release APK copied to `Desktop/Rythm-release-signed.apk`.
- [ ] Emulator visual checkpoint screenshots not produced: no ADB/AVD reachable in this environment. Remaining visual diffs are recorded in `docs/design/DIFF.md` (image shadow, action-item backgrounds, landscape thumb opacity).

### Up Next restyle (feat/ui-up-next)
- [x] Stage 1 — `docs/design/SPEC_UPNEXT.md` written from the supplied Stitch HTML (dark sheet, header back/badge/shuffle, Now Playing card, 44dp art, ~72dp rows, duration in subtitle, drag tip, empty/no-art states). Owner answers recorded: 1a modal sheet, 2b dark palette, 3b design header, 4b quality when metadata exists, 5a design row geometry.
- [x] Stage 2 — dark Up Next tokens added to `CinemaTokens.kt` (surfaces, border, muted, coral play/ring, header glass, row hover, destructive) and new strings added (`up_next_badge`, `up_next_back`, `up_next_shuffle`, drag tips, empty body, play/pause track, `reorder_row`, `unknown_artist`).
- [x] Stage 3 — `UpNextSheet.kt` rewritten: dark header (back/48dp, offline-queue badge, shuffle toggle), Now Playing card (48dp art/equalizer, 16/22 title, album·duration·quality, 48dp play/pause), upcoming-only 44dp-art/72dp-min rows with 48dp handles and duration in subtitle, drag tip, empty/no-art states. Kept jump, swipe-remove, drag-reorder-when-shuffle-off, equalizer on the current card, and “Playing from …”.
- [x] Stage 4 — behaviour/motion preservation: jump, swipe-remove, handle drag reorder (shuffle off), shuffle toggle, play/pause and equalizer all retained; press scale now respects `rememberAnimationsEnabled`; DECISIONS.md records the 4b QueueEntry limitation, the card-vs-row current-track choice, “Playing from …” retention, and 48/48 hit-size decisions.
- [x] Stage 5 — quality/a11y: quality label from `currentSong` bitrate/MIME on the Now Playing card; 48dp explicit targets for header/play/handle; shuffle state description; content descriptions including row titles; fontScale >= 1.3 switches the header to a two-row layout to prevent badge overflow; SPEC/DECISIONS updated.
- [x] Stage 6 — one build pass after fixing a duplicate `unknown_artist` string and missing imports/48dp constants: `compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`, `lintDebug` all BUILD SUCCESSFUL. 70 unit tests, 0 failures/0 errors. lintDebug passed with no errors; one pre-existing deprecation warning for `rememberSwipeToDismissBoxState(confirmValueChange)` in UpNextSheet. APK: `app/build/outputs/apk/debug/app-debug.apk` (27,365,992 bytes). gradlew was temporarily LF-normalized for the WSL build and restored to HEAD; no diff.
- [x] Stage 7 — no emulator/device attached (`adb devices` empty), so screenshots were skipped per the brief. No visual inspection; all visual claims are unverified.
- [x] Stage 8 — `docs/design/DIFF.md` and `docs/UPNEXT_REPORT.md` written; PR #21 open (not merged): https://github.com/Tech-Palle/Rythm/pull/21
