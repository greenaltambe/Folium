package com.greenaltambe.folium.data.scanner

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import androidx.core.net.toUri
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.db.Book

/**
 * Scans a directory for books.
 * TODO() This scans for epub books only for now, change this for scanning more books later
 * @param context The application context.
 */
class DirectoryScanner(private val context: Context) {
    // scan directory will scan the directory for books
    // now we only have the tree uri of the path
    // so we first convert it to the document file (directory)
    // then we scan that path
    suspend fun scanDirectory(treeUri: String): List<Book> {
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
    private suspend fun scan(directory: DocumentFile, rootUri: String): List<Book> {
        val books = mutableListOf<Book>()
        val parser = (context as FoliumApplication).container.epubMetadataParser

        for (content in directory.listFiles()) {
            if (content.isDirectory) {
                books.addAll(scan(content, rootUri))
                continue
            }
            val name = content.name ?: continue
            if (name.endsWith(".epub", ignoreCase = true)) {
                val metadataParserResult = parser.parse(content.uri.toString()) // parse the books for details
                books.add(
                    Book(
                        uri = content.uri.toString(),
                        title = metadataParserResult.title,
                        directoryUri = rootUri,
                        author = if (metadataParserResult.authors.isNotEmpty()) metadataParserResult.authors.joinToString(", ") else "Unknown",
                        coverPath = metadataParserResult.cover,
                        lastModified = metadataParserResult.lastModified,
                        sizeBytes = metadataParserResult.sizeBytes
                    )
                )
            }
        }
        return books
    }
}
