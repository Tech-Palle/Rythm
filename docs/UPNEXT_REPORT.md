# Up Next restyle — implementation report

Branch: `feat/ui-up-next`, branched from `main` at `33175d2`.
Status: implemented and built; PR opened, not merged.

## What was done

- Stage 1 — `docs/design/SPEC_UPNEXT.md`: measured the supplied Stitch HTML (dark sheet,
  header back/badge/shuffle, Now Playing card, 44dp art, ~72dp rows, duration in
  subtitle, drag tip, empty/no-art states) and recorded the owner's answers (1a/2b/3b/4b/5a).
- Stage 2 — dark Up Next tokens in `ui/theme/CinemaTokens.kt` and new strings in
  `app/src/main/res/values/strings.xml`.
- Stage 3 — rewrote `ui/player/UpNextSheet.kt` with the dark design: header (back,
  offline-queue badge, shuffle), Now Playing card (48dp art/equalizer, 16/22 title,
  album·duration·quality, 48dp play/pause), upcoming-only rows (44dp art, 72dp min,
  48dp handles, duration in subtitle), drag tip, empty/no-art states.
- Stage 4 — preserved queue behaviour (jump, swipe-remove, handle reorder when shuffle
  is off, shuffle toggle, play/pause, equalizer) and made the press scale respect
  `rememberAnimationsEnabled`. Recorded the 4b limitation and layout choices in
  `docs/DECISIONS.md`.
- Stage 5 — quality label from `currentSong` bitrate/MIME, 48dp explicit targets,
  shuffle state description, content descriptions including row titles, and a
  two-row header at fontScale >= 1.3 to prevent badge overflow.
- Stage 6 — fixed a duplicate `unknown_artist` string and compile issues, then ran one
  build pass: compileDebugKotlin, testDebugUnitTest, assembleDebug, lintDebug.
- Stage 7 — no emulator/device (`adb devices` empty), so screenshots were skipped and
  no visual inspection was performed.
- Stage 8 — this report, `docs/design/DIFF.md`, branch push, and a PR (no merge).

## Per-stage commits

| Stage | Commit | Summary |
|---|---|---|
| 1 | `c2e779b` | Up Next design spec from the Stitch HTML |
| 2 | `fd6d6f1` | Up Next dark tokens and strings |
| 3 | `57b1d90` | Dark Stitch sheet layout and rows |
| 4 | `a3dddc5` | Preserve queue behaviours and reduced motion |
| 5 | `01eea83` | Quality label, 48dp targets, large-font header |
| 6 | `712e231` | Build fixes and build evidence |
| 8 | `c1926e9` | DIFF/report and progress log |

## PR

https://github.com/Tech-Palle/Rythm/pull/21 — open, not merged.

## Build results

Run under WSL with JDK 21 and the Android SDK; `gradlew` was temporarily normalized
to LF for the build and restored to HEAD afterward (no diff).

- `:app:compileDebugKotlin` — BUILD SUCCESSFUL. One warning: the pre-existing
  deprecated `rememberSwipeToDismissBoxState(confirmValueChange = ...)` in
  `UpNextSheet`.
- `:app:testDebugUnitTest` — 70 tests, 0 failures, 0 errors.
- `:app:assembleDebug` — BUILD SUCCESSFUL. APK:
  `app/build/outputs/apk/debug/app-debug.apk` (27,365,992 bytes).
- `:app:lintDebug` — BUILD SUCCESSFUL, 0 errors.

## Files changed

- `app/src/main/java/com/techpalle/rythm/ui/player/UpNextSheet.kt`
- `app/src/main/java/com/techpalle/rythm/ui/theme/CinemaTokens.kt`
- `app/src/main/res/values/strings.xml`
- `docs/design/SPEC_UPNEXT.md` (new)
- `docs/design/DIFF.md` (appended Up Next section)
- `docs/DECISIONS.md` (appended Up Next decisions)
- `docs/PROGRESS.md` (stage log)

No playback/, data/, domain/, ViewModel logic, MainActivity wiring, dependencies, app ID,
landscape, Now Playing page, library screens, or theme colors beyond added tokens were
changed.

## Decisions

- Sheet body `#141414`, rows `#222222`; header glass sits on the page dark.
- Current track is a card, not a list row; equalizer is beside the “Now playing”
  label and in the card's artwork slot when there is no artwork.
- 4b per-row quality is unavailable because `QueueEntry` has no MIME/bitrate and the
  hard rules forbid playback/data/domain changes. Quality is shown only for the
  current song when its metadata has a bitrate and recognized MIME type.
- “Playing from …” is retained as existing app information.
- Header/play/handle are 48dp explicit targets, not the HTML's 40/44/36dp visuals.
- At fontScale >= 1.3 the header becomes two rows so the badge cannot overflow.
- Soft shadows, blur, the HTML's 48dp spacer, full-bleed art, and a top-only sheet
  border are not reproduced.

## Skipped / not done

- Screenshots: no emulator/device was attached; skipped per the brief.
- Visual inspection: the vision tool was unavailable, so no image was judged.
- Per-row quality metadata: blocked by the hard rules and `QueueEntry` shape.
- Merge: not performed; the PR is left open for review.

## Unverified

- Visual match to the Stitch HTML (no screenshots or image inspection).
- FontScale 2.0 layout on a real device (two-row header, two-line row text) — code-reviewed only.
- Gesture routing after the row rewrite (jump/swipe/reorder) — inherited, not device-tested.
- Per-row quality — absent by design.
- No screenshots exist for 1/3/30 tracks, empty queue, current row, or font scales.

## PR

To be filled in after the PR is created.