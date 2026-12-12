package com.greenaltambe.folium.ui.reader

import android.annotation.SuppressLint
import android.app.Activity
import android.net.Uri
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.webkit.WebViewAssetLoader
import com.greenaltambe.folium.data.parser.BookSession
import com.greenaltambe.folium.data.preferences.ReaderPreferences
import com.greenaltambe.folium.ui.reader.components.ReaderScreenBottomBar

@Composable
fun ReaderScreen(
    bookId: String,
    modifier: Modifier = Modifier,
    viewModel: ReaderScreenViewModel = viewModel(factory = ReaderScreenViewModel.Factory)
) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    LaunchedEffect(bookId) {
        viewModel.parseBook(bookId)
    }

    LaunchedEffect(preferences.fontScale, preferences.backgroundColor) {
        Log.d(
            "ReaderPreferences",
            "Font: ${preferences.fontScale}, " + "Background: ${preferences.backgroundColor}"
        )
    }

    when (val state = viewModel.uiState) {
        is ReaderScreenUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is ReaderScreenUiState.Error -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Failed to open book")
                    Button(
                        onClick = {
                            viewModel.parseBook(bookId)
                        }) {
                        Text("Retry")
                    }
                }
            }
        }

        is ReaderScreenUiState.Success -> {
            ReaderContent(
                bookSession = state.bookSession,
                chapterIndex = state.currentChapterIndex,
                pendingFragment = state.pendingFragment,
                initialProgress = state.initialProgress,
                navigationId = state.navigationId,
                preferences = preferences,
                onPrevButtonClicked = { viewModel.goToChapter(state.currentChapterIndex - 1) },
                onNextButtonClicked = { viewModel.goToChapter(state.currentChapterIndex + 1) },
                onToggleThemeClicked = { viewModel.toggleTheme() },
                onIncreaseFontClicked = { viewModel.increaseFontScale() },
                onDecreaseFontClicked = { viewModel.decreaseFontScale() },
                onFontFamilySelected = { viewModel.setFontFamily(it) },
                onSaveProgress = { viewModel.saveProgress(it) },
                onInternalLinkClicked = { href, fragment ->
                    viewModel.goToChapter(href, fragment)
                })
        }
    }
}


@Composable
fun ReaderContent(
    bookSession: BookSession,
    chapterIndex: Int,
    pendingFragment: String?,
    initialProgress: Double,
    navigationId: Int,
    preferences: ReaderPreferences,
    onPrevButtonClicked: () -> Unit,
    onNextButtonClicked: () -> Unit,
    onInternalLinkClicked: (String, String?) -> Unit,
    onSaveProgress: (ReaderLocation) -> Unit,
    onToggleThemeClicked: () -> Unit,
    onIncreaseFontClicked: () -> Unit,
    onDecreaseFontClicked: () -> Unit,
    onFontFamilySelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val spine = bookSession.book.spine // the spine is read order, it is not actual table of content
    val chapter =
        spine.getOrNull(chapterIndex) // get the current chapter from spine which is list of spine file
    val hasPrevChapter = chapterIndex > 0 && spine.isNotEmpty()
    val hasNextChapter = chapterIndex in 0 until spine.lastIndex
    var showChrome by remember { mutableStateOf(false) }
    val view = LocalView.current
    val window = (view.context as? Activity)?.window

    LaunchedEffect(showChrome, window) {

        if (window != null) {

            val controller = WindowInsetsControllerCompat(
                window, view
            )

            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

            if (showChrome) {
                controller.show(
                    WindowInsetsCompat.Type.systemBars()
                )
            } else {
                controller.hide(
                    WindowInsetsCompat.Type.systemBars()
                )
            }
        }
    }

    DisposableEffect(window, view) {
        onDispose {
            window?.let {
                val controller = WindowInsetsControllerCompat(
                    it, view
                )

                controller.show(
                    WindowInsetsCompat.Type.systemBars()
                )
            }
        }
    }

    // We need to tell webview what and where and how to load
    // Added loader specify this
    // For the books, we made custom path handler
    // /book/ is the path handler for the book, appassets.androidplatform.net after this on /book is used for referencing books
    val assessLoader = remember(bookSession) {
        WebViewAssetLoader.Builder().addPathHandler("/book/", BookPathHandler(bookSession))
            .addPathHandler(
                "/assets/", WebViewAssetLoader.AssetsPathHandler(context)
            ).build()
    }

    // Paint the reader's background behind the WebView (no flash while a chapter loads, and it fills any area the page does not cover). null = publisher default: draw nothing.
    val backgroundModifier =
        preferences.backgroundColor?.let { Modifier.background(Color(it)) } ?: Modifier

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(backgroundModifier)
    ) {
        if (chapter == null) {
            Text("No Readable chapters found")
        } else {
            val chapterUrl = remember(chapter.href) {
                buildBookUrl(chapter.href)
            }

            key(bookSession) {
                EpubWebView(
                    assetLoader = assessLoader,
                    chapterUrl = chapterUrl,
                    chapterIndex = chapterIndex,
                    pendingFragment = pendingFragment,
                    initialProgress = initialProgress,
                    navigationId = navigationId,
                    onInternalLinkClicked = onInternalLinkClicked,
                    onSaveProgress = onSaveProgress,
                    preferences = preferences,
                    languageTag = bookSession.languageTag.orEmpty(),
                    onToggleChrome = {
                        showChrome = !showChrome
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility)
                )
            }

            // tap-to-toggle chrome: the bar floats over the page
            AnimatedVisibility(
                visible = showChrome,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()) {
                ReaderScreenBottomBar(
                    hasPrevChapter = hasPrevChapter,
                    hasNextChapter = hasNextChapter,
                    currentFontFamily = preferences.fontFamily,
                    onPrevButtonClicked = onPrevButtonClicked,
                    onNextButtonClicked = onNextButtonClicked,
                    onDecreaseFontClicked = onDecreaseFontClicked,
                    onIncreaseFontClicked = onIncreaseFontClicked,
                    onFontFamilySelected = onFontFamilySelected,
                    onToggleThemeClicked = onToggleThemeClicked,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

private class WebViewBridgeState {
    var loadedUrl: String? = null
    var appliedPreferences: ReaderPreferences? = null
    var isPageLoaded: Boolean = false
    var handledNavigationId: Int = -1

    // plain field (not Compose state): only read from callbacks, so setting it must not recompose
    var webView: WebView? = null
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun EpubWebView(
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
                    @SuppressLint("SetJavaScriptEnabled") javaScriptEnabled = true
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

private fun buildBookUrl(href: String): String {
    val builder =
        Uri.Builder().scheme("https").authority("appassets.androidplatform.net").appendPath("book")

    href.removePrefix("/").split("/").forEach { segment ->
        if (segment.isNotEmpty()) {
            builder.appendPath(segment)
        }
    }
    return builder.build().toString()
}
