package com.greenaltambe.folium.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException


class ReaderPreferencesRepository(private val dataStore: DataStore<Preferences>) {
    private companion object {
        val FONT_SCALE = intPreferencesKey("font_scale_percent")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val TEXT_COLOR = intPreferencesKey("text_color")
        val BG_COLOR = intPreferencesKey("background_color")
        val LINE_HEIGHT = doublePreferencesKey("line_height")
        val PARA_SPACING = doublePreferencesKey("paragraph_spacing_em")
        val FIRST_INDENT = doublePreferencesKey("first_line_indent_em")
        val JUSTIFY = booleanPreferencesKey("justify")
        val HYPHENATE = booleanPreferencesKey("hyphenate")
        val MARGIN_LEFT = intPreferencesKey("margin_left_px")
        val MARGIN_RIGHT = intPreferencesKey("margin_right_px")
        val MARGIN_TOP = intPreferencesKey("margin_top_px")
        val MARGIN_BOTTOM = intPreferencesKey("margin_bottom_px")
    }

    // create the flow to read the preferences
    val preferencesFlow: Flow<ReaderPreferences> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { preferences ->
            val defaults = ReaderPreferences()
            ReaderPreferences(
                fontScale = preferences[FONT_SCALE] ?: defaults.fontScale,
                fontFamily = preferences[FONT_FAMILY] ?: defaults.fontFamily,
                textColor = preferences[TEXT_COLOR] ?: defaults.textColor,
                backgroundColor = preferences[BG_COLOR] ?: defaults.backgroundColor,
                lineHeight = preferences[LINE_HEIGHT] ?: defaults.lineHeight,
                paragraphSpacing = preferences[PARA_SPACING] ?: defaults.paragraphSpacing,
                firstLineIndent = preferences[FIRST_INDENT] ?: defaults.firstLineIndent,
                justify = preferences[JUSTIFY] ?: defaults.justify,
                hyphenate = preferences[HYPHENATE] ?: defaults.hyphenate,
                marginLeft = preferences[MARGIN_LEFT] ?: defaults.marginLeft,
                marginRight = preferences[MARGIN_RIGHT] ?: defaults.marginRight,
                marginTop = preferences[MARGIN_TOP] ?: defaults.marginTop,
                marginBottom = preferences[MARGIN_BOTTOM] ?: defaults.marginBottom
            )
        }

    // Updates a preference; a null value removes the key so the epub's own style is preserved
    private suspend fun <T> updatePreferences(
        key: Preferences.Key<T>, value: T?
    ) {
        dataStore.edit { preferences ->
            if (value == null) {
                preferences.remove(key)
            } else {
                preferences[key] = value
            }
        }
    }

    suspend fun setFontScale(scale: Int?) = updatePreferences(FONT_SCALE, scale)
    suspend fun setFontFamily(family: String?) = updatePreferences(FONT_FAMILY, family)
    // Writes spacing, alignment and margins in one edit; null removes the key (publisher default)
    suspend fun setLayout(layout: ReaderPreferences) {
        dataStore.edit { preferences ->
            fun <T> put(key: Preferences.Key<T>, value: T?) {
                if (value == null) preferences.remove(key) else preferences[key] = value
            }
            put(LINE_HEIGHT, layout.lineHeight)
            put(PARA_SPACING, layout.paragraphSpacing)
            put(FIRST_INDENT, layout.firstLineIndent)
            put(JUSTIFY, layout.justify)
            put(HYPHENATE, layout.hyphenate)
            put(MARGIN_LEFT, layout.marginLeft)
            put(MARGIN_RIGHT, layout.marginRight)
            put(MARGIN_TOP, layout.marginTop)
            put(MARGIN_BOTTOM, layout.marginBottom)
        }
    }

    // Writes both colours in ONE DataStore edit, so collectors never see a mismatched pair
    suspend fun setColors(background: Int?, text: Int?) {
        dataStore.edit { preferences ->
            if (background == null) preferences.remove(BG_COLOR) else preferences[BG_COLOR] = background
            if (text == null) preferences.remove(TEXT_COLOR) else preferences[TEXT_COLOR] = text
        }
    }

    suspend fun setTextColor(color: Int?) = updatePreferences(TEXT_COLOR, color)
    suspend fun setBackgroundColor(color: Int?) = updatePreferences(BG_COLOR, color)
    suspend fun setLineHeight(height: Double?) = updatePreferences(LINE_HEIGHT, height)
    suspend fun setParagraphSpacing(spacing: Double?) = updatePreferences(PARA_SPACING, spacing)
    suspend fun setFirstLineIndent(indent: Double?) = updatePreferences(FIRST_INDENT, indent)
    suspend fun setJustify(justify: Boolean?) = updatePreferences(JUSTIFY, justify)
    suspend fun setHyphenate(hyphenate: Boolean?) = updatePreferences(HYPHENATE, hyphenate)
    suspend fun setMarginLeft(left: Int?) = updatePreferences(MARGIN_LEFT, left)
    suspend fun setMarginRight(right: Int?) = updatePreferences(MARGIN_RIGHT, right)
    suspend fun setMarginTop(top: Int?) = updatePreferences(MARGIN_TOP, top)
    suspend fun setMarginBottom(bottom: Int?) = updatePreferences(MARGIN_BOTTOM, bottom)
}
