package com.greenaltambe.folium.ui.reader

import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream

class BookWebViewClient(
    private val webViewAssetLoader: WebViewAssetLoader,
    // href, fragment, and the full url that was tapped
    private val onInternalLinkClicked: (String, String?, String) -> Unit,
    private val onPageFinished : (WebView) -> Unit
) : WebViewClient() {
    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest
    ): WebResourceResponse? {
        val url = request.url
        if (url.scheme == "data") {
            return null
        }

        return webViewAssetLoader.shouldInterceptRequest(url) ?: forbiddenResponse()
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        onPageFinished(view)
    }

    // whenever a url is clicked, we want to control the url redirecting to epub chapters
    // to control this we have should override url loading
    // this function checks if the url is part of the epub
    // if it is then it will call the onInternalLinkClicked function callback (it is declared elsewhere)
    // this basically looks for url loads / clicks, then if url is internal it calls the callback, the callback is for ui state updating
    // because change in state of webview is not available to the view model we need this function
    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest
    ): Boolean {

        val url = request.url

        if (!request.isForMainFrame) {
            return true
        }

        // Check whether this URL belongs to our EPUB.
        val isInternalBookUrl =
            url.scheme == "https" &&
                    url.host == WebViewAssetLoader.DEFAULT_DOMAIN &&
                    url.path?.startsWith("/book/") == true

        if (isInternalBookUrl) {
            // Extract the EPUB-relative path.
            val targetHref = url.path!!
                .removePrefix("/book/")

            // Extract the fragment, if one exists.
            val fragment = url.fragment

            Log.d(
                "BookWebViewClient",
                "Internal link: href=$targetHref, fragment=$fragment"
            )

            onInternalLinkClicked(targetHref, fragment, url.toString())

        } else {

            Log.d(
                "BookWebViewClient",
                "Blocked external navigation: $url"
            )
        }

        return true
    }

    private fun forbiddenResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            403,
            "Forbidden",
            emptyMap(),
            ByteArrayInputStream(ByteArray(0))
        )
    }
}