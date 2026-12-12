package com.greenaltambe.folium.data.preferences

/**
 * The highlight colour slots, as ARGB (the alpha is how see-through the highlight is).
 * A highlight remembers its slot, so changing a slot's colour recolours its highlights.
 */
object HighlightColors {
    val defaults: List<Int> = listOf(
        0x61FFC107, // yellow
        0x6166BB6A, // green
        0x6142A5F5, // blue
        0x61EC407A, // pink
        0x61AB47BC, // purple
    )
}
