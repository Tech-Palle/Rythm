# Progress

Status legend: `[ ]` not started · `[~]` in progress · `[x]` done and verified.

## Milestones

- [~] **M0 Foundation** — scaffold, version catalog, wrapper, `.gitignore`,
  README, AGENTS.md, docs, CI.
  - Acceptance: `./gradlew assembleDebug testDebugUnitTest lintDebug` passes
    locally and in CI; debug APK uploaded as CI artifact.
  - Next step: generate the Gradle wrapper, run the three tasks in WSL, fix any
    version/configuration errors, then commit `feat/m0-foundation` and push.
- [ ] **M1 Library** — permissions, MediaStore reader, four categories, detail screens.
- [ ] **M2 Playback** — service, controller, mini-player, Now Playing, notification, queue.
- [ ] **M3 Favourites** — row / Now Playing / Favourites sync, persisted.
- [ ] **M4 Playlists** — CRUD, undo, multi-select, reorder, play, shuffle, snapshots.
- [ ] **M5 Hardening** — empty/error/loading, a11y, large font, rotation, 10k performance, R8.
- [ ] **M6 Release prep** — AAB, signing docs, assets, `docs/play/`, Play checklist. Stop here.

## Verification log

| What | How | Result |
|---|---|---|
| Toolchain | WSL: Temurin JDK 21, Gradle 9.6.0, Android SDK install | JDK and Gradle verified; SDK install in progress |
| `assembleDebug testDebugUnitTest lintDebug` | local WSL | not yet run |
| CI | GitHub Actions | not yet run |

## Known unverified items

- No device or emulator: library contents, notification controls, headset
  pause, audio focus, process death, and R8 runtime behavior are all unverified.
