package com.techpalle.rythm.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.ui.theme.ControlStyle

/** Vertical (portrait) or horizontal (landscape) action-row geometry. */
enum class ActionButtonLayout {
    Vertical,
    Horizontal,
}

/** Pure visual mapping for a toggle button state (unit-tested). */
data class ToggleStyle(
    val active: Boolean,
    val alpha: Float,
    val showDot: Boolean,
    val circleAlpha: Float,
)

fun toggleStyle(active: Boolean, enabled: Boolean): ToggleStyle = when {
    !enabled -> ToggleStyle(
        active = false,
        alpha = ControlStyle.DISABLED_ALPHA,
        showDot = false,
        circleAlpha = 0f,
    )
    active -> ToggleStyle(
        active = true,
        alpha = 1f,
        showDot = true,
        circleAlpha = ControlStyle.ACTIVE_CIRCLE_ALPHA,
    )
    else -> ToggleStyle(
        active = false,
        alpha = ControlStyle.INACTIVE_ALPHA,
        showDot = false,
        circleAlpha = 0f,
    )
}

/**
 * One toggle-button implementation for every player action (Shuffle,
 * Repeat, Sleep Timer, Favourite, Up Next). Active state is never color
 * alone: the glyph can change ([activeIcon]), a tonal circle appears, and a
 * 4 dp dot sits under the icon. Tint cross-fades over 180 ms; [popOnToggle]
 * adds the small scale pop used by the favourite heart.
 */
@Composable
fun PlayerActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeIcon: ImageVector? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    stateDescription: String? = null,
    activeTint: Color? = null,
        popOnToggle: Boolean = false,
        label: String? = null,
        labelStyle: TextStyle = MaterialTheme.typography.labelSmall,
        iconSize: Dp = 24.dp,
        layout: ActionButtonLayout = ActionButtonLayout.Vertical,
        showStateIndicator: Boolean = true,
    ) {
    val style = toggleStyle(active, enabled)
    val targetTint = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = style.alpha)
        style.active -> activeTint ?: MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = style.alpha)
    }
    val tint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(durationMillis = 180),
        label = "toggleTint",
    )

    val scale = remember { Animatable(1f) }
    LaunchedEffect(active) {
        if (popOnToggle && active) {
            scale.animateTo(1.2f, tween(durationMillis = 80))
            scale.animateTo(1f, tween(durationMillis = 120))
        }
    }

    IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.semantics {
                if (stateDescription != null) {
                    this.stateDescription = stateDescription
                }
            },
        ) {
            val content: @Composable () -> Unit = if (layout == ActionButtonLayout.Horizontal) {
                {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (showStateIndicator && style.circleAlpha > 0f) {
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(
                                                alpha = style.circleAlpha,
                                            ),
                                        ),
                                )
                            }
                            Icon(
                                imageVector = if (style.active && activeIcon != null) activeIcon else icon,
                                contentDescription = contentDescription,
                                tint = tint,
                                modifier = Modifier
                                    .size(iconSize)
                                    .graphicsLayer {
                                        scaleX = scale.value
                                        scaleY = scale.value
                                    },
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        if (label != null) {
                            Text(
                                text = label,
                                style = labelStyle,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (showStateIndicator && style.circleAlpha > 0f) {
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(
                                                alpha = style.circleAlpha,
                                            ),
                                        ),
                                )
                            }
                            Icon(
                                imageVector = if (style.active && activeIcon != null) activeIcon else icon,
                                contentDescription = contentDescription,
                                tint = tint,
                                modifier = Modifier
                                    .size(iconSize)
                                    .graphicsLayer {
                                        scaleX = scale.value
                                        scaleY = scale.value
                                    },
                            )
                            if (showStateIndicator && style.showDot) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(tint),
                                )
                            }
                        }
                        if (label != null) {
                            Text(
                                text = label,
                                style = labelStyle,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            content()
        }
    }
