package com.greenaltambe.folium.data.parser

import android.os.ParcelFileDescriptor
import androidx.datastore.core.Closeable
import org.apache.commons.compress.archivers.zip.ZipFile
import java.io.FileInputStream

/**
 * This is the class that represents a book session.
 */
class BookSession(
    private val pfd: ParcelFileDescriptor,
    private val stream: FileInputStream,
    private val zipFile: ZipFile,
    val book: EpubParser.EpubBook, // TODO: This is epub right now, but later switch to an interface for more types
    private val mimeByEntry: Map<String, String>,
    val languageTag: String?,
    val contentHash: String,
) : Closeable {
    private val lock =
        Any() // Prevent multiple threads from reading at the same time // Multiple threads are launched because of webview
    private var isClosed = false // Prevent multiple threads from reading at the same time

    // Read a zip file entry, return null if not found
    fun read(entryName: String, maxBytes: Int = 20 * 1024 * 1024): ByteArray? = synchronized(lock) {
        if (isClosed) return null
        zipFile.readCapped(entryName, maxBytes)
    }

    // find the mime ttype of a entry name
    fun mimeOf(entryName: String): String {
        val key = entryName.removePrefix("/").lowercase()
        return mimeByEntry[key] ?: guessMime(key)
    }

    override fun close() = synchronized(lock) {
        if (isClosed) return
        isClosed = true
        runCatching { zipFile.close() }
        runCatching { stream.close() }
        runCatching { pfd.close() }
        Unit
    }


    // This is a small utility function to guess the mime type of file based on its extension
    private fun guessMime(name: String): String =
        when (name.substringAfterLast('.', "").lowercase()) {
            "xhtml", "xht" -> "application/xhtml+xml"
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            "webp" -> "image/webp"
            "ttf" -> "font/ttf"
            "otf" -> "font/otf"
            "woff" -> "font/woff"
            "woff2" -> "font/woff2"
            else -> "application/octet-stream"
        }
}
