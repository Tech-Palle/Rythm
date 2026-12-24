# Rythm — real build journal, system design & roadmap status

**Date:** 24 Dec 2026 · **Base:** `main` @ `353c368` (PR #36 merged 22 Dec 2026)
**Companion checklist:** `C:\Users\srinivas\Desktop\Offline_music_player_feature_checklist_phased.csv`
**Model:** inspired by the projected "Offline music player: roadmap and build journal" artifact, but this is an **actual** journal of what was built, the choices made, and the snags hit — not a forecast.

## The short version

- Rythm is a **real daily-driver candidate**: Phase 0 and most of Phase 1 are done — MediaStore scan, Media3 playback service, browse (Songs/Albums/Artists/Genres/Files), search, favourites, playlists, queue with drag reorder, mini player + full player morph, and a finished motion/polish pass (PR #36).
- **35 of 206 non-cut rows are done**, **20 are partial**, **151 are not started**, and **18 are cut/parked**. Phase 2 (look and sound) is ~47% done; Phase 3+ are mostly open.
- **The most important missing foundation is the play log.** Phase 5 stats (17 rows) and Phase 4 "Most played / Play history" cannot be reconstructed later — every play from the first daily-use build must be recorded. This is the #1 architectural gap.
- **The checklist contradicts itself once:** it promises "No internet permission required" while 11 rows need the network. Keep the free app offline; network features belong in a separate build.
- **Deviations from the projected journal that are already locked in:** `minSdk 26` (not 30), no TagLib yet, no Hilt (manual DI), no `MediaLibraryService` (uses `MediaSessionService`), no WorkManager, and stable song identity comes from MediaStore IDs (not a `matchKey`), so playlists/history need relink logic after a rescan.

## Decisions made before and during code

1. **No INTERNET permission, no accounts, no ads, no tracking.** Manifest has only storage/media, foreground-service media playback, and POST_NOTIFICATIONS. One-shot Play Billing (Phase 5) must be checked against the merged manifest before adding it.
2. **Android-only, phones-first.** Handled tablets/foldables/RTL in code (adaptive grids, `supportsRtl="true"`, AutoMirrored icons) but verification is phone-only at 1080×2400 @ 420dpi.
3. **MediaStore is the source of truth for songs.** No `ALL_FILES_ACCESS` (disallowed by Play for media), no own tag reader yet. Files shorter than 30 s are filtered out (skips ringtones/voice notes).
4. **Manual constructor DI (`AppContainer`)** instead of Hilt: one process-lifetime graph, no annotation processing, no KSP friction with AGP 9 built-in Kotlin.
5. **Queue is in-memory + Media3 timeline, not persisted.** Media3 1.11 has no public shuffle-order API, so `PlaybackController` shuffles by rebuilding the queue via `QueueLogic.buildQueue` and stores `QueueSource` alongside it. Persisting queues/position (row 41/43) is still open.
6. **Playlists and favourites in Room (v3, non-destructive migrations)**; sort choices in DataStore. Playlist items store song snapshots so unavailable files can be relinked or displayed gracefully.
7. **Motion tokens in `RythmMotion` / `MotionLogic` / `MotionPolicy`**, pure logic unit-tested without Android types; one shared snackbar host/controller; one shared bottom-inset helper; draw-phase reads for per-frame animation.

## Stack and architecture — actual

| Job | Choice in Rythm | What it gives us | Trade-off |
|---|---|---|---|
| Screens | Kotlin + Jetpack Compose + Material 3, `minSdk 26`, `targetSdk 37` | Fast UI iteration, adaptive layouts | Compose recursion + nested-scroll complexity |
| Playback | Media3 `ExoPlayer` inside `MediaSessionService`, `PlaybackController` wrapper | Gapless, notification/lock-screen controls, audio focus, becoming-noisy | No `MediaLibraryService` browse tree → Android Auto needs work |
| Library data | `MediaStoreMusicRepository` + debounced `ContentObserver` | No storage permission on Android 11+, auto-refresh | No ID3/lyrics reading; no user folder picker |
| Local state | Room v3 (`favorite`, `playlist`, `playlist_item`), DataStore (`SortPreferences`) | Live `Flow` queries, migrations | No `Track` table → no `matchKey`, no play log |
| DI | `AppContainer` (manual) | Simple, testable, no KSP/Hilt issues | No compile-time graph validation |
| Art | Coil + `PlayerArtworkColors` / `PlayerColorLogic` (128 px, cached, ≥4.5:1 contrast) | Artwork-tinted backdrop with theme fallback | Extra palette pipeline to maintain |
| Navigation | Single-activity `RythmNavHost`, `NavHost` + custom `GlassBottomNav` | One host nested-scroll channel for hide-on-scroll/overscroll | Manual route/back handling; predictive back disabled |
| Testing | 145 JVM unit tests (pure logic) + GitHub Actions CI | Fast, device-free verification | No device/instrumentation suite; UI proof is manual UI dumps |

## Phases and build order — actual status

| Phase | Rows | Done | Partial | Open | Cut | Gate |
|---|---:|---:|---:|---:|---:|---|
| 0 Foundations | 7 | 4 | 3 | 0 | 0 | Privacy rules locked; accessibility audit still open |
| 1 Daily driver | 36 | 21 | 6 | 9 | 0 | **Mostly passed** — old player can be replaced except for resume/play log |
| 2 Signature look and sound | 15 | 5 | 2 | 8 | 0 | Partial — themes/gestures/reduced motion done; EQ/preamp/widgets open |
| 3 Public launch | 23 | 2 | 4 | 17 | 0 | **Not passed** — lyrics, M3U, backup, tree view missing |
| 4 Finish the free app | 26 | 1 | 4 | 21 | 0 | Open |
| 5 Pro | 47 | 2 | 1 | 44 | 0 | Open (Billing not started) |
| Later | 52 | 0 | 0 | 52 | 0 | Parked |
| Cut | 18 | – | – | – | 18 | Parked deliberately |

Hours in the CSV (S 1.5 / M 6 / L 20 / XL 60) put remaining non-cut work at roughly **1,500+ hours**, dominated by `Later` (~700 h) and `Pro` (~290 h). The free launch (Phases 2–3 remaining) is roughly **130 h**.

## Build journal — actual, chronological

### Phase 0–1: foundations to daily driver (13–16 Dec 2026)
- Set up Compose + Material 3 + Media3 + Room + DataStore on AGP 9.5.3 / Gradle 9.6.0 / Kotlin 2.5.0.
- **Snag:** AGP 9 built-in Kotlin rejects `org.jetbrains.kotlin.android` and `android.builtInKotlin=false`. Kept `org.jetbrains.kotlin.plugin.compose` + KSP.
- **Snag:** Room + `@Parcelize` fails KSP under built-in Kotlin (google/ksp#3053). All entities are plain data classes.
- Built MediaStore scan with a 30 s duration filter, debounced `ContentObserver`, natural-sort/grouping (`LibraryText`), folder grouping (`FolderLogic`), and `MediaSessionService` playback (`AudioAttributes` with focus + becoming-noisy).
- **Snag:** Android 14 crashed instantly until `FOREGROUND_SERVICE_MEDIA_PLAYBACK` and `foregroundServiceType="mediaPlayback"` were declared.
- Built songs/albums/artists/genres/folders browse, search, favourites, playlists, queue (`UpNextLogic`, `QueueLogic`), mini player and the mini→full morph (`PlayerGeometry` / `PlayerMorphState`).
- **Decision:** `enableOnBackInvokedCallback="false"` in the manifest — predictive back is explicitly opted out pending a device pass.

### Phase 2 look and sound + Up Next polish (16–18 Dec 2026)
- Stitch-inspired design tokens, artwork-derived palette (`PlayerColorLogic`), custom seek bar, action row, sleep-timer dial sheet.
- Dedicated `EditPlaylistScreen`, Room v3 migration, Up Next drag reorder with `UpNextReorderLogic`, dominant-axis handle gesture, auto-scroll, lift feedback.
- **Snag:** first `UpNextSheet` used per-row drag state and divided offset by row height (ignoring the 8dp gap), causing drift. Fixed with one shared controller, measured row+gap stride, and neighbour displacement.
- **Snag:** bottom nav tap on the start destination failed silently because `popUpTo(startDestination) + restoreState` on a never-saved entry is a no-op. Extracted `resolveTabNavigation()` → `POP_TO_START` uses `popBackStack(startRoute, false)`.

### Library completion (19–20 Dec 2026)
- Adaptive grids (`ScreenBreakpoints`), landscape player geometry, `LibraryText` natural grouping/compilation merge, `RythmScreenScaffold` with one status-bar inset consumption.
- **Snag:** Favourites nested a default `Scaffold` inside the nav host's padded container → double top inset. Zeroed its insets and introduced the shared scaffold.

### Motion pass — PR #35 (21 Dec 2026)
- Read-only audit → `docs/MOTION_AUDIT.md`; implemented `RythmMotion`, `MotionLogic`, `SlidingCapsuleTabs`, `StagedSortSheet`, `DetailTopBar`, `HideOnScrollController`, `LocalAddToQueue`.
- **Decision:** custom `LargeTitleHeader` rather than `LargeFlexibleTopAppBar`, so the capsule row and hide-on-scroll share ONE host nested-scroll channel (no double-consume).
- **Snag:** `BottomRevealOverscroll : OverscrollEffect` was prototyped then removed because the pinned Compose foundation node API could not be compile-verified locally at the time → nested-scroll fallback kept.

### Motion finish pass — PR #36 (21–22 Dec 2026, merged as `353c368`)
- Re-read the audit, then finished code in batches: shared `RythmSnackbarController` (immediate replace, fixed ~4 s, Undo commits on dismiss, polite live region), `listBottomPadding()`, `AddToPlaylistSheet`, album play buttons, pull-down hero zoom, one `chromeFraction` for nav+mini, centred detail/folder/playlist heroes, sliding Now Playing artwork swipe, Favourites/Artist/Genre spacing fixes.
- **Runtime crash found on emulator:** `play_album_name = "Play %1"` threw `UnknownFormatConversionException` on Library first draw (PowerShell had eaten `$s` in an earlier string write). Fixed to `Play %1$s`; audited all `%` format strings.
- **Snackbar bug found on emulator:** controllers created outside `LocalSnackbarHostState`'s provider silently used a different, undisplayed host. Bound to the concrete `SnackbarHostState` in NavHost and MainActivity.
- **Spacing bug found on emulator:** `StitchAlbumCardsRow` and `StitchArtistChipRow` carried `listBottomPadding()` (~170dp) even though they are mid-page, creating huge gaps before "Songs" on Artist/Genre detail. Removed the inset from horizontal rows; measured before/after with UI dumps (`43-artist-detail.xml`, `44-genre-detail.xml`).
- **Emulator/tooling snags:** WSL-side adb server stole the device from Windows adb (`pkill adb` in WSL); `rythm_final` AVD userdata corrupted after repeated SIGSEGV (fresh `rythm_live` created); CRLF shebang broke `./gradlew` under WSL (invoked `org.gradle.wrapper.GradleWrapperMain` directly); Scheduled Task / job-object teardown killed detached emulator children (reverted to simple headless launch + scrcpy).
- **CI:** 145 unit tests, 0 failures; lint 0 errors; signed release verified (CN=Rythm); PR #36 merged without merge conflicts.

### Post-merge state (24 Dec 2026)
- `main` synced to `origin/main` (`353c368`); `feat/ui-motion-finish` deleted locally and on origin. Only `main` remains.
- Delivery bundle: `C:\Users\srinivas\Desktop\rythm-final\motion-pass\` (debug APK, origin/main baseline APK, signed release APK, SHA256SUMS, UI dumps/screenshots, jank dumps, `MOTION_AUDIT.md`, `REPORT.txt`).

## Tick the already completed features

`[x]` done · `[~]` partial / in code but not fully verified · `[ ]` not started · `[-]` cut or parked.
Status is evidence-based: `[x]` means implemented in code (and where noted, verified on emulator/CI), not that every acceptance criterion has a device measurement.

| # | Phase | Step | Category | Feature | Effort | Status |
|---:|---|---|---|---|---|---|
| 1 | 0 Foundations | 0 Rules from day one | UI & Experience | Accessibility (TalkBack / large text / high contrast) | M | [~] |
| 2 | 0 Foundations | 0 Rules from day one | Privacy & Philosophy | No internet permission required | S | [x] |
| 3 | 0 Foundations | 0 Rules from day one | Privacy & Philosophy | No account required | S | [x] |
| 4 | 0 Foundations | 0 Rules from day one | Privacy & Philosophy | No ads / no tracking | S | [x] |
| 5 | 0 Foundations | 0 Rules from day one | Privacy & Philosophy | Local-only data storage | S | [x] |
| 6 | 0 Foundations | 0 Rules from day one | Accessibility & Polish | Full TalkBack / VoiceOver support | S | [~] |
| 7 | 0 Foundations | 0 Rules from day one | Accessibility & Polish | Large text / dynamic type | S | [~] |
| 8 | 1 Daily driver | 1.1 Scan and database | Library | Automatic library scan | M | [x] |
| 9 | 1 Daily driver | 1.1 Scan and database | Library | Choose folders to scan | S | [ ] |
| 10 | 1 Daily driver | 1.1 Scan and database | Library | Exclude folders | S | [~] |
| 11 | 1 Daily driver | 1.1 Scan and database | Library | Ignore short clips | S | [x] |
| 12 | 1 Daily driver | 1.1 Scan and database | Library | SD card support | S | [~] |
| 13 | 1 Daily driver | 1.1 Scan and database | Library | Auto refresh | M | [x] |
| 14 | 1 Daily driver | 1.1 Scan and database | Library | Manual rescan | S | [x] |
| 15 | 1 Daily driver | 1.1 Scan and database | Library | Own tag reader | M | [ ] |
| 16 | 1 Daily driver | 1.1 Scan and database | Library | Large library speed | M | [~] |
| 17 | 1 Daily driver | 1.1 Scan and database | Library | Duplicate prevention | S | [x] |
| 18 | 1 Daily driver | 1.1 Scan and database | Library | Clean up missing files | S | [~] |
| 19 | 1 Daily driver | 1.2 Playback service | Playback | Play, pause, skip, seek | S | [x] |
| 20 | 1 Daily driver | 1.2 Playback service | Playback | Gapless playback | S | [~] |
| 21 | 1 Daily driver | 1.2 Playback service | Playback | Audio focus and ducking | S | [x] |
| 22 | 1 Daily driver | 1.2 Playback service | Playback | Pause when unplugged | S | [x] |
| 23 | 1 Daily driver | 1.2 Playback service | Formats | Gapless-aware formats | S | [ ] |
| 24 | 1 Daily driver | 1.2 Playback service | UI & Experience | Lock screen and notification controls | S | [x] |
| 25 | 1 Daily driver | 1.3 Browse screens | Browse | Songs, albums, artists, genres | M | [x] |
| 26 | 1 Daily driver | 1.3 Browse screens | Browse | Album artist view | S | [~] |
| 27 | 1 Daily driver | 1.3 Browse screens | Browse | Folder view, flat | S | [x] |
| 28 | 1 Daily driver | 1.3 Browse screens | Browse | Recently added | S | [ ] |
| 29 | 1 Daily driver | 1.3 Browse screens | Browse | Disc numbers | S | [ ] |
| 30 | 1 Daily driver | 1.3 Browse screens | Browse | Sort options | S | [x] |
| 31 | 1 Daily driver | 1.4 Queue and player screens | Playback | Rewind and forward buttons | S | [ ] |
| 32 | 1 Daily driver | 1.4 Queue and player screens | Playback | Shuffle modes | S | [x] |
| 33 | 1 Daily driver | 1.4 Queue and player screens | Playback | Repeat modes | S | [x] |
| 34 | 1 Daily driver | 1.4 Queue and player screens | Playback | Queue reordering and editing | M | [x] |
| 35 | 1 Daily driver | 1.4 Queue and player screens | Playback | Play next / Add to queue | S | [x] |
| 36 | 1 Daily driver | 1.4 Queue and player screens | UI & Experience | Mini player / now-playing bar | S | [x] |
| 37 | 1 Daily driver | 1.4 Queue and player screens | UI & Experience | Full-screen now playing | M | [x] |
| 38 | 1 Daily driver | 1.5 Search, playlists, favourites | Browse | Favourites / Liked songs | S | [x] |
| 39 | 1 Daily driver | 1.5 Search, playlists, favourites | Search | Full library search | M | [x] |
| 40 | 1 Daily driver | 1.5 Search, playlists, favourites | Playlists | Create and edit playlists | M | [x] |
| 41 | 1 Daily driver | 1.6 Play log and resume | Playback | Resume last position | S | [ ] |
| 42 | 1 Daily driver | 1.6 Play log and resume | Stats & Analytics (Wrapped-style) | Play count and skip tracking | M | [ ] |
| 43 | 1 Daily driver | 1.6 Play log and resume | Miscellaneous / Quality of Life | Crash-safe resume | M | [ ] |
| 44 | 2 Signature look and sound | 2.1 Look and feel | Browse | Grid and list layouts | S | [x] |
| 45 | 2 Signature look and sound | 2.1 Look and feel | Browse | A-Z fast scroller | M | [ ] |
| 46 | 2 Signature look and sound | 2.1 Look and feel | Browse | Reorder or hide tabs | S | [ ] |
| 47 | 2 Signature look and sound | 2.1 Look and feel | Browse | Tab bar top or bottom | S | [x] |
| 48 | 2 Signature look and sound | 2.1 Look and feel | Browse | Home screen shortcuts | S | [ ] |
| 49 | 2 Signature look and sound | 2.1 Look and feel | UI & Experience | Themes (light / dark / AMOLED pure black) | M | [~] |
| 50 | 2 Signature look and sound | 2.1 Look and feel | UI & Experience | Material You / dynamic colors from art | S | [x] |
| 51 | 2 Signature look and sound | 2.1 Look and feel | UI & Experience | Customizable widgets | L | [ ] |
| 52 | 2 Signature look and sound | 2.1 Look and feel | UI & Experience | Gestures | M | [x] |
| 53 | 2 Signature look and sound | 2.1 Look and feel | Accessibility & Polish | Reduced motion option | S | [x] |
| 54 | 2 Signature look and sound | 2.2 Sound | Audio & EQ | Graphic equalizer | L | [ ] |
| 55 | 2 Signature look and sound | 2.2 Sound | Audio & EQ | Bass boost / virtualizer / reverb | S | [ ] |
| 56 | 2 Signature look and sound | 2.2 Sound | Audio & EQ | Preamp / volume normalization | S | [ ] |
| 57 | 2 Signature look and sound | 2.2 Sound | Audio & EQ | Hi-Res and high sample-rate support | M | [ ] |
| 58 | 2 Signature look and sound | 2.2 Sound | Formats | Wide format support | M | [~] |
| 59 | 3 Public launch | 3.1 Expected on day one | Library | Open audio from other apps | S | [ ] |
| 60 | 3 Public launch | 3.1 Expected on day one | Library | Library backup and restore | M | [ ] |
| 61 | 3 Public launch | 3.1 Expected on day one | Browse | Folder view, tree | M | [~] |
| 62 | 3 Public launch | 3.1 Expected on day one | Playback | Playback speed | S | [ ] |
| 63 | 3 Public launch | 3.1 Expected on day one | Playback | Pitch control | S | [ ] |
| 64 | 3 Public launch | 3.1 Expected on day one | Playback | Precise seeking | S | [x] |
| 65 | 3 Public launch | 3.1 Expected on day one | Playback | Stop after this song | S | [~] |
| 66 | 3 Public launch | 3.1 Expected on day one | Playback | Sleep timer | S | [x] |
| 67 | 3 Public launch | 3.1 Expected on day one | Playback | Keep screen on | S | [ ] |
| 68 | 3 Public launch | 3.1 Expected on day one | Formats | Embedded and external lyrics formats | M | [ ] |
| 69 | 3 Public launch | 3.1 Expected on day one | Lyrics | Synced lyrics display | M | [ ] |
| 70 | 3 Public launch | 3.1 Expected on day one | Lyrics | Embedded lyrics reading | S | [ ] |
| 71 | 3 Public launch | 3.1 Expected on day one | Lyrics | LRC / external lyrics files | S | [ ] |
| 72 | 3 Public launch | 3.1 Expected on day one | Playlists | M3U / M3U8 / PLS import and export | M | [ ] |
| 73 | 3 Public launch | 3.1 Expected on day one | Playlists | Collaborative or shared playlists (local export) | S | [ ] |
| 74 | 3 Public launch | 3.1 Expected on day one | Social / Sharing (local-first) | Share playlist as file | S | [ ] |
| 75 | 3 Public launch | 3.1 Expected on day one | Miscellaneous / Quality of Life | Backup settings separately | S | [ ] |
| 76 | 3 Public launch | 3.1 Expected on day one | Miscellaneous / Quality of Life | Import settings from another device | S | [ ] |
| 77 | 3 Public launch | 3.2 Release readiness | UI & Experience | Landscape and tablet layouts | M | [~] |
| 78 | 3 Public launch | 3.2 Release readiness | Accessibility & Polish | High contrast / color blindness modes | M | [ ] |
| 79 | 3 Public launch | 3.2 Release readiness | Miscellaneous / Quality of Life | Battery optimization awareness | S | [ ] |
| 80 | 3 Public launch | 3.2 Release readiness | Miscellaneous / Quality of Life | Multi-language UI | M | [ ] |
| 81 | 3 Public launch | 3.2 Release readiness | Miscellaneous / Quality of Life | RTL language support | S | [~] |
| 82 | 4 Finish the free app | 4.1 Car and Bluetooth | Search | Voice search | S | [ ] |
| 83 | 4 Finish the free app | 4.1 Car and Bluetooth | Playback | Auto-play on Bluetooth connect | M | [ ] |
| 84 | 4 Finish the free app | 4.1 Car and Bluetooth | Integration | Android Auto / CarPlay support | L | [ ] |
| 85 | 4 Finish the free app | 4.2 Organise | Browse | Composer view | S | [ ] |
| 86 | 4 Finish the free app | 4.2 Organise | Browse | Year view | S | [ ] |
| 87 | 4 Finish the free app | 4.2 Organise | Browse | Play history | S | [ ] |
| 88 | 4 Finish the free app | 4.2 Organise | Browse | Most played | S | [ ] |
| 89 | 4 Finish the free app | 4.2 Organise | Browse | Star ratings (1-5) | S | [ ] |
| 90 | 4 Finish the free app | 4.2 Organise | Browse | Compilations / Various Artists handling | S | [~] |
| 91 | 4 Finish the free app | 4.2 Organise | Browse | Smart collections / auto playlists | M | [ ] |
| 92 | 4 Finish the free app | 4.2 Organise | Search | Search every tag and file name | S | [~] |
| 93 | 4 Finish the free app | 4.2 Organise | Search | Search by year, label or comment | S | [ ] |
| 94 | 4 Finish the free app | 4.2 Organise | Search | Search history | S | [ ] |
| 95 | 4 Finish the free app | 4.2 Organise | Search | Filters | M | [ ] |
| 96 | 4 Finish the free app | 4.2 Organise | Playback | Multiple queues | M | [ ] |
| 97 | 4 Finish the free app | 4.2 Organise | Playlists | Smart / dynamic playlists | M | [ ] |
| 98 | 4 Finish the free app | 4.2 Organise | Playlists | Playlist cover art and description | S | [x] |
| 99 | 4 Finish the free app | 4.3 Tags and art | Tagging & Metadata | Built-in tag editor | L | [ ] |
| 100 | 4 Finish the free app | 4.3 Tags and art | Tagging & Metadata | Album art management | M | [~] |
| 101 | 4 Finish the free app | 4.4 Playback extras | Browse | Bookmarks | S | [ ] |
| 102 | 4 Finish the free app | 4.4 Playback extras | Search | Search inside lyrics | S | [ ] |
| 103 | 4 Finish the free app | 4.4 Playback extras | Playback | Fade on play and pause | S | [~] |
| 104 | 4 Finish the free app | 4.4 Playback extras | Playback | A-B repeat | S | [ ] |
| 105 | 4 Finish the free app | 4.4 Playback extras | Playback | Remember place in long tracks | S | [ ] |
| 106 | 4 Finish the free app | 4.4 Playback extras | Lyrics | Lyrics search across library | S | [ ] |
| 107 | 4 Finish the free app | 4.4 Playback extras | Integration | Headset button customization | M | [ ] |
| 108 | 5 Pro | 5.1 Pro sound | Playback | ReplayGain levelling | M | [ ] |
| 109 | 5 Pro | 5.1 Pro sound | Playback | ReplayGain calculation | L | [ ] |
| 110 | 5 Pro | 5.1 Pro sound | Audio & EQ | Parametric equalizer | M | [ ] |
| 111 | 5 Pro | 5.1 Pro sound | Audio & EQ | Per-output EQ presets | M | [ ] |
| 112 | 5 Pro | 5.1 Pro sound | Audio & EQ | AutoEQ / headphone correction | M | [ ] |
| 113 | 5 Pro | 5.1 Pro sound | Audio & EQ | Crossfeed | M | [ ] |
| 114 | 5 Pro | 5.1 Pro sound | Audio & EQ | Loudness (EBU R128 / LUFS) analysis | M | [ ] |
| 115 | 5 Pro | 5.1 Pro sound | Tagging & Metadata | Write ReplayGain / loudness tags | S | [ ] |
| 116 | 5 Pro | 5.2 Stats | Browse | Most played by week, month, year | S | [ ] |
| 117 | 5 Pro | 5.2 Stats | Browse | On this day / memory play | S | [ ] |
| 118 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Listening statistics / Year in Review | L | [ ] |
| 119 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | All-time listening dashboard | M | [ ] |
| 120 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Monthly / weekly recaps | S | [ ] |
| 121 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Listening streaks and peak hours | S | [ ] |
| 122 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Intro Track / First song of the year | S | [ ] |
| 123 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Top playlists of the period | S | [ ] |
| 124 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Discovery vs loyalty metrics | S | [ ] |
| 125 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Comeback artists | S | [ ] |
| 126 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Shareable highlight reel / cards | M | [ ] |
| 127 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Forgotten favorites / rediscovery | S | [ ] |
| 128 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Detailed per-track listening time | S | [ ] |
| 129 | 5 Pro | 5.2 Stats | Stats & Analytics (Wrapped-style) | Export stats as CSV / JSON | S | [ ] |
| 130 | 5 Pro | 5.2 Stats | Social / Sharing (local-first) | Generate shareable stats cards | S | [ ] |
| 131 | 5 Pro | 5.3 Pro playback | Playback | Crossfade | L | [ ] |
| 132 | 5 Pro | 5.3 Pro playback | Playback | Skip silence | S | [ ] |
| 133 | 5 Pro | 5.3 Pro playback | Playback | Keep playing after queue ends | S | [ ] |
| 134 | 5 Pro | 5.3 Pro playback | Playback | Smart / weighted shuffle | M | [ ] |
| 135 | 5 Pro | 5.3 Pro playback | Playback | Radio from playlist / album / artist | M | [ ] |
| 136 | 5 Pro | 5.3 Pro playback | Miscellaneous / Quality of Life | Custom skip silence thresholds | S | [ ] |
| 137 | 5 Pro | 5.4 Pro library | Library | Library health check | M | [ ] |
| 138 | 5 Pro | 5.4 Pro library | Browse | Split multiple artists and genres | M | [ ] |
| 139 | 5 Pro | 5.4 Pro library | Browse | CUE sheet tracks | L | [ ] |
| 140 | 5 Pro | 5.4 Pro library | Browse | Full artist discography view | S | [ ] |
| 141 | 5 Pro | 5.4 Pro library | Search | Typo and transliteration tolerance | L | [ ] |
| 142 | 5 Pro | 5.4 Pro library | Search | Fuzzy / approximate search | S | [ ] |
| 143 | 5 Pro | 5.4 Pro library | Formats | CUE sheet + single-file albums | S | [ ] |
| 144 | 5 Pro | 5.4 Pro library | Tagging & Metadata | Batch tag editing | M | [ ] |
| 145 | 5 Pro | 5.4 Pro library | Professional / Creator Tools | Export cleaned / tagged files | S | [ ] |
| 146 | 5 Pro | 5.5 Pro visuals | Browse | Custom home page | L | [ ] |
| 147 | 5 Pro | 5.5 Pro visuals | Playback | Waveform seek bar | M | [x] |
| 148 | 5 Pro | 5.5 Pro visuals | Audio & EQ | Spectrum / VU / peak meters | M | [ ] |
| 149 | 5 Pro | 5.5 Pro visuals | Lyrics | Offline lyrics editor | L | [ ] |
| 150 | 5 Pro | 5.5 Pro visuals | Lyrics | Karaoke-style highlighting | M | [ ] |
| 151 | 5 Pro | 5.5 Pro visuals | UI & Experience | Now Playing vinyl / animated art | M | [~] |
| 152 | 5 Pro | 5.5 Pro visuals | UI & Experience | Custom accent colors and fonts | S | [ ] |
| 153 | 5 Pro | 5.5 Pro visuals | UI & Experience | Blur / glassmorphism / modern effects | M | [x] |
| 154 | 5 Pro | 5.5 Pro visuals | Accessibility & Polish | One-handed mode | S | [ ] |
| 155 | Later | Later: network | Library | Network / NAS / SMB / WebDAV shares | XL | [ ] |
| 156 | Later | Later: network | Library | Cloud folder offline cache | XL | [ ] |
| 157 | Later | Later: network | Lyrics | Optional online lyrics fetch | M | [ ] |
| 158 | Later | Later: network | Tagging & Metadata | Auto-tag / fingerprint lookup | L | [ ] |
| 159 | Later | Later: network | Integration | Chromecast / Google Cast | L | [ ] |
| 160 | Later | Later: network | Integration | DLNA / UPnP | XL | [ ] |
| 161 | Later | Later: network | Integration | Last.fm / ListenBrainz scrobbling (optional) | M | [ ] |
| 162 | Later | Later: network | Integration | Desktop companion / remote control | XL | [ ] |
| 163 | Later | Later: audiophile | Audio & EQ | Convolution / room simulation | L | [ ] |
| 164 | Later | Later: audiophile | Audio & EQ | Direct Volume Control (DVC) | L | [ ] |
| 165 | Later | Later: audiophile | Audio & EQ | Bit-perfect / exclusive mode output | L | [ ] |
| 166 | Later | Later: audiophile | Audio & EQ | DSD / DoP / native DSD | XL | [ ] |
| 167 | Later | Later: audiophile | Audio & EQ | Dynamic range (DR) meter | M | [ ] |
| 168 | Later | Later: audiophile | Audio & EQ | True peak / inter-sample peak detection | M | [ ] |
| 169 | Later | Later: audiophile | Integration | USB DAC bit-perfect | S | [ ] |
| 170 | Later | Later: audiophile | Advanced / Pro Tools | Bit-perfect self-test | L | [ ] |
| 171 | Later | Later: audiophile | Advanced / Pro Tools | Audio analysis (fake hi-res detection) | L | [ ] |
| 172 | Later | Later: audiophile | Advanced / Pro Tools | Spectrogram / advanced visual analysis | M | [ ] |
| 173 | Later | Later: audiophile | Advanced / Pro Tools | A/B compare versions of same song | M | [ ] |
| 174 | Later | Later: audiophile | Miscellaneous / Quality of Life | Per-folder EQ or settings | M | [ ] |
| 175 | Later | Later: metadata and creator | Browse | Album merge options | M | [ ] |
| 176 | Later | Later: metadata and creator | Browse | Classical works and movements | M | [ ] |
| 177 | Later | Later: metadata and creator | Browse | Artist pictures and bios | M | [ ] |
| 178 | Later | Later: metadata and creator | Browse | Mood / energy / activity tags | M | [ ] |
| 179 | Later | Later: metadata and creator | Browse | Studio albums only filter | M | [ ] |
| 180 | Later | Later: metadata and creator | Browse | Label / catalog number browse | S | [ ] |
| 181 | Later | Later: metadata and creator | Search | Search by credits (producer, writer, featured) | S | [ ] |
| 182 | Later | Later: metadata and creator | Search | Search by BPM / key | S | [ ] |
| 183 | Later | Later: metadata and creator | Tagging & Metadata | Custom fields / comments | S | [ ] |
| 184 | Later | Later: metadata and creator | Tagging & Metadata | Credits / contributors fields | M | [ ] |
| 185 | Later | Later: metadata and creator | Tagging & Metadata | BPM and musical key tagging | S | [ ] |
| 186 | Later | Later: metadata and creator | Tagging & Metadata | Version / remaster flag | S | [ ] |
| 187 | Later | Later: metadata and creator | Professional / Creator Tools | BPM / key detection and display | L | [ ] |
| 188 | Later | Later: metadata and creator | Professional / Creator Tools | Cue points / hot cues | M | [ ] |
| 189 | Later | Later: metadata and creator | Professional / Creator Tools | Loop sections with quantize | M | [ ] |
| 190 | Later | Later: metadata and creator | Professional / Creator Tools | Credits and rights metadata | S | [ ] |
| 191 | Later | Later: extras | Library | USB and OTG drives | L | [ ] |
| 192 | Later | Later: extras | Library | Multiple libraries | M | [ ] |
| 193 | Later | Later: extras | Library | Import from other players | L | [ ] |
| 194 | Later | Later: extras | Browse | Track notes / personal comments | S | [ ] |
| 195 | Later | Later: extras | Playback | Smart crossfade | L | [ ] |
| 196 | Later | Later: extras | Playback | Start playing on launch | S | [ ] |
| 197 | Later | Later: extras | Playback | Alarm or wake timer | M | [ ] |
| 198 | Later | Later: extras | Playback | Scheduler | M | [ ] |
| 199 | Later | Later: extras | Playback | Crossmix (true mix without fade) | L | [ ] |
| 200 | Later | Later: extras | Playlists | Playlist folders / hierarchy | S | [ ] |
| 201 | Later | Later: extras | Playlists | Collaborative editing notes | S | [ ] |
| 202 | Later | Later: extras | Integration | Wear OS / watch controls | L | [ ] |
| 203 | Later | Later: extras | Stats & Analytics (Wrapped-style) | Listening Age / musical age estimate | S | [ ] |
| 204 | Later | Later: extras | Privacy & Philosophy | Open source option | S | [ ] |
| 205 | Later | Later: extras | Privacy & Philosophy | Optional encrypted backups | M | [ ] |
| 206 | Later | Later: extras | Social / Sharing (local-first) | QR code for playlist / queue | M | [ ] |
|  | Cut | Cut or park | Library | Smart auto-organization | L | [-] |
|  | Cut | Cut or park | Playback | Beat-matched / tempo-aware transitions | XL | [-] |
|  | Cut | Cut or park | Audio & EQ | MQA decoding / rendering | XL | [-] |
|  | Cut | Cut or park | Formats | Stem / multi-track awareness (basic) | L | [-] |
|  | Cut | Cut or park | UI & Experience | Custom skins / layouts | XL | [-] |
|  | Cut | Cut or park | UI & Experience | Always-on display / Always Playing mini | M | [-] |
|  | Cut | Cut or park | Integration | Bluetooth codec awareness | M | [-] |
|  | Cut | Cut or park | Integration | Discord / status sharing (optional) | M | [-] |
|  | Cut | Cut or park | Stats & Analytics (Wrapped-style) | Sound Status / listening persona | S | [-] |
|  | Cut | Cut or park | Stats & Analytics (Wrapped-style) | Listening place / vibe location | M | [-] |
|  | Cut | Cut or park | Stats & Analytics (Wrapped-style) | Your year as a book / story title | M | [-] |
|  | Cut | Cut or park | Advanced / Pro Tools | Plugin / component architecture | XL | [-] |
|  | Cut | Cut or park | Advanced / Pro Tools | VST / AU DSP support | XL | [-] |
|  | Cut | Cut or park | Advanced / Pro Tools | CD ripping and conversion | XL | [-] |
|  | Cut | Cut or park | Advanced / Pro Tools | Device sync with conversion | XL | [-] |
|  | Cut | Cut or park | Professional / Creator Tools | Stem player / multi-track awareness | L | [-] |
|  | Cut | Cut or park | Professional / Creator Tools | Session notes / version history | M | [-] |
|  | Cut | Cut or park | Social / Sharing (local-first) | Listening party (local network) | XL | [-] |

## System design — end to end

```
                MediaStore (audio)            Room v3 (favourites, playlists)
                       |                                  |
                       v                                  v
             MediaStoreMusicRepository         FavouriteRepositoryImpl
             (30s filter, ContentObserver)      PlaylistRepositoryImpl
                       |                                  |
                       +------------ AppContainer ---------+
                       |          (manual DI)              |
                       v                                  v
                  Domain models / QueueLogic / UpNextLogic / SortPreferences
                       |
        +--------------+----------------------+
        |                                     |
        v                                     v
  PlayerViewModel                       LibraryViewModel / SearchViewModel /
  PlaybackController                    FavouriteViewModel / PlaylistViewModel
        |                                     |
        v                                     v
  PlaybackService (MediaSessionService)  RythmNavHost (single activity)
  ExoPlayer + MediaSession                     |
  notification / audio focus                   +--> Library / Playlists / Favourites / Search
                                               +--> Detail screens (shared DetailTopBar + hero)
                                               +--> PlayerSheet (one shared artwork, mini<->full morph)
                                               +--> UpNextSheet / SleepTimerSheet / AddToPlaylistSheet
                                               +--> One host nested-scroll channel:
                                                    hide-on-scroll, bottom overscroll, chromeFraction
                                               +--> RythmSnackbarHost (one host, one controller)
```

**Data flows**
- **Library:** MediaStore query → `Song`/`Album`/`Artist`/`Genre`/`Folder` models → ViewModel state (`StateFlow`) → Compose screens. `LibraryText`/`LibrarySort` do pure natural sorting/grouping; `FolderNavigation` derives breadcrumbs.
- **Playback:** UI emits `PlayerEvent` → `PlayerViewModel` → `PlaybackController` → `PlaybackService`/`ExoPlayer`. `PlayerUiState` + `positionMs` (`StateFlow`) flow back. Shuffle is implemented by rebuilding the Media3 timeline via `QueueLogic.buildQueue`, keeping `QueueEntry.uid` for duplicate-safe highlighting.
- **Motion:** one host nested-scroll connection observes scroll without consuming; `HideOnScrollController` (24/8 dp hysteresis) drives `chromeFraction`, which moves nav+mini together; `listBottomPadding()` keeps list content constant; `BottomOverscroll` is the nested-scroll fallback; `MotionLogic`/`MotionPolicy` hold pure curves and policy.

### Pros
- **Clean offline privacy story:** no INTERNET permission, no accounts, no tracking; all data stays on device.
- **One host for cross-cutting chrome:** bottom nav, mini player, snackbars, hide-on-scroll and overscroll share one owner → no double-consumed nested scroll, no duplicated snackbar styling.
- **Pure-logic core:** 145 JVM tests cover curves, queue semantics, sort metrics, toast policy, menu dismissal and membership without Robolectric or a device.
- **Explicit migrations and snapshot safety:** Room v1→v2→v3 non-destructive; playlist items keep title/artist so missing files remain visible.
- **Continuous signed-release + CI pipeline:** every PR compiles, tests, lints and assembles on GitHub Actions; local WSL toolchain reproduces the same build and signed APK.

### Cons / known weaknesses
- **No play log (`PlayEvent`) or stable `Track` identity.** This is the costliest gap: Phase 5 stats rows (17) and Phase 4 history/most-played cannot be reconstructed after launch. MediaStore IDs change on rescan/move, so a `matchKey`-based table is needed before recording plays.
- **MediaStore-only metadata:** no `.lrc`/`.cue` reading, no embedded lyrics, no tag editing, no folder picker. `.lrc` sidecars may not be readable with audio-only permission (as the projected journal warns).
- **No `MediaLibraryService`:** Android Auto browse tree and voice search require upgrading the service (row 84).
- **Queue/position not persisted:** process death loses queue and resume position (rows 41/43).
- **Motion proof is partial:** pure logic + UI dumps, but no frame-recording jank proof for the swipe, no 2000-file fixture, no TalkBack/font-scale 1.3–2.0/rotation pass. H uses a nested-scroll fallback, not `Modifier.overscroll`.
- **Hard-coded visual polish debt:** some `A▒` / middle-dot separators appear as raw characters in Kotlin strings rather than `strings.xml`; a few deprecated Compose APIs remain.
- **Projected-journal mismatch:** `minSdk 26` (not 30), no TagLib/Hilt/WorkManager/Glance yet; these are deliberate simplicity choices, not oversights, but they bound what can be shipped next.

### Design choices and reasoning
1. **Manual DI over Hilt** — AGP 9 + KSP sensitivity; one `AppContainer` is enough for ~25 ViewModels/repositories and keeps compile times short.
2. **`MediaSessionService` over `MediaLibraryService`** — simplest path to notification/lock-screen/focus; upgrade only when Android Auto is due.
3. **Nested-scroll fallback for H** — the pinned Compose `OverscrollEffect` node API was not verifiable when first attempted; a single non-consuming host connection plus a draw-phase stretch modifier works with the existing nested-scroll stack and keeps CI green. Revisit when row 153+ polish is scheduled.
4. **Draw-phase reads for per-frame motion** — `chromeFraction`, hero pull zoom and artwork swipe translation are read inside `graphicsLayer`/`offset` lambdas so a pull or swipe frame never recomposes the list.
5. **Shared components over per-screen fixes** — `DetailTopBar`, `StitchSongRow`/`SongRowOverflow` (`dismissAnd`), `StagedSortSheet`, `RythmSnackbarController`, `listBottomPadding()`. Every bug fixed in one place fixes all hosts.
6. **No new dependencies in the motion pass** — all work used the existing material/foundation/coil/media3 stack; no permission or network changes.

## Improvements and suggested next steps

**Before the next feature release (highest leverage)**
1. **Add `Track` + `PlayEvent` tables now** (rows 41, 42, 43, 116–130). Store `uri`, `startMs`/`endMs` (CUE-ready), `matchKey`, `startedAt`, `playedMs`, `source`. Use `PlaybackStatsListener` and `countsAsPlay(playedMs, durationMs) = durationMs > 30_000 && playedMs >= minOf(durationMs/2, 240_000L)`. Persist queue + position periodically; hook `onPlaybackResumption`. **Every day without this is permanent data loss for Phase 5.**
2. **Replace raw `A▒` separators with `strings.xml` resources** and fix remaining deprecated Compose calls found by lint. Small hygiene win.
3. **Complete the accessibility gate (rows 1, 6, 7, 78):** full TalkBack pass, 48dp target audit, font scale 1.3/2.0, high-contrast mode. Add Compose semantics tests or a UIAutomator pass.

**Phase 2 completion (~80 h)**
4. **Graphic equalizer + preamp (rows 54–56, 110):** 10-band biquad `AudioProcessor` (RBJ cookbook), per-channel filter state, coefficient ramping to avoid clicks, auto preamp drop by largest boost; unit-test with sine waves. Check hi-res float-output compatibility first (Week 1 experiment in the projected journal).
5. **A–Z fast scroller, tab reorder/hide, home widgets (rows 45, 46, 48, 51)** using Glance.

**Phase 3 launch blockers (~80 h)**
6. **Lyrics (rows 68–71):** embedded ID3/USLT + `.lrc` sidecars; test early whether READ_MEDIA_AUDIO covers `.lrc`, else use a one-time folder picker consent.
7. **M3U/M3U8/PLS import+export, backup/restore, folder tree, playback speed, keep-screen-on (rows 59–67, 72–76).**
8. **Store readiness:** closed test with 12 testers × 14 days, battery-optimisation guidance screen, export-log button (no crash SDK without INTERNET).

**Architecture improvements**
9. **Upgrade to `MediaLibraryService`** for Android Auto (row 84) and expose the browse tree from the existing repository instead of duplicating library logic.
10. **Move H to the pinned `Modifier.overscroll` / `OverscrollEffect` API** once compile-verified against the exact Compose foundation artifact; keep the default top-edge effect and unit-test resistance/cap.
11. **Track-token identity (`matchKey`)** before adding ratings/history so a rescan or moved file keeps its stats; this also unblocks CUE sheets (row 139) and multi-artist tables (row 90).
12. **Add a device/instrumentation test target** for the acceptance criteria that pure JVM tests cannot prove: pinned button bounds, sort-overlay non-intersection, swipe frame continuity, bottom-item reachability, toast parity.

**Checklist cleanup (same merges the projected journal recommends)**
- Merge smart collections (91) with smart playlists (97); CUE sheet tracks (139) with CUE+single-file albums (143); gapless playback (20) with gapless-aware formats (23); lyrics search (102/106) with formats (68–71); typo tolerance (141) with fuzzy search (142); bit-perfect (165) with USB DAC bit-perfect (169); shareable highlight reel (126) with stats cards (130); M3U export (72) with share playlist as file (74) and shared playlists (73); stem awareness with stem player (Cut); credits fields (184/190); accessibility rows (1/6/7/78).
- Split the 11 network rows out of the offline free build into a separate "Online" variant with its own manifest and Pro pitch; keep the 9 Pro rows that actually live in `Later` out of the Pro promise.
- Decide `minSdk 30` before implementing tag editing (row 99) so only one `createWriteRequest` consent flow is needed.
