package com.greenaltambe.folium.ui.library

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
import androidx.core.net.toUri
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
                    hashOf = { uri ->
                        resolver.openInputStream(uri.toUri())?.use(::sha256)
                    },
                )
            }
        }
    }

    /** Whether the books are listed; null until the saved choice has been read. */
    var asList by mutableStateOf<Boolean?>(null)
        private set

    var sort by mutableStateOf(LibrarySort.RECENT)
        private set

    /** What is being searched for; null while no search is open. */
    var query by mutableStateOf<String?>(null)

    /** The only kind of book to show; null for all of them. */
    var only by mutableStateOf<ReadStatus?>(null)

    init {
        viewModelScope.launch { preferences.libraryAsListFlow.collect { asList = it } }
        viewModelScope.launch {
            preferences.librarySortFlow.collect { saved ->
                sort = LibrarySort.entries.find { it.name == saved } ?: LibrarySort.RECENT
            }
        }
        loadLibrary()
        hashOlderBooks()
    }

    fun showAsList(list: Boolean) {
        viewModelScope.launch { preferences.setLibraryAsList(list) }
    }

    fun sortBy(sort: LibrarySort) {
        viewModelScope.launch { preferences.setLibrarySort(sort.name) }
    }

    fun setStatus(book: ShelvedBook, status: ReadStatus) {
        val hash = book.book.contentHash ?: return
        viewModelScope.launch { bookRepository.setStatus(hash, status.name) }
    }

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

    // books scanned before hashes were kept get theirs now, without waiting for another scan
    private fun hashOlderBooks() {
        viewModelScope.launch(Dispatchers.IO) {
            bookRepository.observeBooks().first().filter { it.contentHash == null }.forEach {
                // a file that has gone or cannot be read is left for the next scan
                val hash = runCatching { hashOf(it.uri) }.getOrNull() ?: return@forEach
                bookRepository.setHash(it.uri, hash)
            }
        }
    }
}
