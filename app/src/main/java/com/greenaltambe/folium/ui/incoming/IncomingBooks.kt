package com.greenaltambe.folium.ui.incoming

import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.greenaltambe.folium.data.db.BookRepository
import com.greenaltambe.folium.data.download.BookSaver
import com.greenaltambe.folium.data.download.Destination
import com.greenaltambe.folium.data.download.canWrite
import com.greenaltambe.folium.data.download.fileName
import com.greenaltambe.folium.data.download.keepFolder
import com.greenaltambe.folium.data.download.suggestFolder
import com.greenaltambe.folium.data.isThere
import com.greenaltambe.folium.data.parser.BookMetadataParser
import com.greenaltambe.folium.data.preferences.ReaderPreferencesRepository
import com.greenaltambe.folium.data.util.sha256
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val LARGEST = 500L * 1024 * 1024

/** A book handed to us that the library does not have, waiting to be asked about. */
class Offer(
    val file: File,
    val title: String,
    val author: String?,
    val series: String?,
    val cover: String?,
) {
    var destination by mutableStateOf<Destination?>(null) // null until a books folder is picked
    var saving by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

/** Books opened from elsewhere on the phone, such as a file manager or the downloads. */
class IncomingBooks(
    private val context: Context,
    private val books: BookRepository,
    private val saver: BookSaver,
    private val preferences: ReaderPreferencesRepository,
    private val parser: BookMetadataParser,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var taking: Job? = null

    var offer by mutableStateOf<Offer?>(null)
        private set

    /** A book to be shown in the reader now, by its address. */
    var toOpen by mutableStateOf<String?>(null)
        private set

    fun opened() {
        toOpen = null
    }

    fun take(from: Uri) {
        // another app's word is taken only for what it hands over, never for a file of ours
        if (from.scheme != "content") return
        taking?.cancel()
        offer = null
        taking = scope.launch {
            try {
                val (file, hash) = withContext(Dispatchers.IO) { copy(from) }
                val here = withContext(Dispatchers.IO) {
                    books.observeBooks().first()
                        .firstOrNull { it.contentHash == hash && isThere(context, it.uri) }
                }
                if (here != null) {
                    toOpen = here.uri
                    return@launch
                }
                val read = parser.parse(Uri.fromFile(file).toString())
                val next = Offer(
                    file, read.title, read.authors.joinToString(", ").ifEmpty { null },
                    read.details.series?.name, read.cover,
                )
                offer = next
                place(next, preferences.downloadFolderFlow.first())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Incoming", "Could not open $from", e)
                Toast.makeText(context, "Couldn't open that book.", Toast.LENGTH_LONG).show()
            }
        }
    }

    // kept as our own, as the right to read the original does not last
    private fun copy(from: Uri): Pair<File, String> {
        val folder = File(context.cacheDir, "incoming").apply { mkdirs() }
        val temp = File.createTempFile("book", ".part", folder)
        try {
            val input = context.contentResolver.openInputStream(from)
                ?: throw IOException("Nothing to read")
            input.use { source ->
                temp.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var size = 0L
                    while (true) {
                        val many = source.read(buffer)
                        if (many < 0) break
                        size += many
                        if (size > LARGEST) throw IOException("Too large to be a book")
                        out.write(buffer, 0, many)
                    }
                }
            }
            val hash = temp.inputStream().use(::sha256)
            val file = File(folder, "$hash.epub")
            if (!temp.renameTo(file)) throw IOException("Could not keep the file")
            // only the latest is kept
            folder.listFiles()?.filter { it != file }?.forEach { it.delete() }
            return file to hash
        } finally {
            temp.delete()
        }
    }

    // where it would go in the books folder at [root]
    private suspend fun place(offer: Offer, root: String) = withContext(Dispatchers.IO) {
        if (root.isEmpty() || !canWrite(context, root)) return@withContext
        val name = DocumentFile.fromTreeUri(context, root.toUri())?.takeIf { it.exists() }?.name
            ?: return@withContext
        val folder = if (preferences.downloadOneFolderFlow.first()) ""
        else suggestFolder(saver.foldersIn(root), offer.author, offer.series)
        offer.destination = Destination(root, name, folder)
    }

    /** The books folder, picked for the first time. */
    fun useBooksFolder(uri: Uri) {
        val book = offer ?: return
        scope.launch {
            runCatching { keepFolder(context, uri) }.onSuccess {
                preferences.setDownloadFolder(uri.toString())
                place(book, uri.toString())
            }
        }
    }

    /** Some other folder, for this book alone. */
    fun useOtherFolder(uri: Uri) {
        val book = offer ?: return
        runCatching { keepFolder(context, uri) }.onSuccess {
            book.destination = Destination(uri.toString(), it, "")
        }
    }

    fun add() {
        val book = offer ?: return
        val destination = book.destination ?: return
        if (book.saving) return
        book.saving = true
        book.error = null
        scope.launch {
            try {
                val saved = saver.save(book.file, destination, fileName(book.title, book.author))
                if (!saved.inLibrary) Toast.makeText(
                    context, "Saved, but not yet in your library.", Toast.LENGTH_LONG,
                ).show()
                if (offer === book) {
                    offer = null
                    toOpen = saved.book ?: Uri.fromFile(book.file).toString()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Incoming", "Could not save the book", e)
                book.error = "Couldn't save it there. Try another folder."
            } finally {
                book.saving = false
            }
        }
    }

    fun justRead() {
        val book = offer ?: return
        offer = null
        toOpen = Uri.fromFile(book.file).toString()
    }

    fun dismiss() {
        offer = null
    }
}
