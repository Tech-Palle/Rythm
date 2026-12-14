# Now Playing DIFF (current impl vs SPEC)

Status: audited after "wip: now playing conversion (before rework)" (commit c8ddf10).
Updated after spec-driven fix pass (this branch).

## Portrait

| Element | SPEC | Current impl | Status |
|---|---|---|---|
| Container padding | px-6 pt-3 pb-8 (24/12/32dp) | left/right = leftInset+24dp, top=statusTop, bottom=bottomInset+16dp, extra top from top bar | PARTIAL (uses geometry/insets; bottom less) |
| Collapse knob | 36x4dp, on-surface/25, centered, >=48dp touch | 40x4dp, on-surface-variant/45%, 48dp touch height | CLOSE (width/color slightly off) |
| Artwork size | max 340dp square, rounded-2xl (16dp), soft shadow | geometry capped to 340dp max (spec); corner lerps to 16dp at expanded (matches). Shadow/glow approximated behind slot (shared artwork is owned by PlayerSheet). | PARTIAL (size/radius fixed; real image shadow not applied to shared element) |
| Artwork shadow | deep soft shadow + warm glow | no real shadow on shared artwork; glow drawn behind slot only | DIFF |
| Ambient background | radial glow at 50% 42%, warm tint | radial glow (tint-derived) + vertical fade behind artwork area | PARTIAL (tokenized colors still theme/tint-driven) |
| Title | headline-lg 24/30/700/-0.015em, on-surface, 1 line marquee | headlineMedium now mapped to Manrope 24/30/700/-0.36sp; centered, marquee | CLOSE (token mapped; exact tracking slightly rounded) |
| Artist | body-lg 16/24/400, on-surface-variant, 1 line | bodyLarge (Inter 16/24/400), onSurfaceVariant, marquee | MATCH |
| Title/artist gap | 4dp | 4dp | MATCH |
| Seek track | 4dp height, surface-container-highest, primary-container fill, 12dp thumb primary | Material3 Slider with accent tint colors; default M3 track/thumb geometry (not custom 4dp/12dp) | PARTIAL |
| Times | label-md 12/16/500/0.02em, on-surface-variant, tabular nums | labelMedium, onSurfaceVariant, no explicit tabular nums | CLOSE/PARTIAL |
| Transport spacing | space-between, py-1 | SpaceBetween with small horizontal padding | CLOSE |
| Shuffle/repeat icon | 22px | PlayerActionButton default icon size (24dp) | CLOSE |
| Prev/next icon | 32px filled | 32dp filled | MATCH |
| Play/pause | 68dp circle, primary-container bg, on-primary-fixed icon 36dp, shadow | 68dp FilledIconButton, primaryContainer/onPrimaryContainer, icon 36dp | CLOSE (no shadow/glow) |
| Action row | grid 3 cols gap-2 pt-2; each vertical rounded-xl py2.5 px2 gap1.5; icon 22 + label-md | PlayerActionButton row (existing component) with weight(1f), labels when fontScale<=1.3; icon 24dp inside 48dp target | PARTIAL (structure differs, function ok) |
| Landscape play/pause | 64dp bg-on-surface text-surface-dim | same as portrait (68dp primary-container) | DIFF (kept consistent across orientations) |
| Landscape action row | horizontal items (icon+label row) rounded-full | same vertical PlayerActionButton as portrait | DIFF (kept consistent; existing component) |

## Tokens / system
- Added `NowPlayingTokens` and mapped key typography in `Type.kt` (Manrope/Inter OFL, bundled). 
- Motion tokens exist (`RythmMotion`); tint crossfade wired. Morph/button press pulses not fully wired (kept existing morph/sheet behavior).
- Remaining: Slider custom track/thumb geometry; landscape-specific action row variant; artwork real shadow on shared element (owned by PlayerSheet).

## Verification
- Visual comparison on emulator was attempted but headless AVD was unstable/offline during this pass; no new checkpoint screenshots captured after this fix pass.
- Relying on SPEC-measured code fixes + compile/tests/lint.


## Priority fixes (Checkpoint A/B/C)
1. Encode spec sizes/spacings/radii/type in theme tokens and apply to Now Playing.
2. Fix artwork size target (340dp max), knob, spacing rhythm, title/artist type/gap.
3. Restyle slider to match spec (thin track, small thumb, correct colors).
4. Restyle transport (sizes/colors 68dp play, 32dp prev/next, space-between).
5. Adapt action row layout to match spec while keeping PlayerActionButton behavior/accessibility.
6. Landscape-specific play button/action row treatment.
7. Wire motion tokens where safe.
