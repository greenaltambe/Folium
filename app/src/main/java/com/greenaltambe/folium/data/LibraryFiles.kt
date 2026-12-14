package com.greenaltambe.folium.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.db.BookRepository
import com.greenaltambe.folium.data.db.ScanDirectory
import com.greenaltambe.folium.data.db.ScanDirectoryRepository
import com.greenaltambe.folium.data.scanner.isLinkedFile
import com.greenaltambe.folium.data.util.sha256
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.IOException

fun isThere(context: Context, uri: String): Boolean =
    DocumentFile.fromSingleUri(context, uri.toUri())?.exists() == true

/** The file picked to stand for a missing book is not that book. */
class OtherBook : Exception()

/** Books whose files have gone: which they are, and what can be done about them. */
class LibraryFiles(
    private val context: Context,
    private val books: BookRepository,
    private val folders: ScanDirectoryRepository,
) {
    fun observeMissing(): Flow<List<Book>> =
        combine(books.observeBooks(), books.observeStates()) { all, states ->
            val hidden = states.filter { it.hidden }.map { it.bookHash }.toSet()
            all.filter { it.contentHash !in hidden && !isThere(context, it.uri) }
                .sortedBy { it.title.lowercase() }
        }.flowOn(Dispatchers.IO)

    suspend fun remove(gone: List<Book>) = withContext(Dispatchers.IO) {
        books.forget(gone)
        val uris = gone.map { it.uri }.toSet()
        // a linked file's own entry goes with it
        folders.getDirectories().filter { it.uri in uris }
            .forEach { folders.removeDirectory(it) }
    }

    /**
     * Points [book] at [picked], which must be the same file, and returns where it now is. In one
     * of the book folders it is simply found there; anywhere else the file is linked by itself.
     */
    suspend fun relink(book: Book, picked: Uri): String = withContext(Dispatchers.IO) {
        val hash = context.contentResolver.openInputStream(picked)?.use(::sha256)
            ?: throw IOException("Could not read $picked")
        if (book.contentHash != null && hash != book.contentHash) throw OtherBook()

        folders.getDirectories().filterNot { isLinkedFile(it.uri) }.forEach { folder ->
            // one that cannot be read does not stop the others
            try {
                folders.scanDirectory(folder)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        suspend fun elsewhere() = books.observeBooks().first().firstOrNull {
            it.uri != book.uri && it.contentHash == hash && isThere(context, it.uri)
        }?.uri

        val found = elsewhere() ?: run {
            context.contentResolver.takePersistableUriPermission(
                picked, Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            val name = DocumentFile.fromSingleUri(context, picked)?.name ?: book.title
            val link = ScanDirectory(picked.toString(), name, System.currentTimeMillis())
            folders.addDirectory(link.uri, link.displayName)
            val scanned = runCatching { folders.scanDirectory(link) }.isSuccess
            elsewhere() ?: picked.toString().takeIf { scanned && it == book.uri } ?: run {
                folders.removeDirectory(link)
                throw IOException("Not a readable book: $picked")
            }
        }
        if (found != book.uri) remove(listOf(book))
        found
    }
}
