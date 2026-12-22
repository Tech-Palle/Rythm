package com.techpalle.rythm.ui.components

import androidx.compose.runtime.compositionLocalOf
import com.techpalle.rythm.domain.model.Song

/**
 * Host-level "Add to queue" action. The host owns the snackbar and Undo, so song menus anywhere
 * in the tree can offer the action without threading a callback through every screen signature.
 */
val LocalAddToQueue = compositionLocalOf<(Song) -> Unit> { {} }


/** Host-level play/pause toggle for contextual play buttons. */
val LocalTogglePlayPause = compositionLocalOf<() -> Unit> { {} }
