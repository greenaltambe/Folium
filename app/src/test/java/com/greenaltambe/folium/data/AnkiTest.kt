package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.db.SavedWord
import com.greenaltambe.folium.data.dictionary.ankiCsv
import org.junit.Assert.assertEquals
import org.junit.Test

class AnkiTest {
    @Test
    fun eachWordIsOneLineWhateverIsInIt() {
        val word = SavedWord(
            "sere", "book", 0, 0.0, sentence = "He said \"<sere>\", & left.",
            meaning = "dry\nwithered", createdAt = 1, lookedAt = 1,
        )
        assertEquals(
            "\"sere\",\"dry<br>withered\",\"He said \"\"&lt;sere&gt;\"\", &amp; left.\",\"A, B\"",
            ankiCsv(listOf(word)) { "A, B" }.trim().lines().last(),
        )
    }
}
