package com.greenaltambe.folium.ui.library

import com.greenaltambe.folium.data.db.Book
import org.junit.Assert.assertEquals
import org.junit.Test

class DuplicatesTest {
    private fun book(uri: String, title: String, author: String) =
        Book(uri, "application/epub+zip", title, author, "dir", null, 0, 0, uri)

    @Test
    fun oneTitleByOneAuthorIsThereTwice() {
        val books = shelve(
            listOf(
                book("a", "The Hobbit", "J. R. R. Tolkien"),
                book("b", "Hobbit", "J.R.R. Tolkien"),
                book("c", "Hobbit", "Someone Else"),
                book("d", "Saga Vol. 1", "x"),
                book("e", "Saga Vol. 2", "x"),
            ),
            emptyList(), emptyList(),
        )
        assertEquals(listOf(listOf("a", "b")), duplicates(books).map { group -> group.map { it.book.uri }.sorted() })
    }

    @Test
    fun searchReachesGenreAndPublisher() {
        val books = shelve(
            listOf(book("a", "One", "x").copy(genres = "Fantasy\nEpic", publisher = "Gollancz")),
            emptyList(), emptyList(),
        )
        for (query in listOf("epic", "gollancz")) {
            assertEquals(1, arrange(books, query, LibrarySort.TITLE).size)
        }
    }
}
