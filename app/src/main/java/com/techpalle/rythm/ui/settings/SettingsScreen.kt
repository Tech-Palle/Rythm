package com.techpalle.rythm.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.library.WaveformMark
import com.techpalle.rythm.ui.theme.AppColorPalettes
import com.techpalle.rythm.ui.theme.LibraryPalette
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.libraryPalette
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Settings page following the Stitch settings design. Library & Scanning
 * controls (Rescan, Ignore short clips) are wired to [SettingsUiState]/
 * [SettingsEvent]; the remaining rows are still visual placeholders.
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState = SettingsUiState(),
    onEvent: (SettingsEvent) -> Unit = {},
    playerSkinName: String = "FULL_BLEED",
    onOpenNowPlayingStyle: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
) {
    val palette = libraryPalette()
    Column(Modifier.fillMaxSize().background(palette.background)) {
        SettingsHeader(palette)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .bottomOverscrollStretch(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = listBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                LibraryStatusCard(
                    palette = palette,
                    rescanning = state.isRescanning,
                    onRescan = { onEvent(SettingsEvent.Rescan) },
                )
            }

            item {
                SettingsSection(palette, stringResource(R.string.settings_section_library)) {
                    ShortClipsRow(
                        palette = palette,
                        seconds = state.ignoreShortClipsSeconds,
                        onCommit = { onEvent(SettingsEvent.IgnoreShortClipsChanged(it)) },
                    )
                }
            }

            item {
                SettingsSection(palette, stringResource(R.string.settings_section_playback)) {
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.AllInclusive,
                        title = stringResource(R.string.settings_gapless),
                        description = stringResource(R.string.settings_gapless_desc),
                        checked = true,
                    )
                    SettingsDivider(palette)
                    SettingsValueRow(
                        palette = palette,
                        icon = Icons.Filled.Tune,
                        title = stringResource(R.string.settings_crossfade),
                        description = stringResource(R.string.settings_crossfade_desc),
                        value = stringResource(R.string.settings_crossfade_value),
                    )
                    SettingsDivider(palette)
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.Headphones,
                        title = stringResource(R.string.settings_headset_resume),
                        description = stringResource(R.string.settings_headset_resume_desc),
                        checked = true,
                    )
                    SettingsDivider(palette)
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.PlayCircle,
                        title = stringResource(R.string.settings_app_resume),
                        description = stringResource(R.string.settings_app_resume_desc),
                        checked = false,
                    )
                }
            }

            item {
                SettingsSection(palette, stringResource(R.string.settings_section_audio)) {
                    SettingsChevronRow(
                        palette = palette,
                        icon = Icons.Filled.Equalizer,
                        iconTint = palette.accent,
                        title = stringResource(R.string.settings_equalizer),
                        description = stringResource(R.string.settings_equalizer_desc),
                    )
                    SettingsDivider(palette)
                    SettingsValueRow(
                        palette = palette,
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        title = stringResource(R.string.settings_replaygain),
                        description = stringResource(R.string.settings_replaygain_desc),
                        value = stringResource(R.string.settings_replaygain_value),
                    )
                }
            }

            item {
                SettingsSection(palette, stringResource(R.string.settings_section_appearance)) {
                    AppColorRow(
                        palette = palette,
                        selectedColorId = state.appColorId,
                        onSelectColor = { onEvent(SettingsEvent.AppColorChanged(it)) },
                    )
                }
            }

            item {
                SettingsSection(palette, stringResource(R.string.settings_section_player)) {
                    SettingsValueRow(
                        palette = palette,
                        icon = Icons.Filled.Album,
                        iconTint = palette.accent,
                        title = stringResource(R.string.settings_player_style),
                        description = stringResource(R.string.settings_player_style_desc),
                        value = stringResource(
                            com.techpalle.rythm.ui.settings.PlayerSkin.entries
                                .firstOrNull { it.name == playerSkinName }?.titleRes
                                ?: R.string.settings_player_style_value,
                        ),
                        showChevron = true,
                        onClick = onOpenNowPlayingStyle,
                    )
                }
            }

            item {
                SettingsSection(palette, stringResource(R.string.settings_section_storage)) {
                    SettingsCacheRow(palette)
                    SettingsDivider(palette)
                    SettingsChevronRow(
                        palette = palette,
                        icon = Icons.Filled.Info,
                        title = stringResource(R.string.settings_about),
                        description = stringResource(R.string.settings_about_desc),
                        onClick = onOpenAbout,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsHeader(palette: LibraryPalette) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(palette.tabUnselectedFill, RoundedCornerShape(6.dp))
                .border(1.dp, palette.glassBorder, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            WaveformMark(color = palette.accent)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.settings_title),
            color = palette.primaryText,
            fontFamily = PlayfairDisplayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 24.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.settings_version),
            color = palette.secondaryText,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
            modifier = Modifier
                .background(palette.glassFill, CircleShape)
                .border(0.5.dp, palette.glassBorder.copy(alpha = 0.6f), CircleShape)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        }
        HorizontalDivider(thickness = 0.5.dp, color = palette.glassBorder.copy(alpha = 0.6f))
    }
}

@Composable
private fun LibraryStatusCard(
    palette: LibraryPalette,
    rescanning: Boolean,
    onRescan: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.glassFill, RoundedCornerShape(24.dp))
            .border(0.7.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(palette.rowHighlightFill, RoundedCornerShape(16.dp))
                .border(1.dp, palette.glassBorder, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            WaveformMark(color = palette.accent)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_offline_library),
                style = StitchType.rowTitle,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.settings_library_summary),
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clickable(enabled = !rescanning, role = Role.Button, onClick = onRescan)
                .background(palette.rowHighlightFill, CircleShape)
                .border(1.dp, palette.glassBorder, CircleShape)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.settings_rescan),
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = palette.primaryText,
            )
        }
    }
}

@Composable
private fun SettingsSection(
    palette: LibraryPalette,
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = StitchType.meta.copy(
                color = palette.secondaryText,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(start = 4.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.glassFill, RoundedCornerShape(24.dp))
                .border(0.7.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
            content = content,
        )
    }
}

@Composable
private fun SettingsDivider(palette: LibraryPalette) {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = palette.glassBorder.copy(alpha = 0.4f),
    )
}

@Composable
private fun SettingsRow(
    palette: LibraryPalette,
    icon: ImageVector,
    iconTint: Color = palette.secondaryText,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = StitchType.rowTitle,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = description,
                style = StitchType.body,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun SettingsToggle(checked: Boolean, palette: LibraryPalette) {
    val track = if (checked) palette.accent else palette.progressTrack
    val knob = if (checked) palette.onAccent else palette.secondaryText
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 24.dp)
            .background(track, CircleShape)
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                .background(knob, CircleShape),
        )
    }
}

@Composable
private fun SettingsToggleRow(
    palette: LibraryPalette,
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)? = null,
) {
    val modifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        )
    } else {
        Modifier
    }
    SettingsRow(palette, icon, palette.secondaryText, title, description, modifier = modifier) {
        SettingsToggle(checked, palette)
    }
}

@Composable
private fun SettingsPill(palette: LibraryPalette, text: String, mono: Boolean = true) {
    Text(
        text = text,
        color = palette.accent,
        fontFamily = if (mono) SpaceMonoFamily else OutfitFamily,
        fontWeight = if (mono) FontWeight.Normal else FontWeight.SemiBold,
        fontSize = if (mono) 12.sp else 12.sp,
        modifier = Modifier
            .background(palette.rowHighlightFill, CircleShape)
            .border(0.5.dp, palette.glassBorder.copy(alpha = 0.6f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun SettingsValueRow(
    palette: LibraryPalette,
    icon: ImageVector,
    iconTint: Color = palette.secondaryText,
    title: String,
    description: String,
    value: String,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    SettingsRow(
        palette = palette,
        icon = icon,
        iconTint = iconTint,
        title = title,
        description = description,
        modifier = if (onClick != null) {
            Modifier.clickable(role = Role.Button, onClick = onClick)
        } else {
            Modifier
        },
    ) {
        val pillMono = value == stringResource(R.string.settings_crossfade_value)
        if (showChevron) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingsPill(palette, value, mono = pillMono)
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.secondaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            SettingsPill(palette, value, mono = pillMono)
        }
    }
}

@Composable
private fun SettingsChevronRow(
    palette: LibraryPalette,
    icon: ImageVector,
    iconTint: Color = palette.secondaryText,
    title: String,
    description: String,
    onClick: (() -> Unit)? = null,
) {
    SettingsRow(
        palette = palette,
        icon = icon,
        iconTint = iconTint,
        title = title,
        description = description,
        modifier = if (onClick != null) {
            Modifier.clickable(role = Role.Button, onClick = onClick)
        } else {
            Modifier
        },
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Appearance > App color: swatch picker fed by [AppColorPalettes] (add entries there only). */
@Composable
private fun AppColorRow(
    palette: LibraryPalette,
    selectedColorId: String,
    onSelectColor: (String) -> Unit,
) {
    val selectedPalette = AppColorPalettes.byId(selectedColorId)
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Palette,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_app_color),
                    style = StitchType.rowTitle,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.settings_app_color_desc),
                    style = StitchType.body,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            SettingsPill(palette, stringResource(selectedPalette.nameRes), mono = false)
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .padding(start = 36.dp)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppColorPalettes.all.forEach { option ->
                val selected = option.id == selectedPalette.id
                val label = stringResource(option.nameRes)
                val ringScale by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.82f,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    label = "colorSwatchRing",
                )
                val ringAlpha by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    label = "colorSwatchRingAlpha",
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onSelectColor(option.id) },
                        )
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .graphicsLayer {
                                scaleX = ringScale
                                scaleY = ringScale
                                alpha = ringAlpha
                            }
                            .border(2.dp, palette.primaryText, CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(option.swatch, CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortClipsRow(
    palette: LibraryPalette,
    seconds: Int,
    onCommit: (Int) -> Unit,
) {
    // While dragging, show the snapped value live; only the release commits it.
    var draggingSeconds by remember { mutableStateOf<Int?>(null) }
    val displayedSeconds = draggingSeconds ?: seconds
    val summary = if (displayedSeconds <= 0) {
        stringResource(R.string.settings_slider_off)
    } else {
        stringResource(R.string.settings_ignore_short_clips_desc, displayedSeconds)
    }
    val valueLabel = if (displayedSeconds <= 0) {
        stringResource(R.string.settings_slider_off)
    } else {
        stringResource(R.string.settings_short_clips_seconds, displayedSeconds)
    }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.FilterAlt,
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_ignore_short_clips),
                    style = StitchType.rowTitle,
                    color = palette.primaryText,
                )
                Text(
                    text = summary,
                    style = StitchType.body,
                    color = palette.secondaryText,
                )
            }
            SettingsPill(palette, valueLabel)
        }
        Spacer(Modifier.height(4.dp))
        Column(Modifier.padding(start = 36.dp)) {
            ShortClipSlider(
                value = displayedSeconds,
                label = stringResource(R.string.settings_ignore_short_clips),
                valueDescription = valueLabel,
                palette = palette,
                onValueChange = { draggingSeconds = it },
                onValueChangeFinished = {
                    val committed = LibraryFilterSettings.normalizeSeconds(
                        draggingSeconds ?: seconds,
                    )
                    draggingSeconds = null
                    onCommit(committed)
                },
            )
        }
    }
}

/**
 * Settings design slider: a thin outlined track with a small circular thumb and
 * Off / 60s / 120s labels. Values snap to 5-second steps; dragging previews the
 * value live and releasing commits once.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortClipSlider(
    value: Int,
    label: String,
    valueDescription: String,
    palette: LibraryPalette,
    onValueChange: (Int) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val minSeconds = LibraryFilterSettings.MIN_IGNORE_SHORT_CLIPS_SECONDS
    val maxSeconds = LibraryFilterSettings.MAX_IGNORE_SHORT_CLIPS_SECONDS
    val sliderSteps = (maxSeconds - minSeconds) / LibraryFilterSettings.STEP_SECONDS - 1
    val clampedValue = value.coerceIn(minSeconds, maxSeconds)
    val fraction = (clampedValue - minSeconds).toFloat() / (maxSeconds - minSeconds)
    val thumbRadiusDp = 8.dp
    val trackHeightDp = 6.dp
    val trackCenterYDp = 12.dp
    val borderWidthDp = 0.7.dp
    val inactiveTrackColor = palette.progressTrack
    val trackBorderColor = palette.secondaryText.copy(alpha = 0.65f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = label
                stateDescription = valueDescription
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = clampedValue.toFloat(),
                    range = minSeconds.toFloat()..maxSeconds.toFloat(),
                    steps = sliderSteps,
                )
                setProgress { target ->
                    val snapped = LibraryFilterSettings.normalizeSeconds(target.roundToInt())
                    latestOnValueChange(snapped)
                    latestOnValueChangeFinished()
                    true
                }
            }
            .pointerInput(Unit) {
                val thumbRadiusPx = thumbRadiusDp.toPx()
                fun secondsAt(x: Float, width: Float): Int {
                    val travel = (width - 2f * thumbRadiusPx).coerceAtLeast(1f)
                    val valueFraction = ((x - thumbRadiusPx) / travel).coerceIn(0f, 1f)
                    val raw = minSeconds + valueFraction * (maxSeconds - minSeconds)
                    return LibraryFilterSettings.normalizeSeconds(raw.roundToInt())
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragging = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (dragging) {
                                latestOnValueChangeFinished()
                            } else if (!change.isConsumed) {
                                latestOnValueChange(secondsAt(change.position.x, size.width.toFloat()))
                                latestOnValueChangeFinished()
                            }
                            break
                        }
                        if (change.isConsumed && !dragging) break
                        val dx = change.position.x - down.position.x
                        val dy = change.position.y - down.position.y
                        if (!dragging) {
                            val touchSlop = viewConfiguration.touchSlop
                            if (abs(dx) > touchSlop && abs(dx) >= abs(dy)) {
                                dragging = true
                            } else if (abs(dy) > touchSlop) {
                                // Vertical scroll stays with the surrounding LazyColumn.
                                break
                            }
                        }
                        if (dragging) {
                            latestOnValueChange(secondsAt(change.position.x, size.width.toFloat()))
                            change.consume()
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val trackHeight = trackHeightDp.toPx()
            val thumbRadius = thumbRadiusDp.toPx()
            val borderWidth = borderWidthDp.toPx()
            val centerY = trackCenterYDp.toPx()
            val trackTop = centerY - trackHeight / 2f
            val width = size.width
            val travel = (width - 2f * thumbRadius).coerceAtLeast(0f)
            val thumbCenterX = thumbRadius + travel * fraction

            drawRoundRect(
                color = inactiveTrackColor,
                topLeft = Offset(0f, trackTop),
                size = Size(width, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f),
            )
            if (fraction > 0f) {
                val activeWidth = thumbCenterX.coerceIn(0f, width)
                drawRoundRect(
                    color = palette.accent,
                    topLeft = Offset(0f, trackTop),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = CornerRadius(minOf(activeWidth, trackHeight) / 2f),
                )
            }
            drawRoundRect(
                color = trackBorderColor,
                topLeft = Offset(borderWidth / 2f, trackTop + borderWidth / 2f),
                size = Size(width - borderWidth, trackHeight - borderWidth),
                cornerRadius = CornerRadius((trackHeight - borderWidth) / 2f),
                style = Stroke(width = borderWidth),
            )
            drawCircle(
                color = palette.accent,
                radius = thumbRadius,
                center = Offset(thumbCenterX, centerY),
            )
        }
        Box(Modifier.fillMaxWidth().padding(top = 20.dp)) {
            Text(
                text = stringResource(R.string.settings_slider_off),
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                color = palette.secondaryText,
                modifier = Modifier.align(Alignment.TopStart),
            )
            Text(
                text = stringResource(R.string.settings_slider_60s),
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                color = palette.secondaryText,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            Text(
                text = stringResource(R.string.settings_slider_120s),
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                color = palette.secondaryText,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
    }
}

@Composable
private fun SettingsCacheRow(palette: LibraryPalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.DeleteSweep,
            contentDescription = null,
            tint = palette.danger,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_clear_cache),
                style = StitchType.rowTitle,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.settings_cache_size),
                fontFamily = SpaceMonoFamily,
                fontSize = 12.sp,
                color = palette.secondaryText,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.settings_clear),
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            color = palette.danger,
            modifier = Modifier
                .background(palette.danger.copy(alpha = 0.14f), CircleShape)
                .border(0.7.dp, palette.danger.copy(alpha = 0.4f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}
