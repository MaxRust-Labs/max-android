package dev.maxgram.app

import android.app.Application
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.rust.MaxRepository

class MaxGramApplication : Application() {
    lateinit var preferences: AppPreferences
        private set

    lateinit var repository: MaxRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        repository = MaxRepository(this, preferences)
    }
}
