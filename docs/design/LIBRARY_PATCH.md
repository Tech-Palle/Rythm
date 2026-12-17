# Library tab — remaining patch work

Branch: `feat/library-patch-work`. Protected screens (Now Playing, Up Next, Sleep Timer, header icons) untouched.

## Changes

- **Sort bottom sheet** (`ui/library/LibrarySortSheet.kt`) — one reusable, theme-aware sheet for Songs / Albums / Artists / Genres / Folders, with category-specific options and icons, selected check, Ascending/Descending pills and Apply/Cancel. Wired from `LibraryActionHeader` for every tab. Selection applies immediately and persists per tab via existing `SortPreferences` (DataStore).
- **Song options bottom sheet** — `StitchSongOptionsSheet` (`ui/components/StitchSheets.kt`) is now used by `SongRow` (Library, Playlists, Favourites) and album/artist/genre/folder detail rows. Header shows artwork, title, artist; all actions are wired and dismiss the sheet; playlist-only actions (remove/move) are retained. Details/delete still route through the existing `SongActionDialogs` host. Toast feedback added for Play next and Add to playlist from Library.
- **Mini player** (`ui/player/MiniPlayer.kt`) — visible play/pause circle is now 40dp with a 48dp touch target; next uses a 28dp icon with a 48dp touch target. Height, layout and behaviour unchanged.
- **Albums** (`LibraryScreen.kt`) — grid (2 columns) and list views with a persisted (DataStore) toggle in the action header, play FAB on grid art, title/artist/year and song count. Stable keys and `Crossfade` between views.
- **Artists** — circular 48dp avatar, single-line name and single-line "N songs · M albums".
- **Genres** — 2-column cards with circular icon, title, song count and play affordance; unknown/blank names fall back to "Unknown genre".
- **Folders** — folder icon, name, song count plus single-line ellipsised path; per-tab empty states for Albums, Artists, Genres and Folders.
- `LibraryViewMode` in `LibrarySort.kt`; `accentDim` token in `LibraryDesignTokens.kt`; new strings in `strings.xml`.

## Build

`compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`, `lintDebug` — all PASS.

## Screenshots

`docs/design/screens/impl/library-patch/`: Library songs, sort sheet, albums grid/list, artists, genres, folders and song-options sheet.

The emulator display is at its original 1080x2400 / 420dpi and all captures below are at that resolution. Stability was restored by permanent KVM access (kvm group + udev rule), a detached launcher (~/tools/android-sdk/emulator/rythm-emu.sh), AVD RAM 2048M / 2 CPU cores, and reducing the Gradle daemon heap from 2048m to 1024m (the two Java daemons had been consuming about 3.4GB of WSL's 7.7GB and forcing swap thrashing that hung QEMU). No visual match is claimed beyond these captures.

## Assumptions

- The Stitch "Sort songs" sheet has Cancel/Apply buttons; selection is applied immediately as requested, and Apply simply dismisses (Cancel dismisses without a pending change, since nothing is staged).
- "Play next" and "Add to playlist" use short Toast feedback; details/delete keep the existing dialogs.
- Album year is derived from the first song in the album (the `Album` model has no year field).
- Genre icon is chosen heuristically from the genre name (cinema/movie, jazz/soul, electronic/synth/lo-fi, folk/acoustic, otherwise a music icon).
- Folder secondary text shows the path only when it differs from the folder name.
