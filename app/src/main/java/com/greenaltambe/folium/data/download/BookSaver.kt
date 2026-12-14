package com.greenaltambe.folium.data.download

import com.greenaltambe.folium.data.util.sha256
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.greenaltambe.folium.data.db.BookRepository
import com.greenaltambe.folium.data.db.ScanDirectory
import com.greenaltambe.folium.data.db.ScanDirectoryRepository
import com.greenaltambe.folium.data.scanner.isLinkedFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Where a book is to go: a [folder] by name under the folder tree [root] ("" for the tree's own
 * top), which is made if it is not there.
 */
data class Destination(val root: String, val rootName: String, val folder: String) {
    val shown: String get() = if (folder.isEmpty()) rootName else "$rootName / $folder"
}

/** Keeps the right to write in a picked folder, and returns its name. */
fun keepFolder(context: Context, uri: Uri): String {
    context.contentResolver.takePersistableUriPermission(
        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
    )
    return DocumentFile.fromTreeUri(context, uri)?.name ?: "Books"
}

fun canWrite(context: Context, uri: String): Boolean =
    context.contentResolver.persistedUriPermissions
        .any { it.uri.toString() == uri && it.isWritePermission }

// the path inside the phone's storage that a tree stands for, such as "primary:Books"
private fun path(tree: String): Pair<String?, String> =
    tree.toUri().let { it.authority to DocumentsContract.getTreeDocumentId(it) }

private fun within(inner: String, outer: String): Boolean {
    val (by, a) = path(inner)
    val (other, b) = path(outer)
    return by == other && (a == b || a.startsWith(if (b.endsWith(':')) b else "$b/"))
}

/**
 * A book written: the folder [added] to the library for it, whether the library has it, and if
 * it does, where to open it from.
 */
data class Saved(val added: String?, val inLibrary: Boolean, val book: String? = null)

/** Writes downloaded books into the reader's folders, and sees that the library has them. */
class BookSaver(
    private val context: Context,
    private val books: BookRepository,
    private val folders: ScanDirectoryRepository,
) {
    /** The folders directly under [root], each with whose books are in it. */
    suspend fun foldersIn(root: String): List<BookFolder> = withContext(Dispatchers.IO) {
        val top = DocumentFile.fromTreeUri(context, root.toUri()) ?: return@withContext emptyList()
        val names = top.listFiles().filter { it.isDirectory }.mapNotNull { it.name }.sorted()
        val (_, base) = path(root)
        // which of the library's books sit in which of them
        val inside = books.observeBooks().first().mapNotNull { book ->
            val id = runCatching { DocumentsContract.getDocumentId(book.uri.toUri()) }.getOrNull()
                ?: return@mapNotNull null
            val rest = id.removePrefix(if (base.endsWith(':')) base else "$base/")
            if (rest == id || '/' !in rest) null else rest.substringBefore('/') to book
        }.groupBy({ it.first }, { it.second })
        names.map { name ->
            val held = inside[name].orEmpty()
            BookFolder(
                name,
                authors = held.flatMap { it.author.orEmpty().split(", ") }.toSet(),
                series = held.mapNotNull { it.series?.ifBlank { null } }.toSet(),
            )
        }
    }

    /**
     * Copies [file] to [destination] as [name] and scans it into the library. Throws only if
     * the file could not be written; [adding] is called once it has been.
     */
    suspend fun save(
        file: File, destination: Destination, name: String, adding: () -> Unit = {},
    ): Saved =
        withContext(Dispatchers.IO) {
            val top = DocumentFile.fromTreeUri(context, destination.root.toUri())
                ?: throw IOException("The folder cannot be opened")
            val folder = if (destination.folder.isEmpty()) top else {
                val there = top.listFiles().filter { it.isDirectory }
                val same = existingName(there.mapNotNull { it.name }, destination.folder)
                there.firstOrNull { it.name == same }
                    ?: top.createDirectory(destination.folder)
                    ?: throw IOException("Could not make the folder")
            }
            val made = folder.createFile("application/epub+zip", name)
                ?: throw IOException("Could not make the file")
            try {
                context.contentResolver.openOutputStream(made.uri, "wt")?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                } ?: throw IOException("Could not write the file")
            } catch (e: Exception) {
                made.delete() // no half a book left behind
                throw e
            }

            adding()
            // the book is on the phone now, whatever comes of adding it
            try {
                val added = addToLibrary(destination)
                Saved(added, inLibrary = true, book = find(file, made.uri))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookSaver", "Saved, but not added to the library", e)
                Saved(null, inLibrary = false)
            }
        }

    // the scan lists the book by a way of its own: the same file, told by its contents, and
    // the one just written where there are several
    private suspend fun find(file: File, made: Uri): String? {
        val hash = file.inputStream().use(::sha256)
        val same = books.observeBooks().first().filter { it.contentHash == hash }
        val id = DocumentsContract.getDocumentId(made)
        return (same.firstOrNull {
            runCatching { DocumentsContract.getDocumentId(it.uri.toUri()) }.getOrNull() == id
        } ?: same.firstOrNull())?.uri
    }

    // the name of the folder added to the library, or null if the library had it covered
    private suspend fun addToLibrary(destination: Destination): String? {
        val all = folders.getDirectories().filterNot { isLinkedFile(it.uri) }
        val covering = all.firstOrNull { within(destination.root, it.uri) }
        if (covering != null) {
            folders.scanDirectory(covering)
            return null
        }
        val added = ScanDirectory(
            destination.root, destination.rootName, System.currentTimeMillis(),
        )
        folders.addDirectory(added.uri, added.displayName)
        folders.scanDirectory(added)
        // folders inside the new one would list their books twice; what was read in them
        // is kept by each book's contents, and so carries over
        all.filter { within(it.uri, destination.root) }.forEach { folders.removeDirectory(it) }
        return destination.rootName
    }
}
