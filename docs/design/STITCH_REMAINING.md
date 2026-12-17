# Stitch remaining screens — coverage

Source of truth: `D:\downloads\stitch_rhythm_offline_music_player_design_files` (screens + `rythm_design_system.md`).
Branch: `feat/stitch-remaining-screens`. Protected screens (`NowPlayingScreen`, Up Next, Sleep Timer, Library home/tabs) were not modified.

## What was done

- Added fixed dark `StitchPalette` / `StitchType` (`ui/theme/StitchDesign.kt`) and reusable `StitchComponents` / `StitchSheets` (`ui/components/`).
- **Album / artist / genre / folder details** (`ui/library/LibraryScreen.kt`, `DetailScreen` only): hero artwork (square album, circular artist, 2×2 collage genre), Playfair title, metadata subtitle, Play/Shuffle pills, numbered song rows with playing highlight, artist chips, album cards, overflow menu. Header title removed to match the mockup (back + hero title only).
- **Favourites** (`ui/favourites/FavouritesScreen.kt`): dark header with waveform mark, count/summary, Play/Shuffle/Sort, highlighted rows with filled hearts, dark sort sheet, shared song-options sheet. Undo/sort/dialog behaviour preserved.
- **Playlists list / detail / edit** (`ui/playlists/PlaylistScreen.kt`, `EditPlaylistScreen.kt`): dark header + add button, grid/list toggle, collage cards with coral play FAB, detail hero + Play/Shuffle + reorderable song rows, edit form with collage/camera, name/description fields, track rows with remove, Delete Playlist button. All playlist behaviour preserved.
- **Search** (`ui/search/SearchScreen.kt`): dark search pill with back/clear, grouped results with counts, dark cards, shared song-options sheet.
- **Sort sheet / song-options sheet** (`ui/components/StitchSheets.kt`): reusable dark bottom sheets; sort sheet has Ascending/Descending pills and Cancel/Apply.

Library home/tab lists intentionally keep their existing implementation (owner-confirmed done).

## Build / verification

- `compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`, `lintDebug`: PASS.
- Emulator: API 36 `rythm_api36` (headless). Four test tracks pushed (3 with embedded artwork, 1 with none) plus one pre-existing track. No visual match claimed beyond human inspection of the captures below.

## Screenshots

All under `docs/design/screens/impl/stitch/`:

| File | Screen / edge case |
|---|---|
| `01-library-songs.png` | Library songs tab |
| `02-library-albums.png` | Library albums tab |
| `03-album-detail.png` | Album detail (hero, pills, numbered rows) |
| `04-library-artists.png` | Library artists tab |
| `05-artist-detail.png` | Artist detail (circular hero, album card, songs) |
| `06-library-genres.png` | Library genres tab |
| `07-genre-detail.png` | Genre detail (collage hero, artist chip, songs) |
| `08-favourites.png` | Favourites (single favourite) |
| `09-playlists.png` | Playlists list (one playlist) |
| `10-playlist-detail.png` | Playlist detail — empty playlist edge case |
| `10b-playlist-detail-with-songs.png` | Playlist detail with 5 songs / mixed artwork |
| `11-create-playlist-dialog.png` | Create-playlist dialog |
| `11a-playlist-name-entered.png` | Create-playlist name entry |
| `12-edit-playlist.png` | Edit playlist (empty playlist, delete action) |
| `13-search-results.png` | Search results for "ocean" |
| `14-sort-sheet.png` | Dark sort sheet (Favourites) |
| `15-song-options-sheet.png` | Dark song-options sheet |
| `16-now-playing-with-art.png` | Now Playing with embedded artwork |
| `17-now-playing-no-artwork.png` | Now Playing with no artwork — default artwork shown |
| `18-up-next-sheet.png` | Up Next sheet (unchanged, reference) |
| `19-sleep-timer-sheet.png` | Sleep Timer sheet (unchanged, reference) |

Missing-artwork edge cases are covered by `03-album-detail.png`, `07-genre-detail.png`, `10b-playlist-detail-with-songs.png`, `17-now-playing-no-artwork.png` — the bundled default artwork is shown in every case, never a blank or grey box.
