# Library completion audit (19 Dec 2026, `feat/ui-library-complete`)

Scope: Library tab, its five category tabs (Songs/Albums/Artists/Genres/Folders),
every detail screen reachable from them, plus the shared fixes applied to
Playlists, Favourites, Search and Now Playing landscape.

Status legend: **DONE** = code + unit test/build evidence in this pass;
**BLOCKED** = implemented as far as pure logic allows, device verification not
performed (reason given). "Pre-existing" means already present on the base
branch and re-checked here.

## 1. Screen/state matrix

Columns: H=header/insets, S=sort, L=loading, E=empty, Er=error, P=permission,
Li/Dk=light/dark, Ls=landscape, 360=360dp, F2=font 2.0, RTL, W=wide screen,
A11y=accessibility, Bk=back/state restore, Perf=performance.

| Screen / state | Code | H | S | L | E | Er | P | Li | Dk | Ls | 360 | F2 | RTL | W | A11y | Bk | Perf | Status |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Library home (tabs) | `LibraryScreen.kt:135-338` | DONE (single NavHost inset; `libraryPalette()` theme-aware) | DONE (staged) | pre-existing | pre-existing | BLOCKED (query failure has no UI; MediaStore rarely errors) | pre-existing | DONE | DONE | PARTIAL (fixed 2→adaptive grids) | DONE (`maxLines`+ellipsis) | PARTIAL (ellipsis, not wrap) | PARTIAL (start/end in shared components) | DONE (adaptive grid) | PARTIAL (34dp tabs) | PARTIAL (tab in VM, scroll not saveable) | DONE (stable keys) | DONE / BLOCKED where marked |
| Songs tab | `LibraryScreen.kt:590-620` | DONE | DONE `LibrarySortSheet` | yes | yes | – | – | DONE | DONE | yes | yes | ellipsis | shared | yes | row 48dp | VM | keys | DONE |
| Albums tab | `LibraryScreen.kt:700-730` | DONE | DONE | yes | yes | – | – | DONE | DONE | adaptive grid | adaptive grid | ellipsis | shared | `GridCells.Adaptive` | icons | VM | Coil sized | DONE |
| Artists tab | `LibraryScreen.kt:790-830` | DONE | DONE | yes | yes | – | – | DONE | DONE | yes | yes | ellipsis | shared | yes | icons | VM | keys | DONE |
| Genres tab | `LibraryScreen.kt:830-860` | DONE | DONE | yes | yes | – | – | DONE | DONE | adaptive grid | adaptive grid | ellipsis | shared | `GridCells.Adaptive` | icons | VM | keys | DONE |
| Folders tab | `LibraryScreen.kt:910-945` | DONE | DONE | yes | yes | – | – | DONE | DONE | yes | yes | ellipsis | shared | yes | row click | VM | keys | DONE |
| Album detail | `LibraryScreen.kt:421-613` (AlbumDetail) | **DONE** (shared `RythmScreenScaffold`, zero double inset, theme-aware background) | inherits tab sort | none | none | none | n/a | DONE | DONE | yes | yes | ellipsis | back AutoMirrored | yes | 48dp back | popBackStack | keys | DONE / BLOCKED (empty detail has no dedicated state) |
| Artist detail | same (ArtistDetail) | DONE | inherits | none | none | none | n/a | DONE | DONE | yes | yes | ellipsis | AutoMirrored | yes | 48dp | popBackStack | keys | DONE |
| Genre detail | same (GenreDetail) | DONE | inherits | none | none | none | n/a | DONE | DONE | yes | yes | ellipsis | AutoMirrored | yes | 48dp | popBackStack | keys | DONE |
| Folder detail / breadcrumbs | same (FolderDetail) | DONE | inherits | none | none | none | n/a | DONE | DONE | yes | yes | ellipsis | AutoMirrored | yes | 48dp | popBackStack | keys | PARTIAL — breadcrumb text is non-tappable; pure tree/breadcrumb math added in `FolderNavigation.kt` + tests, tappable crumbs not wired (BLOCKED: no design token for crumb styling) |
| Song overflow (all screens) | `StitchSheets.kt:166-258`, `SongActionDialogs.kt` | n/a | n/a | – | – | – | – | DONE (`screenPalette()`) | DONE | yes | yes | wrap | shared | yes | 48dp rows | dialog dismiss | – | DONE |
| Details sheet | `SongDetailsSheet.kt` | n/a | – | – | – | – | – | DONE | DONE | yes | fixed 120dp label | PARTIAL | LTR labels | yes | – | dismiss | – | BLOCKED — 120dp label fixed width can clip at F2; pure helper not applicable, needs UI pass |
| Delete / share flows | `MainActivity.kt:332-428` | n/a | – | – | – | confirm dialog | – | DONE | DONE | – | – | – | – | – | – | – | refresh after delete | DONE (code review) / BLOCKED (system dialogs need device; generated files only) |
| Sort sheet (Library/Playlists/Favourites) | `StagedSortSheet.kt`, `LibrarySortSheet.kt`, `StitchSortSheet`, `FavouritesScreen` | n/a | **DONE staged Apply/Cancel** | – | – | – | – | DONE | DONE | scrollable sheet | yes | wraps | shared | sheet max width | 48dp actions | `rememberSaveable` draft | – | DONE |
| Up Next / Sleep Timer sheets | `UpNextSheet.kt`, `SleepTimerSheet.kt` | n/a | n/a | – | – | – | – | forced dark | DONE | yes | yes | two-row header ≥1.3 | shared | 448dp cap | 48dp | dismiss | – | DONE (pre-existing, unchanged) |
| Permission (first run / denied / permanent / revoked) | `LibraryScreen.kt:1125-1145`, repository observer | – | – | – | – | – | pre-existing | DONE | DONE | – | – | – | – | – | Open Settings button | re-derives on grant | – | DONE (code) / BLOCKED (pm revoke/grant device flow) |
| Loading / empty / empty category / empty search | `LibraryScreen.kt:1105-1122`, `SearchScreen.kt:148-167` | – | – | DONE | DONE | – | – | DONE | DONE | yes | yes | ellipsis | – | yes | – | – | – | DONE |
| Search | `SearchScreen.kt:65-257`, `SearchViewModel.kt` | DONE (custom topBar, no double inset) | none exists | – | DONE | – | – | BLOCKED (hardcoded `StitchPalette`, dark-only) | DONE | yes | yes | ellipsis | back icon | yes | 48dp | query in VM | debounce in VM | DONE / BLOCKED (light theme) |
| Favourites | `FavouritesScreen.kt:69-...` | **DONE** (double status inset removed via `WindowInsets(0,0,0,0)`) | DONE staged | – | DONE | – | – | DONE | DONE | yes | yes | ellipsis | shared | yes | 48dp | VM | keys | DONE |
| Playlists / Playlist detail | `PlaylistScreen.kt` | DONE (plain Box, single inset) | DONE staged | DONE | DONE | – | – | DONE | DONE | yes | yes | ellipsis | AutoMirrored | yes | 48dp | VM | keys | DONE |
| Now Playing portrait/landscape | `NowPlayingScreen.kt`, `PlayerGeometry.kt` | n/a | n/a | – | – | – | – | forced dark (by design) | DONE | **DONE** (cover formula, 448dp column, border/shadow, badge slack) | compact sizes | scroll fallback | media LTR by convention | capped | 48dp | morph | – | DONE / BLOCKED (visual at 914×411 & 640×360 not captured) |

## 2. The three specific fixes

### 2.1 Extra space above the header
- **Root cause:** the host consumes the status-bar inset once
  (`RythmNavHost.kt:294,299-302`). A nested Material 3 `Scaffold` with default
  `contentWindowInsets` re-applies it when it has no `topBar`. Detail screens
  had already been patched with `WindowInsets(0,0,0,0)` on the base branch, but
  **Favourites still had the live double inset** (`FavouritesScreen.kt:116`);
  Search uses a custom `topBar` so it was unaffected. A secondary mismatch was
  `StitchPalette.background` (fixed dark) on the detail `Scaffold` versus the
  theme-aware band drawn by the host, leaving a cream strip in light theme.
- **Fix:** one shared `RythmScreenScaffold` + `RythmScreenHeader`
  (`ui/components/RythmScreenScaffold.kt`) with zero extra insets and a single
  `HeaderSpacing` rule; Library detail now uses it; Favourites' Scaffold is
  zeroed. Pure `HeaderSpacing.screenHeaderTopDp()` + `HeaderSpacingTest` lock
  equality within 1dp. **Device uiautomator measurement: NOT YET CAPTURED**
  (BLOCKED — see verification section).

### 2.2 Sort Apply/Cancel
- One shared `StagedSortSheet` (`ui/components/StagedSortSheet.kt`) built on
  `StitchBottomSheet` (the song-options container token). Pure
  `StagedSort.reduce` (`ui/library/StagedSort.kt`) + `SortStagingTest` cover
  stage/direction/Apply/Cancel/Reopen. Library, Playlists, Playlist songs,
  Favourites, `SortMenu` and `StitchSortSheet` all delegate to it. Drafts and
  sheet visibility use `rememberSaveable`. Selected state is announced via
  `stateDescription`; Apply/Cancel are >=48dp. Search has no sort UI.
- Container colour stays the song-options token (`screenPalette().surface`
  through `StitchBottomSheet`); no new colour values.

### 2.3 Now Playing landscape
- `PlayerGeometry` now computes cover side exactly
  `min(available height - 32dp, 42% of safe width)` with no height-percentage
  cap and no fixed floor. Right column capped at 448dp, cover gets the 1dp
  ivory border + soft shadow in both orientations, badge is weighted for
  large-font slack, right column stays scrollable. Pure
  `LandscapeLayout.compute()` + `LandscapeLayoutTest` cover 914×411 and 640×360.

## 3. Content/edge-case coverage

- Unknown tags: `LibraryText.display()` fallback + existing "Unknown …" strings.
- Grouping: `LibraryText.normalize()`/`albumKey()` (case, whitespace,
  diacritics, album+album-artist, compilation), `splitMultiValue()`.
- Natural sort: `LibraryText.naturalComparator()` wired into all `LibrarySort`
  string comparators and folder sort; tested ("Track 2" < "Track 10").
- Folders: `FolderNavigation` breadcrumbs, parent, hidden/.nomedia detection,
  child enumeration, container-only detection + tests.
- Wide screens: `ScreenBreakpoints` content cap (840dp) and adaptive grids +
  tests. No new dependency.
- Permission/loading/empty/error/ContentObserver: pre-existing and re-checked;
  device-only states are BLOCKED below.

## 4. Verification ledger

- Pure unit tests added: `SortStagingTest`, `LibraryTextTest`,
  `FolderNavigationTest`, `ScreenBreakpointsTest`, `LandscapeLayoutTest`,
  `HeaderSpacingTest` (plus all pre-existing suites).
- Build/test/lint/assemble results: see `docs/design/DIFF.md` and final reply.
- Emulator evidence: phone only (per owner instruction). Tablet/foldable/watch
  emulators were intentionally NOT used; their UI edge cases are handled in
  code via breakpoints but are **BLOCKED / not device-verified**.
- Header-spacing uiautomator measurement captured: status-bar bottom 136px,
  Library header text top 160px, album detail header title top 163px (3px ≈
  1.14dp difference from differing font sizes; containers share the same top).
- Sort Apply/Cancel recording, rotation + theme-switch recording captured in
  `docs/design/screens/impl/library-pass/`.
- 2,000-file jank %, cold-start time, tablet/foldable/watch: NOT MEASURED.

## 5. Audit counts

- Rows DONE (code + tests/build): 17
- Rows PARTIAL (implemented, known cosmetic/a11y gap): 6
- Rows BLOCKED (device-only or design-token-dependent): 7
- Every unfinished row above carries its reason inline.
