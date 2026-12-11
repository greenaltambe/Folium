package com.greenaltambe.folium.ui.reader

import android.annotation.SuppressLint
import android.app.Activity
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.webkit.WebViewAssetLoader
import com.greenaltambe.folium.data.parser.BookSession
import com.greenaltambe.folium.data.preferences.ReaderPreferences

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
                preferences = preferences,
                onPrevButtonClicked = { viewModel.goToChapter(state.currentChapterIndex - 1) },
                onNextButtonClicked = { viewModel.goToChapter(state.currentChapterIndex + 1) },
                onToggleThemeClicked = { viewModel.toggleTheme() },
                onIncreaseFontClicked = { viewModel.increaseFontScale() },
                onDecreaseFontClicked = { viewModel.decreaseFontScale() },
                onInternalLinkClicked = { href, fragment ->
                    viewModel.goToChapter(href)
                })
        }
    }
}


@Composable
fun ReaderContent(
    bookSession: BookSession,
    chapterIndex: Int,
    preferences: ReaderPreferences,
    onPrevButtonClicked: () -> Unit,
    onNextButtonClicked: () -> Unit,
    onInternalLinkClicked: (String, String?) -> Unit,
    onToggleThemeClicked: () -> Unit,
    onIncreaseFontClicked: () -> Unit,
    onDecreaseFontClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spine = bookSession.book.spine // the spine is read order, it is not actual table of content
    val chapter = spine.getOrNull(chapterIndex) // get the current chapter from spine
    val hasPrevChapter = chapterIndex > 0 && spine.isNotEmpty()
    val hasNextChapter = chapterIndex in 0 until spine.lastIndex

    val assessLoader = remember(bookSession) {
        WebViewAssetLoader.Builder().addPathHandler("/book/", BookPathHandler(bookSession)).build()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(), bottomBar = {
            BottomAppBar(
                actions = {
                    IconButton(
                        onClick = onPrevButtonClicked,
                        enabled = hasPrevChapter,
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBackIosNew,
                            contentDescription = "Prev Chapter",
                        )
                    }

                    IconButton(
                        onClick = onNextButtonClicked,
                        enabled = hasNextChapter,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = "Next Chapter",
                        )
                    }

                    IconButton(
                        onClick = onDecreaseFontClicked,
                    ) {
                        Icon(
                            imageVector = Icons.Default.TextDecrease,
                            contentDescription = "Decrease Font Size",
                        )
                    }

                    IconButton(
                        onClick = onIncreaseFontClicked,
                    ) {
                        Icon(
                            imageVector = Icons.Default.TextIncrease,
                            contentDescription = "Increase Font Size",
                        )
                    }

                    IconButton(
                        onClick = onToggleThemeClicked,
                    ) {
                        Icon(
                            imageVector = Icons.Default.ColorLens,
                            contentDescription = "Toggle Theme",
                        )
                    }
                })
        }) { innerPadding ->
        if (chapter == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("No Readable chapters found")
            }
        } else {
            val chapterUrl = remember(chapter.href) {
                buildBookUrl(chapter.href)
            }

            key(bookSession) {
                EpubWebView(
                    assetLoader = assessLoader,
                    chapterUrl = chapterUrl,
                    onInternalLinkClicked = onInternalLinkClicked,
                    preferences = preferences,
                    languageTag = bookSession.languageTag.toString(),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
        }
    }
}

private class WebViewBridgeState {
    var loadedUrl: String? = null
    var appliedPreferences: ReaderPreferences? = null
    var isPageLoaded: Boolean = false
}

@Composable
private fun EpubWebView(
    assetLoader: WebViewAssetLoader,
    chapterUrl: String,
    onInternalLinkClicked: (String, String?) -> Unit,
    languageTag: String,
    preferences: ReaderPreferences,
    modifier: Modifier = Modifier,
) {
    val latestPreferences by rememberUpdatedState(preferences)
    val bridgeState = remember { WebViewBridgeState() }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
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
                    })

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
        update = { webView ->
            webView.settings.textZoom = preferences.fontScale
            webView.setBackgroundColor(preferences.backgroundColor)

            if (bridgeState.loadedUrl != chapterUrl) {
                bridgeState.loadedUrl = chapterUrl
                bridgeState.isPageLoaded = false
                bridgeState.appliedPreferences = null

                webView.loadUrl(chapterUrl)

            } else if (bridgeState.isPageLoaded && bridgeState.appliedPreferences != preferences) {

                val css = buildReaderCss(preferences)

                webView.evaluateJavascript(
                    buildStyleInjectionScript(css, languageTag), null
                )

                bridgeState.appliedPreferences = preferences
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.removeAllViews()
            webView.destroy()
        },
    )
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