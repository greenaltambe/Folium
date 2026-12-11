package com.greenaltambe.folium.ui.reader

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.webkit.WebViewAssetLoader
import com.greenaltambe.folium.data.parser.BookSession

@Composable
fun ReaderScreen(
    bookId: String,
    modifier: Modifier = Modifier,
    viewModel: ReaderScreenViewModel = viewModel(factory = ReaderScreenViewModel.Factory)
) {
    LaunchedEffect(bookId) {
        viewModel.parseBook(bookId)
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
                onPrevButtonClicked = { viewModel.goToChapter(state.currentChapterIndex - 1) },
                onNextButtonClicked = { viewModel.goToChapter(state.currentChapterIndex + 1) },
                onInternalLinkClicked = { href, fragment ->
                    viewModel.goToChapter(href)
                }
            )
        }
    }
}


@Composable
fun ReaderContent(
    bookSession: BookSession,
    chapterIndex: Int,
    onPrevButtonClicked: () -> Unit,
    onNextButtonClicked: () -> Unit,
    onInternalLinkClicked: (String, String?) -> Unit,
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
        modifier = modifier.fillMaxSize(),
        bottomBar = {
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
                }
            )
        }
    ) { innerPadding ->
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
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
        }
    }
}

@Composable
private fun EpubWebView(
    assetLoader: WebViewAssetLoader,
    chapterUrl: String,
    onInternalLinkClicked: (String, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )

                webViewClient = BookWebViewClient(assetLoader, onInternalLinkClicked)

                settings.apply {
                    javaScriptEnabled = false
                    domStorageEnabled = false
                    loadsImagesAutomatically = true
                    defaultTextEncodingName = "utf-8"
                    allowFileAccess = false
                    allowContentAccess = false
                }
            }
        },
        update = { webView ->
            if (webView.tag != chapterUrl) {
                webView.tag = chapterUrl
                webView.loadUrl(chapterUrl)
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