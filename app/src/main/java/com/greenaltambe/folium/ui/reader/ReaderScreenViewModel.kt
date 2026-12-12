package com.greenaltambe.folium.ui.reader

import androidx.compose.runtime.mutableStateListOf
import kotlin.math.abs
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.greenaltambe.folium.data.db.BookmarkDao
import com.greenaltambe.folium.data.db.Bookmark
import com.greenaltambe.folium.data.preferences.ReaderThemes
import com.greenaltambe.folium.data.preferences.ReaderTheme
import com.greenaltambe.folium.data.db.ReaderThemeRepository
import android.util.Log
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
import com.greenaltambe.folium.data.db.BookRepository
import com.greenaltambe.folium.data.db.ReadingProgressRepository
import com.greenaltambe.folium.data.parser.BookSession
import com.greenaltambe.folium.data.parser.EpubParser
import com.greenaltambe.folium.data.preferences.ReaderPreferences
import com.greenaltambe.folium.data.preferences.ReaderPreferencesRepository
import com.greenaltambe.folium.data.preferences.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// This is the ui state that will store the state of the reader screen
sealed class ReaderScreenUiState {
    object Loading : ReaderScreenUiState()
    data class Error(val exception: Throwable) : ReaderScreenUiState()
    data class Success(
        val bookSession: BookSession,
        val title: String = "", // shown in the top bar
        val currentChapterIndex: Int = 0,
        // element id to scroll to once the chapter is loaded (null = none)
        val pendingFragment: String? = null,
        // scroll fraction 0.0..1.0 used when there is no fragment
        val initialProgress: Double = 0.0,
        // bumped on every navigation, so tapping the same anchor twice is still seen as a new request
        val navigationId: Int = 0,
    ) : ReaderScreenUiState()
}

class ReaderScreenViewModel(
    private val epubParser: EpubParser,
    private val readerPreferencesRepository: ReaderPreferencesRepository,
    private val readingProgressRepository: ReadingProgressRepository,
    private val bookRepository: BookRepository,
    private val readerThemeRepository: ReaderThemeRepository,
    private val bookmarkDao: BookmarkDao,
) : ViewModel() {

    private var _uiState by mutableStateOf<ReaderScreenUiState>(ReaderScreenUiState.Loading)
    val uiState: ReaderScreenUiState
        get() = _uiState

    private var currentBookId: String? = null // The id is so confusing man, i should have just called it uri
    private var loadJob: Job? = null // This is the job that will load the book
    private var bookSession: BookSession? = null // Intance of book session

    val preferences: StateFlow<ReaderPreferences> = readerPreferencesRepository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReaderPreferences()
    )

    companion object {
        private const val TAG = "ReaderScreenViewModel"

        // Viewmodel factory for dependency injection
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as FoliumApplication).container
                val readerPreferencesRepository = container.readerPreferencesRepository
                ReaderScreenViewModel(
                    epubParser = container.epubParser,
                    readerPreferencesRepository = readerPreferencesRepository,
                    readingProgressRepository = container.readingProgressRepository,
                    bookRepository = container.bookRepository,
                    readerThemeRepository = container.readerThemeRepository,
                    bookmarkDao = container.bookmarkDao,
                )
            }
        }
    }

    private val openBookHash = MutableStateFlow<String?>(null)

    // places the reader jumped away from by following a link, newest last
    private val linkHistory = mutableStateListOf<ReaderLocation>()
    val canGoBack: Boolean
        get() = linkHistory.isNotEmpty()

    // follow a link in the text, remembering where it was followed from
    fun followLink(href: String, fragment: String?, from: ReaderLocation) {
        val current = _uiState as? ReaderScreenUiState.Success ?: return
        val found = current.bookSession.book.spine.any { it.href.equals(href, ignoreCase = true) }
        if (found) linkHistory.add(from)
        goToChapter(href, fragment)
    }

    fun goBack() {
        val location = linkHistory.removeLastOrNull() ?: return
        goToChapter(location.chapterIndex, progress = location.chapterProgress)
    }

    fun clearLinkHistory() = linkHistory.clear()

    // the open book's bookmarks, updating as they are added or deleted
    @OptIn(ExperimentalCoroutinesApi::class)
    val bookmarks: StateFlow<List<Bookmark>> = openBookHash.flatMapLatest { hash ->
        if (hash == null) flowOf(emptyList()) else bookmarkDao.observeForBook(hash)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    // ignores a place already saved, e.g. from a quick double tap
    fun addBookmark(location: ReaderLocation, snippet: String) {
        val hash = bookSession?.contentHash ?: return
        val exists = bookmarks.value.any {
            it.chapterIndex == location.chapterIndex &&
                    abs(it.chapterProgress - location.chapterProgress) < 0.005
        }
        if (exists) return
        viewModelScope.launch {
            bookmarkDao.insert(
                Bookmark(
                    bookHash = hash,
                    chapterIndex = location.chapterIndex,
                    chapterProgress = location.chapterProgress,
                    snippet = snippet,
                    createdAt = System.currentTimeMillis(),
                )
            )
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            bookmarkDao.deleteById(id)
        }
    }

    // The main function that calls epub parser, to open a epub session
    fun parseBook(bookId: String) {
        if (currentBookId == bookId && _uiState !is ReaderScreenUiState.Error) return
        currentBookId = bookId
        linkHistory.clear()
        loadJob?.cancel()
        _uiState = ReaderScreenUiState.Loading

        loadJob = viewModelScope.launch {
            try {
                bookSession?.close() // close any previous session
                bookSession = null

                val session = epubParser.openSession(bookId)
                // This isActive returns true when current job is still active
                if (!isActive) {
                    session.close()
                    return@launch // cancel the job if the current job is not active
                }

                bookSession = session
                openBookHash.value = session.contentHash

                // the book id is the file uri, which is also the key of the books table
                val title = bookRepository.getBook(bookId)?.title.orEmpty()

                // resume from the saved position, if any (clamped in case the spine changed)
                val saved = readingProgressRepository.getProgress(session.contentHash)
                val lastIndex = session.book.spine.lastIndex
                _uiState = if (saved != null && lastIndex >= 0) {
                    ReaderScreenUiState.Success(
                        bookSession = session,
                        title = title,
                        currentChapterIndex = saved.chapterIndex.coerceIn(0, lastIndex),
                        initialProgress = saved.chapterProgress.coerceIn(0.0, 1.0),
                    )
                } else {
                    ReaderScreenUiState.Success(bookSession = session, title = title)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open book: $bookId", e)
                _uiState = ReaderScreenUiState.Error(e)
            }
        }
    }

    fun increaseFontScale() {
        viewModelScope.launch {
            val currentScale = preferences.value.fontScale
            readerPreferencesRepository.setFontScale(
                (currentScale + 1).coerceAtMost(200)
            )
        }
    }

    fun decreaseFontScale() {
        viewModelScope.launch {
            val currentScale = preferences.value.fontScale
            readerPreferencesRepository.setFontScale(
                (currentScale - 1).coerceAtLeast(50)
            )
        }
    }

    fun setFontFamily(family: String?) {
        viewModelScope.launch {
            readerPreferencesRepository.setFontFamily(family)
        }
    }

    fun setLayout(layout: ReaderPreferences) {
        viewModelScope.launch {
            readerPreferencesRepository.setLayout(layout)
        }
    }

    // built-in and custom themes
    val themes: StateFlow<List<ReaderTheme>> = readerThemeRepository.observeThemes().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReaderThemes.builtIn
    )

    // saves the theme and puts it in the given slot; [showMode] switches the reader so it is visible
    fun saveTheme(
        id: String?, name: String, background: Int, text: Int, darkSlot: Boolean, showMode: ThemeMode?
    ) {
        viewModelScope.launch {
            val savedId = readerThemeRepository.save(id, name.trim(), background, text)
            readerPreferencesRepository.setSlotTheme(darkSlot, savedId)
            if (showMode != null) readerPreferencesRepository.setThemeMode(showMode)
        }
    }

    fun deleteTheme(id: String) {
        viewModelScope.launch {
            // a slot pointing at the deleted theme goes back to its default
            if (preferences.value.lightThemeId == id) {
                readerPreferencesRepository.setSlotTheme(false, ReaderThemes.PUBLISHER_ID)
            }
            if (preferences.value.darkThemeId == id) {
                readerPreferencesRepository.setSlotTheme(true, ReaderThemes.DARK_ID)
            }
            readerThemeRepository.delete(id)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            readerPreferencesRepository.setThemeMode(mode)
        }
    }

    fun setSlotTheme(darkSlot: Boolean, themeId: String) {
        viewModelScope.launch {
            readerPreferencesRepository.setSlotTheme(darkSlot, themeId)
        }
    }

    // go to another chapter by index, optionally scrolling to a fragment
    // [progress] is where in the chapter to start (0.0 = top, 1.0 = bottom); a fragment wins over it
    fun goToChapter(index: Int, fragment: String? = null, progress: Double = 0.0) {
        val current = _uiState as? ReaderScreenUiState.Success ?: return
        val spineSize = current.bookSession.book.spine.size
        if (index in 0 until spineSize) {
            _uiState = current.copy(
                currentChapterIndex = index,
                pendingFragment = fragment,
                initialProgress = progress,
                navigationId = current.navigationId + 1,
            )
            // a fragment jump is not persisted: its position is only known after scrolling
            saveProgress(ReaderLocation(index, if (fragment == null) progress else 0.0))
        }
    }

    // persist the reading position for the open book
    fun saveProgress(location: ReaderLocation) {
        val hash = bookSession?.contentHash ?: return
        viewModelScope.launch {
            // on Back the ViewModel is cleared right after this call, which would cancel the save
            withContext(NonCancellable) {
                readingProgressRepository.saveProgress(
                    hash, location.chapterIndex, location.chapterProgress
                )
            }
        }
    }

    // going back a chapter lands at its END, as if the user had scrolled up into it
    fun goToPreviousChapter() {
        val current = _uiState as? ReaderScreenUiState.Success ?: return
        goToChapter(current.currentChapterIndex - 1, progress = 1.0)
    }

    // go to another chapter by href, optionally scrolling to a fragment
    fun goToChapter(href: String, fragment: String? = null) {
        val current = _uiState as? ReaderScreenUiState.Success ?: return

        // look through all the spine items, and find the one that matches the href
        val index = current.bookSession.book.spine.indexOfFirst { item ->
            item.href.equals(href, ignoreCase = true)
        }

        if (index == -1) {
            Log.w(TAG, "No spine entry found for href: $href")
            return
        }

        goToChapter(index, fragment)
    }

    override fun onCleared() {
        loadJob?.cancel()
        bookSession?.close()
        bookSession = null
    }
}
