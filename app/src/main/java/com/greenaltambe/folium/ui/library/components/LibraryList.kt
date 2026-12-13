package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.library.Section
import com.greenaltambe.folium.ui.library.ShelfEntry

@Composable
fun LibraryList(
    sections: List<Section>,
    bottom: Dp,
    onBookClick: (String) -> Unit,
    onBookHeld: (String) -> Unit,
    onBookMore: (String) -> Unit,
    onOpenSeries: (String) -> Unit,
    onSeriesMore: (String) -> Unit,
    selected: List<String>?,
    numbered: Boolean, // whether to say which volume each is
    modifier: Modifier = Modifier,
    top: Dp = 0.dp, // room for what floats over the first
    booksShown: () -> Float = { 1f },
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp + top, end = 16.dp, bottom = 16.dp + bottom),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        sections.forEach { section ->
            section.heading?.let { heading ->
                item {
                    Text(
                        text = heading,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .arriving(booksShown)
                            .padding(start = 20.dp, top = 8.dp)
                            .semantics { heading() },
                    )
                }
            }
            items(section.entries, key = { it.key }) { entry ->
                val arriving = Modifier.arriving(booksShown)
                when (entry) {
                    is ShelfEntry.One -> LibraryListItem(
                        shelved = entry.shelved,
                        onClick = onBookClick,
                        onHeld = onBookHeld,
                        onMore = onBookMore.takeIf { selected == null },
                        modifier = arriving,
                        picked = selected?.indexOf(entry.shelved.book.uri)?.takeIf { it >= 0 },
                        numbered = numbered,
                    )
                    is ShelfEntry.Stack -> SeriesListItem(
                        entry, onOpenSeries, arriving,
                        onMore = onSeriesMore.takeIf { selected == null },
                    )
                }
            }
        }
    }
}
