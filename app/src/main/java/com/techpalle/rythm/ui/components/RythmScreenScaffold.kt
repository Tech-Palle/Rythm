package com.techpalle.rythm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.ui.theme.StitchType
import com.techpalle.rythm.ui.theme.screenPalette

/**
 * One screen container for every Library list/detail surface.
 *
 * RythmNavHost applies the status-bar inset exactly once. This scaffold adds
 * NO further inset (unlike a nested default Scaffold, which used to add the
 * status bar a second time on detail/Favourites screens) and uses the
 * theme-aware background so light theme has no dark strip above the header.
 */
@Composable
fun RythmScreenScaffold(
    background: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(background),
        content = content,
    )
}

/**
 * Shared detail/list header with a single, fixed top spacing. The 48dp back
 * target and [HeaderSpacing] keep the first content row at the same distance
 * from the status bar on every screen (verified by HeaderSpacingTest).
 */
@Composable
fun RythmScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val palette = screenPalette()
    Row(
        modifier
            .fillMaxWidth()
            .height(HeaderSpacing.HEADER_HEIGHT_DP.dp)
            .padding(
                top = HeaderSpacing.HEADER_TOP_DP.dp,
                start = 20.dp,
                end = 20.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(HeaderSpacing.BUTTON_DP.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = palette.primaryText,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = StitchType.screenTitle,
            color = palette.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}
