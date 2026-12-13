package com.greenaltambe.folium.data.preferences

import org.json.JSONObject

/** What one of the three places on the status bar shows. */
enum class StatusItem(val label: String) {
    NONE("Nothing"),
    CHAPTER("Chapter"),
    TITLE("Book title"),
    BOOK_PERCENT("Book %"),
    CHAPTER_PERCENT("Chapter %"),
    CHAPTER_SCREEN("Page in chapter"),
    BOOK_PAGE("Page in book"),
    TIME_LEFT_CHAPTER("Time left in chapter"),
    TIME_LEFT_BOOK("Time left in book"),
    TIME("Time"),
    BATTERY("Battery"),
    BATTERY_TIME("Battery · time"),
}

/** What tapping or holding a place on the status bar does. */
enum class StatusAction(val label: String) {
    NONE("Nothing"),
    MENU("Show menu"),
    CONTENTS("Contents"),
    SAVED("Saved places"),
    BOOKMARK("Bookmark"),
    SEARCH("Search"),
    APPEARANCE("Appearance"),
    SETTINGS("Settings"),
}

enum class StatusClock(val label: String) { PHONE("Phone's"), H12("12 hour"), H24("24 hour") }

/** One of the three places: left, middle or right. */
data class StatusSlot(
    val item: StatusItem = StatusItem.NONE,
    val tap: StatusAction = StatusAction.NONE,
    val hold: StatusAction = StatusAction.NONE,
    val icon: Boolean = true, // a small picture before what it shows
)

data class StatusBarPreferences(
    val enabled: Boolean = true,
    val atTop: Boolean = false,
    val slots: List<StatusSlot> = listOf(
        StatusSlot(StatusItem.CHAPTER, tap = StatusAction.CONTENTS),
        StatusSlot(tap = StatusAction.MENU, hold = StatusAction.SETTINGS),
        StatusSlot(StatusItem.BOOK_PERCENT, tap = StatusAction.SAVED),
    ),
    val font: String = PHONE_FONT, // or BOOK_FONT, or a font's name
    val textSize: Int = 12, // sp
    val sideMargin: Int = 20, // dp
    val padding: Int = 8, // dp above and below the text
    val raise: Int = 0, // dp moved up from its usual place, or down when negative
    val matchBook: Boolean = false, // colour, font and style follow the book's text
    val color: Int = 0, // 0 = soft page text, 1 = full page text, fixed colours, CUSTOM_TEXT
    val customColor: Int = 0xFF7E57C2.toInt(),
    val bold: Boolean = false,
    val tinted: Boolean = false, // a band behind it
    val bandColor: Int = 0, // 0 = the page's text colour, fixed colours, CUSTOM_BAND
    val bandCustomColor: Int = 0xFF7E57C2.toInt(),
    val bandStrength: Int = 10, // percent
    val bandRounded: Boolean = false, // a floating pill instead of edge to edge
    val bandBorder: Boolean = false, // a line round the band
    val borderColor: Int = 0, // chosen like bandColor
    val borderCustomColor: Int = 0xFF7E57C2.toInt(),
    val progressLine: Boolean = false,
    val progressThickness: Int = 2, // dp
    // how see-through each part is, in percent; the band's fill has bandStrength
    val textFade: Int = 0, // the words and their pictures
    val borderFade: Int = 0,
    val lineFade: Int = 0, // the progress line
    val clock: StatusClock = StatusClock.PHONE,
) {
    fun toJson(): String = JSONObject().apply {
        put("enabled", enabled)
        put("atTop", atTop)
        slots.forEachIndexed { index, slot ->
            put("item$index", slot.item.name)
            put("tap$index", slot.tap.name)
            put("hold$index", slot.hold.name)
            put("icon$index", slot.icon)
        }
        put("font", font)
        put("textSize", textSize)
        put("sideMargin", sideMargin)
        put("padding", padding)
        put("raise", raise)
        put("matchBook", matchBook)
        put("color", color)
        put("customColor", customColor)
        put("bandColor", bandColor)
        put("bandCustomColor", bandCustomColor)
        put("bandStrength", bandStrength)
        put("bandRounded", bandRounded)
        put("bold", bold)
        put("tinted", tinted)
        put("bandBorder", bandBorder)
        put("borderColor", borderColor)
        put("borderCustomColor", borderCustomColor)
        put("progressLine", progressLine)
        put("progressThickness", progressThickness)
        put("textFade", textFade)
        put("borderFade", borderFade)
        put("lineFade", lineFade)
        put("clock", clock.name)
    }.toString()

    companion object {
        // after the two page-text colours and the four fixed ones
        const val CUSTOM_TEXT = 6
        // after the page's text colour and the four fixed ones
        const val CUSTOM_BAND = 5

        const val PHONE_FONT = ""
        const val BOOK_FONT = "book" // whatever the page is using

        /** Anything missing or unreadable keeps its default. */
        fun fromJson(text: String?): StatusBarPreferences {
            val defaults = StatusBarPreferences()
            val json = text?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return defaults
            fun <T : Enum<T>> pick(key: String, all: List<T>, fallback: T) =
                all.firstOrNull { it.name == json.optString(key) } ?: fallback
            return StatusBarPreferences(
                enabled = json.optBoolean("enabled", defaults.enabled),
                atTop = json.optBoolean("atTop", defaults.atTop),
                slots = defaults.slots.mapIndexed { index, slot ->
                    StatusSlot(
                        item = pick("item$index", StatusItem.entries, slot.item),
                        tap = pick("tap$index", StatusAction.entries, slot.tap),
                        hold = pick("hold$index", StatusAction.entries, slot.hold),
                        icon = json.optBoolean("icon$index", slot.icon),
                    )
                },
                font = json.optString("font", defaults.font),
                textSize = json.optInt("textSize", defaults.textSize),
                sideMargin = json.optInt("sideMargin", defaults.sideMargin),
                padding = json.optInt("padding", defaults.padding),
                raise = json.optInt("raise", defaults.raise),
                matchBook = json.optBoolean("matchBook", defaults.matchBook),
                color = json.optInt("color", defaults.color),
                customColor = json.optInt("customColor", defaults.customColor),
                bandColor = json.optInt("bandColor", defaults.bandColor),
                bandCustomColor = json.optInt("bandCustomColor", defaults.bandCustomColor),
                bandStrength = json.optInt("bandStrength", defaults.bandStrength),
                bandRounded = json.optBoolean("bandRounded", defaults.bandRounded),
                bold = json.optBoolean("bold", defaults.bold),
                tinted = json.optBoolean("tinted", defaults.tinted),
                bandBorder = json.optBoolean("bandBorder", defaults.bandBorder),
                borderColor = json.optInt("borderColor", defaults.borderColor),
                borderCustomColor = json.optInt("borderCustomColor", defaults.borderCustomColor),
                progressLine = json.optBoolean("progressLine", defaults.progressLine),
                progressThickness = json.optInt("progressThickness", defaults.progressThickness),
                textFade = json.optInt("textFade", defaults.textFade),
                borderFade = json.optInt("borderFade", defaults.borderFade),
                lineFade = json.optInt("lineFade", defaults.lineFade),
                clock = pick("clock", StatusClock.entries, defaults.clock),
            )
        }
    }
}
