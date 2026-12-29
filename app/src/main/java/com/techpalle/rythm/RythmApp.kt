package com.techpalle.rythm

import android.app.Application

class RythmApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    companion object {
        /**
         * True once a MainActivity has been created in this process. Combined
         * with savedInstanceState it distinguishes a fresh launch (including
         * after task swipe or process death) from rotation.
         */
        @Volatile
        var activityCreatedInProcess: Boolean = false
    }
}
