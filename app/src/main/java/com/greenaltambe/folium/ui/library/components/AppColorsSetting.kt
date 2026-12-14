package com.greenaltambe.folium.ui.library.components

import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.BouncyChip
import com.greenaltambe.folium.data.preferences.ShelfStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.ui.reader.components.SlidingTabs
import kotlinx.coroutines.launch

/** Which colours the app wears: those of its icon, or none. */
@Composable
fun AppColorsSetting(modifier: Modifier = Modifier) {
    val preferences = (LocalContext.current.applicationContext as FoliumApplication)
        .container.readerPreferencesRepository
    val monochrome by remember(preferences) { preferences.monochromeFlow }.collectAsState(false)
    val shelf by remember(preferences) { preferences.shelfStyleFlow }
        .collectAsState(ShelfStyle.WOOD)
    val pills by remember(preferences) { preferences.statusPillsFlow }.collectAsState(true)
    val counts by remember(preferences) { preferences.countPlatesFlow }.collectAsState(true)
    val names by remember(preferences) { preferences.groupPlatesFlow }.collectAsState(true)
    val grid by remember(preferences) { preferences.libraryGridFlow }.collectAsState(true)
    val wrap by remember(preferences) { preferences.gridWrapFlow }.collectAsState(false)
    val opens by remember(preferences) { preferences.openMotionFlow }.collectAsState(false)
    val holds by remember(preferences) { preferences.holdMotionFlow }.collectAsState(false)
    val words by remember(preferences) { preferences.saveWordsFlow }.collectAsState(true)
    val timed by remember(preferences) { preferences.recordReadingFlow }.collectAsState(true)
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "App colours",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            SlidingTabs(
                titles = listOf("Folium", "Monochrome"),
                selected = if (monochrome) 1 else 0,
                onSelected = { scope.launch { preferences.setMonochrome(it == 1) } },
            )
        }
        Text(
            text = "Library layout",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            SlidingTabs(
                titles = listOf("Shelf", "Grid"),
                selected = if (grid) 1 else 0,
                onSelected = { scope.launch { preferences.setLibraryGrid(it == 1) } },
                icons = listOf(Ph.Books, Ph.SquaresFour),
            )
        }
        if (grid) {
            Text(
                text = "Grouped books",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
            )
            Column(Modifier.padding(horizontal = 16.dp)) {
                SlidingTabs(
                    titles = listOf("Scroll sideways", "Wrap"),
                    selected = if (wrap) 1 else 0,
                    onSelected = { scope.launch { preferences.setGridWrap(it == 1) } },
                )
            }
        }
        if (!grid) {
            Text(
                text = "Shelf background",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
            )
            // chips that wrap, so large text never squeezes the names
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                ShelfStyle.entries.forEach { style ->
                    BouncyChip(
                        onClick = { scope.launch { preferences.setShelfStyle(style) } },
                        selected = style == shelf,
                        modifier = Modifier.semantics { selected = style == shelf },
                    ) {
                        Text(style.label)
                    }
                }
            }
        }
        Text(
            text = "Book opening animation",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            SlidingTabs(
                titles = listOf("On", "Off"),
                selected = if (opens) 0 else 1,
                onSelected = { scope.launch { preferences.setOpenMotion(it == 0) } },
            )
        }
        Text(
            text = "Book hold animation",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            SlidingTabs(
                titles = listOf("On", "Off"),
                selected = if (holds) 0 else 1,
                onSelected = { scope.launch { preferences.setHoldMotion(it == 0) } },
            )
        }
        Text(
            text = "Reading status pills",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            SlidingTabs(
                titles = listOf("Show", "Hide"),
                selected = if (pills) 0 else 1,
                onSelected = { scope.launch { preferences.setStatusPills(it == 0) } },
            )
        }
        if (!grid) {
            Text(
                text = "Book count under series",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
            )
            Column(Modifier.padding(horizontal = 16.dp)) {
                SlidingTabs(
                    titles = listOf("Show", "Hide"),
                    selected = if (counts) 0 else 1,
                    onSelected = { scope.launch { preferences.setCountPlates(it == 0) } },
                )
            }
        }
        if (!grid) {
            Text(
                text = "Group names on shelves",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
            )
            Column(Modifier.padding(horizontal = 16.dp)) {
                SlidingTabs(
                    titles = listOf("Show", "Hide"),
                    selected = if (names) 0 else 1,
                    onSelected = { scope.launch { preferences.setGroupPlates(it == 0) } },
                )
            }
        }
        Text(
            text = "Save looked-up words",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            SlidingTabs(
                titles = listOf("On", "Off"),
                selected = if (words) 0 else 1,
                onSelected = { scope.launch { preferences.setSaveWords(it == 0) } },
            )
        }
        Text(
            text = "Record reading time",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            SlidingTabs(
                titles = listOf("On", "Off"),
                selected = if (timed) 0 else 1,
                onSelected = { scope.launch { preferences.setRecordReading(it == 0) } },
            )
        }
        ReminderSetting()
        DownloadSetting()
    }
}
