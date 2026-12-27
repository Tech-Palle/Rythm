package com.techpalle.rythm.ui.player

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * Lays the content out over the morphing card, clips it to the card's rounded corners and places
 * it at the card's current position. [frame] is read in the layout phase, so a drag re-lays-out
 * and redraws without recomposing the app.
 *
 * The modifier itself takes the whole parent (the player overlay); only its content is moved and
 * clipped, so sibling layers keep the same coordinate space.
 */
internal fun Modifier.onPlayerSheet(frame: () -> PlayerFrame): Modifier =
    layout { measurable, constraints ->
        val sheet = frame().sheet
        val width = sheet.width.roundToInt().coerceAtLeast(0)
        val height = sheet.height.roundToInt().coerceAtLeast(0)
        val placeable = measurable.measure(Constraints.fixed(width, height))
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.placeWithLayer(sheet.left.roundToInt(), sheet.top.roundToInt()) {
                shape = RoundedCornerShape(frame().sheetCorner)
                clip = true
            }
        }
    }

/**
 * The single shared artwork: measured at its current size, placed at [PlayerFrame.art] inside the
 * card and clipped to [PlayerFrame.artCorner]. The clip and alpha are read in the draw phase.
 */
internal fun Modifier.playerArt(
    frame: () -> PlayerFrame,
    alpha: () -> Float = { 1f },
    corner: (() -> androidx.compose.ui.unit.Dp)? = null,
): Modifier =
    layout { measurable, constraints ->
        val art = frame().art
        val placeable = measurable.measure(
            Constraints.fixed(
                art.width.roundToInt().coerceAtLeast(0),
                art.height.roundToInt().coerceAtLeast(0),
            ),
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.placeWithLayer(art.left.roundToInt(), art.top.roundToInt()) {
                shape = RoundedCornerShape(corner?.invoke() ?: frame().artCorner)
                clip = true
                this.alpha = alpha()
            }
        }
    }

/**
 * Vertical fade mask for the full-bleed Cinema artwork: fully opaque for the top third of the
 * art rect, then a linear fade to [bottomAlpha] at the bottom. It must be applied inside the
 * [playerArt] clip; the alpha is read in the draw phase so a drag does not recompose.
 */
internal fun Modifier.artFadeMask(bottomAlpha: () -> Float): Modifier =
    this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.White,
                    MASK_FADE_START to Color.White,
                    1f to Color.White.copy(alpha = bottomAlpha().coerceIn(0f, 1f)),
                ),
                blendMode = BlendMode.DstIn,
            )
        }

/** The design masks from 22% of the screen to 66%: within the 66%-tall art rect that is 1/3. */
private const val MASK_FADE_START = 0.33f

/**
 * The expanded page: laid out at full root size ([PlayerFrame.page]) and translated by
 * [PlayerFrame.pageOffsetY] so its title, progress and controls follow the shared artwork up
 * while the card expands. [alpha] is read in the draw phase so a drag does not recompose.
 */
internal fun Modifier.playerPage(
    frame: () -> PlayerFrame,
    alpha: () -> Float = { 1f },
): Modifier =
    layout { measurable, constraints ->
        val page = frame().page
        val placeable = measurable.measure(
            Constraints.fixed(
                page.width.roundToInt().coerceAtLeast(0),
                page.height.roundToInt().coerceAtLeast(0),
            ),
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.placeWithLayer(page.left.roundToInt(), page.top.roundToInt()) {
                translationY = frame().pageOffsetY
                this.alpha = alpha()
            }
        }
    }
