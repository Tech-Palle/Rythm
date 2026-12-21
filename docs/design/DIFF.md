# Motion pass diff (feat/ui-motion-pass)

## Scope
- Phone portrait/landscape at default emulator size target (1080x2400@420). No tablet/foldable/RTL verification.

## Changes
- Added pure motion/queue logic (ui/motion/MotionLogic.kt) + unit tests (MotionLogicTest.kt).
- Added motion tokens in RythmMotion.
- Added shared components: SlidingCapsuleTabs, GlassIconButton, CollapsingHeaders (LargeTitleHeader/DetailTopBar), HideOnScrollController, QueueActions LocalAddToQueue.
- Library: pager/capsule wiring present; detail screen uses pinned DetailTopBar + scroll fraction handoff + hero parallax/fade; 12dp gap before song list.
- Sort sheet: 40dp clipped overlays, 48dp touch rows, 20dp order/options gap.
- Song menus: Add to queue added after Play next in shared song options sheet/overflow; host snackbar + Undo wired via LocalAddToQueue.
- Overflow icon tint uses primary text token in updated components.
- StitchSongRow supports isCurrent separate from isPlaying for paused highlight persistence.

## Verification (honest)
- compileDebugKotlin: NOT RUN (local JDK/JAVA_HOME missing in this environment; gradlew.bat fails before compile)
- testDebugUnitTest: NOT RUN (blocked by no JDK)
- assembleDebug/lintDebug: NOT RUN (blocked)
- assembleRelease (signed): NOT RUN (blocked)
- Emulator verification/screenshots/recordings/UI dumps: NOT RUN (blocked by no build; prior session emulator may still exist)
- CI: not watched yet

## Not verified / blocked
- 3.1 settle jiggle/stretch exact frame behavior on device; pager tap-during-animation on device.
- 3.2 numeric UI-dump bounds proof on every sort sheet.
- 3.3 Add-to-queue undo semantics when queue was empty (starts playback) not device-verified.
- 3.4 Folder/Playlist detail full alignment (Playlist detail still uses old header/back button style).
- 3.5 Pull-down stretch/zoom, continuous hero handoff feel, status-bar contrast, reduced-motion behavior not device-verified.
- 3.6 Large-title collapse not wired to Library/Playlists/Favourites/Search screens.
- 3.7 Hide-on-scroll top/end/content-fits/accessibility detection incomplete; nav/mini-player motion not device-verified.
- 3.8 Bottom overscroll not wired (OverscrollEffect API not compile-verified locally).
- 3.9 Queue-sheet duplicate-uid highlight not updated.
- 3.10 Not fully applied everywhere.
- Jank numbers before/after not measured.
