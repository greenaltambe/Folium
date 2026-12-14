package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.db.ReadingSession

private const val IDLE = 5 * 60_000L // without movement for this long is not reading
private const val SHORTEST = 30_000L // less than this is only a look
private const val PACED_OVER = 20_000L // a pace is judged over at least this long
private const val LEAP = 1600 // more words than this at once is going somewhere, not reading
private val READING = 60.0..800.0 // words a minute

/**
 * Times the reading of one book by the movement through it. Times are given to it: [now] from a
 * clock that never jumps, [date] the time of day.
 */
class ReadingClock(private val bookHash: String, private val save: (ReadingSession) -> Unit) {
    private var since: Long? = null
    private var last = 0L
    private var startedAt = 0L
    private var from: Double? = null
    private var to: Double? = null

    // where the stretch now being judged for pace began
    private var markAt: Double? = null
    private var markSince = 0L
    private var words = 0.0
    private var paced = 0L

    /**
     * The page is showing, or has moved; [fraction] is how far through the book, if known, and
     * [length] how many words the book has, or 0.
     */
    fun moved(now: Long, date: Long, fraction: Double?, length: Int = 0) {
        if (since != null && now - last > IDLE) stop(now)
        if (since == null) {
            since = now
            startedAt = date
            from = to ?: fraction // where it was left
        }
        last = now
        if (from == null) from = fraction
        if (fraction != null) {
            to = fraction
            if (length > 0) pace(now, fraction, length)
        }
    }

    private fun pace(now: Long, fraction: Double, length: Int) {
        val mark = markAt
        val passed = if (mark == null) 0.0 else (fraction - mark) * length
        val taken = now - markSince
        // going back, leaping ahead or stopping for long: begin again from here
        if (mark == null || passed < 0 || passed > LEAP || taken > IDLE) {
            markAt = fraction
            markSince = now
            return
        }
        if (taken < PACED_OVER) return
        if (passed / taken * 60_000 in READING) {
            words += passed
            paced += taken
        }
        markAt = fraction
        markSince = now
    }

    /** The book is put down or out of sight. */
    fun stop(now: Long) {
        val begun = since ?: return
        // the last page counts, unless it was left lying
        val end = if (now - last > IDLE) last else now
        if (end - begun >= SHORTEST) {
            save(
                ReadingSession(
                    bookHash, startedAt, end - begun, from, to,
                    words = words.toInt().takeIf { paced > 0 },
                    pacedMillis = paced.takeIf { it > 0 },
                )
            )
        }
        since = null
        markAt = null
        words = 0.0
        paced = 0
    }
}
