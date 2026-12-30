@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.techpalle.rythm.ui.equalizer

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.DeviceProfile
import com.techpalle.rythm.domain.DeviceProfileCodec
import com.techpalle.rythm.domain.DeviceRecord
import com.techpalle.rythm.domain.IdentityConfidence
import com.techpalle.rythm.domain.OutputAction
import com.techpalle.rythm.domain.OutputCategory
import com.techpalle.rythm.domain.OutputProfileSettings
import com.techpalle.rythm.domain.OutputSnapshot
import com.techpalle.rythm.domain.ProfileResolution
import com.techpalle.rythm.domain.RouteEvidence
import com.techpalle.rythm.domain.batteryFor
import com.techpalle.rythm.domain.isBluetooth
import com.techpalle.rythm.ui.theme.LibraryPalette
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import java.io.BufferedReader
import java.io.InputStreamReader

@Composable
fun OutputDeviceSection(
    palette: LibraryPalette,
    snapshot: OutputSnapshot,
    resolution: ProfileResolution,
    settings: OutputProfileSettings,
    deviceProfileImport: DeviceProfile?,
    onEvent: (EqualizerEvent) -> Unit,
    exportDeviceProfileJson: (DeviceProfile) -> String,
    batteryPermissionGranted: Boolean = true,
    onRequestBattery: () -> Unit = {},
) {
    val context = LocalContext.current
    var showLibrary by remember { mutableStateOf(false) }
    var renameDeviceId by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var exportProfile by remember { mutableStateOf<DeviceProfile?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                BufferedReader(InputStreamReader(input)).readText()
            }
        }.getOrNull().orEmpty()
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "profile.json"
        val profile = DeviceProfileCodec.import(text, name)
        onEvent(EqualizerEvent.ImportDeviceProfilePreview(profile))
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val profile = exportProfile ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(exportDeviceProfileJson(profile).toByteArray())
                }
            }
        }
        exportProfile = null
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CurrentOutputCard(
            palette = palette,
            snapshot = snapshot,
            resolution = resolution,
            settings = settings,
            batteryPermissionGranted = batteryPermissionGranted,
            onRequestBattery = onRequestBattery,
            onEvent = onEvent,
            onOpenLibrary = { showLibrary = !showLibrary },
        )

        if (showLibrary) {
            DeviceLibraryCard(
                palette = palette,
                snapshot = snapshot,
                resolution = resolution,
                settings = settings,
                onEvent = onEvent,
                onRename = { id, current -> renameDeviceId = id; renameText = current },
                onExport = { profile -> exportProfile = profile; exportLauncher.launch("${profile.name}.json") },
                onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            )
        }
    }

    // First-time apply prompt (never silent).
    if (resolution.askRequired && resolution.device != null && resolution.profile != null) {
        val device = resolution.device
        val profile = resolution.profile
        AlertDialog(
            onDismissRequest = { onEvent(EqualizerEvent.DeclineFirstTimeProfile) },
            containerColor = palette.miniFill,
            title = { Text(stringResource(R.string.output_apply_prompt_title), color = palette.primaryText) },
            text = {
                Text(
                    stringResource(R.string.output_apply_prompt_body, device.displayName, profile.name),
                    color = palette.secondaryText,
                )
            },
            confirmButton = {
                TextButton(onClick = { onEvent(EqualizerEvent.ApproveFirstTimeProfile) }) {
                    Text(stringResource(R.string.output_apply_profile), color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(EqualizerEvent.DeclineFirstTimeProfile) }) {
                    Text(stringResource(R.string.output_keep_global), color = palette.secondaryText)
                }
            },
        )
    }

    val importProfile = deviceProfileImport
    if (importProfile != null) {
        AlertDialog(
            onDismissRequest = { onEvent(EqualizerEvent.DismissImportDeviceProfile) },
            containerColor = palette.miniFill,
            title = { Text(stringResource(R.string.output_import_profile_title), color = palette.primaryText) },
            text = {
                Text(
                    stringResource(R.string.output_import_profile_body, importProfile.name, importProfile.source),
                    color = palette.secondaryText,
                )
            },
            confirmButton = {
                TextButton(onClick = { onEvent(EqualizerEvent.ConfirmImportDeviceProfile) }) {
                    Text(stringResource(R.string.si_import_apply), color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(EqualizerEvent.DismissImportDeviceProfile) }) {
                    Text(stringResource(R.string.si_import_cancel), color = palette.secondaryText)
                }
            },
        )
    }

    val renameId = renameDeviceId
    if (renameId != null) {
        AlertDialog(
            onDismissRequest = { renameDeviceId = null },
            containerColor = palette.miniFill,
            title = { Text(stringResource(R.string.output_rename_device), color = palette.primaryText) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.output_device_alias)) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(EqualizerEvent.Output(OutputAction.AliasChanged(renameId, renameText)))
                    renameDeviceId = null
                }) { Text(stringResource(R.string.output_save), color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { renameDeviceId = null }) {
                    Text(stringResource(R.string.si_import_cancel), color = palette.secondaryText)
                }
            },
        )
    }
}

@Composable
private fun CurrentOutputCard(
    palette: LibraryPalette,
    snapshot: OutputSnapshot,
    resolution: ProfileResolution,
    settings: OutputProfileSettings,
    batteryPermissionGranted: Boolean,
    onRequestBattery: () -> Unit,
    onEvent: (EqualizerEvent) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val device = resolution.device
    val primary = snapshot.primary
    val deviceId = device?.id ?: primary?.device?.deviceId
    val displayName = device?.displayName ?: primary?.device?.displayName ?: stringResource(R.string.output_unknown_device)
    val category = device?.categoryOverride ?: device?.category ?: primary?.category ?: OutputCategory.UNKNOWN
    val connected = primary != null
    val battery = snapshot.batteryFor(deviceId)
    val bluetooth = category.isBluetooth
    val routeLabel = when (snapshot.routeEvidence) {
        RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED -> stringResource(R.string.output_route_anticipated)
        RouteEvidence.DETECTED_ROUTE_NOT_VERIFIED -> stringResource(R.string.output_route_not_verified)
        RouteEvidence.NO_OUTPUT -> stringResource(R.string.output_no_device)
    }
    val confidenceLabel = when (resolution.confidence) {
        IdentityConfidence.USER_ASSIGNED -> stringResource(R.string.output_confidence_user)
        IdentityConfidence.NAME_MATCH -> stringResource(R.string.output_confidence_name)
        IdentityConfidence.CATEGORY_ONLY -> stringResource(R.string.output_confidence_category)
        IdentityConfidence.UNKNOWN -> stringResource(R.string.output_confidence_unknown)
    }
    val appliedLabel = when {
        resolution.applied && resolution.profile != null ->
            stringResource(R.string.output_profile_applied, resolution.profile.name)
        else -> stringResource(R.string.output_profile_fallback)
    }
    var showSettings by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(28.dp)
    val cardFill = Brush.verticalGradient(
        colors = listOf(
            lerp(palette.miniFill, palette.accent, 0.09f),
            palette.miniFill,
            palette.miniFill,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardFill)
            .border(1.dp, palette.rowHighlightBorder.copy(alpha = 0.85f), cardShape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Card header: section label + live connection pill.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.output_section_title).uppercase(),
                color = palette.secondaryText,
                fontFamily = SpaceMonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
                modifier = Modifier.weight(1f),
            )
            ConnectionPill(palette = palette, connected = connected)
        }

        // Hero: detailed animated artwork + identity. Artwork shrinks at large font scales.
        val artSize = if (LocalDensity.current.fontScale >= 1.5f) 88.dp else 118.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(artSize), contentAlignment = Alignment.Center) {
                OutputDeviceArtwork(
                    category = category,
                    palette = palette,
                    batteryPercent = battery,
                    powered = connected,
                    modifier = Modifier.size(artSize),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = displayName,
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = outputCategoryIcon(category),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = categoryLabel(category),
                        color = palette.secondaryText,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                when {
                    battery != null -> BatteryRow(
                        palette = palette,
                        percent = battery,
                        label = stringResource(R.string.output_battery_percent, battery),
                    )
                    bluetooth && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !batteryPermissionGranted ->
                        ActionChip(
                            palette = palette,
                            label = stringResource(R.string.output_battery_show),
                            onClick = onRequestBattery,
                            filled = true,
                        )
                    bluetooth -> Text(
                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            stringResource(R.string.output_battery_unavailable)
                        } else {
                            stringResource(R.string.output_battery_android_11)
                        },
                        color = palette.secondaryText,
                        fontFamily = OutfitFamily,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                    else -> Text(
                        text = stringResource(R.string.output_battery_not_reported),
                        color = palette.secondaryText.copy(alpha = 0.8f),
                        fontFamily = OutfitFamily,
                        fontSize = 11.sp,
                    )
                }
            }
        }

        // Applied profile + identity confidence.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.rowHighlightFill)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (resolution.applied && resolution.profile != null) {
                        Icons.Filled.CheckCircle
                    } else {
                        Icons.Filled.Info
                    },
                    contentDescription = null,
                    tint = if (resolution.applied && resolution.profile != null) palette.accent else palette.secondaryText,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = appliedLabel,
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Badge(palette = palette, text = confidenceLabel)
            }
            Text(
                text = routeLabel,
                color = palette.secondaryText,
                fontFamily = SpaceMonoFamily,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
            if (resolution.reason.isNotBlank()) {
                Text(
                    text = resolution.reason,
                    color = palette.secondaryText,
                    fontFamily = OutfitFamily,
                    fontSize = 11.sp,
                )
            }
        }

        // Editing target note.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.accent.copy(alpha = 0.10f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.output_editing_global),
                    color = palette.accent,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
                if (resolution.applied && resolution.profile != null) {
                    Text(
                        text = stringResource(R.string.output_editing_global_active_profile),
                        color = palette.secondaryText,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionChip(
                palette = palette,
                label = stringResource(R.string.output_device_library),
                onClick = onOpenLibrary,
                filled = false,
            )
            if (device != null) {
                ActionChip(
                    palette = palette,
                    label = stringResource(R.string.output_reset_device_profile),
                    onClick = { onEvent(EqualizerEvent.Output(OutputAction.ResetActiveDeviceProfile)) },
                    filled = false,
                    leadingIcon = Icons.Filled.Refresh,
                )
            }
        }

        // Detection settings stay folded so the Equalizer controls come first.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { showSettings = !showSettings }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.output_settings_show),
                color = palette.primaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (showSettings) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(20.dp),
            )
        }

        AnimatedVisibility(visible = showSettings) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.rowHighlightFill.copy(alpha = 0.7f))
                        .padding(horizontal = 12.dp),
                ) {
                    ToggleRow(palette, stringResource(R.string.output_auto_detect), settings.autoDetect) {
                        onEvent(EqualizerEvent.Output(OutputAction.AutoDetectChanged(it)))
                    }
                    ToggleDivider(palette)
                    ToggleRow(palette, stringResource(R.string.output_auto_switch), settings.autoSwitch) {
                        onEvent(EqualizerEvent.Output(OutputAction.AutoSwitchChanged(it)))
                    }
                    ToggleDivider(palette)
                    ToggleRow(palette, stringResource(R.string.output_ask_first), settings.askBeforeFirstApply) {
                        onEvent(EqualizerEvent.Output(OutputAction.AskFirstChanged(it)))
                    }
                    ToggleDivider(palette)
                    ToggleRow(palette, stringResource(R.string.output_restore_last), settings.restoreLastProfile) {
                        onEvent(EqualizerEvent.Output(OutputAction.RestoreLastChanged(it)))
                    }
                }
                Text(
                    text = if (Build.VERSION.SDK_INT >= 29) {
                        stringResource(R.string.output_offload_disabled)
                    } else {
                        stringResource(R.string.output_offload_unknown)
                    },
                    color = palette.secondaryText.copy(alpha = 0.75f),
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontFamily = SpaceMonoFamily,
                )
            }
        }
    }
}

@Composable
private fun ConnectionPill(palette: LibraryPalette, connected: Boolean) {
    val dotColor = if (connected) palette.accent else palette.secondaryText
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(palette.accent.copy(alpha = if (connected) 0.14f else 0.06f))
            .border(1.dp, dotColor.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(dotColor, CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(if (connected) R.string.output_connected else R.string.output_no_device),
            color = dotColor,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun BatteryRow(palette: LibraryPalette, percent: Int, label: String) {
    val levelColor = if (percent <= 20) palette.danger else palette.accent
    Row(verticalAlignment = Alignment.CenterVertically) {
        BatteryGlyph(
            percent = percent,
            color = levelColor,
            trackColor = palette.primaryText.copy(alpha = 0.18f),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = palette.primaryText,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun ToggleDivider(palette: LibraryPalette) {
    HorizontalDivider(thickness = 0.5.dp, color = palette.divider.copy(alpha = 0.5f))
}

@Composable
private fun DeviceLibraryCard(
    palette: LibraryPalette,
    snapshot: OutputSnapshot,
    resolution: ProfileResolution,
    settings: OutputProfileSettings,
    onEvent: (EqualizerEvent) -> Unit,
    onRename: (String, String) -> Unit,
    onExport: (DeviceProfile) -> Unit,
    onImport: () -> Unit,
) {
    val activeDeviceId = resolution.device?.id ?: snapshot.primary?.device?.deviceId
    val activeCategory = resolution.device?.categoryOverride ?: resolution.device?.category ?: snapshot.primary?.category ?: OutputCategory.OTHER
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(palette.miniFill)
            .border(1.dp, palette.rowHighlightBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.output_device_library), color = palette.primaryText, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.output_library_hint), color = palette.secondaryText, fontSize = 12.sp)

        val devices = settings.devices.ifEmpty {
            snapshot.connected.map { state -> DeviceRecord(id = state.device.deviceId, name = state.device.displayName, category = state.category, addressFingerprint = state.device.addressFingerprint) }
        }
        if (devices.isEmpty()) {
            Text(stringResource(R.string.output_no_known_devices), color = palette.secondaryText, fontSize = 13.sp)
        }
        devices.forEach { record ->
            val connected = snapshot.connected.any { it.device.deviceId == record.id }
            DeviceRow(
                palette = palette,
                record = record,
                connected = connected,
                isActive = activeDeviceId == record.id,
                profiles = settings.profiles,
                onEvent = onEvent,
                onRename = onRename,
            )
        }

        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.output_profiles_title), color = palette.primaryText, fontWeight = FontWeight.SemiBold)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionChip(palette, stringResource(R.string.output_import_profile), onClick = onImport)
            ActionChip(palette, stringResource(R.string.output_new_profile)) {
                onEvent(EqualizerEvent.Output(OutputAction.CreateProfile("New profile", activeCategory, resolution.effectiveSettings)))
            }
        }
        settings.profiles.forEach { profile ->
            ProfileRow(palette = palette, profile = profile, activeDeviceId = activeDeviceId, settings = settings, onEvent = onEvent, onExport = onExport)
        }
    }
}

@Composable
private fun DeviceRow(
    palette: LibraryPalette,
    record: DeviceRecord,
    connected: Boolean,
    isActive: Boolean,
    profiles: List<DeviceProfile>,
    onEvent: (EqualizerEvent) -> Unit,
    onRename: (String, String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.rowHighlightFill)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(record.displayName, color = palette.primaryText, fontWeight = FontWeight.Medium)
                Text(
                    "${categoryLabel(record.categoryOverride ?: record.category)} • ${if (connected) stringResource(R.string.output_connected) else stringResource(R.string.output_disconnected)}" +
                        if (isActive) " • ${stringResource(R.string.output_active)}" else "",
                    color = palette.secondaryText,
                    fontSize = 11.sp,
                    fontFamily = SpaceMonoFamily,
                )
            }
            TextButton(onClick = { onRename(record.id, record.alias ?: record.name) }) {
                Text(stringResource(R.string.output_rename), color = palette.accent)
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionChip(palette, if (record.favourite) stringResource(R.string.output_unfavourite) else stringResource(R.string.output_favourite)) {
                onEvent(EqualizerEvent.Output(OutputAction.FavouriteToggled(record.id)))
            }
            ActionChip(palette, stringResource(R.string.output_category_next)) {
                val next = nextCategory(record.categoryOverride ?: record.category)
                onEvent(EqualizerEvent.Output(OutputAction.CategoryOverrideChanged(record.id, next)))
            }
        }
        val assigned = profiles.firstOrNull { it.id == record.assignedProfileId }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.output_assigned_profile, assigned?.name ?: stringResource(R.string.output_none)),
                color = palette.secondaryText,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = {
                val next = nextProfileId(profiles, record.assignedProfileId)
                onEvent(EqualizerEvent.Output(OutputAction.AssignProfile(record.id, next)))
            }) { Text(stringResource(R.string.output_change), color = palette.accent) }
        }
    }
}

@Composable
private fun ProfileRow(
    palette: LibraryPalette,
    profile: DeviceProfile,
    activeDeviceId: String?,
    settings: OutputProfileSettings,
    onEvent: (EqualizerEvent) -> Unit,
    onExport: (DeviceProfile) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.rowHighlightFill)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(profile.name, color = palette.primaryText, fontWeight = FontWeight.Medium)
        Text(
            "${categoryLabel(profile.category)} • ${profile.source}" + if (profile.userCustomised) " • ${stringResource(R.string.output_customised)}" else "",
            color = palette.secondaryText,
            fontSize = 11.sp,
            fontFamily = SpaceMonoFamily,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionChip(palette, stringResource(R.string.output_duplicate)) {
                onEvent(EqualizerEvent.Output(OutputAction.DuplicateProfile(profile.id, "${profile.name} copy")))
            }
            ActionChip(palette, stringResource(R.string.output_export)) { onExport(profile) }
            ActionChip(palette, stringResource(R.string.output_delete)) {
                onEvent(EqualizerEvent.Output(OutputAction.DeleteProfile(profile.id)))
            }
        }
        if (activeDeviceId != null) {
            ActionChip(palette, stringResource(R.string.output_assign_to_active)) {
                onEvent(EqualizerEvent.Output(OutputAction.AssignProfile(activeDeviceId, profile.id)))
            }
        }
    }
}

@Composable
private fun ToggleRow(palette: LibraryPalette, label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = palette.primaryText,
            modifier = Modifier.weight(1f),
            fontFamily = OutfitFamily,
            fontSize = 14.sp,
        )
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(checkedTrackColor = palette.accent, checkedThumbColor = palette.onAccent),
        )
    }
}

@Composable
private fun Badge(palette: LibraryPalette, text: String) {
    Text(
        text = text,
        color = palette.accent,
        fontSize = 10.sp,
        fontFamily = SpaceMonoFamily,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(palette.accent.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun ActionChip(
    palette: LibraryPalette,
    label: String,
    filled: Boolean = false,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (filled) palette.accent else palette.rowHighlightFill)
            .border(
                1.dp,
                if (filled) Color.Transparent else palette.rowHighlightBorder.copy(alpha = 0.8f),
                RoundedCornerShape(999.dp),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (filled) palette.onAccent else palette.accent,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            color = if (filled) palette.onAccent else palette.accent,
            fontSize = 12.sp,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun categoryLabel(category: OutputCategory): String = when (category) {
    OutputCategory.BUILTIN_SPEAKER -> stringResource(R.string.output_cat_speaker)
    OutputCategory.WIRED_HEADPHONES -> stringResource(R.string.output_cat_wired)
    OutputCategory.BLUETOOTH_A2DP, OutputCategory.BLUETOOTH_LE_AUDIO -> stringResource(R.string.output_cat_bluetooth)
    OutputCategory.USB_HEADSET -> stringResource(R.string.output_cat_usb_headset)
    OutputCategory.USB_DAC -> stringResource(R.string.output_cat_usb_dac)
    OutputCategory.LINE_HDMI_DOCK_CAR -> stringResource(R.string.output_cat_line)
    OutputCategory.HEARING_AID -> stringResource(R.string.output_cat_hearing_aid)
    OutputCategory.OTHER, OutputCategory.UNKNOWN -> stringResource(R.string.output_cat_other)
}

private fun nextCategory(current: OutputCategory): OutputCategory {
    val values = OutputCategory.entries
    return values[(values.indexOf(current) + 1) % values.size]
}

private fun nextProfileId(profiles: List<DeviceProfile>, current: String?): String? {
    if (profiles.isEmpty()) return null
    if (current == null) return profiles.first().id
    val idx = profiles.indexOfFirst { it.id == current }
    if (idx == -1 || idx == profiles.lastIndex) return null
    return profiles[idx + 1].id
}

/** Category icon for the hero card. */
private fun outputCategoryIcon(category: OutputCategory): ImageVector = when (category) {
    OutputCategory.BUILTIN_SPEAKER -> Icons.Filled.Speaker
    OutputCategory.WIRED_HEADPHONES -> Icons.Filled.Headphones
    OutputCategory.BLUETOOTH_A2DP, OutputCategory.BLUETOOTH_LE_AUDIO -> Icons.Filled.SettingsInputAntenna
    OutputCategory.USB_HEADSET -> Icons.Filled.SurroundSound
    OutputCategory.USB_DAC -> Icons.Filled.Usb
    OutputCategory.LINE_HDMI_DOCK_CAR -> Icons.Filled.DirectionsCar
    OutputCategory.HEARING_AID -> Icons.Filled.Hearing
    OutputCategory.OTHER -> Icons.Filled.GraphicEq
    OutputCategory.UNKNOWN -> Icons.Filled.HelpOutline
}

/** Small horizontal battery glyph drawn with boxes; no icon set dependency. */
@Composable
private fun BatteryGlyph(
    percent: Int,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val fraction = (percent.coerceIn(0, 100) / 100f).coerceAtLeast(0.08f)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(width = 16.dp, height = 9.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .background(trackColor)
                .padding(1.5.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(width = (13.dp * fraction), height = 6.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(color),
            )
        }
        Spacer(Modifier.width(1.5.dp))
        Box(
            modifier = Modifier
                .size(width = 1.5.dp, height = 4.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(trackColor),
        )
    }
}
