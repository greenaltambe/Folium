package com.greenaltambe.folium.data.preferences

/** The colours the app wears. A [seed] is the one colour a whole scheme is grown from. */
enum class AppPalette(val label: String, val seed: Int? = null) {
    FOLIUM("Folium"),
    MONOCHROME("Monochrome"),
    FOREST("Forest", 0xFF3B7A3A.toInt()),
    AMBER("Amber", 0xFFA86A00.toInt()),
    ROSE("Rose", 0xFFB83D68.toInt()),
    LAVENDER("Lavender", 0xFF6B53B8.toInt()),
    CRIMSON("Crimson", 0xFFB3261E.toInt()),
    MATERIAL_YOU("Material You"), // from the wallpaper, on Android 12 and later
    CUSTOM("Custom"),
}

/** The palette chosen, and the colour picked for a custom one. */
data class AppColours(
    val palette: AppPalette = AppPalette.FOLIUM,
    val custom: Int = 0xFF2E7D9A.toInt(),
)
