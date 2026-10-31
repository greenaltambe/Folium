package com.greenaltambe.folium

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.greenaltambe.folium.ui.FoliumApp
import com.greenaltambe.folium.ui.theme.FoliumTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FoliumTheme {
                FoliumApp()
            }
        }
    }
}