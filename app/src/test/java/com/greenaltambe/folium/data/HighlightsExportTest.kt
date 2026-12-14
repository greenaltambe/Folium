package com.greenaltambe.folium.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HighlightsExportTest {
    @Test
    fun aChapterIsNamedOnceAndNotesFollow() {
        val book = Marked("Emma", null, listOf(Passage("One", "a", null), Passage("One", "b", "why")))
        assertEquals("# Emma\n\n## One\n\n> a\n\n> b\n\nwhy\n\n", markdown(listOf(book)))
    }
}
