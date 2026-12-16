package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.reader.buildWordContextScript
import com.greenaltambe.folium.ui.reader.buildScrollToImageScript
import com.greenaltambe.folium.data.dictionary.cleanWord
import androidx.compose.runtime.mutableStateOf
import com.greenaltambe.folium.ui.reader.buildScrollScreenScript
import com.greenaltambe.folium.data.preferences.TapPreferences
import com.greenaltambe.folium.data.preferences.TapAction
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.atan2
import android.view.VelocityTracker
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.setValue
import com.greenaltambe.folium.data.preferences.TurnAnimation
import kotlin.math.abs
import com.greenaltambe.folium.ui.reader.buildTurnPageScript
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
    // a tap outside the page, as fractions of the screen, is handled the same as one on it
    var tapAt: ((x: Float, y: Float) -> Unit)? = null
    var turn: ((step: Int) -> Unit)? = null // one page on or back

    var touching = false // a finger is on the page
    // the reading ruler has first say on a tap; true if it took it
    var rulerTap: ((y: Float) -> Boolean)? = null
    // while reading aloud: a tap plays or pauses, and dragging up or down moves the sentence
    var speechTap: (() -> Unit)? = null
    var speechDrag: ((steps: Int) -> Unit)? = null
    var speechDragEnd: (() -> Unit)? = null

    // where the selected text is on the screen, for the bar of actions; this one is Compose state
    var selection by mutableStateOf<android.graphics.Rect?>(null)

    var loadedUrl: String? = null // the chapter url currently loaded (or loading)
    var appliedPreferences: ReaderPreferences? = null // the preferences last injected as css
    var shownOnce = false // the first page of the book has been seen
    var isPageLoaded: Boolean = false // true after onPageFinished, false while a chapter loads
    var seen: PagePosition? = null // the last reading of the page; null once it has been moved
    var onSeen: (() -> Unit)? = null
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
    taps: TapPreferences,
    onTapAction: (TapAction) -> Unit, // all but turning pages, which happens here
    modifier: Modifier = Modifier,
    chromeShown: Boolean = false, // a tap or swipe on the page then only puts the bars away
    // passed in by a caller that needs to ask the page something, such as where it is scrolled
    bridgeState: WebViewBridgeState = remember { WebViewBridgeState() },
    onPositionChanged: (PagePosition) -> Unit = {},
    highlights: List<Highlight> = emptyList(), // this chapter's
    highlightColors: List<Int> = HighlightColors.defaults,
    onHighlightSelection: (start: Int, end: Int, text: String, lower: Boolean) -> Unit = { _, _, _, _ -> },
    onHighlightTapped: (id: Long, lower: Boolean) -> Unit = { _, _ -> },
    onImageTapped: (url: String) -> Unit = {},
    onWordPicked: (word: String, sentence: String) -> Unit = { _, _ -> },
    defineOnLongPress: Boolean = false,
    brightnessSwipe: Boolean = false, // along the left edge of the screen
    onBrightnessSwipe: (by: Float) -> Unit = {}, // as a share of the page's height, up is more
    onBrightnessSwipeEnd: () -> Unit = {},
    onShown: () -> Unit = {}, // a chapter is ready to be seen
    // nothing is over the page, so the one before may be pictured ahead of time
    mayPeek: Boolean = false,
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
    val latestOnWordPicked by rememberUpdatedState(onWordPicked)
    val latestDefineOnLongPress by rememberUpdatedState(defineOnLongPress)
    val latestBrightnessSwipe by rememberUpdatedState(brightnessSwipe)
    val latestOnBrightnessSwipe by rememberUpdatedState(onBrightnessSwipe)
    val latestOnBrightnessSwipeEnd by rememberUpdatedState(onBrightnessSwipeEnd)
    val latestOnShown by rememberUpdatedState(onShown)
    val latestMayPeek by rememberUpdatedState(mayPeek)
    val latestFragment by rememberUpdatedState(pendingFragment)
    val latestSearch by rememberUpdatedState(pendingSearch)
    val latestProgress by rememberUpdatedState(initialProgress)
    val latestNavigationId by rememberUpdatedState(navigationId)
    val latestOnToggleChrome by rememberUpdatedState(onToggleChrome)
    val latestTaps by rememberUpdatedState(taps)
    val latestOnTapAction by rememberUpdatedState(onTapAction)
    val latestChromeShown by rememberUpdatedState(chromeShown)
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
                        atEnd = bridgeState.seen?.let { it.screen >= it.screens } == true,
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
                        ReaderLocation(
                            chapter, result?.toDoubleOrNull() ?: 0.0,
                            atEnd = bridgeState.seen?.let { it.screen >= it.screens } == true,
                        )
                    )
                    backDispatcher?.onBackPressed()
                }
            }
        }
        backDispatcher?.addCallback(callback)
        onDispose { callback.remove() }
    }

    val turner = remember { PageTurner() }
    DisposableEffect(turner) { onDispose { turner.close() } }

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
                        val url = bridgeState.loadedUrl
                        val currentPreferences = latestPreferences
                        val css = buildReaderCss(currentPreferences)

                        webView.evaluateJavascript(
                            buildStyleInjectionScript(css, languageTag, currentPreferences.paged),
                            null
                        )

                        // the text moves again as its font arrives, so wait before placing it
                        whenFontsReady(webView) {
                            // another chapter may have been asked for meanwhile
                            if (bridgeState.loadedUrl != url) return@whenFontsReady
                            bridgeState.isPageLoaded = true
                            bridgeState.appliedPreferences = currentPreferences

                            // before scrolling to a search match, which wraps text too
                            webView.evaluateJavascript(
                                buildApplyHighlightsScript(latestHighlights, latestHighlightColors),
                                null
                            )
                            bridgeState.appliedHighlights = latestHighlights to latestHighlightColors

                            // style first (it changes scrollHeight), scroll second
                            applyScrollTarget(
                                webView, bridgeState, latestNavigationId, latestFragment,
                                latestProgress, latestSearch
                            )
                            // a page that needed no scrolling fires no scroll event: report once
                            reportPosition(webView, bridgeState) { latestOnPositionChanged(it) }
                            // shown only once it is in its final shape
                            webView.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
                                override fun onComplete(requestId: Long) {
                                    if (bridgeState.loadedUrl != url) return
                                    // a page turn takes a picture of this, so then it cannot fade
                                    if (turner.isBusy) webView.alpha = 1f
                                    // the first page comes up gently, out of the loading
                                    else webView.animate().alpha(1f).setDuration(
                                        if (bridgeState.shownOnce) FADE_IN_MS else FIRST_FADE_IN_MS
                                    )
                                    bridgeState.shownOnce = true
                                    latestOnShown()
                                    // a turn into this chapter can move now it is in place
                                    turner.arrived(webView)
                                }
                            })
                        }
                    })
                // pages mode: one page on or back, and into the next chapter past its ends
                fun movePage(step: Int) {
                    bridgeState.seen = null
                    val script = if (latestPreferences.paged) buildTurnPageScript(step)
                    else buildScrollScreenScript(step)
                    evaluateJavascript(script) { moved ->
                        if (moved == "true") {
                            turner.arrived(this)
                            reportPosition(this, bridgeState) { latestOnPositionChanged(it) }
                        } else if (step > 0 && latestHasNextChapter) {
                            latestOnNextChapter() // the old page stays up until this one loads
                        } else if (step < 0 && latestHasPreviousChapter) {
                            latestOnPreviousChapter()
                        } else {
                            turner.close() // the first or last page of the book
                        }
                    }
                }

                // With the bars up, the picture of the screen would carry them along
                fun animates() = latestPreferences.paged && !latestChromeShown &&
                        latestPreferences.turnAnimation != TurnAnimation.NONE

                var grab = 0.8f // where across the page the finger went down, 0 to 1

                var waitingTurns = 0 // taps made while a page was still turning; back is negative

                fun mark(seen: PagePosition) = PageMark(
                    latestChapterIndex, seen.screen, seen.screens,
                    look = listOf(latestPreferences, latestHighlights, width, height).hashCode(),
                )

                fun beginTurn(step: Int, quick: Boolean = false, held: Boolean = false) = turner.begin(
                    view = this,
                    step = step,
                    style = latestPreferences.turnAnimation,
                    lasting = latestPreferences.turnMillis,
                    vertical = latestPreferences.turnVertical,
                    paper = latestPreferences.backgroundColor ?: android.graphics.Color.WHITE,
                    grab = grab,
                    move = ::movePage,
                    quick = quick,
                    held = held,
                    here = bridgeState.seen?.let(::mark),
                )

                // once the reader has rested on a page, the one before is pictured
                val peek = Runnable {
                    val seen = bridgeState.seen ?: return@Runnable
                    if (latestMayPeek && latestPreferences.paged && animates() &&
                        bridgeState.isPageLoaded && !bridgeState.touching && !isSelecting &&
                        hasWindowFocus() // not while a sheet is up
                    ) {
                        turner.peek(
                            this, mark(seen),
                            latestPreferences.backgroundColor ?: android.graphics.Color.WHITE,
                        ) { step -> evaluateJavascript(buildTurnPageScript(step), null) }
                    }
                }
                bridgeState.onSeen = {
                    removeCallbacks(peek)
                    postDelayed(peek, PEEK_AFTER_MS)
                }

                // a turn made by a tap
                fun turnPage(step: Int) {
                    if (!bridgeState.isPageLoaded || turner.isReturning) return
                    if (!animates()) {
                        waitingTurns = 0
                        turner.finishNow()
                        movePage(step)
                    } else if (turner.isBusy) {
                        // every tap gets its turn: this one waits, and the one showing speeds up
                        waitingTurns = (waitingTurns + step).coerceIn(-5, 5)
                        turner.hurry()
                    } else {
                        waitingTurns = 0
                        beginTurn(step)
                        turner.release(finish = true)
                    }
                }

                turner.onFinished = {
                    if (waitingTurns != 0 && animates()) {
                        val step = waitingTurns.sign
                        waitingTurns -= step
                        beginTurn(step, quick = true)
                        if (waitingTurns != 0) turner.hurry()
                        turner.release(finish = true)
                    }
                }

                // where on the whole screen, as fractions, a tap landed
                fun tapAt(x: Float, y: Float) {
                    val taps = latestTaps
                    // with the bars up, a tap only puts them away
                    if (latestChromeShown) latestOnToggleChrome()
                    else if (bridgeState.speechTap != null) bridgeState.speechTap?.invoke()
                    else if (bridgeState.rulerTap?.invoke(y) == true) Unit
                    else if (taps.onCorner(x, y)) latestOnTapAction(TapAction.BOOKMARK)
                    else if (!latestPreferences.paged && !taps.inScroll) latestOnToggleChrome()
                    else when (val action = taps.actionAt(x, y)) {
                        TapAction.PREVIOUS_PAGE -> turnPage(-1)
                        TapAction.NEXT_PAGE -> turnPage(1)
                        TapAction.NONE -> Unit
                        else -> latestOnTapAction(action)
                    }
                }
                bridgeState.tapAt = ::tapAt
                bridgeState.turn = ::turnPage
                onSelectionBounds = { bounds ->
                    bridgeState.selection = bounds?.let {
                        val at = IntArray(2).also(::getLocationInWindow)
                        android.graphics.Rect(it).apply { offset(at[0], at[1]) }
                    }
                }

                // a single tap on the page (not on a link) toggles the reader chrome
                val gestureDetector = GestureDetector(
                    context, object : GestureDetector.SimpleOnGestureListener() {

                        override fun onDown(e: MotionEvent): Boolean {
                            return true
                        }

                        // quick taps in a row would count as double taps and be lost
                        override fun onDoubleTapEvent(e: MotionEvent): Boolean =
                            (latestPreferences.paged || latestTaps.inScroll || bridgeState.rulerTap != null ||
                                    bridgeState.speechTap != null) &&
                                    e.actionMasked == MotionEvent.ACTION_UP &&
                                    onSingleTapUp(e)

                        override fun onSingleTapUp(e: MotionEvent): Boolean {
                            // a turn from mid height would fold dead straight, like a blind
                            if (abs(grab - 0.5f) < 0.2f) grab = 0.75f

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
                                // while reading aloud a tap is for the voice, highlighted or not
                                if (id != null && bridgeState.speechTap == null) {
                                    latestOnHighlightTapped(id, e.y > height / 2)
                                } else if (picture != null) latestOnImageTapped(picture)
                                else {
                                    val at = IntArray(2).also(::getLocationInWindow)
                                    tapAt(
                                        (at[0] + e.x) / rootView.width,
                                        (at[1] + e.y) / rootView.height,
                                    )
                                }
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
                onDefine = {
                    evaluateJavascript(buildWordContextScript()) { result ->
                        runCatching {
                            val json = JSONObject(result)
                            val word = cleanWord(json.getString("word"))
                            if (word.isNotEmpty()) {
                                latestOnWordPicked(word, json.getString("sentence"))
                            }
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

                // In pages mode a swipe drags the page with it
                var downX = 0f
                var downY = 0f
                var swiping = false // one finger, not yet ruled out
                var setOff = false // the finger has moved from where it went down
                var dragStep = 0 // the way the drag is turning, 0 until it is one
                var animating = false
                var turned = false // with no animation, the drag has already turned the page
                var progress = 0f
                val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
                var velocity: VelocityTracker? = null
                var lean = 0f
                fun endDrag(finish: Boolean) {
                    if (dragStep == 0) return
                    if (animating) turner.release(finish)
                    else if (finish && !turned) turnPage(dragStep)
                    dragStep = 0
                }

                var selectedBefore = false // text was already selected as this touch began

                var fromEdge = false // the finger went down where brightness is changed
                var dimming = false // and is now changing it
                var lastY = 0f
                var choosing = false // a finger is moving the sentence being read

                var dismissing = false // this touch began with the bars up
                var dismissed = false // and has put them away

                // feed every touch to both detectors; only a page drag is kept from the WebView
                setOnTouchListener { view, event ->
                    // with the bars up, a whole touch only puts them away: nothing scrolls, turns
                    // or opens
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                        dismissing = latestChromeShown
                        dismissed = false
                        downX = event.rawX
                        downY = event.rawY
                    }
                    if (dismissing) {
                        val tapped = event.actionMasked == MotionEvent.ACTION_UP
                        val swiped = event.actionMasked == MotionEvent.ACTION_MOVE &&
                                hypot(event.rawX - downX, event.rawY - downY) > slop
                        if (!dismissed && (tapped || swiped)) {
                            dismissed = true
                            latestOnToggleChrome()
                        }
                        return@setOnTouchListener true
                    }
                    gestureDetector.onTouchEvent(event)
                    val paged = latestPreferences.paged
                    if (!isSelecting && !paged && !dimming && !choosing) edgePullDetector.onTouchEvent(view, event)
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            bridgeState.touching = true
                            dimming = false
                            choosing = false
                            fromEdge = latestBrightnessSwipe && event.rawX < view.rootView.width * 0.1f
                        }

                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> bridgeState.touching = false
                    }

                    // the finger is followed on the screen, whatever the view is doing
                    val vertical = latestPreferences.turnVertical
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    val along = if (vertical) dy else dx
                    val across = if (vertical) dx else dy
                    velocity?.addMovement(event)

                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            selectedBefore = isSelecting
                            lean = 0f
                            downX = event.rawX
                            downY = event.rawY
                            grab = if (vertical) event.x / view.width else event.y / view.height
                            swiping = true
                            setOff = false
                            dragStep = 0
                            turned = false
                            velocity?.recycle()
                            velocity = VelocityTracker.obtain().apply { addMovement(event) }
                            // ahead of any drag, so the page can move the moment it starts
                            if (paged && animates() && bridgeState.isPageLoaded) {
                                turner.prepare(this)
                            }
                        }

                        MotionEvent.ACTION_POINTER_DOWN -> {
                            swiping = false
                            endDrag(finish = false)
                        }

                    }
                    // a long press that selected one word looks it up, if chosen. The selection
                    // stays, so it can still be highlighted or stretched afterwards
                    if (event.actionMasked == MotionEvent.ACTION_UP && dragStep == 0 &&
                        latestDefineOnLongPress && !selectedBefore
                    ) {
                        view.postDelayed({
                            if (isSelecting) evaluateJavascript(buildWordContextScript()) {
                                runCatching {
                                    val json = JSONObject(it)
                                    val word = cleanWord(json.getString("word"))
                                    if (word.isNotEmpty() && ' ' !in word) {
                                        latestOnWordPicked(word, json.getString("sentence"))
                                    }
                                }
                            }
                        }, 80)
                    }
                    // up and down from the left edge sets the brightness, not the page
                    if (fromEdge && !dimming && event.actionMasked == MotionEvent.ACTION_MOVE &&
                        !isSelecting && dragStep == 0 && event.pointerCount == 1 &&
                        abs(dy) > slop && abs(dy) > abs(dx) * 1.5f
                    ) {
                        dimming = true
                        swiping = false
                        lastY = event.rawY
                        val cancel = MotionEvent.obtain(event)
                        cancel.action = MotionEvent.ACTION_CANCEL
                        view.onTouchEvent(cancel)
                        if (!paged) edgePullDetector.onTouchEvent(view, cancel)
                        cancel.recycle()
                    }
                    if (dimming) {
                        if (event.actionMasked == MotionEvent.ACTION_MOVE) {
                            latestOnBrightnessSwipe((lastY - event.rawY) / view.height)
                            lastY = event.rawY
                        } else if (event.actionMasked == MotionEvent.ACTION_UP ||
                            event.actionMasked == MotionEvent.ACTION_CANCEL
                        ) {
                            dimming = false
                            latestOnBrightnessSwipeEnd()
                        }
                        return@setOnTouchListener true
                    }
                    // reading aloud: up and down moves the sentence instead of the page
                    if (bridgeState.speechDrag != null && !choosing &&
                        event.actionMasked == MotionEvent.ACTION_MOVE && !isSelecting &&
                        dragStep == 0 && event.pointerCount == 1 &&
                        abs(dy) > slop && abs(dy) > abs(dx) * 1.2f
                    ) {
                        choosing = true
                        swiping = false
                        lastY = downY
                        val cancel = MotionEvent.obtain(event)
                        cancel.action = MotionEvent.ACTION_CANCEL
                        view.onTouchEvent(cancel)
                        if (!paged) edgePullDetector.onTouchEvent(view, cancel)
                        cancel.recycle()
                    }
                    if (choosing) {
                        if (event.actionMasked == MotionEvent.ACTION_MOVE) {
                            // a sentence for every so far the finger goes
                            val each = 36 * resources.displayMetrics.density
                            val steps = ((event.rawY - lastY) / each).toInt()
                            if (steps != 0) {
                                lastY += steps * each
                                bridgeState.speechDrag?.invoke(steps)
                            }
                        } else if (event.actionMasked == MotionEvent.ACTION_UP ||
                            event.actionMasked == MotionEvent.ACTION_CANCEL
                        ) {
                            choosing = false
                            bridgeState.speechDragEnd?.invoke()
                        }
                        return@setOnTouchListener true
                    }
                    when (event.actionMasked) {

                        MotionEvent.ACTION_MOVE -> {
                            // a long hold starts a selection instead. The WebView does not say so
                            // until the finger lifts, so a finger that rested that long before
                            // setting off is taken to be drawing the selection, not turning
                            if (!setOff && hypot(dx, dy) > slop) {
                                setOff = true
                                if (event.eventTime - event.downTime >=
                                    ViewConfiguration.getLongPressTimeout()
                                ) swiping = false
                            }
                            if (paged && swiping && dragStep == 0 && !isSelecting &&
                                abs(along) > slop && abs(along) > abs(across) / 2 &&
                                bridgeState.isPageLoaded && !turner.isReturning
                            ) {
                                dragStep = if (along < 0) 1 else -1
                                animating = animates()
                                progress = 0f
                                // the WebView must not go on to treat this as a long press
                                val cancel = MotionEvent.obtain(event)
                                cancel.action = MotionEvent.ACTION_CANCEL
                                view.onTouchEvent(cancel)
                                cancel.recycle()
                                waitingTurns = 0 // the finger takes over
                                if (animating) beginTurn(dragStep, held = true)
                            }
                            if (dragStep != 0) {
                                val length = if (vertical) view.height else view.width
                                progress = (-dragStep * along / length).coerceIn(0f, 1f)
                                // moving across as well leans the curl after the finger
                                lean = atan2(-across, abs(along) + length / 4f)
                                if (animating) turner.drag(progress, lean)
                                // nothing to follow the finger with, so do not wait for it to lift
                                else if (!turned && -dragStep * along >
                                    SWIPE_FAR * resources.displayMetrics.density
                                ) {
                                    turned = true
                                    turnPage(dragStep)
                                }
                                return@setOnTouchListener true
                            }
                        }

                        MotionEvent.ACTION_UP -> if (dragStep != 0) {
                            velocity?.computeCurrentVelocity(1000)
                            val speed = velocity?.let { if (vertical) it.yVelocity else it.xVelocity }
                                ?: 0f
                            // positive when flicked the way of the turn
                            val flick = -dragStep * speed / resources.displayMetrics.density
                            val far = if (animating) progress > 0.15f
                            else abs(along) > SWIPE_FAR * resources.displayMetrics.density
                            // a light flick is enough; one the other way takes it back
                            endDrag(finish = flick > 200 || far && flick > -200)
                            return@setOnTouchListener true
                        }

                        MotionEvent.ACTION_CANCEL -> endDrag(finish = false)
                    }
                    if (event.actionMasked == MotionEvent.ACTION_UP ||
                        event.actionMasked == MotionEvent.ACTION_CANCEL
                    ) turner.forgetSpare()
                    false
                }

                // the page is locked down: scripts only for our injected helpers, no file access
                settings.apply {
                    @SuppressLint("SetJavaScriptEnabled")
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    loadsImagesAutomatically = true
                    defaultTextEncodingName = "utf-8"
                    blockNetworkLoads = true // only the book's own files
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
            // pages must be solid, so one can pass over the other
            view.setBackgroundColor(
                preferences.backgroundColor
                    ?: if (preferences.paged) android.graphics.Color.WHITE
                    else android.graphics.Color.TRANSPARENT
            )

            if (bridgeState.loadedUrl != chapterUrl) {
                bridgeState.loadedUrl = chapterUrl
                bridgeState.isPageLoaded = false
                bridgeState.appliedPreferences = null
                bridgeState.appliedHighlights = null

                // out of sight until it is styled, so the text is never seen to shift
                bridgeState.seen = null
                view.animate().cancel()
                view.alpha = 0f
                view.loadUrl(chapterUrl)

            } else if (needsRestyle && bridgeState.appliedPreferences?.copy(
                    backgroundColor = preferences.backgroundColor,
                    textColor = preferences.textColor,
                ) == preferences
            ) {
                // only the colours differ: nothing reflows, so just swap the css
                bridgeState.appliedPreferences = preferences
                view.evaluateJavascript(
                    buildStyleInjectionScript(
                        buildReaderCss(preferences), languageTag, preferences.paged
                    ),
                    null
                )
            } else if (needsRestyle) {
                // mark applied now so repeated recompositions don't queue duplicates
                bridgeState.appliedPreferences = preferences

                // read progress -> restyle -> restore progress
                view.evaluateJavascript(buildReadProgressScript()) { result ->
                    val progress = result?.toDoubleOrNull() ?: 0.0
                    view.settings.textZoom = preferences.fontScale
                    view.evaluateJavascript(
                        buildStyleInjectionScript(
                            buildReaderCss(preferences), languageTag, preferences.paged
                        ),
                        null
                    )
                    view.evaluateJavascript(buildRestoreProgressScript(progress), null)
                    reportPosition(view, bridgeState) { latestOnPositionChanged(it) }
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
                reportPosition(view, bridgeState) { latestOnPositionChanged(it) }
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

// Calls [then] once the page's fonts are in, or after a second at the most
private fun whenFontsReady(webView: WebView, triesLeft: Int = 40, then: () -> Unit) {
    // reading the height lays the page out, which is what asks for the fonts
    webView.evaluateJavascript(
        "document.body && document.body.offsetHeight; document.fonts.status"
    ) { status ->
        if (status == "\"loading\"" && triesLeft > 0) {
            webView.postDelayed({ whenFontsReady(webView, triesLeft - 1, then) }, 25)
        } else then()
    }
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
        }.getOrNull()?.let {
            bridgeState.seen = it
            bridgeState.onSeen?.invoke()
            onPosition(it)
        }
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
    val match = search?.takeIf { it.highlightId == null && it.image == null }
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
    search?.image?.let { ordinal ->
        webView.evaluateJavascript(buildScrollToImageScript(ordinal)) { found ->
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

private const val FADE_IN_MS = 160L // a newly loaded chapter appearing
private const val FIRST_FADE_IN_MS = 500L // a book just opened
private const val PEEK_AFTER_MS = 400L // resting this long on a page
private const val SWIPE_FAR = 24 // dp dragged that turns a page without a flick
