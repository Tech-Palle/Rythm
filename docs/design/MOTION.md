# Now Playing Motion (Stage 1 proposal)

Scope: full Now Playing screen (portrait/landscape) + existing mini<->full morph polish. No playback/state-logic changes.
All animations must be **interruptible** (new gesture/state cancels/retargets the previous animation; no queued/blocking animations).

## Motion system choice
- **Chosen:** explicit Compose animation specs in one `RythmMotion` object (springs/tweens/easing constants).
- **Not chosen:** `MaterialTheme.motionScheme` by default, because the pinned Material3 version (Compose BOM `2026.12.00` in this repo) was not verified here as exposing a non-experimental `motionScheme` API for all needed cases. If `motionScheme` is stable in the pinned version during Stage 2, map `RythmMotion` values to it; otherwise keep explicit specs.
- Springs are preferred for gesture-driven/physical motion (interruptible by retargeting). Tweens are used only for short visual feedback and are cancellable.

## Specs

| # | Trigger | What moves | Spec | Interruption rule |
|---|---|---|---|---|
| 1 | Play/pause toggle (button) | Play/pause icon crossfade + scale pulse (1.0 -> 0.92 -> 1.0) inside focal button; button press ripple/scale feedback | Icon/content swap: `tween(180ms, FastOutSlowInEasing)` crossfade; pulse: spring(stiffness=700, dampingRatio=0.72). | Retarget on rapid taps; latest state wins. Pulse restarts from current scale (no jump). |
| 2 | Mini-to-full morph drag/release (polish) | Sheet/card bounds, corner radius, artwork size/position, content alpha/translation, scrim alpha (existing morph path) | Gesture follows finger 1:1 (no animation during drag). Release settle: spring(stiffness=420, dampingRatio=0.92, visibilityThreshold=0.001) using `resolveSheetTarget` (35% / 400dp/s). | Drag always takes control immediately (cancels running settle). New release retargets spring with current velocity. |
| 3a | Track change by horizontal swipe | Artwork/title/content page offset commits to next/previous, then settles to center on new track state | Commit: `tween(180ms, FastOutSlowInEasing)` to page edge; settle-back on no-op: `tween(180ms, FastOutSlowInEasing)`. | New drag cancels settle and follows finger. If player state changes mid-commit, snap/recenter to new current track (existing TrackSwipeWindow behavior). |
| 3b | Track change by next/previous button | Same content transition as swipe but without drag offset; quick directional fade/slide hint (subtle) | `tween(220ms, FastOutSlowInEasing)` for content alpha/8dp translation hint; position/progress resets from state. | Rapid taps coalesce to latest track state; previous animation cancelled and replaced. |
| 4 | Seek bar press/drag/release | Thumb scale/halo, track height emphasis, elapsed-time label updates live; seek commits on release | Press feedback: spring(stiffness=900, dampingRatio=0.8) for thumb scale (1.0->1.12). Drag follows finger directly (no eased lag). Release: thumb returns spring(stiffness=700, dampingRatio=0.78). | Drag overrides any release animation immediately. Release sends seek once (existing behavior). |
| 5 | Track/artwork change background tint | Background gradient/tint colors crossfade to new artwork-derived colors (warm/cool example) | `tween(500ms, LinearOutSlowInEasing)` color crossfade; fallback to theme surface colors when no artwork. | New track retargets crossfade from current interpolated color (no restart-to-black). No recompute during drag/position ticks. |
| 6 | Button press feedback + haptics | Transport/action icon scale + alpha feedback; haptic on meaningful commits | Press scale: 1.0->0.94 spring(stiffness=1200, dampingRatio=0.82), release to 1.0 spring(stiffness=900, dampingRatio=0.75). Haptics: light tick on toggle press, text-handle move/confirm on swipe commit (existing haptic calls preserved). | Pointer cancel restores scale immediately. Rapid presses retarget spring; haptics fire only on actual committed action. |

## Notes / constraints
- Position/timer ticks update only progress text/slider draw state; they must not recompose the whole player.
- Drag/scroll/position frames read animated values in layout/draw phase (`graphicsLayer`/draw lambdas) where possible.
- No blur RenderEffect; use gradients/alpha.
- Keep existing accessibility semantics and 48dp targets; motion must not hide state changes (icons/labels/stateDescription remain authoritative).
