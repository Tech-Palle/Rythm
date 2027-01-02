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

## Sleep Timer sheet redesign (`feat/ui-sleep-timer`, 16 Dec 2026)

Source: the supplied Stitch HTML `rythm_now_playing_sleep_timer/code.html`
(different from the older Cinema HTML sheet). Implemented as-is on the Now
Playing screen; see `docs/design/SLEEP_TIMER.md` for the token mapping and
deviations.

- [x] Dark compact sheet: grabber, Playfair headline, 176dp circular dial with
  24 ticks / progress arc / draggable knob, live `Stops at` time.
- [x] 5m/10m/15m/30m presets with active state, `Finish the current song` and
  `Fade out` switches (on by default, as in the HTML), Cancel/Set actions.
- [x] Missing functionality: `SleepTimerOptions` in `SleepTimerController`
  (finish-at-end-of-track and fade toggles) carried by
  `PlayerEvent.StartSleepTimer`; old callers keep their defaults.
- [x] Tests: `SleepTimerFormatTest` (3) + 2 new controller option cases.
- [x] `assembleDebug testDebugUnitTest lintDebug` PASS (75 tests, 0 failures;
  lint 0 errors). No device/emulator used — visual match not claimed.
- [ ] Owner device pass: dial drag, switch behaviour, Set/Cancel, rotation.

## Up Next polishing (`feat/rythm-final`, from this point)

- Scope guard: do not modify `NowPlayingScreen.kt` or the Sleep Timer sheet; upstream
  `main` already implements them. Only `UpNextSheet.kt` and related non-player UI are in
  scope for this pass.
- Owner answers recorded: 3b dark-only (ignore light theme), 4a synthetic fixtures for
  screenshots/harness with real MediaStore in the app, 5a omit unknown quality and handle
  empty space locally, 6a dedicated Edit Playlist screen, 7a JVM screenshot harness fallback
  allowed, 8a replace/align Up Next to the new design while preserving behaviors, 9a GitHub
  README showcase is reference-only. Landscape deferred.

## Final build and deliverables (`feat/rythm-final`, 16 Dec 2026)

- Commit `98252b4`: dedicated Edit Playlist screen plus Up Next polishing.
- New: `EditPlaylistScreen.kt`, `PlaylistEditLogic.kt`, `PlaylistEditLogicTest.kt`,
  Room schema v3 JSON, `docs/design/COVERAGE.md`.
- Up Next polish: 60dp/12dp rows, grabber, idle “Nothing playing” card, removed the
  “Playing from …” line; protected `NowPlayingScreen.kt` and Sleep Timer untouched.
- Data: `Playlist.description`, Room v3 + non-destructive `MIGRATION_2_3`, DAO
  `replaceItems`/`reorder`, repository `updateDetails`/`replaceItems`, Save flow.
- `compileDebugKotlin` — BUILD SUCCESSFUL.
- `testDebugUnitTest` — 78 tests, 0 failures, 0 errors, 0 skipped.
- `lintDebug` — BUILD SUCCESSFUL, 0 errors (warnings only).
- `assembleDebug` — BUILD SUCCESSFUL; APK 27,376,632 bytes.
- `assembleRelease` — BUILD SUCCESSFUL; APK 3,930,129 bytes, v2-signed,
  CN=Rythm, SHA-256 `1716a02ff09104a97fd57d0c7ca06bca74a7398aa964bf1b88af782d4e276209`.
- Hygiene: `git ls-files | grep -E '\.(apk|jks|keystore)$|keystore.properties|local.properties'`
  is clean; `gradlew` restored to HEAD and not committed.
- Emulator: still blocked. Fresh AVD `rythm_final` (API 36, x86_64, pixel_7) with
  `ANDROID_I_WANT_MY_TCG=yes` exits with “your 131072x1 screen size is bogus.
  expect trouble”; `adb` never reports boot-completed. No screenshots, no migration
  run, no device gesture/font-scale check. `docs/design/COVERAGE.md` marks these
  BLOCKED rather than claiming visual verification.
- PR: #22 — https://github.com/Tech-Palle/Rythm/pull/22
- Follow-up PR: #23 — https://github.com/Tech-Palle/Rythm/pull/23
  (Files/Folders + playlist drag reorder, commit `9b427e9`)

## Files/Folders and playlist drag reorder (16 Dec 2026, same branch)

- New: `Folder` model, `FolderLogic` + `LibraryTab.FOLDERS`, `FolderList`,
  `folder_count_one`/`folder_count_other`, `LibraryViewModel.OpenFolder`,
  `FolderDetail`, `folders` and `detailSongs` state, artist artwork passthrough,
  `SongRow` drag-handle reorder, `PlaylistEditLogic.dragTarget`, `FolderLogicTest`,
  and two additional drag-clamp cases.
- Folders are derived from the existing MediaStore index (trailing-slash paths
  normalized, empty/unnamed folders skipped); no new permission or file browser UI.
- `compileDebugKotlin` / `testDebugUnitTest` / `lintDebug` — BUILD SUCCESSFUL;
  82 tests, 0 failures, 0 errors, 0 skipped; lint 0 errors.
- `assembleDebug` — BUILD SUCCESSFUL; 27,377,836 bytes.
- `assembleRelease` — BUILD SUCCESSFUL; 3,931,333 bytes, v2-signed, CN=Rythm,
  SHA-256 `1716a02f…276209`.
- Docs: `docs/design/COVERAGE.md` rows for Files/Folders, artist artwork and drag
  reorder updated; build counts/sizes refreshed.
- Device: still blocked (no KVM), so the folder UI, drag feel, and artist artwork
  are code-reviewed/unit-tested but not device-tested.


## Up Next drag-and-drop reorder fix (16 Dec 2026, uncommitted on `main`)

Root cause: the old `DismissibleQueueRow` kept `dragOffsetY`/`dragging` as
per-row local state, offset only the dragged row, divided the offset by row
height (ignoring the 8dp gap) to compute steps, cleared the offset before
dispatching `MoveQueueItem` (snap-back), and had no `LazyListState` or edge
auto-scroll. There was no neighbour displacement or placement animation, so a
multi-row move drifted to the wrong slot.

- [x] Added `UpNextReorderLogic` (pure target/step/residual/displacement math)
      + `UpNextReorderLogicTest` (5 cases).
- [x] Reworked `UpNextSheet.kt`: one `UpNextReorderController` shared by the
      list and all rows; handle gesture uses `awaitEachGesture` with dominant
      axis touch-slop (tap/horizontal dismiss untouched, vertical consumed);
      measured row+gap stride; `LazyListState` content scroll compensation;
      animated neighbour displacement; drop settle; `RootYHolder` keeps finger
      coordinates accurate while rows move.
- [x] Edge auto-scroll (`UpNextAutoScroll`, 56dp edge / 720dp/s, frame-driven)
      keeps the row under the finger and updates the target while scrolling.
- [x] Lift feedback: 1.02 scale, 8dp elevation, z-index, elevated fill/coral
      border; all animations honour `rememberAnimationsEnabled()`.
- [x] Existing `uid` keys, shuffle guard and
      `PlayerEvent.MoveQueueItem(from, to)` mapping preserved; no new
      dependencies, no changes to playback/data/domain.
- [x] Added reorder motion tokens to `RythmMotion.kt`.
- [x] Verification (macOS host, JBR 21 + SDK android-37.2):
      `assembleDebug`, `testDebugUnitTest` (87 tests, 0 failures/errors), and
      `lintDebug` (0 errors) — BUILD SUCCESSFUL. No device/emulator available,
      so gesture feel is code-reviewed/unit-tested, not device-tested.
- [ ] Owner device pass: drag up/down across >3 rows, auto-scroll to offscreen
      positions, repeated reorders, tap-to-play and swipe-to-remove after a drop.

## Up Next visual corrections (16 Dec 2026, uncommitted on `main`)

Owner feedback against the supplied screenshot:

- [x] Now Playing card: removed the ivory/white 1dp border; it is now only the
      gray `UpNextSurfaceHigh` fill with the 12dp rounded shape.
- [x] Up Next song rows: removed the ivory/white stroke border (and the coral
      drag border) entirely; rows keep only their gray fill.
- [x] Drag: moved the translation/z-index to the outer row Box so
      `SwipeToDismissBox` and its coral dismiss background move together. The
      orange dismiss surface is no longer exposed behind a lifted row.
- [x] Sheet grabber ("knob"): replaced the 10x1 hairline with a 32x4 rounded
      pill using `CinemaTokens.UpNextGrabber` (owner confirmed the target).
- [x] Header badge: the middle area is now a single weighted Box centred
      between the chevron and shuffle buttons instead of competing with two
      weighted spacers; text can wrap to two lines with reduced padding.
- [x] Verification: `assembleDebug`, `testDebugUnitTest` (87 tests, 0 failures)
      and `lintDebug` (0 errors) — BUILD SUCCESSFUL. No device available;
      colours/sizes are code-reviewed, not visually device-verified.

## Up Next row/card polish pass (16 Dec 2026, uncommitted on `main`)

- [x] Now Playing card: `padding` moved after `clip`/`background`, so content
      is inset inside the gray rounded rectangle instead of touching its edges.
- [x] Up Next rows: fixed 60dp height for every row (was `heightIn(min)`), title
      up to two lines, `artist · duration` on one line with ellipsis — three
      lines maximum and uniform row height.
- [x] Removed the coral `SwipeToDismissBox.backgroundContent` entirely: it drew
      orange slivers at the rounded row corners even at rest. Swipe-to-remove
      still works with no coloured surface.
- [x] Verification: `assembleDebug`, `testDebugUnitTest` (87 tests, 0 failures)
      and `lintDebug` (0 errors) — BUILD SUCCESSFUL; no device available.

## Playlists screen fixes (17 Dec 2026, branch `feat/playlists-screen-fixes`)

Owner brief: fix only the remaining Playlists mismatches against the Stitch
screens; no redesign and no changes to protected screens.

- [x] Removed the extra top gap at its root: `PlaylistScreen` no longer nests a
      second `Scaffold` inside `RythmNavHost`'s padded container; snackbar is now
      an overlay above the mini player instead.
- [x] Replaced the two Grid/List pills with one 48dp icon button (shows List
      while in grid, Grid while in list), Crossfade transition, content
      description, and DataStore persistence via `SortPreferences`.
- [x] List/grid artwork now comes from each playlist's own song IDs through
      `playlistCollageUris`; empty playlists use the same `SongArtwork(null)`
      default drawable as Playlist Details. Added `PlaylistArtworkLogicTest`.
- [x] Sort button now opens the shared `StitchSortSheet` with playlist keys
      (name, date created, date updated, song count), selected check, and
      ascending/descending control; choices apply and persist immediately.
- [x] List rows now use one 48dp three-dot menu with Edit (existing edit screen)
      and Delete (existing confirmation dialog) instead of individual icons.
      Grid's existing three-dot menu now also uses the confirmation dialog.
- [x] Verification (macOS host, JBR 21 + SDK android-37.2):
      `assembleDebug`, `testDebugUnitTest` (91 tests, 0 failures/errors), and
      `lintDebug` (0 errors) — BUILD SUCCESSFUL. No device/emulator available,
      so visual/inset and gesture checks are code-reviewed, not device-tested.
- [ ] Owner device pass: verify header spacing with status bar/cutout, icon
      toggle persistence, sort sheet, empty/non-empty collage updates, and
      list-row overflow menu in light/dark themes.

## 2026-12-22 — Motion finish pass completion (eat/ui-motion-finish, PR #36)

- Toolchain: WSL Ubuntu has JDK21, Android SDK (platform 37.2, build-tools 36.0.0),
  emulator + AVD ythm_final, and release keystore keystore/rythm-release.jks.
  Gradle invoked via java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain
  (repo gradlew has CRLF shebang under WSL).
- Local verification: ssembleDebug testDebugUnitTest lintDebug PASS (144 tests,
  0 failures, lint 0 errors); ssembleRelease PASS, signed CN=Rythm,
  SHA-256 1716a02ff09104a97fd57d0c7ca06bca74a7398aa964bf1b88af782d4e276209.
- CI: green for 5dc39dc (50986247506), d6cb20 (50987183205), 521426 (50989066924).
- N (one toast style): found and fixed root cause of missing/stuck snackbars —
  PlaylistScreen used a raw SnackbarHostState with no explicit duration and queued
  messages; NowPlayingScreen and FavouritesScreen created their own host states;
  NavHost/MainActivity built controllers outside LocalSnackbarHostState's provider.
  All now route through RythmSnackbarController bound to the concrete displayed host,
  with immediate replacement, fixed 4s duration and Undo commit on dismiss.
- Runtime defects found on emulator and fixed: play_album_name = "Play %1" invalid
  format string crashed Library on first draw (UnknownFormatConversionException);
  repaired to Play %1$s.
- L: added MotionPolicy + MotionPolicyTest (toast policy, menu dismiss-after-action,
  album play empty/toggle, add-to-playlist membership).
- Emulator evidence (docs/design/screens/impl/motion-pass/): detail Back bounds
  identical before/after scroll [53,147][179,273], hero/title centre x=540.5,
  count once in hero subtitle, bar title only after scroll; "Add to queue" directly
  after "Play next"; "Added to queue" snackbar with Undo at y=1810-1860 and gone
  after 5s; sort sheet 48dp pitch.
- Jank (30-song fixture, swiftshader emulator, NOT 2000 files): baseline origin/main
  90.72% janky / p90 200ms / p95 300ms; this branch 70.37% janky / p90 150ms / p95 150ms.
- Delivery: C:\Users\srinivas\Desktop\rythm-final\motion-pass\ (debug, baseline debug,
  signed release APKs, SHA256SUMS, evidence, MOTION_AUDIT.md, REPORT.txt).
- Not verified: 2000-file fixture, font-scale 1.3/2.0, TalkBack, rotation during
  gestures, track-swipe frame recording, full B/C/F/G/H/I/K/O/R/S visual proof.

## 2026-12-25 — Favourites redesign (`feat/favourites-redesign`)

- Matched the Favourites design mockup: header gains the circular search button wired
  to `SearchRoute`; count/sort row and equally weighted Play/Shuffle pills are split
  into two rows; sort button uses the Playlist pattern (48dp surface circle + glass
  border + `AutoMirrored.Filled.Sort`); summary shows "N songs · 1 hr 28 min" in Space
  Mono; Favourites rows use the mockup's 12dp inset and mono artist · duration meta;
  sort sheet now receives the song count.
- Verification (macOS host, JBR 21 + Android SDK): `assembleDebug`,
  `testDebugUnitTest`, `lintDebug` PASS (warnings pre-existing). No device/emulator
  visual check; CI remains the visual gate.
## 2026-12-30 — M7 Home + DB stats (feat/m7-home-stats, local)

- Added DB v4 Phase A schema/migration (v1/v2/v3 -> v4): library mirror (`song/artist/album/genre/song_genre/folder/sync_state`) + stats (`song_stats/play_event/daily_stats`) + `favorite.song_id` / `playlist_item.song_id` (legacy columns kept).
- Added safe DB open gate (`DatabaseHolder`): pre-migration backup to `files/db_backup/rythm-backup-<ts>/` (DB+WAL/SHM), `PRAGMA integrity_check` + legacy row-count verification, `verified` marker; downgrade blocked; failures show retry screen and do not delete DB.
- Added MediaStore->Room sync (`LibrarySyncRepository`), Room-backed `MediaStoreMusicRepository`, home data (`HomeRepository`/`HomeLogic`), `PlayTracker` wired into `PlaybackEngine`.
- Added native Home (For You) UI + show-all `HomeListScreen`, theme-token `HomePalette`, queue source `HOME`, settings for skip call recordings / do not record history / clear history.
- `android:allowBackup=false`; version bumped to 2 / 1.1.0.
- Verification (local, macOS): `:app:compileDebugKotlin`, `:app:compileDebugUnitTestKotlin`, `:app:compileDebugAndroidTestKotlin` PASS. `:app:testDebugUnitTest` PASS (unit suite green; includes HomeLogicTest/LibraryIdentityTest and updated FavouriteRepositoryTest). `:app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.techpalle.rythm.data.local.MigrationTest` PASS (3/3: v1->4, v2->4, v3->4 data preserved/backfill path validated).
- Emulator upgrade smoke (Pixel 10 Pro AVD API 37, emulator-5554): installed debug 1.1.0 over v1.0.0 app data (3 favourites, playlist "Road Trip" 4 items, crossfade 8s). After upgrade DB version=4, backup+verified marker present, favorites/playlist rows/order preserved, `song_id` backfilled for matched rows, DataStore prefs preserved (crossfade 16 half-seconds, gapless false, repeat OFF, resume false, ignore 30s). Home rendered with live data; playback produced counted play_event/stats; skip recorded; force-stop during playback finalized event without double count on relaunch.
- Not verified: release signing, physical-device audio/headset behavior, crossfade audio overlap on real device, full lint run, full connected androidTest suite, MigrationTestHelper schema-hash validation (replaced with direct Room migration test due kotlinx-serialization test-runtime mismatch), process-kill during first-launch migration (backup/verify path exercised in normal upgrade only).

## 2027-01-02 — Equalizer cleanup, Settings limiter, uniform headers, app color startup

- [x] Equalizer: removed "Hot signal — limiter active" badge and `ClipMonitor`
      UI polling; removed "Preset gain" label and `eq_preset_gain`.
- [x] Equalizer: Save and Reset flat share `PresetActionPill` (same pill
      fill/border/padding/icon accent, single line, no wrapping); title row is
      weighted so Reset never wraps.
- [x] Moved Always-on limiter out of Graphic and Parametric tone sections into
      Settings > Audio; label now "Always-on limiter" (no "(EQ off)"); wired
      through `RythmNavHost` from `equalizerState`/`onEqualizerEvent` so
      `EqualizerViewModel` stays the single source for DSP + persistence.
- [x] Removed Settings Rescan button and its dead state/event/repository
      wiring plus `settings_rescan`.
- [x] Unified Library, Playlists, Favourites and Settings headers through
      `LibraryHeader`: no logo, same 24 sp serif title, 20 dp insets, 40 dp
      row, 16 dp gap, divider and 40 dp trailing action; removed duplicate
      `WaveformMark` in `PlaylistScreen`.
- [x] App color startup: synchronous `rythm_fast_prefs` mirror in
      `SortPreferences` seeds `MainActivity`'s initial app color;
      `RythmColorRevealHost` shows only the shared neutral background while
      the color is null and starts from the first non-null value, so default
      Coral never flashes before a saved custom color. Circular reveal kept
      for later changes.
- [x] Verification (macOS host, JBR 21 + SDK android-37.2):
      `assembleDebug`, `testDebugUnitTest` (390 tests, 0 failures/errors) and
      `lintDebug` (0 errors; warnings pre-existing) — BUILD SUCCESSFUL.
- [ ] Owner device pass: verify Equalizer preset row pills on narrow screens,
      Always-on limiter toggle in Settings > Audio persists and affects DSP,
      header spacing/alignment across all four tabs in light/dark themes, and
      cold-start app color shows no Coral flash with a custom color saved.
