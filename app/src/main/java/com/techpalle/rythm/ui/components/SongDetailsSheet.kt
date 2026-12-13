package com.techpalle.rythm.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Song
import com.techpalle.rythm.ui.theme.RythmTheme
import java.text.DateFormat
import java.util.Date

/**
 * Read-only song details in a bottom sheet. Unknown numeric values (year,
 * track, bitrate, size, date) show as "Unknown" rather than being hidden,
 * so the sheet always explains itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailsSheet(
    song: Song,
    onDismiss: () -> Unit,
) {
    val unknown = stringResource(R.string.unknown_value)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(song.title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            DetailRow(stringResource(R.string.sort_by_title), song.title.ifBlank { unknown })
            DetailRow(stringResource(R.string.sort_by_artist), song.artist.ifBlank { unknown })
            DetailRow(stringResource(R.string.sort_by_album), song.album.ifBlank { unknown })
            DetailRow(stringResource(R.string.detail_genre), song.genre.ifBlank { unknown })
            DetailRow(
                stringResource(R.string.detail_year),
                if (song.year > 0) song.year.toString() else unknown,
            )
            DetailRow(
                stringResource(R.string.detail_track),
                trackLabel(song.track) ?: unknown,
            )
            DetailRow(stringResource(R.string.detail_duration), formatDuration(song.durationMs))
            DetailRow(
                stringResource(R.string.detail_format),
                song.mimeType.ifBlank { unknown },
            )
            DetailRow(
                stringResource(R.string.detail_bitrate),
                if (song.bitrateKbps > 0) "${song.bitrateKbps} kbps" else unknown,
            )
            DetailRow(
                stringResource(R.string.detail_size),
                if (song.sizeBytes > 0) formatBytes(song.sizeBytes) else unknown,
            )
            DetailRow(stringResource(R.string.detail_folder), song.folder.ifBlank { unknown })
            DetailRow(
                stringResource(R.string.detail_date_added),
                remember(song.dateAdded) { formatDateAdded(song.dateAdded) } ?: unknown,
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** MediaStore packs disc*1000+track into TRACK; show the track part. */
private fun trackLabel(track: Int): String? {
    val number = track % 1000
    return if (number > 0) number.toString() else null
}

private fun formatDateAdded(dateAddedSeconds: Long): String? {
    if (dateAddedSeconds <= 0) return null
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(dateAddedSeconds * 1000))
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

@Preview(showBackground = true)
@Composable
private fun SongDetailsSheetPreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        SongDetailsSheet(
            song = Song(
                id = 1,
                title = "Sample song",
                artist = "Sample artist",
                artistId = 1,
                album = "Sample album",
                albumId = 1,
                genre = "Rock",
                durationMs = 225_000,
                track = 1003,
                year = 2020,
                dateAdded = 1_700_000_000,
                mimeType = "audio/mpeg",
                displayName = "sample.mp3",
                artworkUri = null,
                bitrateKbps = 320,
                sizeBytes = 8_640_000,
                folder = "Music",
            ),
            onDismiss = {},
        )
    }
}
