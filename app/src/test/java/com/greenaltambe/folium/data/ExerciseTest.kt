package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.dictionary.Exercise
import com.greenaltambe.folium.data.dictionary.Grade
import com.greenaltambe.folium.data.dictionary.blanked
import com.greenaltambe.folium.data.dictionary.exercise
import com.greenaltambe.folium.data.dictionary.gist
import com.greenaltambe.folium.data.dictionary.typedGrade
import com.greenaltambe.folium.data.dictionary.sameLanguage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseTest {
    private fun word(text: String, box: Int = 0, meaning: String = "meaning of thing $text") =
        SavedWord(
            text, "book", 0, 0.0, "The $text day, unlike the ${text}s.", meaning,
            createdAt = 1, lookedAt = 1, box = box,
        )

    private val others = listOf("one", "two", "three").map { word(it, meaning = "something else, number ${it.length}${it.first()}") }

    @Test
    fun harderAsItIsBetterKnown() {
        assertEquals(Exercise.Recall, exercise(word("sere", 1), others, false, 1))
        assertTrue(exercise(word("sere", 2), others, false, 1) is Exercise.Choose)
        assertTrue(exercise(word("sere", 4), others, false, 1) is Exercise.Fill)
        assertEquals(Exercise.Recall, exercise(word("sere", 4), others, true, 1))
    }

    @Test
    fun recallWhereThereIsTooLittleToAskMore() {
        assertEquals(Exercise.Recall, exercise(word("sere", 2), others.take(2), false, 1))
        assertEquals(
            Exercise.Recall,
            exercise(word("sere", 5).copy(sentence = "Nothing here."), others, false, 1),
        )
    }

    @Test
    fun theChoicesHoldTheRightOneAndKeepTheirOrder() {
        val first = exercise(word("sere", 2), others, false, 7) as Exercise.Choose
        assertEquals(4, first.options.size)
        assertTrue(first.right in first.options)
        assertEquals(first, exercise(word("sere", 2), others, false, 7))
    }

    @Test
    fun onlyTheWordItselfIsBlanked() {
        assertEquals("The _____ day, unlike the seres.", blanked(word("sere")))
    }

    @Test
    fun theGistSkipsHeadingsNumbersAndTheWord() {
        val meaning = "adj\n1. rowdy — loud, as a raucous party is\n“a raucous party”"
        assertEquals("rowdy — loud, as a … party is", gist(word("raucous", meaning = meaning)))
    }

    @Test
    fun oneLetterOutIsHard() {
        assertEquals(Grade.KNEW, typedGrade(" Raucous. ", "raucous"))
        for (near in listOf("raucus", "raucouss", "raucuos", "rauckus")) {
            assertEquals(near, Grade.HARD, typedGrade(near, "raucous"))
        }
        assertEquals(Grade.FORGOT, typedGrade("rowdy", "raucous"))
        assertEquals(Grade.FORGOT, typedGrade("cot", "cat"))
    }

    @Test
    fun theSoundOfAWordIsNotItsMeaning() {
        val meaning = "/ɪnɪɡˈzɔːstɪbl̩/\nadj. 1. unlimited — that cannot be used up"
        assertEquals("unlimited — that cannot be used up", gist(word("inexhaustible", meaning = meaning)))
        assertEquals("In an odd way.", gist(word("oddly", meaning = "UK /ˈɒdli/, US /ˈɑːdli/\n1: In an odd way.")))
        assertEquals("", gist(word("soiree", meaning = "/ˌswɑːˈɹeɪ/")))
    }

    @Test
    fun wrongMeaningsKeepToTheSameLanguage() {
        assertTrue(sameLanguage("en-GB", "en"))
        assertFalse(sameLanguage("fr", "en"))
        assertTrue(sameLanguage("", "fr"))
    }
}
