package com.greenaltambe.folium.data.preferences

/**
 * The [ReaderPreferences] class is used to store the preferences for the reader of the app only.
 * Set many styles to null to keep the original style provided in the epub
 */
/** How one page gives way to the next in pages mode. */
enum class TurnAnimation(
    val label: String,
    val millis: Int, // how long a whole turn takes, unless the reader chooses
) {
    NONE("None", 0),
    SLIDE("Slide", 230),
    COVER("Cover", 230),
    CURL("Curl", 380),
    BEND("Bend", 320),
}

data class ReaderPreferences(
    val fontScale: Int = 100,
    val fontFamily: String? = null,
    val fontWeight: Int? = null, // of ordinary text; bold stays bolder than this
    // the two colours are not stored: the reader fills them in from the active theme
    val textColor: Int? = null,
    val backgroundColor: Int? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lightThemeId: String = ReaderThemes.PUBLISHER_ID,
    val darkThemeId: String = ReaderThemes.DARK_ID,
    val lineHeight: Double? = null,
    // extra styles for all the text; off leaves the book's own
    val italic: Boolean = false,
    val underline: Boolean = false,
    val textShadow: Boolean = false,
    val letterSpacing: Double? = null, // extra space between letters, in em
    val paragraphSpacing: Double? = null,
    val firstLineIndent: Double? = null,
    val paged: Boolean = false, // pages to turn, instead of one long scroll
    val turnVertical: Boolean = false, // which way the swipe goes in pages mode
    val turnAnimation: TurnAnimation = TurnAnimation.SLIDE,
    val turnMillis: Int? = null, // how long a turn takes; null leaves each animation its own
    // parts of the book's own styling to set aside
    val ignoreSizes: Boolean = false,
    val ignoreAlignment: Boolean = false,
    val ignoreSpacing: Boolean = false,
    val trimBlankLines: Boolean = false,
    val justify: Boolean? = null,
    val hyphenate: Boolean? = false, // null follows the book; off, as selecting goes astray
    val marginLeft: Int = 16,
    val marginRight: Int = 16,
    val marginTop: Int = 16,
    val marginBottom: Int = 16
)