@file:SuppressLint("UnsafeOptInUsageError")
@file:OptIn(UnstableApi::class)

package com.techpalle.rythm.playback

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.techpalle.rythm.MainActivity
import com.techpalle.rythm.R
import com.techpalle.rythm.RythmApp

/**
 * Owns the ExoPlayer instances for the whole process. The UI only talks to it
 * through MediaController, so playback survives activity recreation and swipe-away.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var engine: PlaybackEngine? = null
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "service onCreate")

        // Use the app's waveform mark for the media notification (and the media button/
        // Android Auto session icon) instead of media3's stock music note. If an OEM build
        // rejects the custom provider, fall back to media3's default rather than killing the
        // service (which would close the app).
        runCatching {
            val notificationProvider = DefaultMediaNotificationProvider(this)
            notificationProvider.setSmallIcon(R.drawable.ic_notification)
            setMediaNotificationProvider(notificationProvider)
        }

        val container = (application as RythmApp).container
        val createdEngine = PlaybackEngine(
            context = this,
            sortPreferences = container.sortPreferences,
            playTracker = container.playTracker,
        )
        engine = createdEngine

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val createdSession = MediaSession.Builder(this, createdEngine.player)
            .setId("rythm_session")
            .setSessionActivity(openApp)
            .setBitmapLoader(RythmBitmapLoader(this))
            .build()
        session = createdSession
        createdEngine.onSwapSessionPlayer = { _, newPlayer ->
            createdSession.setPlayer(newPlayer)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        Log.d(TAG, "service onTaskRemoved")
        engine?.saveSnapshotForTaskRemoval()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        Log.d(TAG, "service onDestroy")
        session?.release()
        engine?.release()
        session = null
        engine = null
        super.onDestroy()
    }

    private companion object {
        const val TAG = "RythmPlayback"
    }
}
