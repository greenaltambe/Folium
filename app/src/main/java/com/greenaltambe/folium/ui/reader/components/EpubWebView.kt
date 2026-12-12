package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.reader.buildScrollToHighlightScript
import com.greenaltambe.folium.data.preferences.HighlightColors
import com.greenaltambe.folium.ui.reader.buildReadSelectionScript
import com.greenaltambe.folium.ui.reader.buildHighlightAtScript
import com.greenaltambe.folium.ui.reader.buildApplyHighlightsScript
import com.greenaltambe.folium.data.db.Highlight
import org.json.JSONArray
import android.widget.Toast
import android.content.Intent
import android.app.SearchManager
import com.greenaltambe.folium.ui.reader.buildShowMatchScript
import com.greenaltambe.folium.ui.reader.SearchTarget
import com.greenaltambe.folium.ui.reader.buildPagePositionScript
import org.json.JSONObject
import com.greenaltambe.folium.ui.reader.buildFootnoteScript
import androidx.compose.runtime.getValue
import android.annotation.SuppressLint
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewConfiguration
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
import com.greenaltambe.folium.ui.reader.EdgePullDetector
import com.greenaltambe.folium.ui.reader.EdgePullState
import com.greenaltambe.folium.ui.reader.ReaderLocation
import com.greenaltambe.folium.ui.reader.buildReadProgressScript
import com.greenaltambe.folium.ui.reader.buildReaderCss
import com.greenaltambe.folium.ui.reader.buildRestoreProgressScript
import com.greenaltambe.folium.ui.reader.buildScrollToFragmentScript
import com.greenaltambe.folium.ui.reader.buildStyleInjectionScript

/** Where the page is scrolled: [progress] 0 to 1, and half a screen in the same units. */
data class PagePosition(
    val progress: Double,
    val halfScreen: Double,
    val screen: Int, // of the chapter, from 1
    val screens: Int,
)

// Plain (non-Compose) state shared between the WebView callbacks and the compose code
internal class WebViewBridgeState {
    var loadedUrl: String? = null // the chapter url currently loaded (or loading)
    var appliedPreferences: ReaderPreferences? = null // the preferences last injected as css
    var isPageLoaded: Boolean = false // true after onPageFinished, false while a chapter loads
    var handledNavigationId: Int = -1 // last navigation request whose scroll target was applied
    var edgePullDetector: EdgePullDetector? = null
    var positionMoved = false
    var isReadingPosition: Boolean = false // a position read is on its way
    var appliedHighlights: Pair<List<Highlight>, List<Int>>? = null // highlights and colours last drawn

    // plain field (not Compose state): only read from callbacks, so setting it must not recompose
    var webView: WebView? = null
}

// Shows one epub chapter in a WebView: injects the reader css, restores the scroll position,
// saves progress, and handles taps and edge pulls
@SuppressLint("ClickableViewAccessibility")
@Composable
internal fun EpubWebView(
    assetLoader: WebViewAssetLoader,
    chapterUrl: String,
    chapterIndex: Int,
    pendingFragment: String?,
    pendingSearch: SearchTarget?,
    initialProgress: Double,
    navigationId: Int,
    onInternalLinkClicked: (String, String?) -> Unit,
    onSaveProgress: (ReaderLocation) -> Unit,
    onFootnote: (Footnote) -> Unit,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    languageTag: String,
    preferences: ReaderPreferences,
    onToggleChrome: () -> Unit,
    modifier: Modifier = Modifier,
    // passed in by a caller that needs to ask the page something, such as where it is scrolled
    bridgeState: WebViewBridgeState = remember { WebViewBridgeState() },
    onPositionChanged: (PagePosition) -> Unit = {},
    highlights: List<Highlight> = emptyList(), // this chapter's
    highlightColors: List<Int> = HighlightColors.defaults,
    onHighlightSelection: (start: Int, end: Int, text: String, lower: Boolean) -> Unit = { _, _, _, _ -> },
    onHighlightTapped: (id: Long, lower: Boolean) -> Unit = { _, _ -> },
    onImageTapped: (url: String) -> Unit = {},
    // optional: only needed if something wants to draw feedback while the user pulls
    onEdgePullStateChanged: (EdgePullState) -> Unit = {},
) {
    // The WebView callbacks are created once, so they read these to always see the newest values
    val latestPreferences by rememberUpdatedState(preferences)
    val latestOnInternalLinkClicked by rememberUpdatedState(onInternalLinkClicked)
    val latestOnFootnote by rememberUpdatedState(onFootnote)
    val latestOnPositionChanged by rememberUpdatedState(onPositionChanged)
    val latestHighlights by rememberUpdatedState(highlights)
    val latestHighlightColors by rememberUpdatedState(highlightColors)
    val latestOnHighlightSelection by rememberUpdatedState(onHighlightSelection)
    val latestOnHighlightTapped by rememberUpdatedState(onHighlightTapped)
    val latestOnImageTapped by rememberUpdatedState(onImageTapped)
    val latestFragment by rememberUpdatedState(pendingFragment)
    val latestSearch by rememberUpdatedState(pendingSearch)
    val latestProgress by rememberUpdatedState(initialProgress)
    val latestNavigationId by rememberUpdatedState(navigationId)
    val latestOnToggleChrome by rememberUpdatedState(onToggleChrome)
    val latestHasPreviousChapter by rememberUpdatedState(hasPreviousChapter)
    val latestHasNextChapter by rememberUpdatedState(hasNextChapter)
    val latestOnEdgePullStateChanged by rememberUpdatedState(onEdgePullStateChanged)
    val latestOnPreviousChapter by rememberUpdatedState(onPreviousChapter)
    val latestOnNextChapter by rememberUpdatedState(onNextChapter)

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
            ReaderWebView(context).apply {
                bridgeState.webView = this
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )

                webViewClient = BookWebViewClient(
                    assetLoader,
                    // a link to a footnote opens a popup; any other link is followed
                    onInternalLinkClicked = { href, fragment, url ->
                        if (fragment.isNullOrEmpty()) {
                            latestOnInternalLinkClicked(href, null)
                        } else {
                            evaluateJavascript(buildFootnoteScript(url)) { result ->
                                val text = runCatching { JSONObject(result).getString("note") }
                                    .getOrNull()
                                if (text != null) {
                                    latestOnFootnote(Footnote(text, href, fragment))
                                } else {
                                    latestOnInternalLinkClicked(href, fragment)
                                }
                            }
                        }
                    },
                    onPageFinished = { webView ->
                        bridgeState.isPageLoaded = true
                        val currentPreferences = latestPreferences
                        val css = buildReaderCss(currentPreferences)

                        webView.evaluateJavascript(
                            buildStyleInjectionScript(css, languageTag), null
                        )

                        bridgeState.appliedPreferences = currentPreferences

                        // before scrolling to a search match, which wraps text too
                        webView.evaluateJavascript(
                            buildApplyHighlightsScript(latestHighlights, latestHighlightColors), null
                        )
                        bridgeState.appliedHighlights = latestHighlights to latestHighlightColors

                        // style first (it changes scrollHeight), scroll second
                        applyScrollTarget(
                            webView, bridgeState, latestNavigationId, latestFragment, latestProgress,
                            latestSearch
                        )
                        // a page that needed no scrolling fires no scroll event, so report once here
                        reportPosition(webView, bridgeState) { latestOnPositionChanged(it) }
                    })
                // a single tap on the page (not on a link) toggles the reader chrome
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

                            // a tap while text is selected only clears the selection
                            if (isLink || isSelecting) return false

                            // a tap on a highlight opens it; anywhere else shows the bars
                            val density = resources.displayMetrics.density
                            evaluateJavascript(
                                buildHighlightAtScript(e.x / density, e.y / density)
                            ) { result ->
                                val id = result?.toLongOrNull()
                                // a picture's address arrives as a quoted json string
                                val picture = result?.takeIf { it.startsWith("\"") }
                                    ?.let { JSONArray("[$it]").getString(0) }
                                if (id != null) latestOnHighlightTapped(id, e.y > height / 2)
                                else if (picture != null) latestOnImageTapped(picture)
                                else latestOnToggleChrome()
                            }

                            return true
                        }
                    })



                setOnScrollChangeListener { _, _, _, _, _ ->
                    reportPosition(this, bridgeState) { latestOnPositionChanged(it) }
                }

                // pulling past the end/start of a chapter switches chapter
                val edgePullDetector = EdgePullDetector(
                    thresholdPx = 90f * resources.displayMetrics.density,
                    touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
                    onStateChanged = { state ->
                        latestOnEdgePullStateChanged(state)
                    },
                    onPrevious = { latestOnPreviousChapter() },
                    onNext = { latestOnNextChapter() },
                ).apply {
                    this.hasPreviousChapter = latestHasPreviousChapter
                    this.hasNextChapter = latestHasNextChapter
                }

                bridgeState.edgePullDetector = edgePullDetector

                // dragging to select must not also count as pulling to the next chapter
                onSelectionStarted = {
                    val cancel = MotionEvent.obtain(0, 0, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
                    edgePullDetector.onTouchEvent(this, cancel)
                    cancel.recycle()
                }
                onHighlight = {
                    evaluateJavascript(buildReadSelectionScript()) { result ->
                        runCatching {
                            val json = JSONObject(result)
                            latestOnHighlightSelection(
                                json.getInt("start"), json.getInt("end"), json.getString("text"),
                                json.getBoolean("lower")
                            )
                        }
                    }
                }
                onWebSearch = {
                    evaluateJavascript("window.getSelection().toString()") { result ->
                        // the result is a json string
                        val selected = runCatching { JSONArray("[$result]").getString(0) }
                            .getOrDefault("")
                        if (selected.isNotBlank()) {
                            val intent = Intent(Intent.ACTION_WEB_SEARCH)
                                .putExtra(SearchManager.QUERY, selected.trim())
                            runCatching { context.startActivity(intent) }.onFailure {
                                Toast.makeText(context, "No app can search", Toast.LENGTH_SHORT)
                                    .show()
                            }
                        }
                    }
                }

                // feed every touch to both detectors, but never consume it so the page still scrolls
                setOnTouchListener { view, event ->
                    gestureDetector.onTouchEvent(event)
                    if (!isSelecting) edgePullDetector.onTouchEvent(view, event)
                    false
                }

                // the page is locked down: scripts only for our injected helpers, no file access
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
            // keep the edge pull detector in sync with whether prev/next chapters exist
            bridgeState.edgePullDetector?.apply {
                this.hasPreviousChapter = latestHasPreviousChapter
                this.hasNextChapter = latestHasNextChapter
            }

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
                bridgeState.appliedHighlights = null

                view.loadUrl(chapterUrl)

            } else if (needsRestyle && bridgeState.appliedPreferences?.copy(
                    backgroundColor = preferences.backgroundColor,
                    textColor = preferences.textColor,
                ) == preferences
            ) {
                // only the colours differ: nothing reflows, so just swap the css
                bridgeState.appliedPreferences = preferences
                view.evaluateJavascript(
                    buildStyleInjectionScript(buildReaderCss(preferences), languageTag), null
                )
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

            // highlights added or removed (or only now loaded) on the page being shown
            val drawn = highlights to highlightColors
            if (bridgeState.isPageLoaded && bridgeState.loadedUrl == chapterUrl && bridgeState.appliedHighlights != drawn) {
                bridgeState.appliedHighlights = drawn
                view.evaluateJavascript(buildApplyHighlightsScript(highlights, highlightColors), null)
            }

            // same chapter, new anchor tap: the page is loaded, so just scroll
            if (bridgeState.isPageLoaded && bridgeState.loadedUrl == chapterUrl && bridgeState.handledNavigationId != navigationId) {
                applyScrollTarget(
                    view, bridgeState, navigationId, pendingFragment, initialProgress, pendingSearch
                )
            }
        },
        // free the WebView when it leaves the composition
        onRelease = { releaseWebView ->
            bridgeState.webView = null
            releaseWebView.stopLoading()
            releaseWebView.removeAllViews()
            releaseWebView.destroy()
        },
    )
}

// Scrolling fires many events, so only one read runs at a time
internal fun reportPosition(
    webView: WebView,
    bridgeState: WebViewBridgeState,
    onPosition: (PagePosition) -> Unit,
) {
    if (!bridgeState.isPageLoaded) return
    if (bridgeState.isReadingPosition) {
        bridgeState.positionMoved = true // read again once this one is back
        return
    }
    bridgeState.isReadingPosition = true
    webView.evaluateJavascript(buildPagePositionScript()) { result ->
        bridgeState.isReadingPosition = false
        if (bridgeState.positionMoved) {
            bridgeState.positionMoved = false
            reportPosition(webView, bridgeState, onPosition)
        }
        runCatching {
            val json = JSONObject(result)
            PagePosition(
                json.getDouble("progress"),
                json.getDouble("halfScreen"),
                json.getInt("screen"),
                json.getInt("screens"),
            )
        }.getOrNull()?.let(onPosition)
    }
}

// Scrolls to the fragment if there is one (falling back to the progress if the id is missing),
// otherwise restores the progress. Marks the navigation request as handled.
private fun applyScrollTarget(
    webView: WebView,
    bridgeState: WebViewBridgeState,
    navigationId: Int,
    fragment: String?,
    progress: Double,
    search: SearchTarget?,
) {
    bridgeState.handledNavigationId = navigationId

    // always runs: with no query it just removes an old search highlight
    val match = search?.takeIf { it.highlightId == null }
    webView.evaluateJavascript(buildShowMatchScript(match)) { found ->
        // if the match cannot be located, at least start the chapter from the top
        if (match != null && found != "true") {
            webView.evaluateJavascript(buildRestoreProgressScript(progress), null)
        }
    }
    search?.highlightId?.let { id ->
        webView.evaluateJavascript(buildScrollToHighlightScript(id)) { found ->
            if (found != "true") {
                webView.evaluateJavascript(buildRestoreProgressScript(progress), null)
            }
        }
    }
    if (search != null) return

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
