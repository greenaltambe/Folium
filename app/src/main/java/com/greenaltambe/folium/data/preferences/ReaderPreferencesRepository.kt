package com.greenaltambe.folium.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException


class ReaderPreferencesRepository(private val dataStore: DataStore<Preferences>) {
    private companion object {
        val FONT_SCALE = intPreferencesKey("font_scale_percent")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val FONT_WEIGHT = intPreferencesKey("font_weight")
        val ITALIC = booleanPreferencesKey("italic")
        val UNDERLINE = booleanPreferencesKey("underline")
        val TEXT_SHADOW = booleanPreferencesKey("text_shadow")
        val BG_COLOR = intPreferencesKey("background_color") // old setting, only read to carry it over
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LIGHT_THEME = stringPreferencesKey("light_theme_id")
        val DARK_THEME = stringPreferencesKey("dark_theme_id")
        val LINE_HEIGHT = doublePreferencesKey("line_height")
        val LETTER_SPACING = doublePreferencesKey("letter_spacing_em")
        val PARA_SPACING = doublePreferencesKey("paragraph_spacing_em")
        val FIRST_INDENT = doublePreferencesKey("first_line_indent_em")
        val PAGED = booleanPreferencesKey("paged")
        val TURN_VERTICAL = booleanPreferencesKey("turn_vertical")
        val TURN_ANIMATION = stringPreferencesKey("turn_animation")
        val TURN_MILLIS = intPreferencesKey("turn_millis")
        val APP_MONOCHROME = booleanPreferencesKey("app_monochrome")
        val APP_PALETTE = stringPreferencesKey("app_palette")
        val APP_SEED = intPreferencesKey("app_seed")
        val SAVE_WORDS = booleanPreferencesKey("save_words")
        val RECORD_READING = booleanPreferencesKey("record_reading")
        val REMIND = booleanPreferencesKey("review_reminder")
        val REMIND_HOUR = intPreferencesKey("review_reminder_hour")
        val DOWNLOAD_FOLDER = stringPreferencesKey("download_folder") // a folder tree
        val DOWNLOAD_ONE_FOLDER = booleanPreferencesKey("download_one_folder")
        val LIBRARY_FOLDERS = booleanPreferencesKey("library_folders") // the view last used
        val LIBRARIES = stringPreferencesKey("libraries") // added catalogues, one to a line
        val LIBRARY_SHOWN = stringPreferencesKey("library_shown") // its address; "" for Gutenberg
        val DISCOVER_SEEN = booleanPreferencesKey("discover_seen")
        val PLACES = stringPreferencesKey("places") // "FOLDERS:MENU,…"
        val SHOW_CONTINUE = booleanPreferencesKey("show_continue")
        val APP_THEME = stringPreferencesKey("app_theme")
        val DAILY_GOAL = intPreferencesKey("daily_goal_minutes")
        val EXTRA_MOTION = booleanPreferencesKey("extra_motion")
        val SHELF_STYLE = stringPreferencesKey("shelf_style")
        val STATUS_PILLS = booleanPreferencesKey("status_pills")
        val COUNT_PLATES = booleanPreferencesKey("count_plates")
        val GROUP_PLATES = booleanPreferencesKey("group_plates")
        val LIBRARY_GRID = booleanPreferencesKey("library_grid")
        val GRID_WRAP = booleanPreferencesKey("grid_wrap")
        val FOLDERS_GRID = booleanPreferencesKey("folders_grid")
        val FOLDER_SORT = stringPreferencesKey("folder_sort") // of the books on the folders page
        val FOLDER_REVERSED = booleanPreferencesKey("folder_reversed")
        val FOLDER_ORDER = stringPreferencesKey("folder_order") // of the folders themselves
        val OPEN_MOTION = booleanPreferencesKey("open_motion")
        val HOLD_MOTION = booleanPreferencesKey("hold_motion")
        val TURNING_LOADER = booleanPreferencesKey("turning_loader")
        val LIBRARY_SORT = stringPreferencesKey("library_sort")
        val LIBRARY_REVERSED = booleanPreferencesKey("library_reversed")
        val LIBRARY_GROUP = stringPreferencesKey("library_group")
        val IGNORE_SIZES = booleanPreferencesKey("ignore_sizes")
        val IGNORE_ALIGNMENT = booleanPreferencesKey("ignore_alignment")
        val IGNORE_SPACING = booleanPreferencesKey("ignore_spacing")
        val TRIM_BLANK = booleanPreferencesKey("trim_blank")
        val READING = stringPreferencesKey("reading") // json
        val JUSTIFY = booleanPreferencesKey("justify")
        val HYPHENATE = booleanPreferencesKey("hyphenate")
        // kept apart, as no value at all has to mean the default, which is off
        val HYPHENATE_AS_BOOK = booleanPreferencesKey("hyphenate_as_book")
        val MARGIN_LEFT = intPreferencesKey("margin_left_px")
        val MARGIN_RIGHT = intPreferencesKey("margin_right_px")
        val MARGIN_TOP = intPreferencesKey("margin_top_px")
        val MARGIN_BOTTOM = intPreferencesKey("margin_bottom_px")
        val HIGHLIGHT_COLORS = stringPreferencesKey("highlight_colors") // ARGB ints, comma separated
        val HIGHLIGHT_SLOT = intPreferencesKey("highlight_slot")
        val STATUS_BAR = stringPreferencesKey("status_bar") // json
        val TAP_ZONES = stringPreferencesKey("tap_zones") // nine names
        val TAP_IN_SCROLL = booleanPreferencesKey("tap_in_scroll")
        val TAP_CORNER = booleanPreferencesKey("tap_corner")
        val VOLUME_UP = stringPreferencesKey("volume_up")
        val VOLUME_DOWN = stringPreferencesKey("volume_down")
        val SEARCH_HISTORY = stringPreferencesKey("search_history") // one per line, newest first
    }

    // create the flow to read the preferences
    val preferencesFlow: Flow<ReaderPreferences> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { preferences ->
            val defaults = ReaderPreferences()
            // someone who picked Light or Dark before themes existed keeps that choice
            val oldBackground = preferences[BG_COLOR]
            val oldMode = when (oldBackground) {
                0xFFFFFFFF.toInt() -> ThemeMode.LIGHT
                0xFF121212.toInt() -> ThemeMode.DARK
                else -> defaults.themeMode
            }
            val oldLightTheme = if (oldMode == ThemeMode.LIGHT) ReaderThemes.LIGHT_ID
            else defaults.lightThemeId
            ReaderPreferences(
                fontScale = preferences[FONT_SCALE] ?: defaults.fontScale,
                fontFamily = preferences[FONT_FAMILY] ?: defaults.fontFamily,
                fontWeight = preferences[FONT_WEIGHT] ?: defaults.fontWeight,
                italic = preferences[ITALIC] ?: defaults.italic,
                underline = preferences[UNDERLINE] ?: defaults.underline,
                textShadow = preferences[TEXT_SHADOW] ?: defaults.textShadow,
                themeMode = ThemeMode.entries.firstOrNull { it.name == preferences[THEME_MODE] }
                    ?: oldMode,
                lightThemeId = preferences[LIGHT_THEME] ?: oldLightTheme,
                darkThemeId = preferences[DARK_THEME] ?: defaults.darkThemeId,
                lineHeight = preferences[LINE_HEIGHT] ?: defaults.lineHeight,
                letterSpacing = preferences[LETTER_SPACING] ?: defaults.letterSpacing,
                paragraphSpacing = preferences[PARA_SPACING] ?: defaults.paragraphSpacing,
                firstLineIndent = preferences[FIRST_INDENT] ?: defaults.firstLineIndent,
                paged = preferences[PAGED] ?: defaults.paged,
                turnVertical = preferences[TURN_VERTICAL] ?: defaults.turnVertical,
                turnAnimation = TurnAnimation.entries
                    .firstOrNull { it.name == preferences[TURN_ANIMATION] } ?: defaults.turnAnimation,
                turnMillis = preferences[TURN_MILLIS],
                ignoreSizes = preferences[IGNORE_SIZES] ?: false,
                ignoreAlignment = preferences[IGNORE_ALIGNMENT] ?: false,
                ignoreSpacing = preferences[IGNORE_SPACING] ?: false,
                trimBlankLines = preferences[TRIM_BLANK] ?: false,
                justify = preferences[JUSTIFY] ?: defaults.justify,
                hyphenate = if (preferences[HYPHENATE_AS_BOOK] == true) null
                else preferences[HYPHENATE] ?: defaults.hyphenate,
                marginLeft = preferences[MARGIN_LEFT] ?: defaults.marginLeft,
                marginRight = preferences[MARGIN_RIGHT] ?: defaults.marginRight,
                marginTop = preferences[MARGIN_TOP] ?: defaults.marginTop,
                marginBottom = preferences[MARGIN_BOTTOM] ?: defaults.marginBottom
            )
        }

    // the app wears the icon's colours unless others are asked for
    val appColoursFlow: Flow<AppColours> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            val usual = AppColours()
            AppColours(
                // there was once only a choice of the icon's colours or plain ones
                palette = AppPalette.entries.firstOrNull { it.name == p[APP_PALETTE] }
                    ?: if (p[APP_MONOCHROME] == true) AppPalette.MONOCHROME else usual.palette,
                custom = p[APP_SEED] ?: usual.custom,
            )
        }

    suspend fun setAppPalette(palette: AppPalette) = updatePreferences(APP_PALETTE, palette.name)

    suspend fun setCustomColour(colour: Int) = updatePreferences(APP_SEED, colour)

    val saveWordsFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[SAVE_WORDS] ?: true }

    suspend fun setSaveWords(save: Boolean) = updatePreferences(SAVE_WORDS, save)

    val recordReadingFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[RECORD_READING] ?: true }

    suspend fun setRecordReading(record: Boolean) = updatePreferences(RECORD_READING, record)

    val remindFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[REMIND] ?: false }

    suspend fun setRemind(remind: Boolean) = updatePreferences(REMIND, remind)

    val remindHourFlow: Flow<Int> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { (it[REMIND_HOUR] ?: 19).coerceIn(0, 23) }

    suspend fun setRemindHour(hour: Int) {
        dataStore.edit { it[REMIND_HOUR] = hour }
    }

    val downloadFolderFlow: Flow<String> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[DOWNLOAD_FOLDER].orEmpty() }

    suspend fun setDownloadFolder(uri: String) {
        dataStore.edit { it[DOWNLOAD_FOLDER] = uri }
    }

    val downloadOneFolderFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[DOWNLOAD_ONE_FOLDER] ?: false }

    suspend fun setDownloadOneFolder(one: Boolean) = updatePreferences(DOWNLOAD_ONE_FOLDER, one)

    val libraryFoldersFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[LIBRARY_FOLDERS] ?: false }

    suspend fun setLibraryFolders(folders: Boolean) = updatePreferences(LIBRARY_FOLDERS, folders)

    /** Added libraries: address, name, and whether it is a website rather than a catalogue. */
    val librariesFlow: Flow<List<Triple<String, String, Boolean>>> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { saved ->
            saved[LIBRARIES].orEmpty().lines().mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size < 2) null
                else Triple(parts[0], parts[1], parts.getOrNull(2) == "web")
            }
        }

    suspend fun setLibraries(libraries: List<Triple<String, String, Boolean>>) {
        dataStore.edit { saved ->
            saved[LIBRARIES] = libraries.joinToString("\n") { (url, name, web) ->
                "$url\t$name" + if (web) "\tweb" else ""
            }
        }
    }

    val libraryShownFlow: Flow<String> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[LIBRARY_SHOWN].orEmpty() }

    suspend fun setLibraryShown(url: String) {
        dataStore.edit { it[LIBRARY_SHOWN] = url }
    }

    /** Whether Discover's introduction has been read. */
    val discoverSeenFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[DISCOVER_SEEN] ?: false }

    suspend fun setDiscoverSeen() = updatePreferences(DISCOVER_SEEN, true)

    /** Where the reader has put each page, by its name; those not moved are absent. */
    val placesFlow: Flow<Map<String, Place>> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { saved ->
            saved[PLACES].orEmpty().split(',').mapNotNull { pair ->
                val (page, place) = pair.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                Place.entries.find { it.name == place }?.let { page to it }
            }.toMap()
        }

    suspend fun setPlaces(places: Map<String, Place>) {
        dataStore.edit { saved ->
            saved[PLACES] = places.entries.joinToString(",") { "${it.key}:${it.value.name}" }
        }
    }

    val showContinueFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[SHOW_CONTINUE] ?: true }

    suspend fun setShowContinue(on: Boolean) = updatePreferences(SHOW_CONTINUE, on)

    val appThemeFlow: Flow<AppTheme> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { saved -> AppTheme.entries.find { it.name == saved[APP_THEME] } ?: AppTheme.SYSTEM }

    suspend fun setAppTheme(theme: AppTheme) {
        dataStore.edit { it[APP_THEME] = theme.name }
    }

    /** Minutes of reading aimed at each day; 0 for no goal. */
    val dailyGoalFlow: Flow<Int> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[DAILY_GOAL] ?: 0 }

    suspend fun setDailyGoal(minutes: Int) = updatePreferences(DAILY_GOAL, minutes)

    /** Whether things move beyond pages sliding and swiping. */
    val extraMotionFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[EXTRA_MOTION] ?: true }

    suspend fun setExtraMotion(on: Boolean) = updatePreferences(EXTRA_MOTION, on)

    val shelfStyleFlow: Flow<ShelfStyle> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> ShelfStyle.entries.find { it.name == prefs[SHELF_STYLE] } ?: ShelfStyle.WOOD }

    suspend fun setShelfStyle(style: ShelfStyle) {
        dataStore.edit { it[SHELF_STYLE] = style.name }
    }

    val statusPillsFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[STATUS_PILLS] ?: true }

    suspend fun setStatusPills(shown: Boolean) = updatePreferences(STATUS_PILLS, shown)

    val countPlatesFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[COUNT_PLATES] ?: true }

    suspend fun setCountPlates(shown: Boolean) = updatePreferences(COUNT_PLATES, shown)

    val groupPlatesFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[GROUP_PLATES] ?: true }

    suspend fun setGroupPlates(shown: Boolean) = updatePreferences(GROUP_PLATES, shown)

    // the library is a grid unless the shelves are asked for
    val libraryGridFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[LIBRARY_GRID] ?: true }

    suspend fun setLibraryGrid(grid: Boolean) = updatePreferences(LIBRARY_GRID, grid)

    // in the grid, a group's books go on to further rows instead of off to the side
    val gridWrapFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[GRID_WRAP] ?: false }

    suspend fun setGridWrap(wrap: Boolean) = updatePreferences(GRID_WRAP, wrap)

    // the book swinging open as it is read, and back to its place afterwards
    val openMotionFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[OPEN_MOTION] ?: false }

    suspend fun setOpenMotion(on: Boolean) = updatePreferences(OPEN_MOTION, on)

    // what shows while a book is read in: leaves turning, or else lines being written
    val turningLoaderFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[TURNING_LOADER] ?: false }

    suspend fun setTurningLoader(on: Boolean) = updatePreferences(TURNING_LOADER, on)

    // the book drawn out and opening a little while a finger is on it
    val holdMotionFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[HOLD_MOTION] ?: false }

    suspend fun setHoldMotion(on: Boolean) = updatePreferences(HOLD_MOTION, on)

    val foldersGridFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[FOLDERS_GRID] ?: true }

    suspend fun setFoldersGrid(grid: Boolean) = updatePreferences(FOLDERS_GRID, grid)

    val folderSortFlow: Flow<String?> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[FOLDER_SORT] }

    suspend fun setFolderSort(sort: String) = updatePreferences(FOLDER_SORT, sort)

    val folderReversedFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[FOLDER_REVERSED] ?: false }

    suspend fun setFolderReversed(reversed: Boolean) = updatePreferences(FOLDER_REVERSED, reversed)

    val folderOrderFlow: Flow<String?> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[FOLDER_ORDER] }

    suspend fun setFolderOrder(order: String) = updatePreferences(FOLDER_ORDER, order)

    val librarySortFlow: Flow<String?> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[LIBRARY_SORT] }

    suspend fun setLibrarySort(sort: String) = updatePreferences(LIBRARY_SORT, sort)

    val libraryReversedFlow: Flow<Boolean> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[LIBRARY_REVERSED] ?: false }

    suspend fun setLibraryReversed(reversed: Boolean) =
        updatePreferences(LIBRARY_REVERSED, reversed)

    val libraryGroupFlow: Flow<String?> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[LIBRARY_GROUP] }

    suspend fun setLibraryGroup(group: String) = updatePreferences(LIBRARY_GROUP, group)

    val statusBarFlow: Flow<StatusBarPreferences> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { StatusBarPreferences.fromJson(it[STATUS_BAR]) }

    suspend fun setStatusBar(statusBar: StatusBarPreferences) {
        dataStore.edit { it[STATUS_BAR] = statusBar.toJson() }
    }

    val readingFlow: Flow<ReadingPreferences> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { ReadingPreferences.fromJson(it[READING]) }

    suspend fun setReading(reading: ReadingPreferences) {
        dataStore.edit { it[READING] = reading.toJson() }
    }

    val tapsFlow: Flow<TapPreferences> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { TapPreferences.from(
                it[TAP_ZONES], it[TAP_IN_SCROLL], it[TAP_CORNER], it[VOLUME_UP], it[VOLUME_DOWN]
            ) }

    suspend fun setTaps(taps: TapPreferences) {
        dataStore.edit {
            it[TAP_ZONES] = taps.zonesText()
            it[TAP_IN_SCROLL] = taps.inScroll
            it[TAP_CORNER] = taps.corner
            it[VOLUME_UP] = taps.volumeUp.name
            it[VOLUME_DOWN] = taps.volumeDown.name
        }
    }

    // the highlight colours are kept apart from the reader preferences: they do not restyle the page
    val highlightColorsFlow: Flow<List<Int>> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { preferences ->
            preferences[HIGHLIGHT_COLORS]?.split(",")?.mapNotNull { it.toIntOrNull() }
                ?.takeIf { it.size == HighlightColors.defaults.size }
                ?: HighlightColors.defaults
        }

    // the slot new highlights get: whichever was chosen last
    val highlightSlotFlow: Flow<Int> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[HIGHLIGHT_SLOT] ?: 0 }

    suspend fun setHighlightColors(colors: List<Int>) =
        updatePreferences(HIGHLIGHT_COLORS, colors.joinToString(","))

    suspend fun setHighlightSlot(slot: Int) = updatePreferences(HIGHLIGHT_SLOT, slot)

    val searchHistoryFlow: Flow<List<String>> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[SEARCH_HISTORY]?.split("\n")?.filter(String::isNotBlank).orEmpty() }

    suspend fun addSearch(query: String) {
        val wanted = query.replace("\n", " ").trim()
        if (wanted.isEmpty()) return
        dataStore.edit { preferences ->
            val old = preferences[SEARCH_HISTORY]?.split("\n").orEmpty()
            preferences[SEARCH_HISTORY] =
                (listOf(wanted) + old.filter { it != wanted && it.isNotBlank() })
                    .take(10).joinToString("\n")
        }
    }

    suspend fun clearSearchHistory() = updatePreferences(SEARCH_HISTORY, null)

    /** Every setting there is, for a backup; what was searched for is not one. */
    suspend fun savedSettings(): List<SavedSetting> = dataStore.data.first().asMap()
        .filterKeys { it.name != SEARCH_HISTORY.name }
        .mapNotNull { (key, value) -> savedSetting(key.name, value) }

    /** Puts a backup's settings over these; the ones it says nothing of stay. */
    suspend fun restoreSettings(settings: List<SavedSetting>) {
        dataStore.edit { preferences ->
            settings.filter { it.name != SEARCH_HISTORY.name }.forEach { (name, type, value) ->
                when (type) {
                    "boolean" -> preferences[booleanPreferencesKey(name)] = value.toBoolean()
                    "int" -> value.toIntOrNull()?.let { preferences[intPreferencesKey(name)] = it }
                    "long" -> value.toLongOrNull()?.let { preferences[longPreferencesKey(name)] = it }
                    "float" -> value.toFloatOrNull()?.let { preferences[floatPreferencesKey(name)] = it }
                    "double" -> value.toDoubleOrNull()?.let { preferences[doublePreferencesKey(name)] = it }
                    "string" -> preferences[stringPreferencesKey(name)] = value
                }
            }
        }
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
            put(PAGED, layout.paged.takeIf { it })
            put(TURN_VERTICAL, layout.turnVertical.takeIf { it })
            put(TURN_ANIMATION, layout.turnAnimation.name)
            put(TURN_MILLIS, layout.turnMillis)
            put(FONT_WEIGHT, layout.fontWeight)
            put(ITALIC, layout.italic.takeIf { it })
            put(UNDERLINE, layout.underline.takeIf { it })
            put(TEXT_SHADOW, layout.textShadow.takeIf { it })
            put(LINE_HEIGHT, layout.lineHeight)
            put(LETTER_SPACING, layout.letterSpacing)
            put(PARA_SPACING, layout.paragraphSpacing)
            put(FIRST_INDENT, layout.firstLineIndent)
            put(IGNORE_SIZES, layout.ignoreSizes.takeIf { it })
            put(IGNORE_ALIGNMENT, layout.ignoreAlignment.takeIf { it })
            put(IGNORE_SPACING, layout.ignoreSpacing.takeIf { it })
            put(TRIM_BLANK, layout.trimBlankLines.takeIf { it })
            put(JUSTIFY, layout.justify)
            put(HYPHENATE, layout.hyphenate)
            put(HYPHENATE_AS_BOOK, (layout.hyphenate == null).takeIf { it })
            put(MARGIN_LEFT, layout.marginLeft)
            put(MARGIN_RIGHT, layout.marginRight)
            put(MARGIN_TOP, layout.marginTop)
            put(MARGIN_BOTTOM, layout.marginBottom)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = updatePreferences(THEME_MODE, mode.name)

    // puts a theme into the dark or the light slot
    suspend fun setSlotTheme(darkSlot: Boolean, themeId: String) =
        updatePreferences(if (darkSlot) DARK_THEME else LIGHT_THEME, themeId)

    suspend fun setLineHeight(height: Double?) = updatePreferences(LINE_HEIGHT, height)
    suspend fun setParagraphSpacing(spacing: Double?) = updatePreferences(PARA_SPACING, spacing)
    suspend fun setFirstLineIndent(indent: Double?) = updatePreferences(FIRST_INDENT, indent)
    suspend fun setJustify(justify: Boolean?) = updatePreferences(JUSTIFY, justify)
    suspend fun setHyphenate(hyphenate: Boolean?) {
        updatePreferences(HYPHENATE, hyphenate)
        updatePreferences(HYPHENATE_AS_BOOK, (hyphenate == null).takeIf { it })
    }
    suspend fun setMarginLeft(left: Int?) = updatePreferences(MARGIN_LEFT, left)
    suspend fun setMarginRight(right: Int?) = updatePreferences(MARGIN_RIGHT, right)
    suspend fun setMarginTop(top: Int?) = updatePreferences(MARGIN_TOP, top)
    suspend fun setMarginBottom(bottom: Int?) = updatePreferences(MARGIN_BOTTOM, bottom)
}

/** Where a page's way in is: a button in the bar, the menu under the Library's name, or none. */
enum class Place(val label: String) { BAR("Bar"), MENU("Menu"), HIDDEN("Off") }
