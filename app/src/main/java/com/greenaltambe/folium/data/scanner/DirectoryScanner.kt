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
        val byUri = known.associateBy { it.uri }
        if (isLinkedFile(treeUri)) {
            // one that has gone finds nothing, and stays listed as missing
            val file = DocumentFile.fromSingleUri(context, treeUri.toUri())?.takeIf { it.exists() }
            return ScanResult(listOfNotNull(file?.let { read(it, treeUri, byUri) }), 0)
        }
        // root is the directory where we will scan the books
        val root = DocumentFile.fromTreeUri(context, treeUri.toUri())
            ?: error("Cannot open directory: $treeUri")
        // listing one that cannot be read gives nothing, which would drop all its books
        check(root.canRead()) { "Cannot read directory: $treeUri" }
        return scan(root, treeUri, byUri)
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
        var failed = 0

        for (content in directory.listFiles()) {
            if (content.isDirectory) {
                val scanRes = scan(content, rootUri, known)
                books.addAll(scanRes.books)
                failed += scanRes.failed
                continue
            }
            if (content.name?.endsWith(".epub", ignoreCase = true) != true) continue
            try {
                books.add(read(content, rootUri, known))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("DirectoryScanner", "Failed to parse ${content.name}", e)
                failed += 1
            }
        }
        return ScanResult(books, failed)
    }

    private suspend fun read(
        content: DocumentFile,
        rootUri: String,
        known: Map<String, Book>,
    ): Book {
        val parser = (context as FoliumApplication).container.epubMetadataParser
        val uri = content.uri.toString()
        val parsed = parser.parse(uri) // parse the books for details
        // reading a whole file is slow, so an unchanged one keeps its hash
        val old = known[uri]?.takeIf {
            it.lastModified == parsed.lastModified && it.sizeBytes == parsed.sizeBytes
        }
        val contentHash = old?.contentHash
            ?: context.contentResolver.openInputStream(content.uri)?.use(::sha256)
        return Book(
            uri = uri,
            title = parsed.title.ifEmpty { content.name.orEmpty() },
            directoryUri = rootUri,
            author = if (parsed.authors.isNotEmpty()) parsed.authors.joinToString(", ")
            else "Unknown",
            coverPath = parsed.cover,
            lastModified = parsed.lastModified,
            sizeBytes = parsed.sizeBytes,
            contentHash = contentHash,
            series = parsed.details.series?.name.orEmpty(),
            seriesIndex = parsed.details.series?.index,
            genres = parsed.details.genres.joinToString("\n"),
            language = parsed.details.language.orEmpty(),
            publisher = parsed.details.publisher.orEmpty(),
            year = parsed.details.year,
        )
    }
}

/** Whether a saved place is one file linked by hand, not a folder of books. */
fun isLinkedFile(uri: String) = uri.toUri().pathSegments.firstOrNull() != "tree"
