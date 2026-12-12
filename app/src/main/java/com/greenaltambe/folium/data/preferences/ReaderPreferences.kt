package com.greenaltambe.folium.data.preferences

/**
 * The [ReaderPreferences] class is used to store the preferences for the reader of the app only.
 * Set many styles to null to keep the original style provided in the epub
 */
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
    val justify: Boolean? = null,
    val hyphenate: Boolean? = null,
    val marginLeft: Int = 16,
    val marginRight: Int = 16,
    val marginTop: Int = 16,
    val marginBottom: Int = 16
)