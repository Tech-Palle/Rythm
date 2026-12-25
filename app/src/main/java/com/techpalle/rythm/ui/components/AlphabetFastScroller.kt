package com.techpalle.rythm.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techpalle.rythm.ui.theme.screenPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Contacts-style A-Z / # fast scroller.
 * Vertical drags on the rail drive [onJump] (only when the letter changes).
 */
@Composable
fun AlphabetFastScroller(
    indexByLetter: Map<Char, Int>,
    onJump: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = screenPalette()
    val scope = rememberCoroutineScope()
    val letters = FastScrollerLogic.LETTERS
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var bubbleY by remember { mutableStateOf(0f) }
    var railHeightPx by remember { mutableStateOf(1f) }
    val bubbleAlpha = remember { Animatable(0f) }
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val railHeight = (screenHeightDp / 3f).coerceIn(220.dp, 305.dp)

    Box(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.End))
            .width(48.dp)
            .height(railHeight)
            .systemGestureExclusion()
            .onSizeChanged { railHeightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(indexByLetter) {
                fun jumpToY(y: Float) {
                    val step = railHeightPx / letters.size
                    val idx = (y / step.coerceAtLeast(1f)).toInt().coerceIn(0, letters.lastIndex)
                    val letter = letters[idx]
                    bubbleY = y.coerceIn(0f, railHeightPx)
                    if (letter != activeLetter) {
                        activeLetter = letter
                        indexByLetter[letter]?.let(onJump)
                    }
                }
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        jumpToY(offset.y)
                        scope.launch { bubbleAlpha.animateTo(1f, tween(120)) }
                    },
                    onVerticalDrag = { change, _ -> jumpToY(change.position.y) },
                    onDragEnd = {
                        scope.launch {
                            bubbleAlpha.animateTo(0f, tween(140))
                            activeLetter = null
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            bubbleAlpha.animateTo(0f, tween(140))
                            activeLetter = null
                        }
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .wrapContentWidth()
                .align(Alignment.CenterEnd)
                .padding(end = 2.5.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { letter ->
                Text(
                    text = letter.toString(),
                    color = palette.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 9.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    style = androidx.compose.ui.text.TextStyle(
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }

        val current = activeLetter
        if (current != null || bubbleAlpha.value > 0.01f) {
            val bubbleSize = 52.dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        IntOffset(
                            x = (-56).dp.roundToPx(),
                            y = (bubbleY - bubbleSize.toPx() / 2f).roundToInt(),
                        )
                    }
                    .size(bubbleSize)
                    .graphicsLayer { alpha = bubbleAlpha.value }
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = (current ?: ' ').toString(),
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
