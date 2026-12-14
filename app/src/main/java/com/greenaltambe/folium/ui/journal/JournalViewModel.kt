package com.greenaltambe.folium.ui.journal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import com.greenaltambe.folium.data.db.ReviewLog
import com.greenaltambe.folium.data.db.ReviewLogDao
import com.greenaltambe.folium.data.dictionary.Grade
import com.greenaltambe.folium.data.dictionary.ReviewSession
import com.greenaltambe.folium.data.dictionary.answered
import com.greenaltambe.folium.data.dictionary.known
import com.greenaltambe.folium.data.dictionary.restarted
import com.greenaltambe.folium.data.dictionary.setAside
import com.greenaltambe.folium.data.dictionary.reviewSession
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
    private val reviewLog: ReviewLogDao,
) : ViewModel() {
    private fun <T> kept(flow: kotlinx.coroutines.flow.Flow<T>, first: T) =
        flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), first)

    // null until read
    val bookmarks = kept<List<Bookmark>?>(bookmarkDao.observeAll(), null)
    val highlights = kept<List<Highlight>?>(highlightDao.observeAll(), null)
    val words = kept<List<SavedWord>?>(wordDao.observeAll(), null)
    val log = kept(reviewLog.observeAll(), emptyList()) // the answers given
    val colors = kept(preferences.highlightColorsFlow, HighlightColors.defaults)

    private val books = mutableStateMapOf<String, EpubParser.EpubBook>()
    private val asked = mutableSetOf<String>()

    /** Reads a book's contents page, for its chapters' names. */
    fun readChapters(uri: String) {
        if (!asked.add(uri)) return
        viewModelScope.launch { load(uri) }
    }

    /** As [readChapters], but back only once they are known or cannot be. */
    suspend fun load(uri: String) {
        if (books[uri] != null) return
        try {
            books[uri] = parser.parse(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // a file that has gone keeps its numbered places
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

    // the sitting of review, kept here so that turning the phone does not start it again
    var session by mutableStateOf<ReviewSession?>(null)
        private set
    var reviewing by mutableStateOf(false) // the sitting is kept while its sheet closes
        private set

    // the answer just given, so that a slip of the finger can be taken back
    private class Given(val sitting: ReviewSession, val word: SavedWord, val at: Long?)
    private var given by mutableStateOf<Given?>(null)
    val canUndo: Boolean get() = given != null

    fun undo() {
        val last = given ?: return
        given = null
        session = last.sitting
        val at = last.at ?: return // nothing was written
        viewModelScope.launch {
            wordDao.upsert(last.word)
            reviewLog.delete(last.word.word, at)
        }
    }

    fun review(practice: Boolean) {
        given = null
        session = reviewSession(words.value.orEmpty(), System.currentTimeMillis(), practice)
        reviewing = true
    }

    fun closeReview() {
        reviewing = false
    }

    fun answer(word: SavedWord, grade: Grade) {
        val sitting = session ?: return
        if (sitting.queue.firstOrNull() != word.word) return // a second tap on a card gone by
        val keep = sitting.counts
        session = sitting.answered(grade)
        val now = System.currentTimeMillis()
        given = Given(sitting, word, now.takeIf { keep })
        if (!keep) return
        viewModelScope.launch {
            wordDao.upsert(answered(word, grade, now))
            reviewLog.add(ReviewLog(word.word, now, grade.ordinal))
        }
    }

    fun delete(word: SavedWord) {
        viewModelScope.launch { wordDao.delete(word.word) }
    }

    fun markKnown(word: SavedWord) {
        viewModelScope.launch { wordDao.upsert(known(word, System.currentTimeMillis())) }
    }

    fun restart(word: SavedWord) {
        viewModelScope.launch { wordDao.upsert(restarted(word, System.currentTimeMillis())) }
    }

    fun setMeaning(word: SavedWord, meaning: String) {
        viewModelScope.launch { wordDao.upsert(word.copy(meaning = meaning)) }
    }

    fun putAside(word: SavedWord, aside: Boolean) {
        viewModelScope.launch {
            wordDao.upsert(setAside(word, aside, System.currentTimeMillis()))
        }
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
                    container.reviewLogDao,
                )
            }
        }
    }
}
