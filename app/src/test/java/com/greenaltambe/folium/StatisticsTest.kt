package com.greenaltambe.folium

import com.greenaltambe.folium.data.goalStreak
import com.greenaltambe.folium.data.daysSoFar
import com.greenaltambe.folium.data.Span
import com.greenaltambe.folium.data.backTo
import com.greenaltambe.folium.data.booksIn
import com.greenaltambe.folium.data.change
import com.greenaltambe.folium.data.currentStreak
import com.greenaltambe.folium.data.db.ReadingSession
import com.greenaltambe.folium.data.duration
import com.greenaltambe.folium.data.finished
import com.greenaltambe.folium.data.longestStreak
import com.greenaltambe.folium.data.periodOf
import com.greenaltambe.folium.data.timeByDay
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class StatisticsTest {
    private fun at(day: Int, hour: Int = 12) = Calendar.getInstance().run {
        clear()
        set(2026, Calendar.MARCH, day, hour, 0)
        timeInMillis
    }

    private fun read(time: Long, minutes: Int, to: Double? = null, book: String = "a") =
        ReadingSession(book, time, minutes * 60_000L, null, to)

    @Test
    fun nothingReadCountsNothing() {
        assertEquals(0, currentStreak(emptyList(), at(10)))
        assertEquals(0, longestStreak(emptyList()))
        assertEquals("0 min", duration(0))
    }

    @Test
    fun aStretchCountsToTheDayItBegan() {
        val days = timeByDay(listOf(read(at(3, 23), 90), read(at(4, 1), 10)))
        assertEquals(2, days.size)
    }

    @Test
    fun streaksAreDaysInARow() {
        val sessions = listOf(1, 2, 3, 4, 8, 9).map { read(at(it), 5) }
        assertEquals(4, longestStreak(sessions))
        assertEquals(2, currentStreak(sessions, at(10))) // today may still be read
    }

    @Test
    fun aMonthStillGoingIsHeldAgainstAsMuchOfTheLast() {
        val february = Calendar.getInstance().run {
            clear()
            set(2026, Calendar.FEBRUARY, 2, 12, 0)
            timeInMillis
        }
        val late = february + 20L * 24 * 3_600_000
        val sessions = listOf(read(february, 10), read(late, 60), read(at(3), 30))
        assertEquals(20 * 60_000L, change(sessions, Span.MONTH, 0, at(5)))
    }

    @Test
    fun aBookFinishedTwiceIsCountedOnce() {
        val sessions = listOf(read(at(2), 5, 1.0), read(at(20), 5, 1.0), read(at(3), 5, 0.5, "b"))
        assertEquals(mapOf("a" to at(2)), finished(sessions))
        assertEquals(listOf("a", "b"), booksIn(sessions, periodOf(Span.MONTH, 0, at(25))).map { it.bookHash })
    }

    @Test
    fun aBookMarkedFinishedCountsFromItsLastReading() {
        val sessions = listOf(read(at(2), 5, 0.4), read(at(6), 5, 0.6))
        assertEquals(mapOf("a" to at(6)), finished(sessions, setOf("a")))
    }

    @Test
    fun aTimeIsFoundInTheMonthThatHoldsIt() {
        assertEquals(1, backTo(Span.MONTH, at(5), at(25) + 20L * 24 * 3_600_000))
        assertEquals(0, backTo(Span.YEAR, at(5), at(25)))
    }

    @Test
    fun daysOfARunningPeriodStopAtToday() {
        val now = System.currentTimeMillis()
        val week = periodOf(Span.WEEK, 0, now)
        assertEquals(1, daysSoFar(week, week.start))
        assertEquals(7, daysSoFar(periodOf(Span.WEEK, 1, now), now))
    }

    @Test
    fun aGoalStreakCountsOnlyDaysThatReachedIt() {
        val now = System.currentTimeMillis()
        val day = 24 * 60 * 60_000L
        val sessions = listOf(
            ReadingSession("a", now - 2 * day, 5 * 60_000L),
            ReadingSession("a", now - day, 20 * 60_000L),
            ReadingSession("a", now, 1 * 60_000L),
        )
        assertEquals(1, goalStreak(sessions, 10, now))
    }
}
