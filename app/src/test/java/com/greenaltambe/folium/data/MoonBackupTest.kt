package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.moon.MoonBook
import com.greenaltambe.folium.data.moon.mergeDays
import com.greenaltambe.folium.data.moon.stretches
import com.greenaltambe.folium.data.moon.MoonDay
import com.greenaltambe.folium.data.moon.colorSlot
import com.greenaltambe.folium.data.moon.findPassage
import com.greenaltambe.folium.data.moon.fileKey
import com.greenaltambe.folium.data.moon.parseDays
import com.greenaltambe.folium.data.moon.parsePositions
import org.junit.Assert.assertEquals
import org.junit.Test

class MoonBackupTest {
    @Test
    fun daysWithAndWithoutHowFar() {
        assertEquals(
            listOf(MoonDay(19913, 10200631, null), MoonDay(20501, 146107, 12.1)),
            parseDays("19913|10200631@8528\n20501|146107@203 #12.1%\nnonsense\n"),
        )
    }

    @Test
    fun placesByTheirFile() {
        val read = parsePositions("""<string name="/sdcard/a &amp; b/x.epub">8@0#12382:68.8%</string>""")
        assertEquals(mapOf("/sdcard/a & b/x.epub" to 68.8), read)
        assertEquals("x.epub", fileKey("/sdcard/Books/X.epub"))
    }

    @Test
    fun aPassageIsFoundNearestWhereItWas() {
        val texts = listOf("the end. the end.", "nothing here", "the end.")
        assertEquals(0 to (9 until 16), findPassage(texts, "the\nend", 0, 12))
        assertEquals(2 to (0 until 7), findPassage(texts, "the end", 2, 0))
        assertEquals(null, findPassage(texts, "missing", 0, 0))
    }

    @Test
    fun coloursGoToTheNearest() {
        assertEquals(0, colorSlot(0xFFFFC107.toInt()))
        assertEquals(1, colorSlot(0x8000FF00.toInt()))
        assertEquals(2, colorSlot(0xFF0066FF.toInt()))
    }

    @Test
    fun aDayToldUnderTwoFoldersCountsOnce() {
        assertEquals(
            listOf(MoonDay(1, 90_000, 5.0)),
            mergeDays(listOf(listOf(MoonDay(1, 60_000, 5.0)), listOf(MoonDay(1, 60_000, null), MoonDay(1, 30_000, null)))),
        )
    }

    @Test
    fun oneTitleInTwoFormatsKeepsBothTimes() {
        val books = listOf("A.epub", "A.mobi").map {
            MoonBook(it, listOf(MoonDay(20000, 60_000, null)), null) to null
        }
        assertEquals(listOf("moon:A" to 120_000L), stretches(books).map { it.bookHash to it.millis })
    }

    @Test
    fun aPassageSpacedDifferentlyIsStillFound() {
        assertEquals(0 to (2 until 12), findPassage(listOf("a the — end."), "the—end.", 0, 0))
    }
}
