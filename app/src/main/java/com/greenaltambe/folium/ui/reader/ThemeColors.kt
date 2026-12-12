package com.greenaltambe.folium.ui.reader

import androidx.core.graphics.ColorUtils
import kotlin.math.abs

/*
 * Colour maths for the theme creator. Backgrounds are picked with two reading-friendly axes
 * (warmth and lightness); the text colour is then derived to hit a chosen contrast.
 */

private const val WARM_HUE = 38f
private const val COOL_HUE = 215f

// lightness stays in a light or a dark band: mid greys cannot give good contrast with any ink
private val LIGHT_BAND = 0.80f..1.0f
private val DARK_BAND = 0.0f..0.22f
private const val LIGHT_MAX_SATURATION = 0.6f
private const val DARK_MAX_SATURATION = 0.25f

/** @param warmth -1 (cool) to 1 (warm) @param lightness 0 to 1 within the light or dark band */
fun backgroundFor(warmth: Float, lightness: Float, dark: Boolean): Int {
    val band = if (dark) DARK_BAND else LIGHT_BAND
    val maxSaturation = if (dark) DARK_MAX_SATURATION else LIGHT_MAX_SATURATION
    val hsl = floatArrayOf(
        if (warmth >= 0) WARM_HUE else COOL_HUE,
        abs(warmth) * maxSaturation,
        band.start + lightness.coerceIn(0f, 1f) * (band.endInclusive - band.start),
    )
    return ColorUtils.HSLToColor(hsl)
}

/** The slider positions that come closest to an existing background. */
fun sliderPositionsFor(background: Int, dark: Boolean): Pair<Float, Float> {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(background, hsl)
    val band = if (dark) DARK_BAND else LIGHT_BAND
    val maxSaturation = if (dark) DARK_MAX_SATURATION else LIGHT_MAX_SATURATION
    val warm = hsl[0] < 120f || hsl[0] > 300f
    val warmth = (hsl[1] / maxSaturation).coerceAtMost(1f) * if (warm) 1 else -1
    val lightness = ((hsl[2] - band.start) / (band.endInclusive - band.start)).coerceIn(0f, 1f)
    return warmth to lightness
}

/** A text colour in the background's hue whose contrast with it is as close to [contrast] as it can be. */
fun inkFor(background: Int, contrast: Float): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(background, hsl)
    val darkInk = ColorUtils.calculateLuminance(background) > 0.4
    val saturation = hsl[1].coerceAtMost(0.2f)

    // binary search on lightness: moving further from the background only increases contrast
    var near = hsl[2]
    var far = if (darkInk) 0f else 1f
    repeat(20) {
        val middle = (near + far) / 2
        val ink = ColorUtils.HSLToColor(floatArrayOf(hsl[0], saturation, middle))
        if (ColorUtils.calculateContrast(ink, background) < contrast) near = middle else far = middle
    }
    return ColorUtils.HSLToColor(floatArrayOf(hsl[0], saturation, far))
}

fun contrastOf(text: Int, background: Int): Float =
    ColorUtils.calculateContrast(text, background).toFloat()

fun Int.toHex(): String = "#%06X".format(this and 0xFFFFFF)

/** "#RRGGBB" or "RRGGBB" to an opaque colour, or null while it is incomplete or invalid. */
fun parseHex(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 || digits.any { it.digitToIntOrNull(16) == null }) return null
    return digits.toInt(16) or 0xFF000000.toInt()
}
