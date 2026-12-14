package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.db.ReadingSession
import com.greenaltambe.folium.data.dictionary.dayAfter
import com.greenaltambe.folium.data.dictionary.streak
import java.util.Calendar

/** How long a stretch of time the figures are of. */
enum class Span(val label: String) { WEEK("Week"), MONTH("Month"), YEAR("Year") }

/** From [start] up to, but not including, [end]. */
data class Period(val start: Long, val end: Long) {
    operator fun contains(time: Long) = time >= start && time < end
}

/** The week, month or year [back] ones before the one [now] is in. */
fun periodOf(span: Span, back: Int, now: Long): Period {
    val from = Calendar.getInstance().apply { timeInMillis = dayAfter(now, 0) }
    val unit = when (span) {
        Span.WEEK -> {
            val into = (from.get(Calendar.DAY_OF_WEEK) - from.firstDayOfWeek + 7) % 7
            from.add(Calendar.DAY_OF_YEAR, -into)
            Calendar.WEEK_OF_YEAR
        }

        Span.MONTH -> Calendar.MONTH.also { from.set(Calendar.DAY_OF_MONTH, 1) }
        Span.YEAR -> Calendar.YEAR.also { from.set(Calendar.DAY_OF_YEAR, 1) }
    }
    from.add(unit, -back)
    val start = from.timeInMillis
    from.add(unit, 1)
    return Period(start, from.timeInMillis)
}

/** The days of [period], or for a year its months, each with where it ends. */
fun partsOf(span: Span, period: Period): List<Period> {
    val at = Calendar.getInstance().apply { timeInMillis = period.start }
    val unit = if (span == Span.YEAR) Calendar.MONTH else Calendar.DAY_OF_YEAR
    return buildList {
        while (at.timeInMillis < period.end) {
            val start = at.timeInMillis
            at.add(unit, 1)
            add(Period(start, at.timeInMillis))
        }
    }
}

/** The days of [period] that have begun by [now]. */
fun daysSoFar(period: Period, now: Long): Int =
    partsOf(Span.MONTH, period).count { it.start <= now }

fun timeIn(sessions: List<ReadingSession>, period: Period): Long =
    sessions.sumOf { if (it.startedAt in period) it.millis else 0L }

/**
 * How much more was read in this period than in the one before. A period still going on is held
 * against the same length of the earlier one, or it would always seem to fall short.
 */
fun change(sessions: List<ReadingSession>, span: Span, back: Int, now: Long): Long {
    val period = periodOf(span, back, now)
    val before = periodOf(span, back + 1, now)
    val gone = if (now < period.end) now - period.start else before.end - before.start
    val alike = Period(before.start, minOf(before.end, before.start + gone))
    return timeIn(sessions, period) - timeIn(sessions, alike)
}

/** How long was read on each day with any reading, by the start of the day. */
fun timeByDay(sessions: List<ReadingSession>): Map<Long, Long> =
    sessions.groupBy { dayAfter(it.startedAt, 0) }.mapValues { (_, day) -> day.sumOf { it.millis } }

fun currentStreak(sessions: List<ReadingSession>, now: Long): Int =
    streak(sessions.map { it.startedAt }, now)

/** Days in a row with at least [minutes] read. Today not yet there does not break the run. */
fun goalStreak(sessions: List<ReadingSession>, minutes: Int, now: Long): Int =
    streak(timeByDay(sessions).filterValues { it >= minutes * 60_000L }.keys.toList(), now)

fun longestStreak(sessions: List<ReadingSession>): Int {
    var longest = 0
    var run = 0
    var next = 0L
    for (day in timeByDay(sessions).keys.sorted()) {
        run = if (day == next) run + 1 else 1
        next = dayAfter(day, 1)
        longest = maxOf(longest, run)
    }
    return longest
}

/**
 * When each book was first read to its end, by the book's hash. A book in [done] that no stretch
 * shows being finished, as one marked by hand, counts from when it was last read.
 */
fun finished(sessions: List<ReadingSession>, done: Set<String> = emptySet()): Map<String, Long> {
    val reached = sessions.filter { (it.toFraction ?: 0.0) >= 1.0 }
        .groupBy { it.bookHash }
        .mapValues { (_, at) -> at.minOf { it.startedAt } }
    val others = sessions.filter { it.bookHash in done && it.bookHash !in reached }
        .groupBy { it.bookHash }
        .mapValues { (_, at) -> at.maxOf { it.startedAt } }
    return reached + others
}

/** How many [span]s back the one holding [time] is. */
fun backTo(span: Span, time: Long, now: Long): Int {
    var back = 0
    while (periodOf(span, back, now).start > time) back++
    return back
}

/** A book as read within a period: how long, and how far through it had got by the end. */
data class BookTime(val bookHash: String, val millis: Long, val fraction: Double?)

/** The books read in [period], the longest read first. */
fun booksIn(sessions: List<ReadingSession>, period: Period): List<BookTime> =
    sessions.filter { it.startedAt in period }.groupBy { it.bookHash }.map { (hash, read) ->
        BookTime(
            hash, read.sumOf { it.millis },
            read.sortedBy { it.startedAt }.lastOrNull { it.toFraction != null }?.toFraction,
        )
    }.sortedByDescending { it.millis }

private const val ENOUGH = 5 * 60_000L // less measured than this says little

/** Words read a minute in [period]; null until enough has been measured to tell. */
fun wordsPerMinute(sessions: List<ReadingSession>, period: Period): Int? {
    val measured = sessions.filter { it.startedAt in period && it.words != null }
    val time = measured.sumOf { it.pacedMillis ?: 0L }
    if (time < ENOUGH) return null
    return (measured.sumOf { it.words ?: 0 } * 60_000L / time).toInt()
}

/** "4 h 20 min", "35 min", or "Under a minute". */
fun duration(millis: Long): String {
    val minutes = millis / 60_000
    return when {
        millis <= 0 -> "0 min"
        minutes == 0L -> "Under a minute"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}
