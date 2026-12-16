package com.greenaltambe.folium.ui.theme

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/*
 * A whole set of colours from one. Each role keeps a set lightness (CIE L*) and takes only its
 * hue and strength from the seed, so text reads against its ground whatever colour is picked.
 */

private fun linear(channel: Int): Double {
    val c = channel / 255.0
    return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}

/** The hue, in radians, and strength of [argb]. */
internal fun hueAndStrength(argb: Int): Pair<Double, Double> {
    val r = linear(argb shr 16 and 0xFF)
    val g = linear(argb shr 8 and 0xFF)
    val b = linear(argb and 0xFF)
    fun f(t: Double) = if (t > 0.008856) Math.cbrt(t) else 7.787 * t + 16.0 / 116
    val x = f((0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.95047)
    val y = f(0.2126 * r + 0.7152 * g + 0.0722 * b)
    val z = f((0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.08883)
    val a = 500 * (x - y)
    val yellow = 200 * (y - z)
    return atan2(yellow, a) to hypot(a, yellow)
}

/** The colour of this [hue] and [strength] at [lightness], weakened until a screen can show it. */
internal fun tone(hue: Double, strength: Double, lightness: Double): Int {
    var chroma = strength
    while (true) {
        val fy = (lightness + 16) / 116
        val fx = fy + chroma * cos(hue) / 500
        val fz = fy - chroma * sin(hue) / 200
        fun back(t: Double) = if (t > 6.0 / 29) t * t * t else 3 * (6.0 / 29).pow(2) * (t - 4.0 / 29)
        val x = 0.95047 * back(fx)
        val y = back(fy)
        val z = 1.08883 * back(fz)
        val rgb = doubleArrayOf(
            3.2406 * x - 1.5372 * y - 0.4986 * z,
            -0.9689 * x + 1.8758 * y + 0.0415 * z,
            0.0557 * x - 0.2040 * y + 1.0570 * z,
        )
        if (chroma <= 0.5 || rgb.all { it >= -0.002 && it <= 1.002 }) {
            val (r, g, b) = rgb.map {
                val c = it.coerceIn(0.0, 1.0)
                val encoded = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055
                Math.round(encoded * 255).toInt()
            }
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        chroma -= 1.0
    }
}
