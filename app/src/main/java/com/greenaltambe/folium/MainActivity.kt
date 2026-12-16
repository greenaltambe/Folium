package com.greenaltambe.folium

import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.Dispatchers
import androidx.webkit.WebViewStartUpConfig
import androidx.webkit.WebViewCompat
import com.greenaltambe.folium.ui.theme.Motion
import androidx.compose.runtime.LaunchedEffect
import com.greenaltambe.folium.ui.theme.appDark
import androidx.compose.runtime.DisposableEffect
import androidx.activity.SystemBarStyle
import android.graphics.Color
import android.content.Intent
import android.view.KeyEvent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.greenaltambe.folium.ui.FoliumApp
import com.greenaltambe.folium.ui.theme.FoliumTheme

class MainActivity : ComponentActivity() {
    companion object {
        const val OPEN_WORDS = "open_words"
    }

    // set by the reader while a book is open: true if it used the volume key
    var onVolumeKey: ((up: Boolean, pressed: Boolean) -> Boolean)? = null

    // set when a reminder was tapped, until the words have been shown
    private var wordsAsked by mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(OPEN_WORDS, false)) wordsAsked = true
        takeBook(intent)
    }

    // "Open with Folium"; not again when brought back from the list of recent apps
    private fun takeBook(intent: Intent) {
        if (intent.action != Intent.ACTION_VIEW) return
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val uri = intent.data ?: return
        (application as FoliumApplication).container.incomingBooks.take(uri)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
        if (up || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            // holding a key counts once
            val pressed = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
            if (onVolumeKey?.invoke(up, pressed) == true) return true
        }
        return super.dispatchKeyEvent(event)
    }

    // other devices' changes come in as the app opens, and this one's go out as it is left
    override fun onStart() {
        super.onStart()
        syncSoon()
    }

    override fun onStop() {
        super.onStop()
        syncSoon(gap = 30_000L)
    }

    private fun syncSoon(gap: Long = 2 * 60_000L) {
        val syncer = (application as FoliumApplication).container.syncer
        lifecycleScope.launch { syncer.auto(gap) }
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
        // not again when the screen is only being remade
        if (savedInstanceState == null && intent.getBooleanExtra(OPEN_WORDS, false)) {
            wordsAsked = true
        }
        if (savedInstanceState == null) takeBook(intent)
        readyPages()
        setContent {
            // the clock and the like are drawn to suit the app, which need not be as the phone is
            val dark = appDark()
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(
                        Color.argb(0xe6, 0xff, 0xff, 0xff), Color.argb(0x80, 0x1b, 0x1b, 0x1b),
                    ) { dark },
                )
                onDispose {}
            }
            val preferences = (application as FoliumApplication).container.readerPreferencesRepository
            LaunchedEffect(preferences) { preferences.extraMotionFlow.collect { Motion.extras = it } }
            FoliumTheme {
                FoliumApp(wordsAsked = wordsAsked, onWordsShown = { wordsAsked = false })
            }
        }
    }

    // the first page view made has the whole web engine to start, which holds up the first book
    // opened. It is started ahead instead, once the screen is up and mostly out of its way
    @OptIn(WebViewCompat.ExperimentalAsyncStartUp::class)
    private fun readyPages() {
        window.decorView.post {
            WebViewCompat.startUpWebView(
                applicationContext,
                WebViewStartUpConfig.Builder(Dispatchers.IO.asExecutor()).build(),
                WebViewCompat.WebViewStartUpCallback { },
            )
        }
    }
}
