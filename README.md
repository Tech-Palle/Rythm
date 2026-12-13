# Rythm

An offline, local-only music player for Android. Rythm reads music already on the
device through `MediaStore` and plays it with Media3. No account, no network,
no analytics, no ads.

> v1 is being built milestone by milestone. See `docs/PROGRESS.md` for status and
> `docs/DECISIONS.md` for the reasoning behind non-obvious choices.

## What v1 will do

- Library: Songs, Albums, Artists, Genres, with detail screens.
- Playback: queue, shuffle, repeat, mini-player, Now Playing, media notification,
  lock-screen controls, headset/Bluetooth buttons, audio focus, pause on unplug.
- Favourites, persisted in Room.
- Playlists: create/rename/delete-with-undo, add/remove/reorder, play/shuffle.

## Formats (honest statement)

Rythm does not decode files itself. It shows any audio that Android's
`MediaStore` indexes and that the device's ExoPlayer can decode. In practice
that usually includes MP3, AAC/M4A, FLAC, OGG/Vorbis, Opus and WAV, but the
exact set **depends on the device and Android version**. An unplayable file is
reported with a snackbar and playback moves on. The final supported list will
be confirmed on a real device and recorded here.

## Requirements

- JDK 21 (AGP 9 requires JDK 17+).
- Android SDK platform 37.2 and build-tools 36.0.0, plus platform-tools.
- Gradle 9.6.0 (provided by the committed wrapper).

## Build and test

The project is developed on Windows with the toolchain installed in WSL2
user space. From a WSL shell at the repository root:

```bash
export JAVA_HOME=$HOME/tools/jdk21
export ANDROID_HOME=$HOME/tools/android-sdk
./gradlew assembleDebug testDebugUnitTest lintDebug
```

Windows PowerShell equivalent (with `local.properties` pointing at the WSL SDK
path, or `ANDROID_HOME` set):

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

CI runs the same three tasks on every push and pull request and uploads the
debug APK as an artifact. **Runtime verification is CI-only until a device is
connected** — see `docs/PROGRESS.md`.

## Architecture

Single `:app` module, strict layering:

```
com.techpalle.rythm
  data/       MediaStore reader, Room (entities/dao), repositories
  domain/     plain models and repository interfaces
  playback/   MediaSessionService, controller wrapper, queue logic
  ui/         theme/, components/, one package per feature
  AppContainer.kt, RythmApp.kt, MainActivity.kt
```

UI screens are stateless `(state, onEvent)` composables backed by ViewModels
exposing `StateFlow`. Data and playback never import UI; UI never calls
MediaStore or Room directly.

## Permissions

`READ_MEDIA_AUDIO` (API 33+) / `READ_EXTERNAL_STORAGE` (maxSdk 32) and
`POST_NOTIFICATIONS` (API 33+). No `INTERNET` permission. No
`MANAGE_EXTERNAL_STORAGE`.

## License

MIT — see `LICENSE`.
