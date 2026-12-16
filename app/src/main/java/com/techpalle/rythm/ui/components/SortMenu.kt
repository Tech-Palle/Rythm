package com.techpalle.rythm.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.theme.RythmTheme

data class SortOption(
    val key: String,
    val labelRes: Int,
)

/**
 * Sort popup menu: radio options for each sort key, then an ascending /
 * descending control. Keys and direction are owned by the caller.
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
    var expanded by remember { mutableStateOf(false) }
    Box {
        trigger { expanded = true }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                val selected = option.key == selectedKey
                DropdownMenuItem(
                    onClick = {
                        expanded = false
                        onSelectKey(option.key)
                    },
                    leadingIcon = if (selected) {
                        { Icon(imageVector = Icons.Filled.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    text = { Text(stringResource(option.labelRes)) },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                onClick = {
                    expanded = false
                    onSelectDirection(true)
                },
                leadingIcon = if (ascending) {
                    { Icon(imageVector = Icons.Filled.Check, contentDescription = null) }
                } else {
                    null
                },
                text = { Text(stringResource(R.string.ascending)) },
            )
            DropdownMenuItem(
                onClick = {
                    expanded = false
                    onSelectDirection(false)
                },
                leadingIcon = if (!ascending) {
                    { Icon(imageVector = Icons.Filled.Check, contentDescription = null) }
                } else {
                    null
                },
                text = { Text(stringResource(R.string.descending)) },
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
