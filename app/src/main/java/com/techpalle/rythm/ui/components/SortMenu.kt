package com.techpalle.rythm.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.library.SortChoice
import com.techpalle.rythm.ui.library.librarySortIcon
import com.techpalle.rythm.ui.theme.RythmTheme

data class SortOption(
    val key: String,
    val labelRes: Int,
)

/**
 * Sort trigger backed by the shared staged-selection sheet. Kept for any
 * surface that prefers an icon trigger; selection only commits on Apply.
 * The container colour is the song-options token (via StitchBottomSheet).
 */
@Composable
fun SortMenu(
    options: List<SortOption>,
    selectedKey: String,
    ascending: Boolean,
    onSelectKey: (String) -> Unit,
    onSelectDirection: (Boolean) -> Unit,
    trigger: @Composable (onClick: () -> Unit) -> Unit = { onClick ->
        IconButton(onClick = onClick) {
            Icon(
                imageVector = Icons.Filled.Sort,
                contentDescription = stringResource(R.string.sort),
            )
        }
    },
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        trigger { expanded = true }
        if (expanded) {
            StagedSortSheet(
                title = stringResource(R.string.sort),
                countText = "",
                options = options.map {
                    SortSheetOption(it.key, stringResource(it.labelRes), librarySortIcon(it.key))
                },
                applied = SortChoice(selectedKey, ascending),
                onApply = { choice ->
                    if (choice.key != selectedKey) onSelectKey(choice.key)
                    if (choice.ascending != ascending) onSelectDirection(choice.ascending)
                },
                onDismiss = { expanded = false },
            )
        }
    }
}

@Preview
@Composable
private fun SortMenuPreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        SortMenu(
            options = listOf(
                SortOption("title", R.string.sort_by_title),
                SortOption("artist", R.string.sort_by_artist),
                SortOption("album", R.string.sort_by_album),
                SortOption("date_added", R.string.sort_by_date_added),
                SortOption("duration", R.string.sort_by_duration),
            ),
            selectedKey = "title",
            ascending = true,
            onSelectKey = {},
            onSelectDirection = {},
        )
    }
}
