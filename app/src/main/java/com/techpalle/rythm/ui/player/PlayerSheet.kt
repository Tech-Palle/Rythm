package com.techpalle.rythm.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.techpalle.rythm.ui.player.VinylDiscSwapLogic
import com.techpalle.rythm.ui.player.PlayerEvent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.techpalle.rythm.R
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.SleepTimerState
import com.techpalle.rythm.playback.UpNextLogic
import com.techpalle.rythm.playback.TrackWindow
import com.techpalle.rythm.ui.theme.CinemaTokens

/** Fraction of the expansion past which the mini tap no longer expands the player. */
private const val TAP_EXPAND_LIMIT = 0.25f

/** How opaque the app content behind the morphing card becomes, at most. */
private const val SCRIM_MAX_ALPHA = 0.36f

/** The default Material navigation bar height, used until the real bar is measured. */
// 68dp bar + 10dp top + 10dp bottom padding; system nav inset is added separately.
private const val DEFAULT_NAV_BAR_DP = 88f

/**
 * Swipe-up player hosted over the whole app: collapsed it is the floating mini card, expanded
 * the full Now Playing screen. One continuous 0..1 progress value drives everything, so a drag
 * moves the card, its artwork and the expanded page together, every frame.
 *
 * The artwork is a single composable drawn between the two layouts, which is why the transition
 * never swaps or reloads an image. Both layers are laid out from the same [PlayerGeometry], and
 * the progress is read only in layout/draw lambdas so dragging does not recompose the app.
 *
 * [bottomBarHeightPx] is the measured navigation bar height: the mini card floats this far above
 * the screen bottom, while the expanded card covers the bar completely.
 */
@Composable
fun PlayerSheet(
    state: PlayerUiState,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean,
    onToggleFavourite: (Long) -> Unit,
    sleepTimerState: SleepTimerState = SleepTimerState.Off,
    bottomBarHeightPx: Float = 0f,
    miniCollapse: Float = 0f,
    showMiniPlayer: Boolean = true,
    playerSkinName: String = "FULL_BLEED",
    onExpandedChange: (Boolean) -> Unit = {},
    onTrackOptions: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (state.currentSong == null || state.queue.isEmpty()) return

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    val activeSkin = playerSkinFor(playerSkinName)
    var vinylSwapDirection by remember { mutableIntStateOf(-1) }
    val wrappedOnEvent: (PlayerEvent) -> Unit = { event ->
        when (event) {
            PlayerEvent.Next -> vinylSwapDirection = -1
            PlayerEvent.Previous -> vinylSwapDirection = 1
            else -> Unit
        }
        onEvent(event)
    }
    val morph = remember(scope) { PlayerMorphState(scope) }

    // System bars only: the player must not resize when a dialog opens the keyboard.
    val bars = WindowInsets.systemBars
    val safe = WindowInsets.safeDrawing
    val statusTop = bars.getTop(density).toFloat()
    val bottomInset = bars.getBottom(density).toFloat()
    val leftInset = safe.getLeft(density, layoutDirection).toFloat()
    val rightInset = safe.getRight(density, layoutDirection).toFloat()
    // The card and the navigation bar are separate hosts. The measured bar already includes its
    // system inset; only fall back to the standard height until the host reports the real one.
    val bottomBarHeight = if (bottomBarHeightPx > 0f) {
        bottomBarHeightPx
    } else {
        bottomInset + with(density) { DEFAULT_NAV_BAR_DP.dp.toPx() }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val rootWidth = constraints.maxWidth.toFloat()
        val rootHeight = constraints.maxHeight.toFloat()
        val fontScale = density.fontScale
        val geometry = remember(
            rootWidth,
            rootHeight,
            statusTop,
            bottomInset,
            leftInset,
            rightInset,
            bottomBarHeight,
            density.density,
            fontScale,
            miniCollapse,
        ) {
            PlayerGeometry(
                rootWidth = rootWidth,
                rootHeight = rootHeight,
                statusTop = statusTop,
                bottomInset = bottomInset,
                leftInset = leftInset,
                rightInset = rightInset,
                bottomBarHeight = bottomBarHeight,
                density = density.density,
                fontScale = fontScale,
                miniCollapse = miniCollapse,
            )
        }
        morph.travelPx = geometry.travelPx

        // The frame is derived once per progress change and only read in layout/draw lambdas.
        val frameState = remember(geometry) { derivedStateOf { geometry.frameAt(morph.progress) } }
        val frame = remember(frameState) { { frameState.value } }
        val composeExpanded by remember { derivedStateOf { morph.progress > 0f } }
        val miniHide by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (showMiniPlayer) 0f else 1f,
            animationSpec = androidx.compose.animation.core.tween(durationMillis = 180),
            label = "miniHide",
        )
        val showMini by remember(showMiniPlayer) {
            derivedStateOf { (showMiniPlayer || miniHide < 0.99f) && morph.progress < PlayerGestureConfig.MINI_CONTENT_FADE_END + 0.03f }
        }
        val backEnabled by remember { derivedStateOf { morph.progress > 0.5f } }
        val tapExpandEnabled by remember {
            derivedStateOf { morph.progress < TAP_EXPAND_LIMIT }
        }

        var expandedSaved by rememberSaveable { mutableStateOf(false) }
        var restored by remember { mutableStateOf(false) }
        LaunchedEffect(geometry) {
            if (!restored) {
                restored = true
                if (expandedSaved) morph.snapTo(expanded = true)
            }
        }
        LaunchedEffect(morph.expandedTarget, restored) {
            // Do not overwrite the saved value before the restore snap runs.
            if (restored) {
                expandedSaved = morph.expandedTarget
                onExpandedChange(morph.expandedTarget)
            }
        }

        BackHandler(enabled = backEnabled, onBack = morph::collapse)

        val song = state.currentSong
        val window = remember(state.queue, state.playbackOrder, state.currentIndex, state.repeat) {
            UpNextLogic.resolveTrackWindow(
                queue = state.queue,
                playbackOrder = state.playbackOrder,
                currentIndex = state.currentIndex,
                repeat = state.repeat,
            )
        }

        // One artwork-swipe holder per track: the key change resets the offset in the
        // same composition as the new artwork, so a committed swipe never flickers.
        val artworkSwipe = remember { ArtworkSwipeState() }

        // Read once in the composition; the draw phase only interpolates between the two.
        val palette = com.techpalle.rythm.ui.theme.libraryPalette()
        val miniSurface = palette.miniFill
        val expandedSurface = MaterialTheme.colorScheme.surfaceContainerLow
        val miniBorder = palette.glassBorder
        val miniHighlight = palette.glassHighlight
        val interaction = remember { MutableInteractionSource() }

        // Scrim over the app content: transparent when collapsed, so the mini card still floats.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = frame().progress * SCRIM_MAX_ALPHA }
                .background(androidx.compose.ui.graphics.Color.Black),
        )

        // One clipped card: surface, page, artwork and mini bar all live inside it, so nothing
        // paints outside the card's rounded bounds while it morphs. The drag and the tap are
        // ancestors of the content, so buttons keep receiving their own taps.
        Box(Modifier.fillMaxSize().onPlayerSheet(frame)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = frame().progress
                        if (p < 0.01f) {
                            alpha = 1f - miniHide
                            translationY = miniHide * 140.dp.toPx()
                        }
                    }
                    .draggable(
                        state = morph.draggableState,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity -> morph.settle(velocity, density.density) },
                    )
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = tapExpandEnabled && showMiniPlayer,
                    ) {
                        morph.expand()
                    },
            ) {
                // Card surface. Colour and corners are interpolated in the draw phase.
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val p = frame().progress
                            val radius = frame().sheetCorner.toPx()
                            val color = lerp(miniSurface, expandedSurface, p)
                            drawRoundRect(
                                color = color,
                                cornerRadius = CornerRadius(radius, radius),
                                size = size,
                            )
                            // Border fades out as the card expands to full screen.
                            val borderAlpha = (1f - p).coerceIn(0f, 1f)
                            if (borderAlpha > 0.01f) {
                                val stroke = 1.dp.toPx()
                                val inset = stroke / 2f
                                drawRoundRect(
                                    color = miniBorder.copy(alpha = miniBorder.alpha * borderAlpha),
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    cornerRadius = CornerRadius((radius - inset).coerceAtLeast(0f), (radius - inset).coerceAtLeast(0f)),
                                    style = Stroke(width = stroke),
                                )
                            }
                        },
                )

                // Portrait backdrop: artwork-derived gradient behind expanded content only.
                // Mini/collapsed state keeps the plain card surface (no artwork/gradient).
                // Classic has no backdrop; Cinema uses the full-bleed artwork itself as backdrop.
                if (!geometry.isLandscape && composeExpanded) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = frame().progress }) {
                        when {
                            playerSkinName == "CLASSIC" -> Box(Modifier.fillMaxSize().background(CinemaTokens.Obsidian))
                            playerSkinName == "CINEMA" -> Unit
                            activeSkin.isRealistic -> Box(Modifier.fillMaxSize().background(CinemaTokens.Obsidian))
                            else -> CinemaPageBackground(
                                songId = song.id,
                                artworkUri = song.artworkUri,
                                transitionDurationMs = if (playerSkinName == "VINYL") 650 else 300,
                            )
                        }
                    }
                }
                if (!geometry.isLandscape && playerSkinName == "CINEMA") {
                    CinemaArtworkBackdrop(
                        artworkUri = song.artworkUri,
                        geometry = geometry,
                        frame = frame,
                    )
                }

                // The one shared artwork and the full page content, in the order that keeps the
                // landscape layout identical: landscape draws its opaque page background under
                // the square cover, portrait draws the cover under the transparent page.
                val artworkLayer: @Composable () -> Unit = {
                    when (playerSkinName) {
                        "VINYL" -> VinylSharedArtwork(
                            songId = song.id,
                            artworkUri = song.artworkUri,
                            playing = state.isPlaying,
                            frame = frame,
                            swipe = artworkSwipe,
                            window = window,
                            swapDirection = vinylSwapDirection,
                        )
                        "CINEMA" -> SharedArtwork(
                            artworkUri = song.artworkUri,
                            window = window,
                            swipe = artworkSwipe,
                            requestSizePx = artworkRequestSizePx(geometry.expandedArtSize),
                            frame = frame,
                            isPortrait = !geometry.isLandscape,
                            alpha = { 1f - frame().progress },
                            fallbackColor = if (geometry.isLandscape) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                CinemaTokens.Graphite
                            },
                        )
                        else -> SharedArtwork(
                            artworkUri = song.artworkUri,
                            window = window,
                            swipe = artworkSwipe,
                            requestSizePx = artworkRequestSizePx(geometry.expandedArtSize),
                            frame = frame,
                            isPortrait = !geometry.isLandscape,
                            corner = if (playerSkinName == "CLASSIC" && !geometry.isLandscape) {
                                { CinemaTokens.RadiusSmall }
                            } else {
                                null
                            },
                            // Realistic skins draw their own hero; the shared artwork only carries
                            // the mini-card -> full-player morph and fades as the skin page arrives.
                            alpha = {
                                if (activeSkin.isRealistic) {
                                    (1f - frame().progress).coerceIn(0f, 1f)
                                } else {
                                    1f
                                }
                            },
                            fallbackColor = if (geometry.isLandscape) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                CinemaTokens.Graphite
                            },
                        )
                    }
                }
                val pageLayer: @Composable () -> Unit = {
                    if (composeExpanded) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .playerPage(frame, alpha = { frame().expandedAlpha }),
                        ) {
                            // All skins use the default Now Playing layout; only the artwork,
                            // backdrop and control shapes vary per skin.
                            NowPlayingContent(
                                state = state,
                                artworkSwipe = artworkSwipe,
                                onMoreOptions = onTrackOptions,
                                positionMs = positionMs,
                                onEvent = wrappedOnEvent,
                                isFavourite = isFavourite,
                                onToggleFavourite = onToggleFavourite,
                                sleepTimerState = sleepTimerState,
                                onCollapse = morph::collapse,
                                geometry = geometry,
                                skinName = playerSkinName,
                            )
                        }
                    }
                }

                if (geometry.isLandscape) {
                    // Landscape keeps its previous draw order: the page's own opaque background
                    // is under the shared square cover.
                    pageLayer()
                    artworkLayer()
                } else {
                    artworkLayer()
                    pageLayer()
                }

                // Mini bar content. The horizontal track swipe inside the title area wins
                // horizontal drags, so the dominant axis decides the gesture.
                if (showMini) {
                    val collapsed = miniCollapse.coerceIn(0f, 1f)
                    val miniCardHeightDp = MINI_CARD_HEIGHT_DP + (MINI_COLLAPSED_HEIGHT_DP - MINI_CARD_HEIGHT_DP) * collapsed
                    val miniArtSizeDp = MINI_ART_SIZE_DP + (MINI_COLLAPSED_ART_DP - MINI_ART_SIZE_DP) * collapsed
                    val miniArtInsetDp = MINI_ART_INSET_DP + (MINI_COLLAPSED_ART_INSET_DP - MINI_ART_INSET_DP) * collapsed
                    MiniPlayerContent(
                        state = state,
                        window = window,
                        onEvent = wrappedOnEvent,
                        alpha = { frame().miniAlpha },
                        cardHeightDp = miniCardHeightDp,
                        artSizeDp = miniArtSizeDp,
                        artInsetDp = miniArtInsetDp,
                        accentColor = palette.accent,
                        titleColor = palette.primaryText,
                        subtitleColor = palette.secondaryText,
                        iconColor = palette.primaryText,
                    )
                    MiniProgressBar(
                        positionMs = positionMs,
                        durationMs = state.durationMs,
                        songId = song.id,
                        alpha = { frame().miniAlpha },
                        trackColor = palette.progressTrack,
                        accentColor = palette.accent,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * The single artwork: one request, one composable, positioned by the current morph frame.
 * While a horizontal swipe is active the cover follows the finger and the neighbour
 * cover slides in from the matching side.
 */
@Composable
private fun SharedArtwork(
    artworkUri: String?,
    window: TrackWindow,
    swipe: ArtworkSwipeState,
    requestSizePx: Int,
    frame: () -> PlayerFrame,
    isPortrait: Boolean,
    corner: (() -> Dp)? = null,
    alpha: () -> Float = { 1f },
    fallbackColor: Color,
) {
    val context = LocalContext.current
    fun artRequest(uri: String?) = ImageRequest.Builder(context)
        .data(uri ?: R.drawable.default_artwork)
        .size(requestSizePx)
        .precision(Precision.INEXACT)
        .crossfade(false)
        // A missing or stale artwork URI never leaves the cover blank/grey.
        .placeholder(R.drawable.default_artwork)
        .error(R.drawable.default_artwork)
        .fallback(R.drawable.default_artwork)
        .build()
    val request = remember(artworkUri, requestSizePx) { artRequest(artworkUri) }
    // Neighbour requests exist only while a swipe is active (composition-level flag).
    val prevRequest = if (swipe.active) {
        remember(window.previous?.uid, requestSizePx) { artRequest(window.previous?.artworkUri) }
    } else {
        null
    }
    val nextRequest = if (swipe.active) {
        remember(window.next?.uid, requestSizePx) { artRequest(window.next?.artworkUri) }
    } else {
        null
    }
    val description = stringResource(R.string.album_art)
    Box(Modifier.fillMaxSize()) {
        val artModifier = Modifier
            .playerArt(frame, corner = corner, alpha = alpha)
            // 24dp rounded-square cover with a 1dp ivory border and soft shadow
            // in BOTH orientations (the landscape design uses ring-1 + shadow-2xl).
            // Shadow strength follows morph progress and is read in the draw phase.
            .graphicsLayer {
                shadowElevation = 24.dp.toPx() * frame().progress
                ambientShadowColor = Color.Black.copy(alpha = 0.25f)
                spotShadowColor = Color.Black.copy(alpha = 0.25f)
                shape = RoundedCornerShape(corner?.invoke() ?: frame().artCorner)
                clip = false
            }
            .drawWithContent {
                drawContent()
                val stroke = 1.dp.toPx()
                val inset = stroke / 2f
                drawRoundRect(
                    color = CinemaTokens.Ivory.copy(alpha = 0.20f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius((corner?.invoke() ?: frame().artCorner).toPx(), (corner?.invoke() ?: frame().artCorner).toPx()),
                    style = Stroke(width = stroke),
                )
            }
        // Neighbour covers sit exactly one artwork width to each side; the current
        // cover's translation is the finger offset (draw-phase reads only).
        if (prevRequest != null) {
            AsyncImage(
                model = prevRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = artModifier
                    .graphicsLayer { translationX = swipe.offsetPx - size.width }
                    .background(fallbackColor),
            )
        }
        if (nextRequest != null) {
            AsyncImage(
                model = nextRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = artModifier
                    .graphicsLayer { translationX = swipe.offsetPx + size.width }
                    .background(fallbackColor),
            )
        }
        AsyncImage(
            model = request,
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = artModifier
                .graphicsLayer { translationX = swipe.offsetPx }
                .background(fallbackColor),
        )
    }
}

@Composable
private fun VinylSharedArtwork(
    songId: Long,
    artworkUri: String?,
    playing: Boolean,
    frame: () -> PlayerFrame,
    swipe: ArtworkSwipeState,
    window: TrackWindow,
    swapDirection: Int = -1,
) {
    val animationsEnabled = com.techpalle.rythm.ui.theme.rememberAnimationsEnabled()
    val rotation = remember { Animatable(0f) }
    val swapProgress = remember { Animatable(0f) }
    var currentSongId by remember { mutableLongStateOf(songId) }
    var currentUri by remember { mutableStateOf(artworkUri) }
    var incomingSongId by remember { mutableLongStateOf(-1L) }
    var incomingUri by remember { mutableStateOf<String?>(null) }
    var swapping by remember { mutableStateOf(false) }
    var direction by remember { mutableIntStateOf(swapDirection) }
    var pendingFingerDirection by remember { mutableIntStateOf(0) }

    LaunchedEffect(swipe.committedDirection) {
        if (swipe.committedDirection != 0) pendingFingerDirection = swipe.committedDirection
    }

    // Needle: weighted swing that lifts before a disc change and settles onto the new disc.
    val needleAngle by animateFloatAsState(
        targetValue = VinylDiscSwapLogic.tonearmDegrees(playing, swapping || swipe.dragging || swipe.active),
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.80f, stiffness = 160f, visibilityThreshold = 0.05f)
        } else {
            tween(0)
        },
        label = "vinylNeedle",
    )

    // Record keeps spinning during a slow finger drag; stops only for an actual disc change
    // or pause, then resumes smoothly after the needle lands.
    LaunchedEffect(playing, swapping, animationsEnabled) {
        rotation.stop()
        if (!playing || swapping || !animationsEnabled) return@LaunchedEffect
        kotlinx.coroutines.delay(VinylDiscSwapLogic.DROP_DURATION_MS.toLong())
        rotation.animateTo(
            targetValue = rotation.value + 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(VinylDiscSwapLogic.SPIN_DURATION_MS, easing = LinearEasing),
                repeatMode = AnimRepeatMode.Restart,
            ),
        )
    }

    // Track change from a left/right swipe or Next/Prev button.
    LaunchedEffect(songId) {
        if (songId == currentSongId) return@LaunchedEffect
        if (!animationsEnabled) {
            currentSongId = songId
            currentUri = artworkUri
            swapProgress.snapTo(0f)
            swapping = false
            incomingSongId = -1L
            incomingUri = null
            pendingFingerDirection = 0
            swipe.committedDirection = 0
            return@LaunchedEffect
        }
        val fingerDir = if (pendingFingerDirection != 0) pendingFingerDirection else swipe.committedDirection
        val fromSwipe = fingerDir != 0 || swipe.committed || swipe.dragging || swipe.active
        direction = if (fingerDir != 0) fingerDir else swapDirection
        pendingFingerDirection = 0
        incomingSongId = songId
        incomingUri = artworkUri
        swapping = true
        if (fromSwipe) {
            // The swipe settle already brought the incoming disc to the centre: seat it and
            // let the needle drop onto it without any visual jump.
            swapProgress.snapTo(1f)
            kotlinx.coroutines.delay(VinylDiscSwapLogic.DROP_DURATION_MS.toLong())
        } else {
            // Button press: needle lifts, then the old disc is eased out while the new one
            // glides into the centre with the same motion as a committed swipe.
            swapProgress.snapTo(0f)
            kotlinx.coroutines.delay(VinylDiscSwapLogic.LIFT_DURATION_MS.toLong())
            swapProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.90f, stiffness = 250f, visibilityThreshold = 0.002f),
            )
        }
        if (isActive) {
            currentSongId = songId
            currentUri = artworkUri
            swapProgress.snapTo(0f)
            swapping = false
            incomingSongId = -1L
            incomingUri = null
            swipe.committedDirection = 0
        }
    }

    // Composition-level flags only; per-frame progress stays in draw-phase lambdas.
    val trackChanged = songId != currentSongId
    val fingerDriven = swipe.dragging || swipe.active
    val fingerDir by remember {
        derivedStateOf {
            when {
                swipe.dragProgress < -0.0005f -> -1
                swipe.dragProgress > 0.0005f -> 1
                else -> 0
            }
        }
    }
    val fingerNeighbor = when (fingerDir) {
        -1 -> window.next
        1 -> window.previous
        else -> null
    }
    val handoffFromSwipe = trackChanged && fingerDriven
    val showFingerIncoming = fingerDriven && (handoffFromSwipe || fingerNeighbor != null)
    val programSwapActive = !fingerDriven && (swapping || incomingSongId >= 0L)
    val showProgramIncoming = programSwapActive && incomingSongId >= 0L

    // While a drag is active the incoming label is the real neighbour for that side; during
    // the commit handoff it is the new current song. This removes the wrong-art flash.
    val incomingArtworkUri: String? = when {
        showFingerIncoming && handoffFromSwipe -> artworkUri
        showFingerIncoming -> fingerNeighbor?.artworkUri
        showProgramIncoming -> incomingUri
        else -> null
    }
    val incomingVariant: Int = when {
        showFingerIncoming && handoffFromSwipe -> (songId % 2L).toInt()
        showFingerIncoming -> ((fingerNeighbor?.songId ?: currentSongId) % 2L).toInt()
        showProgramIncoming -> (incomingSongId % 2L).toInt()
        else -> 0
    }

    // Draw-phase reads only: 60fps motion with zero recomposition per frame.
    val outgoingVisual: () -> VinylDiscSwapLogic.DiscVisual = {
        when {
            fingerDriven -> {
                if (handoffFromSwipe) {
                    val dir = if (fingerDir != 0) fingerDir else direction
                    VinylDiscSwapLogic.visuals(1f, dir, hasIncoming = true).outgoing
                } else {
                    val p = kotlin.math.abs(swipe.dragProgress).coerceIn(0f, 1f)
                    val dir = if (swipe.dragProgress < 0f) -1 else if (swipe.dragProgress > 0f) 1 else direction
                    VinylDiscSwapLogic.visuals(p, dir, hasIncoming = fingerNeighbor != null).outgoing
                }
            }
            programSwapActive -> VinylDiscSwapLogic.visuals(swapProgress.value, direction, hasIncoming = true).outgoing
            else -> VinylDiscSwapLogic.visuals(0f, direction, hasIncoming = false).outgoing
        }
    }
    val incomingVisual: () -> VinylDiscSwapLogic.DiscVisual = {
        when {
            showFingerIncoming -> {
                val dir = when {
                    handoffFromSwipe -> if (fingerDir != 0) fingerDir else direction
                    swipe.dragProgress < 0f -> -1
                    swipe.dragProgress > 0f -> 1
                    else -> direction
                }
                val p = if (handoffFromSwipe) 1f else kotlin.math.abs(swipe.dragProgress).coerceIn(0f, 1f)
                VinylDiscSwapLogic.visuals(p, dir, hasIncoming = true).incoming
            }
            showProgramIncoming -> VinylDiscSwapLogic.visuals(swapProgress.value, direction, hasIncoming = true).incoming
            else -> VinylDiscSwapLogic.DiscVisual(0f, 0f, 1f, 0f, 0f)
        }
    }

    Box(Modifier.fillMaxSize()) {
        val artModifier = Modifier
            .playerArt(frame)
            .graphicsLayer {
                shadowElevation = 20.dp.toPx() * frame().progress
                ambientShadowColor = Color.Black.copy(alpha = 0.28f)
                spotShadowColor = Color.Black.copy(alpha = 0.28f)
                shape = CircleShape
                clip = false
            }
        Box(artModifier, contentAlignment = Alignment.Center) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(VinylDiscSwapLogic.DECK_SIZE_FRACTION),
                contentAlignment = Alignment.Center,
            ) {
                val deckSize = maxWidth
                // Matte deck plinth with a machined rim (reference: 176 plinth around a 164 disc).
                Canvas(Modifier.fillMaxSize()) { drawVinylDeck() }

                // Outgoing / platter record.
                VinylDiscFace(
                    artworkUri = currentUri,
                    variant = (currentSongId % 2L).toInt(),
                    rotation = { rotation.value },
                    visual = outgoingVisual,
                )
                // Incoming record: the neighbour's label art enters from the opposite side,
                // so a swipe reads as a real record swap instead of a duplicate disc.
                if (showFingerIncoming || showProgramIncoming) {
                    VinylDiscFace(
                        artworkUri = incomingArtworkUri,
                        variant = incomingVariant,
                        rotation = { rotation.value },
                        visual = incomingVisual,
                    )
                }
                // Tonearm: reference geometry (52x104 on a 176 deck), overhanging the top-right.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = deckSize * (8f / 176f), y = -deckSize * (8f / 176f))
                        .size(width = deckSize * (52f / 176f), height = deckSize * (104f / 176f))
                        .graphicsLayer {
                            rotationZ = needleAngle
                            transformOrigin = TransformOrigin(38f / 64f, 20f / 128f)
                        },
                ) {
                    TonearmCanvas(lift = { VinylDiscSwapLogic.tonearmLift(needleAngle) })
                }
            }
        }
    }
}

@Composable
internal fun VinylDiscFace(
    artworkUri: String?,
    variant: Int = 0,
    rotation: () -> Float,
    visual: () -> VinylDiscSwapLogic.DiscVisual,
) {
    val labelTrim = if (variant % 2 == 0) CinemaTokens.Coral else CinemaTokens.Peach
    Box(
        modifier = Modifier
            .fillMaxSize(VinylDiscSwapLogic.DISC_SIZE_FRACTION)
            .graphicsLayer {
                val v = visual()
                translationX = v.offsetFraction * size.width
                translationY = -v.lift * VinylDiscSwapLogic.DISC_LIFT_DP.dp.toPx()
                rotationZ = v.tiltDegrees
                scaleX = v.scale
                scaleY = v.scale
                alpha = v.alpha.coerceIn(0f, 1f)
            },
        contentAlignment = Alignment.Center,
    ) {
        // Everything inside this layer turns with the record: lacquer, grooves, label and spindle.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = rotation() },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) { drawVinylRecord() }
            // Printed centre label (reference: 64 label, 2dp coral ring, artwork fills it).
            Box(
                modifier = Modifier
                    .fillMaxSize(64f / 164f)
                    .clip(CircleShape)
                    .background(Color(0xFF0E0E0E))
                    .border(2.dp, labelTrim.copy(alpha = 0.82f), CircleShape)
                    .padding(2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(0.5.dp, CinemaTokens.Ivory.copy(alpha = 0.22f), CircleShape),
                ) {
                    com.techpalle.rythm.ui.components.SongArtwork(
                        artworkUri = artworkUri,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Soft printed-paper sheen across the label.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    0f to Color.White.copy(alpha = 0.10f),
                                    0.42f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.10f),
                                ),
                            ),
                    )
                }
            }
            // Spindle cap.
            Canvas(Modifier.fillMaxSize()) { drawVinylSpindle() }
        }
        // Studio light on the grooves: stays fixed in the room while the record turns beneath it.
        Canvas(Modifier.fillMaxSize()) { drawVinylSheen() }
    }
}

/** Matte deck plinth, recessed platter, machined rim and fine strobe ticks. */
internal fun DrawScope.drawVinylDeck() {
    val radius = size.minDimension / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val hairline = 1.dp.toPx()

    // Matte body, lit softly from the upper-left.
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFF2E2E2E),
            0.52f to Color(0xFF232323),
            1f to Color(0xFF141414),
            center = Offset(center.x - radius * 0.30f, center.y - radius * 0.36f),
            radius = radius * 1.85f,
        ),
        radius = radius,
        center = center,
    )
    // Bevel: dark outer edge plus a thin catch-light on the upper-left arc.
    drawCircle(
        color = CinemaTokens.DarkBorder.copy(alpha = 0.90f),
        radius = radius,
        center = center,
        style = Stroke(width = hairline),
    )
    val bevelInset = hairline * 1.7f
    drawArc(
        color = CinemaTokens.Ivory.copy(alpha = 0.13f),
        startAngle = 198f,
        sweepAngle = 98f,
        useCenter = false,
        topLeft = Offset(center.x - radius + bevelInset, center.y - radius + bevelInset),
        size = Size((radius - bevelInset) * 2f, (radius - bevelInset) * 2f),
        style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round),
    )

    // Recessed platter that seats the record.
    val discRadius = radius * VinylDiscSwapLogic.DISC_SIZE_FRACTION
    drawCircle(
        color = Color(0xFF191919),
        radius = (discRadius + radius) / 2f,
        center = center,
        style = Stroke(width = (radius - discRadius) * 0.74f),
    )
    drawCircle(
        color = Color.Black.copy(alpha = 0.62f),
        radius = discRadius + 1.3.dp.toPx(),
        center = center,
        style = Stroke(width = 2.6.dp.toPx()),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.055f),
        radius = radius * 0.964f,
        center = center,
        style = Stroke(width = 0.7.dp.toPx()),
    )

    // Strobe ticks on the outer rim (fixed to the deck, like a machined turntable platter).
    val tickInner = radius * 0.974f
    val tickOuter = radius * 0.992f
    for (i in 0 until 36) {
        val angle = Math.toRadians(i * 10.0 - 90.0)
        val cos = kotlin.math.cos(angle).toFloat()
        val sin = kotlin.math.sin(angle).toFloat()
        drawLine(
            color = CinemaTokens.Ivory.copy(alpha = if (i % 3 == 0) 0.10f else 0.05f),
            start = Offset(center.x + cos * tickInner, center.y + sin * tickInner),
            end = Offset(center.x + cos * tickOuter, center.y + sin * tickOuter),
            strokeWidth = 0.7.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    // Coral index marker at 12 o'clock ties the deck to the player accent.
    drawCircle(
        color = CinemaTokens.Coral.copy(alpha = 0.90f),
        radius = 1.6.dp.toPx(),
        center = Offset(center.x, center.y - radius * 0.978f),
    )
}

/** Grooved lacquer surface with fine concentric grooves, track bands and a glossy rim. */
internal fun DrawScope.drawVinylRecord() {
    val radius = size.minDimension / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val labelRadius = radius * (64f / 164f)
    val grooveStart = labelRadius * 1.20f
    val grooveEnd = radius * 0.968f

    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFF1A1A1A),
            0.42f to Color(0xFF121212),
            0.82f to Color(0xFF0D0D0D),
            1f to Color(0xFF080808),
            center = Offset(center.x - radius * 0.22f, center.y - radius * 0.26f),
            radius = radius * 1.55f,
        ),
        radius = radius,
        center = center,
    )

    // Fine repeating grooves with brighter bands where one track meets the next.
    val step = 2.0.dp.toPx()
    var r = grooveStart
    var i = 0
    while (r < grooveEnd) {
        val band = i % 9 == 4
        val tone = when (i % 4) {
            0 -> Color(0xFF1E1E1E)
            1 -> Color(0xFF171717)
            2 -> Color(0xFF1B1B1B)
            else -> Color(0xFF151515)
        }
        drawCircle(
            color = if (band) Color(0xFF2B2B2B) else tone,
            radius = r,
            center = center,
            style = Stroke(width = if (band) 0.9.dp.toPx() else 0.55.dp.toPx()),
        )
        r += step
        i++
    }

    // Smooth run-out band between the grooves and the label.
    drawCircle(
        color = Color(0xFF0B0B0B),
        radius = (labelRadius + grooveStart) / 2f,
        center = center,
        style = Stroke(width = grooveStart - labelRadius),
    )
    drawCircle(
        color = Color(0xFF222222),
        radius = grooveStart - 1.1.dp.toPx(),
        center = center,
        style = Stroke(width = 0.8.dp.toPx()),
    )

    // Glossy lead-in rim.
    drawCircle(
        color = Color(0xFF060606),
        radius = radius * 0.984f,
        center = center,
        style = Stroke(width = radius * 0.025f),
    )
    drawCircle(
        color = Color(0xFF202020),
        radius = radius * 0.970f,
        center = center,
        style = Stroke(width = 0.8.dp.toPx()),
    )

    // Label seat: a soft drop shadow so the printed disc sits above the grooves.
    drawCircle(
        color = Color.Black.copy(alpha = 0.50f),
        radius = labelRadius + 1.6.dp.toPx(),
        center = center,
    )
    drawCircle(
        color = Color.Black.copy(alpha = 0.28f),
        radius = labelRadius + 3.4.dp.toPx(),
        center = center,
        style = Stroke(width = 2.4.dp.toPx()),
    )
}

/** Fixed studio sheen on the grooved area: it stays still while the record spins beneath it. */
internal fun DrawScope.drawVinylSheen() {
    val radius = size.minDimension / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val labelRadius = radius * (64f / 164f)
    val inner = labelRadius + 1.5.dp.toPx()
    val outer = radius * 0.982f

    // Annulus clip so the highlight glides over the grooves and never washes out the label.
    val annulus = Path().apply {
        fillType = PathFillType.EvenOdd
        addOval(Rect(center, outer))
        addOval(Rect(center, inner))
    }
    clipPath(annulus) {
        // Two opposite light bands, like light catching the groove walls on a real record.
        drawCircle(
            brush = Brush.sweepGradient(
                0.000f to Color.Transparent,
                0.105f to Color.Transparent,
                0.140f to Color.White.copy(alpha = 0.055f),
                0.175f to Color.White.copy(alpha = 0.105f),
                0.210f to Color.White.copy(alpha = 0.050f),
                0.245f to Color.Transparent,
                0.500f to Color.Transparent,
                0.610f to Color.Transparent,
                0.645f to Color.White.copy(alpha = 0.040f),
                0.680f to Color.White.copy(alpha = 0.080f),
                0.715f to Color.White.copy(alpha = 0.040f),
                0.750f to Color.Transparent,
                1.000f to Color.Transparent,
                center = center,
            ),
            radius = outer,
            center = center,
        )
        // Soft directional studio highlight across the upper-left of the grooves.
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.075f), Color.Transparent),
                start = Offset(center.x - radius * 0.75f, center.y - radius * 0.75f),
                end = Offset(center.x + radius * 0.15f, center.y + radius * 0.15f),
            ),
            radius = outer,
            center = center,
        )
        // Subtle warm coral bounce on the opposite side.
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, CinemaTokens.Coral.copy(alpha = 0.045f)),
                start = Offset(center.x - radius * 0.20f, center.y - radius * 0.20f),
                end = Offset(center.x + radius * 0.80f, center.y + radius * 0.80f),
            ),
            radius = outer,
            center = center,
        )
    }

    // Glossy rim catch-lights.
    drawArc(
        color = CinemaTokens.Ivory.copy(alpha = 0.16f),
        startAngle = 202f,
        sweepAngle = 100f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.988f, center.y - radius * 0.988f),
        size = Size(radius * 1.976f, radius * 1.976f),
        style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round),
    )
    drawArc(
        color = Color.White.copy(alpha = 0.07f),
        startAngle = 24f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.988f, center.y - radius * 0.988f),
        size = Size(radius * 1.976f, radius * 1.976f),
        style = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round),
    )
}

/** Metal spindle cap (reference: 10dp spindle on a 164dp disc). */
internal fun DrawScope.drawVinylSpindle() {
    val spindleRadius = size.minDimension * (5f / 164f)
    val center = Offset(size.width / 2f, size.height / 2f)
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFF6A6662),
            0.55f to Color(0xFF2C2A28),
            1f to Color(0xFF0C0C0C),
            center = Offset(center.x - spindleRadius * 0.38f, center.y - spindleRadius * 0.42f),
            radius = spindleRadius * 2f,
        ),
        radius = spindleRadius,
        center = center,
    )
    drawCircle(
        color = Color.Black.copy(alpha = 0.85f),
        radius = spindleRadius,
        center = center,
        style = Stroke(width = 1.dp.toPx()),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        radius = spindleRadius * 0.20f,
        center = Offset(center.x - spindleRadius * 0.28f, center.y - spindleRadius * 0.32f),
    )
}

/** Reference tonearm (64x128 viewBox) with metal shading, counterweight and lifted shadow. */
@Composable
internal fun TonearmCanvas(lift: () -> Float) {
    Canvas(Modifier.fillMaxSize()) {
        val u = size.width / 64f
        val liftAmount = lift().coerceIn(0f, 1f)
        val pivot = Offset(38f * u, 20f * u)
        val elbow = Offset(26f * u, 88f * u)
        val tip = Offset(18f * u, 104f * u)
        val shadowShift = Offset((1.3f + 1.5f * liftAmount) * u, (2.2f + 2.0f * liftAmount) * u)
        val shadowAlpha = 0.24f + 0.10f * liftAmount

        // Soft shadow on the deck and record; it separates more while the arm is lifted.
        drawCircle(
            color = Color.Black.copy(alpha = 0.26f + 0.12f * liftAmount),
            radius = 14f * u,
            center = pivot + shadowShift,
        )
        drawLine(
            color = Color.Black.copy(alpha = shadowAlpha),
            start = pivot + shadowShift,
            end = elbow + shadowShift,
            strokeWidth = 5.0f * u,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.Black.copy(alpha = shadowAlpha),
            start = elbow + shadowShift,
            end = tip + shadowShift,
            strokeWidth = 5.0f * u,
            cap = StrokeCap.Round,
        )

        // Counterweight behind the pivot.
        val weightEnd = Offset(42.5f * u, 7.5f * u)
        drawLine(
            color = Color(0xFF262626),
            start = pivot,
            end = weightEnd,
            strokeWidth = 7.5f * u,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFF4A4642),
            start = pivot + Offset(-2f * u, 2f * u),
            end = weightEnd + Offset(-1f * u, 1.4f * u),
            strokeWidth = 1.2f * u,
            cap = StrokeCap.Round,
        )

        // Arm rod: dark metal edge plus a bright metallic core.
        drawLine(color = Color(0xFF615C56), start = pivot, end = elbow, strokeWidth = 4.2f * u, cap = StrokeCap.Round)
        drawLine(color = Color(0xFF615C56), start = elbow, end = tip, strokeWidth = 4.2f * u, cap = StrokeCap.Round)
        drawLine(color = Color(0xFFD9D2CA), start = pivot, end = elbow, strokeWidth = 2.3f * u, cap = StrokeCap.Round)
        drawLine(color = Color(0xFFD9D2CA), start = elbow, end = tip, strokeWidth = 2.3f * u, cap = StrokeCap.Round)

        // Joint collar.
        drawCircle(color = Color(0xFF8C857E), radius = 2.4f * u, center = elbow)
        drawCircle(color = Color(0xFF4B4641), radius = 1.1f * u, center = elbow)

        // Headshell: coral cartridge body, rotated 24 degrees like the reference.
        rotate(degrees = 24f, pivot = Offset(12f * u, 100f * u)) {
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.30f),
                topLeft = Offset(13.2f * u, 102.6f * u),
                size = Size(11f * u, 17f * u),
                cornerRadius = CornerRadius(2.6f * u, 2.6f * u),
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(CinemaTokens.Peach, CinemaTokens.Coral, CinemaTokens.Terracotta),
                    start = Offset(11f * u, 99f * u),
                    end = Offset(23f * u, 117f * u),
                ),
                topLeft = Offset(11f * u, 99f * u),
                size = Size(11f * u, 17f * u),
                cornerRadius = CornerRadius(2.6f * u, 2.6f * u),
            )
            drawRoundRect(
                color = Color(0xFF2A2624),
                topLeft = Offset(13.6f * u, 110.6f * u),
                size = Size(5.8f * u, 5.2f * u),
                cornerRadius = CornerRadius(1f * u, 1f * u),
            )
            drawLine(
                color = CinemaTokens.Ivory,
                start = Offset(16.5f * u, 115.2f * u),
                end = Offset(16f * u, 122f * u),
                strokeWidth = 1.3f * u,
                cap = StrokeCap.Round,
            )
        }

        // Pivot base: layered bearing with a coral cap and a specular dot.
        drawCircle(color = Color(0xFF2A2A2A), radius = 13f * u, center = pivot)
        drawCircle(
            color = Color(0xFF56504B),
            radius = 13f * u,
            center = pivot,
            style = Stroke(width = 1.5f * u),
        )
        drawCircle(
            color = Color(0xFF1C1C1C),
            radius = 9f * u,
            center = pivot,
            style = Stroke(width = 0.8f * u),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(CinemaTokens.Peach, CinemaTokens.Coral, CinemaTokens.Terracotta),
                center = Offset(pivot.x - 1.4f * u, pivot.y - 1.6f * u),
                radius = 6.4f * u,
            ),
            radius = 5f * u,
            center = pivot,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.55f),
            radius = 1.1f * u,
            center = Offset(pivot.x - 1.5f * u, pivot.y - 1.7f * u),
        )
    }
}

/**
 * Cinema skin background: sharp full-bleed artwork from the top down to ~66% of the screen,
 * progressively masked into a blurred artwork gradient with dark controls scrim.
 * Reference: D:\downloads\rythm_now_playing_cinema.html
 */
@Composable
private fun CinemaArtworkBackdrop(
    artworkUri: String?,
    geometry: PlayerGeometry,
    frame: () -> PlayerFrame,
) {
    val context = LocalContext.current
    val sharpRequest = remember(artworkUri) {
        ImageRequest.Builder(context)
            .data(artworkUri ?: R.drawable.default_artwork)
            .size(artworkRequestSizePx(geometry.rootWidth))
            .precision(Precision.INEXACT)
            .crossfade(false)
            .placeholder(R.drawable.default_artwork)
            .error(R.drawable.default_artwork)
            .fallback(R.drawable.default_artwork)
            .build()
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = frame().progress },
    ) {
        // Dark atmospheric wash so the lower controls stay legible; the sharp artwork
        // above progressively fades into it with no blur and no hard divider.
        Box(Modifier.fillMaxSize().background(CinemaTokens.Obsidian))
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to CinemaTokens.Obsidian.copy(alpha = 0.10f),
                    0.35f to CinemaTokens.Obsidian.copy(alpha = 0.26f),
                    0.66f to CinemaTokens.Obsidian.copy(alpha = 0.70f),
                    1f to CinemaTokens.Obsidian.copy(alpha = 0.96f),
                ),
            ),
        )
        // Sharp artwork from top to 66% of the sheet, fading into the blurred base.
        Box(
            Modifier
                .cinemaBackdropArt(frame = frame, geometry = geometry)
                .artFadeMask { 1f - frame().progress },
        ) {
            AsyncImage(
                model = sharpRequest,
                contentDescription = stringResource(R.string.album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Soft top scrim for header legibility.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.42f),
                    0.14f to Color.Transparent,
                ),
            ),
        )
    }
}

/** Interpolates the mini artwork into a full-bleed 66%-tall cinema backdrop during expansion. */
private fun Modifier.cinemaBackdropArt(
    frame: () -> PlayerFrame,
    geometry: PlayerGeometry,
): Modifier = layout { measurable, constraints ->
    val p = frame().progress
    val miniSheet = geometry.miniSheet
    val miniArt = geometry.miniArt
    val left = androidx.compose.ui.util.lerp(miniArt.left - miniSheet.left, 0f, p)
    val top = androidx.compose.ui.util.lerp(miniArt.top - miniSheet.top, 0f, p)
    val right = androidx.compose.ui.util.lerp(miniArt.right - miniSheet.left, geometry.rootWidth, p)
    val bottom = androidx.compose.ui.util.lerp(miniArt.bottom - miniSheet.top, geometry.rootHeight * 0.66f, p)
    val placeable = measurable.measure(
        Constraints.fixed(
            (right - left).roundToInt().coerceAtLeast(0),
            (bottom - top).roundToInt().coerceAtLeast(0),
        ),
    )
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.placeWithLayer(left.roundToInt(), top.roundToInt()) {
            shape = RoundedCornerShape(androidx.compose.ui.unit.lerp(MINI_ART_CORNER_DP.dp, 0.dp, p))
            clip = true
        }
    }
}
