# AGENTS.md — Rythm

Read this first. The owner is **Srinu**. Keep this file current at the end of
every work session. Long-form history lives in `docs/PROGRESS.md`.

## Build and test

Toolchain lives in WSL2 Ubuntu user space (nothing installed system-wide):

- JDK: `~/tools/jdk21` (Temurin 21 LTS)
- Android SDK: `~/tools/android-sdk` (platform 37.2, build-tools 36.0.0, platform-tools)
- Gradle 9.6.0 via the committed wrapper

Repository is cloned at `C:\Users\srinivas\Downloads\Rythm`, visible to WSL as
`/mnt/c/Users/srinivas/Downloads/Rythm`.

From WSL:

```bash
export JAVA_HOME=$HOME/tools/jdk21
export ANDROID_HOME=$HOME/tools/android-sdk
cd /mnt/c/Users/srinivas/Downloads/Rythm
./gradlew assembleDebug testDebugUnitTest lintDebug
```

`local.properties` (git-ignored) may be used instead of `ANDROID_HOME`.

Git workflow: one `feat/mN-*` branch per milestone, small commits, push the
branch only (no PRs, by owner decision). Never force-push. `main` must build.
Exception: the Phase 1 UI overhaul (`feat/ui-overhaul`) opened a PR into
`main` per its brief, left unmerged for the owner.

## Conventions

- Kotlin + Jetpack Compose + Material 3, dynamic color on API 31+ with a
  fallback palette.
- `minSdk 26`, `targetSdk 37`, `compileSdk 37` with `compileSdkMinor = 2`.
- AGP 9.5.3, Gradle 9.6.0, Kotlin 2.5.0, KSP 2.3.15 (see version catalog).
- Package root `com.techpalle.rythm`.
- Stateless screens: `XScreen(state: XUiState, onEvent: (XEvent) -> Unit)`.
  ViewModels expose `StateFlow<XUiState>`.
- No MediaStore, Room, or business logic inside composables.
- All user-visible strings in `strings.xml`; all colors/type/shapes in `ui/theme`.
- Room entities are plain data classes (never `@Parcelize`).
- Version catalog at `gradle/libs.versions.toml`; add dependencies sparingly and
  record each one in `docs/DECISIONS.md`.

## Architecture summary

```
data/       MediaStore reader, Room entities/dao, repositories, SortPreferences (DataStore)
domain/     models (Song, Album, Artist, Genre, Playlist) + repository interfaces
playback/   PlaybackService (MediaSessionService), controller wrapper, queue logic,
            UpNextLogic, QueueSource, position flow (single source for progress UI)
ui/         theme/, components/, library/, search/, player/, playlists/, favourites/
AppContainer.kt (manual DI), RythmApp.kt, MainActivity.kt
```

Shared UI components (`ui/components/`): `RythmTopBar` (collapsing large top
bar), `CountActionHeader`, `SortMenu`, uniform `SongRow` (overflow menu),
`SongDetailsSheet`, `SongActionDialogs`. See `docs/UI.md`.

Now Playing UI polish (UI-only): `PlayerColorLogic`/`PlayerArtworkColors` resolve
artwork tint (Palette + Coil 128px, Dispatchers.Default, per-song LruCache,
>=4.5:1 contrast, theme fallback). Motion tokens: `ui/theme/RythmMotion.kt`.
Now Playing fix pass: `ui/player/CustomSeekBar.kt` (4dp/12dp portrait,
6dp/14dp landscape, commit-on-release) and `ActionRow` layout variants in
`NowPlayingScreen.kt`; see `docs/design/DIFF.md` for remaining visual diffs.
Sleep Timer sheet (`feat/ui-sleep-timer`): `ui/player/SleepTimerSheet.kt` is the
Stitch dial/presets/switches/Cancel-Set design; timer options live in
`playback/SleepTimerController.kt` (`SleepTimerOptions`) and arrive via
`PlayerEvent.StartSleepTimer`. Deviations: `docs/design/SLEEP_TIMER.md`.

## Gotchas

- **AGP 9 built-in Kotlin**: do NOT apply `org.jetbrains.kotlin.android`, do NOT
  set `android.builtInKotlin=false`. Compose requires
  `org.jetbrains.kotlin.plugin.compose`. Use KSP, never kapt.
- **Room + `@Parcelize`** fails KSP under built-in Kotlin (google/ksp#3053).
  Keep entities plain data classes.
- Windows: the Android CLI download and emulator are unsupported. Install the
  SDK command-line-tools zip in WSL instead. Quote package IDs with single
  quotes: `sdkmanager 'platforms;android-36'` — otherwise PowerShell/WSL argv
  handling splits on `;`.
- A device is not always connected. Verification is CI-only unless a phone is
  attached; never claim runtime behavior was tested on a device without doing it.
- The committed `gradlew` has CRLF endings, which breaks its shebang under
  WSL (`/bin/sh^M: bad interpreter`). To build from WSL, first normalize
  `gradlew` to LF (e.g. PowerShell `-replace "`r`n","`n"`), build, then
  `git checkout -- gradlew` so line endings never pollute a commit.
- Device testing of Delete/Share must use only generated files under
  `/sdcard/Music` — never real user files.
- **Media3 1.11 has no public shuffle-order API** (no `DefaultShuffleOrder`,
  `Player.setShuffleOrder`, or `Timeline.getShuffleOrder` — verified in the
  AAR). Shuffle order is baked into the timeline by `PlaybackController`
  using `QueueLogic.buildQueue`; toggling shuffle rebuilds the queue
  preserving song + position. See `docs/DECISIONS.md`.

## Resume protocol

`docs/PROGRESS.md` is the checklist. After each feature: tick it, commit, push.
If your context is nearly full or the same error survives 5 attempts, commit
what works, write the exact next step in `PROGRESS.md`, and stop. Another
session will continue from there.
- Add no permissions beyond the documented storage/notification ones without
  asking. No INTERNET permission.
- `applicationId` is confirmed as `com.techpalle.rythm` and is permanent after
  Play upload.

Settings About + App color (2026-12-28): `ui/settings/AboutScreen.kt` follows
`rythm_about.html` and is opened from Settings > About Rythm. Settings has an
App color swatch picker (horizontally scrollable) fed by
`ui/theme/AppColorPalette.kt`: `AppColorPalettes.all` holds Coral (default),
Ruby (Apple Music-inspired red), Emerald (Spotify-inspired green), then Fjord,
Sage, Amber, Garnet, Olive, Iris and Sapphire. All palettes keep the same
neutral background and text tokens (`NeutralDark`/`NeutralLight`), so the
screen never turns into a single tint. Coral, Ruby and Emerald use those
neutral cards too; the other seven set `distinctSurfaces = true`, which adds
`withSurfaceTint`: cards, raised fills, sheets and borders carry a quiet wash of
the palette hue while background and text stay neutral. App color changes use a
circular bubble reveal (`ui/theme/ColorReveal.kt`; `RythmColorRevealHost`
captures the old screen at half scale, switches the theme beneath and grows a
clip circle centered on the bottom-left corner past the top-right corner
(1.25x overshoot) with a new-accent glow and ring on the wavefront, 800 ms
`COLOR_REVEAL_EASING`); `RythmTheme` cross-fades
the tokens once (`animateAppColorTokens`, 500 ms), so `libraryPalette()`,
`screenPalette()` and `MaterialTheme.colorScheme` animate together. Now
Playing, its sheets and skin previews use `CinemaTokens`, whose color tokens are
getters over the animated dark palette tokens (`activeRythmDarkTokens`), so the
always-dark player follows the app color too. To add a
color, add one `AppColorPalette` entry plus a `color_<id>` string; nothing else
changes. Persisted as `app_color` in `SortPreferences`.

Up Next drag reorder (2026-12-16): `ui/player/UpNextReorderLogic.kt` holds the
pure target/step math; `UpNextSheet.kt` uses one `UpNextReorderController` plus
`UpNextAutoScroll` (dominant-axis handle gesture, measured row+gap stride,
animated neighbour displacement, drop-settle). Rows are keyed by `QueueEntry.uid`.
Reorder motion tokens live in `RythmMotion.kt`. Build environment on the macOS
host used JBR 21 (`~/Library/Java/JavaVirtualMachines/jbr-21.0.11`) and
`ANDROID_HOME=~/Library/Android/sdk`; no device testing was possible.

## Settings > Library & Scanning short-clips filter (2026-12-28)

- **Ignore short clips**: 0–120 s in 5 s steps (0 = Off, default 30 s), committed
  on slider release and persisted in DataStore (`SortPreferences`,
  `ignore_short_clips_seconds`). Audio strictly shorter than the threshold is
  hidden; files exactly at the threshold stay. `SettingsScreen` renders the
  Stitch-spec `ShortClipSlider` (thin outlined 6 dp track, 16 dp thumb,
  Off/60 s/120 s labels, `LibraryPalette` tokens, slider semantics with
  `setProgress`), not the default Material slider.
- **One shared filtering layer**: `data/LibraryFilterRepository.kt` combines the
  raw `MusicRepository.songs` with the persisted threshold and publishes
  `FilteredLibrary` (songs + albums/artists/genres built by
  `domain/LibraryGrouping.kt`) off the main thread. `MediaStoreMusicRepository`
  keeps its raw query unfiltered by duration (ringtone/notification/alarm and
  `IS_MUSIC` checks stay); screen-level filtering goes only through
  `domain/LibraryFilter.kt`, never MediaStore or composables.
- **Consumers**: `LibraryViewModel` (songs, albums, artists, genres, folders,
  detail lists/albums), `SearchViewModel`, `FavouriteViewModel` (display filtered,
  saved favourite ids untouched), `PlaylistViewModel` (`PlaylistFilterLogic`
  derives visible songs, counts, durations, artwork; saved rows stay intact and
  edit save keeps the full raw item list), `SettingsViewModel`/`SettingsScreen`,
  and `PlaybackController` via `PlayerViewModel`. `QueueFilterLogic` removes
  excluded upcoming queue entries, keeps an excluded currently playing track
  until it finishes and removes it on the next transition; `playQueue`,
  `shuffleAll`, `playNext` and `addToQueue` ignore excluded songs.
- **Verification**: `assembleDebug`, `testDebugUnitTest` (202 tests, 0 failures)
  and `lintDebug` (0 errors) pass on the macOS build host. No device was
  connected: light/dark contrast, slider drag/release feel, process-restart
  persistence, rescan and live queue transitions remain unverified at runtime.

## Gapless, crossfade and gap rules (2026-12-29)

- **Settings rules** (`domain/PlaybackSettings.kt`): crossfade above Off overrides
  gapless (`crossfadeActive`, `gaplessEffective = gapless && !crossfadeActive`).
  The user's gapless choice is kept and returns when crossfade is Off. Both Off
  gives a short gap (`gapEffective`). `SettingsScreen` disables the gapless row
  and shows `settings_gapless_overridden` while crossfade is on.
- **Gapless** (crossfade Off, gapless On): native Media3 playlist gapless only.
  `CrossfadeController` never touches volume, position or the timeline at the
  boundary. Do not arm `pauseAtEndOfMediaItems` or gap logic in this mode.
- **Gap** (crossfade Off, gapless Off): `CrossfadeController` arms
  `pauseAtEndOfMediaItems` when a next transition exists (not repeat-one), then
  resumes after `CrossfadeLogic.GAP_MS` (250 ms). Never mute the start of the
  next song (the old behaviour cut the next track's intro).
- **Crossfade** (`CrossfadeController` rewrite): incoming stays on the session
  player; the outgoing tail is preloaded and aligned muted on `fadePlayer` by
  nudging speed until positions match (15 ms tolerance), then takes over at
  matched position while the session seeks to the incoming item. Both tracks
  ramp on equal-power curves; incoming clock runs only while the session plays.
  No aligned tail falls back to a session tail fade-out + 400 ms quick fade-in
  at the natural boundary (no hard cut). Own handoff seek callbacks are
  consumed; user skip/seek/pause/timeline edits still cancel cleanly.
- **Verification**: `assembleDebug` and `testDebugUnitTest` (220 tests) pass on
  macOS host (JBR 21, `~/Library/Android/sdk`). No device connected: audible
  gapless/gap/crossfade smoothness is unverified at runtime.

## UI patch pass (2026-12-28)

- `StagedSortSheet` (all Library tabs incl. Songs/Albums/Artists/Genres/Files,
  plus Playlists/Favourites/Search) uses `indication = null` on option rows and
  action pills: no ripple, staged background/accent remains the selection cue.
- `LightScreenPalette.cardAccentFill` is `#EBE4DC` (secondary container) for
  album cards; dark theme card surfaces stay unchanged.
- `SearchScreen` switched from hard-coded `StitchPalette` to `screenPalette()`,
  so it follows both light and dark system themes.
- Files (folder) detail header in `LibraryScreen` uses `screenPalette()` text
  colors and leading-aligned title, count and path text.

## Equalizer (2026-12-29, feature/equalizer-audio-engine)

- `domain/EqualizerSettings.kt`: immutable 10-band + bass/width/preamp/limiter
  state, presets (Flat, Warm Studio, Bass Boost, Vocal, Acoustic, Custom),
  normalization/clamping and JSON codec. Persisted in `SortPreferences`
  (`equalizer_settings`), written through a coalesced IO queue.
- `playback/EqualizerDsp.kt` + `EqualizerAudioProcessor.kt`: pure-Kotlin RBJ
  biquad DSP (10 peaking bands Q=1.41, 100 Hz low shelf 0–8 dB, preamp,
  mid/side width 0.5×..1.8× with 20% neutral, 20 ms bypass blend, −1 dBFS
  look-ahead limiter, crossfade ceiling split between the two decks).
  Processor is chained after gain automation per deck in
  `GainRenderersFactory`; `PlaybackEngine` pushes the same settings to both
  decks, so crossfade and gapless inherit the EQ. `CrossfadeController` arms
  the fade window on both decks so their summed output stays within the -1 dBFS
  ceiling during a crossfade.
- `ui/equalizer/EqualizerScreen.kt` + `EqualizerViewModel.kt`: Equalizer Pro
  design screen opened from Settings > Equalizer, colored by `libraryPalette()`.
- Tests: `EqualizerSettingsTest`, `EqualizerDspTest` and
  `EqualizerAudioProcessorTest` cover presets/persistence, rendered DSP,
  limiter, width, crossfade ceiling split and PCM16/float processor paths.
- Verification: `testDebugUnitTest` (296 tests) and `lintDebug` on the WSL
  toolchain; device test via the connected RMX3197 over Windows adb (44.1/48 kHz
  PCM16 playback, three consecutive crossfades across both decks, persistence).

## Parametric EQ UI rework (2026-12-30, `feat/tasks-dec30`)

- `ui/equalizer/ParametricEqSection.kt`: one hoisted `ParametricEditorState`
  (`rememberParametricEditor`) owns selection, live drag filters and the
  pending commit; `EqualizerScreen` holds the fullscreen overlay. In parametric
  mode `ParametricToneSection` (User preamp + shared limiter) replaces the
  graphic tone section, and `OutputDeviceSection` sits below the EQ card.
- Graph (`ParametricResponseGraph`): filter-only response via
  `parametricFiltersResponseDb` (no preamp/headroom, no 2048-grid per point),
  axis labels outside the plot, 20 dp hit radius, grab offset preserved, touch
  slop separates taps from drags, live curve computed off-thread, static curve
  computed synchronously when idle, `try/finally` commits cancelled drags, and
  `roundedFrequency` keeps 0.1 Hz below 1 kHz / 1 Hz at and above it.
- Advanced controls: Add/Reset buttons sit above the filter list (Add disabled
  at 16 with a "Maximum of 16 filters reached" note); per-filter fields apply
  only on the tick button.
- Fullscreen landscape (`ParametricFullScreen`): graph-only overlay with
  `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` and hidden system bars; Add + Reset icon
  buttons top-left, X top-right; tapping a dot opens the anchored
  `FloatingFilterWindow` (Hz/dB/Q sliders, live preview), dragging never opens
  it, tapping empty graph or Back closes the panel first and a second Back
  exits; leaving restores the previous orientation and system bars.
- Performance: live drag previews call `OutputProfileController.previewGlobal`
  which no longer republishes `resolution` (the commit uses `applyGlobal`), so
  the Equalizer screen does not recompose per drag frame.
  `parametricResponsePeakDb` now builds active biquad coefficients once per
  call (instead of per grid point) and `magnitudeDb` uses double-angle
  identities. On the RMX3197 debug build a 1.2 s portrait drag improved from
  4 frames / 90th 150 ms to ~44 frames / 90th ~48-69 ms (~28-36 fps; debug
  Compose build, still not a locked 60 fps).
- Verification on RMX3197 (Android 13, 720x1600, via Windows adb, debug APK
  re-signed with the release key): fullscreen enter/exit via X and Back returns
  to portrait; Add icon 10->16 with extra taps ignored, Reset ->10; floating
  window slider drags changed only filter 5 (6360 Hz, +5.4 dB, Q 0.48) and
  persisted after force-stop; 328 unit tests pass, lint 0 errors.
- Testing gotcha: `adb shell uiautomator dump` while the app is forced
  landscape flips the ColorOS `user_rotation` lock to 1. This is a test-tool
  artifact, not app behaviour; run `adb shell wm user-rotation lock 0` before
  testing fullscreen exit (and avoid dumps between entering and exiting).

## M7 Home + stats (local notes)
- DB v4 adds Phase A library mirror + play stats tables; migrations 1/2/3->4 are explicit and keep legacy favorite/playlist columns.
- DB open is gated by `DatabaseHolder`: pre-migration/downgrade backup in `files/db_backup/`, integrity+legacy-count verification, no destructive fallback.
- `allowBackup=false`; version 2 / 1.1.0.
- Home (For You) is native Compose backed by Room stats/library flows; show-all routes use `HomeListScreen`.
- `PlayTracker` records play events with `min(30s,50%)` threshold and crash-recovery finalize; crossfade/repeat-one guarded against double count.

## Current output card (2026-12-30, `feat/tasks-dec30`)

- `ui/equalizer/OutputDeviceArt.kt`: palette-colored Canvas artwork per output
  category (open earbuds charging case with orbit ring and LED pulse, over-ear
  headphones, speaker, USB DAC, soundbar, driver). Animation is draw-phase only
  (no layout/recomposition per frame).
- `ui/equalizer/OutputDeviceSection.kt`: the hero "Current output" card sits at
  the top of the Equalizer screen, above the mode selector. It shows the device
  name, category, connected pill, battery row or prompt, applied profile +
  identity confidence, route evidence (still never "verified"), the
  editing-target note, Device library / Reset actions, and a folded "Output
  settings" row (four detection toggles + offload note). Response rows use
  `FlowRow` so they wrap at large font scales; artwork shrinks above 1.5x font
  scale. The Device library keeps all existing profile, assignment, import and
  export behaviour under the card.
- **Battery:** `BLUETOOTH_CONNECT` is declared and requested only after a tap on
  "Show battery" for a connected Bluetooth output. The public Android SDK has no
  Bluetooth battery getter; the monitor listens for the system-sent
  `android.bluetooth.device.action.BATTERY_LEVEL_CHANGED` broadcast (raw action
  and extra strings, no hidden API, no reflection) and applies the level only
  when exactly one Bluetooth output is connected. Without a report the card says
  so; wired and USB outputs state that battery is not reported for that type.
  `OutputDeviceState.batteryPercent` and `OutputSnapshot.batteryFor(id)` expose
  it; `OutputDeviceBatteryTest` covers the helper.
- Output selection: `classifyOutputDevice` ignores `TYPE_REMOTE_SUBMIX` (type
  25, a virtual capture mix) and the monitor ignores it in the anticipated set.
  `OutputSnapshot.primary` prefers an anticipated device, then any external
  output (not built-in speaker), then the first connected device. Route
  evidence is still never "verified".

## Audio merge branch (2027-01-01, `merge/audio-best-of-both`)

- Branched from `main` (`4f07440`, PR #54 UI) and ports the proven audio from
  `fix/equalizer-audio-fixes` (`853aa12`) plus PR #54 wiring fixes. Not merged
  to `main`; no PR.
- `playback/EqualizerDsp.kt`: K-weighted BS.1770 loudness preset trim
  (`presetLoudnessGainDb`, cap -6 dB via `capPresetTrimDb`), rate-aware
  `baseCeiling()` (-1 dBFS at 48 kHz, -2.5 dBFS for other stream rates),
  per-filter type-morph crossfade (~20 ms), always-on limiter via
  `effectiveLimiterEnabled()`.
- `domain/EqualizerSettings.kt`: Bass Boost softened to
  `[5.5,5,3.5,2,0,0,0.5,1,1,0.5]`; `SoundIntelligenceSettings.kt`: shared
  `ParametricSettings.PREVIEW_SAMPLE_RATE = 48_000`, `MAX_Q = 30f`.
- `domain/SoundIntelligenceCodec.kt`: `alwaysOnLimiter` (default false),
  `effectiveLimiterEnabled()`, `isBypassTarget()` (A/B stays in DSP; deliberate
  deviation from `853aa12`).
- `ui/equalizer`: restored Parametric Import/Export chips; import/profile
  selection enables the EQ (device-profile auto-resolution keeps the saved
  flag - documented deviation); Presets/Save/Reset switch to Graphic when in
  Parametric; graph plots net response with headroom; always-on limiter row in
  Graphic + Parametric Tone sections; clip wording "Hot signal - limiter
  active".
- Verified on device `6LVGKN75CQKBKVLV`; evidence in
  `C:\Users\srinivas\Desktop\rythm-final\merge-report\` and
  `work\merge_*` in the audit workspace. Full suite: 390 unit tests, lint 0 errors.

## UI fixes: Equalizer cleanup, Settings limiter, tab headers, color startup (2027-01-02)

- **Equalizer** (`ui/equalizer/EqualizerScreen.kt`, `ParametricEqSection.kt`):
  removed the "Hot signal — limiter active" badge (`eq_clipping`) and the
  `ClipMonitor` UI polling (`ClipMonitor` and `EqualizerDsp.presetTrimDb` stay
  for DSP/tests); removed the "Preset gain" label (`eq_preset_gain`). Save and
  Reset flat share `PresetActionPill` (same pill fill/border/padding, 14 dp
  accent icon, Outfit Medium 12 sp, `maxLines = 1`, `softWrap = false`); the
  left title row is weighted so Reset flat never wraps or gets squeezed.
- **Always-on limiter**: removed from both Graphic and Parametric tone sections.
  It now lives in Settings > Audio as a `SettingsToggleRow` labeled "Always-on
  limiter" (`eq_always_on_limiter`, description unchanged). `RythmNavHost`
  passes `equalizerState.alwaysOnLimiter` and forwards changes through
  `EqualizerEvent.AlwaysOnLimiterChanged`, so `EqualizerViewModel` stays the
  single source of truth (immediate DSP apply + coalesced DataStore write) and
  Settings never writes DataStore behind its back. `LimiterRow` dropped its
  unused `titleRes`/`descRes` parameters.
- **Settings Rescan removed**: deleted the Rescan button from
  `LibraryStatusCard`, `SettingsEvent.Rescan`, `SettingsUiState.isRescanning`,
  the `musicRepository.isLoading` collector and the `SettingsViewModel`
  `musicRepository` dependency; MainActivity factory and `settings_rescan`
  string removed.
- **Uniform tab headers**: `LibraryHeader` is now the single tab header for
  Library (via `LibraryTopHeader` with `belowTitle` tabs), Playlists,
  Favourites and Settings. No logo mark; title uses `HomeType.headerTitle`
  (Playfair SemiBold 24 sp / lineHeight 30 sp / -0.25 sp); 20 dp side and top
  padding, 40 dp title row, 16 dp gap, 1 dp `palette.divider`, 40 dp circular
  trailing action (Settings keeps its version pill as trailing). Removed the
  duplicate private `WaveformMark` in `PlaylistScreen`; the shared
  `WaveformMark` stays for the Settings library card and About screen.
- **App color startup flash**: `SortPreferences` mirrors the saved app color
  into `rythm_fast_prefs` (`appColorSnapshot()` / `cacheAppColor()`), updated
  by `saveAppColor` and by the DataStore emission in `MainActivity`.
  `MainActivity` seeds `observeAppColor()` with the synchronous snapshot;
  `RythmColorRevealHost` draws only the neutral background while `appColorId`
  is null (all palettes share the same `#141414`/`#F5F1EB` background) and
  initializes its shown color from the first non-null value, so the default
  Coral palette never paints before a custom color loads. Later color changes
  keep the circular reveal.
- **Verification**: macOS host, JBR 21 + Android SDK `android-37.2`:
  `assembleDebug`, `testDebugUnitTest` (390 tests, 0 failures/errors) and
  `lintDebug` (0 errors; 171 pre-existing warnings, 6 hints) pass. No
  device/emulator available: header spacing, pill layout, Settings toggle,
  and color startup behavior are code-reviewed, not device-verified.
