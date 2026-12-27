package com.techpalle.rythm.ui.player

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
                        when (playerSkinName) {
                            "CLASSIC" -> Box(Modifier.fillMaxSize().background(CinemaTokens.Obsidian))
                            "CINEMA" -> Unit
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
    swapDirection: Int = -1,
) {
    val animationsEnabled = com.techpalle.rythm.ui.theme.rememberAnimationsEnabled()
    val rotation = remember { androidx.compose.animation.core.Animatable(0f) }
    val swapProgress = remember { androidx.compose.animation.core.Animatable(0f) }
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

    // Needle: smoothly lifts/parks during a finger drag or disc change, and drops back
    // onto the record once the new disc is seated (while playing).
    val needleAngle by androidx.compose.animation.core.animateFloatAsState(
        targetValue = VinylDiscSwapLogic.tonearmDegrees(playing, swapping || swipe.dragging || swipe.active),
        animationSpec = if (animationsEnabled) {
            androidx.compose.animation.core.spring(
                dampingRatio = 0.86f,
                stiffness = 170f,
                visibilityThreshold = 0.05f,
            )
        } else {
            androidx.compose.animation.core.tween(0)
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
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(
                    VinylDiscSwapLogic.SPIN_DURATION_MS,
                    easing = androidx.compose.animation.core.LinearEasing,
                ),
                repeatMode = androidx.compose.animation.core.RepeatMode.Restart,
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
            swipe.committedDirection = 0
            return@LaunchedEffect
        }
        val fingerDir = pendingFingerDirection
        val fromSwipe = fingerDir != 0 || swipe.committed || swipe.dragging || swipe.active
        direction = if (fingerDir != 0) fingerDir else swapDirection
        pendingFingerDirection = 0
        incomingSongId = songId
        incomingUri = artworkUri
        swapping = true
        if (fromSwipe) {
            // Finger/settle already slid the old disc out and brought the new one to center.
            // Let the needle drop onto the seated disc, then commit with no visual jump.
            swapProgress.snapTo(1f)
            kotlinx.coroutines.delay(VinylDiscSwapLogic.DROP_DURATION_MS.toLong())
        } else {
            // Button press: lift needle, then slide old disc out and new disc in smoothly.
            swapProgress.snapTo(0f)
            kotlinx.coroutines.delay(VinylDiscSwapLogic.LIFT_DURATION_MS.toLong())
            swapProgress.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.92f,
                    stiffness = 190f,
                    visibilityThreshold = 0.002f,
                ),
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

    // Draw-phase reads only: 60fps motion with zero recomposition per frame.
    val fingerDriven = swipe.dragging || swipe.active
    val effectiveDirection = if (fingerDriven && swipe.dragProgress != 0f) {
        if (swipe.dragProgress < 0f) -1 else 1
    } else {
        direction
    }
    val outgoingFraction: () -> Float = {
        if (fingerDriven) kotlin.math.abs(swipe.dragProgress).coerceIn(0f, 1f)
        else if (swapping || incomingSongId >= 0L) swapProgress.value.coerceIn(0f, 1f)
        else 0f
    }
    val outgoingAlpha: () -> Float = { 1f - (outgoingFraction() * 0.85f).coerceIn(0f, 1f) }
    val incomingFraction: () -> Float = {
        -(1f - outgoingFraction())
    }
    val incomingAlpha: () -> Float = {
        if (fingerDriven || swapping || incomingSongId >= 0L) outgoingFraction() else 0f
    }

    Box(Modifier.fillMaxSize()) {
        val artModifier = Modifier
            .playerArt(frame)
            .graphicsLayer {
                shadowElevation = 18.dp.toPx() * frame().progress
                ambientShadowColor = Color.Black.copy(alpha = 0.25f)
                spotShadowColor = Color.Black.copy(alpha = 0.25f)
                shape = CircleShape
                clip = false
            }
        Box(artModifier, contentAlignment = Alignment.Center) {
            // Minimal gramophone base: dark circular plinth with subtle matte rings.
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(CinemaTokens.Graphite, CinemaTokens.Obsidian)))
                    .border(1.dp, CinemaTokens.DarkBorder.copy(alpha = 0.55f), CircleShape),
            )
            Box(
                Modifier
                    .fillMaxSize(0.965f)
                    .border(0.7.dp, CinemaTokens.Ivory.copy(alpha = 0.06f), CircleShape),
            )
            Box(
                Modifier
                    .fillMaxSize(0.945f)
                    .background(CinemaTokens.Slate.copy(alpha = 0.35f), CircleShape)
                    .border(0.5.dp, CinemaTokens.DarkBorder.copy(alpha = 0.5f), CircleShape),
            )
            // Outgoing record
            VinylDiscFace(
                artworkUri = currentUri,
                variant = (currentSongId % 2L).toInt(),
                rotation = { rotation.value },
                offsetFraction = { effectiveDirection * outgoingFraction() },
                discAlpha = outgoingAlpha,
            )
            // Incoming record (parallel slide from the opposite side)
            if (fingerDriven || incomingSongId >= 0L) {
                VinylDiscFace(
                    artworkUri = if (fingerDriven) artworkUri else incomingUri,
                    variant = if (fingerDriven) ((currentSongId + effectiveDirection) % 2L).toInt() else (incomingSongId % 2L).toInt(),
                    rotation = { rotation.value },
                    offsetFraction = { effectiveDirection * incomingFraction() },
                    discAlpha = incomingAlpha,
                )
            }
            // Tonearm overlay: smooth lift/park and drop/engage.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .fillMaxSize(0.28f)
                    .graphicsLayer {
                        rotationZ = needleAngle
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.6f, 0.15f)
                    },
            ) {
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val sx = size.width / 64f; val sy = size.height / 128f
                    val pivot = Offset(38f * sx, 20f * sy)
                    drawCircle(color = Color(0xFF2A2A2A), radius = 13f * sx, center = pivot)
                    drawCircle(color = Color(0xFF5E5852), radius = 13f * sx, center = pivot, style = Stroke(width = 1.5.dp.toPx()))
                    drawCircle(color = CinemaTokens.Coral, radius = 5f * sx, center = pivot)
                    drawLine(color = CinemaTokens.Muted, start = pivot, end = Offset(26f * sx, 88f * sy), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(color = CinemaTokens.Muted, start = Offset(26f * sx, 88f * sy), end = Offset(18f * sx, 104f * sy), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    rotate(degrees = 24f, pivot = Offset(12f * sx, 100f * sy)) {
                        drawRoundRect(color = CinemaTokens.Coral, topLeft = Offset(12f * sx, 100f * sy), size = Size(10f * sx, 16f * sy), cornerRadius = CornerRadius(2f * sx, 2f * sx))
                        drawLine(color = Color(0xFFF5F1EB), start = Offset(17f * sx, 115f * sy), end = Offset(16f * sx, 122f * sy), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            }
        }
    }
}

@Composable
private fun VinylDiscFace(
    artworkUri: String?,
    variant: Int = 0,
    rotation: () -> Float,
    offsetFraction: () -> Float,
    discAlpha: () -> Float,
) {
    val labelTrim = if (variant % 2 == 0) CinemaTokens.Coral else CinemaTokens.Peach
    Box(
        modifier = Modifier
            .fillMaxSize(0.93f)
            .graphicsLayer {
                translationX = offsetFraction() * size.width
                rotationZ = rotation()
                alpha = discAlpha().coerceIn(0f, 1f)
            }
            .clip(CircleShape)
            .background(Color(0xFF111111))
            .border(1.dp, Color.Black, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            drawCircle(color = Color(0xFF101010), radius = radius)
            var r = radius * 0.30f
            var i = 0
            while (r < radius * 0.985f) {
                val groove = when (i % 4) { 0 -> Color(0xFF1A1A1A); 1 -> Color(0xFF141414); 2 -> Color(0xFF202020); else -> Color(0xFF121212) }
                drawCircle(color = groove, radius = r, style = Stroke(width = 1.dp.toPx()))
                r += 3.dp.toPx(); i++
            }
            drawCircle(color = Color.White.copy(alpha = 0.06f), radius = radius * 0.295f, style = Stroke(width = 1.dp.toPx()))
            drawArc(color = Color.White.copy(alpha = 0.10f), startAngle = 28f, sweepAngle = 34f, useCenter = true, topLeft = Offset.Zero, size = size)
            drawArc(color = Color.White.copy(alpha = 0.08f), startAngle = 200f, sweepAngle = 36f, useCenter = true, topLeft = Offset.Zero, size = size)
            drawCircle(brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.05f), Color.Transparent), center = Offset(size.width * 0.32f, size.height * 0.28f), radius = radius * 0.55f), radius = radius * 0.55f, center = Offset(size.width * 0.32f, size.height * 0.28f))
        }
        Box(Modifier.fillMaxSize(0.38f).clip(CircleShape).border(2.dp, labelTrim.copy(alpha = 0.72f), CircleShape)) {
            com.techpalle.rythm.ui.components.SongArtwork(artworkUri = artworkUri, contentDescription = null, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize(0.05f).background(CinemaTokens.Graphite, CircleShape).border(1.dp, CinemaTokens.DarkBorder, CircleShape))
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
