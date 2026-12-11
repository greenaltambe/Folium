package com.greenaltambe.folium.data.preferences

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

// This is the name of the data store
val Context.readerDataStore by preferencesDataStore(
    name = "reader_preferences"
)