package com.greenaltambe.folium.data.preferences

/** What tapping a part of the page does. */
enum class TapAction(val label: String, val short: String) {
    PREVIOUS_PAGE("Previous page", "Back"),
    NEXT_PAGE("Next page", "Next"),
    MENU("Show menu", "Menu"),
    PREVIOUS_CHAPTER("Previous chapter", "Ch. back"),
    NEXT_CHAPTER("Next chapter", "Ch. next"),
    CONTENTS("Contents", "Contents"),
    BOOKMARK("Bookmark this page", "Bookmark"),
    SAVED("Saved places", "Saved"),
    SEARCH("Search", "Search"),
    APPEARANCE("Appearance", "Look"),
    DAY_NIGHT("Day / night", "Day/night"),
    SETTINGS("Settings", "Settings"),
    LIBRARY("Back to library", "Library"),
    AUTO_SCROLL("Auto scroll", "Auto"),
    READ_ALOUD("Read aloud", "Speak"),
    READING_RULER("Reading ruler", "Ruler"),
    STATUS_BAR("Status bar", "Bar"),
    PAGES_MODE("Pages mode", "Pages"),
    TEXT_BIGGER("Bigger text", "Bigger"),
    TEXT_SMALLER("Smaller text", "Smaller"),
    KEEP_AWAKE("Keep screen awake", "Awake"),
    TAKE_BREAK("Take a break", "Break"),
    NONE("Nothing", "None"),
}

/** Ready-made ways of filling the nine squares, listed row by row. */
enum class TapLayout(val label: String, val zones: List<TapAction>) {
    SIDES("Sides", grid("PMN", "PMN", "PMN")),
    MIRRORED("Left-handed", grid("NMP", "NMP", "NMP")),
    TOP_BOTTOM("Top / bottom", grid("PPP", "MMM", "NNN")),
    ONE_HAND("One hand", grid("PPP", "NMN", "NNN")),
    CORNER("Corner", grid("PPN", "PMN", "PNN")),
    BANDS("Bands", grid("PPP", "PMN", "NNN")),
    CROSS("Cross", grid("PMN", "MMM", "PMN")),
    ALL_NEXT("All next", grid("NNN", "NMN", "NNN")),
}

private fun grid(vararg rows: String) = rows.joinToString("").map {
    when (it) {
        'P' -> TapAction.PREVIOUS_PAGE
        'N' -> TapAction.NEXT_PAGE
        else -> TapAction.MENU
    }
}

data class TapPreferences(
    val zones: List<TapAction> = TapLayout.SIDES.zones, // 3 by 3, row by row
    val inScroll: Boolean = false, // otherwise a tap in Scroll mode only shows the menu
    val corner: Boolean = false, // the top right corner bookmarks the page
    // NONE leaves a volume key to change the volume
    val volumeUp: TapAction = TapAction.PREVIOUS_PAGE,
    val volumeDown: TapAction = TapAction.NEXT_PAGE,
) {
    fun actionAt(x: Float, y: Float): TapAction {
        fun third(of: Float) = (of * 3).toInt().coerceIn(0, 2)
        return zones[third(y) * 3 + third(x)]
    }

    /** Whether a tap, as fractions of the screen, is on the bookmark corner. */
    fun onCorner(x: Float, y: Float) = corner && x > 1 - CORNER_WIDTH && y < CORNER_HEIGHT

    fun zonesText() = zones.joinToString(",") { it.name }

    companion object {
        const val CORNER_WIDTH = 0.2f
        const val CORNER_HEIGHT = 0.1f

        /** Unreadable squares, or ones with no way to the menu, give the usual layout. */
        fun from(
            zones: String?,
            inScroll: Boolean?,
            corner: Boolean?,
            volumeUp: String?,
            volumeDown: String?,
        ): TapPreferences {
            fun action(name: String?, fallback: TapAction) =
                TapAction.entries.firstOrNull { it.name == name } ?: fallback
            val read = zones?.split(",")
                ?.mapNotNull { name -> TapAction.entries.firstOrNull { it.name == name } }
                ?.takeIf { it.size == 9 && TapAction.MENU in it }
            return TapPreferences(
                read ?: TapLayout.SIDES.zones,
                inScroll ?: false,
                corner ?: false,
                action(volumeUp, TapAction.PREVIOUS_PAGE),
                action(volumeDown, TapAction.NEXT_PAGE),
            )
        }
    }
}
