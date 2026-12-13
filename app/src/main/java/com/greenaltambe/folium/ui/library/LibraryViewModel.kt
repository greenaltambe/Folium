package com.greenaltambe.folium.ui.library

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
                    hashOf = { uri ->
                        resolver.openInputStream(uri.toUri())?.use(::sha256)
                    },
                )
            }
        }
    }

    /** Whether the books are in a grid; null until the saved choice has been read. */
    var asGrid by mutableStateOf<Boolean?>(null)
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
        loadLibrary()
        readOlderBooks()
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

    fun toggle(uri: String) {
        val picked = selected ?: return
        // putting the last one back ends the picking
        selected = (if (uri in picked) picked - uri else picked + uri).ifEmpty { null }
    }

    fun setSeries(books: List<ShelvedBook>, name: String, start: Double?, fromTitles: Boolean) {
        viewModelScope.launch {
            seriesFor(books, name, start, fromTitles).forEach { (shelved, series, index) ->
                shelved.book.contentHash?.let { bookRepository.setSeries(it, series, index) }
            }
        }
        selected = null
    }

    fun setStatus(book: ShelvedBook, status: ReadStatus) {
        val hash = book.book.contentHash ?: return
        viewModelScope.launch { bookRepository.setStatus(hash, status.name) }
    }

    fun removeSeries(book: ShelvedBook) {
        val hash = book.book.contentHash ?: return
        viewModelScope.launch { bookRepository.setSeries(hash, "", null) }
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
        viewModelScope.launch {
            books.mapNotNull { it.book.contentHash }
                .forEach { bookRepository.setAuthor(it, author) }
        }
    }

    // each keeps its number; another series' name joins the two
    fun renameSeries(books: List<ShelvedBook>, name: String) {
        viewModelScope.launch {
            books.forEach { shelved ->
                shelved.book.contentHash?.let {
                    bookRepository.setSeries(it, name, shelved.seriesIndex)
                }
            }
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
                ::shelve,
            ).collect {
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
