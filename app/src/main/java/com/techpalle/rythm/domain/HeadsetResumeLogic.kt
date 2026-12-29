package com.techpalle.rythm.domain

/** Pure decision logic for Settings > Playback > Resume on headset connect. */
object HeadsetResumeLogic {
    fun shouldResumeOnConnect(
        enabled: Boolean,
        pausedByOutputDisconnect: Boolean,
        userPausedManually: Boolean,
        isPlaying: Boolean,
        playWhenReady: Boolean,
        hasQueue: Boolean,
        inCall: Boolean,
    ): Boolean {
        return enabled &&
            pausedByOutputDisconnect &&
            !userPausedManually &&
            !isPlaying &&
            !playWhenReady &&
            hasQueue &&
            !inCall
    }
}
