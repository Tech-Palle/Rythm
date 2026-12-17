# DIFF / Results (polish-2)

## Mini player (measured from code)
| Metric | Before | After |
|---|---:|---:|
| Spacer between play and next | 4dp | 0dp |
| Next icon size | 28dp | 24dp (-14.3%) |
| Next visual offset | 0dp | -4dp |
| Next touch target | 48dp | 48dp (unchanged) |
| Play touch / circle / icon | 48dp / 40dp / 20dp | unchanged |
| Visual gap (play circle edge to next icon edge) | 18dp | 12dp |

Not visually measured on device screenshot by pixel ruler (emulator unstable); values are from code.

## Sort surfaces
- Song options container token: StitchPalette.surface (existing token). Used by StitchBottomSheet (song options) and now by LibrarySortSheet + SortMenu.
- No color values changed.

## Folders harness
- Source: docs/design/screens/library-folders.html copied.
- Spec: docs/design/SPEC_folders.md.
- Playwright reference render / SSIM / 1dp geometry: **NOT RUN** (no Playwright harness executed in this environment; no compare numbers). Visual match **not verified**.

## Emulator / evidence
- Headless emulator: ythm_api36 -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot-load -no-snapshot-save.
- Enforced: wm size reset (1080x2400), wm density reset (420), ont_scale 1.0. Confirmed at boot.
- Screenshot/recording capture was best-effort; emulator showed System UI ANR instability during interaction. Artifacts may not show intended states. No fake/edited results.

## Not done / not verified
- Pixel-perfect Folders visual verification (SSIM/geometry) not measured.
- Some requested screenshots/drag frames may be missing or not show intended state due to emulator instability (marked not verified).
- CI watch: pending (run after PR creation).
