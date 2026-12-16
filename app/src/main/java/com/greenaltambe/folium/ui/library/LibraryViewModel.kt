package com.greenaltambe.folium.ui.library

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import com.greenaltambe.folium.data.db.ScanDirectoryRepository
import com.greenaltambe.folium.data.db.BookState
import com.greenaltambe.folium.data.parser.FileDetails
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.ui.folders.FolderOrder
import android.util.Log
import androidx.core.net.toUri
import com.greenaltambe.folium.data.parser.BookMetadataParser
import kotlin.coroutines.cancellation.CancellationException
import com.greenaltambe.folium.data.db.BookRepository
import com.greenaltambe.folium.data.preferences.ReaderPreferencesRepository
import com.greenaltambe.folium.data.db.ReadingProgressRepository
import com.greenaltambe.folium.data.util.sha256
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed class LibraryUiState {
    object Loading : LibraryUiState()
    data class Success(val library: List<ShelvedBook>) : LibraryUiState()
    data class Error(val exception: Throwable) : LibraryUiState()
}

class LibraryViewModel(
    private val bookRepository: BookRepository,
    private val preferences: ReaderPreferencesRepository,
    private val progressRepository: ReadingProgressRepository,
    private val hashOf: (String) -> String?, // of the file at a uri
    private val parser: BookMetadataParser,
    private val folders: ScanDirectoryRepository,
) : ViewModel() {
    private var _uiState by mutableStateOf<LibraryUiState>(LibraryUiState.Loading)
    val uiState: LibraryUiState
        get() = _uiState

    companion object {
        val Factory : ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as FoliumApplication).container
                val bookRepository = container.bookRepository
                val resolver = (this[APPLICATION_KEY] as FoliumApplication).contentResolver
                LibraryViewModel(
                    bookRepository = bookRepository,
                    preferences = container.readerPreferencesRepository,
                    progressRepository = container.readingProgressRepository,
                    parser = container.epubMetadataParser,
                    folders = container.scanDirectoryRepository,
                    hashOf = { uri ->
                        resolver.openInputStream(uri.toUri())?.use(::sha256)
                    },
                )
            }
        }
    }

    /** A change to several books that can still be taken back. */
    class Change(
        val message: String,
        val before: List<BookState>,
        val series: String?, // whose shelf was open
    )

    var change by mutableStateOf<Change?>(null)
        private set
    var collections by mutableStateOf(listOf(favourites)) // Favourites first
        private set
    var scanning by mutableStateOf(false) // looking through the folders for books
        private set
    var unread by mutableStateOf<String?>(null) // folders the last look could not read
    var hasFolders by mutableStateOf(false)
        private set

    /** Whether the books are in a grid; null until the saved choice has been read. */
    var asGrid by mutableStateOf<Boolean?>(null)
        private set

    var gridWrap by mutableStateOf(false) // groups in the grid wrap rather than scroll
        private set

    var openMotion by mutableStateOf(false)
        private set
    var holdMotion by mutableStateOf(false)
        private set

    var foldersGrid by mutableStateOf(true) // the folders page as tiles rather than rows
        private set

    // the folders page keeps an order of its own
    var folderSort by mutableStateOf(LibrarySort.TITLE)
        private set
    var folderReversed by mutableStateOf(false)
        private set
    var folderOrder by mutableStateOf(FolderOrder.NAME)
        private set

    var sort by mutableStateOf(LibrarySort.RECENT)
        private set
    var reversed by mutableStateOf(false) // the sort, the other way round
        private set
    var statusPills by mutableStateOf(true) // whether they stand under the top bar
        private set
    var countPlates by mutableStateOf(true) // how many books, under each series
        private set
    var groupPlates by mutableStateOf(true) // the names of the shelves
        private set

    /** What is being searched for; null while no search is open. */
    var query by mutableStateOf<String?>(null)

    /** The only kind of book to show; null for all of them. */
    var only by mutableStateOf<ReadStatus?>(null)

    var group by mutableStateOf(LibraryGroup.NONE)
        private set

    /** The group whose books are all being seen, in the grid. */
    var openGroup by mutableStateOf<String?>(null)

    /** The series whose own shelf is open. */
    var openSeries by mutableStateOf<String?>(null)

    /** The uris of the books picked, in the order picked; null when not picking. */
    var selected by mutableStateOf<List<String>?>(null)

    init {
        viewModelScope.launch {
            preferences.libraryGroupFlow.collect { saved ->
                group = LibraryGroup.entries.find { it.name == saved } ?: LibraryGroup.NONE
            }
        }
        viewModelScope.launch { preferences.libraryGridFlow.collect { asGrid = it } }
        viewModelScope.launch { preferences.openMotionFlow.collect { openMotion = it } }
        viewModelScope.launch { preferences.holdMotionFlow.collect { holdMotion = it } }
        viewModelScope.launch { preferences.foldersGridFlow.collect { foldersGrid = it } }
        viewModelScope.launch {
            preferences.folderSortFlow.collect { saved ->
                folderSort = LibrarySort.entries.find { it.name == saved } ?: LibrarySort.TITLE
            }
        }
        viewModelScope.launch { preferences.folderReversedFlow.collect { folderReversed = it } }
        viewModelScope.launch {
            preferences.folderOrderFlow.collect { saved ->
                folderOrder = FolderOrder.entries.find { it.name == saved } ?: FolderOrder.NAME
            }
        }
        viewModelScope.launch { preferences.gridWrapFlow.collect { gridWrap = it } }
        viewModelScope.launch {
            preferences.statusPillsFlow.collect { statusPills = it }
        }
        viewModelScope.launch { preferences.countPlatesFlow.collect { countPlates = it } }
        viewModelScope.launch { preferences.groupPlatesFlow.collect { groupPlates = it } }
        viewModelScope.launch {
            preferences.libraryReversedFlow.collect { reversed = it }
        }
        viewModelScope.launch {
            preferences.librarySortFlow.collect { saved ->
                sort = LibrarySort.entries.find { it.name == saved } ?: LibrarySort.RECENT
            }
        }
        viewModelScope.launch {
            folders.observeDirectories().collect { hasFolders = it.isNotEmpty() }
        }
        viewModelScope.launch {
            bookRepository.observeCollections().collect { made ->
                collections = listOf(favourites) + made.sortedBy { it.name.lowercase() }
            }
        }
        loadLibrary()
        readOlderBooks()
    }

    fun showFoldersAsGrid(grid: Boolean) {
        viewModelScope.launch { preferences.setFoldersGrid(grid) }
    }

    fun sortFolderBooks(sort: LibrarySort) {
        viewModelScope.launch { preferences.setFolderSort(sort.name) }
    }

    fun reverseFolderBooks(reversed: Boolean) {
        viewModelScope.launch { preferences.setFolderReversed(reversed) }
    }

    fun orderFolders(order: FolderOrder) {
        viewModelScope.launch { preferences.setFolderOrder(order.name) }
    }

    fun reverse(reversed: Boolean) {
        viewModelScope.launch { preferences.setLibraryReversed(reversed) }
    }

    fun sortBy(sort: LibrarySort) {
        viewModelScope.launch { preferences.setLibrarySort(sort.name) }
    }

    fun groupBy(group: LibraryGroup) {
        openSeries = null
        openGroup = null
        viewModelScope.launch { preferences.setLibraryGroup(group.name) }
    }

    /** Picks all of [uris], or lets them all go if all were picked; starts picking if need be. */
    fun toggleAll(uris: List<String>) {
        val picked = selected.orEmpty()
        selected = (if (picked.containsAll(uris)) picked - uris.toSet() else (picked + uris).distinct())
            .ifEmpty { null }
    }

    fun toggle(uri: String) {
        val picked = selected ?: return
        // putting the last one back ends the picking
        selected = (if (uri in picked) picked - uri else picked + uri).ifEmpty { null }
    }

    fun setCollected(books: List<ShelvedBook>, collection: Long, inIt: Boolean) {
        val hashes = books.mapNotNull { it.book.contentHash }
        viewModelScope.launch { bookRepository.setCollected(collection, hashes, inIt) }
    }

    fun createCollection(name: String, books: List<ShelvedBook>) {
        val hashes = books.mapNotNull { it.book.contentHash }
        viewModelScope.launch { bookRepository.createCollection(name, hashes) }
    }

    fun renameCollection(id: Long, name: String) {
        viewModelScope.launch { bookRepository.renameCollection(id, name) }
    }

    fun deleteCollection(id: Long) {
        openGroup = null
        viewModelScope.launch { bookRepository.deleteCollection(id) }
    }

    /** Looks through every folder again, for books added or gone. */
    fun rescan() {
        if (scanning) return
        scanning = true
        unread = null
        viewModelScope.launch {
            try {
                coroutineScope {
                    folders.getDirectories().map { folder ->
                        async {
                            // one that cannot be read does not stop the others
                            try {
                                folders.scanDirectory(folder)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.w("Library", "Could not scan ${folder.displayName}", e)
                                unread = listOfNotNull(unread, folder.displayName).joinToString()
                            }
                        }
                    }.awaitAll()
                }
            } finally {
                scanning = false
            }
        }
    }

    fun addFolder(uri: String, name: String) {
        viewModelScope.launch {
            folders.addDirectory(uri, name)
            rescan()
        }
    }

    // does [to] each of [books], remembering how they were
    private fun changing(
        books: List<ShelvedBook>,
        message: String,
        to: suspend (ShelvedBook, String) -> Unit,
    ) {
        val series = openSeries
        viewModelScope.launch {
            val hashes = books.mapNotNull { it.book.contentHash }.toSet()
            val now = bookRepository.observeStates().first().filter { it.bookHash in hashes }
            books.forEach { book -> book.book.contentHash?.let { to(book, it) } }
            // several changes before the offer is seen are undone together, to the earliest
            val earlier = change?.before.orEmpty()
            val kept = earlier.map { it.bookHash }.toSet()
            change = Change(
                message, earlier + now.filterNot { it.bookHash in kept },
                change?.series ?: series,
            )
        }
    }

    private fun counted(books: List<ShelvedBook>) =
        if (books.size == 1) "1 book" else "${books.size} books"

    fun undo() {
        val last = change ?: return
        change = null
        // a renamed series' page goes back with its name
        if (openSeries != null) openSeries = last.series
        viewModelScope.launch { bookRepository.restore(last.before) }
    }

    fun keepChange() {
        change = null
    }

    fun setSeries(
        books: List<ShelvedBook>, name: String, start: Double?, fromTitles: Boolean,
        byHand: Map<String, Double> = emptyMap(), // numbers already worked out, by book
    ) {
        val given = seriesFor(books, name, start, fromTitles)
            .associate { it.first.book.uri to (it.second to (byHand[it.first.book.uri] ?: it.third)) }
        changing(books, "Series changed for ${counted(books)}") { book, hash ->
            val (series, index) = given.getValue(book.book.uri)
            bookRepository.setSeries(hash, series, index)
        }
        selected = null
    }

    fun setStatuses(books: List<ShelvedBook>, status: ReadStatus) {
        changing(books, "${counted(books)} marked ${status.label}") { _, hash ->
            bookRepository.setStatus(hash, status.name)
        }
    }

    fun resetSeries(books: List<ShelvedBook>) {
        changing(books, "Using the file's series for ${counted(books)}") { _, hash ->
            bookRepository.resetSeries(hash)
        }
    }

    fun setStatus(book: ShelvedBook, status: ReadStatus) {
        val hash = book.book.contentHash ?: return
        viewModelScope.launch { bookRepository.setStatus(hash, status.name) }
    }

    fun removeSeries(books: List<ShelvedBook>) {
        changing(books, "${counted(books)} taken out of the series") { _, hash ->
            bookRepository.setSeries(hash, "", null)
        }
    }

    fun setNames(book: ShelvedBook, title: String?, author: String?) {
        val hash = book.book.contentHash ?: return
        viewModelScope.launch { bookRepository.setNames(hash, title, author) }
    }

    fun startOver(book: ShelvedBook) {
        val hash = book.book.contentHash ?: return
        viewModelScope.launch {
            progressRepository.clear(hash)
            bookRepository.setStatus(hash, null)
        }
    }

    fun remove(book: ShelvedBook) {
        val hash = book.book.contentHash ?: return
        viewModelScope.launch { bookRepository.setHidden(hash, true) }
    }

    fun setAuthor(books: List<ShelvedBook>, author: String?) {
        changing(books, "Author changed for ${counted(books)}") { _, hash ->
            bookRepository.setAuthor(hash, author)
        }
    }

    // each keeps its number; another series' name joins the two
    fun renameSeries(books: List<ShelvedBook>, name: String) {
        changing(books, "Series renamed to $name") { shelved, hash ->
            bookRepository.setSeries(hash, name, shelved.seriesIndex)
        }
    }

    /** What the file says of itself, for showing. */
    suspend fun detailsOf(uri: String): FileDetails =
        runCatching { parser.parseDetails(uri) }.getOrDefault(FileDetails())

    suspend fun coverOf(uri: String): ByteArray? =
        runCatching { parser.coverBytes(uri) }.getOrNull()

    fun loadLibrary() {
        _uiState = LibraryUiState.Loading
        viewModelScope.launch {
            combine(
                bookRepository.observeBooks(),
                bookRepository.observeStates(),
                progressRepository.observeAll(),
                bookRepository.observeCollections(),
                bookRepository.observeMembers(),
                ::shelve,
            ).flowOn(Dispatchers.Default).collect { // sorting it out is not for the screen
                _uiState = LibraryUiState.Success(it)
            }
        }
    }

    // books scanned before their hash or details were kept get them now, without another scan
    private fun readOlderBooks() {
        viewModelScope.launch(Dispatchers.IO) {
            bookRepository.observeBooks().first()
                .filter { it.contentHash == null || it.series == null || it.genres == null }
                .forEach { book ->
                    // a file that has gone or cannot be read is left for the next scan
                    try {
                        if (book.contentHash == null) {
                            hashOf(book.uri)?.let { bookRepository.setHash(book.uri, it) }
                        }
                        if (book.series == null || book.genres == null) {
                            bookRepository.setFileDetails(book.uri, parser.parseDetails(book.uri))
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w("Library", "Could not read ${book.uri}", e)
                    }
                }
        }
    }
}
