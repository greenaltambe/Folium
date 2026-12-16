package com.greenaltambe.folium.ui.reader

import kotlinx.coroutines.withTimeoutOrNull
import com.greenaltambe.folium.ui.navigation.FoliumAppScreen
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.preferences.ReadingPreferences
import com.greenaltambe.folium.data.preferences.TapPreferences
import com.greenaltambe.folium.data.preferences.StatusBarPreferences
import com.greenaltambe.folium.data.preferences.ReaderFont
import com.greenaltambe.folium.data.preferences.FontRepository
import android.net.Uri
import com.greenaltambe.folium.data.parser.anchorPosition
import kotlinx.coroutines.coroutineScope
import java.util.concurrent.ConcurrentHashMap
import com.greenaltambe.folium.data.parser.searchPattern
import com.greenaltambe.folium.data.parser.SearchScope
import com.greenaltambe.folium.data.parser.SearchOptions
import kotlinx.coroutines.flow.first
import com.greenaltambe.folium.data.preferences.HighlightColors
import com.greenaltambe.folium.data.db.HighlightDao
import com.greenaltambe.folium.data.db.Highlight
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import com.greenaltambe.folium.data.parser.findMatches
import com.greenaltambe.folium.data.parser.chapterText
import com.greenaltambe.folium.data.parser.SearchResult
import com.greenaltambe.folium.ui.reader.components.MAX_SEARCH_RESULTS
import com.greenaltambe.folium.ui.reader.components.SearchUiState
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
        val author: String = "",
        val coverPath: String? = null,
        val file: Book? = null, // the book as the library knows it
        val currentChapterIndex: Int = 0,
        // element id to scroll to once the chapter is loaded (null = none)
        val pendingFragment: String? = null,
        val pendingSearch: SearchTarget? = null, // a search match to highlight and scroll to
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
    private val fontRepository: FontRepository,
    private val bookmarkDao: BookmarkDao,
    private val highlightDao: HighlightDao,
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
                    fontRepository = container.fontRepository,
                    bookmarkDao = container.bookmarkDao,
                    highlightDao = container.highlightDao,
                )
            }
        }
    }

    private val openBookHash = MutableStateFlow<String?>(null)

    var searchState by mutableStateOf(SearchUiState())
        private set
    private var searchJob: Job? = null
    // read once per book, when first needed
    private val chapterTexts = ConcurrentHashMap<Int, String>()

    /** How far into the book (0 to 1) each contents entry starts, keyed by file and fragment. */
    var chapterPositions by mutableStateOf<Map<Pair<String, String?>, Float>>(emptyMap())
        private set
    private var positionsJob: Job? = null

    // the text of every chapter, in reading order
    private suspend fun bookTexts(session: BookSession): List<String> = coroutineScope {
        session.book.spine.mapIndexed { index, file ->
            ensureActive()
            chapterTexts.getOrPut(index) {
                session.read(file.href)?.decodeToString()?.let(::chapterText).orEmpty()
            }
        }
    }

    /** How many characters of text the book has; 0 until the chapter positions are known. */
    var bookLength by mutableStateOf(0)
        private set

    /** How many words it has; known along with [bookLength]. */
    var bookWords by mutableStateOf(0)
        private set

    // called when the contents are first opened
    fun loadChapterPositions() {
        val session = bookSession ?: return
        if (chapterPositions.isNotEmpty() || positionsJob?.isActive == true) return
        positionsJob = viewModelScope.launch {
            chapterPositions = withContext(Dispatchers.Default) {
                val texts = bookTexts(session)
                val lengthBefore = texts.runningFold(0) { total, text -> total + text.length }
                val length = lengthBefore.last().coerceAtLeast(1)
                val words = texts.sumOf { text ->
                    text.indices.count {
                        !text[it].isWhitespace() && (it == 0 || text[it - 1].isWhitespace())
                    }
                }
                withContext(Dispatchers.Main) {
                    bookLength = length
                    bookWords = words
                }
                val bookLength = length.toFloat()

                val positions = mutableMapOf<Pair<String, String?>, Float>()
                val spine = session.book.spine
                spine.forEachIndexed { index, file ->
                    positions[file.href to null] = lengthBefore[index] / bookLength
                }
                // entries that point into the middle of a file
                session.book.toc.groupBy { it.href }.forEach { (href, entries) ->
                    ensureActive()
                    val index = spine.indexOfFirst { it.href.equals(href, ignoreCase = true) }
                    if (index == -1) return@forEach
                    val html = if (entries.any { it.fragment != null }) {
                        session.read(spine[index].href)?.decodeToString().orEmpty()
                    } else ""
                    entries.forEach { entry ->
                        val inside = entry.fragment?.let { anchorPosition(html, it) } ?: 0
                        positions[entry.href to entry.fragment] =
                            (lengthBefore[index] + inside) / bookLength
                    }
                }
                positions
            }
        }
    }

    // where the reader was when search was opened, for searching only the read or unread part
    private var searchPosition: ReaderLocation? = null

    val searchHistory: StateFlow<List<String>> =
        readerPreferencesRepository.searchHistoryFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun rememberSearch() {
        viewModelScope.launch { readerPreferencesRepository.addSearch(searchState.query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { readerPreferencesRepository.clearSearchHistory() }
    }

    fun setSearchPosition(location: ReaderLocation) {
        if (location == searchPosition) return
        searchPosition = location
        if (searchState.options.scope != SearchScope.ALL) search(searchState.query)
    }

    fun search(query: String, options: SearchOptions = searchState.options) {
        searchJob?.cancel()
        val session = bookSession
        val pattern = searchPattern(query, options)
        if (pattern == null || session == null) {
            searchState = SearchUiState(
                query = query,
                options = options,
                invalidPattern = options.regex && query.isNotEmpty() && pattern == null,
            )
            return
        }
        val position = searchPosition
        searchState = SearchUiState(query = query, options = options, isSearching = true)
        searchJob = viewModelScope.launch {
            delay(300) // wait for typing to pause
            val found = withContext(Dispatchers.Default) {
                // every chapter's text is needed, to say how far into the book a match is
                val texts = bookTexts(session)
                val lengthBefore = texts.runningFold(0) { total, text -> total + text.length }
                val bookLength = lengthBefore.last().coerceAtLeast(1)
                // the reader's place, as a character position in the whole book
                val here = position?.let {
                    val index = it.chapterIndex.coerceIn(texts.indices)
                    lengthBefore[index] + (it.chapterProgress * texts[index].length).toInt()
                } ?: 0

                val results = mutableListOf<SearchResult>()
                var total = 0
                for ((index, text) in texts.withIndex()) {
                    ensureActive()
                    for (match in findMatches(text, pattern, index)) {
                        val at = lengthBefore[index] + match.start
                        val wanted = when (options.scope) {
                            SearchScope.ALL -> true
                            SearchScope.READ -> at < here
                            SearchScope.UNREAD -> at >= here
                        }
                        if (!wanted) continue
                        total++
                        // all are counted, but the list stops somewhere sensible
                        if (results.size < MAX_SEARCH_RESULTS) {
                            results += match.copy(bookFraction = at.toFloat() / bookLength)
                        }
                    }
                }
                results to total
            }
            searchState = SearchUiState(
                query = query, options = options, results = found.first, total = found.second
            )
        }
    }

    // jump to a search result; the place searched from is kept, so it can be returned to
    fun openSearchResult(result: SearchResult, from: ReaderLocation) {
        rememberSearch()
        // hopping between results should not pile up places to go back through
        if (linkHistory.isEmpty()) linkHistory.add(from)
        val target = SearchTarget(result.match, result.ordinal)
        goToChapter(result.chapterIndex, search = target)
    }

    // jump to a picture from the list of them, keeping the place left
    fun openImage(chapterIndex: Int, ordinal: Int, from: ReaderLocation) {
        if (linkHistory.isEmpty()) linkHistory.add(from)
        goToChapter(chapterIndex, search = SearchTarget(image = ordinal))
    }

    // a drag along the seek bar; the place left is kept, so it can be returned to
    fun seek(to: ReaderLocation, from: ReaderLocation) {
        if (linkHistory.isEmpty()) linkHistory.add(from)
        goToChapter(to.chapterIndex, progress = to.chapterProgress)
    }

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

    @OptIn(ExperimentalCoroutinesApi::class)
    val highlights: StateFlow<List<Highlight>> = openBookHash.flatMapLatest { hash ->
        if (hash == null) flowOf(emptyList()) else highlightDao.observeForBook(hash)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    // a selection that overlaps existing highlights is merged with them into one
    fun addHighlight(
        chapterIndex: Int, start: Int, end: Int, text: String, onAdded: (Long) -> Unit
    ) {
        val hash = bookSession?.contentHash ?: return
        val overlapping = highlights.value.filter {
            it.chapterIndex == chapterIndex && it.start < end && it.end > start
        }
        var from = start
        var to = end
        var merged = text
        overlapping.forEach { old ->
            if (old.start < from) {
                merged = old.text.take(from - old.start) + merged
                from = old.start
            }
            if (old.end > to) {
                merged += old.text.takeLast(old.end - to)
                to = old.end
            }
        }
        val notes = overlapping.mapNotNull { it.note }.joinToString("\n").ifEmpty { null }
        viewModelScope.launch {
            overlapping.forEach { highlightDao.deleteById(it.id) }
            val id = highlightDao.insert(
                Highlight(
                    bookHash = hash,
                    chapterIndex = chapterIndex,
                    start = from,
                    end = to,
                    text = merged,
                    color = readerPreferencesRepository.highlightSlotFlow.first(),
                    note = notes,
                    createdAt = System.currentTimeMillis(),
                )
            )
            onAdded(id)
        }
    }

    val highlightColors: StateFlow<List<Int>> =
        readerPreferencesRepository.highlightColorsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HighlightColors.defaults
        )

    // recolours one highlight, and makes that slot the one new highlights get
    fun setHighlightSlot(id: Long, slot: Int) {
        viewModelScope.launch {
            highlightDao.setColor(id, slot)
            readerPreferencesRepository.setHighlightSlot(slot)
        }
    }

    // changes a slot's colour, and so every highlight using it
    fun setSlotColor(slot: Int, color: Int) {
        val colors = highlightColors.value.toMutableList()
        colors[slot] = color
        viewModelScope.launch {
            readerPreferencesRepository.setHighlightColors(colors)
        }
    }

    fun setHighlightNote(id: Long, note: String?) {
        viewModelScope.launch {
            highlightDao.setNote(id, note)
        }
    }

    fun deleteHighlight(id: Long) {
        viewModelScope.launch {
            highlightDao.deleteById(id)
        }
    }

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
    fun parseBook(bookId: String, spot: FoliumAppScreen.Reader? = null) {
        if (currentBookId == bookId && _uiState !is ReaderScreenUiState.Error) return
        currentBookId = bookId
        linkHistory.clear()
        searchJob?.cancel()
        searchState = SearchUiState()
        searchPosition = null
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
                chapterTexts.clear()
                positionsJob?.cancel()
                chapterPositions = emptyMap()
                bookLength = 0
                bookWords = 0
                openBookHash.value = session.contentHash

                // the book id is the file uri, which is also the key of the books table
                val book = bookRepository.getBook(bookId)
                val state = bookRepository.state(session.contentHash)
                val title = state?.title ?: book?.title.orEmpty()
                val author = state?.author ?: book?.author.orEmpty()
                val coverPath = book?.coverPath

                // resume from the saved position, if any (clamped in case the spine changed)
                val saved = readingProgressRepository.getProgress(session.contentHash)
                val lastIndex = session.book.spine.lastIndex
                _uiState = if (spot != null && lastIndex >= 0) {
                    val highlight = spot.highlight.takeIf { it >= 0 }
                    // the page can only scroll to a highlight it has been given to draw
                    if (highlight != null) withTimeoutOrNull(2_000) {
                        highlights.first { all -> all.any { it.id == highlight } }
                    }
                    // the place reading stopped at is kept, so it can be returned to
                    if (saved != null) linkHistory.add(
                        ReaderLocation(
                            saved.chapterIndex.coerceIn(0, lastIndex), saved.chapterProgress,
                        )
                    )
                    ReaderScreenUiState.Success(
                        bookSession = session,
                        title = title,
                        author = author,
                        coverPath = coverPath,
                        file = book,
                        currentChapterIndex = spot.chapter.coerceIn(0, lastIndex),
                        initialProgress = spot.progress.coerceIn(0.0, 1.0),
                        pendingSearch = highlight?.let { SearchTarget(highlightId = it) }
                            ?: spot.find.takeIf { it.isNotEmpty() }
                                ?.let { SearchTarget(it, sentence = spot.sentence) },
                    )
                } else if (saved != null && lastIndex >= 0) {
                    ReaderScreenUiState.Success(
                        bookSession = session,
                        title = title,
                        author = author,
                        coverPath = coverPath,
                        file = book,
                        currentChapterIndex = saved.chapterIndex.coerceIn(0, lastIndex),
                        initialProgress = saved.chapterProgress.coerceIn(0.0, 1.0),
                    )
                } else {
                    ReaderScreenUiState.Success(session, title, author, coverPath, file = book)
                }
                loadChapterPositions() // the library is told how far through the book we are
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

    // read from the start, or the footer is first drawn as it comes and then as it was set
    val statusBar: StateFlow<StatusBarPreferences> =
        readerPreferencesRepository.statusBarFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = StatusBarPreferences()
        )

    fun setStatusBar(statusBar: StatusBarPreferences) {
        viewModelScope.launch { readerPreferencesRepository.setStatusBar(statusBar) }
    }

    val reading: StateFlow<ReadingPreferences> =
        readerPreferencesRepository.readingFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReadingPreferences()
        )

    fun setReading(reading: ReadingPreferences) {
        viewModelScope.launch { readerPreferencesRepository.setReading(reading) }
    }

    val taps: StateFlow<TapPreferences> =
        readerPreferencesRepository.tapsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TapPreferences()
        )

    fun setTaps(taps: TapPreferences) {
        viewModelScope.launch { readerPreferencesRepository.setTaps(taps) }
    }

    // fonts the user has added
    val importedFonts: StateFlow<List<ReaderFont>> = fontRepository.fonts

    fun importFonts(uris: List<Uri>, onDone: (failed: Int) -> Unit) {
        viewModelScope.launch { onDone(fontRepository.import(uris)) }
    }

    fun deleteFont(font: ReaderFont) {
        viewModelScope.launch {
            // the page goes back to the book's own font before the files go
            if (preferences.value.fontFamily == font.cssName) {
                readerPreferencesRepository.setFontFamily(null)
            }
            fontRepository.delete(font)
        }
    }

    // saves the theme and puts it in the given slot; light or dark stays as it was
    fun saveTheme(
        id: String?, name: String, background: Int, text: Int, darkSlot: Boolean
    ) {
        viewModelScope.launch {
            val savedId = readerThemeRepository.save(id, name.trim(), background, text)
            readerPreferencesRepository.setSlotTheme(darkSlot, savedId)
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
    fun goToChapter(
        index: Int,
        fragment: String? = null,
        progress: Double = 0.0,
        search: SearchTarget? = null,
    ) {
        val current = _uiState as? ReaderScreenUiState.Success ?: return
        val spineSize = current.bookSession.book.spine.size
        if (index in 0 until spineSize) {
            _uiState = current.copy(
                currentChapterIndex = index,
                pendingFragment = fragment,
                pendingSearch = search,
                initialProgress = progress,
                navigationId = current.navigationId + 1,
            )
            // a fragment jump is not persisted: its position is only known after scrolling
            saveProgress(ReaderLocation(index, if (fragment == null) progress else 0.0))
        }
    }

    // how far through the whole book a place is; null until the chapters have been measured
    private fun fractionAt(location: ReaderLocation): Double? {
        val spine = bookSession?.book?.spine ?: return null
        val file = spine.getOrNull(location.chapterIndex) ?: return null
        // the last screen of the book is all of it, and nothing short of that is
        if (location.chapterIndex == spine.lastIndex && location.atEnd) return 1.0
        val start = chapterPositions[file.href to null] ?: return null
        val end = spine.getOrNull(location.chapterIndex + 1)
            ?.let { chapterPositions[it.href to null] } ?: 1f
        return (start + location.chapterProgress * (end - start)).coerceAtMost(0.9999)
    }

    // persist the reading position for the open book
    fun saveProgress(location: ReaderLocation) {
        val hash = bookSession?.contentHash ?: return
        val fraction = fractionAt(location) // now, while the book is still here to ask
        viewModelScope.launch {
            // on Back the ViewModel is cleared right after this call, which would cancel the save
            withContext(NonCancellable) {
                readingProgressRepository.saveProgress(
                    hash, location.chapterIndex, location.chapterProgress, fraction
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
