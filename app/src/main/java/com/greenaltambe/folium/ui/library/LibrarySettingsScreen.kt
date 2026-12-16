package com.greenaltambe.folium.ui.library

import androidx.compose.foundation.layout.windowInsetsPadding
import com.greenaltambe.folium.ui.theme.steadyStatusBars
import com.greenaltambe.folium.data.preferences.AppColours
import com.greenaltambe.folium.ui.library.components.MoonSetting
import com.greenaltambe.folium.data.preferences.AppTheme
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.preferences.Place
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.library.components.BackupSetting
import com.greenaltambe.folium.ui.library.components.ButtonSettings
import com.greenaltambe.folium.ui.library.components.DownloadSetting
import com.greenaltambe.folium.ui.library.components.DuplicatesSetting
import com.greenaltambe.folium.ui.library.components.LayoutSettings
import com.greenaltambe.folium.ui.library.components.LocalScrolled
import com.greenaltambe.folium.ui.library.components.MissingBooksSetting
import com.greenaltambe.folium.ui.library.components.MotionSettings
import com.greenaltambe.folium.ui.library.components.ReadingSettings
import com.greenaltambe.folium.ui.library.components.RemovedBooksSetting
import com.greenaltambe.folium.ui.library.components.TitleIsland
import com.greenaltambe.folium.ui.navigation.DEFAULT_PLACES
import com.greenaltambe.folium.ui.reader.components.ActionRow
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import com.greenaltambe.folium.ui.reader.components.LocalCardGroups
import com.greenaltambe.folium.ui.reader.components.RowGroup
import com.greenaltambe.folium.ui.reader.components.SettingsGroup
import com.greenaltambe.folium.ui.library.components.SyncSetting
import com.greenaltambe.folium.ui.theme.fadeThrough

// HOME is the list that leads to the others
private enum class SettingsPage(val title: String) {
    HOME("Settings"),
    LAYOUT("Library layout"),
    LOOK("Theme and motion"),
    BUTTONS("Bar and menu"),
    READING("Reading"),
    DOWNLOADS("Downloads"),
    SYNC("Sync"),
    DATA("Backup and tidying"),
}

/** The app's own settings: a list of pages, as the reader's are. */
@Composable
fun LibrarySettingsScreen(
    navigationBar: @Composable () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.HOME) }
    // keeps how far each page was scrolled, for coming back to it
    val pages = rememberSaveableStateHolder()
    val scrolled = remember { mutableStateOf(false) }
    fun back() {
        if (page == SettingsPage.HOME) return onBack()
        pages.removeState(page) // so it starts at the top the next time it is opened
        page = SettingsPage.HOME
    }
    BackHandler(page != SettingsPage.HOME) { back() }

    Scaffold(
        modifier = modifier,
        bottomBar = navigationBar,
        topBar = {
            Box {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.steadyStatusBars)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                )
                CompositionLocalProvider(LocalScrolled provides scrolled) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.steadyStatusBars)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        TitleIsland(page.title) {
                            BouncyToolbarButton(Ph.ArrowLeft, "Back", ::back, compact = true)
                        }
                    }
                }
            }
        },
    ) { paddingValues ->
        AnimatedContent(
            targetState = page,
            // further in comes from the right, and back the other way
            transitionSpec = {
                fadeThrough(if (targetState == SettingsPage.HOME) -1 else 1)
            },
            label = "page",
        ) { shown ->
            pages.SaveableStateProvider(shown) {
                val scroll = rememberScrollState()
                if (shown == page) LaunchedEffect(scroll) {
                    snapshotFlow { scroll.value > 0 }.collect { scrolled.value = it }
                }
                CompositionLocalProvider(LocalCardGroups provides true) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .padding(top = paddingValues.calculateTopPadding())
                            .padding(bottom = paddingValues.calculateBottomPadding())
                            .padding(16.dp),
                    ) {
                        when (shown) {
                            SettingsPage.HOME -> Home { page = it }
                            SettingsPage.LAYOUT -> LayoutSettings()
                            SettingsPage.LOOK -> MotionSettings()
                            SettingsPage.BUTTONS -> ButtonSettings()
                            SettingsPage.READING -> ReadingSettings()
                            SettingsPage.DOWNLOADS -> SettingsGroup("Where books go", Ph.DownloadSimple) {
                                DownloadSetting()
                            }

                            SettingsPage.SYNC -> SyncSetting()

                            SettingsPage.DATA -> {
                                MissingBooksSetting()
                                DuplicatesSetting()
                                RemovedBooksSetting()
                                BackupSetting()
                                MoonSetting()
                            }
                        }
                    }
                }
            }
        }
    }
}

// every page, with what it is set to now
@Composable
private fun Home(open: (SettingsPage) -> Unit) {
    val preferences = (LocalContext.current.applicationContext as FoliumApplication)
        .container.readerPreferencesRepository
    val grid by remember(preferences) { preferences.libraryGridFlow }.collectAsState(true)
    val colours by remember(preferences) { preferences.appColoursFlow }.collectAsState(AppColours())
    val opens by remember(preferences) { preferences.openMotionFlow }.collectAsState(false)
    val holds by remember(preferences) { preferences.holdMotionFlow }.collectAsState(false)
    val extras by remember(preferences) { preferences.extraMotionFlow }.collectAsState(true)
    val moved by remember(preferences) { preferences.placesFlow }.collectAsState(emptyMap())
    val words by remember(preferences) { preferences.saveWordsFlow }.collectAsState(true)
    val timed by remember(preferences) { preferences.recordReadingFlow }.collectAsState(true)
    val one by remember(preferences) { preferences.downloadOneFolderFlow }.collectAsState(false)

    val sync = (LocalContext.current.applicationContext as FoliumApplication)
        .container.syncSettings
    val target by remember(sync) { sync.targetFlow }.collectAsState(null)
    val theme by remember(preferences) { preferences.appThemeFlow }
        .collectAsState(AppTheme.SYSTEM)

    @Composable
    fun Entry(to: SettingsPage, icon: ImageVector, now: String) =
        ActionRow(to.title, icon, detail = now, trailing = Ph.CaretRight) { open(to) }

    val bar = DEFAULT_PLACES.filter { (at, usual) -> (moved[at.name] ?: usual) == Place.BAR }.keys

    RowGroup("Look") {
        Entry(SettingsPage.LAYOUT, Ph.Books, if (grid) "Grid" else "Shelf")
        Entry(
            SettingsPage.LOOK, Ph.Palette,
            "${theme.label} · " + colours.palette.label +
                    if (extras) " · animations on" else " · animations off",
        )
        Entry(
            SettingsPage.BUTTONS, Ph.HandTap,
            (listOf("Library") + bar.map { it.label }).joinToString(),
        )
    }
    RowGroup("Books") {
        Entry(
            SettingsPage.READING, Ph.BookOpen,
            listOfNotNull("Saves words".takeIf { words }, "Records time".takeIf { timed })
                .joinToString(" · ").ifEmpty { "Nothing kept" },
        )
        Entry(
            SettingsPage.DOWNLOADS, Ph.DownloadSimple,
            if (one) "One folder" else "Series or author folders",
        )
    }
    RowGroup("Your library") {
        Entry(
            SettingsPage.SYNC, Ph.ArrowsClockwise,
            target?.let { "Syncing with $it" } ?: "Not connected",
        )
        Entry(SettingsPage.DATA, Ph.ArrowSquareOut, "Export, import, Moon+ Reader")
    }
}
