package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.db.ReadingSession
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingClockTest {
    private val saved = mutableListOf<ReadingSession>()
    private val clock = ReadingClock("book") { saved += it }

    private fun at(minutes: Double) = (minutes * 60_000).toLong()
    private fun move(minutes: Double, fraction: Double?) =
        clock.moved(at(minutes), at(minutes), fraction)

    @Test
    fun countsToTheTimeThePageIsLeft() {
        move(0.0, 0.1)
        move(2.0, 0.2)
        clock.stop(at(3.0))
        assertEquals(listOf(ReadingSession("book", 0, at(3.0), 0.1, 0.2)), saved)
    }

    @Test
    fun timeLeftLyingIsNotCounted() {
        move(0.0, 0.1)
        move(2.0, 0.2)
        clock.stop(at(20.0))
        assertEquals(at(2.0), saved.single().millis)
    }

    @Test
    fun aLongPauseStartsAnother() {
        move(0.0, 0.1)
        move(1.0, 0.2)
        move(30.0, 0.3)
        clock.stop(at(31.0))
        assertEquals(listOf(at(1.0), at(1.0)), saved.map { it.millis })
        assertEquals(0.2, saved.last().fromFraction!!, 0.0)
    }

    @Test
    fun aGlanceIsNothing() {
        move(0.0, 0.1)
        clock.stop(at(0.2))
        clock.stop(at(9.0))
        assertEquals(emptyList<ReadingSession>(), saved)
    }

    @Test
    fun paceLeavesOutLeaps() {
        fun turn(minutes: Double, fraction: Double) =
            clock.moved(at(minutes), at(minutes), fraction, 10_000)
        turn(0.0, 0.10)
        turn(1.0, 0.12) // 200 words in a minute
        turn(1.5, 0.60) // off to another chapter
        turn(2.5, 0.63) // 300 words in a minute
        clock.stop(at(2.6))
        assertEquals(500.0, saved.single().words!!.toDouble(), 1.0)
        assertEquals(at(2.0), saved.single().pacedMillis)
    }
}
