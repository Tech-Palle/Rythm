# Rythm phase 3: Features 7-12 (agent spec)

Save this file in the repo as `docs/FEATURES_7_12.md`. Read section 0 at the start of every session.

## 0. How to work

**Context.** Rythm is an offline Android music player: Kotlin, Jetpack Compose, Material 3, Media3, Room, DataStore, manual DI (`AppContainer`). Features 1-6 (progress bar, Shuffle All, repeat modes, Up Next, mini-player progress, equalizer indicator) and the library UI redesign (collapsing top bar, count headers, uniform `SongRow`) are already built, possibly in open PRs. You implement Features 7-12 below.

**Rules for every session**
- Existing code first. Much of this already exists (favourites, Favourites screen, repeat and shuffle, the Up Next button, the mini player). Search before creating. Extend, never duplicate. One implementation per concept.
- Keep your context small. Use grep first, then read only the ranges you need. Never paste whole large files. Work on one feature at a time and re-read only the files in your plan for that feature.
- Do not ask questions. If something is ambiguous, write the assumption in `docs/DECISIONS.md` and continue.
- No new libraries unless unavoidable. Justify any you add in `DECISIONS.md`.
- Be honest. Say exactly which commands you ran and which checks you could not run.

**Resume protocol.** `docs/PROGRESS.md` is the checklist. After each feature: tick it, commit, push. If your context is nearly full or the same error survives 5 attempts, commit what works, write the exact next step in `PROGRESS.md`, and stop. Another session will continue from there. Copy this protocol into `AGENTS.md` too.

**Build mode.**
1. Once, on a clean tree, time `./gradlew :app:compileDebugKotlin` and log the duration in `DECISIONS.md`.
2. After each feature, run ONLY `./gradlew :app:compileDebugKotlin`, plus `./gradlew :app:testDebugUnitTest --tests '<the test classes you added>'`. Fix everything before starting the next feature.
3. Do NOT run `assembleDebug`, `lintDebug`, the full test suite or `clean` until the final session. Do not start an emulator unless one is already running.

**Git.**
- Run `git status`, `git fetch`, `gh pr list`. If there are uncommitted changes other than `docs/FEATURES_7_12.md`, commit them to `backup/pre-ux-phase3` using `git add -A -- . ':!docs/FEATURES_7_12.md'`, then return to a clean tree. Never run `git reset --hard`, `git clean` or force-push.
- Base branch: the newest open feature branch that contains Features 1-6 and the UI redesign. If those PRs are merged, use updated `main`. Create `feat/player-ux-phase3` from it. Open the PR against the same base and say so in the PR body.
- Push after every feature. Do not merge anything.

## 1. Global requirements

- Playback state has one source of truth: the service/controller, exposed as StateFlow. UI-only state (sheet expanded or collapsed) uses `rememberSaveable`.
- Persistence: favourites in Room (already exists). Repeat and shuffle in DataStore, applied once when the controller connects. The sleep timer lives in the playback service: it survives rotation and UI recreation, but it is not restored after the process is killed (record this under known limitations).
- Offline only. No new permissions.
- Performance: no main-thread disk access. Read drag and animation state only in the layout or draw phase (`graphicsLayer {}`, `offset {}` lambdas), never in composition. Collect flows with `collectAsStateWithLifecycle`.
- Accessibility: content descriptions, 48dp touch targets, `stateDescription` on every toggle ("Shuffle on"), and a button alternative for every gesture.
- Colors only from theme tokens. Hex values are allowed only inside the theme files. Strings in `strings.xml`. Dimensions follow the existing convention.
- Handle edge-to-edge, display cutouts, gesture navigation and the 3-button bar.
- No crashes on an empty queue, a missing file or a null current item.
- Tests are pure Kotlin JUnit with fakes (no Media3, no Android). Write each feature's tests in the same commit as the feature. Skip UI and instrumented tests unless a device is already connected, and say so.

## 2. Execution order

Dependencies decide the order, not the numbers: **7, 8, 9, then 12, then 10, then 11.** Favourites (12) must be solid before the action row (10) uses the heart. Build the `PlayerActionButton` component (Feature 11) first inside Feature 10, then apply it elsewhere in Feature 11.

### Feature 7: Floating mini player
- Remove the full-width opaque container behind the mini player. The bottom navigation bar itself keeps its surface. Only the wrapper around the mini player becomes transparent.
- The mini player is a rounded card: 16-20dp corners, soft elevation, theme surface color, 12-16dp horizontal margins, floating above the bottom bar or system inset.
- Skip blur and album-art tinting in this pass (log it as a follow-up).
- One place computes the bottom inset (mini player height + margins, or 0 when hidden), for example a `CompositionLocal` provided by the host `Scaffold`. Every scrollable screen applies it through its `contentPadding`. Do not hard-code padding per screen.
- Hide the mini player when the queue is empty. Animate with slide plus fade.
- Text contrast on the card must be at least 4.5:1 in light and dark. Check the token pairs.

Accept: no black strip, content visible around the card, the last list item fully reachable.

### Feature 8: Swipe up to expand
- One `PlayerSheet` composable in the app host: collapsed = the floating mini card, expanded = full Now Playing. Use `AnchoredDraggable` with two anchors. Expansion progress (0..1) comes from its offset and follows the finger.
- Pure function `resolveSheetTarget(progress, velocity, current)` with constants in one `PlayerGestureConfig` (expand past about 35% of the distance, or a fling above about 400dp/s). Unit test it.
- Tap on the mini player expands. A chevron button on the full player collapses. On the expanded player, dragging down works from the top handle area, not from the seek bar. `BackHandler` collapses the player first.
- Visuals: album art and title scale and translate between the mini and full positions using the progress (`graphicsLayer`). The mini content fades out as the full player fades in.
- The gesture can be interrupted and reversed mid-drag. Save the expanded or collapsed state with `rememberSaveable` and restore it without animating.
- Do not recompose the screen on every drag frame.

Accept: the animation tracks the finger, can be reversed mid-gesture, and Back works.

### Feature 9: Swipe to change track
- Applies to the mini player (horizontal) and the album-art area of the full player.
- Use a 3-page window: previous, current, next. Resolve them from the player's previous and next item indices, so shuffle and repeat are respected. Do not page over the whole queue. Re-center after each settle.
- Swipe left = next, swipe right = previous. The pager only expresses an intent. The displayed item is always derived from player state. After a committed swipe, wait for the player's media-item transition. If it does not arrive within 1 second, snap the pages back to the player's truth.
- Swipe right uses `seekToPreviousMediaItem()` (always the previous item, never a restart). At the start of the queue with no previous item, bounce back. At the end with Repeat Off, swipe left bounces back. Record this in `DECISIONS.md`.
- Pure function `resolveSwipe(dx, velocity, hasPrevious, hasNext)` (commit at about 40% of the width or about 500dp/s). Unit test it. Ignore a new swipe while one is settling or within 250 ms of the last commit.
- Axis conflict with Feature 8: rely on Compose's per-orientation drag detectors and test diagonal drags so the two never fight.
- Light haptic on a committed change (the lightest type the current Compose version offers). The Next and Previous buttons stay.

Accept: reliable track changes, no accidental triggers during vertical scrolls or taps.

### Feature 12: Favourites (extend what exists)
- Audit first: Room table, repository, Favourites screen, heart toggle. Reuse the stable-identity and relinking design from v1. Add a migration and export the schema only if the schema really changes. No destructive migration.
- The repository exposes `Flow<Set<Long>>` and `Flow<List<Song>>` plus suspend toggle/add/remove, all off the main thread.
- Entry points: the heart in the Feature 10 row, "Add to favourites" / "Remove from favourites" in the song-row overflow menu, and a heart on the mini player if space allows. Skip the notification action and double-tap-on-art unless trivial. If you add double-tap, never delay a single tap.
- Favourites screen: newest first by default with the sort menu and count header from the UI redesign. Play and Shuffle at the top queue the list as the source. Empty state text: "No favourites yet - tap the heart on any song", with a simple theme-icon illustration (no external art).
- Removal from the Favourites screen or the player shows a Snackbar with Undo.
- Rows of favourited songs show a tiny, non-interactive filled heart (about 12dp) at the end of line 2. It has no touch target and never overlaps the equalizer indicator or changes row height. Put it behind one parameter, `showFavouriteIndicator`. The earlier redesign removed interactive hearts from rows, so the toggle stays in the overflow menu.
- Every heart is driven by the single favourites Flow, so all places update instantly.
- Tests: toggle, add, remove, undo, ordering, relinking behavior with a fake DAO.

Accept: favouriting from any entry point updates every other place at once, survives restarts, and the Favourites screen plays and shuffles correctly.

### Feature 10: Player action row and sleep timer
- On the full player, one row directly under the transport controls with exactly three actions: Sleep Timer, Up Next, Favourite. Equal weights (`Modifier.weight(1f)`), 24dp icons, 48dp touch targets, same alignment on small phones, tablets and landscape.
- Move the existing Up Next button into this row. Do not leave a copy elsewhere.
- Optional one-line labels. At large font scales, hide the labels or ellipsize them. Nothing may clip or overflow.
- Sleep Timer opens a bottom sheet: presets 5, 10, 15, 30, 45, 60 min, "End of current track", Custom (1-720 min), and Cancel while a timer is active. While active, show the remaining time under the icon.
- Logic in a `SleepTimerController` owned by the playback service, not the UI:
  - Uses an injectable clock and a deadline (elapsed realtime), not accumulated delays.
  - Exposes `StateFlow<SleepTimerState>` (Off, Running with remaining time, EndOfTrack). The UI ticker for the display runs only while collected. The timer itself fires regardless of the UI.
  - Fades the player volume to 0 over the last 12 seconds, then pauses and restores the volume.
  - "End of current track" uses ExoPlayer's `setPauseAtEndOfMediaItems(true)` (verify the API), and clears itself when it fires or when cancelled.
  - Starting a new timer replaces the old one. Cancel restores everything.
- Tests with a fake clock and a fake player: preset fires at the deadline, fade values, cancel restores volume, end-of-track flag set and cleared, replace behavior.

Accept: the three buttons are aligned, and the timer pauses at the right time with the screen locked.

### Feature 11: Active button highlighting
- Tokens in `ui/theme` (a `ControlStyle` or similar): active tint = primary, optional active tonal circle at 12-16% alpha, inactive = onSurface at about 60% alpha (not disabled-looking), disabled = lower alpha and non-clickable. Define a `favouriteTint` token (light and dark values, red-ish).
- One reusable `PlayerActionButton` / `ToggleIconButton`: icon, active icon, active flag, badge, content description, `stateDescription`. Use it for Shuffle, Repeat (Off inactive, All active, One active with a "1" badge), Sleep Timer (active while running), Favourite (filled when active, outlined when not), and Up Next (optional: active while its sheet is open).
- Do not rely on color alone: the glyph changes (filled vs outlined, "1" badge), or a small 4dp dot appears under the active icon.
- Animate changes: color and alpha cross-fade 150-200 ms, plus a small scale pop (about 1.0 to 1.2 to 1.0) on the favourite toggle.
- Mirror the states in the mini player wherever those controls appear. Do not add controls it does not have.
- Tests: a pure function mapping (state to visual style) if you create one.

Accept: every toggle's state is obvious at a glance in both themes and stays correct after a restart.

## 3. Final session checklist

1. `./gradlew assembleDebug testDebugUnitTest lintDebug` once. Fix errors only, and ignore warnings that existed before your changes. Use `--continue` to see all failures at once.
2. If ktlint or detekt is already configured, run it. If not, skip it.
3. If a debug-signing fallback exists, run `./gradlew assembleRelease` once to confirm R8 still works. Otherwise list it as not verified.
4. Write `docs/MANUAL_TEST.md`: steps per feature, plus the checks only a human can do: small phone, large phone, tablet or foldable, landscape, font scale 1.3-2.0, RTL, TalkBack, audio focus, headphone unplug, Bluetooth controls, lock-screen and notification controls.
5. Update `AGENTS.md`, `PROGRESS.md`, `DECISIONS.md`. The PR body must cover what changed per feature, assumptions, known limitations, exact build and test results (what passed, what was not run), and a link to `MANUAL_TEST.md`.
6. Mark the PR ready with `gh pr ready`. Do not merge.