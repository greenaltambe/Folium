package com.greenaltambe.folium

import android.app.Application
import com.greenaltambe.folium.data.AppContainer

class FoliumApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}