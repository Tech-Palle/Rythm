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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.activity.compose.BackHandler
import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.HapticFeedbackConstants
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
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
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onEvent(EqualizerEvent.ModeChanged(mode)) },
                        )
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
    var fullScreen by remember { mutableStateOf(false) } // not saveable: normal after process death

    // Local live filters for drag: draw reads local state; preview goes to DSP only (no _settings recomposition).
    var liveFilters by remember { mutableStateOf(parametric.filters) }
    var dragActive by remember { mutableStateOf(false) }
    LaunchedEffect(parametric.filters, dragActive) { if (!dragActive) liveFilters = parametric.filters }
    val displayFilters = if (dragActive) liveFilters else parametric.filters
    val displayState = if (displayFilters === parametric.filters) state else state.copy(parametric = parametric.copy(filters = displayFilters))

    fun previewFilter(index: Int, frequency: Float, gain: Float) {
        val list = displayFilters.toMutableList()
        if (index !in list.indices) return
        list[index] = list[index].copy(frequencyHz = frequency, gainDb = gain)
        liveFilters = list
        dragActive = true
        onEvent(EqualizerEvent.PreviewSettings(state.copy(parametric = state.parametric.copy(filters = list))))
    }
    fun commitDrag() {
        if (!dragActive) return
        dragActive = false
        onEvent(EqualizerEvent.CommitSettings(state.copy(parametric = state.parametric.copy(filters = liveFilters))))
    }

    if (fullScreen) {
        ParametricFullScreen(
            palette = palette,
            state = displayState,
            filters = displayFilters,
            selectedFilter = selectedFilter,
            headroom = headroom,
            onSelect = { selectedFilter = it },
            onPreview = ::previewFilter,
            onDragEnd = ::commitDrag,
            onEvent = onEvent,
            onClose = { fullScreen = false },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.glassFill, RoundedCornerShape(24.dp))
                .border(0.7.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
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
                }
                IconButton(onClick = { fullScreen = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Fullscreen, contentDescription = "Full screen graph", tint = palette.secondaryText)
                }
            }
            ParametricResponseGraph(
                state = displayState,
                filters = displayFilters,
                palette = palette,
                selectedFilter = selectedFilter,
                onSelect = { selectedFilter = it },
                onPreview = ::previewFilter,
                onDragEnd = ::commitDrag,
                modifier = Modifier.fillMaxWidth().height(180.dp),
            )
            PreampSummary(palette, headroom)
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
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionChip(
                palette = palette,
                text = stringResource(R.string.si_advanced_controls),
                icon = Icons.Filled.Settings,
                onClick = { advanced = !advanced },
                modifier = Modifier.weight(1f),
            )
        }
        if (advanced) {
            AdvancedFilterList(
                palette = palette,
                filters = displayFilters,
                selectedFilter = selectedFilter,
                onSelectFilter = { selectedFilter = if (selectedFilter == it) -1 else it },
                onEvent = onEvent,
            )
            SavedProfilesRow(palette = palette, state = state, onEvent = onEvent)
        }
    }
}

@Composable
private fun ParametricFullScreen(
    palette: LibraryPalette,
    state: SoundIntelligenceSettings,
    filters: List<ParametricFilter>,
    selectedFilter: Int,
    headroom: AutoHeadroom,
    onSelect: (Int) -> Unit,
    onPreview: (Int, Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onEvent: (EqualizerEvent) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var showPanel by remember { mutableStateOf(false) }
    var panelFilterIndex by remember { mutableIntStateOf(selectedFilter.coerceAtLeast(0)) }

    // Keep panel index valid
    val safeIndex = when {
        filters.isEmpty() -> -1
        panelFilterIndex in filters.indices -> panelFilterIndex
        selectedFilter in filters.indices -> selectedFilter
        else -> 0
    }
    if (safeIndex != panelFilterIndex) panelFilterIndex = safeIndex
    LaunchedEffect(selectedFilter) {
        if (selectedFilter in filters.indices) panelFilterIndex = selectedFilter
    }

    BackHandler {
        when {
            showPanel -> showPanel = false
            else -> onClose()
        }
    }
    DisposableEffect(Unit) {
        val act = activity ?: return@DisposableEffect onDispose {}
        val window = act.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val prevOrientation = act.requestedOrientation
        val prevBarsBehavior = controller.systemBarsBehavior
        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            act.requestedOrientation = prevOrientation
            controller.systemBarsBehavior = prevBarsBehavior
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            val panelWidth = if (maxWidth < 360.dp) maxWidth else 300.dp

            Row(Modifier.fillMaxSize()) {
                // Graph takes the full remaining space
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = if (showPanel && wide) 4.dp else 8.dp),
                ) {
                    ParametricResponseGraph(
                        state = state,
                        filters = filters,
                        palette = palette,
                        selectedFilter = selectedFilter,
                        onSelect = { idx ->
                            onSelect(idx)
                            panelFilterIndex = idx
                        },
                        onPreview = onPreview,
                        onDragEnd = onDragEnd,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Close button (top-left)
                    IconButton(
                        onClick = {
                            if (showPanel) showPanel = false else onClose()
                        },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .size(48.dp)
                            .background(palette.glassFill.copy(alpha = 0.85f), CircleShape),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close full screen", tint = palette.primaryText)
                    }
                    // Filter panel toggle (top-right)
                    IconButton(
                        onClick = { showPanel = !showPanel },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(48.dp)
                            .background(if (showPanel) palette.accent.copy(alpha = 0.18f) else palette.glassFill.copy(alpha = 0.85f), CircleShape),
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Filter controls", tint = if (showPanel) palette.accent else palette.primaryText)
                    }
                }

                // Side-by-side panel on wide screens
                if (showPanel && wide) {
                    FilterEditPanel(
                        palette = palette,
                        filters = filters,
                        selectedIndex = safeIndex,
                        onSelectIndex = { panelFilterIndex = it; onSelect(it) },
                        onApply = { index, updated ->
                            if (index in filters.indices) {
                                onEvent(EqualizerEvent.ParametricFilterChanged(index, updated))
                            }
                        },
                        onClose = { showPanel = false },
                        modifier = Modifier
                            .width(panelWidth)
                            .fillMaxHeight()
                            .padding(top = 8.dp, bottom = 8.dp, end = 8.dp),
                    )
                }
            }

            // Overlay panel on compact screens
            if (showPanel && !wide) {
                FilterEditPanel(
                    palette = palette,
                    filters = filters,
                    selectedIndex = safeIndex,
                    onSelectIndex = { panelFilterIndex = it; onSelect(it) },
                    onApply = { index, updated ->
                        if (index in filters.indices) {
                            onEvent(EqualizerEvent.ParametricFilterChanged(index, updated))
                        }
                    },
                    onClose = { showPanel = false },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(panelWidth)
                        .fillMaxHeight()
                        .padding(8.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterEditPanel(
    palette: LibraryPalette,
    filters: List<ParametricFilter>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onApply: (Int, ParametricFilter) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filter = filters.getOrNull(selectedIndex)
    var freqText by remember(selectedIndex, filter?.frequencyHz) { mutableStateOf(filter?.frequencyHz?.roundToInt()?.toString() ?: "") }
    var gainText by remember(selectedIndex, filter?.gainDb) { mutableStateOf(if (filter != null) String.format("%.1f", filter.gainDb) else "") }
    var qText by remember(selectedIndex, filter?.q) { mutableStateOf(if (filter != null) String.format("%.2f", filter.q) else "") }
    var error by remember(selectedIndex) { mutableStateOf<String?>(null) }

    val scroll = rememberScrollState()
    Column(
        modifier = modifier
            .background(palette.glassFill, RoundedCornerShape(16.dp))
            .border(1.dp, palette.glassBorder, RoundedCornerShape(16.dp))
            .padding(12.dp)
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Filter", color = palette.primaryText, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Close filter panel", tint = palette.secondaryText)
            }
        }

        if (filters.isEmpty() || filter == null || selectedIndex !in filters.indices) {
            Text("No band selected.", color = palette.secondaryText, fontFamily = OutfitFamily, fontSize = 12.sp)
            return@Column
        }

        // Band selector
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallActionButton(
                label = "<",
                icon = null,
                palette = palette,
                onClick = { if (selectedIndex > 0) onSelectIndex(selectedIndex - 1) },
                modifier = Modifier.weight(1f),
            )
            Text("Band ${selectedIndex + 1}/${filters.size}", color = palette.primaryText, fontFamily = OutfitFamily, fontSize = 12.sp)
            SmallActionButton(
                label = ">",
                icon = null,
                palette = palette,
                onClick = { if (selectedIndex < filters.lastIndex) onSelectIndex(selectedIndex + 1) },
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "${filter.frequencyHz.roundToInt()} Hz · ${formatDb(filter.gainDb)} · Q ${String.format("%.2f", filter.q)}",
            color = palette.secondaryText,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
        )

        OutlinedTextField(
            value = freqText,
            onValueChange = { freqText = it; error = null },
            label = { Text("Frequency (Hz)") },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = SpaceMonoFamily, fontSize = 13.sp, color = palette.primaryText),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = gainText,
            onValueChange = { gainText = it; error = null },
            label = { Text("Gain (dB)") },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = SpaceMonoFamily, fontSize = 13.sp, color = palette.primaryText),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = qText,
            onValueChange = { qText = it; error = null },
            label = { Text("Q") },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = SpaceMonoFamily, fontSize = 13.sp, color = palette.primaryText),
            modifier = Modifier.fillMaxWidth(),
        )

        if (error != null) {
            Text(error ?: "", color = androidx.compose.ui.graphics.Color(0xFFFF6B6B), fontFamily = OutfitFamily, fontSize = 11.sp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallActionButton(
                label = "Reset",
                icon = null,
                palette = palette,
                onClick = {
                    freqText = filter.frequencyHz.roundToInt().toString()
                    gainText = String.format("%.1f", 0f)
                    qText = String.format("%.2f", filter.q)
                    onApply(selectedIndex, filter.copy(gainDb = 0f))
                    error = null
                },
                modifier = Modifier.weight(1f),
            )
            SmallActionButton(
                label = "Apply",
                icon = null,
                palette = palette,
                onClick = {
                    val hz = freqText.trim().toFloatOrNull()
                    val gain = gainText.trim().toFloatOrNull()
                    val q = qText.trim().toFloatOrNull()
                    when {
                        hz == null || gain == null || q == null -> error = "Enter valid numbers."
                        hz.isNaN() || gain.isNaN() || q.isNaN() -> error = "Values must be numbers."
                        else -> {
                            val clamped = filter.copy(
                                frequencyHz = hz.coerceIn(ParametricFilter.MIN_FREQUENCY_HZ, ParametricFilter.MAX_FREQUENCY_HZ),
                                gainDb = gain.coerceIn(ParametricFilter.MIN_GAIN_DB, ParametricFilter.MAX_GAIN_DB),
                                q = q.coerceIn(ParametricFilter.MIN_Q, ParametricFilter.MAX_Q),
                            )
                            freqText = clamped.frequencyHz.roundToInt().toString()
                            gainText = String.format("%.1f", clamped.gainDb)
                            qText = String.format("%.2f", clamped.q)
                            error = null
                            onApply(selectedIndex, clamped)
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = "Tip: drag points on the graph. Use this panel for exact values.",
            color = palette.secondaryText,
            fontFamily = OutfitFamily,
            fontSize = 10.sp,
        )
    }
}
@Composable
private fun ActionChip(
    palette: LibraryPalette,
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.rowHighlightFill)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (enabled) palette.accent else palette.secondaryText, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = if (enabled) palette.primaryText else palette.secondaryText, fontFamily = OutfitFamily, fontSize = 12.sp)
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

private const val GRAPH_POINTS = 256

internal fun formatDb(value: Float): String {
    val rounded = (value * 10f).toInt() / 10f
    return if (rounded > 0f) "+${rounded} dB" else "$rounded dB"
}

@Composable
private fun SmallActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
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
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = palette.primaryText, fontFamily = OutfitFamily, fontSize = 12.sp)
    }
}

/** Log-frequency response graph with draggable filter points (20 Hz..20 kHz). */
@Composable
private fun ParametricResponseGraph(
    state: SoundIntelligenceSettings,
    filters: List<ParametricFilter>,
    palette: LibraryPalette,
    selectedFilter: Int,
    onSelect: (Int) -> Unit,
    onPreview: (Int, Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val minHz = ParametricFilter.MIN_FREQUENCY_HZ
    val maxHz = ParametricFilter.MAX_FREQUENCY_HZ
    val maxDb = ParametricFilter.MAX_GAIN_DB
    val dbRange = 24f

    // Cached buffers/paths (no per-frame allocations)
    val response = remember { FloatArray(GRAPH_POINTS) }
    val curvePath = remember { Path() }
    val fillPath = remember { Path() }

    // Local drag state read in draw phase (draw invalidation only).
    val dragInfo = remember { mutableStateOf<DragInfo?>(null) }
    val liveFiltersState = remember { mutableStateOf(filters) }
    LaunchedEffect(filters) { if (dragInfo.value == null) liveFiltersState.value = filters }

    // Compute curve off UI thread (latest-value-wins). Draw only reads cached buffer.
    val curveVersion = remember { mutableIntStateOf(0) }
    LaunchedEffect(liveFiltersState.value, state.activeMode, state.graphic, state.enabled, state.abBypass) {
        val fList = liveFiltersState.value
        val display = if (fList === state.parametric.filters) state else state.copy(parametric = state.parametric.copy(filters = fList))
        val out = FloatArray(GRAPH_POINTS)
        withContext(Dispatchers.Default) {
            val n = GRAPH_POINTS
            val last = (n - 1).toFloat()
            for (i in 0 until n) {
                val t = i.toFloat() / last
                val hz = minHz * (maxHz / minHz).pow(t)
                out[i] = EqualizerDsp.soundIntelligenceResponseDb(display, hz, 48_000)
            }
        }
        out.copyInto(response)
        curveVersion.intValue += 1
    }

    // Tap-selection pulse only (not during drag)
    val pulse = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(selectedFilter) {
        if (dragInfo.value == null) {
            pulse.snapTo(0.82f)
            pulse.animateTo(1f, animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 450f))
        }
    }

    val labelPaint = remember(density, palette.secondaryText) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 10.sp.toPx() }
            color = palette.secondaryText.copy(alpha = 0.82f).toArgb()
        }
    }
    val labelStrongPaint = remember(density, palette.secondaryText) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 10.sp.toPx() }
            color = palette.secondaryText.copy(alpha = 0.96f).toArgb()
        }
    }
    val nodeNumPaint = remember(density, palette.onAccent) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 9.sp.toPx() }
            color = palette.onAccent.toArgb()
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val readoutPaint = remember(density, palette.primaryText) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 10.sp.toPx() }
            color = palette.primaryText.toArgb()
        }
    }
    val readoutBg = remember(palette.glassFill) { android.graphics.Paint().apply { isAntiAlias = true; color = palette.glassFill.copy(alpha = 0.96f).toArgb() } }

    val haptic = remember(view) {
        object {
            var lastZero = false
            var lastLimit = false
            fun onGain(gain: Float) {
                val nearZero = abs(gain) < 0.45f
                if (nearZero && !lastZero) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                lastZero = nearZero
                val atLimit = gain <= -maxDb + 0.15f || gain >= maxDb - 0.15f
                if (atLimit && !lastLimit) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                lastLimit = atLimit
            }
            fun reset() { lastZero = false; lastLimit = false }
        }
    }

    fun xForHz(w: Float, hz: Float): Float = w * (log10(hz / minHz) / log10(maxHz / minHz))
    fun yForDb(h: Float, db: Float): Float {
        val midY = h / 2f
        val pad = 10.dp.value * density.density
        return midY - (db.coerceIn(-dbRange, dbRange) / dbRange) * (midY - pad)
    }
    fun hzForX(w: Float, x: Float): Float = (minHz * (maxHz / minHz).pow((x / w).coerceIn(0f, 1f))).coerceIn(minHz, maxHz)
    fun dbForY(h: Float, y: Float): Float {
        val midY = h / 2f
        val pad = 10.dp.value * density.density
        return ((midY - y) / (midY - pad).coerceAtLeast(1f) * dbRange).coerceIn(-maxDb, maxDb)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.progressTrack.copy(alpha = 0.55f))
            .border(0.7.dp, palette.glassBorder.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .semantics { contentDescription = "Parametric EQ graph. Drag points to adjust frequency and gain." }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val current = liveFiltersState.value
                    val touchR = with(density) { 24.dp.toPx() }
                    var best = -1
                    var bestDist = Float.MAX_VALUE
                    for (i in current.indices) {
                        val f = current[i]
                        if (!f.enabled) continue
                        val dx = xForHz(w, f.frequencyHz) - down.position.x
                        val dy = yForDb(h, f.gainDb) - down.position.y
                        val d = dx * dx + dy * dy
                        if (d < bestDist) { bestDist = d; best = i }
                    }
                    val maxD = touchR * touchR * 4f
                    if (best < 0 || bestDist > maxD) return@awaitEachGesture
                    onSelect(best)
                    var curHz = hzForX(w, down.position.x)
                    var curGain = dbForY(h, down.position.y)
                    if (abs(curGain) < 0.5f) curGain = 0f
                    haptic.reset(); haptic.onGain(curGain)
                    dragInfo.value = DragInfo(best, curHz, curGain)
                    val list = current.toMutableList()
                    list[best] = list[best].copy(frequencyHz = curHz, gainDb = curGain)
                    liveFiltersState.value = list
                    onPreview(best, curHz, curGain)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            dragInfo.value = null
                            onDragEnd()
                            break
                        }
                        curHz = hzForX(w, change.position.x)
                        curGain = dbForY(h, change.position.y)
                        if (abs(curGain) < 0.5f) curGain = 0f
                        haptic.onGain(curGain)
                        dragInfo.value = DragInfo(best, curHz, curGain)
                        val updated = liveFiltersState.value.toMutableList()
                        if (best in updated.indices) {
                            updated[best] = updated[best].copy(frequencyHz = curHz, gainDb = curGain)
                            liveFiltersState.value = updated
                            onPreview(best, curHz, curGain)
                        }
                        change.consume()
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val midY = h / 2f
            val accent = palette.accent
            val gridColor = palette.glassBorder.copy(alpha = 0.26f)
            val gridStrong = palette.glassBorder.copy(alpha = 0.60f)

            // Gridlines: log frequency 100/1k/10k
            for (hz in listOf(100f, 1000f, 10000f)) {
                val x = xForHz(w, hz)
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.dp.toPx())
                val label = if (hz >= 1000f) "${(hz / 1000f).toInt()}k" else "${hz.toInt()}"
                drawContext.canvas.nativeCanvas.drawText(label, x + 3.dp.toPx(), h - 4.dp.toPx(), labelPaint)
            }
            // dB lines: +/-6, +/-12 and 0
            for (db in listOf(-12f, -6f, 0f, 6f, 12f)) {
                val y = yForDb(h, db)
                val c = if (db == 0f) gridStrong else gridColor
                drawLine(c, Offset(0f, y), Offset(w, y), strokeWidth = if (db == 0f) 1.2.dp.toPx() else 1.dp.toPx())
                val txt = if (db == 0f) "0 dB" else "${db.toInt()}dB"
                val paint = if (db == 0f) labelStrongPaint else labelPaint
                drawContext.canvas.nativeCanvas.drawText(txt, 4.dp.toPx(), (y - 2.dp.toPx()).coerceAtLeast(10.sp.toPx()), paint)
            }

            // Read curveVersion so Canvas invalidates when async curve updates.
            curveVersion.intValue
            val fList = liveFiltersState.value
            val n = GRAPH_POINTS
            val last = (n - 1).toFloat()
            curvePath.reset(); fillPath.reset()
            for (i in 0 until n) {
                val x = w * i.toFloat() / last
                val y = yForDb(h, response[i].coerceIn(-dbRange, dbRange))
                if (i == 0) { curvePath.moveTo(x, y); fillPath.moveTo(x, y) } else { curvePath.lineTo(x, y); fillPath.lineTo(x, y) }
            }
            val zeroY = yForDb(h, 0f)
            fillPath.lineTo(w, zeroY); fillPath.lineTo(0f, zeroY); fillPath.close()
            drawPath(fillPath, brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.02f)), startY = 0f, endY = h))


            // Main curve (2dp)
            drawPath(curvePath, color = accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

            // Nodes
            for ((index, filter) in fList.withIndex()) {
                if (!filter.enabled) continue
                val x = xForHz(w, filter.frequencyHz)
                val y = yForDb(h, filter.gainDb)
                val selected = index == selectedFilter
                val p = if (selected && dragInfo.value == null) pulse.value else 1f
                val radius = (if (selected) 9.dp.toPx() else 6.dp.toPx()) * p
                if (selected) {
                    drawCircle(accent.copy(alpha = 0.16f), radius = radius + 8.dp.toPx(), center = Offset(x, y))
                    drawCircle(accent.copy(alpha = 0.32f), radius = radius + 3.dp.toPx(), center = Offset(x, y))
                }
                drawCircle(palette.background, radius = radius + 2.dp.toPx(), center = Offset(x, y))
                drawCircle(accent, radius = radius, center = Offset(x, y))
                val label = "${index + 1}"
                val ty = y - (nodeNumPaint.descent() + nodeNumPaint.ascent()) / 2f
                drawContext.canvas.nativeCanvas.drawText(label, x, ty, nodeNumPaint)
            }

            // Floating readout while dragging
            val drag = dragInfo.value
            if (drag != null && drag.index in fList.indices) {
                val f = fList[drag.index]
                val x = xForHz(w, f.frequencyHz)
                val y = yForDb(h, f.gainDb)
                val text = "${"${f.frequencyHz.toInt()} Hz"}  ${formatDb(f.gainDb)}  Q ${"%.2f".format(f.q)}"
                val padX = 8.dp.toPx(); val padY = 5.dp.toPx()
                val tw = readoutPaint.measureText(text)
                val th = readoutPaint.textSize
                val bw = tw + padX * 2; val bh = th + padY * 2
                val bx = (x - bw / 2f).coerceIn(4.dp.toPx(), w - bw - 4.dp.toPx())
                val by = (y - bh - 14.dp.toPx()).coerceAtLeast(4.dp.toPx())
                drawContext.canvas.nativeCanvas.drawRoundRect(bx, by, bx + bw, by + bh, 6.dp.toPx(), 6.dp.toPx(), readoutBg)
                drawContext.canvas.nativeCanvas.drawText(text, bx + padX, by + padY + th - 2.dp.toPx(), readoutPaint)
            }
        }
    }
}

private data class DragInfo(val index: Int, val frequencyHz: Float, val gainDb: Float)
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
