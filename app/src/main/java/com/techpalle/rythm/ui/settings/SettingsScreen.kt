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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.History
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.Path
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
import com.techpalle.rythm.domain.CrossfadeLogic
import com.techpalle.rythm.domain.LibraryFilterSettings
import com.techpalle.rythm.domain.PlaybackSettings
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
 * Settings page following the Stitch settings design. Library & Scanning and
 * Playback controls are wired to [SettingsUiState]/[SettingsEvent]; the
 * remaining rows are still visual placeholders.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun SettingsScreen(
    state: SettingsUiState = SettingsUiState(),
    onEvent: (SettingsEvent) -> Unit = {},
    playerSkinName: String = "FULL_BLEED",
    onOpenNowPlayingStyle: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
) {
    val palette = libraryPalette()
    var showCrossfadeSheet by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(stringResource(R.string.settings_clear_history_confirm_title)) },
            text = { Text(stringResource(R.string.settings_clear_history_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showClearHistoryDialog = false
                    onEvent(SettingsEvent.ClearHistory)
                }) { Text(stringResource(R.string.settings_clear_history)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
    val crossfadeValue = if (state.crossfadeSeconds <= 0f) {
        stringResource(R.string.settings_slider_off)
    } else {
        stringResource(R.string.settings_crossfade_duration, state.crossfadeSeconds)
    }
    if (showCrossfadeSheet) {
        CrossfadeBottomSheet(
            palette = palette,
            seconds = state.crossfadeSeconds,
            onSelect = { onEvent(SettingsEvent.CrossfadeChanged(it)) },
            onDismiss = { showCrossfadeSheet = false },
        )
    }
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
                    SettingsDivider(palette)
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.Call,
                        title = stringResource(R.string.settings_skip_call_recordings),
                        description = stringResource(R.string.settings_skip_call_recordings_desc),
                        checked = state.skipCallRecordings,
                        onCheckedChange = { onEvent(SettingsEvent.SkipCallRecordingsChanged(it)) },
                    )
                }
            }

            item {
                SettingsSection(palette, stringResource(R.string.settings_section_privacy)) {
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.History,
                        title = stringResource(R.string.settings_do_not_record_history),
                        description = stringResource(R.string.settings_do_not_record_history_desc),
                        checked = state.doNotRecordHistory,
                        onCheckedChange = { onEvent(SettingsEvent.DoNotRecordHistoryChanged(it)) },
                    )
                    SettingsDivider(palette)
                    SettingsValueRow(
                        palette = palette,
                        icon = Icons.Filled.DeleteSweep,
                        title = stringResource(R.string.settings_clear_history),
                        description = stringResource(R.string.settings_clear_history_desc),
                        value = stringResource(R.string.settings_clear),
                        onClick = { showClearHistoryDialog = true },
                    )
                }
            }

            item {
                SettingsSection(palette, stringResource(R.string.settings_section_playback)) {
                    val crossfadeActive = state.crossfadeSeconds > 0f
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.AllInclusive,
                        title = stringResource(R.string.settings_gapless),
                        description = if (crossfadeActive) {
                            stringResource(
                                R.string.settings_gapless_overridden,
                                state.crossfadeSeconds,
                            )
                        } else {
                            stringResource(R.string.settings_gapless_desc)
                        },
                        checked = state.gapless,
                        enabled = !crossfadeActive,
                        onCheckedChange = { onEvent(SettingsEvent.GaplessChanged(it)) },
                    )
                    SettingsDivider(palette)
                    SettingsValueRow(
                        palette = palette,
                        icon = Icons.Filled.Tune,
                        title = stringResource(R.string.settings_crossfade),
                        description = stringResource(R.string.settings_crossfade_desc),
                        value = crossfadeValue,
                        mono = true,
                        onClick = { showCrossfadeSheet = true },
                    )
                    SettingsDivider(palette)
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.Headphones,
                        title = stringResource(R.string.settings_headset_resume),
                        description = stringResource(R.string.settings_headset_resume_desc),
                        checked = state.resumeOnHeadsetConnect,
                        onCheckedChange = { onEvent(SettingsEvent.ResumeOnHeadsetConnectChanged(it)) },
                    )
                    SettingsDivider(palette)
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.PlayCircle,
                        title = stringResource(R.string.settings_app_resume),
                        description = stringResource(R.string.settings_app_resume_desc),
                        checked = state.resumeOnAppOpen,
                        onCheckedChange = { onEvent(SettingsEvent.ResumeOnAppOpenChanged(it)) },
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
                        onClick = onOpenEqualizer,
                    )
                    SettingsDivider(palette)
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.Tune,
                        title = stringResource(R.string.settings_system_effects),
                        description = stringResource(R.string.settings_system_effects_desc),
                        checked = state.allowSystemSoundEffects,
                        onCheckedChange = { onEvent(SettingsEvent.AllowSystemSoundEffectsChanged(it)) },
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
                            com.techpalle.rythm.ui.player.PlayerSkin.entries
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
    enabled: Boolean = true,
    onCheckedChange: ((Boolean) -> Unit)? = null,
) {
    val modifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        )
    } else {
        Modifier
    }
    SettingsRow(
        palette, icon, if (enabled) palette.secondaryText else palette.secondaryText.copy(alpha = 0.45f),
        title, description, modifier = modifier,
    ) {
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
    mono: Boolean = false,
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
        if (showChevron) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingsPill(palette, value, mono = mono)
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.secondaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            SettingsPill(palette, value, mono = mono)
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

/** Thin wrapper around [SettingsSlider] for the 0-120s short-clips threshold. */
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
    SettingsSlider(
        value = value.toFloat(),
        min = LibraryFilterSettings.MIN_IGNORE_SHORT_CLIPS_SECONDS.toFloat(),
        max = LibraryFilterSettings.MAX_IGNORE_SHORT_CLIPS_SECONDS.toFloat(),
        step = LibraryFilterSettings.STEP_SECONDS.toFloat(),
        palette = palette,
        label = label,
        valueDescription = valueDescription,
        onValueChange = { onValueChange(it.roundToInt()) },
        onValueChangeFinished = onValueChangeFinished,
        labels = {
            SettingsSliderLabels(
                start = stringResource(R.string.settings_slider_off),
                middle = stringResource(R.string.settings_slider_60s),
                end = stringResource(R.string.settings_slider_120s),
                palette = palette,
            )
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CrossfadeBottomSheet(
    palette: LibraryPalette,
    seconds: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selected = PlaybackSettings.normalizeCrossfadeSeconds(seconds)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
        contentColor = palette.primaryText,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(palette.glassBorder, CircleShape)
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.crossfade_sheet_title),
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
                color = palette.primaryText,
            )
            Text(
                text = stringResource(R.string.crossfade_sheet_subtitle),
                style = StitchType.body,
                color = palette.secondaryText,
            )

            CrossfadeCurveVisual(
                palette = palette,
                seconds = selected,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(palette.glassFill, RoundedCornerShape(20.dp))
                    .border(0.7.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.crossfade_overlap_duration),
                    style = StitchType.rowTitle,
                    color = palette.primaryText,
                )
                Text(
                    text = if (selected <= 0f) stringResource(R.string.settings_slider_off)
                    else stringResource(R.string.settings_crossfade_duration, selected),
                    fontFamily = SpaceMonoFamily,
                    fontSize = 12.sp,
                    color = palette.accent,
                )
            }

            // Presets come from PlaybackSettings so the UI and normalization stay in sync.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlaybackSettings.CROSSFADE_PRESETS.forEach { preset ->
                    val isSelected = kotlin.math.abs(selected - preset) < 0.01f
                    val label = if (preset == 0f) stringResource(R.string.settings_slider_off)
                    else "${preset.toInt()}s"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(role = Role.Button) { onSelect(preset) }
                            .background(
                                if (isSelected) palette.accent else palette.rowHighlightFill,
                                RoundedCornerShape(12.dp),
                            )
                            .border(
                                1.dp,
                                if (isSelected) palette.accent else palette.glassBorder,
                                RoundedCornerShape(12.dp),
                            )
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontFamily = SpaceMonoFamily,
                            fontSize = 11.sp,
                            color = if (isSelected) palette.onAccent else palette.primaryText,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onDismiss)
                    .background(palette.rowHighlightFill, RoundedCornerShape(16.dp))
                    .border(1.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.crossfade_done),
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = palette.primaryText,
                )
            }
        }
    }
}

@Composable
private fun CrossfadeCurveVisual(
    palette: LibraryPalette,
    seconds: Float,
    modifier: Modifier = Modifier,
) {
    val labelColor = palette.secondaryText
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val midY = h * 0.5f
        val overlapFraction = (seconds / 12f).coerceIn(0f, 1f)
        // Overlap width is visual only; maps 0..12s to 0..55% of width.
        val overlapW = w * 0.55f * overlapFraction
        val centerX = w * 0.55f
        val startX = (centerX - overlapW / 2f).coerceIn(0f, w)
        val endX = (centerX + overlapW / 2f).coerceIn(0f, w)

        // Baseline
        drawLine(
            color = palette.glassBorder,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx(),
        )

        if (seconds <= 0f) {
            // Hard cut
            drawLine(palette.accent, Offset(centerX, h * 0.15f), Offset(centerX, h * 0.85f), strokeWidth = 2.dp.toPx())
            return@Canvas
        }

        val steps = 48
        val outPath = androidx.compose.ui.graphics.Path()
        val inPath = androidx.compose.ui.graphics.Path()
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val x = startX + (endX - startX) * t
            val inY = h * 0.82f - (h * 0.64f) * CrossfadeLogic.incomingVolume(t)
            val outY = h * 0.18f + (h * 0.64f) * (1f - CrossfadeLogic.outgoingVolume(t))
            if (i == 0) {
                outPath.moveTo(0f, h * 0.18f)
                outPath.lineTo(startX, h * 0.18f)
                outPath.lineTo(x, outY)
                inPath.moveTo(startX, h * 0.82f)
                inPath.lineTo(x, inY)
            } else {
                outPath.lineTo(x, outY)
                inPath.lineTo(x, inY)
            }
        }
        outPath.lineTo(endX, h * 0.82f)
        outPath.lineTo(w, h * 0.82f)
        inPath.lineTo(endX, h * 0.18f)
        inPath.lineTo(w, h * 0.18f)

        drawPath(outPath, color = palette.accent.copy(alpha = 0.85f), style = Stroke(width = 2.5.dp.toPx()))
        drawPath(inPath, color = palette.primaryText.copy(alpha = 0.55f), style = Stroke(width = 2.5.dp.toPx()))

        // Overlap region
        drawRect(
            color = palette.accent.copy(alpha = 0.08f),
            topLeft = Offset(startX, 0f),
            size = Size((endX - startX).coerceAtLeast(0f), h),
        )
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
