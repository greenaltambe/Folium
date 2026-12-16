package com.greenaltambe.folium.ui.library.components

import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.folium.data.preferences.AppColours
import com.greenaltambe.folium.data.preferences.AppPalette
import com.greenaltambe.folium.ui.theme.hasWallpaperColours
import com.greenaltambe.folium.ui.reader.components.GradientSlider
import com.greenaltambe.folium.ui.reader.components.HexField
import androidx.core.graphics.ColorUtils
import androidx.compose.runtime.mutableFloatStateOf
import com.greenaltambe.folium.ui.reader.components.ActionRow
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import com.greenaltambe.folium.ui.navigation.Page
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import com.greenaltambe.folium.ui.theme.appDark
import com.greenaltambe.folium.ui.theme.appColors
import com.greenaltambe.folium.data.preferences.AppTheme
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.material3.ColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.greenaltambe.folium.ui.reader.components.cardInset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.preferences.Place
import com.greenaltambe.folium.data.preferences.ReaderPreferencesRepository
import com.greenaltambe.folium.data.preferences.ShelfStyle
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.navigation.DEFAULT_PLACES
import com.greenaltambe.folium.ui.reader.components.SettingsGroup
import com.greenaltambe.folium.ui.reader.components.SlidingTabs
import com.greenaltambe.folium.ui.reader.components.SwitchRow
import kotlinx.coroutines.launch

@Composable
private fun preferences(): ReaderPreferencesRepository =
    (LocalContext.current.applicationContext as FoliumApplication)
        .container.readerPreferencesRepository

// what a set of tabs chooses between, said over it
@Composable
private fun Label(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.cardInset())

/** How the books are laid out. */
@Composable
internal fun LayoutSettings() {
    val preferences = preferences()
    val shelf by remember(preferences) { preferences.shelfStyleFlow }
        .collectAsState(ShelfStyle.WOOD)
    val pills by remember(preferences) { preferences.statusPillsFlow }.collectAsState(true)
    val counts by remember(preferences) { preferences.countPlatesFlow }.collectAsState(true)
    val names by remember(preferences) { preferences.groupPlatesFlow }.collectAsState(true)
    val grid by remember(preferences) { preferences.libraryGridFlow }.collectAsState(true)
    val wrap by remember(preferences) { preferences.gridWrapFlow }.collectAsState(false)
    val scope = rememberCoroutineScope()

    SettingsGroup("Library layout", Ph.Books) {
        SlidingTabs(
            titles = listOf("Shelf", "Grid"),
            selected = if (grid) 1 else 0,
            onSelected = { scope.launch { preferences.setLibraryGrid(it == 1) } },
            icons = listOf(Ph.Books, Ph.SquaresFour),
            modifier = Modifier.cardInset(),
        )
        if (grid) {
            Label("Grouped books")
            SlidingTabs(
                titles = listOf("Scroll sideways", "Wrap"),
                selected = if (wrap) 1 else 0,
                onSelected = { scope.launch { preferences.setGridWrap(it == 1) } },
                modifier = Modifier.cardInset(),
            )
        } else {
            Label("Shelf background")
            val dark = appDark()
            Choices(across = 3) {
                ShelfStyle.entries.forEach { style ->
                    Choice(
                        style.label, shelfIcon(style), style == shelf,
                        { scope.launch { preferences.setShelfStyle(style) } },
                    ) {
                        // auto shows both of what it moves between
                        if (style == ShelfStyle.AUTO) Row(Modifier.fillMaxSize()) {
                            ShelfSample(ShelfStyle.WOOD, false, Modifier.weight(1f).fillMaxHeight())
                            ShelfSample(ShelfStyle.DARK_WOOD, true, Modifier.weight(1f).fillMaxHeight())
                        } else ShelfSample(style, dark, Modifier.fillMaxSize())
                    }
                }
            }
            SwitchRow("Book count under series", counts, Ph.ListBullets) {
                scope.launch { preferences.setCountPlates(it) }
            }
            SwitchRow("Group names on shelves", names, Ph.TextT) {
                scope.launch { preferences.setGroupPlates(it) }
            }
        }
        SwitchRow("Reading status pills", pills, Ph.BookmarksSimple) {
            scope.launch { preferences.setStatusPills(it) }
        }
    }
}

/** The app's colours, and what moves. */
@Composable
internal fun MotionSettings() {
    val preferences = preferences()
    val colours by remember(preferences) { preferences.appColoursFlow }.collectAsState(AppColours())
    val context = LocalContext.current
    val opens by remember(preferences) { preferences.openMotionFlow }.collectAsState(false)
    val holds by remember(preferences) { preferences.holdMotionFlow }.collectAsState(false)
    val scope = rememberCoroutineScope()

    val theme by remember(preferences) { preferences.appThemeFlow }
        .collectAsState(AppTheme.SYSTEM)
    val dark = appDark()

    SettingsGroup("Theme", Ph.Sun) {
        Choices(across = 2) {
            AppTheme.entries.forEach { each ->
                Choice(
                    each.label, themeIcon(each), each == theme,
                    { scope.launch { preferences.setAppTheme(each) } },
                ) {
                    if (each == AppTheme.SYSTEM) Row(Modifier.fillMaxSize()) {
                        ScreenSample(appColors(context, colours, false, false), Modifier.weight(1f))
                        ScreenSample(appColors(context, colours, true, false), Modifier.weight(1f))
                    } else ScreenSample(
                        appColors(context, colours, each != AppTheme.LIGHT, each == AppTheme.BLACK),
                        Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
    SettingsGroup("Colours", Ph.Palette) {
        Choices(across = 3) {
            AppPalette.entries
                .filter { it != AppPalette.MATERIAL_YOU || hasWallpaperColours }
                .forEach { palette ->
                    Choice(
                        palette.label,
                        null, // the sample says more than an icon could
                        palette == colours.palette,
                        { scope.launch { preferences.setAppPalette(palette) } },
                    ) {
                        ScreenSample(
                            appColors(
                                context, colours.copy(palette = palette), dark,
                                theme == AppTheme.BLACK,
                            ),
                            Modifier.fillMaxWidth(),
                        )
                    }
                }
        }
        if (colours.palette == AppPalette.CUSTOM) SeedPicker(colours.custom) {
            scope.launch { preferences.setCustomColour(it) }
        }
    }
    val extras by remember(preferences) { preferences.extraMotionFlow }.collectAsState(true)
    SettingsGroup("Animation", Ph.BookOpen) {
        SwitchRow("Extra animations", extras, Ph.ArrowsClockwise) {
            scope.launch { preferences.setExtraMotion(it) }
        }
        // part of the extra ones: off with them, and as they were when those come back
        SwitchRow("Book opening", extras && opens, Ph.BookOpen, enabled = extras) {
            scope.launch { preferences.setOpenMotion(it) }
        }
        SwitchRow("Book hold", extras && holds, Ph.HandTap, enabled = extras) {
            scope.launch { preferences.setHoldMotion(it) }
        }
        Text(
            "Pages still slide, and swiping works as before.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.cardInset(),
        )
        val turning by remember(preferences) { preferences.turningLoaderFlow }.collectAsState(false)
        Column(Modifier.cardInset(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("While a book loads", style = MaterialTheme.typography.bodyMedium)
            SlidingTabs(
                titles = listOf("Writing lines", "Turning pages"),
                selected = if (turning) 1 else 0,
                onSelected = { scope.launch { preferences.setTurningLoader(it == 1) } },
            )
        }
    }
}

private fun themeIcon(theme: AppTheme) = when (theme) {
    AppTheme.SYSTEM -> Ph.DeviceMobile
    AppTheme.LIGHT -> Ph.Sun
    AppTheme.DARK -> Ph.Moon
    AppTheme.BLACK -> Ph.CircleHalf
}

private fun shelfIcon(style: ShelfStyle) = when (style) {
    ShelfStyle.AUTO -> Ph.CircleHalf
    ShelfStyle.WOOD -> Ph.Sun
    ShelfStyle.DARK_WOOD -> Ph.Moon
}

// pictures to choose between, so many to a line
@Composable
private fun Choices(across: Int, content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        maxItemsInEachRow = across,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().cardInset().selectableGroup(),
        content = content,
    )
}

// one of them: the chosen one has a ring and a tick, so colour is not all that tells it
@Composable
private fun FlowRowScope.Choice(
    label: String,
    icon: ImageVector?,
    chosen: Boolean,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .weight(1f)
            .clip(shape)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .padding(bottom = 4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .border(
                    if (chosen) 3.dp else 1.dp,
                    if (chosen) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                    shape,
                )
                .padding(if (chosen) 3.dp else 1.dp)
                .clip(RoundedCornerShape(13.dp))
                .clearAndSetSemantics {},
        ) {
            picture()
            if (chosen) Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(22.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            ) {
                Icon(
                    Ph.Check, contentDescription = null, Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, Modifier.size(16.dp))
            // kept to one line, so that the rows stay level
            Text(
                label, style = MaterialTheme.typography.labelLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// the app in miniature: its ground, a header, two lines of writing and a button
@Composable
private fun ScreenSample(colors: ColorScheme, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier.fillMaxHeight().background(colors.background).padding(8.dp),
    ) {
        @Composable
        fun bar(wide: Float, tall: Int, color: Color) = Box(
            Modifier.fillMaxWidth(wide).height(tall.dp).background(color, CircleShape)
        )
        bar(0.55f, 10, colors.surfaceContainerHighest)
        bar(0.8f, 5, colors.onSurface)
        bar(0.6f, 5, colors.onSurfaceVariant)
        bar(0.35f, 10, colors.primary)
    }
}

// the one colour a custom scheme is grown from: its hue and strength, as lightness is set for each
// part of the app so that text stays readable
@Composable
private fun SeedPicker(colour: Int, onColour: (Int) -> Unit) {
    // the sliders keep their own numbers: a grey has no hue to read back
    val start = remember { FloatArray(3).also { ColorUtils.colorToHSL(colour, it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var strength by remember { mutableFloatStateOf(start[1]) }
    fun of(h: Float, s: Float) = ColorUtils.HSLToColor(floatArrayOf(h, s, 0.45f))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.cardInset()) {
        GradientSlider(
            label = "Hue",
            value = hue,
            range = 0f..360f,
            track = List(7) { Color(of((it * 60f) % 360f, 0.8f)) },
            onFinished = { onColour(of(hue, strength)) },
        ) { hue = it }
        GradientSlider(
            label = "Strength",
            value = strength,
            range = 0f..1f,
            track = listOf(Color(of(hue, 0f)), Color(of(hue, 1f))),
            onFinished = { onColour(of(hue, strength)) },
        ) { strength = it }
        HexField("Hex code", colour, Modifier.fillMaxWidth()) {
            val values = FloatArray(3).also { v -> ColorUtils.colorToHSL(it, v) }
            hue = values[0]
            strength = values[1]
            onColour(it)
        }
    }
}

// the bar has room for this many besides the Library
private const val ROOM = 2

/** What has a button in the bar, and what is under the Library's name. */
@Composable
internal fun ButtonSettings() {
    val preferences = preferences()
    val moved by remember(preferences) { preferences.placesFlow }.collectAsState(emptyMap())
    val goOn by remember(preferences) { preferences.showContinueFlow }.collectAsState(true)
    val scope = rememberCoroutineScope()
    var full by remember { mutableStateOf(false) }
    val places = DEFAULT_PLACES.mapValues { (page, usual) -> moved[page.name] ?: usual }

    val bar = listOf(Page.LIBRARY) + places.filterValues { it == Place.BAR }.keys
    val menu = places.filterValues { it == Place.MENU }.keys.toList()
    PlacesPreview(bar, if (menu.isEmpty()) menu else listOf(Page.LIBRARY) + menu, goOn)

    val used = bar.size - 1
    SettingsGroup("Where each one goes", Ph.HandTap) {
        places.forEach { (page, place) ->
            // the folders are where books are added, so they cannot be put away altogether
            val offered = if (page == Page.FOLDERS) listOf(Place.BAR, Place.MENU) else Place.entries
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.cardInset(),
            ) {
                Icon(page.icon, contentDescription = null, Modifier.size(20.dp))
                Text(page.label, style = MaterialTheme.typography.titleSmall)
            }
            SlidingTabs(
                titles = offered.map {
                    when (it) {
                        Place.BAR -> "Bottom bar"
                        Place.MENU -> "Top menu"
                        Place.HIDDEN -> "Hidden"
                    }
                },
                selected = offered.indexOf(place),
                modifier = Modifier.cardInset(),
                onSelected = { at ->
                    val to = offered[at]
                    full = to == Place.BAR && place != Place.BAR && used >= ROOM
                    if (!full) scope.launch {
                        preferences.setPlaces((places + (page to to)).mapKeys { it.key.name })
                    }
                },
            )
        }
        Text(
            if (full) "The bottom bar is full. Move one out of it first."
            else "Bottom bar: $used of $ROOM places used, besides Library. The top menu opens " +
                    "when you tap Library at the top.",
            style = MaterialTheme.typography.bodySmall,
            color = if (full) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.cardInset().semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    SettingsGroup("Continue reading", Ph.BookOpen) {
        SwitchRow("Button beside the bar", goOn, Ph.BookOpen) {
            scope.launch { preferences.setShowContinue(it) }
        }
    }
}

// the screen in miniature, so that each choice is seen as it is made
@Composable
private fun PlacesPreview(bar: List<Page>, menu: List<Page>, goOn: Boolean) {
    val said = "Preview. Bottom bar: ${bar.joinToString { it.label }}. " +
            if (menu.isEmpty()) "No top menu." else "Top menu: ${menu.joinToString { it.label }}."
    val colors = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(24.dp))
            .padding(12.dp)
            .clearAndSetSemantics { contentDescription = said },
    ) {
        @Composable
        fun Line(page: Page) = Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(page.icon, contentDescription = null, Modifier.size(18.dp))
            Text(page.label, style = MaterialTheme.typography.labelLarge)
        }

        Surface(shape = CircleShape, color = colors.surfaceContainerHighest) {
            Text(
                if (menu.isEmpty()) "Library" else "Library  ▾",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        // the menu as it hangs open, holding its place when there is none
        Box(Modifier.heightIn(min = 104.dp)) {
            if (menu.isNotEmpty()) Surface(
                shape = RoundedCornerShape(16.dp), color = colors.surfaceContainerHigh,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.width(160.dp).padding(12.dp),
                ) { menu.forEach { Line(it) } }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Surface(shape = CircleShape, color = colors.surfaceContainerHighest) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    bar.forEach { page ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(page.icon, contentDescription = null, Modifier.size(20.dp))
                            Text(page.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            if (goOn) Surface(shape = CircleShape, color = colors.primaryContainer) {
                Icon(Ph.BookOpen, contentDescription = null, Modifier.padding(12.dp).size(20.dp))
            }
        }
    }
}

/** What is kept as you read. */
@Composable
internal fun ReadingSettings() {
    val preferences = preferences()
    val words by remember(preferences) { preferences.saveWordsFlow }.collectAsState(true)
    val timed by remember(preferences) { preferences.recordReadingFlow }.collectAsState(true)
    val scope = rememberCoroutineScope()
    val sessions = (LocalContext.current.applicationContext as FoliumApplication)
        .container.readingSessionDao
    var asking by remember { mutableStateOf(false) }
    var cleared by remember { mutableStateOf(false) }

    SettingsGroup("As you read", Ph.BookmarksSimple) {
        SwitchRow("Save looked-up words", words, Ph.TextT) {
            scope.launch { preferences.setSaveWords(it) }
        }
        SwitchRow("Record reading time", timed, Ph.Clock) {
            scope.launch { preferences.setRecordReading(it) }
        }
        ReminderSetting()
        ActionRow(
            "Clear reading history", Ph.Trash,
            detail = if (cleared) "Cleared" else "Everything the Statistics page counts",
        ) { asking = true }
    }

    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text("Clear reading history?") },
        text = {
            Text(
                "All reading time, streaks and reading speed are removed, including what was " +
                        "imported. Your books, places and highlights stay. This can't be undone " +
                        "unless you have exported your data."
            )
        },
        confirmButton = {
            TextButton({
                asking = false
                scope.launch {
                    sessions.clear()
                    cleared = true
                }
            }) { Text("Clear") }
        },
        dismissButton = { TextButton({ asking = false }) { Text("Cancel") } },
    )
}
