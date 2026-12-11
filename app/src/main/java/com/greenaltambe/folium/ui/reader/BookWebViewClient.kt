package com.greenaltambe.folium.ui.reader

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream

class BookWebViewClient(
    private val webViewAssetLoader: WebViewAssetLoader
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