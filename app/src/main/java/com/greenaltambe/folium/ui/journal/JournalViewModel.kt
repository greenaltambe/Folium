package com.greenaltambe.folium.ui.journal

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.db.Bookmark
import com.greenaltambe.folium.data.db.BookmarkDao
import com.greenaltambe.folium.data.db.Highlight
import com.greenaltambe.folium.data.db.HighlightDao
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.db.WordDao
import com.greenaltambe.folium.data.parser.EpubParser
import com.greenaltambe.folium.data.preferences.HighlightColors
import com.greenaltambe.folium.data.preferences.ReaderPreferencesRepository
import com.greenaltambe.folium.ui.reader.components.findActiveEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JournalViewModel(
    private val bookmarkDao: BookmarkDao,
    private val highlightDao: HighlightDao,
    preferences: ReaderPreferencesRepository,
    private val parser: EpubParser,
    private val wordDao: WordDao,
) : ViewModel() {
    private fun <T> kept(flow: kotlinx.coroutines.flow.Flow<T>, first: T) =
        flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), first)

    // null until read
    val bookmarks = kept<List<Bookmark>?>(bookmarkDao.observeAll(), null)
    val highlights = kept<List<Highlight>?>(highlightDao.observeAll(), null)
    val words = kept<List<SavedWord>?>(wordDao.observeAll(), null)
    val colors = kept(preferences.highlightColorsFlow, HighlightColors.defaults)

    private val books = mutableStateMapOf<String, EpubParser.EpubBook>()
    private val asked = mutableSetOf<String>()

    /** Reads a book's contents page, for its chapters' names. */
    fun readChapters(uri: String) {
        if (!asked.add(uri)) return
        viewModelScope.launch {
            try {
                books[uri] = parser.parse(uri)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // a file that has gone keeps its numbered places
            }
        }
    }

    fun chapterName(uri: String, chapter: Int): String = books[uri]
        ?.let { it.toc.getOrNull(findActiveEntry(it, it.toc, chapter))?.title }
        ?: "Chapter ${chapter + 1}"

    fun delete(bookmark: Bookmark) {
        viewModelScope.launch { bookmarkDao.deleteById(bookmark.id) }
    }

    fun restore(bookmark: Bookmark) {
        viewModelScope.launch { bookmarkDao.insert(bookmark) }
    }

    fun delete(highlight: Highlight) {
        viewModelScope.launch { highlightDao.deleteById(highlight.id) }
    }

    fun restore(highlight: Highlight) {
        viewModelScope.launch { highlightDao.insert(highlight) }
    }

    fun delete(word: SavedWord) {
        viewModelScope.launch { wordDao.delete(word.word) }
    }

    fun restore(word: SavedWord) {
        viewModelScope.launch { wordDao.upsert(word) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as FoliumApplication).container
                JournalViewModel(
                    container.bookmarkDao, container.highlightDao,
                    container.readerPreferencesRepository, container.epubParser, container.wordDao,
                )
            }
        }
    }
}
