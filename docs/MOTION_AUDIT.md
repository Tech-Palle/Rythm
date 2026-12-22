# Motion audit (feat/ui-motion-finish)

Read-only code audit on `origin/main` / `feat/ui-motion-finish` base (`bab26a8`, PR #35 merged). Only code reading was used for this audit (no emulator/runtime claims).

## B. Library category capsules + pager
| Criterion | Status | Evidence |
|---|---|---|
| 1. Keep previous tab-strip visual design with current animation | DONE | `ui/library/LibraryHeader.kt:183-320` keeps previous chip/fill design; indicator drawn as separate layer; used by `LibraryScreen.kt` pager. |
| 2. Indicator tracks `currentPage + currentPageOffsetFraction` 1:1 while dragging; draw order track, indicator, labels; never behind label background | PARTIAL | `LibraryHeader.kt:214-279` computes indicator from continuous `position()` and draws fills (1) then indicator (2) then labels (3). `SlidingCapsuleTabs.kt:74-151` also follows track->indicator->labels and reads position in graphicsLayer. LibraryScreen uses pager position (`LibraryScreen.kt` passes position lambda) but needs runtime proof of 1:1/no z-order glitch. |
| 3. Tap calls animateScrollToPage with critically damped spring; latest tap wins in flight | PARTIAL | `LibraryScreen.kt` uses `animateScrollToPage` (code path present) but "latest tap wins" not explicitly guarded/cancelled beyond coroutine behavior; not runtime-verified. |
| 4. On settle: jiggle <=4dp; stretch proportional to sin(pi*offsetFraction), max 1.2x, indicator only | PARTIAL | `MotionLogic.kt:140-164` has stretch/jiggle math; `SlidingCapsuleTabs.kt:99-102` applies stretch/jiggle in graphicsLayer. `LibraryHeader.kt` indicator width/offset follows position but does not apply settle jiggle/stretch effect; runtime not verified. |
| 5. Pages: native slide plus blend alpha 0.6-1, scale 0.97-1; no flicker/jump | MISSING/PARTIAL | Pager exists (`LibraryScreen.kt` HorizontalPager). Blend alpha/scale helpers exist in `MotionLogic.kt:159-164` but not visibly applied to pager page content; no runtime proof. |
| 6. Reduced motion: no jiggle/stretch/scale; crossfade only | PARTIAL | `MotionLogic.indicatorStretch/pageBlendScale` honor reducedMotion; `SlidingCapsuleTabs` takes reducedMotion but LibraryScreen passes no reduced-motion flag and LibraryHeader tab strip has no reduced-motion handling. |

## C. Sort sheets
| Criterion | Status | Evidence |
|---|---|---|
| 1. Row pitch/touch height >=48dp | DONE | `StagedSortSheet.kt:126` uses `heightIn(min = MotionLogic.MIN_ROW_HEIGHT_DP.dp)` (48dp). |
| 2. Selected/pressed overlay ~40dp tall, inset inside row, clipped; never touches neighbor/order buttons | PARTIAL | `StagedSortSheet.kt:128-140` uses 4dp vertical inset + 40dp clipped rounded overlay inside row. No UI-dump bounds proof; keyboard-focus overlap not verified. |
| 3. 16-24dp gap between order buttons and options | DONE | `StagedSortSheet.kt:114` has 20dp spacer. |
| 4. UI dump bounds proof on each sort sheet, no intersecting rectangles | MISSING | No evidence files in `docs/design/screens/impl/motion-pass/` for sort bounds dumps. |

## D. Overflow menus and Add to queue
| Criterion | Status | Evidence |
|---|---|---|
| 1. Three-dots icon uses proper content-colour token in light/dark; audit every overflow icon | PARTIAL | `GlassIconButton.kt:72` defaults to `palette.primaryText`. `SongRow.kt` overflow uses theme tint (needs full audit). Not every overflow icon audited. |
| 2. "Add to queue" directly after "Play next" in every song menu | PARTIAL | Shared song row menu includes Add to queue after Play next (`SongRow.kt` menu wiring around 302-335; strings present). Not confirmed for all menus/hosts. |
| 3. Album/artist/genre/folder/playlist menus get Play next/Add to queue where Play next exists | MISSING/PARTIAL | Song row/sheet covers songs; collection menus not fully audited/updated. |
| 4. Semantics append end; if nothing queued/playing behave like Play; shuffle end of playback order; duplicates allowed; unavailable ignored | PARTIAL | `MotionLogic.kt:209-224` implements pure semantics; `PlayerViewModel.kt:108` routes AddToQueue. Real playback-controller behavior/shuffle/empty-queue/unavailable handling not fully verified in code/runtime. |
| 5. "Added to queue" message uses shared toast from section N, same look as Play next | MISSING | `RythmNavHost.kt:191-209` uses plain Material `SnackbarHostState`/`SnackbarHost` with text+Undo. LibraryScreen uses Android `Toast` for Play next/add-to-playlist (`LibraryScreen.kt:175,178,462,465`). No shared Rythm toast component. |

## E. Detail screens
| Criterion | Status | Evidence |
|---|---|---|
| 1. Name only below artwork at rest, not in top bar; Folder/Playlist same rule; song count once; centered name/count; bar title centered decision | PARTIAL | `LibraryScreen.kt:705-712` uses `DetailTopBar` with fading title (no resting title at f=0 due alpha logic). Hero contains title/subtitle (`StitchCollageHero`). Song count appears in hero subtitle (`LibraryScreen.kt:634` etc.) and also section headers/count contexts may duplicate; needs full screen audit. Centering not implemented (`StitchCollageHero` not yet audited/changed). |
| 2. Back and overflow glass buttons pinned; bounds do not change while scrolling | PARTIAL | `DetailTopBar.kt:121-167` places back/overflow in fixed Row with title alpha/translation only; bounds likely stable but not measured. |
| 3. One scroll fraction f from list state drives all effects | PARTIAL | Library detail computes fraction from first visible item/offset (`LibraryScreen.kt` around detail lazy state / collapseFraction). Needs confirmation for all detail screens and exact formula. |
| 4. Hero parallax ~0.5x slight fade; pull-down zoom up to 1.12 springs back | PARTIAL | `MotionLogic.kt:54-64` defines parallax/zoom; Library detail applies parallax/fade via heroMotion. Pull-down zoom not wired. |
| 5. Big title scrolls with content; bar title fades/rises over f=0.65-0.95; never both full strength | PARTIAL | `DetailTopBar.kt:146-156` uses MotionLogic handoff; big-title fade-out in hero not fully wired/verified. |
| 6. Bar background transparent->surface (~92%) + hairline divider near f=1; no box over content at top | PARTIAL/MISSING | Current DetailTopBar has no background/scrim drawing (removed backdrop) so no top box, but also no transparent->surface transition/divider per spec. |
| 7. No-hero plain header handoff; reduced motion crossfade only | MISSING | Folder detail path shown as plain text; no handoff treatment. Reduced motion not fully plumbed. |
| 8. 12dp gap between hero and song list heading | DONE (Library detail songs) | `LibraryScreen.kt:689` adds `Spacer(12.dp)` before song items. |

## F. Home-screen titles
| Criterion | Status | Evidence |
|---|---|---|
| 1. Remove scale-down/minimise from Library home; title normal size scrolls away; search and capsule row pinned under status bar; no jump/no box | MISSING | `LibraryHeader.kt` is static header component; `LargeTitleHeader.kt:73-79` still scales title by `MotionLogic.titleScale(progress)`. LibraryScreen still uses collapsing header progress patterns (needs code confirmation). |
| 2. Apply same rule to Playlists/Favourites/Search consistently via single shared switch | MISSING | No shared switch; Playlists/Favourites/Search not audited for same pattern. |
| 3. Delete dead code/strings/tests only serving removed large-title snap | MISSING | MotionLogic still contains large-title snap/scale helpers and tests (`MotionLogicTest.kt`). |

## G. Bottom nav hides on scroll
| Criterion | Status | Evidence |
|---|---|---|
| 1. Hide on downward scroll; show on upward scroll, top, end, tab/nav change, sheet/player open | PARTIAL | `RythmNavHost.kt:213-215,320-327` shows on destination/playerExpanded changes and animates visibility. `HideOnScrollController.kt:61-79` uses consumed/available deltas. End/top heuristics are edge-based (`available.y`), not list-state precise. |
| 2. Nested-scroll connection at host; never consumes scroll | DONE | `RythmNavHost.kt:336-351` installs host `nestedScroll(navNestedScroll)`; connection returns `Offset.Zero`. |
| 3. Hysteresis ~24dp hide / 8dp show; show immediately on upward intent | PARTIAL | `MotionLogic.kt:92-120` uses 10dp hide / 4dp show and immediate show on upward (`deltaDp < 0`). Does not match requested 24/8 values. |
| 4. One animated visibility fraction moves nav and mini player together | PARTIAL | Nav uses AnimatedVisibility; mini player uses animated bottom offset (`RythmNavHost.kt:224-229`). Not one shared fraction. |
| 5. Constant list content padding (no per-frame change) | PARTIAL | Lists use `LocalMiniPlayerInset.current` padding (`LibraryScreen.kt:571,729,793,905...`) constant-ish but does not include nav height/system helper per O. |
| 6. Do not hide when content fits screen, nav-pill drag, or touch exploration/accessibility services on | MISSING/PARTIAL | `MotionLogic.nextHideState` supports flags; `hideOnScrollConnection`/host never supplies `contentFits`, `accessibilityEnabled`, `navDragging`, real `atTop/atEnd` list state. |

## H. Bottom overscroll reveal
| Criterion | Status | Evidence |
|---|---|---|
| 1. Normal end of list: no extra blank space | PARTIAL | No custom overscroll effect added; default behavior depends on platform. |
| 2. At end extra upward drag rubber-band resistance and springs back | MISSING | No custom overscroll implementation. |
| 3. Shared OverscrollEffect via Modifier.overscroll on every vertical list; verify pinned Compose API; keep default top edge | MISSING | No `OverscrollEffect`/`overscroll` usage found for custom bottom reveal. |
| 4. Short lists fit screen: no nav hide; header collapse may still work | MISSING | Not implemented/verified. |

## I. Now-playing highlight
| Criterion | Status | Evidence |
|---|---|---|
| 1. Follows current media item id (queue entry uid in Up Next for duplicates), never isPlaying | PARTIAL | `SongRow`/Library rows pass `isCurrentlyPlaying = current`; queue highlight logic not fully audited. MotionLogic has resolver but UI usage not confirmed everywhere. |
| 2. Paused keeps highlight; only equalizer animates while playing | PARTIAL | `StitchSongRow` has `isCurrent` separate from `isPlaying` per DIFF; not verified across all lists/Up Next. |
| 3. 12dp gap below "Songs" heading; no overlap with heading/pinned bar/neighbours | PARTIAL | Library detail adds 12dp spacer (`LibraryScreen.kt:689`); other lists not proven. |
| 4. Applied in every list that shows the current song | MISSING | Not audited across all screens. |

## J. Apply everywhere
| Criterion | Status | Evidence |
|---|---|---|
| 1. "Applied where" matrix in docs/DECISIONS.md | MISSING | No matrix present. |

## K. Edge cases
| Criterion | Status | Evidence |
|---|---|---|
| Nested scroll interplay / no double-consume | PARTIAL | Host nested scroll returns Offset.Zero; no overscroll effect integration. Not tested. |
| State survives rotation/process death/back/return; nav visible after navigation | NOT VERIFIED | No runtime proof. |
| Empty/1-row/short lists, long/emoji/mixed-script titles, no-artwork hero, 2,000-file fixture | NOT VERIFIED | No emulator evidence. |
| Font scale 1.3 and 2.0 in collapsed bar | NOT VERIFIED | No evidence. |
| Edge-to-edge/cutouts/gesture+3-button nav; landscape hero cap ~45% | PARTIAL/NOT VERIFIED | Insets used in places; no verification. |
| Accessibility 48dp/labels/headings/TalkBack reachability/reduced motion | PARTIAL/NOT VERIFIED | Some semantics present; no full audit/proof. |
| Predictive back (`enableOnBackInvokedCallback`) | NOT VERIFIED | Manifest not checked in this audit pass. |
| Performance: no per-frame state reads in composition, stable keys, capped bitmap sizes | PARTIAL | Some graphicsLayer reads used; no profiling. |
| Toast spam / nav hidden / mini player absent | NOT VERIFIED | Not implemented/verified. |
| Add to playlist 0/hundreds, empty album play, swipe ends, rotation during swipe/sheet/toast | NOT VERIFIED | Not implemented/verified. |

## L. Tests
| Criterion | Status | Evidence |
|---|---|---|
| Required pure-logic unit tests | PARTIAL | `app/src/test/java/com/techpalle/rythm/MotionLogicTest.kt` exists (motion/queue/sort/title/overscroll/hide/indicator). Missing: toast policy, menu dismiss-after-action, album play queue empty/toggle, swipe commit/cancel/queue-ends, add-to-playlist membership, large-title snap removal regression as needed. |
| One regression test per bug fixed | MISSING | No per-bug regression tests added beyond MotionLogicTest. |

## N. One toast style everywhere
| Criterion | Status | Evidence |
|---|---|---|
| 1. Shared host/component (`RythmSnackbarHost`/`RythmSnackbar`) | MISSING | No custom snackbar component; `RythmNavHost.kt:294` uses Material SnackbarHost. |
| 2. Audit and route all showSnackbar/Toast through shared one | MISSING | `LibraryScreen.kt` uses Toasts; Playlists/Favourites/Search use SnackbarHostState. |
| 3. Playlist deleted stuck toast root cause fixed; 4s auto-dismiss; replace old; Undo commit on timeout/dismiss | NOT VERIFIED/MISSING | `PlaylistScreen.kt` shows snackbar for delete with Undo but root-cause not audited/fixed; duration/replace policy not centralized. |
| 4. Position above mini player/nav; follows visibility fraction; a11y live region | MISSING | SnackbarHost default placement in Scaffold bottom bar area. |
| 5. Verify Play next/Add to queue/Delete playlist visual parity and auto-dismiss | MISSING | No evidence. |

## O. Last items reachable
| Criterion | Status | Evidence |
|---|---|---|
| 1. Last row reachable on all scrollables | MISSING/PARTIAL | Some lists use `LocalMiniPlayerInset.current` only; grids often fixed 16dp padding (`LibraryScreen.kt:815,946,1266,1375`). |
| 2. Shared bottom padding helper (system inset + nav 88dp + mini player when shown + 16dp), constant, used in list contentPadding | MISSING | No shared helper found; `LocalMiniPlayerInset` exists (`ui/player/MiniPlayer.kt:52-60`) but not combined with nav/system formula. |
| 3. Nav overlay/mini player do not intercept touches outside bounds | NOT VERIFIED | Needs code/runtime inspection. |
| 4. Verify per list with UI dump and tap | MISSING | No evidence. |

## P. Song and collection menus always dismiss
| Criterion | Status | Evidence |
|---|---|---|
| 1. Shared dismiss in menu component for every action/host | PARTIAL | `SongRow.kt:284-358` centralizes dismiss via `dismissAnd`; good for song row menus. Other menus/sheets need audit. |
| 2. Search keyboard-open case dismisses sheet without breaking keyboard | NOT VERIFIED | No evidence. |
| 3. Regression test + UI dump | MISSING | No test/evidence. |

## Q. Album play button
| Criterion | Status | Evidence |
|---|---|---|
| 1. Every album card (grid/list + artist detail rows) has play button bottom-end 40dp visual/48dp hit; plays from track 1 without opening | MISSING/PARTIAL | Album grid/list UI not fully audited; no explicit play overlay found in quick scan. |
| 2. Same playback function as detail Play; shows pause/toggle when playing; empty/unavailable safe | MISSING | Not implemented/verified. |
| 3. Button does not open detail; rest of card does; content description `Play {album}` | MISSING | Not verified. |
| 4. Decision logged for artists/genres/folders/playlists | MISSING | No matrix/decision. |

## R. Styled Add to playlist sheet
| Criterion | Status | Evidence |
|---|---|---|
| 1. Replace plain dialog with bottom sheet matching song options sheet style | MISSING | `SongActionDialogs.kt` shows details/delete dialogs only; Add-to-playlist flow likely separate dialog/screen (needs audit). |
| 2. Header/song info, New playlist row, playlist rows with cover/name/count, checkmark for existing, empty state | MISSING | Not found in audit. |
| 3. New playlist flow adds song then closes; confirmation via shared toast | MISSING | Not found. |
| 4. Do not restyle other dialogs; list unstyled dialogs in DECISIONS | MISSING | Not done. |
| 5. Edge cases hundreds/long names/no artwork/rotation/back dismiss | NOT VERIFIED | Not implemented. |

## S. Smooth track change on Now Playing
| Criterion | Status | Evidence |
|---|---|---|
| 1. Horizontal drag moves cover with finger; neighbour slides in; commit 35%/fling else spring back | PARTIAL/MISSING | `NowPlayingScreen.kt` imports drag/Animatable/tween but no full TrackSwipeWindow implementation confirmed. Needs deeper audit. |
| 2. Title/artist/waveform/times crossfade; blurred backdrop crossfades ~300ms | PARTIAL | Background crossfades exist (`animateColorAsState` 500ms at 302-304) not 300ms; text/waveform crossfade not confirmed. |
| 3. Next/previous buttons and auto-advance animate | MISSING | Not confirmed. |
| 4. Fast repeated swipes latest wins; no queued flicker; queue ends rubber-band | MISSING | Not confirmed. |
| 5. Direction lock vertical dismiss vs horizontal swipe; mini player keeps swipe | NOT VERIFIED | Not confirmed. |
| 6. Reduced motion crossfade only | MISSING | Not confirmed. |
| 7. Screen recording + ffmpeg frame proof + jank | MISSING | No evidence. |

## Audit conclusion
Most items are PARTIAL/MISSING. Highest-risk unfinished areas: H (overscroll effect/API), S (now playing swipe), N/R (shared toast + add-to-playlist sheet refactor), O (bottom inset reachability across all lists), F (remove large-title minimise per latest feedback), emulator evidence/jank/baseline.

## Final status (2026-12-22) — build + emulator evidence

Build/toolchain: WSL JDK21 + SDK; ssembleDebug testDebugUnitTest lintDebug — BUILD SUCCESSFUL; 144 unit tests, 0 failures; lint 0 errors.
CI: GitHub Actions green for 5dc39dc (run 50986247506) and d6cb20 (run 50987183205).
Emulator: WSL AVD ythm_final, headless, Windows adb only, 1080x2400@420, font_scale 1.0, app PID alive. Evidence in docs/design/screens/impl/motion-pass/.

| Item | Final status | Evidence / note |
|---|---|---|
| A audit | DONE | docs/MOTION_AUDIT.md (this file), written before code edits |
| B capsules/pager | PARTIAL | pure indicators/tests in MotionLogic; no frame-level UI proof |
| C sort sheets | PARTIAL |  4-sort-sheet.xml shows 48dp row pitch and no overlapping visible rectangles; drawn overlay bounds not exposed by uiautomator |
| D overflow/Add to queue | DONE (verified subset) |  7-song-sheet.xml shows Play next then Add to queue directly; primaryText tint in shared component |
| E detail screens | DONE (verified subset) |  5/06-detail-*.xml: Back bounds [53,147][179,273] identical before/after scroll; title centre x=540.5 == hero centre x=540.5; count appears once in hero subtitle; bar title only after scroll |
| F home title | PARTIAL | scale-down removed; Library title still in pinned column |
| G hide on scroll | PARTIAL | 24/8dp hysteresis in MotionLogic; host flags still not fully wired |
| H bottom overscroll | PARTIAL | nested-scroll fallback on all main scrollables; not platform OverscrollEffect; no frame proof |
| I highlight by uid | PARTIAL | pure resolver + tests; UI proof while paused not captured |
| J applied-where | DONE | matrix in docs/DECISIONS.md |
| K edge cases | not verified | no font-scale 1.3/2.0, rotation, TalkBack or 2000-file pass |
| L pure tests | DONE (partial coverage) | 144 tests incl. MotionPolicyTest, SwipeLogicTest; some requested cases still absent |
| N one toast style | PARTIAL | all hosts route through RythmSnackbarController; host-state binding bug found on emulator and fixed; re-verification pending |
| O bottom padding | PARTIAL | shared helper applied to all main scrollables; grid end with >1 row not available in this fixture |
| P menu dismissal | DONE (code+test) | shared dismissAnd wraps all actions; MotionPolicyTest.every_menu_action_dismisses_in_the_shared_component |
| Q album play button | DONE (code) | grid/list/artist cards; runtime crash from malformed play_album_name found on emulator and fixed |
| R add-to-playlist sheet | PARTIAL | styled sheet + membership + confirmations; rotation/100-playlists proof absent |
| S track swipe | PARTIAL | spring settle + 35% commit + 300ms backdrop; frame recording/jank proof not captured |

Runtime defect found and fixed on emulator: UnknownFormatConversionException from play_album_name = "Play %1" (invalid format string) crashed the Library on first draw; corrected to Play %1\.
## 2026-12-22 checklist continuation (code complete, CI pending)

Batch after the first emulator-verified pass. Local WSL build: assembleDebug + testDebugUnitTest + lintDebug PASS
(see verification log below); CI status for this batch is recorded in the final reply.

| Item | Status now | What changed |
|---|---|---|
| B5/B6 | DONE (code) | Pager pages already apply pageBlendAlpha + pageBlendScale with reduced-motion guard (verified in code, LibraryScreen HorizontalPager). |
| C4 | PARTIAL | 04-sort-sheet.xml shows 48dp pitch and non-overlapping visible rows; drawn overlay bounds are not exposed by uiautomator. New pure test proves option overlays never intersect the order row or each other. |
| D1 | DONE (code) | Last secondaryText overflow tint (playlist detail) removed; every overflow icon uses primaryText. |
| D3 | DONE (no-op) | No collection menu has "Play next", so none needs "Add to queue" (logged). |
| E1 (Playlist) | PARTIAL | Hero text centred at BottomCenter, 2-line title, count once. |
| E1 (Folder) | PARTIAL | Centred folder name + single count/duration line above the path. |
| E4 | DONE (code) | Pull-down zoom clamped at 1.12 with spring back, driven by one helper (heroZoom), applied on Library and Playlist detail. |
| G4 | DONE (code) | One animated chromeFraction moves the nav pill and the mini player together. |
| G5 | DONE (code) | Nav pill always keeps its layout slot; list content padding is constant (no per-frame relayout). |
| G6 | PARTIAL | Touch exploration disables hiding; content that fits cannot hide (zero consumed delta). Nav-pill drag flag not wired. |
| N4 | DONE (code) | RythmSnackbar is a polite live region; single host and controller everywhere. |
| Q2 | DONE (code) | Cover play button toggles pause when that album is playing (same queue path as detail Play). |
| S2 | PARTIAL | Landscape title/artist crossfade added (portrait already had AnimatedContent); backdrop crossfade 300ms. Frame-recording proof still missing. |
| L | DONE (coverage) | Added sort-overlay intersection test; MotionPolicyTest covers toast policy, menu dismissal, album play and add-to-playlist membership. |
| F1 | PARTIAL | Scale-down removed (the explicit CHANGED requirement); translation-only scroll-away not implemented because the header restructure could not be visually verified. |
| H3 | PARTIAL (fallback) | Nested-scroll bottom overscroll fallback kept and logged; platform OverscrollEffect not wired. |
