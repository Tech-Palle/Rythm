package com.techpalle.rythm.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.techpalle.rythm.R
import com.techpalle.rythm.domain.model.Song

/**
 * The Details bottom sheet and the Delete confirmation dialog, shared by
 * every surface that shows song rows. The host owns the selection state and
 * the confirmed-delete action.
 */
@Composable
fun SongActionDialogs(
    detailsSong: Song?,
    deleteCandidate: Song?,
    onDismissDetails: () -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: (Song) -> Unit,
) {
    detailsSong?.let { song ->
        SongDetailsSheet(song = song, onDismiss = onDismissDetails)
    }
    deleteCandidate?.let { song ->
        AlertDialog(
            onDismissRequest = onDismissDelete,
            title = { Text(stringResource(R.string.delete_song_title)) },
            text = { Text(stringResource(R.string.delete_song_message, song.title)) },
            confirmButton = {
                TextButton(onClick = { onConfirmDelete(song) }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDelete) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
