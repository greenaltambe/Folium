package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.dictionary.Grade
import com.greenaltambe.folium.data.dictionary.ReviewSession
import com.greenaltambe.folium.data.dictionary.answered
import com.greenaltambe.folium.data.dictionary.dayAfter
import com.greenaltambe.folium.data.dictionary.daysToNext
import com.greenaltambe.folium.data.dictionary.due
import com.greenaltambe.folium.data.dictionary.lookedUpAgain
import com.greenaltambe.folium.data.dictionary.reviewSession
import com.greenaltambe.folium.data.dictionary.streak
import com.greenaltambe.folium.data.dictionary.Stage
import com.greenaltambe.folium.data.dictionary.known
import com.greenaltambe.folium.data.dictionary.restarted
import com.greenaltambe.folium.data.dictionary.stage
import com.greenaltambe.folium.data.backup.merged
import com.greenaltambe.folium.data.dictionary.setAside
import com.greenaltambe.folium.data.db.ReviewLog
import com.greenaltambe.folium.data.dictionary.trickyWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {
    private val made = 1_800_000_000_000
    private fun word(text: String) =
        SavedWord(text, "book", 0, 0.0, createdAt = made, lookedAt = made)

    @Test
    fun aNewWordWaitsUntilTheNextDay() {
        val words = listOf(word("sere"))
        assertEquals(emptyList<SavedWord>(), due(words, made))
        assertEquals(words, due(words, dayAfter(made, 1)))
    }

    @Test
    fun translatedPassagesAreNotReviewed() {
        val words = listOf(word("on ne voit bien qu'avec"))
        assertEquals(emptyList<SavedWord>(), due(words, dayAfter(made, 9)))
    }

    @Test
    fun knowingSpreadsItOutAndForgettingStartsAgain() {
        var word = word("sere")
        for (days in listOf(3, 7, 16, 35, 90, 90)) {
            word = answered(word, Grade.KNEW, made)
            assertEquals(dayAfter(made, days), word.dueAt)
        }
        word = answered(word, Grade.FORGOT, made)
        assertEquals(dayAfter(made, 1), word.dueAt)
        assertEquals(0, word.box)
    }

    @Test
    fun hardWaitsTheSameAgain() {
        val word = answered(word("sere").copy(box = 2), Grade.HARD, made)
        assertEquals(2, word.box)
        assertEquals(dayAfter(made, 7), word.dueAt)
    }

    @Test
    fun aForgottenWordComesBackAfterThreeOthersAndCountsOnce() {
        var sitting = ReviewSession(listOf("a", "b", "c", "d", "e"))
        assertTrue(sitting.counts)
        sitting = sitting.answered(Grade.FORGOT)
        assertEquals(listOf("b", "c", "d", "a", "e"), sitting.queue)
        repeat(3) { sitting = sitting.answered(Grade.KNEW) }
        assertFalse(sitting.counts)
        sitting = sitting.answered(Grade.KNEW)
        assertEquals(listOf("e"), sitting.queue)
    }

    @Test
    fun theLastWordStaysUntilItIsRecalled() {
        var sitting = ReviewSession(listOf("a")).answered(Grade.FORGOT)
        assertEquals(listOf("a"), sitting.queue)
        assertEquals(1, sitting.turn)
        sitting = sitting.answered(Grade.HARD)
        assertEquals(emptyList<String>(), sitting.queue)
    }

    @Test
    fun practiceTakesWordsNotYetDueAndSettlesNothing() {
        val words = listOf(word("sere"))
        assertEquals(emptyList<String>(), reviewSession(words, made).queue)
        val practice = reviewSession(words, made, practice = true)
        assertEquals(listOf("sere"), practice.queue)
        assertFalse(practice.counts)
    }

    @Test
    fun aSittingHasAtMostTwentyWords() {
        val words = (1..30).map { word("w$it") }
        assertEquals(20, reviewSession(words, dayAfter(made, 1)).queue.size)
    }

    @Test
    fun aSecondMeaningForOneLookupIsNotAForgetting() {
        val known = word("sere").copy(box = 3, meaning = "dry")
        assertEquals(known.copy(meaning = "withered"), lookedUpAgain(known, word("sere").copy(meaning = "withered")))
    }

    @Test
    fun askingAgainCostsAStepAndNeverPutsItOff() {
        val later = word("sere").copy(lookedAt = dayAfter(made, 5))
        assertEquals(Stage.NEW, stage(lookedUpAgain(word("sere"), later)))
        val strong = word("sere").copy(box = 3, dueAt = dayAfter(made, 30), reviewedAt = made)
        assertEquals(2, lookedUpAgain(strong, later).box)
        assertEquals(dayAfter(made, 12), lookedUpAgain(strong, later).dueAt)
        val overdue = strong.copy(dueAt = dayAfter(made, 2))
        assertEquals(dayAfter(made, 2), lookedUpAgain(overdue, later).dueAt)
    }

    @Test
    fun theSummaryGoesByTheFirstAnswer() {
        var sitting = ReviewSession(listOf("a", "b")).answered(Grade.FORGOT)
        sitting = sitting.answered(Grade.KNEW).answered(Grade.KNEW)
        assertEquals(mapOf("a" to Grade.FORGOT, "b" to Grade.KNEW), sitting.first)
        assertEquals(2, sitting.total)
    }

    @Test
    fun theNextReviewIsCountedInDays() {
        val words = listOf(word("sere").copy(dueAt = dayAfter(made, 3)))
        assertEquals(3, daysToNext(words, made))
        assertEquals(null, daysToNext(words, dayAfter(made, 4)))
    }

    @Test
    fun aStreakIsDaysInARowUpToNowOrYesterday() {
        fun on(days: Int) = dayAfter(made, days) + 3_600_000
        assertEquals(0, streak(emptyList(), made))
        assertEquals(2, streak(listOf(on(0), on(0), on(1)), on(1)))
        assertEquals(2, streak(listOf(on(0), on(1)), on(2)))
        assertEquals(0, streak(listOf(on(0), on(1)), on(3)))
        assertEquals(1, streak(listOf(on(0), on(2)), on(2)))
    }

    @Test
    fun aWordCanBeCalledKnownOrStartedOver() {
        val known = known(word("sere"), made)
        assertEquals(dayAfter(made, 90), known.dueAt)
        assertEquals(Stage.MASTERED, stage(known))
        val again = restarted(known, made)
        assertEquals(Stage.NEW, stage(again))
        assertEquals(listOf(again), due(listOf(again), dayAfter(made, 1)))
        // nor does a backup from before bring the old standing back
        val older = known.copy(reviewedAt = made - 1)
        assertEquals(Stage.NEW, stage(merged(again, older)))
        assertEquals(Stage.NEW, stage(merged(older, again)))
    }

    @Test
    fun aWordSetAsideIsNotAskedUntilBroughtBack() {
        val aside = setAside(word("sere"), true, made)
        assertEquals(emptyList<SavedWord>(), due(listOf(aside), dayAfter(made, 9)))
        assertTrue(reviewSession(listOf(aside), made, practice = true).queue.isEmpty())
        val back = setAside(aside, false, made + 1)
        assertEquals(listOf(back), due(listOf(back), dayAfter(made, 9)))
        // the later choice stands, whichever way a backup is brought in
        assertEquals(back.asideAt, merged(aside, back).asideAt)
        assertEquals(back.asideAt, merged(back, aside).asideAt)
    }

    @Test
    fun aWordOftenForgottenOfLateIsTricky() {
        fun log(vararg grades: Grade) = grades.mapIndexed { at, it -> ReviewLog("sere", at.toLong(), it.ordinal) }
        val (no, yes) = Grade.FORGOT to Grade.KNEW
        assertTrue(trickyWords(log(no, yes, no, yes, no)) == setOf("sere"))
        assertTrue(trickyWords(log(no, yes, no)).isEmpty())
        // and no longer once it has been coming back
        assertTrue(trickyWords(log(no, no, no, yes, yes, yes, yes)).isEmpty())
    }
}
