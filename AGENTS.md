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
- No device is connected. Verification is CI-only; never claim runtime behavior
  was tested on a device.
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

Up Next drag reorder (2026-12-16): `ui/player/UpNextReorderLogic.kt` holds the
pure target/step math; `UpNextSheet.kt` uses one `UpNextReorderController` plus
`UpNextAutoScroll` (dominant-axis handle gesture, measured row+gap stride,
animated neighbour displacement, drop-settle). Rows are keyed by `QueueEntry.uid`.
Reorder motion tokens live in `RythmMotion.kt`. Build environment on the macOS
host used JBR 21 (`~/Library/Java/JavaVirtualMachines/jbr-21.0.11`) and
`ANDROID_HOME=~/Library/Android/sdk`; no device testing was possible.
