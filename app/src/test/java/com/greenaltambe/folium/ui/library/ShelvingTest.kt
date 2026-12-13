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
}
