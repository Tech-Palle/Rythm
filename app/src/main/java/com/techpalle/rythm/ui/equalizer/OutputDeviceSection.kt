package com.techpalle.rythm.ui.equalizer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
        Text(
            text = stringResource(R.string.output_section_title),
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            color = palette.primaryText,
        )
        CurrentOutputCard(
            palette = palette,
            snapshot = snapshot,
            resolution = resolution,
            settings = settings,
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
    onEvent: (EqualizerEvent) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val device = resolution.device
    val primary = snapshot.primary
    val displayName = device?.displayName ?: primary?.device?.displayName ?: stringResource(R.string.output_unknown_device)
    val category = device?.categoryOverride ?: device?.category ?: primary?.category ?: OutputCategory.UNKNOWN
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
    val statusLabel = when {
        primary == null -> stringResource(R.string.output_no_device)
        else -> stringResource(R.string.output_connected)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.miniFill)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Speaker,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primaryText,
                    fontSize = 16.sp,
                )
                Text(
                    text = "${categoryLabel(category)} • $statusLabel",
                    fontFamily = SpaceMonoFamily,
                    fontSize = 11.sp,
                    color = palette.secondaryText,
                )
            }
            Badge(palette = palette, text = confidenceLabel)
        }

        Text(appliedLabel, color = palette.primaryText, fontFamily = OutfitFamily, fontSize = 14.sp)
        Text(routeLabel, color = palette.secondaryText, fontFamily = SpaceMonoFamily, fontSize = 11.sp)
        if (resolution.reason.isNotBlank()) {
            Text(resolution.reason, color = palette.secondaryText, fontSize = 12.sp)
        }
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
                fontSize = 12.sp,
            )
        }
        Text(
            text = if (android.os.Build.VERSION.SDK_INT >= 29) {
                stringResource(R.string.output_offload_disabled)
            } else {
                stringResource(R.string.output_offload_unknown)
            },
            color = palette.secondaryText,
            fontSize = 11.sp,
            fontFamily = SpaceMonoFamily,
        )

        ToggleRow(palette, stringResource(R.string.output_auto_detect), settings.autoDetect) {
            onEvent(EqualizerEvent.Output(OutputAction.AutoDetectChanged(it)))
        }
        ToggleRow(palette, stringResource(R.string.output_auto_switch), settings.autoSwitch) {
            onEvent(EqualizerEvent.Output(OutputAction.AutoSwitchChanged(it)))
        }
        ToggleRow(palette, stringResource(R.string.output_ask_first), settings.askBeforeFirstApply) {
            onEvent(EqualizerEvent.Output(OutputAction.AskFirstChanged(it)))
        }
        ToggleRow(palette, stringResource(R.string.output_restore_last), settings.restoreLastProfile) {
            onEvent(EqualizerEvent.Output(OutputAction.RestoreLastChanged(it)))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionChip(palette, stringResource(R.string.output_device_library), onOpenLibrary)
            if (device != null) {
                ActionChip(palette, stringResource(R.string.output_reset_device_profile)) {
                    onEvent(EqualizerEvent.Output(OutputAction.ResetActiveDeviceProfile))
                }
            }
        }
    }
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
            .clip(RoundedCornerShape(18.dp))
            .background(palette.miniFill)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.output_device_library), color = palette.primaryText, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.output_library_hint), color = palette.secondaryText, fontSize = 12.sp)

        val devices = settings.devices.ifEmpty {
            snapshot.connected.map { state ->
                DeviceRecord(id = state.device.deviceId, name = state.device.displayName, category = state.category, addressFingerprint = state.device.addressFingerprint)
            }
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
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionChip(palette, stringResource(R.string.output_import_profile), onImport)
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
            .clip(RoundedCornerShape(12.dp))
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            .clip(RoundedCornerShape(12.dp))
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = palette.primaryText, modifier = Modifier.weight(1f), fontSize = 14.sp)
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
            .background(palette.rowHighlightFill)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun ActionChip(palette: LibraryPalette, label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = palette.accent,
        fontSize = 12.sp,
        fontFamily = OutfitFamily,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(palette.rowHighlightFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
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
