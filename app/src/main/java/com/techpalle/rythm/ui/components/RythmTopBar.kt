package com.techpalle.rythm.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.theme.RythmTheme

/**
 * Top app bar with an optional search action. The scroll behavior can be
 * supplied by the caller to get the collapsing behavior.
 */
@Composable
fun RythmTopBar(
    title: String,
    searchEnabled: Boolean = false,
    searchActive: Boolean = false,
    onSearchClick: () -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    modifier: Modifier = Modifier,
) {
    LargeTopAppBar(
        title = { Text(title) },
        actions = {
            if (searchEnabled) {
                IconButton(onClick = onSearchClick) {
                    Icon(
                        imageVector = if (searchActive) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = stringResource(R.string.search),
                    )
                }
            }
        },
        scrollBehavior = scrollBehavior,
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun RythmTopBarPreview() {
    RythmTheme(darkTheme = false, dynamicColor = false) {
        RythmTopBar(title = "Library", searchEnabled = true)
    }
}
