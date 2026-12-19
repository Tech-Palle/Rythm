# Now Playing DIFF — Cinema portrait pass

> **Sleep Timer sheet (new design).** `feat/ui-sleep-timer` replaces only the
> Sleep Timer sheet with the Stitch "Now Playing (Sleep Timer)" HTML
> (`rythm_now_playing_sleep_timer/code.html`): dark sheet, circular 2-hour dial,
> 5/10/15/30 presets, Finish/Fade switches, Cancel/Set. See
> `docs/design/SLEEP_TIMER.md`. The note in item 6 below describes the older
> Cinema HTML and no longer applies to the sleep sheet. Everything else on this
> page (portrait layout, waveform, transport, dock, Up Next) is unchanged.

Status: implemented on `feat/ui-player-cinema`, branched from `main` at `dfaf5e6`.
Scope: portrait Now Playing only. Landscape keeps the previous player layout; the light sheet
palette is shared by both orientations.

Sources of truth, in order: `docs/design/CINEMA_PLAYER.md`, then
`docs/design/screens/now-playing-cinema.html` (the HTML wins on a conflict).

## What matches

| Element | Brief / HTML | Implementation |
|---|---|---|
| Palette | fixed Cinema palette, page always dark | `ui/theme/CinemaTokens.kt`; no `MaterialTheme` colours on the portrait page |
| Type | Playfair 28/34 w700 -0.25 (25/31 at <=360), Outfit 14/20, Space Mono 12/16 | `CinemaTokens` styles with the bundled OFL fonts |
| Background | obsidian, blurred art (scale 1.25, alpha .9), gradient 0 / .55 / .90, 112dp top scrim | `CinemaPageBackground` + top scrim in `NowPlayingScreen` |
| Sharp artwork | full-bleed `(0, 0, width, 0.66 * height)`, corner 0, fade 22% -> 66% of screen | `PlayerGeometry` + `Modifier.artFadeMask`; one shared `AsyncImage`, no duplicate |
| Header | 44dp glass buttons (48dp hit), 16dp radius, down/bedtime, two-line pill badge, 8dp coral dot | `CinemaHeader`, `GlassIconButton`, `AudioBadge` |
| Distribution | Header / 310dp spacer (shrink to 96dp) / Content / Dock, SpaceBetween | computed spacer, SpaceBetween; content scrolls when the spacer hits 96dp |
| Track row | 16dp gap, one-line Playfair title, artist subtitle, 48dp favourite | `CinemaContent`, `CinemaFavouriteButton`; marquee + press scale + pop + undo preserved |
| Waveform | 36 bars, 4dp gap, min 2dp, 56dp tall, played terracotta, remaining muted 50%, 48dp bars | `WaveformSeekBar` + deterministic `WaveformShape.forSong` |
| Times | Space Mono 12, leading zero, elapsed left / total right, 8dp gap | `formatClock` + `CinemaTokens.Clock`; buffering spinner preserved |
| Transport | 44dp toggles, 64dp skip, 80dp play + 4dp halo, 40/32dp icons, compact 56/72 + 4dp gap | `CinemaTransportRow`; SpaceBetween normal, centred 4dp gaps when `maxWidth <= 360dp` |
| Dock | 56dp min, 16dp radius, coral queue icon, label + next title / "End of queue", chevron | `CinemaDock`, crossfaded next-title text, tap opens Up Next |
| Sheets | white, 24dp top corners, 24dp padding, light rows, 48dp targets | both `ModalBottomSheet`s restyled; behaviour preserved |
| Swipe | keep `TrackSwipeWindow` behaviour | invisible `ArtworkSwipeArea` over the top 66% of the page |
| Motion | morph unchanged, title 180ms, dock 180ms, play icon 180ms, ring pulse, press .95 | `RythmMotion`; pulses/scales disabled by `rememberAnimationsEnabled()` |

## Deviations and limitations

1. **Contrast fix (intentional).** Elapsed time is coral `#FF795B`, not the HTML terracotta
   `#C4482D`; terracotta on obsidian is about 3.8:1 at 12sp. Recorded here as required.
2. **Blur is approximated.** The blurred background is a 48px Coil request upscaled with
   bilinear filtering, scale 1.25, alpha .9. No `RenderEffect` and no `Modifier.blur`; glass
   `backdrop-filter` (24dp) is not reproduced either, only the translucent fill/border/highlight.
3. **Track swipe shows no neighbour artwork.** The shared sharp artwork is owned by
   `PlayerSheet` and must stay a single image, so the portrait page uses an invisible swipe
   area over the art instead of drawing a neighbouring full-bleed cover. Swipe distance,
   velocity, haptics and wrap rules are unchanged. In the font-scale-2.0 scroll fallback the
   full-screen scroll container sits above that layer, so swiping over the art can be
   unavailable there.
4. **Waveform slider role.** Compose's `Role` has no `Slider` value (the HTML uses
   `role="slider"`). The bar exposes `ProgressBarRangeInfo`, `setProgress`, a content
   description and "seek back/forward 10 seconds" custom actions, which is how the native
   slider is announced. Played/remaining colours change immediately, not with the HTML's
   100ms transition; the 1.12 press lift on the three nearest bars is implemented.
5. **Sheet chrome.** `ModalBottomSheet` supplies the sheet elevation/scrim, so the custom
   `0 -8 28 black@12%` shadow is not drawn. The 1dp `sheetBorder` outline is drawn on the top,
   left and right edges only (custom path), because a normal `border` would close the bottom.
   The close control has a 48dp hit area but a 24dp icon rather than a 36dp visible circle.
6. **Sheets keep app behaviour beyond the HTML.** Sleep Timer keeps 5/10/15/30/45/60, end of
   track, custom minutes and cancel (cancel only when active), in the brief's two-column
   layout; the HTML shows only 15/30/45/Off. Up Next keeps "Playing from...", the current row,
   swipe-to-remove, drag reorder (handles hidden while shuffle is on) and the equalizer; the
   HTML list has none of these. Rows are 60dp tall with 8dp horizontal padding.
7. **Badge line 2** is the real album name, with `unknown_album` ("Unknown album") as a
   fallback. "FLAC"/"96 kHz" are never hardcoded. Both badge lines ellipsize; the pill has no
   fixed width.
8. **Page width.** The HTML caps the player frame at 448px and centres it; the Compose page
   fills the window width (identical on phones, wider on a portrait tablet). The brief's
   full-bleed art rule was followed.
9. **Spacer is computed**, not a literal 310dp block: it absorbs slack, is capped at 310dp and
   shrinks to 96dp; the three SpaceBetween gaps can therefore differ slightly from the 49dp
   reference on very tall screens.
10. **Fonts** are the variable Playfair Display / Outfit files with weights pinned through
    `FontVariation`, and static Space Mono Regular. Licences: `docs/design/FONTS.md`.
11. **Always dark.** `PlayerColorLogic` / `PlayerArtworkColors` are untouched but unused by the
    portrait page; the artwork tint/base-surface path still runs for landscape only.

## Geometry and morph

- Portrait expanded artwork changed from a 340dp square to `(0, 0, rootWidth, 0.66 * rootHeight)`
  with corner 0. Landscape keeps its square cover, insets and 12dp corner.
- `PlayerGeometry.frameAt(progress)` now interpolates the four artwork edges directly in
  portrait. `pageOffsetY` is `art.centerY - expandedArtCentreY`, computed in the same
  coordinate space, so the page content follows the art and lands at zero when expanded.
- The fade mask uses `CompositingStrategy.Offscreen` + `drawWithContent` + a `DstIn` gradient;
  the bottom stop is `1 - morphProgress`, so the collapsed thumbnail is opaque and the full
  cover fades out. All reads are in layout/draw lambdas; no recomposition per drag frame.
- `PlayerSheet` layer order is background -> single shared artwork -> page in portrait, and
  page -> artwork in landscape (preserving the old landscape result). The old portrait
  `ArtworkFrame` shadow/glow and the 36x4 collapse knob are no longer used in portrait.
- `PlayerGeometryTest` now locks 1080x1584 art at 1080x2400, corner 0, zero page offset at full
  expansion, landscape 12dp corner and font-scale independence; 7 geometry tests pass.

## Accessibility

- Every touch target is >= 48dp: header buttons 48, favourite 48, waveform 56, shuffle/repeat
  48, skip 56/64, play 72/80, dock >= 56, sheet close 48, sleep options >= 48.
- Icons carry content descriptions; shuffle/repeat/sleep/favourite expose state descriptions;
  the favourite button has add/remove descriptions plus favourite state.
- Titles/artist use `basicMarquee`; no fixed-height text clipping. At font scale 2.0 the spacer
  shrinks and then the content becomes scrollable. Up Next rows and sleep options use minimum
  heights and grow with the text.
- TalkBack and font scale 2.0 were checked by code review only (no device/emulator in this
  environment); see Verification.

## Verification

- `:app:compileDebugKotlin` passed. The only warning is the pre-existing deprecated
  `rememberSwipeToDismissBoxState(confirmValueChange = ...)` in `UpNextSheet`.
- `:app:testDebugUnitTest` passed: 67 tests, 0 failures (5 new `WaveformShapeTest` cases).
- `:app:assembleDebug` passed; APK at `app/build/outputs/apk/debug/app-debug.apk`.
- `:app:lintDebug` passed with 0 errors; warnings are the project's existing dependency,
  typo, plural and modifier-convention warnings.
- **No emulator, phone or adb was used.** There are no screenshots and no visual overlay
  comparison. The owner installs the APK and sends screenshots; layout/colour match is inferred
  from the measured brief, the HTML values and code review.

---

# cover-backdrop pass (feat/ui-player-cover-backdrop-opencode2)

Source of truth: `docs/design/screens/now-playing-fullbleed.html` (1px = 1dp). Scope limited to (A) backdrop and (B) rounded-square cover + placement.

## Implemented (A - backdrop)
- `CinemaPageBackground` is drawn inside the animated player card in `PlayerSheet` (portrait only), clipped by the sheet; not full-screen.
- Backdrop is fully opaque at every morph progress (no `alpha = progress` wrapper). A small dark overlay is applied only while mini content is visible for readability; it does not make the backdrop transparent.
- 48px upscaled Coil request kept as blur technique; tuned to `scale 1.1`, image alpha `0.8`; vertical obsidian gradient stops `35%` (top) / `55%` (middle) / `95%` (bottom).
- Track change crossfades between two opaque layers (500ms).
- No-artwork fallback: obsidian base + faint radial coral glow (`#FF795B` at 12%).
- Landscape background unchanged.

## Implemented (B - rounded-square cover)
- Removed portrait full-bleed art rect / fade mask / 112dp top scrim from portrait layout path.
- Added pure `cinemaPortraitLayout(rootWidthDp, rootHeightDp, statusTopDp, bottomInsetDp, fontScale)` in `PlayerGeometry.kt` (single source of truth). Returns side S, header/content/dock heights, gap, coverTop, scrollable.
- S rule: `min(screenWidth - 40dp, 408dp)`. Equal gaps: `(rootHeight - header - (S+32) - content - dock) / 3`. coverTop = header + gap + 16.
- Shrinks S by deficit before scroll (min 180dp); falls back to scrollable with gap 0 when still negative.
- `PlayerGeometry` portrait expanded art now uses layout: square side S, left centered, top = coverTop, corner 24dp. `frameAt` uses the same square interpolation for portrait and landscape (including pageOffsetY formula).
- `CinemaNowPlaying` (portrait) uses 4-block Column (header, Spacer(gap), ArtBlock slot S+32, Spacer(gap), content, Spacer(gap), dock) with height/heightIn(min) from the layout function. ArtBlock slot is empty (shared artwork remains the only sharp image).
- Shared artwork (portrait): 24dp corner, 1dp ivory `#F5F1EB` @20% border drawn inside the clip, soft shadow via graphicsLayer (`shadowElevation = 24dp * progress`, ambient/spot 25%) scaled by morph progress; no per-frame recomposition.
- `ArtworkSwipeArea` moved to cover rect (covers cover top/size, centered horizontally) so horizontal swipe still changes track; no neighbour artwork added.

## Tests
- `PlayerGeometryTest` updated for new portrait rect and added layout-function tests (S rule + equal gaps, shrink-before-scroll, scroll fallback).

## Not changed (by scope)
- Colours, sizes, header buttons/icons, title/subtitle, waveform, transport row, dock, sheets, strings, fonts, landscape, playback/data/domain.

## Unverified / notes
- Emulator screenshots were attempted but emulator boot/device availability was unreliable in this environment; see PR comment/build notes for actual capture status.
- Test tracks (for screenshot capture) used generated gradient PNGs embedded as artwork (not real photographs) where capture was possible.
- Visual match to HTML not claimed (no image judgement). Shadow is graphicsLayer elevation approximation (not CSS shadow-2xl exact blur/offset).
- Mid-drag frame capture may be missing if swipe/screencap timing was unreliable.



# Up Next restyle (feat/ui-up-next, polished on feat/rythm-final)

Status: implemented on `feat/rythm-final`, branched from `feat/ui-up-next` after
merging `origin/main`. Source of truth: the Stitch HTML supplied with the task
(`up-next.html`; that file is not present in `docs/design/screens/`). Owner answers
locked: 1a keep the modal sheet, 2b dark palette, 3b replicate back/badge/shuffle,
4b quality when metadata exists, 5a design row geometry, 8a replace/align to the new
design while preserving behaviour.

## What matches
- Dark palette: sheet `#141414`, rows `#222222`, card `#303030`, ivory text,
  `#B5AFA8` muted, coral `#FF795B`, terracotta `#C4482D` play fill/ring.
- Header: back chevron, “Rythm · Offline Queue” pill, shuffle toggle with
  on/off state description.
- Now Playing card: 48dp artwork/equalizer, 16/22 title, album·duration·quality
  subtitle, 48dp play/pause, terracotta fill with a 30% ring.
- Upcoming-only rows: 44dp artwork, 60dp minimum height, 12dp radius, 8dp padding,
  14/18 title, 12/16 “artist · duration” subtitle, 48dp drag handle.
- Drag tip, empty/no-art placeholders, a top grabber, and an idle “Nothing playing”
  card when there is no current track. The HTML’s “Playing from …” line is not shown.
- Preserved behaviours: tap jump, swipe-to-remove, handle drag reorder when shuffle
  is off, shuffle toggle, play/pause, equalizer on the current card.
- Accessibility: 48dp targets, content descriptions (including row titles in the
  reorder label), shuffle state description, two-line ellipsis, and a two-row header
  at fontScale >= 1.3 so the badge cannot overflow.

## Deviations and limitations
1. Sheet body is `#141414`, not the HTML’s `#222222`; `#222222` is used for rows.
   The header glass then sits on the same dark as the page.
2. Row minimum height is 60dp, matching the HTML row content; the earlier 72dp owner
   choice was replaced by the 60dp design geometry in this pass.
3. Header/play/handle are 48dp explicit targets, not the HTML’s 40/44/36dp visuals.
4. Soft shadows, backdrop blur, the HTML’s 48dp page spacer, full-bleed artwork
   backdrop, and a top-only sheet border are not reproduced inside the modal sheet.
5. The current track is a Now Playing card, not a list row; the equalizer sits beside
   the “Now playing” label and fills the card artwork slot when there is no artwork.
   The old non-interactive current row was removed.
6. “Playing from …” is not shown; the sheet starts with a grabber, header, Now Playing
   card, “Up next” heading, rows and drag tip.
7. 4b per-row quality is not available: `QueueEntry` carries no MIME/bitrate, and the
   hard rules forbid changing `playback/`/`data/`/`domain/`/ViewModel logic. Quality
   is derived only from `state.currentSong` (bitrate + MIME) on the Now Playing card.
   If metadata is absent, no quality text is shown.
8. At fontScale >= 1.3 the header uses a two-row layout (nav row + full-width badge);
   below 1.3 it is the design’s single centred row. The badge ellipsizes if needed.
9. The custom grabber and idle card are additions for the empty states; the HTML does
   not show them. When no current track exists, the card shows “Nothing playing” and
   “Start a track to see what is up next.” and omits the play button.
10. No emulator/device was attached, so no screenshots were captured and no visual
   inspection was performed. “Not visually inspected” applies to every visual claim.

## Verification
- `:app:compileDebugKotlin` — BUILD SUCCESSFUL. One warning: the pre-existing
  deprecated `rememberSwipeToDismissBoxState(confirmValueChange = ...)` in
  `UpNextSheet`.
- `:app:testDebugUnitTest` — 78 tests, 0 failures, 0 errors, 0 skipped.
- `:app:assembleDebug` — BUILD SUCCESSFUL; APK at
  `app/build/outputs/apk/debug/app-debug.apk` (27,376,632 bytes).
- `:app:lintDebug` — BUILD SUCCESSFUL, 0 errors (warnings only).
- Build required temporarily normalizing `gradlew` to LF for WSL; the working copy was
  converted for the build. `git status` must be checked before commit so `gradlew` is
  not accidentally included.
- The emulator was attempted again with a fresh AVD (`rythm_final`, API 36, x86_64,
  pixel_7) and `ANDROID_I_WANT_MY_TCG=yes`; it still exits with
  “your 131072x1 screen size is bogus. expect trouble” and `adb` never reports a
  boot-completed device. No device/emulator screenshots were taken.

## Unverified
- Visual match to the Stitch HTML (no image inspection).
- FontScale 2.0 layout on a real device; the two-row header and two-line row text
  are code-reviewed only.
- Gesture routing after the row rewrite (jump/swipe/reorder) is inherited from the
  previous implementation but was not device-tested.
- Per-row quality metadata is absent by design (see 7).
- No screenshots exist for 1/3/30 tracks, empty queue, current row, or font scales.
- The Edit Playlist device flow and the Room v3 migration on an existing install were
  not exercised without a booted emulator.

# Edit Playlist (feat/rythm-final)

Status: implemented on `feat/rythm-final`. Owner answer 6a: a dedicated Edit Playlist
screen, not a quick rename. Source: the design's edit-playlist screen; the app's
existing playlist detail/edit flow and the brief's §0 lift for logic/Room/DataStore.

## What matches
- The playlist detail top bar exposes an Edit action that opens the dedicated screen.
- Cover: current artwork when set, otherwise a 2x2 song collage; a camera overlay opens
  the system photo picker and stores the picked URI.
- Name and optional description fields, track count, and the track list with 40dp art,
  title, artist · duration, a drag handle, and a remove button.
- Save is enabled only when the draft differs from the original name/description/artwork
  URI/ordered item ids; Cancel exits without saving. Delete opens a confirmation
  dialog and deletes the playlist.
- Empty and loading states: the screen waits for the playlist songs before initializing
  the draft; an empty playlist shows an empty state and still allows metadata edits.
- Reorder is a pure `PlaylistEditLogic.move`; remove is `PlaylistEditLogic.remove`;
  dirty detection is `PlaylistEditLogic.canSave`. The screen uses those helpers, so the
  rules are unit-tested.

## Data and migration
- `PlaylistEntity.description` / `Playlist.description` added; Room version 3 with a
  non-destructive `MIGRATION_2_3` adding `description TEXT NOT NULL DEFAULT ''`.
- `PlaylistDao.replaceItems` (clear + insert in one transaction) and `reorder`
  (re-map positions in one transaction); `PlaylistRepository.updateDetails` and
  `replaceItems`; `PlaylistViewModel.SavePlaylist` updates details/artwork/items and
  exits edit mode.
- Schema export for version 3 is committed at
  `app/schemas/com.techpalle.rythm.data.local.RythmDatabase/3.json`.

## Deviations and limitations
1. Drag reorder is step-based on the handle (vertical drag offset / row height), not a
   floating drag proxy with a position overlay; the row jumps by whole steps on release.
2. Removing a track in the editor is immediate and has no editor-local undo; the
   playlist-level delete undo toast is unchanged.
3. The cover uses the system photo picker; there is no in-app camera capture.
4. Landscape and the light theme are deferred by the owner's answers 2/3b; the editor
   uses the app's dark palette.
5. No device/emulator was available, so the drag/remove/delete flow and the Room v3
   migration on an existing install were not exercised. “Not visually inspected”
   applies to the editor layout.

## Verification
- `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug` — BUILD SUCCESSFUL.
- `:app:testDebugUnitTest` — 78 tests, 0 failures, 0 errors, 0 skipped (including the
  3 `PlaylistEditLogicTest` cases: move/remove/dirty detection).
- APK: `app/build/outputs/apk/debug/app-debug.apk` (27,376,632 bytes).
- Lint: 0 errors, warnings only.
- `git ls-files | grep -E '\.(apk|jks|keystore)$|keystore.properties|local.properties'`
  is clean; no APK/keystore is committed.
- Emulator: still blocked (fresh AVD exits with “131072x1 screen size is bogus” under
  TCG), so no device screenshots or migration run.

## Unverified
- Visual match to the design's edit-playlist screen (no image inspection).
- Device interaction, drag stepping, delete confirmation, and the v3 migration.
- Large-font/small-screen layout of the editor (code-reviewed only).

## Library completion pass (`feat/ui-library-complete`, 19 Dec 2026)

### Source-of-truth deviation
- The brief cites `docs/design/final/` and `docs/design/screens/now-playing-fullbleed.html`;
  neither exists in this repo. Landscape values come from
  `docs/design/screens/now-playing-landscape-dark.html` (artwork `ring-1` +
  `shadow-2xl`, right column `max-w-md` = 448dp) and `CINEMA_PLAYER.md`.

### Implemented
| Item | Brief | Implementation |
|---|---|---|
| Landscape cover | side = min(available height − 32dp, 42% safe width) | `PlayerGeometry` now uses exactly this (removed the old 72%-height cap and 72dp floor); pure `LandscapeLayoutTest` at 914×411 and 640×360 |
| Landscape content | max 448dp, vertically centred, dock at bottom of right column | `widthIn(max = 448.dp)` (was 520dp), `CenterVertically`, scrollable right column; dock follows content |
| Landscape cover depth | 24dp rounded square, 1dp border, shadow | border/shadow now applied in both orientations in `PlayerSheet.SharedArtwork` (was portrait-only) |
| Large font in landscape | no clipping at 1.3/2.0 | badge wrapped in a weighted Box; right column always scrollable |
| Sort | stage key/direction, Apply commits, Cancel/back/scrim/swipe discard, 48dp actions, announced selected state, survives rotation | one `StagedSortSheet` + pure `StagedSort`; all four surfaces delegate; `rememberSaveable` primitives |
| Sort container | song-options token everywhere | `StitchBottomSheet` → `screenPalette().surface` (theme-aware) |
| Header spacing | equal status-bar→header distance everywhere | shared `RythmScreenScaffold`/`RythmScreenHeader`, Favourites double inset removed, `HeaderSpacingTest` <=1dp |
| Light theme | Library surfaces follow system | detail Scaffold now `screenPalette().background`; Now Playing stays dark by design |
| Grids | adaptive columns on wide screens | `GridCells.Adaptive(160dp)` + `ScreenBreakpoints` cap/tests |

### Deviations / limitations
- Tappable folder breadcrumbs not wired (pure `FolderNavigation` math + tests only):
  no design token for crumb chips. Folder detail still shows the path as text.
- `SongDetailsSheet` fixed 120dp label width may clip at font scale 2.0; not redesigned.
- Search has no sort UI, so no Apply/Cancel change was needed there.
- Tablet/foldable/watch emulators intentionally not used per owner instruction;
  wide-screen handling is code-level (`GridCells.Adaptive`, content cap) only.
- Header-spacing uiautomator measurement, sort Apply/Cancel recording, theme-switch
  recording, 2,000-file jank and cold-start numbers: status printed in the final
  reply; anything not listed there was NOT measured.

### Verification (final, 19 Dec 2026)
- `:app:compileDebugKotlin` — BUILD SUCCESSFUL (0 errors; pre-existing warnings).
- `:app:testDebugUnitTest` — BUILD SUCCESSFUL, **128 tests, 0 failures, 0 errors**.
- `:app:assembleDebug` — BUILD SUCCESSFUL.
- `:app:lintDebug` — BUILD SUCCESSFUL, **0 errors** (91 warnings, 1 hint; all pre-existing/deprecation).
- `:app:assembleRelease` — BUILD SUCCESSFUL, signed release APK.
- Emulator: headless `rythm_api36`, phone 1080x2400 / 420dpi, `font_scale 1.0`.
  Screenshots in `docs/design/screens/impl/library-pass/` (songs, sort open/staged/
  cancelled/applied, albums, album detail, artists, genres, folders, folder detail,
  favourites, playlists, search, Now Playing portrait + landscape, library landscape,
  light theme, font 2.0). Recordings: `sort-apply-cancel.mp4`, `rotation-theme-switch.mp4`.
- Header spacing (uiautomator bounds, status-bar bottom = 136px): Library header
  "Library" text top = 160px; album detail header title top = 163px; difference
  3px ≈ 1.14dp (the two headers use different font sizes, so glyph tops differ;
  both header containers start at the same 136px + 2dp offset). Strict 1dp glyph
  equality is therefore **not fully measured**; container equality is by construction.
- Sort evidence: staged "Artist" shows the check on Artist while the list behind
  still shows Title order; Cancel restores the original list; Apply (Date added,
  descending) re-orders once. Verified visually in the captures above.
- 2,000-file jank % and cold-start time: **NOT MEASURED** (no 2,000-file fixture
  generated; storage/time budget). Tablet/foldable/watch: intentionally not tested.
