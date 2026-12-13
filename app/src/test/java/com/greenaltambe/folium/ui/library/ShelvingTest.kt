package com.greenaltambe.folium.ui.library

import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.db.ReadingProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class ShelvingTest {
    private fun progress(fraction: Double?) = ReadingProgress("h", 0, 0.0, 5, fraction)

    private fun book(title: String, author: String, hash: String) =
        Book(title, "application/epub+zip", title, author, "dir", null, 0, 0, hash)

    @Test
    fun statusComesFromTheReading() {
        assertEquals(ReadStatus.UNREAD, statusOf(null, null))
        assertEquals(ReadStatus.READING, statusOf(null, progress(null)))
        assertEquals(ReadStatus.READING, statusOf(null, progress(0.5)))
        assertEquals(ReadStatus.READING, statusOf(null, progress(0.9999)))
        assertEquals(ReadStatus.FINISHED, statusOf(null, progress(1.0)))
    }

    @Test
    fun aChosenStatusWins() {
        assertEquals(ReadStatus.SET_ASIDE, statusOf("SET_ASIDE", progress(0.99)))
        assertEquals(ReadStatus.UNREAD, statusOf("UNREAD", progress(0.5)))
    }

    @Test
    fun searchesAndSorts() {
        val books = shelve(
            listOf(book("Beta", "Zed", "b"), book("alpha", "Young", "a")),
            emptyList(),
            listOf(ReadingProgress("b", 0, 0.0, 9, 0.2)),
        )
        fun titles(query: String, sort: LibrarySort) =
            arrange(books, query, sort).map { it.book.title }

        assertEquals(listOf("Beta", "alpha"), titles("", LibrarySort.RECENT))
        assertEquals(listOf("alpha", "Beta"), titles("", LibrarySort.TITLE))
        assertEquals(listOf("Beta"), titles("zed", LibrarySort.TITLE))
    }

    @Test
    fun suggestionsOfferAuthorsThenTitles() {
        val books = shelve(
            listOf(book("Dune", "Herbert", "h1"), book("Emma", "Austen", "h2")),
            emptyList(), emptyList(),
        )
        assertEquals(emptyList<Suggestion>(), suggest(books, " "))
        assertEquals(listOf<Suggestion>(Suggestion.OfAuthor("Austen", 1)), suggest(books, "aus"))
        assertEquals(listOf<Suggestion>(Suggestion.OfBook(books[0])), suggest(books, "dun"))
    }

    @Test
    fun searchForgivesOrderAccentsAndSlips() {
        val text = "Jane Eyre Charlotte Brontë"
        assertEquals(1, matchRank(text, "bronte eyre"))
        assertEquals(2, matchRank("Fyodor Dostoyevsky", "dostoyevski"))
        assertEquals(2, matchRank(text, "charlote"))
        assertEquals(null, matchRank(text, "emma"))
        assertEquals(null, matchRank(text, "jan x"))
        assertEquals(listOf(20..25), matchedIn(text, "bronte"))
    }

    @Test
    fun titlesGoByNumberAndWithoutArticles() {
        val books = shelve(
            listOf(
                book("Vol 10", "x", "h1"), book("The Hobbit", "x", "h2"),
                book("Vol 2", "x", "h3"), book("Emma", "x", "h4"),
            ),
            emptyList(), emptyList(),
        )
        val titles = { reversed: Boolean ->
            arrange(books, "", LibrarySort.TITLE, reversed).map { it.book.title }
        }
        assertEquals(listOf("Emma", "The Hobbit", "Vol 2", "Vol 10"), titles(false))
        assertEquals(listOf("Vol 10", "Vol 2", "The Hobbit", "Emma"), titles(true))
    }

    @Test
    fun booksStandByGenreYearAndFolder() {
        val tree = "content://docs/tree/primary%3ABooks/document/primary%3ABooks"
        val books = shelve(
            listOf(
                book("A", "x", "h1").copy(uri = "$tree%2FFantasy%2Fa.epub", genres = "Fantasy\nEpic", year = 1990),
                book("B", "x", "h2").copy(uri = "$tree%2Fb.epub", genres = "", year = 2020),
            ),
            emptyList(), emptyList(),
        )
        fun headings(group: LibraryGroup) = layOut(books, group, null).map { it.heading }
        assertEquals(listOf("Fantasy", "Unknown"), headings(LibraryGroup.GENRE))
        assertEquals(listOf("2020", "1990"), headings(LibraryGroup.YEAR))
        assertEquals(listOf("Books", "Fantasy"), headings(LibraryGroup.FOLDER))
    }
}
