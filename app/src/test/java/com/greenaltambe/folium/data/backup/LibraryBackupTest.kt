package com.greenaltambe.folium.data.backup

import com.greenaltambe.folium.data.db.BookState
import com.greenaltambe.folium.data.db.Bookmark
import com.greenaltambe.folium.data.db.Highlight
import com.greenaltambe.folium.data.db.ReadingProgress
import org.junit.Assert.assertEquals
import org.junit.Test
import com.greenaltambe.folium.data.preferences.SavedSetting
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.File

class LibraryBackupTest {
    @Test
    fun whatIsWrittenIsReadBack() {
        val backup = Backup(
            folium = 1,
            books = listOf(BookState("h", 5, "FINISHED", "", null, "Title", null, true)),
            progress = listOf(ReadingProgress("h", 2, 0.5, 9, 0.25)),
            bookmarks = listOf(Bookmark(3, "h", 1, 0.1, "words", 7)),
            highlights = listOf(Highlight(4, "h", 1, 2, 8, "text", note = "a note", createdAt = 6)),
            favourites = listOf("h"),
            collections = listOf(SavedCollection("Later", listOf("h"))),
        )
        assertEquals(backup, decode(encode(backup)))
    }

    @Test
    fun fontsTravelWithTheLibraryAndOlderFilesStillOpen() = runBlocking {
        val font = File.createTempFile("Face", ".ttf").apply { writeText("shapes"); deleteOnExit() }
        val backup = Backup(folium = 2, settings = listOf(SavedSetting("paged", "boolean", "true")))
        val zip = ByteArrayOutputStream().also { pack(backup, listOf(font), it) }.toByteArray()

        val fonts = mutableListOf<Pair<String, String>>()
        val read = unpack(zip.inputStream()) { name, input ->
            fonts += name to input.readBytes().decodeToString()
        }
        assertEquals(backup, read)
        assertEquals(listOf(font.name to "shapes"), fonts)

        val older = Backup(folium = 1, favourites = listOf("h"))
        assertEquals(older, unpack(encode(older).byteInputStream()) { _, _ -> })
    }

    @Test(expected = Exception::class)
    fun anotherJsonFileIsTurnedDown() {
        decode("""{"name": "something else"}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun aNewerBackupIsTurnedDown() {
        decode("""{"folium": 99}""")
    }

    @Test
    fun importingKeepsWhatTheBackupSaysNothingAbout() {
        val mine = BookState("h", 10, status = "FINISHED", author = "Mine", hidden = false)
        val theirs = BookState("h", 20, series = "Saga", seriesIndex = 2.0, author = "Theirs")
        assertEquals(
            BookState("h", 10, "FINISHED", "Saga", 2.0, null, "Theirs", false),
            merged(mine, theirs),
        )
    }

    @Test
    fun onlyLaterPlacesAndNewMarksComeIn() {
        val mine = listOf(ReadingProgress("a", 1, 0.0, 100), ReadingProgress("b", 1, 0.0, 100))
        val theirs = listOf(
            ReadingProgress("a", 2, 0.0, 200), ReadingProgress("b", 2, 0.0, 50),
            ReadingProgress("c", 2, 0.0, 1),
        )
        assertEquals(listOf("a", "c"), later(mine, theirs).map { it.bookHash })

        val mark = Bookmark(1, "a", 1, 0.5, "words", 1)
        assertEquals(emptyList<Bookmark>(), newBookmarks(listOf(mark), listOf(mark.copy(id = 9))))
        assertEquals(listOf(0L), newBookmarks(emptyList(), listOf(mark)).map { it.id })
    }
}
