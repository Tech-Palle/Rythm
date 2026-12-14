# UI Guide (Phase 1 overhaul)

All screens are stateless (`XScreen(state, onEvent)`); ViewModels own filtering,
sorting and persistence. User-visible strings live in `strings.xml`. Runtime
verification status lives in `docs/PROGRESS.md`; the device checklist is
`docs/MANUAL_TEST.md`.

## Shared components (`ui/components/`)

| Component | What it does |
|---|---|
| `RythmTopBar` | `LargeTopAppBar` with optional search action and extra `actions`. Caller passes `TopAppBarDefaults.exitUntilCollapsedScrollBehavior()`; the scrolling list must carry `nestedScroll(scrollBehavior.nestedScrollConnection)`. |
| `CountActionHeader` | Pinned row under the top bar / tab row: item count (start) + trailing actions (end). |
| `SortMenu` | Sort icon opening a dropdown: one radio option per key, then Ascending/Descending. Caller owns the choice. |
| `SongRow` | The one song row used everywhere (Library tabs + details, Playlists, Favourites, Search). |
| `SongDetailsSheet` | Read-only details in a `ModalBottomSheet`. |
| `SongActionDialogs` | Details sheet + Delete confirmation, driven by host-held selection state. |

### SongRow spec

- Fixed height (64 dp); 52 dp rounded thumbnail (8 dp corners) when artwork exists.
- Line 1: title, one line, ellipsis. Line 2: artist (ellipsizes first), then
  "·", then duration (`m:ss`, `h:mm:ss` over an hour) — duration never truncates.
- Trailing 48 dp overflow (three-dot) menu. No favourite heart, no plus button.
- States: currently playing (primary-colored title), unavailable (dimmed).

Overflow menu order: Play next, Go to album, Go to artist, Add to playlist,
Details, Share, divider, Remove from playlist (playlist detail only), Move
up/down (playlist detail only), Delete.

## Screens

- **Library** — collapsing "Library" bar; search icon opens the search screen.
  Tabs (Songs/Albums/Artists/Genres) with swipe navigation; count header pinned
  under the tab row (Play all / Shuffle all on Songs only, plus sort menu).
  Album/artist/genre detail screens use the same uniform rows.
- **Search** (`ui/search/`) — autofocused query field in the top bar with back
  and clear actions; blank query shows a hint, no-match shows "No results".
  Results grouped Songs/Albums/Artists/Genres; album/artist/genre taps open the
  corresponding Library detail.
- **Playlists** (bottom-bar tab) — collapsing bar (create + list/grid toggle in
  `actions`), list header with count + sort. Detail: count header with
  Play all/Shuffle all, Add-all action, artwork, Rename/Sort songs/Remove
  duplicates/Set artwork in the top bar. List mode uses `SongRow` (resolved live
  song, or dimmed snapshot when unavailable; overflow actions gated off for
  unavailable items); grid mode is unchanged.
- **Favourites** — collapsing bar; header with count, Play all, Shuffle all and
  the sort menu; uniform rows.

## Sorting (persisted per scope in DataStore)

String compares are locale-aware and case-insensitive with deterministic
tie-breakers; direction toggles Ascending/Descending.

| Scope | Keys | Default |
|---|---|---|
| Library · Songs | Title, Artist, Album, Date added, Duration | Title ↑ |
| Library · Albums | Title, Artist, Year, Song count | Title ↑ |
| Library · Artists | Name, Song count, Album count | Name ↑ |
| Library · Genres | Name, Song count | Name ↑ |
| Playlists | Name, Date created, Date updated, Song count | Name ↑ |
| Favourites | Date added, Title, Artist, Album, Duration | Date added ↓ |

Notes: album Year is derived from its songs (latest track year; `Album` has no
year field). Favourites "Date added" is when the song was favourited.

## Details sheet fields

Title, Artist, Album, Genre, Year, Track, Duration, Format (MIME), Bitrate,
Size, Folder, Date added. Unknown values show "Unknown". `Song` carries
`bitrateKbps`, `sizeBytes`, `folder` (folder from `RELATIVE_PATH` on API 29+,
else the `DATA` parent path).

## Share and Delete

- **Share:** `ACTION_SEND` with the MediaStore content URI and a read grant,
  chooser UI (`MainActivity.shareSong`).
- **Delete:** in-app confirmation dialog, then by API level —
  30+: `MediaStore.createDeleteRequest` (system dialog);
  29: direct delete, `RecoverableSecurityException` user-action retry
  (IntentSender extracted reflectively; the return type changed in API 31);
  ≤28: direct delete after runtime `WRITE_EXTERNAL_STORAGE`
  (manifest `maxSdkVersion=28`).
  On success the song is removed from favourites, from every playlist
  (positions reindexed), and from the play queue; the library is rescanned.
- Device-testing rule: only with generated files under `/sdcard/Music`.

## Previews

`SongRow` has previews for short title, very long title, missing artist,
currently playing, unavailable, and large font (`fontScale = 1.4`). `RythmTopBar`,
`CountActionHeader`, `SortMenu` and `SongDetailsSheet` each have a preview.
They compile; they have not been visually checked on a device.

## Player (`ui/player/`)

The collapsed mini card and the expanded Now Playing page are one overlay
(`PlayerSheet`) hosted above the `Scaffold`, not two screens. A single 0..1
progress value drives the morph:

- **Layout** comes from `PlayerGeometry` (pure pixels, unit-tested):
  floating card bounds, expanded artwork slot (portrait: centred above the
  controls; landscape: left of them), interpolated artwork size/corner/
  position, root-sized translated page and content alphas. It reads density,
  font scale, system insets and the measured navigation-bar height.
- **Gesture**: vertical drag anywhere on the card expands/collapses 1:1 with
  the finger; release settles at 35 % or 400 dp/s with the release velocity.
  Tap expands while collapsed; back collapses. Horizontal swipes on the mini
  title or the expanded artwork change track (dominant axis wins).
- **Artwork** is a single `AsyncImage` with a fixed Coil request size, clipped
  and placed by the current frame, so the transition reuses one bitmap.
- **Content**: `MiniPlayerContent` (reserved art slot, swipeable title,
  transport) fades out over the first 12 %; `NowPlayingContent` (top bar,
  title/artist, seek, transport, action row) fades in from 35 % and its empty
  artwork slot is where the shared artwork lands.
- Expanded, the sheet covers the navigation bar; `LocalMiniPlayerInset` is 0
  while expanded, so scrollable screens do not reserve space for a hidden card.
- **Now Playing visual polish (UI-only, `feat/ui-now-playing`)**: art-forward
  background tint derived from the current artwork via Palette (`PlayerColorLogic`
  pure resolver + `PlayerArtworkColors` Coil loader, 128px, Dispatchers.Default,
  per-song LruCache). `resolvePlayerColors` enforces >=4.5:1 text contrast and
  falls back to theme colors when artwork/swatches are missing. Tint crossfades
  (500ms) on track change; no blur/RenderEffect. Play/pause is a larger focal
  `FilledIconButton`; collapse knob and action row (Sleep timer / Up next /
  Favourite) remain. Motion constants live in `ui/theme/RythmMotion.kt`.
- **Seek / action row (fix pass)**: `CustomSeekBar` replaces the M3 Slider. Portrait is
  4dp track / 12dp thumb / 48dp height; landscape is 6dp / 14dp. Dragging updates the
  displayed position and seeks on release, with `ProgressBarRangeInfo` and a content
  description. `ActionRow` uses `PlayerActionButton` vertical in portrait (22dp icon +
  12dp label, 8dp item padding) and horizontal in landscape (20dp icon + label,
  `SpaceBetween`, 12/8dp padding). `ArtworkFrame` adds a 28dp shadow layer behind the
  artwork slot without changing morph geometry. The shared bitmap's own shadow still
  belongs to `PlayerSheet`; see `docs/design/DIFF.md` for the remaining visual diffs.
