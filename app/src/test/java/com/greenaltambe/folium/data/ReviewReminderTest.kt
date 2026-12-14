package com.greenaltambe.folium.data

import com.greenaltambe.folium.data.dictionary.dayAfter
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewReminderTest {
    @Test
    fun theNextReminderIsTodayIfTheHourIsStillToCome() {
        val start = dayAfter(1_800_000_000_000, 0)
        val hour = 3_600_000L
        assertEquals(start + 19 * hour, nextAt(19, start + 8 * hour))
        assertEquals(dayAfter(start, 1) + 19 * hour, nextAt(19, start + 19 * hour))
    }
}
