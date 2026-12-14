package com.greenaltambe.folium.data.scanner

import android.content.Context
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import androidx.core.net.toUri
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.util.sha256
import kotlinx.coroutines.CancellationException

/**
 * Scans a directory for books.
 * TODO() This scans for epub books only for now, change this for scanning more books later
 * @param context The application context.
 */

data class ScanResult(
    val books: List<Book>, // list of books found
    val failed: Int // count of number of books scanning that failed
)

class DirectoryScanner(private val context: Context) {
    // scan directory will scan the directory for books
    // now we only have the tree uri of the path
    // so we first convert it to the document file (directory)
    // then we scan that path
    suspend fun scanDirectory(treeUri: String, known: List<Book> = emptyList()): ScanResult {
        // root is the directory where we will scan the books
        val root = DocumentFile.fromTreeUri(context, treeUri.toUri())
            ?: error("Cannot open directory: $treeUri")
        // listing one that cannot be read gives nothing, which would drop all its books
        check(root.canRead()) { "Cannot read directory: $treeUri" }
        return scan(root, treeUri, known.associateBy { it.uri })
    }

    /**
     * Recursively scans a directory for books.
     * @param directory The directory to scan.
     * @param rootUri The root URI of the directory.
     */
    private suspend fun scan(
        directory: DocumentFile,
        rootUri: String,
        known: Map<String, Book>,
    ): ScanResult {
        val books = mutableListOf<Book>()
        val parser = (context as FoliumApplication).container.epubMetadataParser
        var failed = 0

        for (content in directory.listFiles()) {
            if (content.isDirectory) {
                val scanRes = scan(content, rootUri, known)
                books.addAll(scanRes.books)
                failed += scanRes.failed
                continue
            }
            val name = content.name ?: continue
            if (name.endsWith(".epub", ignoreCase = true)) {
                try {
                    val metadataParserResult =
                        parser.parse(content.uri.toString()) // parse the books for details
                    // reading a whole file is slow, so an unchanged one keeps its hash
                    val old = known[content.uri.toString()]?.takeIf {
                        it.lastModified == metadataParserResult.lastModified &&
                                it.sizeBytes == metadataParserResult.sizeBytes
                    }
                    val contentHash = old?.contentHash
                        ?: context.contentResolver.openInputStream(content.uri)?.use(::sha256)
                    books.add(
                        Book(
                            uri = content.uri.toString(),
                            title = metadataParserResult.title.ifEmpty { name },
                            directoryUri = rootUri,
                            author = if (metadataParserResult.authors.isNotEmpty()) metadataParserResult.authors.joinToString(
                                ", "
                            ) else "Unknown",
                            coverPath = metadataParserResult.cover,
                            lastModified = metadataParserResult.lastModified,
                            sizeBytes = metadataParserResult.sizeBytes,
                            contentHash = contentHash,
                            series = metadataParserResult.details.series?.name.orEmpty(),
                            seriesIndex = metadataParserResult.details.series?.index,
                            genres = metadataParserResult.details.genres.joinToString("\n"),
                            language = metadataParserResult.details.language.orEmpty(),
                            publisher = metadataParserResult.details.publisher.orEmpty(),
                            year = metadataParserResult.details.year,
                        )
                    )
                } catch (e : CancellationException) {
                    throw e
                } catch (e : Exception) {
                    Log.w("DirectoryScanner", "Failed to parse $name", e)
                    failed += 1
                }
            }
        }
        return ScanResult(books, failed)
    }
}
