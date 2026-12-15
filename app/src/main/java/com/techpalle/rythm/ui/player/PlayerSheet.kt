package com.techpalle.rythm.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.techpalle.rythm.R
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.SleepTimerState
import com.techpalle.rythm.playback.UpNextLogic
import com.techpalle.rythm.ui.theme.CinemaTokens

/** Fraction of the expansion past which the mini tap no longer expands the player. */
private const val TAP_EXPAND_LIMIT = 0.25f

/** How opaque the app content behind the morphing card becomes, at most. */
private const val SCRIM_MAX_ALPHA = 0.36f

/** The default Material navigation bar height, used until the real bar is measured. */
private const val DEFAULT_NAV_BAR_DP = 80f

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
    onExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (state.currentSong == null || state.queue.isEmpty()) return

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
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
            )
        }
        morph.travelPx = geometry.travelPx

        // The frame is derived once per progress change and only read in layout/draw lambdas.
        val frameState = remember(geometry) { derivedStateOf { geometry.frameAt(morph.progress) } }
        val frame = remember(frameState) { { frameState.value } }
        val composeExpanded by remember { derivedStateOf { morph.progress > 0f } }
        val showMini by remember {
            derivedStateOf { morph.progress < PlayerGestureConfig.MINI_CONTENT_FADE_END + 0.03f }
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

        // Read once in the composition; the draw phase only interpolates between the two.
        val miniSurface = MaterialTheme.colorScheme.surfaceContainerHigh
        val expandedSurface = MaterialTheme.colorScheme.surfaceContainerLow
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
                    .draggable(
                        state = morph.draggableState,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity -> morph.settle(velocity, density.density) },
                    )
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = tapExpandEnabled,
                    ) {
                        morph.expand()
                    },
            ) {
                // Card surface. Colour and corners are interpolated in the draw phase.
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            drawRect(lerp(miniSurface, expandedSurface, frame().progress))
                        },
                )

                // Card-surface backdrop: always opaque (including collapsed/drag).
                SongBackdrop(
                    artworkUri = song.artworkUri,
                    modifier = Modifier.fillMaxSize(),
                )

                // The one shared artwork and the full page content, in the order that keeps the
                // landscape layout identical: landscape draws its opaque page background under
                // the square cover, portrait draws the cover under the transparent page.
                val artworkLayer: @Composable () -> Unit = {
                    SharedArtwork(
                        artworkUri = song.artworkUri,
                        requestSizePx = artworkRequestSizePx(geometry.expandedArtSize),
                        frame = frame,
                        // Portrait page renders the swipeable cover; keep shared art for morph/mini only.
                        alpha = if (geometry.isLandscape) 1f else (1f - frame().expandedAlpha).coerceIn(0f, 1f),
                        fallbackColor = if (geometry.isLandscape) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            CinemaTokens.Graphite
                        },
                        fallbackTint = if (geometry.isLandscape) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            CinemaTokens.Muted
                        },
                    )
                }
                val pageLayer: @Composable () -> Unit = {
                    if (composeExpanded) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .playerPage(frame, alpha = { frame().expandedAlpha }),
                        ) {
                            NowPlayingContent(
                                state = state,
                                positionMs = positionMs,
                                onEvent = onEvent,
                                isFavourite = isFavourite,
                                onToggleFavourite = onToggleFavourite,
                                sleepTimerState = sleepTimerState,
                                onCollapse = morph::collapse,
                                geometry = geometry,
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
                    MiniPlayerContent(
                        state = state,
                        window = window,
                        onEvent = onEvent,
                        alpha = { frame().miniAlpha },
                    )
                    MiniProgressBar(
                        positionMs = positionMs,
                        durationMs = state.durationMs,
                        songId = song.id,
                        alpha = { frame().miniAlpha },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** The single morphing artwork. Portrait fades out as expanded page takes over (page renders swipe). */
@Composable
private fun SharedArtwork(
    artworkUri: String?,
    requestSizePx: Int,
    frame: () -> PlayerFrame,
    alpha: Float,
    fallbackColor: Color,
    fallbackTint: Color,
) {
    val context = LocalContext.current
    val request = remember(artworkUri, requestSizePx) {
        artworkUri?.let { uri ->
            ImageRequest.Builder(context)
                .data(uri)
                .size(requestSizePx)
                .precision(Precision.INEXACT)
                .crossfade(true)
                .build()
        }
    }
    val description = stringResource(R.string.album_art)
    Box(Modifier.fillMaxSize()) {
        val artModifier = Modifier.playerArt(frame, alpha = { alpha })
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = description,
                contentScale = ContentScale.Crop,
                modifier = artModifier.background(fallbackColor),
            )
        } else {
            Box(
                artModifier.background(fallbackColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = description,
                    tint = fallbackTint,
                )
            }
        }
    }
}

@Composable
private fun SongBackdrop(
    artworkUri: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Box(modifier.background(CinemaTokens.Obsidian)) {
        if (artworkUri != null) {
            val request = remember(artworkUri) {
                ImageRequest.Builder(context)
                    .data(artworkUri)
                    .size(48)
                    .precision(Precision.INEXACT)
                    .build()
            }
            Crossfade(targetState = request, animationSpec = tween(500), label = "backdrop") { req ->
                Box(Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = req,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.1f
                                scaleY = 1.1f
                                alpha = 0.8f
                            },
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to CinemaTokens.Obsidian.copy(alpha = 0.35f),
                                    0.5f to CinemaTokens.Obsidian.copy(alpha = 0.55f),
                                    1f to CinemaTokens.Obsidian.copy(alpha = 0.95f),
                                ),
                            ),
                    )
                }
            }
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                CinemaTokens.Primary.copy(alpha = 0.12f),
                                CinemaTokens.Obsidian,
                            ),
                        ),
                    ),
            )
        }
    }
}

