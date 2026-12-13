package com.techpalle.rythm

import android.content.Context
import com.techpalle.rythm.data.MediaStoreMusicRepository
import com.techpalle.rythm.domain.repository.MusicRepository

/**
 * Manual constructor injection. One instance lives for the process, so UI can be
 * replaced without touching data or playback wiring.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val musicRepository: MusicRepository = MediaStoreMusicRepository(appContext)
}
