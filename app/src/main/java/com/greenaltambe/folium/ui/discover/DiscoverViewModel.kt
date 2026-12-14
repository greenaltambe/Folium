package com.greenaltambe.folium.ui.discover

import com.greenaltambe.folium.data.parser.BookMetadataParser
import com.greenaltambe.folium.data.download.Download
import android.os.Bundle
import java.net.URI
import kotlinx.coroutines.flow.combine
import com.greenaltambe.folium.data.download.searchAddress
import com.greenaltambe.folium.data.download.catalogueAddress
import com.greenaltambe.folium.data.download.SearchLink
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.db.BookRepository
import com.greenaltambe.folium.data.download.BookSaver
import com.greenaltambe.folium.data.download.Catalogue
import com.greenaltambe.folium.data.download.Destination
import com.greenaltambe.folium.data.download.Entry
import com.greenaltambe.folium.data.download.bookOf
import com.greenaltambe.folium.data.download.canWrite
import com.greenaltambe.folium.data.download.epubOf
import com.greenaltambe.folium.data.download.fileName
import com.greenaltambe.folium.data.download.keepFolder
import com.greenaltambe.folium.data.download.suggestFolder
import com.greenaltambe.folium.data.parser.Creator
import com.greenaltambe.folium.data.parser.authorsFrom
import com.greenaltambe.folium.data.parser.normalizeForSearch
import com.greenaltambe.folium.data.preferences.ReaderPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.net.URLEncoder

private const val GUTENBERG = "https://www.gutenberg.org/ebooks/search.opds/"

private const val RANDOM = "$GUTENBERG?sort_order=random"

/** A kind of book to browse, which the catalogue answers as a search. */
enum class Topic(val label: String, val words: String) {
    FICTION("Fiction", "fiction"),
    ADVENTURE("Adventure", "adventure"),
    DETECTIVE("Detective", "detective"),
    ROMANCE("Romance", "love stories"),
    SCIENCE_FICTION("Science fiction", "science fiction"),
    POETRY("Poetry", "poetry"),
    HISTORY("History", "history"),
    CHILDREN("Children", "children"),
}

/** A list gone into, what to call it, and how far down it has been read. */
class Opened(val name: String, val listing: Listing) {
    val scroll = LazyListState()
}

/** A catalogue or website the reader has added. */
data class Library(val url: String, val name: String, val web: Boolean = false)

/** A book on its way from a website, and how far it has got. */
class Fetching(val name: String) {
    var progress by mutableStateOf(0f)
}

/** One list on screen, filled a page at a time. */
class Listing(val url: String) {
    var entries by mutableStateOf<List<Entry>>(emptyList())
    var next by mutableStateOf<String?>(url)
    var loading by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var search by mutableStateOf<SearchLink?>(null) // how its catalogue is searched
}

/** A book being looked at, and how fetching it stands. [key] is the line it was opened from. */
class Chosen(
    val book: Entry,
    val key: String,
    val file: File? = null, // already on the phone, as one fetched from a website is
    val picture: String? = null, // its own cover, read out of that file
    val series: String? = null,
) {
    val authors = authorsFrom(book.authors.map { Creator(it, null) })
    val author: String? = authors.firstOrNull()
    var destination by mutableStateOf<Destination?>(null) // null until a books folder is picked
    var placing by mutableStateOf(true) // still working out where it would go
    var folders by mutableStateOf<List<String>>(emptyList())
    var progress by mutableStateOf<Float?>(null) // while fetching and saving
    var writing by mutableStateOf(false) // fetched, and being saved: too late to cancel
    var adding by mutableStateOf(false) // saved, and being added to the library
    var saved by mutableStateOf<String?>(null) // where to open it from, once in the library
    var job: Job? = null
    var done by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

class DiscoverViewModel(
    private val context: Context,
    private val saver: BookSaver,
    private val books: BookRepository,
    private val preferences: ReaderPreferencesRepository,
    private val parser: BookMetadataParser,
) : ViewModel() {
    val popular = Listing("$GUTENBERG?sort_order=downloads")
    val latest = Listing("$GUTENBERG?sort_order=release_date")

    /** The added catalogues, and the one in view; null for Gutenberg. */
    var libraries by mutableStateOf<List<Library>>(emptyList())
        private set
    var library by mutableStateOf<Library?>(null)
        private set

    // each added catalogue's first list, keeping its place while another is looked at
    private val roots = mutableMapOf<String, Opened>()
    val root: Opened?
        get() = library?.takeIf { !it.web }
            ?.let { at -> roots.getOrPut(at.url) { Opened(at.name, Listing(at.url)) } }

    // where each website was left, with the way back through it
    val pages = mutableMapOf<String, Bundle>()
    var taking by mutableStateOf<Fetching?>(null) // a book coming from a website
        private set
    private var takingJob: Job? = null

    private fun stored(all: List<Library>) = all.map { Triple(it.url, it.name, it.web) }

    var adding by mutableStateOf(false) // an address is being tried
        private set
    var addError by mutableStateOf<String?>(null)

    fun use(chosen: Library?) {
        viewModelScope.launch { preferences.setLibraryShown(chosen?.url.orEmpty()) }
    }

    /** Tries [typed] as a catalogue's address and, if it answers as one, keeps and shows it. */
    fun add(typed: String, web: Boolean, done: () -> Unit) {
        val url = catalogueAddress(typed)
        if (url == null) {
            addError = "Type a web address. Only secure ones (https) work."
            return
        }
        if (web) {
            val name = URI(url).host.orEmpty().removePrefix("www.")
            keep(Library(url, name, web = true))
            addError = null
            done()
            return
        }
        if (adding) return
        adding = true
        addError = null
        viewModelScope.launch {
            try {
                val feed = Catalogue.feed(url)
                check(feed.entries.isNotEmpty())
                val name = feed.title.ifBlank { URI(url).host.orEmpty() }
                    .replace('\t', ' ').take(60)
                keep(Library(url, name))
                done()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Discover", "Not a catalogue: $url", e)
                addError = when {
                    e.message == "Server said 401" ->
                        "This catalogue needs a sign-in, which Folium can't do yet."

                    else -> "No catalogue answered there. Check the address: it should be an " +
                            "OPDS feed, not the web page."
                }
            } finally {
                adding = false
            }
        }
    }

    private fun keep(added: Library) {
        viewModelScope.launch {
            preferences.setLibraries(stored(libraries.filter { it.url != added.url } + added))
            preferences.setLibraryShown(added.url)
        }
    }

    fun remove(gone: Library) {
        roots.remove(gone.url)
        pages.remove(gone.url)
        viewModelScope.launch {
            preferences.setLibraryShown("")
            preferences.setLibraries(stored(libraries.filter { it.url != gone.url }))
        }
    }

    // lists gone into from the front page, the last on top
    private val trail = mutableStateListOf<Opened>()
    val open: Opened? get() = trail.lastOrNull()

    /** What is being searched for; null when not searching. */
    var query by mutableStateOf<String?>(null)
        private set

    /** The library's own books, by name, to tick the ones already had. */
    var had by mutableStateOf<Map<String, List<String>>>(emptyMap())
        private set

    init {
        viewModelScope.launch {
            books.observeBooks().collect { all ->
                had = all.groupBy({ plain(it.title) }, { plain(it.author.orEmpty()) })
            }
        }
    }

    private fun plain(text: String) = normalizeForSearch(text).trim().lowercase()

    fun has(title: String, author: String?): Boolean {
        val by = had[plain(title)] ?: return false
        return author.isNullOrBlank() || by.any { plain(author) in it }
    }

    fun show(name: String, listing: Listing) {
        trail.add(Opened(name, listing))
    }

    fun show(topic: Topic) = show(
        topic.label,
        Listing("$GUTENBERG?sort_order=downloads&query=" + URLEncoder.encode(topic.words, "UTF-8")),
    )

    fun surprise() = show("Surprise me", Listing(RANDOM))

    fun typed(text: String?) {
        query = text
        if (text.isNullOrEmpty()) {
            stopOpening()
            trail.clear()
        }
    }

    fun search() {
        val words = query?.trim().orEmpty()
        if (words.isEmpty()) return
        trail.clear()
        val link = root?.listing?.search
        if (library == null) {
            show("Search", Listing("$GUTENBERG?query=" + URLEncoder.encode(words, "UTF-8")))
        } else if (link != null) viewModelScope.launch {
            try {
                val template = if (link.description) Catalogue.searchTemplate(link.url)
                else link.url
                show("Search", Listing(searchAddress(checkNotNull(template), words)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Discover", "Could not search ${link.url}", e)
                Toast.makeText(context, "Couldn't search this library.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun back() {
        stopOpening()
        trail.removeLastOrNull()
        if (trail.isEmpty()) query = null
    }

    var opening by mutableStateOf<Entry?>(null) // the line being opened
        private set

    var chosen by mutableStateOf<Chosen?>(null)
        private set
    private var fetching: Job? = null

    // downloads under way, by the line each was opened from, so that reopening shows them
    private val running = mutableStateMapOf<String, Chosen>()

    fun isFetching(entry: Entry): Boolean = entry.more in running

    private fun stopOpening() {
        fetching?.cancel()
        opening = null
    }

    /** The next page, asked for only as the end of the list comes into view. */
    fun more(listing: Listing) {
        val url = listing.next ?: return
        if (listing.loading) return
        listing.loading = true
        listing.failed = false
        viewModelScope.launch {
            try {
                val feed = Catalogue.feed(url)
                listing.entries += feed.entries
                listing.next = feed.next
                feed.search?.let { listing.search = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Discover", "Could not read $url", e)
                listing.failed = true
            } finally {
                listing.loading = false
            }
        }
    }

    /** A line of a list: a book to look at, or a further list. */
    fun open(entry: Entry) {
        stopOpening()
        running[entry.more ?: entry.title]?.let {
            chosen = it
            return
        }
        if (entry.downloads.isNotEmpty()) return choose(entry, entry.more ?: entry.title)
        val url = entry.more ?: return
        opening = entry
        fetching = viewModelScope.launch {
            try {
                val feed = Catalogue.feed(url)
                val book = bookOf(feed)
                if (book != null) choose(book, url) else show(
                    entry.title,
                    Listing(url).apply {
                        entries = feed.entries
                        next = feed.next
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Discover", "Could not read $url", e)
                Toast.makeText(context, "Couldn't get this. Check your connection.", Toast.LENGTH_SHORT)
                    .show()
            } finally {
                // a later tap has its own
                if (fetching === coroutineContext[Job]) opening = null
            }
        }
    }

    fun close() {
        // a fetched file not being saved is not kept
        chosen?.let { if (it.progress == null) it.file?.delete() }
        chosen = null
    }

    /**
     * Fetches what a website has handed over. [headers] are what the browser would have sent,
     * which some sites want before they give a file up.
     */
    fun take(url: String, name: String, headers: (String) -> Map<String, String>) {
        takingJob?.cancel()
        val now = Fetching(name)
        taking = now
        takingJob = viewModelScope.launch {
            val temp = File.createTempFile("web", ".epub", context.cacheDir)
            var kept = false
            try {
                Catalogue.download(url, temp, headers) { now.progress = it }
                val read = parser.parse(Uri.fromFile(temp).toString())
                val title = read.title.ifEmpty { name.removeSuffix(".epub") }
                val entry = Entry(
                    title = title,
                    authors = read.authors,
                    detail = "",
                    summary = "",
                    cover = null,
                    more = null,
                    downloads = listOf(Download(url, "application/epub+zip", temp.length())),
                    language = read.details.language.orEmpty(),
                )
                choose(entry, url, temp, read.cover, read.details.series?.name)
                kept = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Discover", "Could not take $url", e)
                Toast.makeText(context, "Couldn't get that book.", Toast.LENGTH_LONG).show()
            } finally {
                if (!kept) temp.delete()
                if (taking === now) taking = null
            }
        }
    }

    fun stopTaking() {
        takingJob?.cancel()
        taking = null
    }

    private fun choose(
        book: Entry, key: String, file: File? = null, picture: String? = null,
        series: String? = null,
    ) {
        chosen?.let { if (it.progress == null) it.file?.delete() }
        val next = Chosen(book, key, file, picture, series)
        chosen = next
        viewModelScope.launch {
            place(next, preferences.downloadFolderFlow.first())
        }
    }

    // where this book would go in the books folder at [root]
    private suspend fun place(chosen: Chosen, root: String) {
        chosen.placing = true
        try {
            destine(chosen, root)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("Discover", "Could not read the books folder", e)
        } finally {
            chosen.placing = false
        }
    }

    private suspend fun destine(chosen: Chosen, root: String) {
        if (root.isEmpty() || !canWrite(context, root)) return
        val name = DocumentFile.fromTreeUri(context, root.toUri())?.takeIf { it.exists() }?.name
            ?: return
        val there = saver.foldersIn(root)
        chosen.folders = there.map { it.name }
        val folder = if (preferences.downloadOneFolderFlow.first()) ""
        else suggestFolder(there, chosen.author, chosen.series)
        chosen.destination = Destination(root, name, folder)
    }

    /** The books folder, picked for the first time or again. */
    fun useBooksFolder(uri: Uri) {
        val book = chosen ?: return
        viewModelScope.launch {
            runCatching { keepFolder(context, uri) }.onSuccess {
                preferences.setDownloadFolder(uri.toString())
                place(book, uri.toString())
            }
        }
    }

    /** Some other folder, for this book alone. */
    fun useOtherFolder(uri: Uri) {
        val book = chosen ?: return
        runCatching { keepFolder(context, uri) }.onSuccess {
            book.destination = Destination(uri.toString(), it, "")
        }
    }

    fun download() {
        val book = chosen ?: return
        val destination = book.destination ?: return
        val file = epubOf(book.book) ?: return
        if (book.progress != null) return
        book.progress = 0f
        book.error = null
        running[book.key] = book
        book.job = viewModelScope.launch {
            val temp = book.file ?: File.createTempFile("book", ".epub", context.cacheDir)
            try {
                if (book.file == null) {
                    Catalogue.download(file.url, temp) { book.progress = it * 0.95f }
                }
                // an error page is not a book
                if (!temp.inputStream().use { it.read() == 'P'.code && it.read() == 'K'.code }) {
                    error("The download was not a book.")
                }
                book.writing = true
                val saved = saver.save(
                    temp, destination, fileName(book.book.title, book.author),
                ) { book.adding = true }
                book.done = true
                book.saved = saved.book
                val where = when {
                    !saved.inLibrary ->
                        " It couldn't be added to your library: scan your folders in Settings."

                    saved.added != null -> " Added “${saved.added}” to your library folders."
                    else -> ""
                }
                Toast.makeText(
                    context, "Saved ${book.book.title} to ${destination.shown}.$where",
                    Toast.LENGTH_LONG,
                ).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Discover", "Could not save ${file.url}", e)
                book.error = "Couldn't download this. Check your connection and the folder."
            } finally {
                // one from a website is kept for another try, should this one have failed
                if (book.file == null || book.done) temp.delete()
                // unless cancelled and started again, when these are the new one's
                if (book.job === coroutineContext[Job]) {
                    book.progress = null
                    book.writing = false
                    book.adding = false
                    running.remove(book.key)
                }
            }
        }
    }

    /** Stops a download that is still coming in. */
    fun cancel(book: Chosen) {
        if (book.writing) return
        book.job?.cancel()
        book.job = null
        book.progress = null
        running.remove(book.key)
    }

    init {
        viewModelScope.launch {
            combine(preferences.librariesFlow, preferences.libraryShownFlow) { all, shown ->
                all.map { Library(it.first, it.second, it.third) } to shown
            }.collect { (all, shown) ->
                libraries = all
                val at = all.find { it.url == shown }
                if (at != library) {
                    stopOpening()
                    trail.clear()
                    query = null
                    library = at
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FoliumApplication
                DiscoverViewModel(
                    app, app.container.bookSaver, app.container.bookRepository,
                    app.container.readerPreferencesRepository, app.container.epubMetadataParser,
                )
            }
        }
    }
}
