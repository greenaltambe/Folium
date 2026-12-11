package com.greenaltambe.folium.ui.reader

import android.net.Uri
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import com.greenaltambe.folium.data.parser.BookSession
import java.io.ByteArrayInputStream

class BookPathHandler(private val bookSession: BookSession) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse? {
        val cleanPath = normalizePath(path) ?: return null
        val bytes = bookSession.read(cleanPath) ?: return null
        val mimeType = bookSession.mimeOf(cleanPath)
        val encoding = "utf-8"

        return WebResourceResponse(
            mimeType,
            encoding,
            200,
            "OK",
            emptyMap(),
            ByteArrayInputStream(bytes)
        )
    }

    private fun normalizePath(rawPath: String): String? {
        val stripped = rawPath
            .substringBefore('#')
            .substringBefore('?')
            .removePrefix("/")
        if (stripped.isEmpty()) return null

        val decoded = Uri.decode(stripped)
        val segments = ArrayDeque<String>()
        for (segment in decoded.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (segments.isEmpty()) return null else segments.removeLast()
                else -> segments.addLast(segment)
            }
        }
        return segments.joinToString("/").ifEmpty { null }
    }
}