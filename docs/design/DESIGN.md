# Now Playing Design (Stitch reference)

Source: Stitch project `Rythm` (`projects/5532352477248315094`), generated 14 Dec 2026.
Screens:
- Portrait dark: `docs/design/screens/now-playing-portrait-dark.png` / `.html` (screen `957f4f14b58d46f48c86a12de0ebd307`, 780x1768, warm artwork tint).
- Landscape dark: `docs/design/screens/now-playing-landscape-dark.png` / `.html` (screen `78e44f767311421b8689c4a044cde394`, 2560x2048, cool artwork tint).

Design intent: original, calm, art-forward, premium, minimal chrome, generous spacing, soft depth. Not a copy of any existing app.

## Layout

### Portrait (top to bottom)
1. Centred collapse knob (pill handle), top.
2. Large square album artwork, rounded corners, soft shadow/ambient glow.
3. Title (single line, prominent) + artist.
4. Seek bar with elapsed (left) and total (right) time.
5. Transport row: shuffle, previous, larger play/pause focal button, next, repeat.
6. Action row (exactly 3): Sleep Timer, Up Next, Favourite.

### Landscape
- Centred collapse knob at top.
- Left: large square album artwork (rounded corners, soft shadow).
- Right: title/artist, seek bar + times, transport row, action row (same 3 actions).

## Colour roles (Material 3 mapping)
Stitch dark reference palette (warm accent example):
- Surface/background: `#151312` (surface/background), low containers `#1d1b1a`/`#221f1e`, high `#2c2928`/`#373433`.
- On-surface/text: `#e8e1df` primary, `#d9c2b6` variant/muted.
- Primary accent: `#ffb68a` (warm amber/terracotta), on-primary `#522300`, primary container `#e08a52`.
- Secondary/tertiary available for cool artwork adaptation: tertiary `#68d6e2` (cool teal) used for cool-artwork variant.
- Outline: `#a18d81` / variant `#54433a`. Error `#ffb4ab`.

Rythm implementation rule: map to existing `MaterialTheme.colorScheme` / theme tokens (no hex outside `ui/theme`). Artwork-derived tint is an overlay/gradient blended over theme surface; text/icon colours must keep >=4.5:1 contrast (fallback to theme on-surface/on-surface-variant when extraction fails).

Artwork tint examples (design reference):
- Warm: terracotta/sienna/amber glow over dark espresso surface.
- Cool: deep teal/indigo/silver glow over dark charcoal-navy surface.

## Typography
Stitch reference fonts: Manrope (headlines/display) + Inter (body/title/labels).
Rythm rule: use existing `MaterialTheme.typography` (project type scale) unless a deliberate theme token update is approved; keep title single-line with marquee on overflow (already implemented).

Suggested scale (reference): headline/display = Manrope 600-700; title/body/label = Inter 400-600. Time labels use tabular/monospace numerals where available.

## Spacing
Reference spacing tokens: xs 4dp, sm 8dp, md 16dp, lg 24dp, xl 40dp, margin 24dp, gutter 16dp.
Layout guidance: generous vertical rhythm; keep transport cluster grouped; action row below transport with equal weight items and >=48dp touch targets.

## Radii / shape
- Artwork: large rounded (16-24dp reference; pick tokenized shape).
- Play/pause focal: circular.
- Icon controls: circular/touch-target minimum 48dp.
- Collapse knob: full pill (height ~4-6dp, width ~36-48dp).
- Containers/sheets: Material 3 rounded defaults.

## Elevation / depth
- Soft depth, no harsh chrome. Artwork gets soft ambient shadow/glow (not heavy drop shadow).
- Background tint is a low-alpha radial/linear gradient behind content, crossfaded on track/artwork change.
- No blur RenderEffect; use gradients/draw-layer alpha only.
