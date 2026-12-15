# Rythm Now Playing "Cinema" - implementation brief

Save as `docs/design/CINEMA_PLAYER.md`. This REPLACES the earlier warm Stitch portrait design in `SPEC.md` for the portrait Now Playing page. Source: the Stitch "Now Playing (Cinema)" HTML. All numbers below were measured from its CSS (1px = 1dp, 1px font = 1sp). Do not re-measure by eye; if a number here conflicts with the HTML in `docs/design/screens/now-playing-cinema.html`, the HTML wins, and you note it in `DIFF.md`.

## 0. Working rules
- UI only. Do not touch `playback/`, `data/`, `domain/`, ViewModel logic, `MainActivity` wiring, dependencies, app ID.
- Branch `feat/ui-player-cinema` from `main`. Small commits. Open a PR, do not merge.
- Keep: mini<->full continuous morph, tap/swipe expand and collapse, swipe to change track, marquee on long text, Up Next and Sleep Timer sheets and their behaviour, favourite toggle + undo, buffering indicator, shuffle/repeat logic.
- a11y: every touch target >= 48dp (visual size may be smaller, hit area not), contentDescription on every icon, stateDescription on toggles, no clipping at font scale 2.0, TalkBack works.
- No hex colour outside `ui/theme`. All strings in `strings.xml`.
- Build rule: write all the code first. Then `compileDebugKotlin` once, fix, `testDebugUnitTest`, then `assembleDebug lintDebug` once. Do NOT use an emulator. No phone is attached, so skip all visual capture and say so; the owner installs the APK and sends screenshots.
- Do not run adb. If a command fails twice, stop and report it instead of looping.

## 1. Decisions already made (follow them)
1. The player page is ALWAYS dark, in both system themes. Fixed Cinema palette. The artwork-tint pipeline (PlayerColorLogic / PlayerArtworkColors) is not used by this page; leave the files, do not delete.
2. Collapse is a 44dp glass chevron button at top-left (design). The 36x4 knob is removed from this page. Swipe-down and back still collapse.
3. Sleep Timer = top-right moon button, Favourite = heart beside the title, Up Next = bottom dock. Still exactly three actions. The old 3-button action row is removed from the portrait page.
4. Sleep Timer remaining time is no longer shown on the button. Show a coral 8dp dot (top 8, right 8 of the button) while a timer is running or "end of track" is set, and show the remaining time inside the Sleep Timer sheet.
5. Title is ONE line with the existing marquee (not wrapping).
6. Subtitle line under the title = artist (existing data).
7. Badge text: line 1 string "Rythm Â· Offline Library"; line 2 = album name. Never hardcode "FLAC" or "96 kHz".
8. Waveform is decorative, not real audio analysis: deterministic from the song id. No new data layer.
9. Landscape is NOT part of this pass. Keep the existing landscape layout working exactly as it is. Portrait only uses the new code path.

## 2. Tokens (put in `ui/theme/CinemaTokens.kt`)
Colours: obsidian #141414, graphite #222222, slate #303030, slateHigh #383838, slateHighest #424242, darkBorder #3D3D3D, muted #B5AFA8, ivory #F5F1EB, coral #FF795B, peach #FFAE91, terracotta #C4482D, sheetWhite #FFFFFF, sheetBackground #F5F1EB, sheetSurface #EBE4DC, sheetBorder #DDD4CA, sheetText #141414, sheetMuted #5E5852.
Contrast fix (deviation, record in DIFF.md): the elapsed-time label uses coral #FF795B, not terracotta (terracotta on obsidian is about 3.8:1, below 4.5:1 for 12sp text).
Radii: 12, 16, 20, 24 dp; pill = 9999.
Fonts (OFL, bundle offline in `res/font`, add licence notes to `docs/design/FONTS.md`): Playfair Display variable (wght 600-700) for the title; Outfit variable (400-600) for UI text; Space Mono Regular for times and quality text (tabular).
Type: title Playfair 28/34 w700 ls -0.25. Subtitle Outfit 14/20 w400 ls 0.1, muted. Badge line 1 Outfit 12/16 w500 ls 0.25, ivory at 85%. Badge line 2 Space Mono 12/16 w400 ls 0.2, ivory. Times Space Mono 12/16 w400 ls 0.2, format mm:ss with leading zero (02:14). Dock label Outfit 12/16 w500 ls 0.25, muted. Dock track Outfit 14/18 w600 ls 0.25, ivory, ellipsis.

## 3. Layout, portrait (top to bottom, one full-screen Box then a Column)
Page margin 20dp. Root is edge-to-edge; background layers draw behind the status bar.

### 3.1 Background layers (draw order)
1. obsidian fill.
2. Blurred artwork: same image, fill the screen (Crop), scale 1.25, alpha 0.9, blur 40. Implement the blur by requesting the image at about 48x48 px from Coil and scaling it up with bilinear filtering (works on API 26+, cheap). Optionally also `Modifier.blur(40.dp)` on API 31+ only if it measurably helps. No RenderEffect on lower APIs.
3. Gradient overlay, vertical: transparent at 0%, rgba(20,20,20,0.55) at 55%, rgba(20,20,20,0.90) at 100%.
4. Sharp artwork = the SHARED ARTWORK owned by `PlayerSheet` (see 4). Expanded rect: x 0, y 0, width = full width, height = 0.66 x screen height (about 583dp at 884dp), corner 0, ContentScale.Crop. Vertical fade mask on it: opaque until 1/3 of the rect height, then linear to fully transparent at the bottom of the rect (this equals the design's mask 22% -> 66% of screen height).
5. Top scrim: 112dp tall, rgba(20,20,20,0.65) -> transparent, vertical.
Assumption: the design file I received was cut mid-tag, so the layer order above is inferred. If the HTML shows otherwise, follow the HTML and note it.

### 3.2 Header (row, padding top = status bar inset + 8dp, sides 20dp, space-between, gap 8)
- Left: glass button 44x44 visual (48dp hit area), radius 16, border 1dp ivory@20%, fill graphite@25% (rgba 34,34,34,0.25), top inner highlight 1dp ivory@22%, soft shadow (0 8 24 -6 black@45%). Icon keyboard_arrow_down 24dp ivory. contentDescription "Minimize player".
- Centre badge: pill, padding 4dp x 16dp, same border/fill/shadow, two centred lines (3 above), min width 0, text single line, ellipsis.
- Right: same glass button, icon bedtime 24dp, optional 8dp coral dot top 8 / right 8 when a timer is active. contentDescription "Sleep timer" + stateDescription when active.
Glass blur (backdrop-filter) is NOT reproduced. Use the translucent fills only.

### 3.3 Flexible spacer + vertical distribution
Children of the main Column in order: Header, ArtworkSpacer, Content, Dock, laid out SpaceBetween. ArtworkSpacer preferred height 310dp. If the screen is short, shrink the spacer first, down to a minimum of 96dp; never overlap Content and Dock. At 884dp screen height the three gaps are about 49dp each. At font scale 2.0 verify nothing is clipped; as a last resort make Content scrollable.

### 3.4 Content block (padding start/end 20dp, vertical gap 24dp)
Track row: Row, centre vertical, gap 16dp, min-width 0.
- Left column, weight 1, gap 4dp: title (one line, marquee), subtitle.
- Favourite button right: 48x48, radius 16, border 1dp darkBorder, fill slateHigh@80% (rgba 56,56,56,0.80), icon coral 24dp. Heart filled when favourite, outline otherwise. Press scale 0.95. Keep the existing pop animation, undo, contentDescription and stateDescription.

Waveform seek (replaces the Canvas seek bar visuals; reuse its drag/commit logic, semantics and 1.12 press behaviour if present):
- Height 56dp (hit area >= 48dp), padding 4dp vertical, width = full content width.
- 36 vertical bars, equal widths, gap 4dp, min bar width 2dp, bar width = (width - 35*4)/36, fully rounded ends, vertically centred. Bar height = fraction x 48dp.
- Played bars = terracotta. Remaining bars = muted #B5AFA8 at 50% alpha. A bar is played if its centre x <= progress x width.
- Drag scrubs; commit seek on release (existing `SeekTo`). Semantics: role slider, `progressBarRangeInfo`, contentDescription "Seek track position", and custom accessibility actions to seek back/forward 10 seconds.
- Heights come from `WaveformShape.forSong(songId): List<Float>`: pure, deterministic, 36 values in [0.24, 0.96], light neighbour smoothing, unit tested (same id gives same list, range, size). Also keep the design's reference list as a constant for tests and the future screenshot compare: 24,38,52,34,68,84,48,62,92,74,44,58,80,96,66,42,72,88,54,40,78,94,64,46,82,70,50,86,60,36,68,76,48,56,42,30 (percent).
- Time row below, gap 8dp: elapsed left (coral), total right (muted), Space Mono 12.

Transport row (Row, centre vertical, space-between, gap 8):
- Shuffle: 44x44 visual, 48dp hit area, radius 16, transparent, icon shuffle 24dp muted. When ON: icon coral and fill slate #303030.
- Previous: 64dp circle, fill rgba(66,66,66,0.60), border 1dp rgba(61,61,61,0.60), shadow 0 1 2 black@12%, icon skip_previous FILLED 32dp ivory.
- Play/pause: 80dp circle, fill terracotta, border 1dp rgba(20,20,20,0.20), outer ring 4dp rgba(196,72,45,0.25) outside the circle (total visual 88dp), shadow 0 8 16 black@20%, icon pause/play_arrow FILLED 40dp white. Keep the 180ms icon crossfade and pulse.
- Next: same as Previous, icon skip_next.
- Repeat: same as Shuffle. Off = muted; All = coral + slate fill with repeat icon; One = same with repeat_one icon.
- Compact: if screen width <= 360dp use skip 56dp, play 72dp, gap 4dp. Total width at the normal sizes is 328dp, so confirm it fits at 360 wide with the compact sizes.
- Press scale 0.95 on skip and play.

### 3.5 Bottom dock (padding top 16, sides 20, bottom 24 + navigation bar inset)
Queue trigger: full width, min height 56dp, padding 8dp x 16dp, radius 16, border 1dp darkBorder, fill slateHigh@80%, Row space-between gap 16.
- Left Row, gap 8: icon queue_music 20dp coral; Column: label string "Up next" and the NEXT track title (from the existing queue/playback order, ellipsis). If there is no next track, show the string "End of queue" instead of a title.
- Right: icon expand_less 20dp muted.
- Tap opens the existing Up Next sheet. contentDescription "Open up next queue".

### 3.6 Sheets (restyle only, keep all behaviour)
Both are the existing `ModalBottomSheet`s, forced to the light sheet palette in both themes: container sheetWhite, top corners 24dp, border 1dp sheetBorder (no bottom border), padding 24dp, shadow 0 -8 28 black@12%.
- Header row: title Outfit 16/22 w600 sheetText; close button visual 36dp but hit area 48dp, icon close, sheetMuted.
- Sleep Timer: options in a 2-column grid, gap 8dp, each min height 48dp (design 40, raised for touch target), radius 12, fill sheetBackground, border 1dp sheetBorder, text Outfit 14/18 w600 centred; "Off"/cancel text sheetMuted. Keep ALL existing options (5/10/15/30/45/60, end of track, custom minutes, cancel) and show the remaining time when active.
- Up Next rows: radius 16, padding 8dp, fill sheetBackground, border 1dp sheetBorder, gap 8dp between rows; title 14/18 w600 sheetText; subtitle 12/16 w500 sheetMuted; duration Space Mono 12 sheetMuted. Keep jump, swipe-to-remove, reorder, equalizer indicator on the current row.

## 4. Architecture mapping (what to change where)
- `PlayerGeometry`: expanded art rect becomes (0, 0, rootWidth, 0.66 x rootHeight) with corner 0. `frameAt(progress)` still interpolates continuously from the 44dp mini thumbnail. Update `PlayerGeometryTest` for the new numbers. Explain the change in DIFF.md.
- `PlayerSheet` shared artwork: apply the fade mask with `graphicsLayer(compositingStrategy = Offscreen)` plus `drawWithContent` and a DstIn vertical gradient. The mask's bottom stop alpha = 1 - morphProgress, so the collapsed thumbnail is fully opaque and the full cover fades out. Read progress inside the draw/graphicsLayer lambda so there is NO recomposition per drag frame. Remove the old artwork shadow and glow for this page.
- Do NOT add a second sharp `AsyncImage` in `NowPlayingContent`. The blurred background is a separate low-res request of the same URI (shares the Coil cache); it fades in with page alpha.
- `NowPlayingScreen.kt`: restructure the portrait branch into Header / ArtworkSpacer / Content / Dock. Remove `ArtworkFrame` and the collapse knob from the portrait branch. Landscape branch untouched.
- New files: `ui/player/WaveformSeekBar.kt`, `ui/player/WaveformShape.kt` (+ test), `ui/theme/CinemaTokens.kt`, fonts in `res/font`.
- Track swipe: keep `TrackSwipeWindow` behaviour. Neighbour artworks must use the same full-bleed rect and fade mask. If that cannot be done inside the morph without jank, keep the swipe working with the current artwork dragging and fading, and record the limitation in DIFF.md instead of removing swipe.
- When the page is collapsed, nothing of the new page is visible (existing alpha rules).

## 5. Motion (all interruptible, use `RythmMotion`, add tokens there)
- Morph: unchanged spring; the sharp art fade strength follows progress; the blurred background alpha = progress.
- Track change: blurred background crossfade 500ms; title and subtitle crossfade 180ms.
- Play/pause: icon crossfade 180ms; the outer ring pulses once (scale 1.0 -> 1.08 -> 1.0, spring) on toggle.
- Buttons: press scale 0.95 with a spring; hover not applicable.
- Waveform: played/remaining colour change 100ms ease-out; while the finger is down, bars within 3 positions of the finger scale up to 1.12 vertically with a spring, then settle on release.
- Favourite: keep the existing pop.
- Dock: when the next track changes, crossfade the track text 180ms.
- Respect the system "remove animations" setting (disable pulses and scales, keep crossfades short).

## 6. Done means
Compile, unit tests, `assembleDebug`, `lintDebug` pass. `docs/design/DIFF.md` lists, honestly, every place the implementation differs from this brief and every deviation (contrast fix, 48dp hit areas, one-line title, shrinking spacer, blur approach). State clearly which things were not verified visually. Open the PR and reply with: commit hash, the files changed, build results, the DIFF.md summary. Do not merge.


## v2 (full-bleed / rounded-square pass)
- Source of truth for this pass: `docs/design/screens/now-playing-fullbleed.html` and the v2 prompt. HTML/prompt win over this doc on conflict.
- Portrait art is a rounded square (24dp) on a blurred backdrop card surface (no full-bleed art, no fade mask, no top scrim).
- Backdrop is always opaque (including collapsed/drag): scale 1.1, alpha 0.8, gradient 35/55/95 over obsidian.
- Play button: PrimaryContainer fill, OnPrimaryContainer icon, no ring/border/shadow. Played waveform bars PrimaryContainer.
- Badge line 2 shows queue position (n of m). Next line shows Title · Artist or End of queue.

