package com.greenaltambe.folium.ui.library

import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.parser.OpfMeta
import com.greenaltambe.folium.data.parser.Series
import com.greenaltambe.folium.data.parser.seriesFrom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeriesTest {
    private fun shelved(title: String, series: String?, index: Double?) = ShelvedBook(
        Book(title, "application/epub+zip", title, "A", "dir", null, 0, 0),
        ReadStatus.UNREAD, null, 0, 0, series, index,
    )

    @Test
    fun readsEpub3Collections() {
        val metas = listOf(
            OpfMeta(property = "belongs-to-collection", id = "c", text = "Mysteries"),
            OpfMeta(refines = "#c", property = "collection-type", text = "series"),
            OpfMeta(refines = "#c", property = "group-position", text = "2.5"),
        )
        assertEquals(Series("Mysteries", 2.5), seriesFrom(metas))
    }

    @Test
    fun readsCalibreMeta() {
        val metas = listOf(
            OpfMeta(name = "calibre:series", content = "Mysteries"),
            OpfMeta(name = "calibre:series_index", content = "3.0"),
        )
        assertEquals(Series("Mysteries", 3.0), seriesFrom(metas))
        assertNull(seriesFrom(listOf(OpfMeta(name = "cover", content = "x"))))
    }

    @Test
    fun aSeriesStandsAsOneInVolumeOrder() {
        val books = listOf(shelved("Two", "S", 2.0), shelved("Alone", null, null), shelved("One", "s", 1.0))
        val entries = layOut(books, LibraryGroup.SERIES, null).single().entries
        assertEquals(2, entries.size)
        assertEquals(listOf("One", "Two"), entries[0].books.map { it.book.title })
        val opened = layOut(books, LibraryGroup.SERIES, "S").single().entries
        assertEquals(listOf("One", "Two"), opened.map { it.books.single().book.title })
    }

    @Test
    fun numbersInTheOrderPicked() {
        val books = listOf(shelved("B", "S", 7.0), shelved("A", null, null))
        assertEquals(listOf(1.0, 2.0), seriesFor(books, "S", 1.0).map { it.third })
        // clearing the number takes it off, and nought is a number like any other
        assertEquals(listOf(null, null), seriesFor(books, "S", null).map { it.third })
        assertEquals(listOf(0.0, 1.0), seriesFor(books, "S", 0.0).map { it.third })
        assertEquals(listOf(null, null), seriesFor(books, " ", 1.0).map { it.third })
    }

    @Test
    fun readsNumbersFromTitles() {
        assertEquals(21.0, volumeIn("Reincarnated as a Slime, Vol. 21"))
        assertEquals(3.0, volumeIn("Book 3: The Traveler"))
        assertEquals(8.0, volumeIn("Lord of Mysteries 8"))
        assertNull(volumeIn("Nineteen 1984"))
        assertNull(volumeIn("Murder on the Orient Express"))
        val books = listOf(shelved("T Vol. 2", null, null), shelved("T Vol. 1", null, null))
        assertEquals(listOf(2.0, 1.0), seriesFor(books, "T", 1.0, true).map { it.third })
    }

    @Test
    fun suggestsTheFirstFreeNumber() {
        assertEquals(1.0, firstFree(emptyList()), 0.0)
        assertEquals(3.0, firstFree(listOf(1.0, 2.0, 4.0)), 0.0)
        assertEquals(3.0, firstFree(listOf(2.0, 1.0, 1.5)), 0.0)
    }
}
