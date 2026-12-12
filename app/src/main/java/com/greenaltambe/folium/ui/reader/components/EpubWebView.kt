package com.greenaltambe.folium.ui.reader.components

import androidx.compose.runtime.getValue
import android.annotation.SuppressLint
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import com.greenaltambe.folium.data.preferences.ReaderPreferences
import com.greenaltambe.folium.ui.reader.BookWebViewClient
import com.greenaltambe.folium.ui.reader.ReaderLocation
import com.greenaltambe.folium.ui.reader.buildReadProgressScript
import com.greenaltambe.folium.ui.reader.buildReaderCss
import com.greenaltambe.folium.ui.reader.buildRestoreProgressScript
import com.greenaltambe.folium.ui.reader.buildScrollToFragmentScript
import com.greenaltambe.folium.ui.reader.buildStyleInjectionScript

internal class WebViewBridgeState {
    var loadedUrl: String? = null
    var appliedPreferences: ReaderPreferences? = null
    var isPageLoaded: Boolean = false
    var handledNavigationId: Int = -1

    // plain field (not Compose state): only read from callbacks, so setting it must not recompose
    var webView: WebView? = null
}

@SuppressLint("ClickableViewAccessibility")
@Composable
internal fun EpubWebView(
    assetLoader: WebViewAssetLoader,
    chapterUrl: String,
    chapterIndex: Int,
    pendingFragment: String?,
    initialProgress: Double,
    navigationId: Int,
    onInternalLinkClicked: (String, String?) -> Unit,
    onSaveProgress: (ReaderLocation) -> Unit,
    languageTag: String,
    preferences: ReaderPreferences,
    onToggleChrome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestPreferences by rememberUpdatedState(preferences)
    val latestFragment by rememberUpdatedState(pendingFragment)
    val latestProgress by rememberUpdatedState(initialProgress)
    val latestNavigationId by rememberUpdatedState(navigationId)
    val latestOnToggleChrome by rememberUpdatedState(onToggleChrome)
    val bridgeState = remember { WebViewBridgeState() }

    // On ON_PAUSE (Home, app switch, screen off) read the scroll progress and log the location.
    val latestChapterIndex by rememberUpdatedState(chapterIndex)
    val latestOnSaveProgress by rememberUpdatedState(onSaveProgress)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            // skip if the page is not loaded yet: progress would read 0.0 and overwrite the real one
            if (event == Lifecycle.Event.ON_PAUSE && bridgeState.isPageLoaded) {
                val chapter = latestChapterIndex
                bridgeState.webView?.evaluateJavascript(buildReadProgressScript()) { result ->
                    val location = ReaderLocation(
                        chapterIndex = chapter,
                        chapterProgress = result?.toDoubleOrNull() ?: 0.0,
                    )
                    Log.d("ReaderLocation", "ON_PAUSE: $location")
                    latestOnSaveProgress(location)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // On Back, the WebView is destroyed with the screen, so the progress has to be read and saved
    // BEFORE the back press goes through: intercept it, save, then replay it.
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    DisposableEffect(backDispatcher) {
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val chapter = latestChapterIndex
                val view = bridgeState.webView

                // disable first so the replayed back press is not intercepted again
                isEnabled = false
                if (view == null || !bridgeState.isPageLoaded) {
                    backDispatcher?.onBackPressed()
                    return
                }
                view.evaluateJavascript(buildReadProgressScript()) { result ->
                    latestOnSaveProgress(
                        ReaderLocation(chapter, result?.toDoubleOrNull() ?: 0.0)
                    )
                    backDispatcher?.onBackPressed()
                }
            }
        }
        backDispatcher?.addCallback(callback)
        onDispose { callback.remove() }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                bridgeState.webView = this
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )

                webViewClient = BookWebViewClient(
                    assetLoader, onInternalLinkClicked, onPageFinished = { webView ->
                        bridgeState.isPageLoaded = true
                        val currentPreferences = latestPreferences
                        val css = buildReaderCss(currentPreferences)

                        webView.evaluateJavascript(
                            buildStyleInjectionScript(css, languageTag), null
                        )

                        bridgeState.appliedPreferences = currentPreferences

                        // style first (it changes scrollHeight), scroll second
                        applyScrollTarget(
                            webView, bridgeState, latestNavigationId, latestFragment, latestProgress
                        )
                    })
                val gestureDetector = GestureDetector(
                    context, object : GestureDetector.SimpleOnGestureListener() {

                        override fun onDown(e: MotionEvent): Boolean {
                            return true
                        }

                        override fun onSingleTapUp(e: MotionEvent): Boolean {

                            // Check what the user tapped.
                            val hitType = this@apply.hitTestResult.type // @apply => webview.apply

                            // Ignore hyperlinks.
                            val isLink = hitType in setOf(
                                WebView.HitTestResult.SRC_ANCHOR_TYPE,
                                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
                                WebView.HitTestResult.EMAIL_TYPE,
                                WebView.HitTestResult.PHONE_TYPE,
                                WebView.HitTestResult.GEO_TYPE,
                            )

                            if (isLink) return false

                            latestOnToggleChrome()

                            return true
                        }
                    })

                setOnTouchListener { _, event ->
                    gestureDetector.onTouchEvent(event)
                    false
                }

                settings.apply {
                    @SuppressLint("SetJavaScriptEnabled")
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    loadsImagesAutomatically = true
                    defaultTextEncodingName = "utf-8"
                    allowFileAccess = false
                    allowContentAccess = false
                    useWideViewPort = false
                }
            }
        },
        update = { view ->
            // A style change on an already-loaded page reflows the text, so the scroll
            // position must be read BEFORE changing anything (including textZoom).
            val needsRestyle =
                bridgeState.isPageLoaded && bridgeState.loadedUrl == chapterUrl && bridgeState.appliedPreferences != preferences

            if (!needsRestyle) {
                view.settings.textZoom = preferences.fontScale
            }
            // null background = keep the epub's own, so leave the webview transparent
            view.setBackgroundColor(
                preferences.backgroundColor ?: android.graphics.Color.TRANSPARENT
            )

            if (bridgeState.loadedUrl != chapterUrl) {
                bridgeState.loadedUrl = chapterUrl
                bridgeState.isPageLoaded = false
                bridgeState.appliedPreferences = null

                view.loadUrl(chapterUrl)

            } else if (needsRestyle) {
                // mark applied now so repeated recompositions don't queue duplicates
                bridgeState.appliedPreferences = preferences

                // read progress -> restyle -> restore progress
                view.evaluateJavascript(buildReadProgressScript()) { result ->
                    val progress = result?.toDoubleOrNull() ?: 0.0
                    view.settings.textZoom = preferences.fontScale
                    view.evaluateJavascript(
                        buildStyleInjectionScript(buildReaderCss(preferences), languageTag), null
                    )
                    view.evaluateJavascript(buildRestoreProgressScript(progress), null)
                }
            }

            // same chapter, new anchor tap: the page is loaded, so just scroll
            if (bridgeState.isPageLoaded && bridgeState.loadedUrl == chapterUrl && bridgeState.handledNavigationId != navigationId) {
                applyScrollTarget(
                    view, bridgeState, navigationId, pendingFragment, initialProgress
                )
            }
        },
        onRelease = { releaseWebView ->
            bridgeState.webView = null
            releaseWebView.stopLoading()
            releaseWebView.removeAllViews()
            releaseWebView.destroy()
        },
    )
}

// Scrolls to the fragment if there is one (falling back to the progress if the id is missing),
// otherwise restores the progress. Marks the navigation request as handled.
private fun applyScrollTarget(
    webView: WebView,
    bridgeState: WebViewBridgeState,
    navigationId: Int,
    fragment: String?,
    progress: Double,
) {
    bridgeState.handledNavigationId = navigationId

    if (fragment.isNullOrEmpty()) {
        webView.evaluateJavascript(buildRestoreProgressScript(progress), null)
    } else {
        webView.evaluateJavascript(buildScrollToFragmentScript(fragment)) { found ->
            if (found != "true") {
                Log.w("ReaderScroll", "Fragment not found: $fragment")
                // fall back to the progress so the page is not left wherever it happened to be
                webView.evaluateJavascript(buildRestoreProgressScript(progress), null)
            }
        }
    }
}
