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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.ui.theme.screenPalette

data class RythmMessage(
    val message: String,
    val actionLabel: String? = null,
    val duration: SnackbarDuration = SnackbarDuration.Short,
    val onAction: (() -> Unit)? = null,
    val onDismiss: (() -> Unit)? = null,
)

class RythmSnackbarController(private val host: SnackbarHostState) {
    suspend fun show(msg: RythmMessage) {
        val result = host.showSnackbar(
            message = msg.message,
            actionLabel = msg.actionLabel,
            withDismissAction = false,
            duration = msg.duration,
        )
        when (result) {
            SnackbarResult.ActionPerformed -> msg.onAction?.invoke()
            SnackbarResult.Dismissed -> msg.onDismiss?.invoke()
        }
    }
}

val LocalSnackbarHostState = staticCompositionLocalOf { SnackbarHostState() }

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
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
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
