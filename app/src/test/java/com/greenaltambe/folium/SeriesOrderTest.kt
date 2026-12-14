package com.greenaltambe.folium

import com.greenaltambe.folium.ui.library.numberedByHand
import org.junit.Assert.assertEquals
import org.junit.Test

class SeriesOrderTest {
    private fun whole(number: Double? = null) = number to false
    private fun extra(number: Double? = null) = number to true

    @Test
    fun anExtraStandsBetweenAndTheCountGoesOn() {
        assertEquals(
            listOf(1.0, 2.0, 2.5, 3.0),
            numberedByHand(listOf(whole(), whole(), extra(), whole()), 1.0),
        )
    }

    @Test
    fun extrasKeepTheirOwnFractionsOrShareTheGap() {
        assertEquals(listOf(1.0, 1.1), numberedByHand(listOf(whole(), extra(7.1)), 1.0))
        assertEquals(listOf(0.3, 0.7, 1.0), numberedByHand(listOf(extra(), extra(), whole()), 1.0))
    }
}
