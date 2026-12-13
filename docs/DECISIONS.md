# Decisions

Every non-obvious choice, with the reason. Update as work proceeds.

## Owner decisions (13 Dec 2026, MCQ handoff)

| Decision | Choice | Reason |
|---|---|---|
| `applicationId` | `com.techpalle.rythm` | Confirmed permanent ID before any Play upload. |
| Build environment | WSL2 Ubuntu, repo on Windows drive | Windows Android CLI download and emulator are unsupported; WSL avoids both while keeping the repo shared with other agents. |
| Runtime verification | CI-only for now | No device/emulator available; be honest about what is unverified. |
| Install permissions | User-space only | No sudo or system-wide writes; all tools under `~/tools`. |
| Milestone gates | Autonomous M0-M6 | Report at each milestone; stop only when blocked. |
| Git | Push branches only, no PRs | Owner preference; `main` must still build. |

## Toolchain (re-verified 13 Dec 2026)

| Component | Version | Source / reason |
|---|---|---|
| AGP | 9.5.3 | Latest stable on Google Maven (9.6.x is alpha only). |
| Gradle | 9.6.0 | AGP 9.5 requires 9.6.0+; confirmed distribution exists. |
| JDK | Temurin 21.0.13 LTS | AGP 9 requires 17+; brief recommends 21. Installed in user space. |
| Kotlin (KGP) | 2.5.0 | Latest stable on Maven Central. Declaring the Compose plugin at this version aligns built-in Kotlin (AGP 9.0-9.5 defaults to 2.2.10). |
| KSP | 2.3.15 | Latest published; well above the brief's 2.3.6 minimum. KSP is decoupled from Kotlin from 2.3.0 onward. Revisit if Room KSP breaks. |
| Compose BOM | 2026.12.00 | Latest stable on Google Maven. |
| Media3 | 1.11.1 | Latest stable; 1.12.0 is only rc01. |
| Room | 2.8.5 | Latest stable on Google Maven. |
| Navigation Compose | 2.10.2 | Latest stable on Google Maven. |
| lifecycle | 2.11.1 | Latest stable on Google Maven. |
| activity-compose | 1.13.0 | Latest stable on Google Maven. |
| core-ktx | 1.19.1 | Latest stable on Google Maven. |
| Coil | 2.7.0 | Latest stable on Maven Central. |

## AGP 9 specifics

- Built-in Kotlin replaces `kotlin-android`; no `org.jetbrains.kotlin.android` plugin.
- Compose compiler applied via `org.jetbrains.kotlin.plugin.compose` at the Kotlin version.
- KSP only, no kapt.
- Room entities stay plain data classes to avoid google/ksp#3053.

## Product / architecture

- `compileSdk = 37` with `compileSdkMinor = 2`, `targetSdk = 37`: the latest
  AndroidX artifacts (core 1.19.1, Compose 1.13.1, Navigation 2.10.2,
  lifecycle 2.11.1) declare AAR metadata requiring minor API 37.1+. The brief's
  "compileSdk = latest AGP supports" rule therefore resolves to 37.2, not 36.
  `minSdk` stays 26.

- Single `:app` module for v1; replaceable UI via strict layering.
- `MediaStore.Audio` is the library source; no file crawling, no `INTERNET`.
- Room persists only playlists and favourites; the library is a live in-memory
  `StateFlow` from MediaStore.
- Manual constructor injection via `AppContainer`; no Hilt.
- "Any format" means anything MediaStore indexes and the device can decode;
  the exact list is device-dependent and will be documented honestly in README.

## CI

- Action majors verified against GitHub releases on 13 Dec 2026:
  `actions/checkout@v7`, `actions/setup-java@v6`, `gradle/actions/setup-gradle@v6`,
  `actions/upload-artifact@v7`.

## Post-M1-M6 UI decisions (13 Dec 2026)

- Library search: top bar holds only a search toggle button; when active, an
  `OutlinedTextField` appears in the content area below the tab row. The query
  filters all four categories (songs, albums, artists, genres).
- Library tabs can also be moved by horizontal swipe (right = previous tab,
  left = next tab).
- Playlist rename in the list is a clean edit-icon `IconButton` (content
  description "Rename"); the crude Text-inside-IconButton is gone.
- Playlist detail screen hosts Rename, Sort songs, Remove duplicates and
  Set artwork (system photo picker via `ActivityResultContracts.PickVisualMedia`).
- Playlist songs can be shown as list or grid via a List/Grid toggle in the
  playlist top bar; the detail renders a 3-column grid in grid mode.
- Playlist artwork is persisted: `PlaylistEntity`/domain `Playlist` gained
  `artworkUri: String?`; Room DB version 1→2 with a real
  `MIGRATION_1_2` (`ALTER TABLE playlist ADD COLUMN artworkUri TEXT`).
  No destructive migration.
