package com.techpalle.rythm.ui.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.techpalle.rythm.ui.components.LocalSnackbarHostState
import com.techpalle.rythm.ui.components.RythmMessage
import com.techpalle.rythm.ui.components.RythmSnackbarHost
import com.techpalle.rythm.ui.components.rememberRythmSnackbarController
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.RepeatMode
import com.techpalle.rythm.playback.PlayerUiState
import com.techpalle.rythm.playback.SleepTimerOptions
import com.techpalle.rythm.playback.SleepTimerState
import com.techpalle.rythm.playback.TrackWindow
import com.techpalle.rythm.playback.UpNextLogic
import com.techpalle.rythm.ui.components.ActionButtonLayout
import com.techpalle.rythm.ui.components.PlayerActionButton
import com.techpalle.rythm.ui.components.formatDuration
import com.techpalle.rythm.ui.theme.CinemaTokens
import com.techpalle.rythm.ui.theme.ManropeFamily
import com.techpalle.rythm.ui.theme.NowPlayingTokens
import com.techpalle.rythm.ui.theme.RythmMotion
import com.techpalle.rythm.ui.theme.favouriteTint
import com.techpalle.rythm.ui.theme.rememberAnimationsEnabled
import kotlinx.coroutines.launch

/**
 * Full-player page, hosted by `PlayerSheet` at the expanded end of the morph. The page is laid
 * out at full screen size and translated by the host to follow the shared artwork, so the
 * content rises with the card.
 *
 * Portrait follows the "Cinema" design in `docs/design/CINEMA_PLAYER.md`: a fixed dark page with
 * a full-bleed shared artwork background, a glass top bar, a waveform scrubber, the cinematic
 * transport row and a bottom queue dock. Landscape keeps the previous player layout. The shared
 * sharp artwork is still owned by `PlayerSheet`; this page only draws the blurred background
 * layer (portrait) and the content above the artwork.
 */
@Composable
fun NowPlayingContent(
    state: PlayerUiState,
    artworkSwipe: ArtworkSwipeState,
    onMoreOptions: (() -> Unit)? = null,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean,
    onToggleFavourite: (Long) -> Unit,
    sleepTimerState: SleepTimerState,
    onCollapse: () -> Unit,
    geometry: PlayerGeometry,
    skinName: String = "FULL_BLEED",
) {
    var showUpNext by rememberSaveable { mutableStateOf(false) }
    var showSleepSheet by rememberSaveable { mutableStateOf(false) }
    val song = state.currentSong

    if (song == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(R.string.unknown_track),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        return
    }

    val density = LocalDensity.current
    val window = remember(state.queue, state.playbackOrder, state.currentIndex, state.repeat) {
        UpNextLogic.resolveTrackWindow(
            queue = state.queue,
            playbackOrder = state.playbackOrder,
            currentIndex = state.currentIndex,
            repeat = state.repeat,
        )
    }

    val snackbarHostState = LocalSnackbarHostState.current
    val snackbar = rememberRythmSnackbarController()
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.removed_from_favourites)
    val undoLabel = stringResource(R.string.undo)

    fun toggleFavouriteWithUndo() {
        val wasFavourite = isFavourite
        onToggleFavourite(song.id)
        if (wasFavourite) {
            scope.launch {
                snackbar.show(
                    RythmMessage(
                        message = removedMessage,
                        actionLabel = undoLabel,
                        onAction = { onToggleFavourite(song.id) },
                    ),
                )
            }
        }
    }

    val activeSkin = playerSkinFor(skinName)
    var showcase by rememberSaveable { mutableStateOf(false) }
    val showcaseActivity = LocalContext.current as? android.app.Activity
    val showcaseView = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(activeSkin) { showcase = false }
    LaunchedEffect(showcase, activeSkin) {
        val window = showcaseActivity?.window ?: return@LaunchedEffect
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, showcaseView)
        if (showcase) {
            showcaseActivity?.requestedOrientation = if (activeSkin.showcaseLandscape) {
                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        } else if (activeSkin.isRealistic) {
            showcaseActivity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }
    androidx.activity.compose.BackHandler(enabled = activeSkin.isRealistic && showcase) {
        showcase = false
    }
    androidx.compose.runtime.DisposableEffect(activeSkin) {
        onDispose {
            if (activeSkin.isRealistic) {
                showcaseActivity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                showcaseActivity?.window?.let { window ->
                    androidx.core.view.WindowCompat.getInsetsController(window, showcaseView)
                        .show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        if (activeSkin.isRealistic) {
            RealisticSkinPlayer(
                skin = activeSkin,
                track = SkinTrackInfo(
                    songId = song.id,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    artworkUri = song.artworkUri,
                    playing = state.isPlaying,
                    durationMs = state.durationMs,
                    shuffle = state.shuffle,
                    repeatOn = state.repeat != RepeatMode.OFF,
                    repeatOne = state.repeat == RepeatMode.ONE,
                    favourite = isFavourite,
                    nextTitle = window.next?.title,
                    sleepTimerActive = sleepTimerState != SleepTimerState.Off,
                ),
                positionMs = positionMs,
                actions = SkinCallbacks(
                    playPause = { onEvent(PlayerEvent.TogglePlayPause) },
                    next = { onEvent(PlayerEvent.Next) },
                    previous = { onEvent(PlayerEvent.Previous) },
                    seek = { onEvent(PlayerEvent.SeekTo(it)) },
                    toggleShuffle = { onEvent(PlayerEvent.ToggleShuffle) },
                    cycleRepeat = { onEvent(PlayerEvent.CycleRepeat) },
                    toggleFavourite = { toggleFavouriteWithUndo() },
                    more = { onMoreOptions?.invoke() },
                    upNext = { showUpNext = true },
                    sleepTimer = { showSleepSheet = true },
                    collapse = onCollapse,
                ),
                swipe = SkinSwipe(
                    window = window,
                    swipe = artworkSwipe,
                    onSwipeNext = { onEvent(PlayerEvent.Next) },
                    onSwipePrevious = { onEvent(PlayerEvent.Previous) },
                ),
                isLandscape = geometry.isLandscape,
                insets = if (showcase) SkinInsets() else SkinInsets(
                    top = with(density) { geometry.statusTop.toDp() },
                    bottom = with(density) { geometry.bottomInset.toDp() },
                    start = with(density) { geometry.leftInset.toDp() },
                    end = with(density) { geometry.rightInset.toDp() },
                ),
                showcase = showcase,
                onHeroTap = { if (!showcase) showcase = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else if (geometry.isLandscape) {
            LandscapeNowPlaying(
                skinName = skinName,
                state = state,
                artworkSwipe = artworkSwipe,
                onMoreOptions = onMoreOptions,
                positionMs = positionMs,
                onEvent = onEvent,
                isFavourite = isFavourite,
                onToggleFavourite = { toggleFavouriteWithUndo() },
                sleepTimerState = sleepTimerState,
                onOpenUpNext = { showUpNext = true },
                onOpenSleepTimer = { showSleepSheet = true },
                onCollapse = onCollapse,
                geometry = geometry,
                window = window,
            )
        } else {
            CinemaNowPlaying(
                song = song,
                skinName = skinName,
                state = state,
                artworkSwipe = artworkSwipe,
                onMoreOptions = onMoreOptions,
                positionMs = positionMs,
                onEvent = onEvent,
                isFavourite = isFavourite,
                onToggleFavourite = { toggleFavouriteWithUndo() },
                sleepTimerState = sleepTimerState,
                onOpenUpNext = { showUpNext = true },
                onOpenSleepTimer = { showSleepSheet = true },
                onCollapse = onCollapse,
                geometry = geometry,
                window = window,
            )
        }

        RythmSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }

    if (showUpNext) {
        UpNextSheet(
            state = state,
            onEvent = onEvent,
            onDismiss = { showUpNext = false },
        )
    }
    if (showSleepSheet) {
        SleepTimerSheet(
            timerState = sleepTimerState,
            onDismiss = { showSleepSheet = false },
            onSet = { minutes, finishCurrentSong, fadeOut ->
                onEvent(
                    PlayerEvent.StartSleepTimer(
                        durationMs = minutes * 60_000L,
                        options = SleepTimerOptions(
                            finishCurrentSong = finishCurrentSong,
                            fadeOut = fadeOut,
                        ),
                    ),
                )
                showSleepSheet = false
            },
            onCancel = {
                onEvent(PlayerEvent.CancelSleepTimer)
                showSleepSheet = false
            },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Cinema portrait
// ---------------------------------------------------------------------------------------------

/**
 * Artwork-derived gradient backdrop. Drawn inside the player card (clipped by the sheet).
 * Uses extracted Palette colors (not a blurred/stretched copy of the artwork) and animates
 * smoothly when the song changes.
 */
@Composable
internal fun CinemaPageBackground(songId: Long, artworkUri: String?, transitionDurationMs: Int = 300) {
    val fallback = defaultPlayerColors(
        primary = CinemaTokens.Coral,
        surface = CinemaTokens.Obsidian,
        onSurface = CinemaTokens.Ivory,
        onSurfaceVariant = CinemaTokens.Muted,
    )
    val extracted = if (artworkUri.isNullOrBlank()) {
        fallback
    } else {
        rememberPlayerArtworkColors(
            songId = songId,
            artworkUri = artworkUri,
            isDark = true,
            colorScheme = MaterialTheme.colorScheme,
        )
    }
    // Keep the gradient dark/subtle so Cinema text stays readable.
    val topTarget = lerp(CinemaTokens.Obsidian, extracted.container, 0.55f)
    val midTarget = lerp(CinemaTokens.Obsidian, extracted.accent, 0.22f)
    val bottomTarget = CinemaTokens.Obsidian
    val top by animateColorAsState(topTarget, animationSpec = tween(transitionDurationMs, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "bgTop")
    val mid by animateColorAsState(midTarget, animationSpec = tween(transitionDurationMs, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "bgMid")
    val bottom by animateColorAsState(bottomTarget, animationSpec = tween(transitionDurationMs, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "bgBottom")

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to top,
                    0.55f to mid,
                    1f to bottom,
                ),
            ),
    )
}

private val ThinChevron: ImageVector by lazy {
    ImageVector.Builder(
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
            .apply {
                path(
                    name = "",
                    fill = SolidColor(Color.Transparent),
                    fillAlpha = 0f,
                    stroke = SolidColor(Color.White),
                    strokeAlpha = 1f,
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                moveTo(15.5f, 4.5f)
                lineTo(8f, 12f)
                lineTo(15.5f, 21.5f)
                close()
            }
        }
        .build()
}

private val ThinMoon: ImageVector by lazy {
    ImageVector.Builder(
            defaultWidth = 20.dp,
            defaultHeight = 20.dp,
            viewportWidth = 20f,
            viewportHeight = 20f,
        )
            .apply {
                path(
                    name = "",
                    fill = SolidColor(Color.Transparent),
                    fillAlpha = 0f,
                    stroke = SolidColor(Color.White),
                    strokeAlpha = 1f,
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                moveTo(10f, 2f)
                quadTo(18f, 8f, 10f, 18f)
                quadTo(14f, 10f, 10f, 2f)
                close()
            }
        }
        .build()
}

@Composable
private fun CinemaNowPlaying(
    song: com.techpalle.rythm.domain.model.Song,
    skinName: String = "FULL_BLEED",
    state: PlayerUiState,
    artworkSwipe: ArtworkSwipeState,
    onMoreOptions: (() -> Unit)? = null,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    sleepTimerState: SleepTimerState,
    onOpenUpNext: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onCollapse: () -> Unit,
    geometry: PlayerGeometry,
    window: TrackWindow,
) {
    val squared = skinName == "CLASSIC"
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val statusTop = with(density) { geometry.statusTop.toDp() }
    val bottomInset = with(density) { geometry.bottomInset.toDp() }
    val leftInset = with(density) { geometry.leftInset.toDp() }
    val rightInset = with(density) { geometry.rightInset.toDp() }
    val startPadding = leftInset + CinemaTokens.PageMargin
    val endPadding = rightInset + CinemaTokens.PageMargin

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth <= 360.dp
        val layout = cinemaPortraitLayout(
            rootWidthDp = maxWidth.value,
            rootHeightDp = maxHeight.value,
            statusTopDp = statusTop.value,
            bottomInsetDp = bottomInset.value,
            fontScale = fontScale,
        )
        val gap = layout.gapDp.dp
        val side = layout.sideDp.dp
                val coverTop = layout.coverTopDp.dp
                val coverLeft = with(density) { ((maxWidth.value - layout.sideDp) / 2f).dp }
                val coverLeftPx = with(density) { coverLeft.roundToPx() }
                val coverTopPx = with(density) { coverTop.roundToPx() }
                val headerHeight = layout.headerHeightDp.dp
        val contentHeight = layout.contentHeightDp.dp
        val dockHeight = layout.dockHeightDp.dp

        val header: @Composable () -> Unit = {
            Box(Modifier.heightIn(min = headerHeight)) {
                CinemaHeader(
                    album = song.album,
                    squared = squared,
                    sleepTimerState = sleepTimerState,
                    statusTop = statusTop,
                    startPadding = startPadding,
                    endPadding = endPadding,
                    onCollapse = onCollapse,
                    onOpenSleepTimer = onOpenSleepTimer,
                )
            }
        }
        val artBlock: @Composable () -> Unit = {
            // Same slot for every skin so the title, seek bar, transport and up-next dock
            // land in identical positions. For Cinema the full-bleed artwork shows through.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(side + 32.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(side))
            }
        }
        val content: @Composable () -> Unit = {
            Box(Modifier.heightIn(min = contentHeight)) {
                CinemaContent(
                    song = song,
                    squared = squared,
                    straightSeek = squared,
                    state = state,
                    positionMs = positionMs,
                    onEvent = onEvent,
                    isFavourite = isFavourite,
                    onToggleFavourite = onToggleFavourite,
                    onMoreOptions = onMoreOptions,
                    compact = compact,
                    startPadding = startPadding,
                    endPadding = endPadding,
                )
            }
        }
        val dock: @Composable () -> Unit = {
            Box(Modifier.heightIn(min = dockHeight)) {
                CinemaDock(
                    nextTitle = window.next?.title,
                    squared = squared,
                    onOpenUpNext = onOpenUpNext,
                    startPadding = startPadding,
                    endPadding = endPadding,
                    bottomInset = bottomInset,
                )
            }
        }

        Box(Modifier.fillMaxSize()) {
            // Swipe area covers the cover rect (not full-bleed 66%).
            ArtworkSwipeArea(
                modifier = Modifier
                    .offset { IntOffset(coverLeftPx, coverTopPx) }
                    .size(side),
                window = window,
                swipe = artworkSwipe,
                vinyl = skinName == "VINYL",
                onSwipeNext = { onEvent(PlayerEvent.Next) },
                onSwipePrevious = { onEvent(PlayerEvent.Previous) },
            )

            if (layout.scrollable) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    artBlock()
                    Spacer(Modifier.height(gap))
                    content()
                    Spacer(Modifier.height(gap))
                    dock()
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    header()
                    Spacer(Modifier.height(gap))
                    artBlock()
                    Spacer(Modifier.height(gap))
                    content()
                    Spacer(Modifier.height(gap))
                    dock()
                }
            }
        }
    }
}

private fun classicShape(radius: Dp, squared: Boolean) =
    RoundedCornerShape(if (squared) CinemaTokens.RadiusSmall else radius)

/** Classic button fill: solid graphite instead of translucent glass. */
private fun classicFill(squared: Boolean, glass: Color) =
    if (squared) CinemaTokens.SlateHigh.copy(alpha = 0.92f) else glass

@Composable
private fun CinemaHeader(
    album: String,
    squared: Boolean = false,
    sleepTimerState: SleepTimerState,
    statusTop: Dp,
    startPadding: Dp,
    endPadding: Dp,
    onCollapse: () -> Unit,
    onOpenSleepTimer: () -> Unit,
) {
    val timerActive = sleepTimerState != SleepTimerState.Off
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = startPadding,
                end = endPadding,
                top = statusTop + CinemaTokens.HeaderTopGap,
            )
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassIconButton(
            icon = Icons.Filled.KeyboardArrowDown,
            contentDescription = stringResource(R.string.minimize_player),
            onClick = onCollapse,
            squared = squared,
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            AudioBadge(album = album, squared = squared)
        }
        GlassIconButton(
            icon = Icons.Filled.Bedtime,
            contentDescription = stringResource(R.string.sleep_timer),
            onClick = onOpenSleepTimer,
            squared = squared,
            stateDescription = stringResource(
                if (timerActive) R.string.sleep_timer_on else R.string.sleep_timer_off,
            ),
            showDot = timerActive,
        )
    }
}

@Composable
private fun AudioBadge(album: String, squared: Boolean = false) {
    val albumLabel = if (album.isBlank()) stringResource(R.string.unknown_album) else album
    val shape = classicShape(CinemaTokens.RadiusPill, squared)
    Column(
        modifier = Modifier
            .shadow(CinemaTokens.GlassElevation, shape, clip = false)
            .clip(shape)
            .background(CinemaTokens.GlassFill)
            .border(1.dp, CinemaTokens.GlassBorder, shape)
            .padding(
                horizontal = CinemaTokens.BadgeHorizontalPadding,
                vertical = CinemaTokens.BadgeVerticalPadding,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.cinema_source_badge),
            style = CinemaTokens.BadgeSource,
            color = CinemaTokens.Ivory.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = albumLabel,
            style = CinemaTokens.BadgeAlbum,
            color = CinemaTokens.Ivory,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    stateDescription: String? = null,
    showDot: Boolean = false,
    iconSize: Dp = 24.dp,
    squared: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val fill by animateColorAsState(
        targetValue = if (pressed) {
            CinemaTokens.Graphite.copy(alpha = 0.40f)
        } else {
            classicFill(squared, CinemaTokens.GlassFill)
        },
        animationSpec = tween(durationMillis = 100),
        label = "glassFill",
    )
    val shape = classicShape(CinemaTokens.GlassCorner, squared)
    Box(
        modifier = Modifier
            .size(CinemaTokens.GlassTouchSize)
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                if (stateDescription != null) {
                    this.stateDescription = stateDescription
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
                    modifier = Modifier
                        .size(CinemaTokens.GlassButtonSize)
                        .clip(shape)
                        .background(fill)
                        .border(1.dp, CinemaTokens.GlassBorder, shape)
                        .drawWithContent {
                    drawContent()
                    drawLine(
                        color = CinemaTokens.GlassHighlight,
                        start = Offset(0f, 0.5.dp.toPx()),
                        end = Offset(size.width, 0.5.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                            imageVector = icon,
                            contentDescription = contentDescription,
                            tint = CinemaTokens.Ivory,
                            modifier = Modifier.size(iconSize),
                        )
            if (showDot) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(
                            top = CinemaTokens.SleepDotInset,
                            end = CinemaTokens.SleepDotInset,
                        )
                        .size(CinemaTokens.SleepDotSize)
                        .clip(CircleShape)
                        .background(CinemaTokens.Coral),
                )
            }
        }
    }
}

@Composable
private fun CinemaContent(
    song: com.techpalle.rythm.domain.model.Song,
    squared: Boolean = false,
    state: PlayerUiState,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onMoreOptions: (() -> Unit)? = null,
    compact: Boolean,
    startPadding: Dp,
    endPadding: Dp,
    straightSeek: Boolean = false,
    landscape: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = endPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Crossfade(
                targetState = song,
                animationSpec = tween(durationMillis = 180),
                label = "trackCopy",
                modifier = Modifier.weight(1f),
            ) { trackSong ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(CinemaTokens.TitleArtistGap),
                ) {
                    Text(
                        text = trackSong.title,
                        style = if (compact) CinemaTokens.TitleCompact else CinemaTokens.Title,
                        color = CinemaTokens.Ivory,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth().basicMarquee(),
                    )
                    Text(
                        text = trackSong.artist,
                        style = CinemaTokens.Subtitle,
                        color = CinemaTokens.Muted,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth().basicMarquee(),
                    )
                }
            }
            Spacer(Modifier.width(CinemaTokens.TrackRowGap))
            CinemaFavouriteButton(
                isFavourite = isFavourite,
                onToggle = onToggleFavourite,
                squared = squared,
            )
            Spacer(Modifier.width(8.dp))
            // Design: rythm_now_playing_full_bleed.html "more-options-btn",
            // identical 48dp rounded-md glass button next to the favourite button.
            CinemaMoreButton(onClick = onMoreOptions ?: {}, enabled = onMoreOptions != null, squared = squared)
        }

        Spacer(Modifier.height(CinemaTokens.MinSectionGap))
        CinemaProgress(
            songId = song.id,
            durationMs = state.durationMs,
            positionMs = positionMs,
            isBuffering = state.isBuffering,
            onSeek = { onEvent(PlayerEvent.SeekTo(it)) },
            straightSeek = straightSeek,
            landscape = landscape,
        )
        Spacer(Modifier.height(CinemaTokens.MinSectionGap))
        CinemaTransportRow(
            state = state,
            onEvent = onEvent,
            compact = compact,
            squared = squared,
        )
    }
}

@Composable
private fun CinemaFavouriteButton(
    isFavourite: Boolean,
    onToggle: () -> Unit,
    squared: Boolean = false,
) {
    val animations = rememberAnimationsEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && animations) 0.95f else 1f,
        animationSpec = if (pressed) RythmMotion.buttonPressDown() else RythmMotion.buttonPressUp(),
        label = "favouritePress",
    )
    val pop = remember { Animatable(1f) }
    LaunchedEffect(isFavourite) {
        if (isFavourite && animations) {
            pop.animateTo(1.2f, tween(durationMillis = 80))
            pop.animateTo(1f, tween(durationMillis = 120))
        }
    }
    val description = stringResource(
        if (isFavourite) R.string.remove_from_favourites else R.string.add_to_favourites,
    )
    val stateLabel = stringResource(
        if (isFavourite) R.string.favourite else R.string.not_favourite,
    )
    val shape = classicShape(CinemaTokens.FavouriteCorner, squared)
    Box(
        modifier = Modifier
            .size(CinemaTokens.FavouriteSize)
            .clip(shape)
            .background(classicFill(squared, CinemaTokens.FavouriteFill))
            .border(1.dp, CinemaTokens.DarkBorder, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onToggle,
            )
            .semantics { stateDescription = stateLabel },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = description,
            tint = CinemaTokens.Coral,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    scaleX = pressScale * pop.value
                    scaleY = pressScale * pop.value
                },
        )
    }
}

/** Track options button matching the design's more-options-btn token for token. */
@Composable
private fun CinemaMoreButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    squared: Boolean = false,
) {
    val animations = rememberAnimationsEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && animations) 0.95f else 1f,
        animationSpec = if (pressed) RythmMotion.buttonPressDown() else RythmMotion.buttonPressUp(),
        label = "moreOptionsPress",
    )
    val shape = classicShape(CinemaTokens.FavouriteCorner, squared)
    Box(
        modifier = Modifier
            .size(CinemaTokens.FavouriteSize)
            .clip(shape)
            .background(classicFill(squared, CinemaTokens.FavouriteFill))
            .border(1.dp, CinemaTokens.DarkBorder, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = stringResource(R.string.overflow_menu),
            tint = CinemaTokens.Ivory,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                },
        )
    }
}

@Composable
private fun CinemaProgress(
    songId: Long,
    durationMs: Long,
    positionMs: State<Long>,
    isBuffering: Boolean,
    onSeek: (Long) -> Unit,
    straightSeek: Boolean = false,
    landscape: Boolean = false,
) {
    var draggingValue by remember(songId) { mutableStateOf<Float?>(null) }
    val duration = durationMs.coerceAtLeast(0L)
    val durationFloat = duration.toFloat().coerceAtLeast(1f)
    val livePosition = positionMs.value.toFloat().coerceIn(0f, durationFloat)
    val shown = draggingValue ?: livePosition
    val heights = remember(songId) { WaveformShape.forSong(songId) }
    val onValueChange: (Float) -> Unit = { fraction ->
        draggingValue = (fraction * durationFloat).coerceIn(0f, durationFloat)
    }
    val onValueChangeFinished: () -> Unit = {
        draggingValue?.let { value ->
            onSeek(value.toLong())
            draggingValue = null
        }
    }
    val fraction = if (duration > 0) shown / durationFloat else 0f

    if (straightSeek) {
        // Classic: the straight thin seek bar instead of the waveform.
        CustomSeekBar(
            value = fraction,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = duration > 0,
            isLandscape = landscape,
            trackColor = CinemaTokens.SlateHigh,
            fillColor = CinemaTokens.Coral,
            thumbColor = CinemaTokens.Ivory,
            label = stringResource(R.string.seek_track_position),
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        WaveformSeekBar(
            value = fraction,
            heights = heights,
            durationMs = duration,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = duration > 0,
            label = stringResource(R.string.seek_track_position),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Spacer(Modifier.height(CinemaTokens.TimeGap))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (duration > 0) formatClock(shown.toLong())
                else stringResource(R.string.unknown_duration),
                style = CinemaTokens.Clock,
                color = CinemaTokens.ElapsedTime,
            )
            if (isBuffering) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = CinemaTokens.Coral,
                    strokeWidth = 2.dp,
                )
            }
        }
        Text(
            text = if (duration > 0) formatClock(duration)
            else stringResource(R.string.unknown_duration),
            style = CinemaTokens.Clock,
            color = CinemaTokens.Muted,
        )
    }
}

@Composable
private fun CinemaTransportRow(
    state: PlayerUiState,
    onEvent: (PlayerEvent) -> Unit,
    compact: Boolean,
    squared: Boolean = false,
) {
    val repeatLabel = when (state.repeat) {
        RepeatMode.OFF -> R.string.repeat_off
        RepeatMode.ALL -> R.string.repeat_all
        RepeatMode.ONE -> R.string.repeat_one
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (compact) {
            Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        } else {
            Arrangement.SpaceBetween
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CinemaToggleButton(
            icon = Icons.Filled.Shuffle,
            active = state.shuffle,
            contentDescription = stringResource(R.string.shuffle),
            stateDescription = stringResource(
                if (state.shuffle) R.string.shuffle_on else R.string.shuffle_off,
            ),
            onClick = { onEvent(PlayerEvent.ToggleShuffle) },
            squared = squared,
        )
        CinemaSkipButton(
            icon = Icons.Filled.SkipPrevious,
            contentDescription = stringResource(R.string.previous),
            size = if (compact) CinemaTokens.SkipSizeCompact else CinemaTokens.SkipSize,
            onClick = { onEvent(PlayerEvent.Previous) },
            squared = squared,
        )
        CinemaPlayButton(
            isPlaying = state.isPlaying,
            compact = compact,
            onClick = { onEvent(PlayerEvent.TogglePlayPause) },
            squared = squared,
        )
        CinemaSkipButton(
            icon = Icons.Filled.SkipNext,
            contentDescription = stringResource(R.string.next),
            size = if (compact) CinemaTokens.SkipSizeCompact else CinemaTokens.SkipSize,
            onClick = { onEvent(PlayerEvent.Next) },
            squared = squared,
        )
        CinemaToggleButton(
            icon = if (state.repeat == RepeatMode.ONE) {
                Icons.Filled.RepeatOne
            } else {
                Icons.Filled.Repeat
            },
            active = state.repeat != RepeatMode.OFF,
            contentDescription = stringResource(repeatLabel),
            stateDescription = stringResource(repeatLabel),
            onClick = { onEvent(PlayerEvent.CycleRepeat) },
            squared = squared,
        )
    }
}

@Composable
private fun CinemaToggleButton(
    icon: ImageVector,
    active: Boolean,
    contentDescription: String,
    stateDescription: String,
    onClick: () -> Unit,
    squared: Boolean = false,
) {
    Box(
        Modifier
            .size(CinemaTokens.MinorTouchSize)
            .clip(classicShape(CinemaTokens.MinorCorner, squared))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.stateDescription = stateDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(CinemaTokens.MinorControlSize)
                .clip(classicShape(CinemaTokens.MinorCorner, squared))
                .background(if (active) CinemaTokens.Slate else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) CinemaTokens.Coral else CinemaTokens.Muted,
                modifier = Modifier.size(CinemaTokens.TransportToggleIconSize),
            )
        }
    }
}

@Composable
private fun CinemaSkipButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    onClick: () -> Unit,
    squared: Boolean = false,
) {
    val animations = rememberAnimationsEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && animations) 0.95f else 1f,
        animationSpec = if (pressed) RythmMotion.buttonPressDown() else RythmMotion.buttonPressUp(),
        label = "skipPress",
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(if (squared) RoundedCornerShape(CinemaTokens.RadiusSmall) else CircleShape)
            .background(if (squared) CinemaTokens.SlateHigh else CinemaTokens.SkipFill)
            .border(1.dp, CinemaTokens.SkipBorder, if (squared) RoundedCornerShape(CinemaTokens.RadiusSmall) else CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = CinemaTokens.Ivory,
            modifier = Modifier.size(CinemaTokens.TransportSkipIconSize),
        )
    }
}

@Composable
private fun CinemaPlayButton(
    isPlaying: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    squared: Boolean = false,
) {
    val animations = rememberAnimationsEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && animations) 0.95f else 1f,
        animationSpec = if (pressed) RythmMotion.buttonPressDown() else RythmMotion.buttonPressUp(),
        label = "playPress",
    )
    val ringScale = remember { Animatable(1f) }
    var previousPlaying by remember { mutableStateOf(isPlaying) }
    LaunchedEffect(isPlaying) {
        if (isPlaying != previousPlaying) {
            previousPlaying = isPlaying
            if (animations) {
                ringScale.animateTo(1.08f, RythmMotion.playPausePulse())
                ringScale.animateTo(1f, RythmMotion.playPausePulse())
            }
        }
    }

    val playSize = if (compact) CinemaTokens.PlaySizeCompact else CinemaTokens.PlaySize
    val totalSize = playSize + CinemaTokens.PlayRingWidth * 2
    val playShape = if (squared) RoundedCornerShape(CinemaTokens.RadiusSmall) else CircleShape
    Box(Modifier.size(totalSize), contentAlignment = Alignment.Center) {
        if (!squared) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = ringScale.value
                        scaleY = ringScale.value
                    }
                    .background(CinemaTokens.PlayHalo, CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .size(playSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(8.dp, playShape)
                .clip(playShape)
                .background(CinemaTokens.Terracotta)
                .border(1.dp, CinemaTokens.PlayBorder, playShape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(
                targetState = isPlaying,
                animationSpec = tween(durationMillis = if (animations) 180 else 0),
                label = "playPauseIcon",
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(
                        if (playing) R.string.pause else R.string.play,
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(CinemaTokens.TransportPlayIconSize),
                )
            }
        }
    }
}

@Composable
private fun CinemaDock(
    nextTitle: String?,
    squared: Boolean = false,
    onOpenUpNext: () -> Unit,
    startPadding: Dp,
    endPadding: Dp,
    bottomInset: Dp,
) {
    val endOfQueue = stringResource(R.string.end_of_queue)
    val openQueueLabel = stringResource(R.string.open_up_next_queue)
    val animations = rememberAnimationsEnabled()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = startPadding,
                end = endPadding,
                top = CinemaTokens.DockTopPadding,
                bottom = CinemaTokens.DockBottomPadding + bottomInset,
            )
            .heightIn(min = CinemaTokens.DockMinHeight)
            .clip(classicShape(CinemaTokens.DockCorner, squared))
            .background(if (squared) CinemaTokens.SlateHigh else CinemaTokens.QueueFill)
            .border(1.dp, CinemaTokens.DarkBorder, classicShape(CinemaTokens.DockCorner, squared))
            .clickable(role = Role.Button, onClick = onOpenUpNext)
            .semantics { contentDescription = openQueueLabel }
            .padding(
                horizontal = CinemaTokens.DockHorizontalPadding,
                vertical = CinemaTokens.DockVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
            contentDescription = null,
            tint = CinemaTokens.Coral,
            modifier = Modifier.size(CinemaTokens.QueueIconSize),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.up_next),
                style = CinemaTokens.DockLabel,
                color = CinemaTokens.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Crossfade(
                targetState = nextTitle ?: endOfQueue,
                animationSpec = tween(durationMillis = if (animations) 180 else 0),
                label = "dockTrack",
            ) { title ->
                Text(
                    text = title,
                    style = CinemaTokens.DockTrack,
                    color = CinemaTokens.Ivory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Icon(
            imageVector = Icons.Filled.ExpandLess,
            contentDescription = null,
            tint = CinemaTokens.Muted,
            modifier = Modifier.size(CinemaTokens.ChevronIconSize),
        )
    }
}

/** mm:ss with a two-digit minute field, as in the design (02:14). */
private fun formatClock(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    val mm = minutes.toString().padStart(2, '0')
    val ss = seconds.toString().padStart(2, '0')
    return if (hours > 0) "$hours:$mm:$ss" else "$mm:$ss"
}

// ---------------------------------------------------------------------------------------------
// Landscape (kept from the warm Stitch player; landscape is out of scope for the Cinema pass)
// ---------------------------------------------------------------------------------------------

@Composable
private fun LandscapeNowPlaying(
    skinName: String = "FULL_BLEED",
    state: PlayerUiState,
    artworkSwipe: ArtworkSwipeState,
    onMoreOptions: (() -> Unit)? = null,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    sleepTimerState: SleepTimerState,
    onOpenUpNext: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onCollapse: () -> Unit,
    geometry: PlayerGeometry,
    window: TrackWindow,
) {
    val song = state.currentSong ?: return
    val density = LocalDensity.current
    val coverSize = with(density) { geometry.expandedArtSize.toDp() }
    val statusTop = with(density) { geometry.statusTop.toDp() }
    val bottomInset = with(density) { geometry.bottomInset.toDp() }
    val leftInset = with(density) { geometry.leftInset.toDp() }
    val rightInset = with(density) { geometry.rightInset.toDp() }

    // Same Cinema visual language as portrait: dark obsidian base + subtle artwork-derived glow.
    val artworkColors = rememberPlayerArtworkColors(
        songId = song.id,
        artworkUri = song.artworkUri,
        isDark = true,
        colorScheme = MaterialTheme.colorScheme,
    )
    val tint by animateColorAsState(
        targetValue = artworkColors.container,
        animationSpec = RythmMotion.artworkTintCrossfade,
        label = "landscapeTint",
    )

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(CinemaTokens.Obsidian)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tint.copy(alpha = 0.22f),
                            tint.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.25f, size.height * 0.50f),
                        radius = size.maxDimension * 0.80f,
                    ),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, CinemaTokens.Obsidian.copy(alpha = 0.35f)),
                    ),
                )
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(
                    start = leftInset,
                    end = rightInset,
                    top = statusTop,
                    bottom = bottomInset,
                ),
        ) {
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(top = LANDSCAPE_ART_TOP_MARGIN_DP.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // LEFT: artwork slot aligned to PlayerGeometry (shared artwork is drawn by PlayerSheet).
                Spacer(Modifier.width(LANDSCAPE_ART_START_DP.dp))
                Box(
                    modifier = Modifier
                        .size(coverSize)
                        .clip(RoundedCornerShape(16.dp)),
                ) {
                    // Frame only; actual image is the shared PlayerSheet artwork.
                    ArtworkSwipeArea(
                        modifier = Modifier.fillMaxSize(),
                        window = window,
                        swipe = artworkSwipe,
                        onSwipeNext = { onEvent(PlayerEvent.Next) },
                        onSwipePrevious = { onEvent(PlayerEvent.Previous) },
                    )
                }

                Spacer(Modifier.width(28.dp))

                // RIGHT: same Cinema elements as portrait. Scrollable on short screens.
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .widthIn(max = LandscapeLayout.CONTENT_MAX_DP.dp)
                        .padding(end = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(Modifier.size(48.dp))
                            // Weighted badge gives large-font text slack so it
                            // cannot crowd the 48dp buttons at font scale 2.0.
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                AudioBadge(album = song.album)
                            }
                            GlassIconButton(
                                icon = Icons.Filled.Bedtime,
                                contentDescription = stringResource(R.string.sleep_timer),
                                onClick = onOpenSleepTimer,
                                stateDescription = stringResource(
                                    if (sleepTimerState != SleepTimerState.Off) R.string.sleep_timer_on else R.string.sleep_timer_off,
                                ),
                                showDot = sleepTimerState != SleepTimerState.Off,
                            )
                        }

                        CinemaContent(
                            song = song,
                            straightSeek = skinName == "CLASSIC",
                            landscape = true,
                            state = state,
                            positionMs = positionMs,
                            onEvent = onEvent,
                            isFavourite = isFavourite,
                            onToggleFavourite = onToggleFavourite,
                            compact = false,
                            startPadding = 0.dp,
                            endPadding = 0.dp,
                        )

                            Spacer(Modifier.height(12.dp))
                        }
                        // Dock is pinned to the bottom of the right column; only
                        // the content above it scrolls at large font sizes.
                        CinemaDock(
                            nextTitle = window.next?.title,
                            onOpenUpNext = onOpenUpNext,
                            startPadding = 0.dp,
                            endPadding = 0.dp,
                            bottomInset = 0.dp,
                        )
                    }
                }
            }

            CollapseKnob(
                onClick = onCollapse,
                isLandscape = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp),
            )
        }
    }
}

/**
 * Artwork surface with the Stitch soft depth: a deep, blurred drop shadow plus the rounded
 * clip. The actual bitmap is still the single shared image drawn by [PlayerSheet]; this frame
 * only provides the shadow layer behind it and does not affect the morph geometry.
 */
@Composable
private fun ArtworkFrame(
    size: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = NowPlayingTokens.ArtworkCornerRadius,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .size(size)
            .shadow(
                elevation = NowPlayingTokens.ArtworkShadowElevation,
                shape = RoundedCornerShape(cornerRadius),
                clip = false,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun PlayerControls(
    state: PlayerUiState,
    positionMs: State<Long>,
    onEvent: (PlayerEvent) -> Unit,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    sleepTimerState: SleepTimerState,
    onOpenUpNext: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    horizontalAlignment: Alignment.Horizontal,
    accent: Color,
    isLandscape: Boolean,
) {
    val song = state.currentSong ?: return
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = horizontalAlignment,
    ) {
        // S2: title/artist crossfade on track change (no instant swap).
        AnimatedContent(
            targetState = song,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "trackMeta",
        ) { current ->
            Column(horizontalAlignment = horizontalAlignment) {
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = if (horizontalAlignment == Alignment.Start) TextAlign.Start else TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth().basicMarquee(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = current.artist,
                    style = NowPlayingTokens.NowPlayingArtist,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = if (horizontalAlignment == Alignment.Start) TextAlign.Start else TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth().basicMarquee(),
                )
            }
        }
        Spacer(Modifier.height(24.dp))

        ProgressSection(
            songId = song.id,
            durationMs = state.durationMs,
            positionMs = positionMs,
            isBuffering = state.isBuffering,
            onSeek = { onEvent(PlayerEvent.SeekTo(it)) },
            accent = accent,
            isLandscape = isLandscape,
        )

        Spacer(Modifier.height(24.dp))
        TransportRow(
            state = state,
            onEvent = onEvent,
            accent = accent,
            isLandscape = isLandscape,
        )
        Spacer(Modifier.height(24.dp))
        ActionRow(
            isFavourite = isFavourite,
            onToggleFavourite = onToggleFavourite,
            sleepTimerState = sleepTimerState,
            onOpenSleepTimer = onOpenSleepTimer,
            onOpenUpNext = onOpenUpNext,
            isLandscape = isLandscape,
        )
    }
}

@Composable
private fun TransportRow(
    state: PlayerUiState,
    onEvent: (PlayerEvent) -> Unit,
    accent: Color,
    isLandscape: Boolean,
) {
    val playSize = if (isLandscape) NowPlayingTokens.PlayButtonSizeLandscape else NowPlayingTokens.PlayButtonSize
    val playIconSize = if (isLandscape) NowPlayingTokens.PlayIconSizeLandscape else NowPlayingTokens.PlayIconSize
    val prevNextIconSize = if (isLandscape) 30.dp else 32.dp
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerActionButton(
            icon = Icons.Filled.Shuffle,
            active = state.shuffle,
            contentDescription = stringResource(R.string.shuffle),
            stateDescription = stringResource(
                if (state.shuffle) R.string.shuffle_on else R.string.shuffle_off,
            ),
            onClick = { onEvent(PlayerEvent.ToggleShuffle) },
            iconSize = NowPlayingTokens.TransportToggleIconSize,
        )
        IconButton(onClick = { onEvent(PlayerEvent.Previous) }, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.previous),
                modifier = Modifier.size(prevNextIconSize),
            )
        }
        FilledIconButton(
            onClick = { onEvent(PlayerEvent.TogglePlayPause) },
            modifier = Modifier
                .size(playSize)
                .shadow(8.dp, RoundedCornerShape(32.dp)),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (isLandscape) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = if (isLandscape) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
            ),
        ) {
            Icon(
                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(
                    if (state.isPlaying) R.string.pause else R.string.play,
                ),
                modifier = Modifier.size(playIconSize),
            )
        }
        IconButton(onClick = { onEvent(PlayerEvent.Next) }, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.next),
                modifier = Modifier.size(prevNextIconSize),
            )
        }
        val repeatLabel = when (state.repeat) {
            RepeatMode.OFF -> R.string.repeat_off
            RepeatMode.ALL -> R.string.repeat_all
            RepeatMode.ONE -> R.string.repeat_one
        }
        PlayerActionButton(
            icon = if (state.repeat == RepeatMode.ONE) {
                Icons.Filled.RepeatOne
            } else {
                Icons.Filled.Repeat
            },
            active = state.repeat != RepeatMode.OFF,
            contentDescription = stringResource(repeatLabel),
            stateDescription = stringResource(repeatLabel),
            onClick = { onEvent(PlayerEvent.CycleRepeat) },
            iconSize = NowPlayingTokens.TransportToggleIconSize,
        )
    }
}

@Composable
private fun ActionRow(
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    sleepTimerState: SleepTimerState,
    onOpenSleepTimer: () -> Unit,
    onOpenUpNext: () -> Unit,
    isLandscape: Boolean,
) {
    val showActionLabels = LocalDensity.current.fontScale <= if (isLandscape) 1.5f else 1.3f
    val labelStyle = NowPlayingTokens.NowPlayingLabel
    val sleepLabel = when (val timer = sleepTimerState) {
        is SleepTimerState.Running -> formatDuration(timer.remainingMs)
        SleepTimerState.EndOfTrack -> stringResource(R.string.sleep_timer_end_of_track)
        SleepTimerState.Off -> stringResource(R.string.sleep_timer)
    }

    if (isLandscape) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionItem(
                icon = Icons.Filled.Bedtime,
                active = sleepTimerState != SleepTimerState.Off,
                contentDescription = stringResource(R.string.sleep_timer),
                stateDescription = stringResource(
                    if (sleepTimerState == SleepTimerState.Off) {
                        R.string.sleep_timer_off
                    } else {
                        R.string.sleep_timer_on
                    },
                ),
                label = sleepLabel,
                onClick = onOpenSleepTimer,
                isLandscape = true,
                showLabels = showActionLabels,
                labelStyle = labelStyle,
            )
            ActionItem(
                icon = Icons.AutoMirrored.Filled.QueueMusic,
                active = false,
                contentDescription = stringResource(R.string.up_next),
                label = stringResource(R.string.up_next),
                onClick = onOpenUpNext,
                isLandscape = true,
                showLabels = showActionLabels,
                labelStyle = labelStyle,
            )
            ActionItem(
                icon = Icons.Filled.FavoriteBorder,
                activeIcon = Icons.Filled.Favorite,
                active = isFavourite,
                activeTint = favouriteTint(),
                popOnToggle = true,
                contentDescription = stringResource(
                    if (isFavourite) R.string.remove_from_favourites else R.string.add_to_favourites,
                ),
                stateDescription = stringResource(
                    if (isFavourite) R.string.remove_from_favourites else R.string.add_to_favourites,
                ),
                label = stringResource(R.string.favourite),
                onClick = onToggleFavourite,
                isLandscape = true,
                showLabels = showActionLabels,
                labelStyle = labelStyle,
            )
        }
    }
}

@Composable
private fun ActionItem(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    isLandscape: Boolean,
    showLabels: Boolean,
    labelStyle: TextStyle,
    label: String? = null,
    active: Boolean = false,
    activeIcon: ImageVector? = null,
    activeTint: Color? = null,
    popOnToggle: Boolean = false,
    stateDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    PlayerActionButton(
        icon = icon,
        contentDescription = contentDescription,
        stateDescription = stateDescription,
        label = if (showLabels) label else null,
        onClick = onClick,
        active = active,
        activeIcon = activeIcon,
        activeTint = activeTint,
        popOnToggle = popOnToggle,
        iconSize = if (isLandscape) {
            NowPlayingTokens.ActionIconSizeLandscape
        } else {
            NowPlayingTokens.ActionIconSize
        },
        labelStyle = labelStyle,
        layout = if (isLandscape) {
            ActionButtonLayout.Horizontal
        } else {
            ActionButtonLayout.Vertical
        },
        showStateIndicator = false,
        modifier = modifier.padding(
            horizontal = if (isLandscape) 12.dp else 8.dp,
            vertical = 8.dp,
        ),
    )
}

@Composable
private fun CollapseKnob(
    onClick: () -> Unit,
    isLandscape: Boolean = false,
    modifier: Modifier = Modifier,
) {
    // Full-width hit strip for the tiny knob: no rectangular ripple that would
    // contradict the small rounded handle visual; the tap still collapses.
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .fillMaxWidth()
            .height(NowPlayingTokens.KnobTouchHeight)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = NowPlayingTokens.KnobWidth, height = NowPlayingTokens.KnobHeight)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    if (isLandscape) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                    },
                ),
        )
    }
}

@Composable
internal fun ArtworkSwipeArea(
    modifier: Modifier,
    window: TrackWindow,
    swipe: ArtworkSwipeState,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    vinyl: Boolean = false,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // Latest settle wins: a new drag cancels the running animation.
    var settleJob by remember(window.current?.uid) { mutableStateOf<Job?>(null) }
    var swipeWidthPx by remember { mutableFloatStateOf(1f) }
    // Vinyl only: a single quiet tick when the drag first becomes a valid release-to-swap.
    var commitTickFelt by remember { mutableStateOf(false) }

    fun settle(target: Float, initialVelocityPx: Float, onDone: (() -> Unit)? = null) {
        settleJob?.cancel()
        settleJob = scope.launch {
            androidx.compose.animation.core.animate(
                initialValue = swipe.offsetPx,
                targetValue = target,
                initialVelocity = initialVelocityPx,
                animationSpec = if (vinyl) {
                    // Vinyl: committed swipes keep their momentum and land firmly; cancelled
                    // drags recoil like a soft rubber band.
                    if (target == 0f) {
                        spring(dampingRatio = 0.82f, stiffness = 320f)
                    } else {
                        spring(dampingRatio = 0.88f, stiffness = 420f)
                    }
                } else {
                    spring(dampingRatio = 0.9f, stiffness = 420f)
                },
            ) { value, _ ->
                swipe.offsetPx = value
                swipe.dragProgress = (value / swipeWidthPx.coerceAtLeast(1f)).coerceIn(-1f, 1f)
            }
            onDone?.invoke()
            if (target == 0f) {
                swipe.active = false
                swipe.committed = false
                swipe.committedDirection = 0
                swipe.dragProgress = 0f
            } else {
                swipe.committed = true
            }
        }
    }

    // A committed swipe that never produces a track change springs back.
    LaunchedEffect(swipe.committed, window.current?.uid) {
        if (swipe.committed) {
            delay(PlayerGestureConfig.TRANSITION_TIMEOUT_MS)
            if (swipe.offsetPx != 0f) settle(0f, 0f)
        }
    }

    // When the track actually changes, snap the gesture holder back to neutral so the
    // new artwork is centered (the Vinyl disc swap captures the committed direction first).
    LaunchedEffect(window.current?.uid) {
        settleJob?.cancel()
        swipe.reset()
    }

    Box(
        modifier = modifier.pointerInput(
            window.current?.uid,
            window.hasPrevious,
            window.hasNext,
        ) {
            val tracker = VelocityTracker()
            detectHorizontalDragGestures(
                onDragStart = {
                    settleJob?.cancel()
                    tracker.resetTracking()
                    swipe.active = true
                    swipe.dragging = true
                    swipe.committedDirection = 0
                    commitTickFelt = false
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    swipeWidthPx = width
                    // Blocked direction: heavy damping (rubber-band at queue ends).
                    val blocked = (dragAmount < 0 && !window.hasNext) ||
                        (dragAmount > 0 && !window.hasPrevious)
                    val damped = if (blocked) {
                        if (vinyl) {
                            // Vinyl: resistance grows the further the record is pulled past the end.
                            val overscroll = (kotlin.math.abs(swipe.offsetPx) / width).coerceIn(0f, 1f)
                            dragAmount * (0.42f - 0.20f * overscroll)
                        } else {
                            dragAmount * 0.35f
                        }
                    } else {
                        dragAmount
                    }
                    swipe.offsetPx = (swipe.offsetPx + damped).coerceIn(-width, width)
                    swipe.dragProgress = (swipe.offsetPx / width).coerceIn(-1f, 1f)
                    if (vinyl) {
                        val velocityDpPerSec = tracker.calculateVelocity().x / density.density
                        val candidate = resolveSwipe(
                            distanceFraction = swipe.dragProgress,
                            velocityDpPerSec = velocityDpPerSec,
                            hasPrevious = window.hasPrevious,
                            hasNext = window.hasNext,
                        )
                        if (candidate != SwipeAction.NONE && !commitTickFelt) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            commitTickFelt = true
                        } else if (candidate == SwipeAction.NONE) {
                            commitTickFelt = false
                        }
                    }
                },
                onDragEnd = {
                    swipe.dragging = false
                    val width = swipeWidthPx.coerceAtLeast(1f)
                    val velocityPx = tracker.calculateVelocity().x
                    val velocityDpPerSec = velocityPx / density.density
                    when (
                        resolveSwipe(
                            distanceFraction = swipe.offsetPx / width,
                            velocityDpPerSec = velocityDpPerSec,
                            hasPrevious = window.hasPrevious,
                            hasNext = window.hasNext,
                        )
                    ) {
                        SwipeAction.NEXT -> {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            swipe.committedDirection = -1
                            // Fast swipes keep their velocity so the slide always shows.
                            settle(-width, velocityPx) { onSwipeNext() }
                        }
                        SwipeAction.PREVIOUS -> {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            swipe.committedDirection = 1
                            settle(width, velocityPx) { onSwipePrevious() }
                        }
                        SwipeAction.NONE -> settle(0f, velocityPx)
                    }
                },
                onDragCancel = {
                    swipe.dragging = false
                    settle(0f, 0f)
                },
            )
        },
    )
}

@Composable
private fun ProgressSection(
    songId: Long,
    durationMs: Long,
    positionMs: State<Long>,
    isBuffering: Boolean,
    onSeek: (Long) -> Unit,
    accent: Color,
    isLandscape: Boolean,
) {
    var draggingValue by remember(songId) { mutableStateOf<Float?>(null) }
    val duration = durationMs.coerceAtLeast(0L)
    val durationFloat = duration.toFloat().coerceAtLeast(1f)
    val livePosition = positionMs.value.toFloat().coerceIn(0f, durationFloat)
    val shown = draggingValue ?: livePosition

    CustomSeekBar(
        value = if (duration > 0) shown / durationFloat else 0f,
        onValueChange = { fraction ->
            draggingValue = (fraction * durationFloat).coerceIn(0f, durationFloat)
        },
        onValueChangeFinished = {
            draggingValue?.let { value ->
                onSeek(value.toLong())
                draggingValue = null
            }
        },
        enabled = duration > 0,
        isLandscape = isLandscape,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        fillColor = MaterialTheme.colorScheme.tertiary,
        thumbColor = MaterialTheme.colorScheme.onSurface,
        label = stringResource(R.string.seek_track_position),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (duration > 0) formatDuration(shown.toLong())
                else stringResource(R.string.unknown_duration),
                style = NowPlayingTokens.NowPlayingLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isBuffering) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            }
        }
        Text(
            text = if (duration > 0) formatDuration(duration)
            else stringResource(R.string.unknown_duration),
            style = NowPlayingTokens.NowPlayingLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Light sheets (both orientations)
// ---------------------------------------------------------------------------------------------

/**
 * The Cinema sheet outline: 1dp sheet border on the top, left and right edges only, following
 * the 24dp top corners. `ModalBottomSheet` already supplies the sheet elevation and scrim, so
 * no second shadow is drawn.
 */
internal fun Modifier.sheetOutline(
    borderColor: Color = CinemaTokens.SheetBorder,
): Modifier = drawWithContent {
    drawContent()
    val stroke = 1.dp.toPx()
    val inset = stroke / 2f
    val radius = CinemaTokens.RadiusSheet.toPx()
    val width = size.width
    val height = size.height
    val path = Path().apply {
        moveTo(inset, height)
        lineTo(inset, radius)
        arcTo(
            rect = Rect(inset, inset, inset + radius * 2f, inset + radius * 2f),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false,
        )
        lineTo(width - inset - radius, inset)
        arcTo(
            rect = Rect(
                width - inset - radius * 2f,
                inset,
                width - inset,
                inset + radius * 2f,
            ),
            startAngleDegrees = 270f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false,
        )
        lineTo(width - inset, height)
    }
    drawPath(path, borderColor, style = Stroke(width = stroke))
}

@Composable
internal fun SheetHeader(
    title: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = CinemaTokens.SheetTitle,
            color = CinemaTokens.SheetText,
        )
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.close_sheet_action),
                tint = CinemaTokens.SheetMuted,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}





