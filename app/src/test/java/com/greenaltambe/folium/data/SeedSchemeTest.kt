package com.greenaltambe.folium.data

import com.greenaltambe.folium.ui.theme.hueAndStrength
import com.greenaltambe.folium.ui.theme.tone
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class SeedSchemeTest {
    private fun luminance(argb: Int): Double {
        fun c(v: Int) = (v / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * c(argb shr 16 and 0xFF) + 0.7152 * c(argb shr 8 and 0xFF) + 0.0722 * c(argb and 0xFF)
    }

    private fun contrast(a: Int, b: Int): Double {
        val (high, low) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (high + 0.05) / (low + 0.05)
    }

    @Test
    fun textReadsOnItsGroundWhateverTheColour() {
        val seeds = listOf(0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFF808080, 0xFF000000, 0xFFFFFFFF)
        // ground and text lightness, as the scheme pairs them
        val pairs = listOf(40 to 100, 80 to 20, 90 to 10, 30 to 90, 98 to 30, 6 to 80)
        for (seed in seeds) {
            val (hue, strength) = hueAndStrength(seed.toInt())
            for ((ground, text) in pairs) {
                val main = strength.coerceAtMost(56.0)
                val ratio = contrast(tone(hue, main, ground.toDouble()), tone(hue, main, text.toDouble()))
                assertTrue("$seed $ground/$text is $ratio", ratio >= 4.5)
            }
        }
    }
}
