# Now Playing DIFF — Cinema portrait pass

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
   HTML list has none of these. Rows are 64dp tall with 8dp horizontal padding.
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

# v2 pass (feat/ui-player-cinema-v2)

Source of truth: `docs/design/screens/now-playing-fullbleed.html` + v2 prompt (HTML/prompt win over old doc).

## Implemented
- Portrait layout refactored to 4 blocks with equal gaps (Header / ArtBlock / Content / Dock) using pure `portraitLayout(...)` (PlayerGeometry.kt). PlayerGeometry and page both use it.
- Expanded portrait art is now a rounded square (24dp corner, 1dp ivory@20 border, Graphite fallback) with side `S=min(screenWidth-40dp,408dp)`, shrunk first (min 180dp) then scroll fallback.
- Full-bleed portrait art rect, portrait fade mask, and top scrim removed. Shared artwork uses square interpolation for both orientations.
- Backdrop is the card surface (always opaque, including collapsed/drag): 48px Coil image upscaled, scale 1.1 alpha 0.8, gradient 35%/55%/95% obsidian. Crossfade 500ms on track change. No-artwork fallback is obsidian + radial coral glow @12%.
- GlassIconButton rectangle artifact fixed (removed shadow; clipped/background/border only). Chevron 24dp, moon uses outlined bedtime 20dp.
- Colors/sizes updated: elapsed/heart/queue icon/sleep dot/active toggles = Primary #FF795B; play fill + played waveform bars = PrimaryContainer #E86A4D; play icon = OnPrimaryContainer #141414. Play ring/border/shadow removed. Shuffle/repeat 44dp circle (48dp hit) icon 20dp. Skip 64dp (compact 56) icon 30dp. Play 80dp (compact 72) icon 36dp.
- Waveform played rule changed to `index < round(progress * 36)`; remaining bars muted@50%.
- Badge line 2 shows queue position (`n of m`). Subtitle shows `Artist · Album` (artist only when album unknown). Dock next line shows `Title · Artist` or `End of queue`.
- Next-track pure function `nextTrackIndex(...)` added with unit tests.
- Portrait swipe restored as neighbour-artwork swipe via `TrackSwipeWindow` in the page art slot (clipped to rounded cover). Shared PlayerSheet artwork fades out during portrait expansion to avoid double-draw.

## Deviations / unverified
- Cover shadow requested as graphicsLayer shadow ~24dp scaled by morph progress was not finalized in code (page already follows morph alpha); visual shadow may differ from 25/50/-12 spec.
- Backdrop "softness equal to a 24dp blur" approximated by 48px Coil request upscaled (no RenderEffect). Gradient matches 35/55/95.
- No real photo-like embedded artwork test data was created on emulator; no emulator screenshots captured in this pass. Mid-drag 25%/60% captures not produced.
- `tools/compare.py` not run (no captured screenshots / environment not verified).
- Font scale 1.3/2.0, TalkBack, and 3x button crops not visually verified.
- Landscape kept on existing path (not Cinema v2 restyle).

## Build
- compileDebugKotlin: BUILD SUCCESSFUL
- testDebugUnitTest: BUILD SUCCESSFUL (75 tests, 0 failures after fixing pageOffsetY double-subtraction in PlayerGeometry)
- assembleDebug: BUILD SUCCESSFUL
- lintDebug: BUILD SUCCESSFUL (0 errors; warnings pre-existing)
