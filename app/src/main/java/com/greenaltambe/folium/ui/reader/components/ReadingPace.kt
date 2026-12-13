package com.greenaltambe.folium.ui.reader.components

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import kotlin.math.roundToInt

/** Learns how fast the reader reads, from how far they get in a stretch of time. */
internal class ReadingPace(context: Context) {
    private val saved = context.getSharedPreferences("reading_pace", Context.MODE_PRIVATE)

    /** Characters of the book read in a minute; a middling adult pace until learnt. */
    var perMinute: Float = saved.getFloat("per_minute", 1200f)
        private set

    private var from = -1f // characters into the book where the stretch began
    private var since = 0L

    fun at(characters: Float) {
        val now = SystemClock.elapsedRealtime()
        val read = characters - from
        val seconds = (now - since) / 1000f
        // going back, leaping ahead or stopping for long is not reading: start the stretch again
        if (from < 0 || read < 0 || read > 8000 || seconds > 300) {
            from = characters
            since = now
            return
        }
        if (seconds < 20) return
        val pace = read / seconds * 60
        if (pace in 300f..4000f) {
            perMinute = perMinute * 0.9f + pace * 0.1f
            saved.edit { putFloat("per_minute", perMinute) }
        }
        from = characters
        since = now
    }

    /** How long [characters] will take, such as "12 min" or "3 h 5 min". */
    fun timeFor(characters: Float): String {
        val minutes = (characters / perMinute).roundToInt().coerceAtLeast(1)
        return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
    }
}
