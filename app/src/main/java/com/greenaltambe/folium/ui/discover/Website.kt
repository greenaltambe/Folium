package com.greenaltambe.folium.ui.discover

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.greenaltambe.folium.data.download.isEpub
import com.greenaltambe.folium.ui.reader.components.BouncyChip

/** The page being shown, as the header's buttons reach it. */
@Stable
internal class Browser {
    var view: WebView? = null
    var canGoBack by mutableStateOf(false)
    var loading by mutableStateOf(false)

    fun back() {
        view?.takeIf { it.canGoBack() }?.goBack()
    }

    fun reload() {
        view?.reload()
    }
}

/** A website the reader added, browsed in place. An EPUB downloaded from it can be kept. */
// sites need their scripts; nothing of the app is handed to them
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun Website(
    discover: DiscoverViewModel, site: Library, browser: Browser, padding: PaddingValues,
) {
    BackHandler(browser.canGoBack) { browser.back() }
    Box(
        Modifier
            .fillMaxSize()
            .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())
    ) {
        key(site.url) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        webViewClient = object : WebViewClient() {
                            // web pages only: no leaving for other apps
                            override fun shouldOverrideUrlLoading(
                                view: WebView, request: WebResourceRequest,
                            ) = request.url.scheme !in listOf("http", "https")

                            override fun doUpdateVisitedHistory(
                                view: WebView, url: String?, isReload: Boolean,
                            ) {
                                browser.canGoBack = view.canGoBack()
                            }

                            override fun onPageStarted(
                                view: WebView, url: String?, favicon: android.graphics.Bitmap?,
                            ) {
                                browser.loading = true
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                browser.loading = false
                                browser.canGoBack = view.canGoBack()
                            }
                        }
                        setDownloadListener { url, agent, disposition, type, _ ->
                            val name = URLUtil.guessFileName(url, disposition, type)
                            val refused = when {
                                !url.startsWith("https://") ->
                                    "Folium can't fetch this kind of link."

                                !isEpub(name, type) -> "Folium can only keep EPUB books."
                                else -> null
                            }
                            if (refused != null) {
                                Toast.makeText(context, refused, Toast.LENGTH_LONG).show()
                            } else {
                                val from = this.url
                                discover.take(url, name) { address ->
                                    buildMap {
                                        put("User-Agent", agent)
                                        from?.let { put("Referer", it) }
                                        CookieManager.getInstance().getCookie(address)
                                            ?.let { put("Cookie", it) }
                                    }
                                }
                            }
                        }
                        val left = discover.pages[site.url]
                        if (left == null || restoreState(left) == null) loadUrl(site.url)
                        browser.view = this
                    }
                },
                onRelease = {
                    discover.pages[site.url] = Bundle().apply { it.saveState(this) }
                    browser.view = null
                    it.destroy()
                },
            )
        }
        if (browser.loading) LinearProgressIndicator(
            Modifier.fillMaxWidth().align(Alignment.TopCenter)
        )
        discover.taking?.let { book ->
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = 8.dp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        "Getting ${book.name}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    // some sites do not say how large a file is
                    if (book.progress > 0f) LinearProgressIndicator(
                        progress = { book.progress }, modifier = Modifier.fillMaxWidth(),
                    ) else LinearProgressIndicator(Modifier.fillMaxWidth())
                    BouncyChip(onClick = discover::stopTaking, modifier = Modifier.fillMaxWidth()) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
