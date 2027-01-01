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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.DeviceProfile
import com.techpalle.rythm.domain.DeviceRecord
import com.techpalle.rythm.domain.EqPreset
import com.techpalle.rythm.domain.OutputAction
import com.techpalle.rythm.domain.OutputCategory
import com.techpalle.rythm.domain.OutputProfileResolver
import com.techpalle.rythm.domain.OutputProfileSettings
import com.techpalle.rythm.domain.OutputSnapshot
import com.techpalle.rythm.domain.ProfileMatch
import com.techpalle.rythm.domain.ProfileResolution
import com.techpalle.rythm.domain.RouteEvidence
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.domain.batteryFor
import com.techpalle.rythm.domain.isBluetooth
import com.techpalle.rythm.ui.components.StitchBottomSheet
import com.techpalle.rythm.ui.theme.LibraryPalette
import com.techpalle.rythm.ui.theme.LocalRythmAppTheme
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily

@Composable
fun OutputDeviceSection(
    palette: LibraryPalette,
    snapshot: OutputSnapshot,
    resolution: ProfileResolution,
    settings: OutputProfileSettings,
    deviceProfileImport: DeviceProfile?,
    onEvent: (EqualizerEvent) -> Unit,
    exportDeviceProfileJson: (DeviceProfile) -> String,
    currentState: SoundIntelligenceSettings = SoundIntelligenceSettings.DEFAULT,
    onImportClick: () -> Unit = {},
    batteryPermissionGranted: Boolean = true,
    batteryPermissionDenied: Boolean = false,
    onRequestBattery: () -> Unit = {},
) {
    val context = LocalContext.current
    var showDevicesSheet by remember { mutableStateOf(false) }
    var showNewProfileSheet by remember { mutableStateOf(false) }
    var assignDeviceId by remember { mutableStateOf<String?>(null) }
    var renameDeviceId by remember { mutableStateOf<String?>(null) }
    var renameDeviceText by remember { mutableStateOf("") }
    var renameProfileId by remember { mutableStateOf<String?>(null) }
    var renameProfileText by remember { mutableStateOf("") }
    var confirmResetDevice by remember { mutableStateOf<DeviceRecord?>(null) }
    var confirmForgetDevice by remember { mutableStateOf<DeviceRecord?>(null) }
    var confirmDeleteProfile by remember { mutableStateOf<DeviceProfile?>(null) }
    var exportProfile by remember { mutableStateOf<DeviceProfile?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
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

    val primaryId = snapshot.primary?.device?.deviceId
    val activeDeviceId = resolution.device?.id ?: primaryId
    val activeDeviceName = settings.devices.firstOrNull { it.id == activeDeviceId }?.displayName
        ?: snapshot.primary?.device?.displayName

    CurrentOutputCard(
        palette = palette,
        snapshot = snapshot,
        resolution = resolution,
        settings = settings,
        batteryPermissionGranted = batteryPermissionGranted,
        batteryPermissionDenied = batteryPermissionDenied,
        onRequestBattery = onRequestBattery,
        onEvent = onEvent,
        onOpenDevices = { showDevicesSheet = true },
        onNewProfile = { showNewProfileSheet = true },
        onImport = onImportClick,
        onAssign = {
            if (activeDeviceId != null) assignDeviceId = activeDeviceId else showDevicesSheet = true
        },
        onReset = {
            val record = resolution.device ?: settings.devices.firstOrNull { it.id == activeDeviceId }
            if (record != null) confirmResetDevice = record
        },
    )

    if (showDevicesSheet) {
        AudioDevicesSheet(
            palette = palette,
            snapshot = snapshot,
            resolution = resolution,
            settings = settings,
            onEvent = onEvent,
            onClose = { showDevicesSheet = false },
            onAssign = { deviceId -> assignDeviceId = deviceId },
            onRenameDevice = { record ->
                renameDeviceId = record.id
                renameDeviceText = record.alias ?: record.name
            },
            onForget = { record -> confirmForgetDevice = record },
            onRenameProfile = { profile ->
                renameProfileId = profile.id
                renameProfileText = profile.name
            },
            onDeleteProfile = { profile -> confirmDeleteProfile = profile },
            onExportProfile = { profile ->
                exportProfile = profile
                exportLauncher.launch("${profile.name}.json")
            },
        )
    }

    if (showNewProfileSheet) {
        NewProfileSheet(
            palette = palette,
            state = currentState,
            activeDeviceId = activeDeviceId,
            activeDeviceName = activeDeviceName,
            activeCategory = resolution.device?.categoryOverride
                ?: resolution.device?.category
                ?: snapshot.primary?.category
                ?: OutputCategory.OTHER,
            onDismiss = { showNewProfileSheet = false },
            onCreate = { name, profileSettings, autoAssign ->
                onEvent(
                    EqualizerEvent.Output(
                        OutputAction.CreateProfile(
                            name = name,
                            category = resolution.device?.categoryOverride
                                ?: snapshot.primary?.category
                                ?: OutputCategory.OTHER,
                            settings = profileSettings,
                            source = "Rythm",
                            autoAssignDeviceId = if (autoAssign) activeDeviceId else null,
                        ),
                    ),
                )
                showNewProfileSheet = false
            },
        )
    }

    val assignId = assignDeviceId
    if (assignId != null) {
        val record = settings.devices.firstOrNull { it.id == assignId }
            ?: snapshot.connected.firstOrNull { it.device.deviceId == assignId }?.let {
                DeviceRecord(
                    id = it.device.deviceId,
                    name = it.device.displayName,
                    category = it.category,
                    addressFingerprint = it.device.addressFingerprint,
                )
            }
        AssignProfileSheet(
            palette = palette,
            deviceId = assignId,
            deviceName = record?.displayName ?: stringResource(R.string.output_unknown_device),
            category = record?.categoryOverride ?: record?.category
                ?: snapshot.primary?.category
                ?: OutputCategory.OTHER,
            isActiveOutput = assignId == primaryId,
            settings = settings,
            onDismiss = { assignDeviceId = null },
            onCreateNewProfile = {
                assignDeviceId = null
                showNewProfileSheet = true
            },
            onEvent = onEvent,
        )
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
                    value = renameDeviceText,
                    onValueChange = { renameDeviceText = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.output_device_alias)) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(EqualizerEvent.Output(OutputAction.AliasChanged(renameId, renameDeviceText)))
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

    val renamingProfileId = renameProfileId
    if (renamingProfileId != null) {
        AlertDialog(
            onDismissRequest = { renameProfileId = null },
            containerColor = palette.miniFill,
            title = { Text(stringResource(R.string.output_rename_profile_title), color = palette.primaryText) },
            text = {
                OutlinedTextField(
                    value = renameProfileText,
                    onValueChange = { renameProfileText = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.output_profile_name)) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(EqualizerEvent.Output(OutputAction.RenameProfile(renamingProfileId, renameProfileText)))
                    renameProfileId = null
                }) { Text(stringResource(R.string.output_save), color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { renameProfileId = null }) {
                    Text(stringResource(R.string.si_import_cancel), color = palette.secondaryText)
                }
            },
        )
    }

    confirmResetDevice?.let { record ->
        ConfirmDialog(
            palette = palette,
            title = stringResource(R.string.output_reset_device_title),
            body = stringResource(R.string.output_reset_device_body, record.displayName),
            confirmLabel = stringResource(R.string.output_reset_device_profile),
            onDismiss = { confirmResetDevice = null },
            onConfirm = {
                onEvent(EqualizerEvent.Output(OutputAction.ResetDeviceProfile(record.id)))
                confirmResetDevice = null
            },
        )
    }

    confirmForgetDevice?.let { record ->
        ConfirmDialog(
            palette = palette,
            title = stringResource(R.string.output_forget_title),
            body = stringResource(R.string.output_forget_body, record.displayName),
            confirmLabel = stringResource(R.string.output_forget),
            onDismiss = { confirmForgetDevice = null },
            onConfirm = {
                onEvent(EqualizerEvent.Output(OutputAction.ForgetDevice(record.id)))
                confirmForgetDevice = null
            },
        )
    }

    confirmDeleteProfile?.let { profile ->
        ConfirmDialog(
            palette = palette,
            title = stringResource(R.string.output_delete_profile_title),
            body = stringResource(R.string.output_delete_profile_body, profile.name),
            confirmLabel = stringResource(R.string.output_delete),
            onDismiss = { confirmDeleteProfile = null },
            onConfirm = {
                onEvent(EqualizerEvent.Output(OutputAction.DeleteProfile(profile.id)))
                confirmDeleteProfile = null
            },
        )
    }
}

@Composable
private fun ConfirmDialog(
    palette: LibraryPalette,
    title: String,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.miniFill,
        title = { Text(title, color = palette.primaryText) },
        text = { Text(body, color = palette.secondaryText) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = palette.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.si_import_cancel), color = palette.secondaryText)
            }
        },
    )
}

@Composable
private fun CurrentOutputCard(
    palette: LibraryPalette,
    snapshot: OutputSnapshot,
    resolution: ProfileResolution,
    settings: OutputProfileSettings,
    batteryPermissionGranted: Boolean,
    batteryPermissionDenied: Boolean,
    onRequestBattery: () -> Unit,
    onEvent: (EqualizerEvent) -> Unit,
    onOpenDevices: () -> Unit,
    onNewProfile: () -> Unit,
    onImport: () -> Unit,
    onAssign: () -> Unit,
    onReset: () -> Unit,
) {
    val primary = snapshot.primary
    val primaryId = primary?.device?.deviceId
    val device = resolution.device ?: settings.devices.firstOrNull { it.id == primaryId }
    val deviceId = device?.id ?: primaryId
    val displayName = device?.displayName ?: primary?.device?.displayName
        ?: stringResource(R.string.output_unknown_device)
    val category = device?.categoryOverride ?: device?.category ?: primary?.category ?: OutputCategory.UNKNOWN
    val connected = primary != null
    val battery = snapshot.batteryFor(deviceId)
    val bluetooth = category.isBluetooth
    val routeLabel = when (snapshot.routeEvidence) {
        RouteEvidence.ANTICIPATED_ROUTE_NOT_VERIFIED -> stringResource(R.string.output_route_anticipated)
        RouteEvidence.DETECTED_ROUTE_NOT_VERIFIED -> stringResource(R.string.output_route_not_verified)
        RouteEvidence.NO_OUTPUT -> stringResource(R.string.output_no_device)
    }
    // Honest match status: never a fixed "Fallback · Name match".
    val statusLabel = when {
        resolution.askRequired && resolution.profile != null ->
            stringResource(R.string.output_status_ask, resolution.profile.name)
        resolution.reason == "auto_switch_off" -> stringResource(R.string.output_status_auto_switch_off)
        resolution.reason == "no_connected_output" -> stringResource(R.string.output_status_no_output)
        resolution.applied && resolution.profile != null && resolution.match == ProfileMatch.EXACT_DEVICE ->
            stringResource(R.string.output_status_exact, resolution.profile.name)
        resolution.applied && resolution.profile != null && resolution.match == ProfileMatch.CATEGORY ->
            stringResource(
                R.string.output_status_category,
                categoryLabel(category),
                resolution.profile.name,
            )
        resolution.match == ProfileMatch.GLOBAL -> stringResource(R.string.output_status_global)
        else -> stringResource(R.string.output_status_no_output)
    }
    var showSettings by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(24.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.miniFill)
            .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), cardShape),
    ) {
        // Card header: section label + live connection pill.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.output_section_title).uppercase(),
                color = palette.secondaryText,
                fontFamily = SpaceMonoFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 11.sp,
                letterSpacing = 0.55.sp,
                modifier = Modifier.weight(1f),
            )
            ConnectionPill(palette = palette, connected = connected)
        }

        // Hero: artwork + identity. Artwork shrinks at large font scales.
        val artSize = if (LocalDensity.current.fontScale >= 1.5f) 88.dp else 104.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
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
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = displayName,
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = outputCategoryIcon(category),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = categoryLabel(category),
                        color = palette.secondaryText,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        letterSpacing = 0.1.sp,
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
                    bluetooth && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !batteryPermissionGranted &&
                        batteryPermissionDenied -> Text(
                            text = stringResource(R.string.output_battery_permission_denied),
                            color = palette.secondaryText.copy(alpha = 0.8f),
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.25.sp,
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
                        color = palette.secondaryText.copy(alpha = 0.8f),
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        letterSpacing = 0.25.sp,
                    )
                    else -> Text(
                        text = stringResource(R.string.output_battery_not_reported),
                        color = palette.secondaryText.copy(alpha = 0.8f),
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        letterSpacing = 0.25.sp,
                    )
                }
            }
        }

        // Active EQ scope banner: shows the real match status.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(palette.accent.copy(alpha = 0.10f))
                .border(1.dp, palette.accent.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(16.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.output_editing_global),
                    color = palette.accent,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.25.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusLabel,
                    color = palette.secondaryText,
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.25.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(palette.progressTrack.copy(alpha = 0.8f))
                        .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), CircleShape)
                        .clickable(
                            enabled = device != null,
                            role = Role.Button,
                            onClick = onReset,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.output_reset_device_profile),
                        tint = if (device != null) palette.secondaryText else palette.secondaryText.copy(alpha = 0.4f),
                        modifier = Modifier.size(14.dp),
                    )
                }
                ActionChip(
                    palette = palette,
                    label = stringResource(R.string.output_assign),
                    onClick = onAssign,
                    filled = false,
                )
            }
        }

        // Quick actions: Devices opens the sheet; New profile opens the sheet;
        // Import is the single Import for both Graphic and Parametric modes.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            QuickActionPill(
                label = stringResource(R.string.output_devices_button),
                icon = Icons.Filled.Devices,
                palette = palette,
                highlight = true,
                onClick = onOpenDevices,
                modifier = Modifier.weight(1f),
            )
            QuickActionPill(
                label = stringResource(R.string.output_new_profile),
                icon = Icons.Filled.Add,
                palette = palette,
                highlight = false,
                onClick = onNewProfile,
                modifier = Modifier.weight(1f),
            )
            QuickActionPill(
                label = stringResource(R.string.output_import_button),
                icon = Icons.Filled.FileUpload,
                palette = palette,
                highlight = false,
                onClick = onImport,
                modifier = Modifier.weight(1f),
            )
        }

        // Detection settings stay folded so the Equalizer controls come first.
        HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.5f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { showSettings = !showSettings }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.output_settings_show),
                color = palette.primaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.25.sp,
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.progressTrack.copy(alpha = 0.3f)),
            ) {
                HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
                ToggleRow(palette, stringResource(R.string.output_auto_switch), settings.autoSwitch) {
                    onEvent(EqualizerEvent.Output(OutputAction.AutoSwitchChanged(it)))
                }
                HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
                ToggleRow(palette, stringResource(R.string.output_ask_first), settings.askBeforeFirstApply) {
                    onEvent(EqualizerEvent.Output(OutputAction.AskFirstChanged(it)))
                }
                HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = palette.secondaryText,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = routeLabel,
                        color = palette.secondaryText,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.25.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    palette: LibraryPalette,
    highlight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (highlight) palette.primaryText else palette.secondaryText
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(palette.progressTrack)
            .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlight) palette.accent else palette.secondaryText,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = contentColor,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ConnectionPill(palette: LibraryPalette, connected: Boolean) {
    val dotColor = if (connected) palette.accent else palette.secondaryText
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(palette.accent.copy(alpha = if (connected) 0.15f else 0.06f))
            .border(1.dp, dotColor.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(dotColor, CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(if (connected) R.string.output_connected else R.string.output_no_device),
            color = dotColor,
            fontFamily = SpaceMonoFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.25.sp,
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
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
        )
    }
}

@Composable
private fun ToggleDivider(palette: LibraryPalette) {
    HorizontalDivider(thickness = 1.dp, color = palette.glassBorder.copy(alpha = 0.4f))
}

@Composable
private fun ToggleRow(palette: LibraryPalette, label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            label,
            color = palette.primaryText,
            modifier = Modifier.weight(1f),
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
        )
        OptionSwitch(
            checked = checked,
            onCheckedChange = onChecked,
            palette = palette,
            contentDescription = label,
        )
    }
}

@Composable
private fun ActionChip(
    palette: LibraryPalette,
    label: String,
    filled: Boolean = false,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val background = when {
        !enabled -> palette.progressTrack.copy(alpha = 0.5f)
        filled -> palette.accent
        else -> palette.progressTrack
    }
    val content = when {
        !enabled -> palette.secondaryText.copy(alpha = 0.5f)
        filled -> palette.onAccent
        else -> palette.primaryText
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .border(
                1.dp,
                if (filled && enabled) Color.Transparent else palette.glassBorder.copy(alpha = 0.7f),
                CircleShape,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (filled && enabled) palette.onAccent else palette.accent,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = content,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

private val SheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
private val SheetCardShape = RoundedCornerShape(24.dp)

/** Sheet container matching the Stitch bottom sheets (24dp top radius, 20/24 padding, 16dp gaps). */
@Composable
private fun EqualizerSheet(
    palette: LibraryPalette,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalRythmAppTheme.current.dark
    StitchBottomSheet(
        onDismiss = onDismiss,
        shape = SheetShape,
        topBorderColor = palette.glassBorder,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        dragHandleColor = palette.glassBorder.copy(alpha = 0.7f),
        scrimColor = if (dark) palette.background.copy(alpha = 0.65f) else Color.Black.copy(alpha = 0.32f),
        content = content,
    )
}

@Composable
private fun SheetSectionLabel(palette: LibraryPalette, text: String) {
    Text(
        text = text,
        color = palette.secondaryText,
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun SheetPillButton(
    palette: LibraryPalette,
    label: String,
    primary: Boolean = false,
    labelLarge: Boolean = primary,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    verticalPadding: Dp = 8.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val background = when {
        !enabled -> palette.progressTrack.copy(alpha = 0.5f)
        primary -> palette.accent
        else -> palette.progressTrack
    }
    val content = when {
        !enabled -> palette.secondaryText.copy(alpha = 0.5f)
        primary -> palette.onAccent
        else -> palette.primaryText
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .border(
                1.dp,
                if (primary) Color.Transparent else palette.glassBorder.copy(alpha = 0.7f),
                CircleShape,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (primary) content else palette.accent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = content,
            fontFamily = OutfitFamily,
            fontWeight = if (labelLarge) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = if (labelLarge) 14.sp else 12.sp,
            lineHeight = if (labelLarge) 18.sp else 16.sp,
            letterSpacing = 0.25.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SheetHeader(
    palette: LibraryPalette,
    title: String,
    subtitle: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                color = palette.primaryText,
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                letterSpacing = (-0.25).sp,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = subtitle,
                color = palette.secondaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(palette.progressTrack, CircleShape)
                .border(1.dp, palette.glassBorder, CircleShape)
                .clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.si_import_cancel),
                tint = palette.secondaryText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NewProfileSheet(
    palette: LibraryPalette,
    state: SoundIntelligenceSettings,
    activeDeviceId: String?,
    activeDeviceName: String?,
    activeCategory: OutputCategory,
    onDismiss: () -> Unit,
    onCreate: (name: String, settings: SoundIntelligenceSettings, autoAssign: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var startChoice by remember { mutableStateOf(0) }
    var autoAssign by remember { mutableStateOf(activeDeviceId != null) }
    val fallbackName = stringResource(R.string.output_new_profile)
    val starts = listOf(
        stringResource(R.string.output_start_current) to null,
        stringResource(R.string.output_start_flat) to EqPreset.FLAT,
        stringResource(R.string.output_start_warm) to EqPreset.WARM_STUDIO,
        stringResource(R.string.output_start_bass) to EqPreset.BASS_BOOST,
    )
    fun startingSettings(): SoundIntelligenceSettings {
        val preset = starts[startChoice].second ?: return state.normalized()
        return state.withGraphic { g ->
            if (preset == EqPreset.FLAT) {
                com.techpalle.rythm.domain.EqualizerSettings(
                    enabled = g.enabled,
                    limiterEnabled = g.limiterEnabled,
                ).selectPreset(EqPreset.FLAT)
            } else {
                g.selectPreset(preset)
            }
        }
    }
    EqualizerSheet(palette, onDismiss) {
        SheetHeader(
            palette = palette,
            title = stringResource(R.string.output_new_profile_title),
            subtitle = stringResource(R.string.output_new_profile_subtitle),
            onClose = onDismiss,
        )
        // Profile name: label above a rounded-xl input.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SheetSectionLabel(palette, stringResource(R.string.output_profile_name))
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    letterSpacing = 0.1.sp,
                ),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SheetCardShape)
                            .background(palette.progressTrack)
                            .border(1.dp, palette.glassBorder, SheetCardShape)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        if (name.isEmpty()) {
                            Text(
                                text = stringResource(R.string.output_profile_name_hint),
                                color = palette.secondaryText.copy(alpha = 0.6f),
                                fontFamily = OutfitFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                letterSpacing = 0.1.sp,
                            )
                        }
                        inner()
                    }
                },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SheetSectionLabel(palette, stringResource(R.string.output_start_from))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                starts.forEachIndexed { index, (label, _) ->
                    val selected = startChoice == index
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) palette.accent else palette.progressTrack)
                            .border(
                                1.dp,
                                if (selected) palette.accent else palette.glassBorder.copy(alpha = 0.7f),
                                CircleShape,
                            )
                            .clickable(role = Role.RadioButton) { startChoice = index }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (selected) palette.onAccent else palette.secondaryText,
                            fontFamily = OutfitFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.25.sp,
                        )
                    }
                }
            }
        }
        // Auto-assign card.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SheetCardShape)
                .background(palette.progressTrack)
                .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), SheetCardShape)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.output_auto_assign_active),
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                )
                Text(
                    text = if (activeDeviceName != null) {
                        stringResource(R.string.output_auto_assign_subtitle, activeDeviceName)
                    } else {
                        stringResource(R.string.output_no_active_device)
                    },
                    color = palette.secondaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.25.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OptionSwitch(
                checked = autoAssign && activeDeviceId != null,
                onCheckedChange = { if (activeDeviceId != null) autoAssign = it },
                enabled = activeDeviceId != null,
                palette = palette,
                contentDescription = stringResource(R.string.output_auto_assign_active),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetPillButton(
                palette = palette,
                label = stringResource(R.string.si_import_cancel),
                labelLarge = true,
                verticalPadding = 16.dp,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            SheetPillButton(
                palette = palette,
                label = stringResource(R.string.output_save_profile),
                primary = true,
                verticalPadding = 16.dp,
                onClick = {
                    val profileName = name.trim().ifBlank { fallbackName }
                    onCreate(profileName, startingSettings(), autoAssign && activeDeviceId != null)
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AudioDevicesSheet(
    palette: LibraryPalette,
    snapshot: OutputSnapshot,
    resolution: ProfileResolution,
    settings: OutputProfileSettings,
    onEvent: (EqualizerEvent) -> Unit,
    onClose: () -> Unit,
    onAssign: (String) -> Unit,
    onRenameDevice: (DeviceRecord) -> Unit,
    onForget: (DeviceRecord) -> Unit,
    onRenameProfile: (DeviceProfile) -> Unit,
    onDeleteProfile: (DeviceProfile) -> Unit,
    onExportProfile: (DeviceProfile) -> Unit,
) {
    val activeId = resolution.device?.id ?: snapshot.primary?.device?.deviceId
    val connectedIds = snapshot.connected.map { it.device.deviceId }.toSet()
    val savedDevices = settings.devices.filterNot { it.id in connectedIds }
    EqualizerSheet(palette, onClose) {
        SheetHeader(
            palette = palette,
            title = stringResource(R.string.output_devices_title),
            subtitle = stringResource(R.string.output_devices_subtitle),
            onClose = onClose,
        )
        // Connected now.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SheetSectionLabel(palette, stringResource(R.string.output_connected_now))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SheetCardShape)
                    .background(palette.progressTrack)
                    .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), SheetCardShape),
            ) {
                if (snapshot.connected.isEmpty()) {
                    Text(
                        text = stringResource(R.string.output_connected_now_empty),
                        color = palette.secondaryText,
                        fontFamily = OutfitFamily,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                snapshot.connected.forEachIndexed { index, state ->
                    val record = settings.devices.firstOrNull { it.id == state.device.deviceId }
                    val category = record?.categoryOverride ?: record?.category ?: state.category
                    if (index > 0) ToggleDivider(palette)
                    ConnectedDeviceRow(
                        palette = palette,
                        name = record?.displayName ?: state.device.displayName,
                        category = category,
                        profileName = deviceAssignedProfileName(settings, record, category),
                        isActive = state.device.deviceId == activeId,
                        hasRecord = record != null,
                        onAssign = { onAssign(state.device.deviceId) },
                        onRename = { record?.let(onRenameDevice) },
                        onForget = { record?.let(onForget) },
                    )
                }
            }
        }
        // Saved devices.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SheetSectionLabel(palette, stringResource(R.string.output_saved_devices))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SheetCardShape)
                    .background(palette.progressTrack)
                    .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), SheetCardShape),
            ) {
                if (savedDevices.isEmpty()) {
                    Text(
                        text = stringResource(R.string.output_no_saved_devices),
                        color = palette.secondaryText,
                        fontFamily = OutfitFamily,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                savedDevices.forEachIndexed { index, record ->
                    val category = record.categoryOverride ?: record.category
                    if (index > 0) ToggleDivider(palette)
                    SavedDeviceRow(
                        palette = palette,
                        name = record.displayName,
                        category = category,
                        profileName = deviceAssignedProfileName(settings, record, category),
                        favourite = record.favourite,
                        onAssign = { onAssign(record.id) },
                        onFavourite = {
                            onEvent(EqualizerEvent.Output(OutputAction.FavouriteToggled(record.id)))
                        },
                        onRename = { onRenameDevice(record) },
                        onForget = { onForget(record) },
                    )
                }
            }
        }
        // Profile library keeps rename / duplicate / export / delete reachable.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SheetSectionLabel(palette, stringResource(R.string.output_profile_library))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SheetCardShape)
                    .background(palette.progressTrack)
                    .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), SheetCardShape),
            ) {
                if (settings.profiles.isEmpty()) {
                    Text(
                        text = stringResource(R.string.output_no_profiles_yet),
                        color = palette.secondaryText,
                        fontFamily = OutfitFamily,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                settings.profiles.forEachIndexed { index, profile ->
                    if (index > 0) ToggleDivider(palette)
                    ProfileLibraryRow(
                        palette = palette,
                        profile = profile,
                        canAssign = activeId != null,
                        onAssign = { activeId?.let(onAssign) },
                        onRename = { onRenameProfile(profile) },
                        onDuplicate = {
                            onEvent(
                                EqualizerEvent.Output(
                                    OutputAction.DuplicateProfile(profile.id, "${profile.name} copy"),
                                ),
                            )
                        },
                        onDelete = { onDeleteProfile(profile) },
                        onExport = { onExportProfile(profile) },
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetPillButton(
                palette = palette,
                label = stringResource(R.string.output_scan_outputs),
                leadingIcon = Icons.Filled.Refresh,
                verticalPadding = 8.dp,
                onClick = { onEvent(EqualizerEvent.RefreshOutput) },
                modifier = Modifier.weight(1f),
            )
            SheetPillButton(
                palette = palette,
                label = stringResource(R.string.output_done),
                primary = true,
                verticalPadding = 8.dp,
                onClick = onClose,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Exact profile name when one is assigned, else the category profile, else Global EQ. */
@Composable
private fun deviceAssignedProfileName(
    settings: OutputProfileSettings,
    record: DeviceRecord?,
    category: OutputCategory,
): String {
    val exact = record?.assignedProfileId?.let { id -> settings.profiles.firstOrNull { it.id == id } }
    if (exact != null) return exact.name
    val categoryProfile = OutputProfileResolver.categoryProfileIdFor(settings, category)
        ?.let { id -> settings.profiles.firstOrNull { it.id == id } }
    if (categoryProfile != null) return categoryProfile.name
    return stringResource(R.string.output_global_eq)
}

@Composable
private fun DeviceAvatar(
    palette: LibraryPalette,
    category: OutputCategory,
    size: Dp,
    active: Boolean,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.miniFill, CircleShape)
            .border(
                1.dp,
                if (active) palette.accent.copy(alpha = 0.35f) else palette.glassBorder.copy(alpha = 0.6f),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = outputCategoryIcon(category),
            contentDescription = null,
            tint = if (active) palette.accent else palette.secondaryText,
            modifier = Modifier.size(size * 0.45f),
        )
    }
}

@Composable
private fun ConnectedDeviceRow(
    palette: LibraryPalette,
    name: String,
    category: OutputCategory,
    profileName: String,
    isActive: Boolean,
    hasRecord: Boolean,
    onAssign: () -> Unit,
    onRename: () -> Unit,
    onForget: () -> Unit,
) {
    val profilePrefix = stringResource(R.string.output_profile_prefix, profileName)
    val subtitle = if (isActive) {
        "${stringResource(R.string.output_active)} · $profilePrefix"
    } else {
        "${categoryLabel(category)} · $profilePrefix"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isActive) palette.accent.copy(alpha = 0.10f) else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DeviceAvatar(palette = palette, category = category, size = 40.dp, active = isActive)
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = palette.secondaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.25.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isActive) {
            Text(
                text = stringResource(R.string.output_active),
                color = palette.accent,
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.25.sp,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.miniFill)
                    .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
            if (hasRecord) DeviceActionsMenu(palette, onRename, onForget)
        } else {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.miniFill, CircleShape)
                    .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), CircleShape)
                    .clickable(role = Role.Button, onClick = onAssign)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.output_assign),
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.25.sp,
                    maxLines = 1,
                )
            }
            if (hasRecord) DeviceActionsMenu(palette, onRename, onForget)
        }
    }
}

@Composable
private fun SavedDeviceRow(
    palette: LibraryPalette,
    name: String,
    category: OutputCategory,
    profileName: String,
    favourite: Boolean,
    onAssign: () -> Unit,
    onFavourite: () -> Unit,
    onRename: () -> Unit,
    onForget: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onAssign)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DeviceAvatar(palette = palette, category = category, size = 36.dp, active = false)
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${stringResource(R.string.output_disconnected)} · $profileName",
                    color = palette.secondaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.25.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onFavourite),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (favourite) Icons.Filled.Star else Icons.Filled.StarBorder,
                contentDescription = stringResource(
                    if (favourite) R.string.output_unfavourite else R.string.output_favourite,
                ),
                tint = if (favourite) palette.accent else palette.secondaryText,
                modifier = Modifier.size(18.dp),
            )
        }
        DeviceActionsMenu(palette, onRename, onForget)
    }
}

@Composable
private fun DeviceActionsMenu(palette: LibraryPalette, onRename: () -> Unit, onForget: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) { open = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.output_device_actions),
                tint = palette.secondaryText,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = palette.progressTrack,
        ) {
            ProfileMenuItem(palette, stringResource(R.string.output_rename)) {
                open = false
                onRename()
            }
            ProfileMenuItem(palette, stringResource(R.string.output_forget)) {
                open = false
                onForget()
            }
        }
    }
}

@Composable
private fun ProfileLibraryRow(
    palette: LibraryPalette,
    profile: DeviceProfile,
    canAssign: Boolean,
    onAssign: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = profile.name,
                color = palette.primaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${categoryLabel(profile.category)} · ${profile.source}" +
                    if (profile.userCustomised) " · ${stringResource(R.string.output_customised)}" else "",
                color = palette.secondaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.25.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { open = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.output_profile_actions),
                    tint = palette.secondaryText,
                    modifier = Modifier.size(18.dp),
                )
            }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                containerColor = palette.progressTrack,
            ) {
                if (canAssign) {
                    ProfileMenuItem(palette, stringResource(R.string.output_assign_to_active)) {
                        open = false
                        onAssign()
                    }
                }
                ProfileMenuItem(palette, stringResource(R.string.output_rename)) {
                    open = false
                    onRename()
                }
                ProfileMenuItem(palette, stringResource(R.string.output_duplicate)) {
                    open = false
                    onDuplicate()
                }
                ProfileMenuItem(palette, stringResource(R.string.output_export)) {
                    open = false
                    onExport()
                }
                ProfileMenuItem(palette, stringResource(R.string.output_delete)) {
                    open = false
                    onDelete()
                }
            }
        }
    }
}

@Composable
private fun ProfileMenuItem(palette: LibraryPalette, label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                color = palette.primaryText,
                fontFamily = OutfitFamily,
                fontSize = 14.sp,
            )
        },
        onClick = onClick,
    )
}

@Composable
internal fun AssignProfileSheet(
    palette: LibraryPalette,
    deviceId: String,
    deviceName: String,
    category: OutputCategory,
    isActiveOutput: Boolean,
    settings: OutputProfileSettings,
    onDismiss: () -> Unit,
    onCreateNewProfile: () -> Unit,
    onEvent: (EqualizerEvent) -> Unit,
) {
    val record = settings.devices.firstOrNull { it.id == deviceId }
    val bluetooth = category.isBluetooth
    val assignedId = record?.assignedProfileId
    val categoryId = OutputProfileResolver.categoryProfileIdFor(settings, category)
    var scope by remember(deviceId) {
        mutableStateOf(
            if (assignedId == null && categoryId != null && bluetooth) Scope.BLUETOOTH else Scope.THIS_DEVICE,
        )
    }
    val selectedId = if (scope == Scope.THIS_DEVICE) assignedId else categoryId
    fun assign(profileId: String?) {
        if (scope == Scope.THIS_DEVICE) {
            onEvent(EqualizerEvent.Output(OutputAction.AssignProfile(deviceId, profileId)))
        } else {
            onEvent(
                EqualizerEvent.Output(
                    OutputAction.AssignCategoryProfile(
                        category = category,
                        profileId = profileId,
                        approveDeviceId = if (profileId != null && isActiveOutput) deviceId else null,
                    ),
                ),
            )
        }
    }
    EqualizerSheet(palette, onDismiss) {
        SheetHeader(
            palette = palette,
            title = stringResource(R.string.output_assign_title),
            subtitle = stringResource(R.string.output_assign_subtitle),
            onClose = onDismiss,
        )
        // Target device card.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SheetCardShape)
                .background(palette.progressTrack)
                .border(1.dp, palette.glassBorder.copy(alpha = 0.6f), SheetCardShape)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DeviceAvatar(palette = palette, category = category, size = 36.dp, active = true)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = deviceName,
                        color = palette.primaryText,
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${categoryLabel(category)} · " + stringResource(
                            if (isActiveOutput) R.string.output_assign_target_active else R.string.output_assign_target_saved,
                        ),
                        color = palette.secondaryText,
                        fontFamily = SpaceMonoFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.25.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ScopeBadge(
                palette = palette,
                text = stringResource(
                    if (scope == Scope.THIS_DEVICE) R.string.output_scope_exact else R.string.output_scope_category,
                ),
            )
        }
        // Match scope selector.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SheetCardShape)
                .background(palette.progressTrack)
                .border(1.dp, palette.glassBorder.copy(alpha = 0.6f), SheetCardShape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ScopeChip(
                palette = palette,
                label = stringResource(R.string.output_scope_this_device),
                selected = scope == Scope.THIS_DEVICE,
                enabled = true,
                modifier = Modifier.weight(1f),
                onClick = { scope = Scope.THIS_DEVICE },
            )
            ScopeChip(
                palette = palette,
                label = stringResource(R.string.output_scope_all_bluetooth),
                selected = scope == Scope.BLUETOOTH,
                enabled = bluetooth,
                modifier = Modifier.weight(1f),
                onClick = { scope = Scope.BLUETOOTH },
            )
        }
        // Profile list.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SheetCardShape)
                .background(palette.progressTrack)
                .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), SheetCardShape),
        ) {
            AssignRadioRow(
                palette = palette,
                label = stringResource(R.string.output_global_eq_title),
                meta = stringResource(
                    if (selectedId == null) R.string.output_fallback_active else R.string.output_fallback,
                ),
                selected = selectedId == null,
                onClick = {
                    assign(null)
                    onDismiss()
                },
            )
            settings.profiles.forEach { profile ->
                ToggleDivider(palette)
                AssignRadioRow(
                    palette = palette,
                    label = profile.name,
                    meta = "${categoryLabel(profile.category)} · ${profile.source}",
                    selected = selectedId == profile.id,
                    onClick = {
                        assign(profile.id)
                        onDismiss()
                    },
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetPillButton(
                palette = palette,
                label = stringResource(R.string.output_create_new_profile_device),
                leadingIcon = Icons.Filled.Add,
                verticalPadding = 8.dp,
                onClick = onCreateNewProfile,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetPillButton(
                palette = palette,
                label = stringResource(R.string.output_assign_profile),
                primary = true,
                verticalPadding = 16.dp,
                onClick = {
                    assign(selectedId)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ScopeBadge(palette: LibraryPalette, text: String) {
    Text(
        text = text,
        color = palette.accent,
        fontFamily = SpaceMonoFamily,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.miniFill)
            .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

private enum class Scope { THIS_DEVICE, BLUETOOTH }

@Composable
private fun ScopeChip(
    palette: LibraryPalette,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) palette.accent else Color.Transparent)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> palette.secondaryText.copy(alpha = 0.4f)
                selected -> palette.onAccent
                else -> palette.secondaryText
            },
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun AssignRadioRow(
    palette: LibraryPalette,
    label: String,
    meta: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) palette.accent.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                color = palette.primaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta,
                color = palette.secondaryText,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.25.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) palette.accent else palette.secondaryText, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(palette.accent, CircleShape),
                )
            }
        }
    }
}

@Composable
internal fun OutputDeviceLibrarySection(
    palette: LibraryPalette,
    snapshot: OutputSnapshot,
    resolution: ProfileResolution,
    settings: OutputProfileSettings,
    onEvent: (EqualizerEvent) -> Unit,
) {
    val connectedIds = snapshot.connected.map { it.device.deviceId }.toSet()
    val records = (settings.devices.filter { it.id in connectedIds } + settings.devices.filterNot { it.id in connectedIds })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.output_device_profiles_title),
                    color = palette.secondaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.25.sp,
                )
                Text(
                    text = stringResource(R.string.output_device_profiles_subtitle),
                    color = palette.secondaryText.copy(alpha = 0.8f),
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.25.sp,
                )
            }
            Text(
                text = androidx.compose.ui.res.pluralStringResource(R.plurals.output_device_count, records.size, records.size),
                color = palette.secondaryText,
                fontFamily = SpaceMonoFamily,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.25.sp,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.miniFill)
                .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
        ) {
            if (records.isEmpty()) {
                Text(
                    text = stringResource(R.string.output_no_saved_devices),
                    color = palette.secondaryText,
                    fontFamily = OutfitFamily,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(16.dp),
                )
            }
            records.forEachIndexed { index, record ->
                val category = record.categoryOverride ?: record.category
                val isConnected = record.id in connectedIds || record.id == (resolution.device?.id ?: snapshot.primary?.device?.deviceId)
                if (index > 0) ToggleDivider(palette)
                DevicePresetAssignRow(
                    palette = palette,
                    record = record,
                    category = category,
                    isConnected = isConnected,
                    settings = settings,
                    onEvent = onEvent,
                )
            }
        }
    }
}

@Composable
private fun DevicePresetAssignRow(
    palette: LibraryPalette,
    record: DeviceRecord,
    category: OutputCategory,
    isConnected: Boolean,
    settings: OutputProfileSettings,
    onEvent: (EqualizerEvent) -> Unit,
) {
    var expanded by remember(record.id) { mutableStateOf(false) }
    val assignedId = record.assignedProfileId
    val assignedLabel = assignedId?.let { id -> settings.profiles.firstOrNull { it.id == id }?.name }
        ?: stringResource(R.string.output_global_eq)
    val status = if (isConnected) {
        "${categoryLabel(category)} · ${stringResource(R.string.output_connected)}"
    } else {
        "${categoryLabel(category)} · ${stringResource(R.string.output_disconnected)}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DeviceAvatar(palette = palette, category = category, size = 40.dp, active = isConnected)
            Column(Modifier.weight(1f)) {
                Text(
                    text = record.displayName,
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = status,
                    color = if (isConnected) palette.accent else palette.secondaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.25.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box {
            Row(
                modifier = Modifier
                    .widthIn(max = 136.dp)
                    .clip(CircleShape)
                    .background(palette.progressTrack)
                    .border(1.dp, palette.glassBorder.copy(alpha = 0.7f), CircleShape)
                    .clickable(role = Role.Button) { expanded = true }
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = assignedLabel,
                    color = palette.primaryText,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.25.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = palette.secondaryText,
                    modifier = Modifier.size(16.dp),
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = palette.progressTrack,
            ) {
                ProfileMenuItem(palette, stringResource(R.string.output_global_eq)) {
                    expanded = false
                    onEvent(EqualizerEvent.Output(OutputAction.AssignProfile(record.id, null)))
                }
                // Saved/custom profiles.
                settings.profiles.forEach { profile ->
                    ProfileMenuItem(palette, profile.name) {
                        expanded = false
                        onEvent(EqualizerEvent.Output(OutputAction.AssignProfile(record.id, profile.id)))
                    }
                }
                // Built-in EQ presets (create+assign if missing).
                val builtIns = listOf(
                    "Flat" to com.techpalle.rythm.domain.EqPreset.FLAT,
                    "Warm Studio" to com.techpalle.rythm.domain.EqPreset.WARM_STUDIO,
                    "Bass Boost" to com.techpalle.rythm.domain.EqPreset.BASS_BOOST,
                    "Vocal" to com.techpalle.rythm.domain.EqPreset.VOCAL,
                    "Acoustic" to com.techpalle.rythm.domain.EqPreset.ACOUSTIC,
                    "Rock" to com.techpalle.rythm.domain.EqPreset.ROCK,
                    "Electronic" to com.techpalle.rythm.domain.EqPreset.ELECTRONIC,
                    "Jazz" to com.techpalle.rythm.domain.EqPreset.JAZZ,
                    "Classical" to com.techpalle.rythm.domain.EqPreset.CLASSICAL,
                    "Late Night" to com.techpalle.rythm.domain.EqPreset.LATE_NIGHT,
                )
                builtIns.forEach { (label, preset) ->
                    val exists = settings.profiles.any { it.name.equals(label, ignoreCase = true) }
                    if (!exists) {
                        ProfileMenuItem(palette, label) {
                            expanded = false
                            val presetSettings = com.techpalle.rythm.domain.SoundIntelligenceSettings().withGraphic { g ->
                                if (preset == com.techpalle.rythm.domain.EqPreset.FLAT) {
                                    com.techpalle.rythm.domain.EqualizerSettings(enabled = g.enabled, limiterEnabled = g.limiterEnabled).selectPreset(com.techpalle.rythm.domain.EqPreset.FLAT)
                                } else {
                                    g.selectPreset(preset)
                                }
                            }
                            onEvent(
                                EqualizerEvent.Output(
                                    OutputAction.CreateProfile(
                                        name = label,
                                        category = record.categoryOverride ?: record.category,
                                        settings = presetSettings,
                                        source = "Preset",
                                        autoAssignDeviceId = record.id,
                                    ),
                                ),
                            )
                        }
                    }
                }
            }
        }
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

/** Category icon for rows and the hero card. */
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
