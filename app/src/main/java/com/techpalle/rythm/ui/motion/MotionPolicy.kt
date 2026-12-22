package com.techpalle.rythm.ui.motion

/**
 * Pure feedback / menu / queue policies shared by every host screen.
 * No Android or Compose types, so every rule is unit-testable without a device.
 */
object MotionPolicy {

    // ---------------------------------------------------------------------------
    // N. one toast style: fixed duration, immediate replace, undo commit
    // ---------------------------------------------------------------------------
    const val TOAST_DURATION_MS = 4_000L
    const val UNDO_TOAST_DURATION_MS = 4_000L

    fun durationMs(withUndo: Boolean): Long =
        if (withUndo) UNDO_TOAST_DURATION_MS else TOAST_DURATION_MS

    /** A feedback message auto-dismisses after about four seconds. */
    fun shouldAutoDismiss(elapsedMs: Long, withUndo: Boolean): Boolean =
        elapsedMs >= durationMs(withUndo)

    /** A new message replaces the old one immediately instead of queueing behind it. */
    fun resolveReplacement(current: Any?, next: Any): Any = next

    /** Undo is committed when the message times out or is dismissed. */
    fun undoCommitsOnDismiss(): Boolean = true

    // ---------------------------------------------------------------------------
    // P. every menu action runs once in the shared component, then dismisses once
    // ---------------------------------------------------------------------------
    enum class MenuAction {
        PLAY_NEXT,
        ADD_TO_QUEUE,
        GO_TO_ALBUM,
        GO_TO_ARTIST,
        ADD_TO_PLAYLIST,
        DETAILS,
        DELETE,
        SHARE,
        FAVOURITE,
        REMOVE_FROM_PLAYLIST,
        MOVE_UP,
        MOVE_DOWN,
    }

    fun allActions(): List<MenuAction> = MenuAction.values().toList()

    /** Dismissal is centralised: every action dismisses, none leaves the sheet open. */
    fun dismissAfter(action: MenuAction): Boolean = true

    // ---------------------------------------------------------------------------
    // Q. album cover play button
    // ---------------------------------------------------------------------------
    sealed class AlbumPlay {
        object Disabled : AlbumPlay()
        object TogglePause : AlbumPlay()
        object PlayFromStart : AlbumPlay()
    }

    /** Empty/unavailable albums are safe; the playing album toggles pause. */
    fun albumPlay(availableSongCount: Int, isThisAlbumPlaying: Boolean): AlbumPlay =
        when {
            availableSongCount <= 0 -> AlbumPlay.Disabled
            isThisAlbumPlaying -> AlbumPlay.TogglePause
            else -> AlbumPlay.PlayFromStart
        }

    // ---------------------------------------------------------------------------
    // R. add-to-playlist membership
    // ---------------------------------------------------------------------------
    data class Membership(val playlistId: Long, val alreadyIn: Boolean)

    fun membership(playlistIds: List<Long>, containingIds: Set<Long>): List<Membership> =
        playlistIds.map { Membership(it, it in containingIds) }

    /** Tapping a playlist that already contains the song does not add a duplicate. */
    fun shouldAdd(alreadyIn: Boolean, allowDuplicates: Boolean = false): Boolean =
        !alreadyIn || allowDuplicates
}
