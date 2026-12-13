package com.greenaltambe.folium.ui.library.components

import com.greenaltambe.folium.ui.icons.Ph
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.greenaltambe.folium.ui.reader.components.SheetSearchField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * Top bar for the library screen: islands floating over the books, which scroll beneath them.
 */
@Composable
fun LibraryTopBar(
    count: Int, // how many books are showing
    filtered: String?, // the only kind of book showing; null for all
    onFilter: () -> Unit,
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        when {
            picked != null -> {
                TitleIsland("$picked selected") {
                    BouncyToolbarButton(Ph.X, "Stop selecting", onStopPicking, compact = true)
                }
                if (picked > 0) Island {
                    BouncyToolbarButton(
                        Ph.Bookmarks, "Set series", onSetSeries,
                        compact = true,
                    )
                }
            }
            query != null -> SearchIsland(query, onQueryChange)
            series != null -> TitleIsland(series) {
                BouncyToolbarButton(Ph.ArrowLeft, "Back", onCloseSeries, compact = true)
            }
            else -> {
                TitleIsland("Library", if (count == 1) "1 book" else "$count books") {
                    Box(Modifier.size(width = 44.dp, height = 48.dp), contentAlignment = Alignment.Center) {
                        Icon(Ph.Books, contentDescription = null)
                    }
                }
                // the reader's buttons, so every bar in the app responds alike
                Island {
                    BouncyToolbarButton(Ph.MagnifyingGlass, "Search", { onQueryChange("") }, compact = true)
                    BouncyToolbarButton(
                        icon = Ph.Funnel,
                        contentDescription = if (filtered == null) "Filter books"
                        else "Filter books, showing $filtered",
                        onClick = onFilter,
                        selected = filtered != null,
                        compact = true,
                    )
                    BouncyToolbarButton(Ph.SortAscending, "Arrange", onSort, compact = true)
                }
            }
        }
    }
}

// a pill raised off whatever is under it
@Composable
private fun Island(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(2.dp),
            content = content,
        )
    }
}

// where we are: what stands [before] the name, the name, and a line under it
@Composable
private fun RowScope.TitleIsland(
    title: String,
    detail: String? = null,
    before: @Composable () -> Unit,
) {
    // gives way to the buttons beside it when the name or the text is large
    Island(Modifier.weight(1f, fill = false).padding(end = 8.dp)) {
        before()
        Column(Modifier.padding(end = 16.dp).semantics(mergeDescendants = true) { heading() }) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// the bar while searching: one island holding the field
@Composable
private fun SearchIsland(query: String, onQueryChange: (String?) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    Island(Modifier.fillMaxWidth()) {
        BouncyToolbarButton(
            Ph.ArrowLeft, "Close search", { onQueryChange(null) },
            compact = true,
        )
        SheetSearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = "Title, author or series",
            modifier = Modifier
                .weight(1f)
                .focusRequester(focus),
        )
    }
}
