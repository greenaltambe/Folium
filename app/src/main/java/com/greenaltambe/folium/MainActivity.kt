package com.greenaltambe.folium

import android.view.KeyEvent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.greenaltambe.folium.ui.FoliumApp
import com.greenaltambe.folium.ui.theme.FoliumTheme

class MainActivity : ComponentActivity() {
    // set by the reader while a book is open: true if it used the volume key
    var onVolumeKey: ((up: Boolean, pressed: Boolean) -> Boolean)? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
        if (up || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            // holding a key counts once
            val pressed = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
            if (onVolumeKey?.invoke(up, pressed) == true) return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        val view = window.decorView

        WindowInsetsControllerCompat(window, view).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        enableEdgeToEdge()
        setContent {
            FoliumTheme {
                FoliumApp()
            }
        }
    }
}