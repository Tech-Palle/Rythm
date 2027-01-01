package com.techpalle.rythm.ui.equalizer

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.AutoHeadroom
import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.ParametricFilter
import com.techpalle.rythm.domain.ParametricFilterType
import com.techpalle.rythm.domain.ParametricSettings
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.domain.computeAutoHeadroom
import com.techpalle.rythm.domain.parametricFiltersResponseDb
import com.techpalle.rythm.ui.theme.LibraryPalette
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.StitchType
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Graphic / Parametric mode selector and smooth A/B bypass toggle. */
@Composable
internal fun SoundModeRow(
    palette: LibraryPalette,
    state: SoundIntelligenceSettings,
    onEvent: (EqualizerEvent) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .background(palette.miniFill, RoundedCornerShape(24.dp))
                .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .padding(4.dp),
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
                    letterSpacing = 0.25.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selected) palette.accent else Color.Transparent)
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onEvent(EqualizerEvent.ModeChanged(mode)) },
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = stringResource(R.string.si_ab_compare),
            color = if (state.abBypass) palette.accent else palette.secondaryText,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 0.25.sp,
            maxLines = 1,
        )
        Spacer(Modifier.width(8.dp))
        OptionSwitch(
            checked = state.abBypass,
            onCheckedChange = { onEvent(EqualizerEvent.AbBypassChanged(it)) },
            enabled = enabled,
            palette = palette,
            contentDescription = stringResource(R.string.si_ab_compare),
        )
    }
}

/**
 * Single owner of the interactive parametric edit state. Both the portrait
 * section and the full-screen landscape graph read and write through this
 * object, so there is never more than one copy of the live filters during a
 * drag or a slider gesture.
 */
@Stable
internal class ParametricEditorState(
    private val eventSink: (EqualizerEvent) -> Unit,
) {
    var selectedFilter by mutableIntStateOf(-1)

    /** Non-null while a drag/slider preview or its commit is still in flight. */
    var liveFilters by mutableStateOf<List<ParametricFilter>?>(null)
        private set

    var dragging by mutableStateOf(false)
        private set

    var pendingCommit by mutableStateOf<List<ParametricFilter>?>(null)
        private set

    fun displayFilters(base: List<ParametricFilter>): List<ParametricFilter> = liveFilters ?: base

    fun dragStart(state: SoundIntelligenceSettings, index: Int) {
        if (index !in state.parametric.filters.indices) return
        dragging = true
        pendingCommit = null
        if (liveFilters == null) liveFilters = state.parametric.filters
    }

    /** Live point drag: only frequency and gain change. DSP preview, no save. */
    fun previewFilter(
        state: SoundIntelligenceSettings,
        index: Int,
        frequencyHz: Float,
        gainDb: Float,
    ) {
        val base = liveFilters ?: state.parametric.filters
        if (index !in base.indices) return
        val next = base.toMutableList()
        next[index] = base[index]
            .copy(frequencyHz = roundedFrequency(frequencyHz), gainDb = gainDb)
            .normalized()
        previewList(state, next)
    }

    /** Live slider edit from the floating window: any Hz/dB/Q value. */
    fun previewFilterValue(
        state: SoundIntelligenceSettings,
        index: Int,
        filter: ParametricFilter,
    ) {
        val base = liveFilters ?: state.parametric.filters
        if (index !in base.indices) return
        val next = base.toMutableList()
        next[index] = filter.copy(frequencyHz = roundedFrequency(filter.frequencyHz)).normalized()
        previewList(state, next)
    }

    private fun previewList(state: SoundIntelligenceSettings, list: List<ParametricFilter>) {
        dragging = true
        pendingCommit = null
        liveFilters = list
        eventSink(
            EqualizerEvent.PreviewSettings(
                state.copy(parametric = state.parametric.copy(filters = list)),
            ),
        )
    }

    /** Commits the current live values once a drag or slider gesture ends. */
    fun commit(state: SoundIntelligenceSettings) {
        if (!dragging) return
        finish(state)
    }

    /** Ends a gesture that was cancelled by disposal; keeps the last live values. */
    fun cancelDrag(state: SoundIntelligenceSettings) {
        if (!dragging) return
        finish(state)
    }

    private fun finish(state: SoundIntelligenceSettings) {
        val final = (liveFilters ?: state.parametric.filters).map { it.normalized() }
        dragging = false
        liveFilters = final
        pendingCommit = final
        eventSink(
            EqualizerEvent.CommitSettings(
                state.copy(parametric = state.parametric.copy(filters = final)),
            ),
        )
    }

    /** Drops the local override as soon as the saved state matches it. */
    fun syncCommitted(filters: List<ParametricFilter>) {
        val pending = pendingCommit ?: return
        if (!dragging && filters == pending) {
            liveFilters = null
            pendingCommit = null
        }
    }

    /** Safety net: never keep a stale local override if a commit is rejected. */
    fun expirePending() {
        if (!dragging && pendingCommit != null) {
            liveFilters = null
            pendingCommit = null
        }
    }

    fun clampSelection(count: Int) {
        if (selectedFilter >= count) selectedFilter = count - 1
        if (selectedFilter < -1) selectedFilter = -1
    }
}

@Composable
internal fun rememberParametricEditor(onEvent: (EqualizerEvent) -> Unit): ParametricEditorState {
    val latestEvent by rememberUpdatedState(onEvent)
    return remember { ParametricEditorState { event -> latestEvent(event) } }
}

/** Response graph with draggable filter points plus import/export and preamp section. */
@Composable
internal fun ParametricSection(
    palette: LibraryPalette,
    state: SoundIntelligenceSettings,
    editor: ParametricEditorState,
    onEvent: (EqualizerEvent) -> Unit,
    onImportClick: () -> Unit,
    onExportClick: () -> Unit,
    onFullScreenClick: () -> Unit,
    onResetClick: () -> Unit,
    enabled: Boolean = true,
) {
    val parametric = state.parametric
    val displayFilters = editor.displayFilters(parametric.filters)
    val latestState by rememberUpdatedState(state)
    val initialHeadroom = remember {
        // Initial value only; later changes are computed off the main thread.
        runCatching {
            computeAutoHeadroom(parametric, ParametricSettings.PREVIEW_SAMPLE_RATE)
        }.getOrDefault(AutoHeadroom.NEUTRAL)
    }
    val headroom by produceState(initialValue = initialHeadroom, parametric) {
        value = withContext(Dispatchers.Default) {
            computeAutoHeadroom(parametric, ParametricSettings.PREVIEW_SAMPLE_RATE)
        }
    }
    var advanced by remember { mutableStateOf(false) }
    LaunchedEffect(displayFilters.size) { editor.clampSelection(displayFilters.size) }
    DisposableEffect(Unit) {
        onDispose { editor.cancelDrag(latestState) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.miniFill, RoundedCornerShape(24.dp))
                .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.si_parametric_title),
                        color = palette.primaryText,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                    )
                    Text(
                        text = stringResource(R.string.si_parametric_subtitle),
                        color = palette.secondaryText,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        letterSpacing = 0.1.sp,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(palette.progressTrack, CircleShape)
                            .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), CircleShape)
                            .clickable(enabled = enabled, role = Role.Button, onClick = onResetClick)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            tint = if (enabled) palette.accent else palette.secondaryText.copy(alpha = 0.4f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.si_reset_parametric),
                            color = if (enabled) palette.secondaryText else palette.secondaryText.copy(alpha = 0.4f),
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.25.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(palette.progressTrack, CircleShape)
                            .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), CircleShape)
                            .clickable(enabled = enabled, role = Role.Button, onClick = onFullScreenClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = stringResource(R.string.si_fullscreen),
                            tint = if (enabled) palette.secondaryText else palette.secondaryText.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.progressTrack.copy(alpha = 0.7f))
                    .border(1.dp, palette.glassBorder.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(8.dp),
            ) {
                ParametricResponseGraph(
                    filters = displayFilters,
                    palette = palette,
                    selectedFilter = editor.selectedFilter,
                    live = editor.dragging,
                    enabled = enabled,
                    // Net curve = filters + headroom/preamp, so the graph shows
                    // the same response the DSP renders (F-04).
                    preampDb = headroom.totalPreampDb,
                    onSelect = { editor.selectedFilter = it },
                    onTap = { editor.selectedFilter = it },
                    onDragStart = { editor.dragStart(state, it) },
                    onPreview = { index, hz, db -> editor.previewFilter(state, index, hz, db) },
                    onDragEnd = { editor.commit(state) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                )
                // Reset action inside graph (matches requested UI).
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(palette.miniFill.copy(alpha = 0.92f), CircleShape)
                        .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), CircleShape)
                        .clickable(enabled = enabled, role = Role.Button, onClick = onResetClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.si_reset_parametric),
                        tint = if (enabled) palette.secondaryText else palette.secondaryText.copy(alpha = 0.4f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PreampSummary(palette, headroom)
                if (headroom.clipWarning) {
                    ClipWarning(palette)
                }
            }
            // Profile Import/Export actions (restored from the pre-PR#54 UI).
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionChip(
                    palette = palette,
                    text = stringResource(R.string.si_import),
                    icon = Icons.Filled.FileUpload,
                    onClick = onImportClick,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                )
                ActionChip(
                    palette = palette,
                    text = stringResource(R.string.si_export),
                    icon = Icons.Filled.FileDownload,
                    onClick = onExportClick,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ActionChip(
            palette = palette,
            text = stringResource(
                if (advanced) R.string.si_hide_advanced_controls else R.string.si_advanced_controls,
            ),
            icon = Icons.Filled.Settings,
            onClick = { advanced = !advanced },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        if (advanced) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                AdvancedFilterList(
                    palette = palette,
                    filters = displayFilters,
                    selectedFilter = editor.selectedFilter,
                    onSelectFilter = { index ->
                        editor.selectedFilter = index
                    },
                    enabled = enabled,
                    onResetClick = onResetClick,
                    onEvent = onEvent,
                )
            }
        }
    }
}

/** Parametric-mode output controls: user preamp and the shared limiter. */
@Composable
internal fun ParametricToneSection(
    palette: LibraryPalette,
    state: SoundIntelligenceSettings,
    onEvent: (EqualizerEvent) -> Unit,
    enabled: Boolean = true,
) {
    val parametric = state.parametric
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.si_section_preamp),
            style = StitchType.meta.copy(
                color = palette.secondaryText,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.25.sp,
            ),
            modifier = Modifier.padding(start = 4.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.miniFill, RoundedCornerShape(24.dp))
                .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
        ) {
            val valueText = formatDb(parametric.userPreampDb)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = palette.secondaryText,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.si_user_preamp),
                            color = palette.primaryText,
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = valueText,
                        color = palette.secondaryText,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
                EqualizerSlider(
                    value = parametric.userPreampDb,
                    min = ParametricSettings.USER_PREAMP_MIN_DB,
                    max = ParametricSettings.USER_PREAMP_MAX_DB,
                    step = ParametricSettings.PREAMP_STEP_DB,
                    palette = palette,
                    label = stringResource(R.string.si_user_preamp),
                    valueDescription = valueText,
                    enabled = enabled,
                    onValueChange = { onEvent(EqualizerEvent.UserPreampChanged(it)) },
                )
            }
            // Safety headroom is always on and shown in the preamp summary;
            // there is no toggle to disable it.
            HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
            LimiterRow(
                palette = palette,
                checked = state.graphic.limiterEnabled,
                enabled = enabled,
                onCheckedChange = { onEvent(EqualizerEvent.LimiterChanged(it)) },
            )
            HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
            // Stays usable with the master switch off: that is when it matters.
            LimiterRow(
                palette = palette,
                checked = state.alwaysOnLimiter,
                enabled = true,
                titleRes = R.string.eq_always_on_limiter,
                descRes = R.string.eq_always_on_limiter_desc,
                onCheckedChange = { onEvent(EqualizerEvent.AlwaysOnLimiterChanged(it)) },
            )
        }
    }
}

/**
 * Full-screen parametric graph. Enters landscape and hides the system bars
 * while composed; only the graph and the X button are visible. A tap on a
 * point opens a floating slider window; a drag never opens it.
 */
@Composable
internal fun ParametricFullScreen(
    palette: LibraryPalette,
    state: SoundIntelligenceSettings,
    editor: ParametricEditorState,
    onEvent: (EqualizerEvent) -> Unit,
    onExit: () -> Unit,
    onResetClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val displayFilters = editor.displayFilters(state.parametric.filters)
    val latestState by rememberUpdatedState(state)
    var floatingIndex by remember { mutableIntStateOf(-1) }
    var anchor by remember { mutableStateOf<Offset?>(null) }
    val safeFloating = if (floatingIndex in displayFilters.indices) floatingIndex else -1
    val exitDescription = stringResource(R.string.si_exit_fullscreen)
    val addLabel = stringResource(R.string.si_add_filter)
    val resetLabel = stringResource(R.string.si_reset_parametric)
    val canAdd = displayFilters.size < ParametricSettings.MAX_FILTER_COUNT
    val headroom by produceState(
        initialValue = AutoHeadroom.NEUTRAL,
        state.parametric,
    ) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                computeAutoHeadroom(state.parametric, ParametricSettings.PREVIEW_SAMPLE_RATE)
            }.getOrDefault(AutoHeadroom.NEUTRAL)
        }
    }

    LaunchedEffect(displayFilters.size) {
        editor.clampSelection(displayFilters.size)
        if (floatingIndex >= displayFilters.size) {
            floatingIndex = -1
            anchor = null
        }
    }

    BackHandler {
        if (safeFloating >= 0) {
            floatingIndex = -1
            anchor = null
        } else {
            onExit()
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
    DisposableEffect(Unit) {
        onDispose { editor.cancelDrag(latestState) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.displayCutout),
    ) {
        val density = LocalDensity.current
        val graphPad = 6.dp
        val graphInset = 12.dp
        val graphLeftPx = with(density) { graphPad.toPx() }
        val graphWidthPx = with(density) { (maxWidth - graphInset).coerceAtLeast(1.dp).toPx() }
        val graphHeightPx = with(density) { (maxHeight - graphInset).coerceAtLeast(1.dp).toPx() }
        val plot = graphPlot(graphWidthPx, graphHeightPx, density)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(graphPad),
        ) {
            ParametricResponseGraph(
                filters = displayFilters,
                palette = palette,
                selectedFilter = if (safeFloating >= 0) safeFloating else editor.selectedFilter,
                live = editor.dragging,
                preampDb = headroom.totalPreampDb,
                onSelect = { editor.selectedFilter = it },
                onTap = { index ->
                    val filter = displayFilters.getOrNull(index)
                    if (filter != null) {
                        anchor = Offset(
                            x = graphLeftPx + plot.x(filter.frequencyHz),
                            y = graphLeftPx + plot.y(filter.gainDb),
                        )
                    }
                    editor.selectedFilter = index
                    floatingIndex = index
                },
                onTapEmpty = {
                    floatingIndex = -1
                    anchor = null
                },
                onDragStart = { index ->
                    floatingIndex = -1
                    anchor = null
                    editor.dragStart(state, index)
                },
                onPreview = { index, hz, db -> editor.previewFilter(state, index, hz, db) },
                onDragEnd = { editor.commit(state) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Add and reset controls, matching the advanced list actions.
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.glassFill.copy(alpha = 0.92f), CircleShape)
                    .border(1.dp, palette.glassBorder, CircleShape)
                    .clickable(
                        enabled = canAdd,
                        role = Role.Button,
                        onClick = { onEvent(EqualizerEvent.ParametricFilterAdded) },
                    )
                    .semantics { contentDescription = addLabel },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = if (canAdd) palette.primaryText else palette.secondaryText.copy(alpha = 0.4f),
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.glassFill.copy(alpha = 0.92f), CircleShape)
                    .border(1.dp, palette.glassBorder, CircleShape)
                    .clickable(role = Role.Button, onClick = onResetClick)
                    .semantics { contentDescription = resetLabel },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.RestartAlt,
                    contentDescription = null,
                    tint = palette.primaryText,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // Same control as the portrait full-screen button, now an X.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(palette.glassFill.copy(alpha = 0.92f), CircleShape)
                .border(1.dp, palette.glassBorder, CircleShape)
                .clickable(role = Role.Button, onClick = onExit)
                .semantics { contentDescription = exitDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = null,
                tint = palette.primaryText,
                modifier = Modifier.size(22.dp),
            )
        }

        if (safeFloating >= 0) {
            val filter = displayFilters[safeFloating]
            val maxWidthPx = with(density) { maxWidth.toPx() }
            val maxHeightPx = with(density) { maxHeight.toPx() }
            val cardWidth = minOf(300.dp, (maxWidth - 24.dp).coerceAtLeast(200.dp))
            val cardWidthPx = with(density) { cardWidth.toPx() }
            val gapPx = with(density) { 18.dp.toPx() }
            val marginPx = with(density) { 10.dp.toPx() }
            var cardHeightPx by remember { mutableIntStateOf(0) }
            val base = anchor ?: Offset(maxWidthPx / 2f, maxHeightPx / 2f)
            var cardX = base.x + gapPx
            if (cardX + cardWidthPx > maxWidthPx - marginPx) {
                cardX = base.x - gapPx - cardWidthPx
            }
            cardX = cardX.coerceIn(
                marginPx,
                (maxWidthPx - cardWidthPx - marginPx).coerceAtLeast(marginPx),
            )
            var cardY = base.y - with(density) { 44.dp.toPx() }
            cardY = if (cardHeightPx > 0) {
                cardY.coerceIn(
                    marginPx,
                    (maxHeightPx - cardHeightPx - marginPx).coerceAtLeast(marginPx),
                )
            } else {
                cardY.coerceAtLeast(marginPx)
            }
            FloatingFilterWindow(
                palette = palette,
                index = safeFloating,
                filter = filter,
                width = cardWidth,
                onClose = {
                    floatingIndex = -1
                    anchor = null
                },
                onPreview = { updated ->
                    editor.previewFilterValue(state, safeFloating, updated)
                },
                onCommit = { editor.commit(state) },
                modifier = Modifier
                    .offset { IntOffset(cardX.roundToInt(), cardY.roundToInt()) }
                    .onSizeChanged { cardHeightPx = it.height },
            )
        }
    }
}

/** Floating landscape editor with sliders for Hz, dB and Q. Values apply live. */
@Composable
private fun FloatingFilterWindow(
    palette: LibraryPalette,
    index: Int,
    filter: ParametricFilter,
    width: Dp,
    onClose: () -> Unit,
    onPreview: (ParametricFilter) -> Unit,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val closeLabel = stringResource(R.string.si_close_filter_controls)
    val minHz = ParametricFilter.MIN_FREQUENCY_HZ
    val maxHz = ParametricFilter.MAX_FREQUENCY_HZ
    val minQ = ParametricFilter.MIN_Q
    val maxQ = ParametricFilter.MAX_Q
    val hzSpan = log10(maxHz / minHz)
    val qSpan = log10(maxQ / minQ)
    val minGain = ParametricFilter.MIN_GAIN_DB
    val maxGain = ParametricFilter.MAX_GAIN_DB

    Column(
        modifier = modifier
            .width(width)
            .shadow(18.dp, RoundedCornerShape(20.dp), clip = false)
            .clip(RoundedCornerShape(20.dp))
            .background(palette.glassFill, RoundedCornerShape(20.dp))
            .border(1.dp, palette.glassBorder, RoundedCornerShape(20.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.si_filter_number, index + 1),
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(filterTypeLabelRes(filter.type)),
                    color = palette.secondaryText,
                    fontFamily = OutfitFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.rowHighlightFill, CircleShape)
                    .clickable(role = Role.Button, onClick = onClose)
                    .semantics { contentDescription = closeLabel },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = null,
                    tint = palette.secondaryText,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        val hzFraction = (log10(filter.frequencyHz.coerceIn(minHz, maxHz) / minHz) / hzSpan)
            .toFloat().coerceIn(0f, 1f)
        FractionSlider(
            label = stringResource(R.string.si_filter_frequency),
            valueText = formatFrequency(filter.frequencyHz),
            fraction = hzFraction,
            palette = palette,
            onChange = { fraction ->
                val hz = minHz * (maxHz / minHz).pow(fraction.coerceIn(0f, 1f))
                onPreview(filter.copy(frequencyHz = hz))
            },
            onChangeFinished = onCommit,
        )

        val gainFraction = ((filter.gainDb.coerceIn(minGain, maxGain) - minGain) / (maxGain - minGain))
            .coerceIn(0f, 1f)
        FractionSlider(
            label = stringResource(R.string.si_filter_gain),
            valueText = formatDb(filter.gainDb),
            fraction = gainFraction,
            palette = palette,
            onChange = { fraction ->
                var db = minGain + fraction.coerceIn(0f, 1f) * (maxGain - minGain)
                if (abs(db) < 0.4f) db = 0f
                onPreview(filter.copy(gainDb = db))
            },
            onChangeFinished = onCommit,
        )

        val qFraction = (log10(filter.q.coerceIn(minQ, maxQ) / minQ) / qSpan)
            .toFloat().coerceIn(0f, 1f)
        FractionSlider(
            label = stringResource(R.string.si_filter_q),
            valueText = "Q ${formatQ(filter.q)}",
            fraction = qFraction,
            palette = palette,
            onChange = { fraction ->
                val q = minQ * (maxQ / minQ).pow(fraction.coerceIn(0f, 1f))
                onPreview(filter.copy(q = q))
            },
            onChangeFinished = onCommit,
        )
    }
}

/** Compact 0..1 slider used by the floating window (log Hz/Q, linear dB). */
@Composable
private fun FractionSlider(
    label: String,
    valueText: String,
    fraction: Float,
    palette: LibraryPalette,
    onChange: (Float) -> Unit,
    onChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnChange by rememberUpdatedState(onChange)
    val latestOnFinished by rememberUpdatedState(onChangeFinished)
    val f = fraction.coerceIn(0f, 1f)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = palette.secondaryText,
                fontFamily = OutfitFamily,
                fontSize = 11.sp,
                maxLines = 1,
            )
            Text(
                text = valueText,
                color = palette.primaryText,
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .semantics {
                    contentDescription = label
                    stateDescription = valueText
                    progressBarRangeInfo = ProgressBarRangeInfo(current = f, range = 0f..1f)
                    setProgress { target ->
                        latestOnChange(target.coerceIn(0f, 1f))
                        latestOnFinished()
                        true
                    }
                }
                .pointerInput(Unit) {
                    val thumbPx = with(density) { 8.dp.toPx() }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        fun update(x: Float) {
                            val travel = (size.width - thumbPx * 2f).coerceAtLeast(1f)
                            latestOnChange(((x - thumbPx) / travel).coerceIn(0f, 1f))
                        }
                        update(down.position.x)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            update(change.position.x)
                            change.consume()
                        }
                        latestOnFinished()
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val r = 8.dp.toPx()
                val th = 4.dp.toPx()
                val travel = (size.width - 2f * r).coerceAtLeast(1f)
                val thumbX = r + travel * f
                drawRoundRect(
                    color = palette.progressTrack,
                    topLeft = Offset(0f, cy - th / 2f),
                    size = Size(size.width, th),
                    cornerRadius = CornerRadius(th / 2f),
                )
                if (thumbX > 0f) {
                    drawRoundRect(
                        color = palette.accent,
                        topLeft = Offset(0f, cy - th / 2f),
                        size = Size(thumbX.coerceAtMost(size.width), th),
                        cornerRadius = CornerRadius(th / 2f),
                    )
                }
                drawCircle(
                    color = palette.accent,
                    radius = r,
                    center = Offset(thumbX, cy),
                )
            }
        }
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
            .clip(RoundedCornerShape(24.dp))
            .background(palette.miniFill)
            .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) palette.accent else palette.secondaryText,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            color = if (enabled) palette.primaryText else palette.secondaryText,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 0.25.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PreampSummary(palette: LibraryPalette, headroom: AutoHeadroom) {
    Column(
        modifier = Modifier.padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
private fun ClipWarning(palette: LibraryPalette) {
    Text(
        text = stringResource(R.string.si_clip_warning),
        color = palette.accent,
        fontFamily = OutfitFamily,
        fontSize = 11.sp,
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.accent.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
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
        Text(
            label,
            color = palette.secondaryText,
            fontFamily = OutfitFamily,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            color = if (highlight) palette.accent else palette.primaryText,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.25.sp,
            maxLines = 1,
        )
    }
}

private const val GRAPH_POINTS = 256
private const val GRAPH_DB_RANGE = 18f
private const val GRAPH_LEFT_DP = 30f
private const val GRAPH_RIGHT_DP = 6f
private const val GRAPH_TOP_DP = 6f
private const val GRAPH_BOTTOM_DP = 16f
private const val GRAPH_Y_PAD_DP = 4f

internal fun formatDb(value: Float): String {
    if (!value.isFinite()) return "0.0 dB"
    val rounded = (value * 10f).roundToInt() / 10f
    return if (rounded > 0f) {
        String.format(Locale.US, "+%.1f dB", rounded)
    } else {
        String.format(Locale.US, "%.1f dB", rounded)
    }
}

internal fun formatFrequency(hz: Float): String {
    if (!hz.isFinite()) return "0 Hz"
    return if (hz >= 1000f) {
        String.format(Locale.US, "%.2f kHz", hz / 1000f)
    } else {
        "${hz.roundToInt()} Hz"
    }
}

internal fun formatQ(q: Float): String = String.format(Locale.US, "%.2f", q)

private fun formatHzInput(hz: Float): String =
    if (abs(hz - hz.roundToInt()) < 0.05f) hz.roundToInt().toString() else String.format(Locale.US, "%.1f", hz)

/** Clean persisted frequencies: 0.1 Hz below 1 kHz, 1 Hz at and above 1 kHz. */
private fun roundedFrequency(hz: Float): Float {
    if (!hz.isFinite()) return 1000f
    return if (hz >= 1000f) {
        hz.roundToInt().toFloat()
    } else {
        (hz * 10f).roundToInt() / 10f
    }
}

private fun formatGainInput(db: Float): String = String.format(Locale.US, "%.1f", db)

private fun formatQInput(q: Float): String = String.format(Locale.US, "%.2f", q)

private fun filterTypeLabelRes(type: ParametricFilterType): Int = when (type) {
    ParametricFilterType.PEAKING -> R.string.si_filter_type_peaking
    ParametricFilterType.LOW_SHELF -> R.string.si_filter_type_low_shelf
    ParametricFilterType.HIGH_SHELF -> R.string.si_filter_type_high_shelf
    ParametricFilterType.NOTCH -> R.string.si_filter_type_notch
}

/** Plot rectangle inside the graph: leaves room for dB labels on the left and Hz labels below. */
private class GraphPlot(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    private val yPad: Float,
) {
    private val hzSpan = log10(ParametricFilter.MAX_FREQUENCY_HZ / ParametricFilter.MIN_FREQUENCY_HZ)

    fun x(hz: Float): Float {
        val clamped = hz.coerceIn(ParametricFilter.MIN_FREQUENCY_HZ, ParametricFilter.MAX_FREQUENCY_HZ)
        return left + width * (log10(clamped / ParametricFilter.MIN_FREQUENCY_HZ) / hzSpan)
    }

    fun y(db: Float): Float {
        val midY = top + height / 2f
        val usable = (height / 2f - yPad).coerceAtLeast(1f)
        val clamped = db.coerceIn(-GRAPH_DB_RANGE, GRAPH_DB_RANGE)
        return midY - (clamped / GRAPH_DB_RANGE) * usable
    }

    fun hz(localX: Float): Float {
        val frac = (localX / width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val ratio = ParametricFilter.MAX_FREQUENCY_HZ / ParametricFilter.MIN_FREQUENCY_HZ
        return ParametricFilter.MIN_FREQUENCY_HZ * ratio.pow(frac)
    }

    fun db(localY: Float): Float {
        val midY = height / 2f
        val usable = (midY - yPad).coerceAtLeast(1f)
        return ((midY - localY) / usable * GRAPH_DB_RANGE)
            .coerceIn(ParametricFilter.MIN_GAIN_DB, ParametricFilter.MAX_GAIN_DB)
    }
}

private fun graphPlot(width: Float, height: Float, density: Density): GraphPlot {
    val left = with(density) { GRAPH_LEFT_DP.dp.toPx() }
    val right = with(density) { GRAPH_RIGHT_DP.dp.toPx() }
    val top = with(density) { GRAPH_TOP_DP.dp.toPx() }
    val bottom = with(density) { GRAPH_BOTTOM_DP.dp.toPx() }
    val yPad = with(density) { GRAPH_Y_PAD_DP.dp.toPx() }
    return GraphPlot(
        left = left,
        top = top,
        width = (width - left - right).coerceAtLeast(1f),
        height = (height - top - bottom).coerceAtLeast(1f),
        yPad = yPad,
    )
}

/**
 * Net response plotted by the parametric graph: enabled filters plus the
 * headroom/preamp offset the DSP applies, so what the graph shows is what is
 * heard (F-04). Point nodes still mark each filter's own gain setting.
 */
internal fun computeParametricResponse(
    filters: List<ParametricFilter>,
    out: FloatArray,
    sampleRate: Int = ParametricSettings.PREVIEW_SAMPLE_RATE,
    preampDb: Float = 0f,
) {
    val n = out.size
    if (n <= 0) return
    if (n == 1) {
        out[0] = preampDb.coerceIn(-GRAPH_DB_RANGE, GRAPH_DB_RANGE)
        return
    }
    val last = (n - 1).toFloat()
    val ratio = ParametricFilter.MAX_FREQUENCY_HZ / ParametricFilter.MIN_FREQUENCY_HZ
    for (i in 0 until n) {
        val hz = ParametricFilter.MIN_FREQUENCY_HZ * ratio.pow(i.toFloat() / last)
        val db = parametricFiltersResponseDb(filters, hz, sampleRate) + preampDb
        out[i] = if (db.isFinite()) db.toFloat().coerceIn(-GRAPH_DB_RANGE, GRAPH_DB_RANGE) else 0f
    }
}

private data class DragInfo(val index: Int, val frequencyHz: Float, val gainDb: Float)

/**
 * Log-frequency response graph with draggable filter points (20 Hz..20 kHz).
 * A touch within [24dp] of an enabled point selects it. Moving past touch
 * slop starts a drag (grab offset is preserved); releasing without moving is
 * a tap, which is how the landscape floating editor opens. All callbacks are
 * read through [rememberUpdatedState] so a long-lived pointer coroutine never
 * applies stale filter lists or stale event handlers.
 */
@Composable
private fun ParametricResponseGraph(
    filters: List<ParametricFilter>,
    palette: LibraryPalette,
    selectedFilter: Int,
    live: Boolean,
    onSelect: (Int) -> Unit,
    onPreview: (Int, Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onTap: ((Int) -> Unit)? = null,
    onTapEmpty: () -> Unit = {},
    onDragStart: (Int) -> Unit = {},
    preampDb: Float = 0f,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val latestFilters by rememberUpdatedState(filters)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnTapEmpty by rememberUpdatedState(onTapEmpty)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnPreview by rememberUpdatedState(onPreview)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val graphDescription = stringResource(R.string.si_graph_description)

    // Static curve is computed in the frame the drag ends; during a live
    // gesture the curve is computed on a worker thread into a separate buffer.
    val staticResponse = remember(filters, live, preampDb) {
        if (live) {
            FloatArray(0)
        } else {
            FloatArray(GRAPH_POINTS).also { computeParametricResponse(filters, it, preampDb = preampDb) }
        }
    }
    val liveResponse = remember { FloatArray(GRAPH_POINTS) }
    var liveVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(live, filters, liveResponse, preampDb) {
        if (!live) return@LaunchedEffect
        val out = withContext(Dispatchers.Default) {
            FloatArray(GRAPH_POINTS).also { computeParametricResponse(filters, it, preampDb = preampDb) }
        }
        out.copyInto(liveResponse)
        liveVersion++
    }

    var dragReadout by remember { mutableStateOf<DragInfo?>(null) }

    // Tap-selection pulse only (not during a drag)
    val pulse = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(selectedFilter) {
        if (!live) {
            pulse.snapTo(0.82f)
            pulse.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.55f,
                    stiffness = 450f,
                ),
            )
        }
    }

    val labelPaint = remember(density, palette.secondaryText) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 9.sp.toPx() }
            color = palette.secondaryText.toArgb()
        }
    }
    val labelStrongPaint = remember(density, palette.secondaryText) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 9.sp.toPx() }
            color = palette.secondaryText.toArgb()
        }
    }
    val nodeNumPaint = remember(density, palette.onAccent) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 8.sp.toPx() }
            typeface = android.graphics.Typeface.DEFAULT_BOLD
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
    val readoutBg = remember(palette.glassFill) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = palette.glassFill.copy(alpha = 0.96f).toArgb()
        }
    }

    val haptic = remember(view) {
        object {
            var lastZero = false
            var lastLimit = false
            fun onGain(gain: Float) {
                val nearZero = abs(gain) < 0.45f
                if (nearZero && !lastZero) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                lastZero = nearZero
                val atLimit = gain <= ParametricFilter.MIN_GAIN_DB + 0.15f ||
                    gain >= ParametricFilter.MAX_GAIN_DB - 0.15f
                if (atLimit && !lastLimit) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                lastLimit = atLimit
            }
            fun reset() {
                lastZero = false
                lastLimit = false
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .semantics { contentDescription = graphDescription }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val hitRadiusPx = with(density) { 20.dp.toPx() }
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val plot = graphPlot(w, h, density)
                    val current = latestFilters
                    var best = -1
                    var bestDist = hitRadiusPx * hitRadiusPx
                    for (i in current.indices) {
                        val f = current[i]
                        if (!f.enabled) continue
                        val dx = plot.x(f.frequencyHz) - down.position.x
                        val dy = plot.y(f.gainDb) - down.position.y
                        val d = dx * dx + dy * dy
                        if (d <= bestDist) {
                            bestDist = d
                            best = i
                        }
                    }
                    if (best < 0) {
                        // Background tap dismisses transient panels; scroll still works.
                        var moved = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!moved) latestOnTapEmpty()
                                break
                            }
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (dx * dx + dy * dy > slop * slop) moved = true
                        }
                        return@awaitEachGesture
                    }
                    down.consume()
                    latestOnSelect(best)
                    val startFilter = current[best]
                    val anchorX = plot.x(startFilter.frequencyHz) - down.position.x
                    val anchorY = plot.y(startFilter.gainDb) - down.position.y
                    var dragging = false
                    var gestureFinished = false
                    var lastHz = startFilter.frequencyHz
                    var lastGain = startFilter.gainDb
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                gestureFinished = true
                                if (dragging) {
                                    dragReadout = null
                                    latestOnDragEnd()
                                } else {
                                    latestOnTap?.invoke(best)
                                }
                                break
                            }
                            if (!dragging) {
                                val dx = change.position.x - down.position.x
                                val dy = change.position.y - down.position.y
                                if (dx * dx + dy * dy <= slop * slop) continue
                                dragging = true
                                haptic.reset()
                                latestOnDragStart(best)
                            }
                            val px = (change.position.x + anchorX).coerceIn(plot.left, plot.left + plot.width)
                            val py = (change.position.y + anchorY).coerceIn(plot.top, plot.top + plot.height)
                            var curHz = plot.hz(px - plot.left)
                            var curGain = plot.db(py - plot.top)
                            if (abs(curGain) < 0.4f) curGain = 0f
                            curGain = ParametricFilter.normalizeGain(curGain)
                            haptic.onGain(curGain)
                            if (abs(curHz - lastHz) > 0.01f || curGain != lastGain) {
                                lastHz = curHz
                                lastGain = curGain
                                dragReadout = DragInfo(best, curHz, curGain)
                                latestOnPreview(best, curHz, curGain)
                            }
                            change.consume()
                        }
                    } finally {
                        // A cancelled gesture must still commit its last live values.
                        if (dragging && !gestureFinished) {
                            dragReadout = null
                            latestOnDragEnd()
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val plot = graphPlot(w, h, density)
            val accent = palette.accent
            val gridColor = palette.glassBorder.copy(alpha = 0.26f)
            val gridStrong = palette.glassBorder.copy(alpha = 0.60f)

            // Gridlines: log frequency 100/1k/10k
            for (hz in listOf(100f, 1000f, 10000f)) {
                val x = plot.x(hz)
                drawLine(
                    gridColor,
                    Offset(x, plot.top),
                    Offset(x, plot.top + plot.height),
                    strokeWidth = 1.dp.toPx(),
                )
                val label = if (hz >= 1000f) "${(hz / 1000f).toInt()}k" else "${hz.toInt()}"
                drawContext.canvas.nativeCanvas.drawText(label, x + 3.dp.toPx(), h - 4.dp.toPx(), labelPaint)
            }
            // dB lines: +/-6, +/-12 and 0
            for (db in listOf(-12f, -6f, 0f, 6f, 12f)) {
                val y = plot.y(db)
                val c = if (db == 0f) gridStrong else gridColor
                drawLine(
                    c,
                    Offset(plot.left, y),
                    Offset(plot.left + plot.width, y),
                    strokeWidth = if (db == 0f) 1.2.dp.toPx() else 1.dp.toPx(),
                )
                val txt = if (db == 0f) "0 dB" else "${db.toInt()}dB"
                val paint = if (db == 0f) labelStrongPaint else labelPaint
                drawContext.canvas.nativeCanvas.drawText(
                    txt,
                    4.dp.toPx(),
                    (y - 2.dp.toPx()).coerceAtLeast(10.sp.toPx()),
                    paint,
                )
            }

            val response = if (live) liveResponse else staticResponse
            if (live) {
                // Read so the Canvas redraws when the worker thread publishes.
                liveVersion
            }
            val fList = latestFilters
            val n = response.size
            if (n > 0) {
                val curvePath = Path()
                val fillPath = Path()
                val last = (n - 1).toFloat()
                for (i in 0 until n) {
                    val x = plot.left + plot.width * i.toFloat() / last
                    val y = plot.y(response[i])
                    if (i == 0) {
                        curvePath.moveTo(x, y)
                        fillPath.moveTo(x, y)
                    } else {
                        curvePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                val zeroY = plot.y(0f)
                fillPath.lineTo(plot.left + plot.width, zeroY)
                fillPath.lineTo(plot.left, zeroY)
                fillPath.close()
                drawPath(
                    fillPath,
                    brush = Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.02f)),
                        startY = 0f,
                        endY = h,
                    ),
                )
                drawPath(
                    curvePath,
                    color = accent,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            // Nodes
            val activeDrag = dragReadout
            for ((index, filter) in fList.withIndex()) {
                if (!filter.enabled) continue
                val x = plot.x(filter.frequencyHz)
                val y = plot.y(filter.gainDb)
                val selected = index == selectedFilter
                val p = if (selected && activeDrag == null) pulse.value else 1f
                val radius = (if (selected) 9.5.dp.toPx() else 7.5.dp.toPx()) * p
                if (selected) {
                    drawCircle(accent.copy(alpha = 0.16f), radius = radius + 7.dp.toPx(), center = Offset(x, y))
                }
                drawCircle(palette.background, radius = radius + 1.5.dp.toPx(), center = Offset(x, y))
                drawCircle(accent, radius = radius, center = Offset(x, y))
                val ty = y - (nodeNumPaint.descent() + nodeNumPaint.ascent()) / 2f
                drawContext.canvas.nativeCanvas.drawText("${index + 1}", x, ty, nodeNumPaint)
            }

            // Floating readout while dragging
            if (activeDrag != null && activeDrag.index in fList.indices) {
                val f = fList[activeDrag.index]
                val x = plot.x(f.frequencyHz)
                val y = plot.y(f.gainDb)
                val text = "${formatFrequency(f.frequencyHz)}  ${formatDb(f.gainDb)}  Q ${formatQ(f.q)}"
                val padX = 8.dp.toPx()
                val padY = 5.dp.toPx()
                val tw = readoutPaint.measureText(text)
                val th = readoutPaint.textSize
                val bw = tw + padX * 2
                val bh = th + padY * 2
                val bx = (x - bw / 2f).coerceIn(4.dp.toPx(), (w - bw - 4.dp.toPx()).coerceAtLeast(4.dp.toPx()))
                val by = (y - bh - 14.dp.toPx()).coerceAtLeast(4.dp.toPx())
                drawContext.canvas.nativeCanvas.drawRoundRect(
                    bx, by, bx + bw, by + bh, 6.dp.toPx(), 6.dp.toPx(), readoutBg,
                )
                drawContext.canvas.nativeCanvas.drawText(
                    text, bx + padX, by + padY + th - 2.dp.toPx(), readoutPaint,
                )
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
    enabled: Boolean,
    onResetClick: () -> Unit,
    onEvent: (EqualizerEvent) -> Unit,
) {
    val atLimit = filters.size >= ParametricSettings.MAX_FILTER_COUNT
    var pendingRemove by remember { mutableStateOf<Int?>(null) }
    val activeIndex = selectedFilter.takeIf { it in filters.indices } ?: 0
    val active = filters.getOrNull(activeIndex)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Add Filter (matches HTML)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.miniFill)
                .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .clickable(enabled = enabled && !atLimit, role = Role.Button) {
                    onEvent(EqualizerEvent.ParametricFilterAdded)
                }
                .padding(vertical = 8.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = if (enabled && !atLimit) palette.accent else palette.secondaryText.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.si_add_filter),
                color = if (enabled && !atLimit) palette.primaryText else palette.secondaryText.copy(alpha = 0.4f),
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.25.sp,
            )
        }
        if (atLimit) {
            Text(
                text = stringResource(R.string.si_filter_limit_reached),
                color = palette.secondaryText,
                fontFamily = OutfitFamily,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        // Active Filter Editor (matches HTML)
        if (active != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.miniFill)
                    .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.si_filter_number, activeIndex + 1),
                            color = palette.primaryText,
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            maxLines = 1,
                        )
                        Text(
                            text = "${formatFrequency(active.frequencyHz)} · ${formatDb(active.gainDb)} · Q ${formatQ(active.q)}",
                            color = palette.secondaryText,
                            fontFamily = SpaceMonoFamily,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OptionSwitch(
                        checked = active.enabled,
                        onCheckedChange = {
                            onEvent(EqualizerEvent.ParametricFilterChanged(activeIndex, active.copy(enabled = it)))
                        },
                        enabled = enabled,
                        palette = palette,
                        contentDescription = stringResource(R.string.si_filter_enabled),
                    )
                }
                FilterControls(palette, activeIndex, active, enabled, onEvent) { pendingRemove = activeIndex }
            }
        }

        // Filter Bank List (matches HTML)
        if (filters.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.miniFill)
                    .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
            ) {
                filters.forEachIndexed { index, filter ->
                    val selected = index == activeIndex
                    if (index > 0) HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = enabled) { onSelectFilter(index) }
                            .background(if (selected) palette.accent.copy(alpha = 0.08f) else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "${index + 1}",
                            color = if (selected) palette.accent else palette.secondaryText,
                            fontFamily = SpaceMonoFamily,
                            fontSize = 11.sp,
                            modifier = Modifier.width(16.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.si_filter_number, index + 1),
                                color = if (selected) palette.primaryText else palette.secondaryText,
                                fontFamily = OutfitFamily,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                maxLines = 1,
                            )
                            Text(
                                text = "${formatFrequency(filter.frequencyHz)} · ${formatDb(filter.gainDb)} · Q ${formatQ(filter.q)}",
                                color = palette.secondaryText,
                                fontFamily = SpaceMonoFamily,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OptionSwitch(
                            checked = filter.enabled,
                            onCheckedChange = {
                                onEvent(EqualizerEvent.ParametricFilterChanged(index, filter.copy(enabled = it)))
                            },
                            enabled = enabled,
                            palette = palette,
                            contentDescription = stringResource(R.string.si_filter_enabled),
                        )
                    }
                }
            }
        }
    }
    pendingRemove?.let { index ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            containerColor = palette.miniFill,
            title = { Text(stringResource(R.string.output_remove_filter_title), color = palette.primaryText) },
            text = { Text(stringResource(R.string.output_remove_filter_body, index + 1), color = palette.secondaryText) },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(EqualizerEvent.ParametricFilterRemoved(index))
                    pendingRemove = null
                }) { Text(stringResource(R.string.output_delete), color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) {
                    Text(stringResource(R.string.si_import_cancel), color = palette.secondaryText)
                }
            },
        )
    }
}

@Composable
private fun FilterControls(
    palette: LibraryPalette,
    index: Int,
    filter: ParametricFilter,
    enabled: Boolean,
    onEvent: (EqualizerEvent) -> Unit,
    onRequestRemove: () -> Unit,
) {
    val types = listOf(
        ParametricFilterType.PEAKING to R.string.si_filter_type_peaking,
        ParametricFilterType.LOW_SHELF to R.string.si_filter_type_low_shelf,
        ParametricFilterType.HIGH_SHELF to R.string.si_filter_type_high_shelf,
        ParametricFilterType.NOTCH to R.string.si_filter_type_notch,
    )
    val isNotch = filter.type == ParametricFilterType.NOTCH
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.progressTrack, RoundedCornerShape(24.dp))
            .border(1.dp, palette.glassBorder.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
            .padding(4.dp),
    ) {
        for ((type, labelRes) in types) {
            val selected = filter.type == type
            Text(
                text = stringResource(labelRes),
                color = if (selected) palette.onAccent else palette.secondaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                letterSpacing = 0.25.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) palette.accent else Color.Transparent)
                    .clickable(enabled = enabled, role = Role.RadioButton) {
                        // Notch has no gain; clear the gain field when switching to it.
                        val gain = if (type == ParametricFilterType.NOTCH) 0f else filter.gainDb
                        onEvent(EqualizerEvent.ParametricFilterChanged(index, filter.copy(type = type, gainDb = gain)))
                    }
                    .padding(vertical = 6.dp),
            )
        }
    }

    // Draft text fields: nothing is applied until the tick button is tapped.
    var freqText by remember(index, filter.frequencyHz) { mutableStateOf(formatHzInput(filter.frequencyHz)) }
    var gainText by remember(index, filter.gainDb) { mutableStateOf(formatGainInput(filter.gainDb)) }
    var qText by remember(index, filter.q) { mutableStateOf(formatQInput(filter.q)) }
    var invalid by remember(index) { mutableStateOf(false) }
    val applyLabel = stringResource(R.string.si_apply_filter)

    fun submit() {
        val hz = freqText.trim().replace(',', '.').toFloatOrNull()
        val gain = gainText.trim().replace(',', '.').toFloatOrNull()
        val q = qText.trim().replace(',', '.').toFloatOrNull()
        // Reject out-of-range values instead of silently clamping them.
        val freqOk = hz != null && hz.isFinite() &&
            hz >= ParametricFilter.MIN_FREQUENCY_HZ && hz <= ParametricFilter.MAX_FREQUENCY_HZ
        val gainOk = gain != null && gain.isFinite() &&
            gain >= ParametricFilter.MIN_GAIN_DB && gain <= ParametricFilter.MAX_GAIN_DB
        val qOk = q != null && q.isFinite() &&
            q >= ParametricFilter.MIN_Q && q <= ParametricFilter.MAX_Q
        if (!freqOk || (!isNotch && !gainOk) || !qOk) {
            invalid = true
            return
        }
        val applied = filter.copy(
            frequencyHz = roundedFrequency(hz!!),
            gainDb = if (isNotch) 0f else gain!!,
            q = q!!,
        ).normalized()
        invalid = false
        freqText = formatHzInput(applied.frequencyHz)
        gainText = formatGainInput(applied.gainDb)
        qText = formatQInput(applied.q)
        onEvent(EqualizerEvent.ParametricFilterChanged(index, applied))
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumericField(
            label = stringResource(R.string.si_filter_frequency),
            value = freqText,
            palette = palette,
            modifier = Modifier.weight(1f),
            enabled = enabled,
        ) {
            freqText = it
            invalid = false
        }
        NumericField(
            label = stringResource(R.string.si_filter_gain),
            value = if (isNotch) "—" else gainText,
            palette = palette,
            modifier = Modifier.weight(1f),
            enabled = enabled && !isNotch,
        ) {
            gainText = it
            invalid = false
        }
    }
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NumericField(
            label = stringResource(R.string.si_filter_q),
            value = qText,
            palette = palette,
            modifier = Modifier.weight(1f),
            enabled = enabled,
        ) {
            qText = it
            invalid = false
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (enabled) palette.accent else palette.progressTrack, CircleShape)
                .clickable(enabled = enabled, role = Role.Button) { submit() }
                .semantics { contentDescription = applyLabel },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = if (enabled) palette.onAccent else palette.secondaryText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
    Text(
        text = stringResource(
            if (invalid) R.string.si_filter_invalid_values else R.string.si_apply_filter_hint,
        ),
        color = if (invalid) palette.accent else palette.secondaryText,
        fontFamily = OutfitFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onRequestRemove)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.si_remove_filter),
            tint = palette.secondaryText,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.si_remove_filter),
            color = palette.secondaryText,
            fontFamily = OutfitFamily,
            fontSize = 12.sp,
            letterSpacing = 0.25.sp,
        )
    }
}

@Composable
private fun NumericField(
    label: String,
    value: String,
    palette: LibraryPalette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onChange: (String) -> Unit,
) {
    Box(modifier = modifier.padding(top = 8.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.25.sp,
                color = if (enabled) palette.primaryText else palette.secondaryText,
            ),
            cursorBrush = SolidColor(palette.accent),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = if (enabled) palette.glassBorder else palette.glassBorder.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(20.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                ) {
                    inner()
                }
            },
        )
        Text(
            text = label,
            color = palette.secondaryText,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(y = (-8).dp)
                .padding(start = 12.dp)
                .background(palette.miniFill)
                .padding(horizontal = 6.dp),
        )
    }
}
