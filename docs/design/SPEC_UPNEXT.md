# Up Next — Stitch design spec

Status: Stage 1 (design/spec only). Code starts only after this file exists.
Scope: the existing `ModalBottomSheet` opened by the Now Playing dock. Portrait only;
landscape is untouched. UI only: no `playback/`, `data/`, `domain/`, ViewModel logic,
`MainActivity` wiring, dependencies or app ID changes.

Source of truth: the Stitch HTML supplied with the task (`up-next.html`). That file is
not present in `docs/design/screens/`; the HTML pasted into the task is authoritative.
1px = 1dp, 1px font = 1sp. The app's existing `CINEMA_PLAYER.md` §3.6 is a
constraint, not the source for this sheet: the owner chose the design's dark palette
(Question 2b).

## Owner answers (locked)

| # | Answer | Effect |
|---|---|---|
| 1a | Keep the existing modal bottom sheet | No full-screen route; keep `ModalBottomSheet` + dock trigger |
| 2b | Switch the sheet to the design's dark palette | Dark sheet/header, ivory text, graphite rows |
| 3b | Replicate back + badge + shuffle header | Back chevron, “Rythm · Offline Queue” pill, shuffle toggle |
| 4b | Show format/bitrate when metadata has it | Quality label from `currentSong` on the Now Playing card only (see limitation) |
| 5a | Match design row geometry | 44dp art, ~72dp minimum row, 36dp handle, duration in subtitle |

## Measured layout

Viewport reference: 448dp wide (`max-w-md`), 884px tall. The app fills the window width;
the sheet is capped at 448dp.

### Page / sheet
- Page/sheet background: `#141414` (obsidian). The HTML sheet body is `#222222`; the app
  uses `#141414` for the sheet so the header glass sits on the same dark as the page, and
  `#222222` for the queue rows.
- Sheet: top corners 24dp; no bottom border in the implementation. The HTML's 1dp
  `#DDD4CA` top border is not drawn (see limitations).
- Padding: 20dp sides, 20dp top, 16dp bottom; 20dp between header, Now Playing card,
  “Up next” heading and list.
- Header: 40dp visual / 48dp hit glass buttons, 20dp icons, 16dp pill radius, 4dp x 16dp
  badge padding, 12/16 w500 ls .25 ivory at 90%.
- Now Playing label: 12/16 w600 coral `#FF795B`.
- Now Playing card: 8dp padding, 12dp radius, `#303030` fill, 1dp `#DDD4CA` border,
  48dp artwork (6dp radius), 8dp gaps, 16/22 w600 title, 12/16 w500 muted/90 subtitle,
  44dp play/pause button (48dp hit), 32dp icon, `#C4482D` fill, white icon, 2dp
  `#C4482D` at 30% ring, press scale 0.95.
- “Up next” heading: 20/26 w600 ivory, 16dp top / 8dp bottom.
- Queue list: 8dp between rows; rows min-height 72dp (HTML content is 60dp: 44dp art +
  16dp padding; owner chose 72dp), 8dp horizontal padding, 16dp radius, `#222222` fill,
  1dp `#DDD4CA` border, hover `#383838`, 100ms ease-out.
- Row: 44dp artwork (6dp radius), 8dp gaps, title 14/18 w600 ivory, subtitle
  12/16 w500 muted/90 ivory, duration appended to the subtitle, 36dp handle (48dp hit)
  with 20dp drag-handle icon at the right.
- Drag tip: 16dp drag-handle icon + 12/16 w500 muted/90 text, centred, 16dp top padding.
  When shuffle is on: “Shuffle is on. Reorder is disabled.”

### Type
- Outfit 400/500/600 for sheet text. Space Mono is not used in the sheet (the design's
  mono is for times; the sheet uses formatted `mm:ss` in Outfit).
- Existing app type scale is reused where possible: `UpNextLabel`, `UpNextHeading`,
  `UpNextTitle`, `UpNextSubtitle`, `UpNextQueueTitle`, `UpNextQueueSubtitle`,
  `UpNextTip` in `CinemaTokens.kt`.

## Colours (all in `ui/theme`)
- Background `#141414`, surface `#222222`, elevated `#303030`, high `#383838`,
  highest `#424242`.
- Border `#DDD4CA`, muted `#B5AFA8` (90% for secondary text), ivory `#F5F1EB`,
  coral `#FF795B`, terracotta `#C4482D`.
- Header glass: graphite at 25% fill, ivory at 20% border, ivory at 22% top highlight.
  The HTML's soft shadow is not reproduced (see limitations).
- Swipe-remove background: coral at 18% (existing app behaviour).
- Play button: terracotta `#C4482D` with a 30% terracotta ring.

## States and behaviour
- Header back: closes the sheet (`onDismiss`), content description “Back to Now Playing”.
- Badge: “Rythm · Offline Queue” (design copy; the app is local/MediaStore-only, so
  “offline queue” is accurate).
- Shuffle: toggles `PlayerEvent.ToggleShuffle`; active state uses slate fill + coral icon.
  When on, drag handles hide and reorder is disabled; the tip changes.
- Now Playing card: shows current title, album/artist + duration, and a quality label
  when `currentSong` has a bitrate and a known MIME type. Play/pause toggles with
  `PlayerEvent.TogglePlayPause`; 48dp hit, 32dp icon, press scale 0.95.
- Queue list: upcoming tracks only, in real playback order. Tap jumps to the track
  (`PlayerEvent.JumpToQueue`). Swipe right-to-left removes with the existing coral
  background (app behaviour; the HTML does not show it). Drag on the handle reorders
  when shuffle is off (`PlayerEvent.MoveQueueItem`); handles are hidden when shuffle is
  on.
- Current track is shown in the Now Playing card, not repeated as a list row. The
  equalizer appears in the card's artwork slot when there is no artwork; when artwork
  exists the card shows the artwork. This keeps the app's current-track/equalizer
  treatment while matching the design's separate Now Playing card.
- Empty: when there are no upcoming tracks, the list shows a music-note placeholder and
  “Nothing up next” (+ “This is the only track in the queue.”). When the queue itself is
  empty, the card shows “Nothing playing” and the list shows “Nothing up next”.
- No artwork: upcoming rows use a music-note placeholder; the current card uses the
  equalizer. No blank/black boxes.
- “Playing from …” is retained as a small muted line under the header (app information
  the HTML does not show).

## 4b limitation (recorded, not silently dropped)
`QueueEntry` carries only `uid`, `songId`, `title`, `artist`, `durationMs` and
`artworkUri`; it does not carry MIME type or bitrate. The hard rules forbid changing
`playback/`/`data/`/`domain/`/ViewModel logic, so per-row quality cannot be added without
that. The implementation derives quality only from `state.currentSong` (a `Song` with
`bitrateKbps`/`mimeType`) on the Now Playing card. If the metadata has no bitrate or a
recognised format, no quality text is shown. This is the conservative option under the
hard rules.

## Accessibility
- Every touch target >= 48dp: header, play/pause and handle are 48dp explicit targets. The HTML's 40dp header, 44dp play and 36dp handle visuals are not used because the 48dp touch-target rule is enforced directly.
- At font scale >= 1.3 the header switches to a two-row layout (nav row + full-width
  badge) so the “Rythm · Offline Queue” pill cannot overflow; below 1.3 it uses the
  design's single centred-row header. The badge ellipsizes if it still cannot fit.
- Content descriptions on every icon; shuffle exposes a state description (on/off);
  the handle's description includes the row title.
- Titles/subtitles use `maxLines` + ellipsis and rows can grow at large font scales; no
  fixed-height text clipping. The header badge ellipsizes if necessary.
- TalkBack order: back, badge (text), shuffle, Now Playing card (title/subtitle, play/pause),
  “Up next”, rows (title/subtitle, reorder handle), drag tip.
- Respect the system “remove animations” setting for press scales; keep the existing
  equalizer/infinite animation behavior.

## Verification plan
Build once after all code: `compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`,
`lintDebug`. If an emulator/ADB is available, capture the sheet with 1/3/30 tracks, an
empty queue, current-row state, font scale 1.3 and 2.0, then restore 1.0, into
`docs/design/screens/impl/`. The vision tool is unavailable in this session, so images
will be labelled “not visually inspected”. If no device is available, skip capture and
say so.

## Known deviations to record in DIFF.md
- The HTML sheet body is `#222222`; the app sheet body is `#141414` with `#222222` rows.
- The HTML row content height is 60dp; the owner chose a 72dp minimum row.
- Header buttons are 40dp visual / 48dp hit, not 40/40; the play button is 44dp visual /
  48dp hit; the handle is 36dp visual / 48dp hit.
- Soft shadows, backdrop blur, the HTML's 48dp page spacer and its full-bleed artwork
  backdrop are not reproduced inside a modal sheet.
- “Playing from …” is retained although the HTML does not show it.
- The current track is a card, not a list row; the equalizer is in the card's artwork
  slot when artwork is missing.
- Per-row quality is not available (see 4b limitation).
- No emulator/visual inspection in this session unless one is available.