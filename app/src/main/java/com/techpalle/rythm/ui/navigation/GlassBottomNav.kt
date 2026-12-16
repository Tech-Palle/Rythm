package com.techpalle.rythm.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.ui.components.glassSurface
import com.techpalle.rythm.ui.theme.OutfitFamily
import com.techpalle.rythm.ui.theme.RythmMotion
import com.techpalle.rythm.ui.theme.libraryPalette

data class BottomNavItem(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
)

/**
 * Floating liquid-glass navigation capsule. The selected item gets a tinted
 * capsule and its icon springs up in scale.
 */
@Composable
fun GlassBottomNav(
    items: List<BottomNavItem>,
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = libraryPalette()
    val barHeight = 68.dp
    val iconSize = 24.dp
    val labelSize = 12.sp
    val edgeInset = 2.dp
    val itemInset = 2.dp

    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(barHeight)
                .glassSurface(
                    shape = RoundedCornerShape(999.dp),
                    fill = palette.navFill,
                    borderColor = palette.glassBorder,
                    highlightColor = palette.glassHighlight,
                    elevation = 10.dp,
                )
                .padding(edgeInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val selected = selectedRoute == item.route
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.12f else 1f,
                    animationSpec = RythmMotion.libraryTabSelection(),
                    label = "libraryNavIconScale",
                )
                val activeColor by animateColorAsState(
                    targetValue = if (selected) palette.accent else palette.secondaryText,
                    animationSpec = androidx.compose.animation.core.tween(180),
                    label = "libraryNavIconColor",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = itemInset, vertical = itemInset)
                        .clickable { onSelect(item.route) }
                        .semantics { this.selected = selected },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .then(
                                if (selected) {
                                    Modifier.background(
                                        color = palette.navActiveFill,
                                        shape = RoundedCornerShape(999.dp),
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = activeColor,
                            modifier = Modifier.size(iconSize).scale(iconScale),
                        )
                        Text(
                            text = stringResource(item.labelRes),
                            fontFamily = OutfitFamily,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = labelSize,
                            color = activeColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
