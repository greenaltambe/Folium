package com.greenaltambe.folium.data.preferences

/**
 * The [ReaderPreferences] class is used to store the preferences for the reader of the app only.
 */
data class ReaderPreferences(
    val fontScale: Int = 100,
    val fontFamily: String = "serif",
    val textColor: Int = 0xFF000000.toInt(),
    val backgroundColor: Int = 0xFFFFFFFF.toInt(),
    val lineHeight: Double = 1.5,
    val paragraphSpacing: Double = 0.8,
    val firstLineIndent: Double = 1.5,
    val justify: Boolean = true,
    val hyphenate: Boolean = true,
    val marginLeft: Int = 16,
    val marginRight: Int = 16,
    val marginTop: Int = 16,
    val marginBottom: Int = 16
)