# Sleep Timer sheet — implementation notes

Branch: `feat/ui-sleep-timer` (from `main` at `33175d2`).

Source of truth: the supplied Stitch HTML
`~/Downloads/stitch_rhythm_offline_music_player/rythm_now_playing_sleep_timer/code.html`.
This is a different design from `now-playing-cinema.html` (whose sheet had 15/30/45/Off).

## What was implemented

- `ui/player/SleepTimerSheet.kt` replaces the previous option-grid sheet as the
  Now Playing sleep timer sheet (portrait and landscape share it):
  - dark compact bottom sheet, 24dp top corners, 1dp `#3D3D3D` edge, grabber;
  - 176dp circular clock dial, 24 ticks, 8dp track/progress ring, draggable
    ivory/terracotta knob, `1 min`–`120 min` (HTML `MAX_MINUTES = 120`);
  - centre label (`30 min` / `1 hr` / `1h 30m`) and coral `Stops at h:mm a`;
  - presets `5m / 10m / 15m / 30m` with active terracotta pill;
  - `Finish the current song` and `Fade out` switches (both on by default,
    as in the HTML);
  - `Cancel` (cancels an active timer, then dismisses) and `Set` (applies the
    selected duration + options, then dismisses).
- Pointer gesture: any tap/drag on the dial recomputes the minute value from
  the angle, exactly as the HTML's pointer handlers do (angle 0 wraps to 120).
  TalkBack gets a description, a state description of the value, and +5/-5 min
  custom actions.
- Palette and type reuse `CinemaTokens` (all HTML colours were already defined):
  sheet `#303030`, option rows `#222222`, high `#383838`, border `#3D3D3D`,
  text `#F5F1EB`, muted `#B5AFA8`, accent `#C4482D`, stop time `#FF795B`,
  Playfair 20/26 w600 headline/dial value, Outfit 14/20 options, Space Mono 12/16
  for times. New token: `CinemaTokens.SleepTimerHeadline`.
- Missing functionality added (no new dependencies):
  - `SleepTimerController.start(durationMs, SleepTimerOptions)` where options are
    `finishCurrentSong` and `fadeOut`. At the deadline, "finish current song"
    switches the timer to `EndOfTrack` (playback pauses when the track ends)
    instead of pausing immediately; "fade out off" skips the existing 12s
    volume fade. Existing callers keep the old defaults (fade on, no finish).
  - `PlayerEvent.StartSleepTimer` carries those options to the controller.
- New strings live in `strings.xml`; no new colors/type outside `ui/theme`.

## Deviations from the HTML (intentional)

1. **Real clock.** `Stops at` uses `System.currentTimeMillis() + selected minutes`
   rather than the HTML's hard-coded `new Date(2026, 11, 14, 13, 17)`. The HTML
   value is a mock; a timer must show the real stop time.
2. **Touch targets.** Presets and actions are at least 48dp tall (HTML pills are
   around 28–34dp) to satisfy the project's a11y rule. Visual colours/radii match.
3. **Header.** The HTML's middle pill text "Scene — Main Theme" is a mock label;
   the app keeps its dynamic "Rythm · Offline Library" / current album badge.
   The back chevron and bedtime entry point are unchanged.
4. **Old options.** 45/60 minute presets, custom 1–720 minutes and the explicit
   "End of current track" button were removed from the sheet (the HTML does not
   show them); "finish the current song" and the dial cover their intent. The
   controller/events still support them for any other caller.
5. **Sheet chrome.** `ModalBottomSheet` supplies the scrim/elevation; the custom
   outline is drawn on three edges only (bottom edge would close the sheet).
   No close (×) icon: the HTML has only the grabber, Cancel and Set.
6. **Fade behaviour.** The pre-existing controller always faded the last 12s;
   the HTML's switch now controls it. Default remains on for existing callers.

## Verification

`JAVA_HOME=<Android Studio JBR> ./gradlew assembleDebug testDebugUnitTest lintDebug`
— PASS (75 unit tests, 0 failures; lint 0 errors, warnings only). New tests:
`SleepTimerFormatTest` (3) and two `SleepTimerControllerTest` option cases.

No device/emulator was used; layout/colour fidelity is inferred from the HTML
values and code review. The owner should install the APK and verify the dial
gesture, switch states and timer behaviour on device.
