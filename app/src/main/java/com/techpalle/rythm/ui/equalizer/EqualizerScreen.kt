package com.techpalle.rythm.ui.equalizer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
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
import com.techpalle.rythm.domain.EqMode
import com.techpalle.rythm.domain.EqualizerSettings
import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.ProfileImportResult
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.playback.ClipMonitor
import com.techpalle.rythm.playback.EqualizerDsp
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import com.techpalle.rythm.ui.components.listBottomPadding
import com.techpalle.rythm.ui.settings.snapSliderValue
import com.techpalle.rythm.ui.theme.LibraryPalette
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.libraryPalette
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Equalizer screen following the Rythm Equalizer Pro design: master switch,
 * presets, 10-band graphic EQ with response preview, and tone/spatial/preamp
 * controls with an independent output limiter. All colors come from
 * [libraryPalette] so the screen follows the app color and light/dark theme.
 */
@Composable
fun EqualizerScreen(
    state: SoundIntelligenceSettings = SoundIntelligenceSettings.DEFAULT,
    onEvent: (EqualizerEvent) -> Unit = {},
    onBack: () -> Unit = {},
    importPreview: ProfileImportResult? = null,
    exportJson: () -> String = { "" },
    outputSnapshot: com.techpalle.rythm.domain.OutputSnapshot = com.techpalle.rythm.domain.OutputSnapshot(),
    outputResolution: com.techpalle.rythm.domain.ProfileResolution = com.techpalle.rythm.domain.ProfileResolution(),
    outputSettings: com.techpalle.rythm.domain.OutputProfileSettings = com.techpalle.rythm.domain.OutputProfileSettings.DEFAULT,
    deviceProfileImport: com.techpalle.rythm.domain.DeviceProfile? = null,
    exportDeviceProfileJson: (com.techpalle.rythm.domain.DeviceProfile) -> String = { "" },
) {
    val palette = libraryPalette()
    val context = LocalContext.current
    var batteryPermissionTick by remember { mutableIntStateOf(0) }
    var batteryPermissionDenied by remember { mutableStateOf(false) }
    val batteryPermissionGranted = remember(batteryPermissionTick) {
        hasBluetoothConnectPermission(context)
    }
    val batteryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        batteryPermissionTick++
        batteryPermissionDenied = !granted
        onEvent(EqualizerEvent.RefreshOutput)
    }
    val bandLabels = stringArrayResource(R.array.eq_band_labels)
    val fileActions = rememberParametricFileActions(
        profileName = state.parametric.profileName,
        exportJson = exportJson,
        onImportResult = { onEvent(EqualizerEvent.ImportPreview(it)) },
    )
    val editor = rememberParametricEditor(onEvent)
    var parametricFullScreen by remember { mutableStateOf(false) }
    var confirmResetFlat by remember { mutableStateOf(false) }
    var confirmResetParametric by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var clipping by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            clipping = ClipMonitor.isClipping()
            delay(100)
        }
    }
    LaunchedEffect(state.activeMode) {
        if (state.activeMode != EqMode.PARAMETRIC) parametricFullScreen = false
    }
    LaunchedEffect(state.parametric.filters, editor.pendingCommit) {
        editor.syncCommitted(state.parametric.filters)
    }
    LaunchedEffect(editor.pendingCommit) {
        if (editor.pendingCommit != null) {
            delay(700)
            editor.expirePending()
        }
    }
    Box(Modifier.fillMaxSize().background(palette.background)) {
        if (parametricFullScreen && state.activeMode == EqMode.PARAMETRIC) {
            ParametricFullScreen(
                palette = palette,
                state = state,
                editor = editor,
                onEvent = onEvent,
                onExit = { parametricFullScreen = false },
                onResetClick = { confirmResetParametric = true },
            )
        } else {
            Column(Modifier.fillMaxSize()) {
                EqualizerHeader(
                    palette = palette,
                    enabled = state.enabled,
                    clipping = clipping,
                    onBack = onBack,
                    onEnabledChange = { onEvent(EqualizerEvent.EnabledChanged(it)) },
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .bottomOverscrollStretch()
                        .padding(horizontal = 20.dp)
                        .padding(top = 20.dp, bottom = listBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Column(
                        modifier = Modifier.graphicsLayer { alpha = if (state.enabled) 1f else 0.5f },
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        SoundModeRow(
                            palette = palette,
                            state = state,
                            onEvent = onEvent,
                            enabled = state.enabled,
                        )
                        if (state.activeMode == EqMode.GRAPHIC) {
                            PresetsSection(
                                palette = palette,
                                state = state.graphic,
                                enabled = state.enabled,
                                onResetClick = { confirmResetFlat = true },
                                onSaveClick = { showSavePresetDialog = true },
                                onEvent = onEvent,
                            )
                            BandCard(
                                palette = palette,
                                state = state.graphic,
                                bandLabels = bandLabels,
                                enabled = state.enabled,
                                bypassed = !state.enabled || state.abBypass,
                                onEvent = onEvent,
                            )
                            ToneSection(
                                palette = palette,
                                state = state.graphic,
                                alwaysOnLimiter = state.alwaysOnLimiter,
                                enabled = state.enabled,
                                onEvent = onEvent,
                            )
                        } else {
                            PresetsSection(
                                palette = palette,
                                state = state.graphic,
                                enabled = state.enabled,
                                showPresetGain = false,
                                onResetClick = { confirmResetFlat = true },
                                // Graphic presets edit the graphic bank; switch to
                                // Graphic first so Save never edits the non-playing bank.
                                onSaveClick = {
                                    onEvent(EqualizerEvent.ModeChanged(EqMode.GRAPHIC))
                                    showSavePresetDialog = true
                                },
                                onEvent = onEvent,
                            )
                            ParametricSection(
                                palette = palette,
                                state = state,
                                editor = editor,
                                onEvent = onEvent,
                                enabled = state.enabled,
                                onImportClick = fileActions.onImport,
                                onExportClick = fileActions.onExport,
                                onFullScreenClick = { parametricFullScreen = true },
                                onResetClick = { confirmResetParametric = true },
                            )
                            ParametricToneSection(
                                palette = palette,
                                state = state,
                                onEvent = onEvent,
                                enabled = state.enabled,
                            )
                        }
                        OutputDeviceLibrarySection(
                            palette = palette,
                            snapshot = outputSnapshot,
                            resolution = outputResolution,
                            settings = outputSettings,
                            onEvent = onEvent,
                        )
                    }
                }
            }
        }
    }
    ParametricImportDialogs(
        state = state,
        importPreview = importPreview,
        onEvent = onEvent,
    )
    if (showSavePresetDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = palette.miniFill,
            title = { Text(stringResource(R.string.output_save_custom_preset_title), color = palette.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.output_save_custom_preset_body), color = palette.secondaryText)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.output_profile_name)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val finalName = name.trim().ifBlank { "Custom preset" }
                    onEvent(
                        EqualizerEvent.Output(
                            com.techpalle.rythm.domain.OutputAction.CreateProfile(
                                name = finalName,
                                category = outputResolution.device?.categoryOverride
                                    ?: outputResolution.device?.category
                                    ?: outputSnapshot.primary?.category
                                    ?: com.techpalle.rythm.domain.OutputCategory.UNKNOWN,
                                settings = state.normalized(),
                            ),
                        ),
                    )
                    showSavePresetDialog = false
                }) { Text(stringResource(R.string.output_save_preset), color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text(stringResource(R.string.si_import_cancel), color = palette.secondaryText)
                }
            },
        )
    }
    if (confirmResetFlat) {
        AlertDialog(
            onDismissRequest = { confirmResetFlat = false },
            containerColor = palette.miniFill,
            title = { Text(stringResource(R.string.confirm_reset_flat_title), color = palette.primaryText) },
            text = { Text(stringResource(R.string.confirm_reset_flat_body), color = palette.secondaryText) },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(EqualizerEvent.ResetFlat)
                    confirmResetFlat = false
                }) { Text(stringResource(R.string.confirm_reset_action), color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetFlat = false }) {
                    Text(stringResource(R.string.si_import_cancel), color = palette.secondaryText)
                }
            },
        )
    }
    if (confirmResetParametric) {
        AlertDialog(
            onDismissRequest = { confirmResetParametric = false },
            containerColor = palette.miniFill,
            title = { Text(stringResource(R.string.confirm_reset_parametric_title), color = palette.primaryText) },
            text = { Text(stringResource(R.string.confirm_reset_parametric_body), color = palette.secondaryText) },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(EqualizerEvent.ParametricReset)
                    confirmResetParametric = false
                }) { Text(stringResource(R.string.confirm_reset_action), color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetParametric = false }) {
                    Text(stringResource(R.string.si_import_cancel), color = palette.secondaryText)
                }
            },
        )
    }
}

@Composable
private fun EqualizerHeader(
    palette: LibraryPalette,
    enabled: Boolean,
    clipping: Boolean,
    onBack: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(palette.rowHighlightFill, CircleShape)
                    .border(1.dp, palette.glassBorder, CircleShape)
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.eq_back_to_settings),
                    tint = palette.primaryText,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.eq_title),
                    color = palette.primaryText,
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    letterSpacing = (-0.25).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.eq_pro_badge),
                    color = palette.accent,
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .background(palette.accent.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                        .border(1.dp, palette.accent.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            if (clipping) {
                Text(
                    text = stringResource(R.string.eq_clipping),
                    color = palette.accent,
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .background(palette.accent.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                        .border(1.dp, palette.accent.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = stringResource(
                    if (enabled) R.string.eq_status_on else R.string.eq_status_off,
                ),
                color = if (enabled) palette.accent else palette.secondaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                letterSpacing = 0.25.sp,
            )
            Spacer(Modifier.width(8.dp))
            EqualizerSwitch(
                checked = enabled,
                onCheckedChange = onEnabledChange,
                palette = palette,
                contentDescription = stringResource(R.string.eq_enable),
            )
        }
        HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.6f))
    }
}

@Composable
internal fun EqualizerSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: LibraryPalette,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val track = if (checked) palette.accent else palette.progressTrack
    val knobColor = if (checked) palette.onAccent else palette.secondaryText
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "eqSwitchKnob",
    )
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 24.dp)
            .clip(CircleShape)
            .background(track)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics { this.contentDescription = contentDescription }
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .size(20.dp)
                .offset(x = knobOffset)
                .background(knobColor, CircleShape),
        )
    }
}

/** Compact 40x20 switch used by the output card options, sheets and parametric filters. */
@Composable
internal fun OptionSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: LibraryPalette,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val track = when {
        !enabled -> palette.progressTrack.copy(alpha = 0.5f)
        checked -> palette.accent
        else -> palette.progressTrack
    }
    val knobColor = when {
        !enabled -> palette.secondaryText.copy(alpha = 0.5f)
        checked -> palette.onAccent
        else -> palette.secondaryText
    }
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "optionSwitchKnob",
    )
    Box(
        modifier = modifier
            .size(width = 40.dp, height = 20.dp)
            .clip(CircleShape)
            .background(track)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription }
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .size(16.dp)
                .offset(x = knobOffset)
                .background(knobColor, CircleShape),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetsSection(
    palette: LibraryPalette,
    state: EqualizerSettings,
    enabled: Boolean,
    showPresetGain: Boolean = true,
    onResetClick: () -> Unit,
    onSaveClick: () -> Unit,
    onEvent: (EqualizerEvent) -> Unit,
) {
    val presetGainDb = remember(state.bands, state.preset) {
        EqualizerDsp.presetTrimDb(state)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.eq_section_presets),
                    style = StitchType.meta.copy(
                        color = palette.secondaryText,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.25.sp,
                    ),
                )
                if (state.preset == EqPreset.CUSTOM) {
                    Text(
                        text = stringResource(R.string.output_unsaved),
                        color = palette.accent,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier
                            .background(palette.miniFill, RoundedCornerShape(6.dp))
                            .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (showPresetGain && presetGainDb < -0.05f) {
                    Text(
                        text = stringResource(
                            R.string.eq_preset_gain,
                            String.format(java.util.Locale.US, "%.1f dB", presetGainDb),
                        ),
                        color = palette.secondaryText,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.miniFill)
                        .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), CircleShape)
                        .clickable(enabled = enabled, role = Role.Button, onClick = onSaveClick)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.output_save_preset),
                        color = palette.primaryText,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        letterSpacing = 0.25.sp,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = enabled, role = Role.Button, onClick = onResetClick)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        tint = palette.secondaryText,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.eq_reset_flat),
                        color = palette.secondaryText,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        letterSpacing = 0.25.sp,
                    )
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EqPreset.entries.forEach { preset ->
                val selected = state.preset == preset
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) palette.accent else palette.rowHighlightFill)
                        .border(
                            1.dp,
                            if (selected) palette.accent else palette.glassBorder.copy(alpha = 0.7f),
                            CircleShape,
                        )
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onEvent(EqualizerEvent.PresetSelected(preset)) },
                        )
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(presetLabelRes(preset)),
                        color = if (selected) palette.onAccent else palette.secondaryText,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        letterSpacing = 0.25.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun BandCard(
    palette: LibraryPalette,
    state: EqualizerSettings,
    bandLabels: Array<String>,
    enabled: Boolean,
    bypassed: Boolean,
    onEvent: (EqualizerEvent) -> Unit,
) {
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.eq_band_card_title),
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                )
                if (!bypassed) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.eq_unlocked),
                        color = palette.accent,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(palette.accent.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                            .border(1.dp, palette.accent.copy(alpha = 0.30f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                } else {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.eq_bypassed),
                        color = palette.secondaryText,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(palette.progressTrack, RoundedCornerShape(6.dp))
                            .border(1.dp, palette.glassBorder, RoundedCornerShape(6.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.eq_band_card_range),
                color = palette.secondaryText,
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
        FrequencyCurvePreview(
            state = state,
            palette = palette,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            for (index in 0 until EqualizerSettings.BAND_COUNT) {
                val db = state.bands.getOrElse(index) { 0f }
                val label = bandLabels.getOrElse(index) { "" }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = EqualizerSettings.formatBandDbShort(db),
                        color = if (db != 0f) palette.accent else palette.secondaryText,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                    BandFader(
                        value = db,
                        palette = palette,
                        bandLabel = label,
                        enabled = enabled,
                        onValueChange = { onEvent(EqualizerEvent.BandChanged(index, it)) },
                    )
                    Text(
                        text = label,
                        color = palette.secondaryText,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun FrequencyCurvePreview(
    state: EqualizerSettings,
    palette: LibraryPalette,
    modifier: Modifier = Modifier,
) {
    val response = remember(state.bands, state.preset, state.bassBoost) {
        EqualizerDsp.previewResponse(state, pointCount = 72)
    }
    val lineColor = palette.accent
    val fillColor = palette.accent.copy(alpha = 0.16f)
    val guideColor = palette.glassBorder.copy(alpha = 0.7f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.progressTrack.copy(alpha = 0.6f))
            .border(0.7.dp, palette.glassBorder.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val midY = size.height / 2f
            drawLine(
                color = guideColor,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
            )
            val dbRange = 18f
            val half = (size.height / 2f - 4.dp.toPx()).coerceAtLeast(1f)
            val line = Path()
            val fill = Path()
            val count = response.size
            for (i in 0 until count) {
                val x = if (count > 1) size.width * i / (count - 1) else size.width / 2f
                val db = response[i].coerceIn(-dbRange, dbRange)
                val y = midY - db / dbRange * half
                if (i == 0) {
                    line.moveTo(x, y)
                    fill.moveTo(x, size.height)
                    fill.lineTo(x, y)
                } else {
                    line.lineTo(x, y)
                    fill.lineTo(x, y)
                }
            }
            fill.lineTo(size.width, size.height)
            fill.close()
            drawPath(fill, color = fillColor)
            drawPath(
                path = line,
                color = lineColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

@Composable
private fun BandFader(
    value: Float,
    palette: LibraryPalette,
    bandLabel: String,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val thumbRadius = 8.dp
    val trackWidth = 4.dp
    val trackColor = palette.progressTrack
    val accent = palette.accent
    val thumbFill = palette.primaryText
    val valueDescription = EqualizerSettings.formatBandDbShort(value)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp)
            .semantics {
                contentDescription = bandLabel
                stateDescription = valueDescription
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = value,
                    range = EqualizerSettings.BAND_MIN_DB..EqualizerSettings.BAND_MAX_DB,
                    steps = 47,
                )
                setProgress { target ->
                    if (!enabled) return@setProgress false
                    latestOnValueChange(EqualizerSettings.normalizeBand(target))
                    true
                }
            }
            .pointerInput(bandLabel, enabled) {
                if (!enabled) return@pointerInput
                val thumbPx = thumbRadius.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    fun update(y: Float) {
                        val usable = (this.size.height - thumbPx * 2f).coerceAtLeast(1f)
                        val fraction = 1f - ((y - thumbPx) / usable).coerceIn(0f, 1f)
                        val db = EqualizerSettings.BAND_MIN_DB +
                            fraction * (EqualizerSettings.BAND_MAX_DB - EqualizerSettings.BAND_MIN_DB)
                        latestOnValueChange(EqualizerSettings.normalizeBand(db))
                    }
                    update(down.position.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        update(change.position.y)
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val thumbPx = thumbRadius.toPx()
            val trackW = trackWidth.toPx()
            val trackH = (size.height - thumbPx * 2f).coerceAtLeast(1f)
            val top = thumbPx
            val midY = size.height / 2f
            val valueFrac = (value.coerceIn(
                EqualizerSettings.BAND_MIN_DB,
                EqualizerSettings.BAND_MAX_DB,
            ) / EqualizerSettings.BAND_MAX_DB)
            val thumbY = midY - valueFrac * (trackH / 2f)

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(cx - trackW / 2f, top),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackW / 2f),
            )
            val fillHeight = abs(thumbY - midY)
            if (fillHeight > 0.5f) {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(cx - trackW / 2f, minOf(midY, thumbY)),
                    size = Size(trackW, fillHeight),
                    cornerRadius = CornerRadius(trackW / 2f),
                )
            }
            // Thumb: soft shadow, filled disc and accent ring.
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = thumbPx,
                center = Offset(cx, thumbY + 1.dp.toPx()),
            )
            drawCircle(
                color = thumbFill,
                radius = thumbPx - 2.dp.toPx(),
                center = Offset(cx, thumbY),
            )
            drawCircle(
                color = accent,
                radius = thumbPx - 1.dp.toPx(),
                center = Offset(cx, thumbY),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun ToneSection(
    palette: LibraryPalette,
    state: EqualizerSettings,
    alwaysOnLimiter: Boolean,
    enabled: Boolean,
    onEvent: (EqualizerEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.eq_section_tone),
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
            val bassPercent = state.bassBoost.roundToInt()
            val bassText = stringResource(R.string.eq_percent_value, bassPercent)
            ToneSliderRow(
                palette = palette,
                icon = Icons.Filled.Speaker,
                iconTint = palette.accent,
                title = stringResource(R.string.eq_bass_boost),
                valueText = bassText,
                valueColor = palette.accent,
                value = state.bassBoost,
                min = 0f,
                max = 100f,
                step = 1f,
                enabled = enabled,
                onChange = { onEvent(EqualizerEvent.BassBoostChanged(it)) },
            )
            HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
            val stagePercent = state.soundstageWidth.roundToInt()
            val stageText = stringResource(R.string.eq_percent_value, stagePercent)
            ToneSliderRow(
                palette = palette,
                icon = Icons.Filled.SurroundSound,
                iconTint = palette.accent,
                title = stringResource(R.string.eq_soundstage_width),
                valueText = stageText,
                valueColor = palette.accent,
                value = state.soundstageWidth,
                min = 0f,
                max = 100f,
                step = 1f,
                enabled = enabled,
                onChange = { onEvent(EqualizerEvent.SoundstageChanged(it)) },
            )
            HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
            ToneSliderRow(
                palette = palette,
                icon = Icons.Filled.GraphicEq,
                iconTint = palette.secondaryText,
                title = stringResource(R.string.eq_preamp),
                valueText = EqualizerSettings.formatPreampDb(state.preampDb),
                valueColor = palette.secondaryText,
                value = state.preampDb,
                min = EqualizerSettings.PREAMP_MIN_DB,
                max = EqualizerSettings.PREAMP_MAX_DB,
                step = EqualizerSettings.PREAMP_STEP_DB,
                enabled = enabled,
                onChange = { onEvent(EqualizerEvent.PreampChanged(it)) },
            )
            HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
            LimiterRow(
                palette = palette,
                checked = state.limiterEnabled,
                enabled = enabled,
                onCheckedChange = { onEvent(EqualizerEvent.LimiterChanged(it)) },
            )
            HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
            // Stays usable with the master switch off: that is when it matters.
            LimiterRow(
                palette = palette,
                checked = alwaysOnLimiter,
                enabled = true,
                titleRes = R.string.eq_always_on_limiter,
                descRes = R.string.eq_always_on_limiter_desc,
                onCheckedChange = { onEvent(EqualizerEvent.AlwaysOnLimiterChanged(it)) },
            )
        }
    }
}

@Composable
private fun ToneSliderRow(
    palette: LibraryPalette,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    valueText: String,
    valueColor: Color,
    value: Float,
    min: Float,
    max: Float,
    step: Float,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = valueText,
                color = valueColor,
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
        EqualizerSlider(
            value = value,
            min = min,
            max = max,
            step = step,
            palette = palette,
            label = title,
            valueDescription = valueText,
            enabled = enabled,
            onValueChange = onChange,
        )
    }
}

@Composable
internal fun LimiterRow(
    palette: LibraryPalette,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    @StringRes titleRes: Int = R.string.eq_limiter,
    @StringRes descRes: Int = R.string.eq_limiter_desc,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(titleRes),
                color = palette.primaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 22.sp,
            )
            Text(
                text = stringResource(descRes),
                color = palette.secondaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        EqualizerSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            palette = palette,
            contentDescription = stringResource(titleRes),
        )
    }
}

@Composable
internal fun EqualizerSlider(
    value: Float,
    min: Float,
    max: Float,
    step: Float,
    palette: LibraryPalette,
    label: String,
    valueDescription: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val clamped = value.coerceIn(min, max)
    val fraction = if (max > min) (clamped - min) / (max - min) else 0f
    val thumbRadius = 8.dp
    val trackHeight = 6.dp
    val trackColor = palette.progressTrack
    val accent = palette.accent
    val stepCount = if (step > 0f && max > min) {
        (((max - min) / step).roundToInt() - 1).coerceAtLeast(0)
    } else {
        0
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .semantics {
                contentDescription = label
                stateDescription = valueDescription
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = clamped,
                    range = min..max,
                    steps = stepCount,
                )
                setProgress { target ->
                    if (!enabled) return@setProgress false
                    latestOnValueChange(
                        snapSliderValue(target.coerceIn(min, max), min, max, step),
                    )
                    true
                }
            }
            .pointerInput(min, max, step, enabled) {
                if (!enabled) return@pointerInput
                val thumbPx = thumbRadius.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    fun update(x: Float) {
                        val travel = (this.size.width - thumbPx * 2f).coerceAtLeast(1f)
                        val frac = ((x - thumbPx) / travel).coerceIn(0f, 1f)
                        val raw = min + frac * (max - min)
                        latestOnValueChange(snapSliderValue(raw, min, max, step))
                    }
                    update(down.position.x)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        update(change.position.x)
                        change.consume()
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val r = thumbRadius.toPx()
            val th = trackHeight.toPx()
            val travel = (size.width - 2f * r).coerceAtLeast(1f)
            val thumbX = r + travel * fraction
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, cy - th / 2f),
                size = Size(size.width, th),
                cornerRadius = CornerRadius(th / 2f),
            )
            if (thumbX > 0f) {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(0f, cy - th / 2f),
                    size = Size(thumbX.coerceAtMost(size.width), th),
                    cornerRadius = CornerRadius(th / 2f),
                )
            }
            drawCircle(
                color = accent,
                radius = r,
                center = Offset(thumbX, cy),
            )
        }
    }
}

@StringRes
private fun presetLabelRes(preset: EqPreset): Int = when (preset) {
    EqPreset.FLAT -> R.string.eq_preset_flat
    EqPreset.WARM_STUDIO -> R.string.eq_preset_warm_studio
    EqPreset.BASS_BOOST -> R.string.eq_preset_bass_boost
    EqPreset.VOCAL -> R.string.eq_preset_vocal
    EqPreset.ACOUSTIC -> R.string.eq_preset_acoustic
    EqPreset.ROCK -> R.string.eq_preset_rock
    EqPreset.ELECTRONIC -> R.string.eq_preset_electronic
    EqPreset.JAZZ -> R.string.eq_preset_jazz
    EqPreset.CLASSICAL -> R.string.eq_preset_classical
    EqPreset.LATE_NIGHT -> R.string.eq_preset_late_night
    EqPreset.CUSTOM -> R.string.eq_preset_custom
}

private fun hasBluetoothConnectPermission(context: android.content.Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
