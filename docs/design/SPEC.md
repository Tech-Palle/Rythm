# Now Playing SPEC (from Stitch HTML/CSS)

Source of truth: `docs/design/screens/now-playing-portrait-dark.html` and `now-playing-landscape-dark.html`.
Numbers are taken from HTML/Tailwind classes/CSS, not by eyeballing PNG.

> Portrait Now Playing is now the "Cinema" design: `docs/design/CINEMA_PLAYER.md` and
> `screens/now-playing-cinema.html` supersede this SPEC for the portrait page. The landscape
> notes below remain the reference for landscape.

## Frame / conversion
- Portrait reference frame: mobile 360-430dp class (`max-w-md`, 780x1768 screenshot). Use **1 Tailwind spacing unit = 4dp/px** and **1:1 px-to-dp** (no scaling).
- Landscape reference frame: desktop-class screenshot (2560x2048) but layout is mobile-landscape; use same px-to-dp 1:1 for component sizes and keep responsive flex structure.
- Stitch has small portrait/landscape style differences (see Assumptions). Portrait is primary for portrait; landscape for landscape.

## Color roles (Stitch tokens -> Material role mapping)
- Background: `bg-background` / `bg-surface-dim` (#151312) -> `colorScheme.background`/`surface`.
- On surface primary text: `text-on-surface` (#e8e1df) -> `colorScheme.onSurface`.
- Secondary text: `text-on-surface-variant` (#d9c2b6 / #bbcacd landscape) -> `colorScheme.onSurfaceVariant`.
- Primary accent (portrait warm): `primary` #ffb68a, `primary-container` #e08a52, `on-primary-fixed` #321300.
- Landscape accent: `tertiary` #68d6e2 (cool) used for scrubber; play button uses `bg-on-surface` / `text-surface-dim`.
- Track inactive: `bg-surface-container-highest` (#373433).
- Knob: `bg-on-surface/25` (portrait) or `bg-on-surface-variant/30` (landscape).
- Implementation rule: no hex outside `ui/theme`; use theme roles + artwork-derived tint overlay.

## Typography (from tailwind config)
- headline-lg (title): 24px / 30px lineHeight / 700 / -0.015em
- body-lg (artist): 16px / 24px / 400
- label-md (times, action labels): 12px / 16px / 500 / 0.02em
- Font families in design: Manrope (headline/display), Inter (body/label). App is offline; bundle open-license font or use closest available and log.

## Portrait layout (top to bottom)
Container: `px-6 pt-3 pb-8`, min-h-screen, flex-col justify-between.

1. **Collapse knob**
   - Wrapper: centered, `pt-1 pb-4`.
   - Knob button: `w-9 h-1` (36x4dp), rounded-full pill, `bg-on-surface/25`, hit area should be >=48dp.
2. **Artwork**
   - Section: `flex-1 items-center justify-center my-2`.
   - Image box: `w-full aspect-square max-w-[340px]` (max 340dp), `rounded-2xl` (16dp), overflow hidden, `bg-surface-container`, shadow `artwork-shadow` (soft deep shadow + warm glow).
   - Ambient glow behind artwork: radial gradient centered ~50% 42%, warm tint (rgba 224,138,82 ~0.22 -> transparent ~75%).
3. **Info + controls block**
   - Wrapper: `flex flex-col gap-6 pt-4`.
4. **Title / artist**
   - Gap 4dp (`gap-1`).
   - Title: headline-lg, on-surface, truncate/single line.
   - Artist: body-lg, on-surface-variant, truncate/single line.
5. **Seek bar + times**
   - Block gap 8dp (`gap-2`).
   - Track row: full width, height 24dp hit area (`h-6`), center aligned.
   - Track: `h-1` (4dp) rounded-full, `bg-surface-container-highest`.
   - Fill: primary-container, rounded-full.
   - Thumb: `w-3 h-3` (12dp) circle, `bg-primary`, centered on progress.
   - Times row: space-between, label-md, on-surface-variant, tabular nums. Left elapsed / right total.
6. **Transport row**
   - `flex items-center justify-between py-1`.
   - Side buttons (shuffle/prev/next/repeat): 48x48dp touch target, rounded-full.
   - Shuffle/repeat icon: 22px; active/inactive via color (on-surface-variant inactive).
   - Prev/next icon: 32px filled.
   - Play/pause focal: 68x68dp, rounded-full, `bg-primary-container`, `text-on-primary-fixed`, shadow-lg. Icon 36px filled.
7. **Action row**
   - `grid grid-cols-3 gap-2 pt-2`.
   - Each item: vertical, centered, `gap-1.5 py-2.5 px-2 rounded-xl`, icon 22px + label label-md.
   - Items (exactly 3): Sleep Timer (`bedtime`), Up Next (`queue_music`), Favourite (`favorite`).
   - Default color on-surface-variant; active states indicated by icon/state (existing app behavior).

## Landscape layout
- Root: full screen, `bg-surface-dim`, horizontal main content centered, max width ~1152dp (`max-w-6xl`), px-8 pb-6 pt-2, gap 40-64dp.
- Collapse knob top center: wrapper `pt-3 pb-1`, knob 40x4dp, on-surface-variant/30.
- Left: artwork square `max-h-[76vh] aspect-square`, rounded-xl (12dp), shadow-2xl, ring 1px on-surface/10. Ambient cool radial glow behind.
- Right: max-w-md column, gap 24dp.
  - Title/artist gap 4dp.
  - Seek: track h-1.5 (6dp), thumb 14dp but opacity 0 until hover/focus (mobile: keep accessible). times label-md.
  - Transport: same 5 controls; play/pause 64dp (`w-16 h-16`) bg-on-surface text-surface-dim icon 34px.
  - Action row: horizontal row `justify-between pt-1`, each item horizontal `gap-2 px-3 py-2.5 rounded-full`, icon 20px + label.

## Motion (from MOTION.md, implement via RythmMotion)
- Play/pause icon crossfade 180ms + pulse spring.
- Morph settle spring stiffness 420 damping 0.92 (gesture follows finger).
- Track swipe commit 180ms; button hint 220ms.
- Seek thumb enlarge on press spring.
- Artwork tint crossfade 500ms.
- Button press scale 0.94 spring.
- All interruptible.
