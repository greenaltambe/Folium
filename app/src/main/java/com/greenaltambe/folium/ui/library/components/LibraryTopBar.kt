package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.greenaltambe.folium.ui.reader.components.SheetSearchField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.R

/**
 * Top bar for the library screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryTopBar(
    filter: @Composable () -> Unit, // which books are showing
    query: String?,
    onQueryChange: (String?) -> Unit,
    onSort: () -> Unit,
    series: String?, // whose shelf is open
    onCloseSeries: () -> Unit,
    picked: Int?, // how many books, while picking several
    onStopPicking: () -> Unit,
    onSetSeries: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (picked != null) {
        TitleBar(
            title = "$picked selected",
            icon = Icons.Default.Close,
            back = "Stop selecting",
            onBack = onStopPicking,
            modifier = modifier,
        ) {
            if (picked > 0) {
                BouncyToolbarButton(
                    icon = Icons.Default.CollectionsBookmark,
                    contentDescription = "Set series",
                    onClick = onSetSeries,
                )
            }
        }
        return
    }
    if (query != null) {
        SearchBar(query, onQueryChange, modifier)
        return
    }
    if (series != null) {
        TitleBar(series, Icons.AutoMirrored.Filled.ArrowBack, "Back", onCloseSeries, modifier)
        return
    }
    TopAppBar(
        modifier = modifier,
        title = filter,
        // the reader's buttons, so every bar in the app responds alike
        actions = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 4.dp, end = 8.dp),
            ) {
                BouncyToolbarButton(
                    icon = Icons.Default.Search,
                    contentDescription = "Search",
                    onClick = { onQueryChange("") },
                )
                BouncyToolbarButton(
                    icon = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = "Arrange",
                    onClick = onSort,
                )
            }
        },
        colors = clearBar(),
    )
}

// the bar's colour and shadow belong to the whole header, chips and all
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun clearBar() = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)

// a bar that says where we are, with the way out
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TitleBar(
    title: String,
    icon: ImageVector,
    back: String,
    onBack: () -> Unit,
    modifier: Modifier,
    action: @Composable () -> Unit = {},
) {
    TopAppBar(
        modifier = modifier,
        colors = clearBar(),
        navigationIcon = {
            Box(Modifier.padding(start = 8.dp, end = 4.dp)) {
                BouncyToolbarButton(icon = icon, contentDescription = back, onClick = onBack)
            }
        },
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        actions = { Box(Modifier.padding(start = 4.dp, end = 8.dp)) { action() } },
    )
}

// the bar while searching: the field in the title's place
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(query: String, onQueryChange: (String?) -> Unit, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    TopAppBar(
        modifier = modifier,
        colors = clearBar(),
        navigationIcon = {
            Box(Modifier.padding(start = 8.dp, end = 4.dp)) {
                BouncyToolbarButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close search",
                    onClick = { onQueryChange(null) },
                )
            }
        },
        title = {
            SheetSearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = "Title, author or series",
                modifier = Modifier
                    .padding(end = 12.dp)
                    .focusRequester(focus),
            )
        },
    )
}
