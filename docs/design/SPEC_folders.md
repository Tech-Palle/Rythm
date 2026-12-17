# Folders screen spec (from docs/design/screens/library-folders.html)

Source: Stitch HTML export (`rythm_library_folders.html`). 1px = 1dp, 1px font = 1sp.

## Tokens (tailwind config)
- Spacing: gutter-xs=4, gutter-sm=8, gutter-md=16, gutter-lg=20, gutter-xl=24, section=32, page-margin=20.
- Radius: rounded-md used for folder icon container (Tailwind md = 6dp in this config context; HTML shows `rounded-md` class on 44dp icon box).
- Fonts (family already bundled): title-md = Outfit 600 16/22sp ls0; mono-md = SpaceMono 400 12/16sp ls0.2; mono-sm = SpaceMono 400 11/14sp ls0.25; label-sm = Outfit 500 12/16sp ls0.25.

## Folders list (Library > Folders tab)
- Screen uses existing Library header/tabs (not redesigned). Content area horizontal padding matches list (16dp via LazyColumn item padding / row padding).
- Count + sort row: `7 folders • 662 songs` left (mono-md, on-surface-variant/tabular-nums), sort icon button right (36dp circle, surface-container-low fill, 1dp outline-variant border, sort icon 18dp). Implemented by existing LibraryActionHeader (same semantics: count + sort). 
- Folder row (per HTML "Device Folder Locations List"):
  - Container: full width, `py-gutter-sm` = 8dp vertical padding, horizontal padding 16dp, row height wraps content (~60dp). Divider between rows: 1dp outline-variant at 40% alpha (`divide-y divide-dark-outline-variant/40`).
  - Left icon box: 44dp (w-11 h-11), rounded-md, bg surface-container-low, border 1dp outline-variant, centered folder icon 20dp (material folder), tint on-surface-variant.
  - Text block (left of count, min-w-0 flex-1): gap 16dp from icon. Name: title-md (Outfit 600 16sp/22sp) on-surface, maxLines 1 ellipsis. Path: mono-sm (SpaceMono 400 11sp/14sp) on-surface-variant, maxLines 1 ellipsis.
  - Right: gap 4dp (gutter-xs) between count and chevron. Count: mono-md (SpaceMono 12sp/16sp) on-surface-variant tabular-nums. Chevron: chevron_right 20dp on-surface-variant.
  - Whole row clickable (opens folder detail). Ripple/press uses existing Material ripple.

## Folder detail (open folder)
- Uses existing detail scaffold: back + folder name title (name = last path segment), song count subtitle, Play/Shuffle row, song list (real songs). Breadcrumb/path shown as subtitle secondary line when different from name (real path). Reuses existing song row/options components.
- Sort available via Library sort sheet (same as other categories).

## Empty state
- Existing empty section "No folders found" centered, on-surface-variant.

## Data
- Real MediaStore folders (RELATIVE_PATH API 29+, DATA 26-28). No sample names/counts.

## Interactions/animation implied
- Open folder on row tap (navigate to detail). Back returns to list. Play/Shuffle play real folder songs. Sort opens sort sheet. Song item menus use existing song options sheet. List uses LazyColumn with stable keys (path).
