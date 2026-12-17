package com.techpalle.rythm.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.PlayfairDisplayFamily
import com.techpalle.rythm.ui.theme.libraryPalette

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
    LibrarySort.KEY_DATE_ADDED, LibrarySort.KEY_YEAR -> Icons.Filled.CalendarMonth
    LibrarySort.KEY_DURATION -> Icons.Filled.Schedule
    LibrarySort.KEY_SONG_COUNT -> Icons.Filled.MusicNote
    else -> Icons.Filled.SortByAlpha
}

private val sheetTitleStyle = TextStyle(
    fontFamily = PlayfairDisplayFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 26.sp,
)
private val pillLabelStyle = TextStyle(
    fontFamily = OutfitFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
)
private val optionLabelStyle = TextStyle(
    fontFamily = OutfitFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 15.sp,
)

/**
 * Single reusable sort bottom sheet for every Library category.
 *
 * The host owns the sort state. Selecting an option or a direction applies it
 * immediately through the callbacks and dismisses the sheet; Cancel/Apply are
 * kept for visual parity with the design (Apply simply dismisses).
 */
@OptIn(ExperimentalMaterial3Api::class)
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
) {
    val palette = libraryPalette()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.glassFill,
        contentColor = palette.primaryText,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = sheetTitleStyle,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = countText,
                    style = optionLabelStyle,
                    color = palette.secondaryText,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortDirectionPill(
                    label = stringResource(R.string.ascending),
                    selected = ascending,
                    palette = palette,
                    onClick = { onAscendingChange(true); onDismiss() },
                    modifier = Modifier.weight(1f),
                )
                SortDirectionPill(
                    label = stringResource(R.string.descending),
                    selected = !ascending,
                    palette = palette,
                    onClick = { onAscendingChange(false); onDismiss() },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(8.dp))
            options.forEach { option ->
                val selected = option.key == selectedKey
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) palette.tabUnselectedFill else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable {
                            onSelectKey(option.key)
                            onDismiss()
                        }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = option.icon,
                        contentDescription = null,
                        tint = if (selected) palette.accent else palette.secondaryText,
                        modifier = Modifier.width(22.dp).height(22.dp),
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = option.label,
                        style = optionLabelStyle,
                        color = if (selected) palette.accent else palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = palette.accent,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SortDirectionPill(
                    label = stringResource(R.string.cancel),
                    selected = false,
                    palette = palette,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                SortDirectionPill(
                    label = stringResource(R.string.apply),
                    selected = true,
                    palette = palette,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SortDirectionPill(
    label: String,
    selected: Boolean,
    palette: com.techpalle.rythm.ui.theme.LibraryPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) palette.accent else palette.tabUnselectedFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = pillLabelStyle,
            color = if (selected) palette.onAccent else palette.primaryText,
            maxLines = 1,
        )
    }
}
