package com.greenaltambe.folium.data.backup

import com.greenaltambe.folium.data.db.BookState
import com.greenaltambe.folium.data.db.Change
import com.greenaltambe.folium.data.db.Highlight
import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.db.memberOf
import com.greenaltambe.folium.data.db.passageOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPlanTest {
    private val mark = Highlight(7, "a", 0, 1, 5, "text", createdAt = 10)

    private fun library(
        highlights: List<Highlight> = emptyList(),
        changes: List<Change> = emptyList(),
        words: List<SavedWord> = emptyList(),
        books: List<BookState> = emptyList(),
        collections: List<SavedCollection> = emptyList(),
        favourites: List<String> = emptyList(),
    ) = Backup(
        folium = 2, highlights = highlights, changes = changes, words = words, books = books,
        collections = collections, favourites = favourites,
    )

    private fun gone(kind: String, item: String, at: Long) = Change(kind, item, at, gone = true)

    @Test
    fun aRemovalCarriesAcross() {
        val removal = gone(Change.HIGHLIGHT, passageOf(mark), 20)
        val plan = plan(library(listOf(mark)), library(changes = listOf(removal)))
        assertEquals(listOf(mark), plan.dropHighlights)
        assertEquals(listOf(removal), plan.changes)
    }

    @Test
    fun whatWasRemovedHereDoesNotComeBack() {
        val here = library(changes = listOf(gone(Change.HIGHLIGHT, passageOf(mark), 20)))
        val plan = plan(here, library(listOf(mark.copy(id = 3))))
        assertTrue(plan.addHighlights.isEmpty())
    }

    @Test
    fun madeAgainAfterwardsItStays() {
        val here = library(changes = listOf(gone(Change.HIGHLIGHT, passageOf(mark), 20)))
        val plan = plan(here, library(listOf(mark.copy(createdAt = 30))))
        assertEquals(1, plan.addHighlights.size)
    }

    @Test
    fun theLaterOfAnEditAndARemovalWins() {
        val edit = Change(Change.HIGHLIGHT, passageOf(mark), 30)
        val removedEarlier = library(changes = listOf(gone(Change.HIGHLIGHT, passageOf(mark), 20)))
        val back = plan(removedEarlier, library(listOf(mark.copy(note = "n")), listOf(edit)))
        assertEquals("n", back.addHighlights.single().note)

        val editedLater = library(listOf(mark), listOf(edit))
        val old = library(changes = listOf(gone(Change.HIGHLIGHT, passageOf(mark), 20)))
        assertTrue(plan(editedLater, old).dropHighlights.isEmpty())
    }

    @Test
    fun aNewerNoteReplacesTheOlderAndNotTheOtherWay() {
        val theirs = library(
            listOf(mark.copy(id = 99, note = "theirs", color = 2)),
            listOf(Change(Change.HIGHLIGHT, passageOf(mark), 30)),
        )
        val edited = plan(library(listOf(mark.copy(note = "mine"))), theirs).editHighlights.single()
        assertEquals(Triple(7L, "theirs", 2), Triple(edited.id, edited.note, edited.color))

        val newer = library(listOf(mark.copy(note = "mine")), listOf(Change(Change.HIGHLIGHT, passageOf(mark), 40)))
        assertTrue(plan(newer, theirs).editHighlights.isEmpty())
    }

    @Test
    fun aRemovedWordStaysRemovedUntilLookedUpAgain() {
        val word = SavedWord("w", "a", 0, 0.0, createdAt = 10, lookedAt = 10)
        val here = library(changes = listOf(gone(Change.WORD, "w", 20)))
        assertTrue(plan(here, library(words = listOf(word))).words.isEmpty())
        assertEquals(1, plan(here, library(words = listOf(word.copy(lookedAt = 30)))).words.size)
    }

    @Test
    fun settingSomethingBackToNothingCarries() {
        val here = library(books = listOf(BookState("a", 1, status = "FINISHED")))
        val theirs = library(
            books = listOf(BookState("a", 1)),
            changes = listOf(Change(Change.STATUS, "a", 20)),
        )
        assertEquals(null, plan(here, theirs).books.single().status)
        // and an older change does not undo a newer one
        val newer = here.copy(changes = listOf(Change(Change.STATUS, "a", 30)))
        assertTrue(plan(newer, theirs).books.isEmpty())
    }

    @Test
    fun collectionsAndTheirBooksFollow() {
        val here = library(
            collections = listOf(SavedCollection("Later", listOf("a")), SavedCollection("Old", listOf("b"))),
            favourites = listOf("c"),
        )
        val theirs = library(
            changes = listOf(
                gone(Change.COLLECTION, "old", 20),
                gone(Change.MEMBER, memberOf("Later", "a"), 20),
                gone(Change.MEMBER, memberOf("", "c"), 20),
            ),
        )
        val plan = plan(here, theirs)
        assertEquals(listOf("Old"), plan.dropCollections)
        assertEquals(setOf(Member("Later", "a"), Member("Old", "b"), Member("", "c")), plan.dropMembers.toSet())
        // a device still holding them cannot bring them back
        val cleared = library(changes = theirs.changes)
        assertTrue(plan(cleared, here).addCollections == listOf("Later"))
        assertTrue(plan(cleared, here).addMembers.isEmpty())
    }
}
