package com.techpalle.rythm.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Call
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.library.WaveformMark
import com.techpalle.rythm.ui.theme.LibraryPalette
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.StitchPalette
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.libraryPalette

/**
 * Static Settings page following the Stitch settings design. No controls are wired yet:
 * toggles, pills, sliders and buttons are visual placeholders only.
 */
@Composable
fun SettingsScreen(
    playerSkinName: String = "FULL_BLEED",
    onOpenNowPlayingStyle: () -> Unit = {},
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
            item { LibraryStatusCard(palette) }

            item {
                SettingsSection(palette, stringResource(R.string.settings_section_library)) {
                    ShortClipsRow(palette)
                    SettingsDivider(palette)
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.Call,
                        title = stringResource(R.string.settings_skip_call_recordings),
                        description = stringResource(R.string.settings_skip_call_recordings_desc),
                        checked = true,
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
                    SettingsValueRow(
                        palette = palette,
                        icon = Icons.Filled.Album,
                        title = stringResource(R.string.settings_player_style),
                        description = stringResource(R.string.settings_player_style_desc),
                        value = stringResource(
                            com.techpalle.rythm.ui.settings.PlayerSkin.entries
                                .firstOrNull { it.name == playerSkinName }?.titleRes
                                ?: R.string.settings_player_style_value,
                        ),
                        onClick = onOpenNowPlayingStyle,
                    )
                    SettingsDivider(palette)
                    SettingsToggleRow(
                        palette = palette,
                        icon = Icons.Filled.Palette,
                        title = stringResource(R.string.settings_artwork_accent),
                        description = stringResource(R.string.settings_artwork_accent_desc),
                        checked = true,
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
private fun LibraryStatusCard(palette: LibraryPalette) {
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
    val track = if (checked) palette.accent else palette.rowHighlightFill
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
) {
    SettingsRow(palette, icon, palette.secondaryText, title, description) {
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
    title: String,
    description: String,
    value: String,
    onClick: (() -> Unit)? = null,
) {
    SettingsRow(
        palette = palette,
        icon = icon,
        iconTint = palette.secondaryText,
        title = title,
        description = description,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        SettingsPill(palette, value, mono = value == stringResource(R.string.settings_crossfade_value))
    }
}

@Composable
private fun SettingsChevronRow(
    palette: LibraryPalette,
    icon: ImageVector,
    iconTint: Color = palette.secondaryText,
    title: String,
    description: String,
) {
    SettingsRow(palette, icon, iconTint, title, description) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ShortClipsRow(palette: LibraryPalette) {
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
                    text = stringResource(R.string.settings_ignore_short_clips_desc),
                    style = StitchType.body,
                    color = palette.secondaryText,
                )
            }
            SettingsPill(palette, stringResource(R.string.settings_short_clips_value))
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.padding(start = 36.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(palette.rowHighlightFill, CircleShape),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.25f)
                        .fillMaxHeight()
                        .background(palette.accent, CircleShape),
                )
                Box(Modifier.fillMaxWidth(0.25f).fillMaxHeight()) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .align(Alignment.CenterEnd)
                            .background(palette.accent, CircleShape)
                            .border(2.dp, palette.glassFill, CircleShape),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = stringResource(R.string.settings_slider_off),
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    color = palette.secondaryText,
                )
                Text(
                    text = stringResource(R.string.settings_slider_60s),
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    color = palette.secondaryText,
                )
                Text(
                    text = stringResource(R.string.settings_slider_120s),
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    color = palette.secondaryText,
                )
            }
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
            tint = StitchPalette.danger,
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
            color = StitchPalette.danger,
            modifier = Modifier
                .background(StitchPalette.danger.copy(alpha = 0.14f), CircleShape)
                .border(0.7.dp, StitchPalette.danger.copy(alpha = 0.4f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}
