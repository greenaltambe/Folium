package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.R

/**
 * Top bar for the library screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryTopBar(
    asList: Boolean?,
    query: String?,
    onQueryChange: (String?) -> Unit,
    onSort: () -> Unit,
    onShowAsList: (Boolean) -> Unit,
    onClickHamburgerMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (query != null) {
        SearchBar(query, onQueryChange, modifier)
        return
    }
    TopAppBar(
        modifier = modifier,
        navigationIcon = {
            Image(
                painter = painterResource(R.mipmap.ic_launcher_foreground),
                contentDescription = stringResource(R.string.folium_app_name),
                modifier = Modifier.size(60.dp)
            )
        },
        title = {
            Text(text = stringResource(R.string.folium_app_name))
        },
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
                    contentDescription = "Sort",
                    onClick = onSort,
                )
                if (asList != null) {
                    // shows the other layout, the one a tap would give
                    BouncyToolbarButton(
                        icon = if (asList) Icons.Default.GridView
                        else Icons.AutoMirrored.Filled.ViewList,
                        contentDescription = if (asList) "Show as bookshelf" else "Show as list",
                        onClick = { onShowAsList(!asList) },
                    )
                }
                BouncyToolbarButton(
                    icon = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.settings),
                    onClick = onClickHamburgerMenu,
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
                placeholder = "Title or author",
                modifier = Modifier
                    .padding(end = 12.dp)
                    .focusRequester(focus),
            )
        },
    )
}
