package com.techpalle.rythm.ui.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.techpalle.rythm.ui.components.SortSheetOption
import com.techpalle.rythm.ui.components.StagedSortSheet

/** One option shown in [LibrarySortSheet]. */
data class LibrarySortUiOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

/** Icon for a sort key, shared by all Library categories. */
internal fun librarySortIcon(key: String): ImageVector = when (key) {
    LibrarySort.KEY_TITLE, LibrarySort.KEY_NAME -> Icons.Filled.SortByAlpha
    LibrarySort.KEY_ARTIST -> Icons.Filled.Person
    LibrarySort.KEY_ALBUM, LibrarySort.KEY_ALBUM_COUNT -> Icons.Filled.Album
    LibrarySort.KEY_DATE_ADDED, LibrarySort.KEY_YEAR,
    LibrarySort.KEY_DATE_CREATED, LibrarySort.KEY_DATE_UPDATED -> Icons.Filled.CalendarMonth
    LibrarySort.KEY_DURATION -> Icons.Filled.Schedule
    LibrarySort.KEY_SONG_COUNT -> Icons.Filled.MusicNote
    else -> Icons.Filled.SortByAlpha
}

/**
 * Single reusable sort sheet for every Library category (Songs, Albums,
 * Artists, Genres and Folders). Selection is staged and only committed on
 * Apply through [onSelectKey] / [onAscendingChange]; Cancel and every system
 * dismissal discard it. The shared [StagedSortSheet] supplies the container
 * token, 48dp actions and announced selected state.
 */
@Composable
fun LibrarySortSheet(
    title: String,
    countText: String,
    options: List<LibrarySortUiOption>,
    selectedKey: String,
    ascending: Boolean,
    onSelectKey: (String) -> Unit,
    onAscendingChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onApplyChoice: ((SortChoice) -> Unit)? = null,
) {
    StagedSortSheet(
        title = title,
        countText = countText,
        options = options.map { SortSheetOption(it.key, it.label, it.icon) },
        applied = SortChoice(selectedKey, ascending),
        onApply = { choice ->
            if (onApplyChoice != null) {
                onApplyChoice(choice)
            } else {
                if (choice.key != selectedKey) onSelectKey(choice.key)
                if (choice.ascending != ascending) onAscendingChange(choice.ascending)
            }
        },
        onDismiss = onDismiss,
    )
}
