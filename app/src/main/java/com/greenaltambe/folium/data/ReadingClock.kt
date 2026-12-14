package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.db.ReadingSession

private const val IDLE = 5 * 60_000L // without movement for this long is not reading
private const val SHORTEST = 30_000L // less than this is only a look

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

    /** The page is showing, or has moved; [fraction] is how far through the book, if known. */
    fun moved(now: Long, date: Long, fraction: Double?) {
        if (since != null && now - last > IDLE) stop(now)
        if (since == null) {
            since = now
            startedAt = date
            from = to ?: fraction // where it was left
        }
        last = now
        if (from == null) from = fraction
        if (fraction != null) to = fraction
    }

    /** The book is put down or out of sight. */
    fun stop(now: Long) {
        val begun = since ?: return
        // the last page counts, unless it was left lying
        val end = if (now - last > IDLE) last else now
        if (end - begun >= SHORTEST) {
            save(ReadingSession(bookHash, startedAt, end - begun, from, to))
        }
        since = null
    }
}
