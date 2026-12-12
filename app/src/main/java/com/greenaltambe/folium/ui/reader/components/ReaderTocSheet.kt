package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.parser.EpubParser

/**
 * Bottom sheet listing the book's table of contents.
 *
 * @param currentChapterIndex spine position of the chapter being read, used to highlight its row
 * @param onChapterSelected called with the tapped entry's file path and optional fragment
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderTocSheet(
    book: EpubParser.EpubBook,
    currentChapterIndex: Int,
    onChapterSelected: (String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    // some epubs ship without a table of contents, so fall back to the reading order
    val entries = remember(book) {
        book.toc.ifEmpty {
            book.spine.mapIndexed { index, file ->
                EpubParser.TocItem(title = "Section ${index + 1}", href = file.href, fragment = null)
            }
        }
    }
    val activeIndex = remember(entries, currentChapterIndex) {
        findActiveEntry(book, entries, currentChapterIndex)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Chapters",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )

        // open already scrolled to the current chapter
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = activeIndex.coerceAtLeast(0)
        )

        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
            itemsIndexed(entries) { index, entry ->
                ListItem(
                    headlineContent = { Text(entry.title) },
                    colors = ListItemDefaults.colors(
                        containerColor = if (index == activeIndex) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            Color.Transparent
                        }
                    ),
                    modifier = Modifier
                        // sub-chapters are indented by their depth
                        .padding(start = 8.dp + 16.dp * entry.depth, end = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onChapterSelected(entry.href, entry.fragment) },
                )
            }
        }
    }
}

// The row to highlight: the first entry of the nearest toc file at or before the current chapter
// (a chapter split over several files only lists the first one). -1 if there is none.
private fun findActiveEntry(
    book: EpubParser.EpubBook,
    entries: List<EpubParser.TocItem>,
    currentChapterIndex: Int,
): Int {
    for (spineIndex in currentChapterIndex downTo 0) {
        val href = book.spine.getOrNull(spineIndex)?.href ?: continue
        val match = entries.indexOfFirst { it.href.equals(href, ignoreCase = true) }
        if (match != -1) return match
    }
    return -1
}
