package com.greenaltambe.folium.ui.library

import com.greenaltambe.folium.data.db.BookCollection
import com.greenaltambe.folium.data.db.CollectionBook
import com.greenaltambe.folium.data.db.FAVOURITES
import com.greenaltambe.folium.data.parser.Creator
import com.greenaltambe.folium.data.parser.OpfMeta
import com.greenaltambe.folium.data.parser.authorsFrom
import com.greenaltambe.folium.data.parser.seriesFrom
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

    private fun volume(status: ReadStatus, fraction: Float? = null) =
        ShelvedBook(book(status.name, "Writer", status.name), status, fraction, 0, 0)

    @Test
    fun progressOrderIncludesManualStatusesInBothDirections() {
        val ordered = listOf(
            volume(ReadStatus.FINISHED, 0.2f), volume(ReadStatus.READING, 1f),
            volume(ReadStatus.SET_ASIDE, 0.6f), volume(ReadStatus.UNREAD, 0.8f),
        )
        assertEquals(ordered, arrange(ordered.reversed(), "", LibrarySort.PROGRESS))
        assertEquals(ordered.reversed(), arrange(ordered, "", LibrarySort.PROGRESS, true))
        assertEquals(listOf(1f, 0.99f, null, null), ordered.map { it.progressMark })
        assertEquals(1f, ordered[1].fraction)
    }

    @Test
    fun seriesRecommendationsSkipPausedAndCompletedVolumes() {
        val finished = volume(ReadStatus.FINISHED)
        val paused = volume(ReadStatus.SET_ASIDE)
        val unread = volume(ReadStatus.UNREAD)
        val reading = volume(ReadStatus.READING)
        fun stack(vararg books: ShelvedBook) = ShelfEntry.Stack("Series", books.toList())
        assertEquals(reading, stack(paused, unread, reading).nextToRead)
        assertEquals(unread, stack(paused, unread).nextToRead)
        assertEquals(null, stack(finished, paused).nextToRead)
        assertEquals(null, stack(finished).nextToRead)
        assertEquals(finished, stack(finished).lead)
    }

    @Test
    fun statusHeadingsSurviveSingletonGrouping() {
        val books = ReadStatus.entries.map { volume(it) }
        val groups = layOut(books, LibraryGroup.STATUS, null)
        val shown = gather(groups, groupsToGather(LibraryGroup.STATUS, groups))
        assertEquals(ReadStatus.entries.map { it.label }, shown.map { it.heading })
    }

    @Test
    fun searchingAnOpenCategoryKeepsItsMembersAndMatchOrder() {
        val first = volume(ReadStatus.READING)
        val second = volume(ReadStatus.UNREAD)
        val other = volume(ReadStatus.FINISHED)
        val category = layOut(listOf(first, second), LibraryGroup.AUTHOR, null).single()
        assertEquals(emptyList<ShelvedBook>(), withinCategory(listOf(other), category))
        assertEquals(listOf(second, first), withinCategory(listOf(second, other, first), category))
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
        // a book stands under each of its genres
        assertEquals(listOf("Epic", "Fantasy", "Unknown"), headings(LibraryGroup.GENRE))
        // gathered together, it is there once
        val genres = layOut(books, LibraryGroup.GENRE, null)
        val gathered = gather(genres, smallGroups(genres)).single()
        assertEquals(listOf("A", "B"), gathered.entries.map { it.books.single().book.title }.sorted())
        assertEquals(listOf("2020", "1990"), headings(LibraryGroup.YEAR))
        assertEquals(listOf("Books", "Fantasy"), headings(LibraryGroup.FOLDER))
    }

    @Test
    fun oneNameHoweverItIsWritten() {
        assertEquals(looseName("Lord of Mysteries"), looseName("Lord of the Mysteries"))
        assertEquals(looseName("Tensura Fan"), looseName("Tensurafan"))
        assertEquals("Fuse", firstAuthor("Fuse and Mitz Vah"))
        assertEquals("Cuttlefish That Loves Diving", firstAuthor("Cuttlefish That Loves Diving (爱潜水的乌贼)"))
        assertEquals(
            listOf("Natsu Hyuuga", "Frank Herbert"),
            authorsFrom(
                listOf(
                    Creator("Touko Shino", "ill"), Creator("Natsu Hyuuga", "aut"),
                    Creator("Herbert, Frank", null),
                )
            ),
        )
        assertEquals(null, seriesFrom(listOf(OpfMeta(name = "calibre:series", content = "The Guardian’s Best 100 Novels in English (2015)"))))
    }

    @Test
    fun seriesAreFoundInTitles() {
        assertEquals("Mushoku Tensei: Jobless Reincarnation" to 10.0, seriesInTitle("Mushoku Tensei: Jobless Reincarnation Vol. 10"))
        assertEquals("The Apothecary Diaries" to 3.0, seriesInTitle("The Apothecary Diaries: Volume 03 (Light Novel)"))
        assertEquals("Lord of the Mysteries" to 1.0, seriesInTitle("Lord of the Mysteries - Vol. 1 - Clown"))
        assertEquals(null, seriesInTitle("Nineteen Eighty-Four"))
        val books = shelve(
            listOf(
                book("Slime, Vol. 1", "Fuse", "h1"), book("Slime, Vol. 2", "Fuse", "h2"),
                book("Fahrenheit 451", "Bradbury", "h3"),
            ),
            emptyList(), emptyList(),
        )
        assertEquals(listOf("Slime", "Slime", null), books.map { it.series })
        assertEquals(listOf(1.0, 2.0, null), books.map { it.seriesIndex })
    }

    @Test
    fun smallGroupsAreGatheredAndKeysStayApart() {
        val books = shelve(
            listOf(
                book("a", "Ann", "h1"), book("b", "Bea", "h2"),
                book("c", "Cy", "h3"), book("d", "Dot", "h4"), book("e", "Dot", "h5"),
            ),
            emptyList(), emptyList(),
        )
        val groups = layOut(books, LibraryGroup.AUTHOR, null)
        val gathered = gather(groups, smallGroups(groups))
        assertEquals(listOf("Dot", "Others"), gathered.map { it.heading })
        assertEquals(3, gathered.last().entries.size)
        assertEquals(gathered.size, gathered.map { it.key }.distinct().size)
    }

    @Test
    fun aBookStandsInEachOfItsCollections() {
        val books = shelve(
            listOf(book("a", "Ann", "h1"), book("b", "Bea", "h2")),
            emptyList(), emptyList(),
            listOf(BookCollection(1, "Later")),
            listOf(CollectionBook(1, "h1"), CollectionBook(FAVOURITES, "h1")),
        )
        val groups = layOut(books, LibraryGroup.COLLECTION, null)
        assertEquals(listOf("Favourites", "Later", "Not in a collection"), groups.map { it.heading })
        assertEquals(listOf(1, 1, 1), groups.map { it.entries.size })
    }
}
