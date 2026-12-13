package com.techpalle.rythm.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.ui.theme.RythmTheme

/**
 * Header row: a count text on the start, trailing actions on the end.
 * The row is meant to be pinned under the tab row.
 */
@Composable
fun CountActionHeader(
    countText: String,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(countText, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.End) {
            actions()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CountActionHeaderPreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        CountActionHeader(countText = "128 songs") { }
    }
}
