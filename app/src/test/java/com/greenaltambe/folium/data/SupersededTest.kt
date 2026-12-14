package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.db.superseded
import org.junit.Assert.assertEquals
import org.junit.Test

class SupersededTest {
    private fun book(uri: String, hash: String?, folder: String = "a") =
        Book(uri, "application/epub+zip", uri, null, folder, null, 0, 0, hash)

    private fun dropped(all: List<Book>, found: List<Book>, there: Set<String>, folder: String = "a") =
        superseded(all, folder, found) { it in there }.map { it.uri }

    @Test
    fun aDeletedFileStaysListed() {
        assertEquals(emptyList<String>(), dropped(listOf(book("old", "h")), emptyList(), emptySet()))
    }

    @Test
    fun aMovedFileLosesItsOldPlace() {
        val new = book("new", "h")
        assertEquals(listOf("old"), dropped(listOf(book("old", "h"), new), listOf(new), setOf("new")))
        // moved to a folder scanned later, or one scanned earlier
        val other = book("new", "h", "b")
        val all = listOf(book("old", "h"), other)
        assertEquals(listOf("old"), dropped(all, listOf(other), setOf("new"), "b"))
        assertEquals(listOf("old"), dropped(all, emptyList(), setOf("new"), "a"))
    }

    @Test
    fun copiesThatAreBothThereAreKept() {
        val all = listOf(book("one", "h"), book("two", "h", "b"))
        assertEquals(emptyList<String>(), dropped(all, listOf(all[0]), setOf("one", "two")))
    }

    @Test
    fun oneNeverHashedGoes() {
        assertEquals(listOf("old"), dropped(listOf(book("old", null)), emptyList(), emptySet()))
    }
}
