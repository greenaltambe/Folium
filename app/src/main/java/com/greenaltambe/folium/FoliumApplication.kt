package com.greenaltambe.folium

import android.app.Application
import com.greenaltambe.folium.data.AppContainer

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
    }
}