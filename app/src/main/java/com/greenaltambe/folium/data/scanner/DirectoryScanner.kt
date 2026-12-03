package com.greenaltambe.folium.data.scanner

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import androidx.core.net.toUri
import com.greenaltambe.folium.data.db.Book

/**
 * Scans a directory for books.
 * @param context The application context.
 */
class DirectoryScanner(private val context: Context) {
    fun scanDirectory(treeUri: String): List<Book> {
        // root is the directory where we will scan the books
        val root = DocumentFile.fromTreeUri(context, treeUri.toUri())
            ?: error("Cannot open directory: $treeUri")
        return scan(root, treeUri)
    }

    /**
     * Recursively scans a directory for books.
     * @param directory The directory to scan.
     * @param rootUri The root URI of the directory.
     */
    private fun scan(directory: DocumentFile, rootUri: String): List<Book> {
        val books = mutableListOf<Book>()
        for (content in directory.listFiles()) {
            if (content.isDirectory) {
                books.addAll(scan(content, rootUri))
                continue
            }
            val name = content.name ?: continue
            // TODO() Here instead of just epub files, allow user to choose which format to scan
            if (name.endsWith(".epub", ignoreCase = true)) {
                books.add(
                    // TODO() Parse the books here at this place
                    Book(
                        uri = content.uri.toString(),
                        title = name.dropLast(".epub".length),
                        directoryUri = rootUri,
                        lastModified = content.lastModified(),
                        sizeBytes = content.length()
                    )
                )
            }
        }
        return books
    }
}
