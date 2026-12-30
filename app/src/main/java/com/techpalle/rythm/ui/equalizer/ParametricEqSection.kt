package com.techpalle.rythm.ui.equalizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.AutoHeadroom
import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricFilterType
import com.techpalle.rythm.domain.ParametricSettings
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.domain.computeAutoHeadroom
import com.techpalle.rythm.playback.EqualizerDsp
import com.techpalle.rythm.ui.theme.LibraryPalette
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.StitchType
import kotlin.math.log10
import kotlin.math.pow

/** Graphic / Parametric mode selector and smooth A/B bypass toggle. */
@Composable
internal fun SoundModeRow(
    palette: LibraryPalette,
    state: SoundIntelligenceSettings,
    onEvent: (EqualizerEvent) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .background(palette.progressTrack.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                .padding(3.dp),
        ) {
            for (mode in listOf(EqMode.GRAPHIC, EqMode.PARAMETRIC)) {
                val selected = state.activeMode == mode
                val label = stringResource(
                    if (mode == EqMode.GRAPHIC) R.string.si_mode_graphic else R.string.si_mode_parametric,
                )
                Text(
                    text = label,
                    color = if (selected) palette.onAccent else palette.secondaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) palette.accent else androidx.compose.ui.graphics.Color.Transparent)
                        .selectableItem(selected, role = Role.RadioButton) {
                            onEvent(EqualizerEvent.ModeChanged(mode))
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        val abLabel = stringResource(
            if (state.abBypass) R.string.si_ab_bypassed else R.string.si_ab_compare,
        )
        Text(
            text = abLabel,
            color = if (state.abBypass) palette.accent else palette.secondaryText,
            fontFamily = OutfitFamily,
            fontSize = 11.sp,
            maxLines = 1,
        )
        EqualizerSwitch(
            checked = state.abBypass,
            onCheckedChange = { onEvent(EqualizerEvent.AbBypassChanged(it)) },
            palette = palette,
            contentDescription = stringResource(R.string.si_ab_compare),
        )
    }
}

private fun Modifier.selectableItem(
    selected: Boolean,
    role: Role,
    onClick: () -> Unit,
): Modifier = this then selectable(selected = selected, role = role, onClick = onClick)

/** Response graph with draggable filter points plus import/export and preamp section. */
@Composable
internal fun ParametricSection(
    palette: LibraryPalette,
    state: SoundIntelligenceSettings,
    onEvent: (EqualizerEvent) -> Unit,
    onImportClick: () -> Unit,
    onExportClick: () -> Unit,
) {
    val parametric = state.parametric
    val headroom = remember(parametric) { computeAutoHeadroom(parametric, 48_000) }
    var selectedFilter by remember { mutableIntStateOf(-1) }
    var advanced by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.glassFill, RoundedCornerShape(24.dp))
                .border(0.7.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.si_parametric_title),
                color = palette.primaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
            )
            Text(
                text = stringResource(R.string.si_parametric_subtitle),
                color = palette.secondaryText,
                fontFamily = OutfitFamily,
                fontSize = 12.sp,
            )
            ParametricResponseGraph(
                state = state,
                palette = palette,
                selectedFilter = selectedFilter,
                onDragFilter = { index, frequency, gain ->
                    onEvent(
                        EqualizerEvent.ParametricFilterChanged(
                            index,
                            parametric.filters[index].copy(frequencyHz = frequency, gainDb = gain),
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth().height(180.dp),
            )
            PreampSummary(palette = palette, headroom = headroom)
            Text(
                text = stringResource(R.string.si_user_preamp),
                color = palette.primaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
            )
            EqualizerSlider(
                value = parametric.userPreampDb,
                min = ParametricSettings.USER_PREAMP_MIN_DB,
                max = ParametricSettings.USER_PREAMP_MAX_DB,
                step = ParametricSettings.PREAMP_STEP_DB,
                palette = palette,
                label = stringResource(R.string.si_user_preamp),
                valueDescription = formatDb(parametric.userPreampDb),
                onValueChange = { onEvent(EqualizerEvent.UserPreampChanged(it)) },
            )
            if (headroom.clipWarning) {
                Text(
                    text = stringResource(R.string.si_clip_warning),
                    color = palette.accent,
                    fontFamily = OutfitFamily,
                    fontSize = 12.sp,
                )
            }
            parametric.profileName?.let { name ->
                Text(
                    text = stringResource(
                        R.string.si_attribution,
                        name,
                        parametric.profileSource ?: "",
                    ),
                    color = palette.secondaryText,
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallActionButton(
                    label = stringResource(R.string.si_import),
                    icon = Icons.Filled.FileUpload,
                    palette = palette,
                    onClick = onImportClick,
                    modifier = Modifier.weight(1f),
                )
                SmallActionButton(
                    label = stringResource(R.string.si_export),
                    icon = Icons.Filled.FileDownload,
                    palette = palette,
                    onClick = onExportClick,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { advanced = !advanced }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (advanced) R.string.si_hide_advanced_controls else R.string.si_advanced_controls,
                    ),
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (advanced) {
            AdvancedFilterList(
                palette = palette,
                filters = parametric.filters,
                selectedFilter = selectedFilter,
                onSelectFilter = { selectedFilter = it },
                onEvent = onEvent,
            )
            SavedProfilesRow(palette = palette, state = state, onEvent = onEvent)
        }
    }
}

@Composable
private fun PreampSummary(palette: LibraryPalette, headroom: AutoHeadroom) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SummaryLine(
            palette,
            stringResource(R.string.si_profile_preamp),
            formatDb(headroom.profilePreampDb),
        )
        SummaryLine(
            palette,
            stringResource(R.string.si_user_preamp),
            formatDb(headroom.userPreampDb),
        )
        SummaryLine(
            palette,
            stringResource(R.string.si_auto_headroom),
            formatDb(headroom.autoHeadroomDb),
        )
        SummaryLine(
            palette,
            stringResource(R.string.si_total_preamp),
            formatDb(headroom.totalPreampDb),
            highlight = true,
        )
    }
}

@Composable
private fun SummaryLine(
    palette: LibraryPalette,
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = palette.secondaryText, fontFamily = OutfitFamily, fontSize = 12.sp)
        Text(
            value,
            color = if (highlight) palette.accent else palette.primaryText,
            fontFamily = SpaceMonoFamily,
            fontSize = 12.sp,
        )
    }
}

internal fun formatDb(value: Float): String {
    val rounded = (value * 10f).toInt() / 10f
    return if (rounded > 0f) "+${rounded} dB" else "$rounded dB"
}

@Composable
private fun SmallActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    palette: LibraryPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.rowHighlightFill)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = palette.primaryText, fontFamily = OutfitFamily, fontSize = 12.sp)
    }
}

/** Log-frequency response graph with draggable filter points (20 Hz..20 kHz). */
@Composable
private fun ParametricResponseGraph(
    state: SoundIntelligenceSettings,
    palette: LibraryPalette,
    selectedFilter: Int,
    onDragFilter: (Int, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val response = remember(state.activeMode, state.parametric, state.graphic.bassBoost) {
        EqualizerDsp.soundIntelligencePreviewResponse(state, pointCount = 128)
    }
    val filters = state.parametric.filters
    val minHz = ParametricFilter.MIN_FREQUENCY_HZ
    val maxHz = ParametricFilter.MAX_FREQUENCY_HZ
    val maxDb = ParametricFilter.MAX_GAIN_DB
    val guideColor = palette.glassBorder.copy(alpha = 0.5f)
    val accent = palette.accent

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.progressTrack.copy(alpha = 0.55f))
            .border(0.7.dp, palette.glassBorder.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .pointerInput(filters.size) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    fun update(offset: Offset) {
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val hz = minHz * (maxHz / minHz).pow(frac)
                        val gain = maxDb - (offset.y / size.height.toFloat()).coerceIn(0f, 1f) * (2f * maxDb)
                        val xFrac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val yNorm = gain / (2f * maxDb)
                        val best = filters.indices.filter { filters[it].enabled }.minByOrNull { i ->
                            val px = (log10(filters[i].frequencyHz / minHz) / log10(maxHz / minHz)).toFloat()
                            val py = filters[i].gainDb / (2f * maxDb)
                            (px - xFrac) * (px - xFrac) + (py - yNorm) * (py - yNorm)
                        } ?: return
                        onDragFilter(best, hz.coerceIn(minHz, maxHz), gain)
                    }
                    update(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        update(change.position)
                        change.consume()
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
            val dbRange = 24f
            val midY = size.height / 2f
            for (hz in listOf(20f, 100f, 1000f, 10000f, 20000f)) {
                val x = size.width * (log10(hz / minHz) / log10(maxHz / minHz))
                drawLine(guideColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
            }
            drawLine(
                color = guideColor,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx(),
            )
            val line = Path()
            for (i in response.indices) {
                val t = i.toFloat() / (response.size - 1).toFloat()
                val x = size.width * t
                val y = midY - (response[i].coerceIn(-dbRange, dbRange) / dbRange) * (midY - 6.dp.toPx())
                if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
            }
            drawPath(
                line,
                color = accent,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            for ((index, filter) in filters.withIndex()) {
                if (!filter.enabled) continue
                val t = (log10(filter.frequencyHz / minHz) / log10(maxHz / minHz)).toFloat()
                val x = size.width * t
                val y = midY - (filter.gainDb.coerceIn(-dbRange, dbRange) / dbRange) * (midY - 6.dp.toPx())
                val radius = if (index == selectedFilter) 8.dp.toPx() else 6.dp.toPx()
                drawCircle(palette.background, radius = radius + 2.dp.toPx(), center = Offset(x, y))
                drawCircle(accent, radius = radius, center = Offset(x, y))
            }
        }
    }
}

@Composable
private fun AdvancedFilterList(
    palette: LibraryPalette,
    filters: List<ParametricFilter>,
    selectedFilter: Int,
    onSelectFilter: (Int) -> Unit,
    onEvent: (EqualizerEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        filters.forEachIndexed { index, filter ->
            val expanded = selectedFilter == index
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.glassFill)
                    .border(0.7.dp, palette.glassBorder, RoundedCornerShape(18.dp))
                    .padding(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFilter(if (expanded) -1 else index) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.si_filter_number, index + 1),
                        color = palette.primaryText,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${filter.frequencyHz.toInt()} Hz · ${formatDb(filter.gainDb)} · Q ${filter.q}",
                        color = palette.secondaryText,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.width(8.dp))
                    EqualizerSwitch(
                        checked = filter.enabled,
                        onCheckedChange = {
                            onEvent(EqualizerEvent.ParametricFilterChanged(index, filter.copy(enabled = it)))
                        },
                        palette = palette,
                        contentDescription = stringResource(R.string.si_filter_enabled),
                    )
                }
                if (expanded) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = palette.glassBorder.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                    FilterControls(palette, index, filter, onEvent)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallActionButton(
                label = stringResource(R.string.si_add_filter),
                icon = Icons.Filled.Add,
                palette = palette,
                onClick = { onEvent(EqualizerEvent.ParametricFilterAdded) },
                modifier = Modifier.weight(1f),
            )
            SmallActionButton(
                label = stringResource(R.string.si_reset_parametric),
                icon = Icons.Filled.RestartAlt,
                palette = palette,
                onClick = { onEvent(EqualizerEvent.ParametricReset) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FilterControls(
    palette: LibraryPalette,
    index: Int,
    filter: ParametricFilter,
    onEvent: (EqualizerEvent) -> Unit,
) {
    val types = listOf(
        ParametricFilterType.PEAKING to R.string.si_filter_type_peaking,
        ParametricFilterType.LOW_SHELF to R.string.si_filter_type_low_shelf,
        ParametricFilterType.HIGH_SHELF to R.string.si_filter_type_high_shelf,
        ParametricFilterType.NOTCH to R.string.si_filter_type_notch,
    )
    Row(
        modifier = Modifier.fillMaxWidth().background(palette.progressTrack, RoundedCornerShape(10.dp)),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for ((type, labelRes) in types) {
            val selected = filter.type == type
            Text(
                text = stringResource(labelRes),
                color = if (selected) palette.onAccent else palette.secondaryText,
                fontFamily = OutfitFamily,
                fontSize = 11.sp,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) palette.accent else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(role = Role.RadioButton) {
                        onEvent(EqualizerEvent.ParametricFilterChanged(index, filter.copy(type = type)))
                    }
                    .padding(vertical = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    var freqText by remember(index, filter.frequencyHz) {
        mutableStateOf(filter.frequencyHz.toInt().toString())
    }
    var gainText by remember(index, filter.gainDb) { mutableStateOf(filter.gainDb.toString()) }
    var qText by remember(index, filter.q) { mutableStateOf(filter.q.toString()) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        NumericField(stringResource(R.string.si_filter_frequency), freqText, palette, Modifier.weight(1f)) {
            freqText = it
            it.toFloatOrNull()?.let { hz ->
                onEvent(EqualizerEvent.ParametricFilterChanged(index, filter.copy(frequencyHz = hz)))
            }
        }
        NumericField(stringResource(R.string.si_filter_gain), gainText, palette, Modifier.weight(1f)) {
            gainText = it
            it.toFloatOrNull()?.let { db ->
                onEvent(EqualizerEvent.ParametricFilterChanged(index, filter.copy(gainDb = db)))
            }
        }
        NumericField(stringResource(R.string.si_filter_q), qText, palette, Modifier.weight(0.7f)) {
            qText = it
            it.toFloatOrNull()?.let { q ->
                onEvent(EqualizerEvent.ParametricFilterChanged(index, filter.copy(q = q)))
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onEvent(EqualizerEvent.ParametricFilterRemoved(index)) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.si_remove_filter),
            tint = palette.secondaryText,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.si_remove_filter),
            color = palette.secondaryText,
            fontFamily = OutfitFamily,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun NumericField(
    label: String,
    value: String,
    palette: LibraryPalette,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 10.sp) },
        singleLine = true,
        modifier = modifier,
        textStyle = androidx.compose.ui.text.TextStyle(
            fontFamily = SpaceMonoFamily,
            fontSize = 12.sp,
            color = palette.primaryText,
        ),
    )
}

@Composable
private fun SavedProfilesRow(
    palette: LibraryPalette,
    state: SoundIntelligenceSettings,
    onEvent: (EqualizerEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.si_saved_profiles),
            style = StitchType.meta.copy(color = palette.secondaryText, fontWeight = FontWeight.SemiBold),
        )
        if (state.importedProfiles.isEmpty()) {
            Text(
                text = stringResource(R.string.si_no_saved_profiles),
                color = palette.secondaryText,
                fontFamily = OutfitFamily,
                fontSize = 12.sp,
            )
            return@Column
        }
        for (profile in state.importedProfiles) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.rowHighlightFill)
                    .border(1.dp, palette.glassBorder, RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) {
                        onEvent(EqualizerEvent.ProfileSelected(profile.name))
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(profile.name, color = palette.primaryText, fontFamily = OutfitFamily, fontSize = 13.sp)
                    Text(
                        text = stringResource(R.string.si_attribution, profile.name, profile.source),
                        color = palette.secondaryText,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 10.sp,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.si_clear_attribution),
            color = palette.secondaryText,
            fontFamily = OutfitFamily,
            fontSize = 12.sp,
            modifier = Modifier.clickable { onEvent(EqualizerEvent.ProfileCleared) },
        )
    }
}
