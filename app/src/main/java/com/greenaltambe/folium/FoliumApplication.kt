package com.greenaltambe.folium

import android.app.Application
import androidx.work.ExistingWorkPolicy
import com.greenaltambe.folium.data.AppContainer
import com.greenaltambe.folium.data.ReviewReminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Application class for Folium.
 * Initializes the app container.
 */
class FoliumApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // one lost, as after a forced stop, is arranged again
        CoroutineScope(Dispatchers.IO).launch {
            val preferences = container.readerPreferencesRepository
            if (preferences.remindFlow.first()) ReviewReminder.schedule(
                this@FoliumApplication, preferences.remindHourFlow.first(),
                ExistingWorkPolicy.KEEP,
            )
        }
    }
}