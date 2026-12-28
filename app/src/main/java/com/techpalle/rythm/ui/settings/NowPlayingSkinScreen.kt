package com.techpalle.rythm.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.player.PlayerSkin
import com.techpalle.rythm.ui.player.RealisticSkinPlayer
import com.techpalle.rythm.ui.player.SkinCallbacks
import com.techpalle.rythm.ui.player.SkinTrackInfo
import com.techpalle.rythm.ui.theme.CinemaTokens
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.rememberAnimationsEnabled
import kotlin.math.abs

/**
 * Settings -> Now Playing style preview deck. Four swipeable skins, starting on the currently
 * shipped default (Full Bleed). Only the top play/pause circle and the Vinyl disc-swipe gesture
 * are interactive; all controls drawn inside each skin card are visual placeholders.
 */
@Composable
fun NowPlayingSkinScreen(
    song: Song?,
    isPlaying: Boolean,
    positionMs: State<Long>,
    durationMs: Long,
    upNextTitle: String?,
    selectedSkinName: String = PlayerSkin.FULL_BLEED.name,
    onApplySkin: (String) -> Unit = {},
    onBack: () -> Unit,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    var previewPlaying by remember { mutableStateOf(isPlaying) }
    LaunchedEffect(isPlaying) { previewPlaying = isPlaying }
    var fullScreenSkin by remember { mutableStateOf<PlayerSkin?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val localView = androidx.compose.ui.platform.LocalView.current
    val hostActivity = context as? android.app.Activity
    LaunchedEffect(fullScreenSkin) {
        val window = hostActivity?.window ?: return@LaunchedEffect
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, localView)
        val fs = fullScreenSkin
        if (fs != null) {
            hostActivity?.requestedOrientation = if (fs.showcaseLandscape) {
                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        } else {
            hostActivity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            if (fullScreenSkin != null) {
                hostActivity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                hostActivity?.window?.let { window ->
                    androidx.core.view.WindowCompat.getInsetsController(window, localView)
                        .show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }
    androidx.activity.compose.BackHandler(enabled = fullScreenSkin != null) {
        fullScreenSkin = null
    }

    val skins = PlayerSkin.entries
    val selectedSkin = skins.firstOrNull { it.name == selectedSkinName } ?: PlayerSkin.FULL_BLEED
    val pagerState = rememberPagerState(
        initialPage = skins.indexOf(selectedSkin).coerceAtLeast(0),
        pageCount = { skins.size },
    )
    val activeSkin = skins[pagerState.currentPage.coerceIn(skins.indices)]
    val currentPosition by positionMs
    val previewToggleDesc = stringResource(
        if (previewPlaying) R.string.skin_preview_pause else R.string.skin_preview_play,
    )
    val totalDuration = if (durationMs > 0L) durationMs else song?.durationMs ?: 0L
    val progress = if (totalDuration > 0L) {
        (currentPosition.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
    } else {
        0.46f
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaTokens.Obsidian),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top bar: back navigation, counter, and the one working preview play/pause circle.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(CinemaTokens.Graphite, CircleShape)
                    .border(0.7.dp, CinemaTokens.DarkBorder, CircleShape)
                    .clickable(onClick = onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.skins_back),
                    tint = CinemaTokens.Ivory,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.skins_header_label),
                    color = CinemaTokens.Muted,
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp,
                )
                Text(
                    text = "%02d / %02d".format(pagerState.currentPage + 1, skins.size),
                    color = CinemaTokens.Coral,
                    fontFamily = SpaceMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(CinemaTokens.Graphite, CircleShape)
                    .border(0.7.dp, CinemaTokens.DarkBorder, CircleShape)
                    .clickable { previewPlaying = !previewPlaying }
                    .semantics {
                        contentDescription = previewToggleDesc
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (previewPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = CinemaTokens.Coral,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val logicalWidth = 278.dp
            val logicalHeight = 488.dp
            val cardWidth = (maxWidth * 0.78f).coerceAtMost(logicalWidth)
            val sidePadding = ((maxWidth - cardWidth) / 2f).coerceAtLeast(0.dp)
            val availableHeight = (maxHeight - 24.dp).coerceAtLeast(240.dp)
            val fitScale = (availableHeight / logicalHeight).coerceIn(0.45f, 1f)

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(logicalHeight * fitScale + 16.dp),
                    pageSize = PageSize.Fixed(cardWidth),
                    contentPadding = PaddingValues(horizontal = sidePadding),
                    pageSpacing = 12.dp,
                    verticalAlignment = Alignment.CenterVertically,
                    beyondViewportPageCount = 0,
                ) { page ->
                    val skin = skins[page]
                    val active = pagerState.currentPage == page &&
                        abs(pagerState.currentPageOffsetFraction) < 0.02f
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(logicalWidth, logicalHeight)
                                .graphicsLayer {
                                    val inactive = if (active || !animationsEnabled) 1f else 0.95f
                                    val s = fitScale * inactive
                                    scaleX = s
                                    scaleY = s
                                },
                        ) {
                            PlayerSkinCard(
                                skin = skin,
                                song = song,
                                playing = previewPlaying,
                                active = active,
                                progress = progress,
                                positionMs = currentPosition,
                                durationMs = totalDuration,
                                upNextTitle = upNextTitle,
                                animationsEnabled = animationsEnabled,
                                modifier = Modifier.fillMaxSize(),
                                onTap = if (skin.isRealistic) {
                                    { fullScreenSkin = skin }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }

                // Quick-jump dots (visual only; swiping changes the skin).
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    skins.forEachIndexed { index, _ ->
                        val isCurrent = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .size(width = if (isCurrent) 24.dp else 8.dp, height = 8.dp)
                                .background(
                                    if (isCurrent) CinemaTokens.Coral else CinemaTokens.DarkBorder,
                                    CircleShape,
                                ),
                        )
                    }
                }
            }
        }

        // Docked bottom info (visual only).
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CinemaTokens.Graphite)
                .border(0.5.dp, CinemaTokens.DarkBorder, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(activeSkin.titleRes),
                    color = CinemaTokens.Ivory,
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                )
                Spacer(Modifier.width(8.dp))
                val isApplied = activeSkin.name == selectedSkinName
                val badge = when {
                    isApplied -> stringResource(R.string.skin_badge_active)
                    activeSkin == PlayerSkin.VINYL || activeSkin.isRealistic -> stringResource(R.string.skin_badge_new)
                    else -> stringResource(R.string.skin_badge_preview)
                }
                Text(
                    text = badge,
                    color = CinemaTokens.Coral,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .background(CinemaTokens.Slate, CircleShape)
                        .border(0.7.dp, CinemaTokens.Coral.copy(alpha = 0.4f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(activeSkin.descRes),
                color = CinemaTokens.Muted,
                fontFamily = OutfitFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
            )
            Spacer(Modifier.height(14.dp))
            val isApplied = activeSkin.name == selectedSkinName
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isApplied) CinemaTokens.Slate else CinemaTokens.Coral, CircleShape)
                    .border(1.dp, if (isApplied) CinemaTokens.Coral.copy(alpha = 0.45f) else CinemaTokens.Coral, CircleShape)
                    .clickable { onApplySkin(activeSkin.name) }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = if (isApplied) CinemaTokens.Coral else CinemaTokens.Obsidian,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isApplied) {
                        stringResource(R.string.skin_style_is_active, stringResource(activeSkin.titleRes))
                    } else {
                        stringResource(R.string.skin_use_style, stringResource(activeSkin.titleRes))
                    },
                    color = if (isApplied) CinemaTokens.Ivory else CinemaTokens.Obsidian,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
        }
    }
    val fs = fullScreenSkin
    if (fs != null) {
        val fsTitle = song?.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.skin_no_track)
        val fsSubtitle = when {
            song == null -> stringResource(R.string.skin_offline_library)
            song.artist.isNotBlank() && song.album.isNotBlank() -> "${song.artist} · ${song.album}"
            song.artist.isNotBlank() -> song.artist
            song.album.isNotBlank() -> song.album
            else -> stringResource(R.string.skin_offline_library)
        }
        val fsPosition = androidx.compose.runtime.rememberUpdatedState(currentPosition)
        Box(Modifier.fillMaxSize().background(CinemaTokens.Obsidian)) {
            RealisticSkinPlayer(
                skin = fs,
                track = SkinTrackInfo(
                    songId = song?.id ?: -1L,
                    title = fsTitle,
                    artist = fsSubtitle,
                    album = song?.album ?: "",
                    artworkUri = song?.artworkUri,
                    playing = previewPlaying,
                    durationMs = totalDuration,
                    shuffle = false,
                    repeatOn = false,
                    repeatOne = false,
                    favourite = true,
                    nextTitle = upNextTitle,
                    sleepTimerActive = false,
                ),
                positionMs = fsPosition,
                actions = SkinCallbacks(
                    playPause = { previewPlaying = !previewPlaying },
                    collapse = { fullScreenSkin = null },
                ),
                swipe = null,
                isLandscape = false,
                showcase = true,
                onHeroTap = { fullScreenSkin = null },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    }
}
