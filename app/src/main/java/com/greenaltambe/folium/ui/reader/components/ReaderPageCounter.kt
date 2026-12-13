package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.data.preferences.TurnAnimation
import kotlin.math.roundToInt
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File
import androidx.compose.ui.platform.LocalContext
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.greenaltambe.folium.data.preferences.ReaderPreferences
import com.greenaltambe.folium.data.preferences.ThemeMode
import com.greenaltambe.folium.ui.reader.buildCountPagesScript
import com.greenaltambe.folium.ui.reader.buildReaderCss
import com.greenaltambe.folium.ui.reader.buildStyleInjectionScript
import kotlin.coroutines.resume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** The settings that move text from one page to another; colours and the like do not. */
private fun ReaderPreferences.layoutOnly() = copy(
    backgroundColor = null,
    textColor = null,
    themeMode = ThemeMode.SYSTEM,
    lightThemeId = "",
    darkThemeId = "",
    underline = false,
    // alignment moves words, not pages worth counting again
    ignoreAlignment = false,
    textShadow = false,
    turnVertical = false,
    turnAnimation = TurnAnimation.SLIDE,
    marginTop = 0, // these two change the size, which is watched anyway
    marginBottom = 0,
)

// raise this when the page styles change in a way that moves text
private const val COUNT_VERSION = 1

/** Pages in every chapter; while not [exact], the ones not yet counted are estimates. */
internal data class PageCounts(val pages: List<Int>, val exact: Boolean)

/**
 * Counts the pages of every chapter by laying each one out in a hidden WebView the same size as
 * the page being read. It starts again when the text settings or the size change. Counts are kept
 * on disk for each book, settings and size, so each is worked out once, even across restarts.
 *
 * @param modifier the same as the reader's page, so that both get the same size
 * @param bookKey tells books apart
 * @param chapterStarts how far into the book (0 to 1) each chapter's text begins, once known
 * @param onCounted null when there is nothing to show yet
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun ReaderPageCounter(
    assetLoader: WebViewAssetLoader,
    bookKey: String,
    chapterUrls: List<String>,
    languageTag: String,
    preferences: ReaderPreferences,
    chapterStarts: List<Float>?,
    onCounted: (PageCounts?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    val directory = File(LocalContext.current.filesDir, "pagecounts")
    var loaded by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }

    AndroidView(
        modifier = modifier.onSizeChanged { size = it },
        factory = { context ->
            WebView(context).apply {
                visibility = View.INVISIBLE
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                settings.javaScriptEnabled = true
                settings.blockNetworkLoads = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.useWideViewPort = false
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) =
                        assetLoader.shouldInterceptRequest(request.url)

                    // links are never followed here
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                        true

                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) = Unit

                    override fun onPageFinished(view: WebView, url: String?) {
                        loaded?.complete(Unit)
                    }
                }
                webView = this
            }
        },
        onRelease = {
            webView = null
            it.destroy()
        },
    )

    val latestStarts by rememberUpdatedState(chapterStarts) // may arrive part way through
    val layout = preferences.layoutOnly()
    LaunchedEffect(webView, layout, size) {
        val view = webView ?: return@LaunchedEffect
        if (size == IntSize.Zero) return@LaunchedEffect
        onCounted(null)

        // the animation is left out of the name, so counts saved before it existed still match
        var text = layout.toString().replace("turnAnimation=${TurnAnimation.SLIDE}, ", "")
            .replace(Regex("turnMillis=\\w+, "), "")
        // nor are the newer settings while they are off
        listOf("ignoreSizes", "ignoreAlignment", "ignoreSpacing", "trimBlankLines").forEach {
            text = text.replace("$it=false, ", "")
        }
        val settings = "$COUNT_VERSION $text ${size.width}x${size.height}".hashCode()
        val file = File(directory, "${bookKey}_$settings")
        val counts = withContext(Dispatchers.IO) { readCounts(file) }
            .take(chapterUrls.size).toMutableList()
        // the estimate from last time shows at once, before the chapter lengths are read again
        val estimateFile = File(directory, "${file.name}_estimate")
        var estimate = withContext(Dispatchers.IO) { readCounts(estimateFile) }

        // the counted chapters, then a guess for the rest from the length of their text
        fun publish() {
            val total = chapterUrls.size
            if (counts.size == total) {
                onCounted(PageCounts(counts.toList(), exact = true))
                return
            }
            val starts = latestStarts
            val share = starts?.getOrNull(counts.size) ?: 0f
            if (starts != null && share > 0f) {
                val perShare = counts.sum() / share
                estimate = List(total) { index ->
                    counts.getOrNull(index)
                        ?: (((starts.getOrNull(index + 1) ?: 1f) - starts[index]) * perShare)
                            .roundToInt().coerceAtLeast(1)
                }
                writeCounts(estimateFile, estimate)
            }
            if (estimate.size == total) {
                val pages = List(total) { counts.getOrNull(it) ?: estimate[it] }
                onCounted(PageCounts(pages, exact = false))
            }
        }

        publish()
        if (counts.size == chapterUrls.size) return@LaunchedEffect

        delay(600) // wait for a row of taps on a setting to finish
        view.settings.textZoom = layout.fontScale
        val style = buildStyleInjectionScript(buildReaderCss(layout), languageTag, true)

        try {
            for (url in chapterUrls.drop(counts.size)) {
                // a chapter that will not load counts as one page rather than stopping the rest
                counts += withTimeoutOrNull(8_000) {
                    val finished = CompletableDeferred<Unit>()
                    loaded = finished
                    view.loadUrl(url)
                    finished.await()
                    view.evaluate(style)
                    var pages = -1
                    while (pages < 0) {
                        pages = view.evaluate(buildCountPagesScript()).toIntOrNull() ?: 1
                        if (pages < 0) delay(30)
                    }
                    pages
                } ?: 1
                // shown and saved as it goes, not after every one of hundreds of chapters
                if (counts.size % 5 == 0 || counts.size == chapterUrls.size) {
                    publish()
                    withContext(Dispatchers.IO) { writeCounts(file, counts) }
                }
            }
        } finally {
            writeCounts(file, counts) // leaving half way keeps what was done
        }
    }
}

private fun readCounts(file: File): List<Int> = runCatching {
    file.readText().split(",").mapNotNull { it.toIntOrNull() }
}.getOrDefault(emptyList())

private fun writeCounts(file: File, counts: List<Int>) {
    if (counts.isEmpty()) return
    runCatching {
        file.parentFile?.mkdirs()
        file.writeText(counts.joinToString(","))
    }
}

private suspend fun WebView.evaluate(script: String): String = suspendCancellableCoroutine { next ->
    evaluateJavascript(script) { next.resume(it.orEmpty()) }
}
