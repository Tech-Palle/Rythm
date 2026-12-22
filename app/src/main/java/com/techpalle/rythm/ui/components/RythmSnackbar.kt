package com.techpalle.rythm.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.ui.theme.screenPalette

data class RythmMessage(
    val message: String,
    val actionLabel: String? = null,
    val duration: SnackbarDuration = SnackbarDuration.Short,
    val withDismissAction: Boolean = false,
    val onAction: (() -> Unit)? = null,
    val onDismiss: (() -> Unit)? = null,
)

/**
 * Single routing point for every feedback message. A new message dismisses the current one
 * immediately (SnackbarHostState otherwise queues behind it), always uses a fixed short
 * duration so nothing can stick, and commits Undo on both action and dismiss/timeout.
 */
class RythmSnackbarController(private val host: SnackbarHostState) {
    suspend fun show(msg: RythmMessage): SnackbarResult {
        host.currentSnackbarData?.dismiss()
        val result = host.showSnackbar(
            message = msg.message,
            actionLabel = msg.actionLabel,
            withDismissAction = msg.withDismissAction,
            duration = msg.duration,
        )
        when (result) {
            SnackbarResult.ActionPerformed -> msg.onAction?.invoke()
            SnackbarResult.Dismissed -> msg.onDismiss?.invoke()
        }
        return result
    }
}

val LocalSnackbarHostState = staticCompositionLocalOf { SnackbarHostState() }

@Composable
fun rememberRythmSnackbarController(): RythmSnackbarController {
    val host = LocalSnackbarHostState.current
    return remember(host) { RythmSnackbarController(host) }
}

@Composable
fun RythmSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val palette = screenPalette()
    SnackbarHost(hostState = hostState, modifier = modifier) { data: SnackbarData ->
        RythmSnackbar(data = data)
    }
}

@Composable
fun RythmSnackbar(
    data: SnackbarData,
    modifier: Modifier = Modifier,
) {
    val palette = screenPalette()
    Snackbar(
        // N4: announced to accessibility services as a polite live region.
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        action = data.visuals.actionLabel?.let { label ->
            {
                TextButton(onClick = { data.performAction() }) {
                    Text(label, color = palette.accent)
                }
            }
        },
        containerColor = palette.surfaceHigh,
        contentColor = palette.primaryText,
        actionContentColor = palette.accent,
        dismissActionContentColor = palette.secondaryText,
    ) {
        Text(data.visuals.message, color = palette.primaryText)
    }
}
