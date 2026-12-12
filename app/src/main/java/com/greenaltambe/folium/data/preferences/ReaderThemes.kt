package com.greenaltambe.folium.data.preferences

/** Which of the two theme slots the reader uses. */
enum class ThemeMode { LIGHT, SYSTEM, DARK }

/** A reading theme. Null colours mean the book's own colours are left alone. */
data class ReaderTheme(
    val id: String,
    val name: String,
    val backgroundColor: Int?,
    val textColor: Int?,
)

/** The built-in themes. They live in code, so changing one needs no database migration. */
object ReaderThemes {
    const val PUBLISHER_ID = "preset_publisher"
    const val LIGHT_ID = "preset_light"
    const val DARK_ID = "preset_dark"

    val builtIn: List<ReaderTheme> = listOf(
        ReaderTheme(PUBLISHER_ID, "Publisher", null, null),
        ReaderTheme(LIGHT_ID, "Light", 0xFFFFFFFF.toInt(), 0xFF000000.toInt()),
        ReaderTheme("preset_sepia", "Sepia", 0xFFF4ECD8.toInt(), 0xFF4A3A2A.toInt()),
        ReaderTheme(DARK_ID, "Dark", 0xFF121212.toInt(), 0xFFE0E0E0.toInt()),
        ReaderTheme("preset_black", "Black", 0xFF000000.toInt(), 0xFFC8C8C8.toInt()),
    )

    // an unknown id (e.g. a deleted theme) falls back to the book's own colours
    fun find(id: String): ReaderTheme = builtIn.firstOrNull { it.id == id } ?: builtIn.first()
}
