package com.techpalle.rythm.ui.equalizer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.ParametricProfileCodec
import com.techpalle.rythm.domain.ProfileImportResult
import com.techpalle.rythm.domain.SoundIntelligenceSettings
import com.techpalle.rythm.ui.theme.LibraryPalette
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.SpaceMonoFamily
import com.techpalle.rythm.ui.theme.libraryPalette

internal data class ParametricFileActions(
    val onImport: () -> Unit,
    val onExport: () -> Unit,
)

/** File-based import/export via system picker: no storage permission, no network. */
@Composable
internal fun rememberParametricFileActions(
    profileName: String?,
    exportJson: () -> String,
    onImportResult: (ProfileImportResult) -> Unit,
): ParametricFileActions {
    val context = LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val result = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bytes = ByteArray(ParametricProfileCodec.MAX_FILE_BYTES + 1)
                var total = 0
                while (total < bytes.size) {
                    val read = input.read(bytes, total, bytes.size - total)
                    if (read <= 0) break
                    total += read
                }
                if (total > ParametricProfileCodec.MAX_FILE_BYTES) {
                    ProfileImportResult(error = "File too large")
                } else {
                    val name = uri.lastPathSegment ?: "Imported profile"
                    ParametricProfileCodec.parse(String(bytes, 0, total, Charsets.UTF_8), name)
                }
            } ?: ProfileImportResult(error = "Could not open file")
        }.getOrDefault(ProfileImportResult(error = "Could not read file"))
        onImportResult(result)
    }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(exportJson().toByteArray(Charsets.UTF_8))
            }
        }
    }
    return ParametricFileActions(
        onImport = {
            importLauncher.launch(arrayOf("text/plain", "application/json", "application/octet-stream"))
        },
        onExport = {
            exportLauncher.launch("${profileName ?: "rythm-parametric"}.json")
        },
    )
}

/** Preview + overwriting-confirmation dialogs for untrusted profile files. */
@Composable
internal fun ParametricImportDialogs(
    state: SoundIntelligenceSettings,
    importPreview: ProfileImportResult?,
    onEvent: (EqualizerEvent) -> Unit,
) {
    val palette = libraryPalette()
    var pendingReplace by remember { mutableStateOf(false) }
    val result = importPreview ?: return
    val error = result.error
    if (error != null) {
        AlertDialog(
            onDismissRequest = { onEvent(EqualizerEvent.DismissImport) },
            title = { Text(stringResource(R.string.si_import_preview)) },
            text = { Text(stringResource(R.string.si_import_error, error)) },
            confirmButton = {
                TextButton(onClick = { onEvent(EqualizerEvent.DismissImport) }) {
                    Text(stringResource(R.string.si_import_cancel))
                }
            },
        )
        return
    }
    val profile = result.profile ?: return
    val exists = state.importedProfiles.any { it.name == profile.name }
    if (exists && pendingReplace) {
        AlertDialog(
            onDismissRequest = { pendingReplace = false },
            title = { Text(stringResource(R.string.si_import_preview)) },
            text = { Text(stringResource(R.string.si_import_replace, profile.name)) },
            dismissButton = {
                TextButton(onClick = { pendingReplace = false }) {
                    Text(stringResource(R.string.si_import_cancel))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingReplace = false
                    onEvent(EqualizerEvent.ConfirmImport)
                }) {
                    Text(stringResource(R.string.si_import_apply))
                }
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = { onEvent(EqualizerEvent.DismissImport) },
        title = { Text(stringResource(R.string.si_import_preview)) },
        text = { ProfilePreview(palette = palette, result = result) },
        dismissButton = {
            TextButton(onClick = { onEvent(EqualizerEvent.DismissImport) }) {
                Text(stringResource(R.string.si_import_cancel))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (exists) pendingReplace = true
                else onEvent(EqualizerEvent.ConfirmImport)
            }) {
                Text(stringResource(R.string.si_import_apply))
            }
        },
    )
}

@Composable
private fun ProfilePreview(palette: LibraryPalette, result: ProfileImportResult) {
    val profile = result.profile ?: return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.rowHighlightFill, RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Text(
            text = profile.name,
            color = palette.primaryText,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
        )
        Text(
            text = stringResource(R.string.si_attribution, profile.name, profile.source),
            color = palette.secondaryText,
            fontFamily = SpaceMonoFamily,
            fontSize = 11.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.si_profile_preamp) + " " + formatDb(profile.settings.profilePreampDb),
            color = palette.accent,
            fontFamily = SpaceMonoFamily,
            fontSize = 12.sp,
        )
        for ((index, filter) in profile.settings.filters.withIndex()) {
            Text(
                text = stringResource(R.string.si_filter_number, index + 1) + " · " +
                    "${filter.type.name} ${filter.frequencyHz.toInt()} Hz " +
                    "${formatDb(filter.gainDb)} Q ${filter.q}",
                color = palette.secondaryText,
                fontFamily = SpaceMonoFamily,
                fontSize = 10.sp,
                maxLines = 1,
            )
        }
        if (result.warnings.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.si_import_warnings, result.warnings.size),
                color = palette.accent,
                fontFamily = OutfitFamily,
                fontSize = 11.sp,
            )
        }
    }
}
