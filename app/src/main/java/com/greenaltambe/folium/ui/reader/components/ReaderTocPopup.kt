package com.greenaltambe.folium.ui.reader.components

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.data.parser.EpubParser

/**
 * The book's table of contents, with a search box.
 *
 * @param positions how far into the book each entry starts, once worked out
 * @param currentChapterIndex spine position of the chapter being read, used to highlight its row
 * @param onChapterSelected called with the tapped entry's file path and optional fragment
 */
@Composable
fun ReaderChapterList(
    book: EpubParser.EpubBook,
    positions: Map<Pair<String, String?>, Float>,
    currentChapterIndex: Int,
    onChapterSelected: (String, String?) -> Unit,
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

    // index of each entry's parent (-1 for top level entries)
    val parents = remember(entries) { findParents(entries) }
    val hasChildren = remember(parents) { parents.toSet() }
    // sections start collapsed, except the ones leading to the current chapter
    var expanded by remember(entries, activeIndex) {
        mutableStateOf(ancestorsOf(activeIndex, parents))
    }
    var query by remember(entries) { mutableStateOf("") }
    val isSearching = query.isNotBlank()
    // searching looks through everything, collapsed or not; otherwise an entry is shown only if
    // every section above it is open
    val shown = entries.indices.filter { index ->
        if (isSearching) {
            entries[index].title.contains(query.trim(), ignoreCase = true)
        } else {
            ancestorsOf(index, parents).all { it in expanded }
        }
    }

    Column {
            // open already scrolled to the current chapter
            val listState = rememberLazyListState(
                initialFirstVisibleItemIndex = shown.indexOf(activeIndex).coerceAtLeast(0)
            )

            SheetSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search chapters",
            )

            // results start from the top
            LaunchedEffect(query) {
                if (isSearching) listState.scrollToItem(0)
            }

            if (shown.isEmpty()) SavedEmpty(Icons.Default.SearchOff, "No chapters match")

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                // keyed by position, so rows slide smoothly when a section opens or closes
                items(shown, key = { it }) { index ->
                    val entry = entries[index]
                    val isOpen = index in expanded
                    val isActive = index == activeIndex
                    val isTopLevel = parents[index] == -1

                    Column(
                        // rows spring into their new places
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(200),
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            fadeOutSpec = tween(120),
                        ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(vertical = 4.dp) // keeps the shading off the lines
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isActive) MaterialTheme.colorScheme.secondaryContainer
                                    else Color.Transparent
                                )
                                .clickable { onChapterSelected(entry.href, entry.fragment) }
                                .heightIn(min = 48.dp)
                                // sub-chapters are indented by their depth
                                .padding(
                                    start = 12.dp + 16.dp * entry.depth,
                                    // the arrow button has its own space around it
                                    end = if (index in hasChildren && !isSearching) 4.dp else 12.dp,
                                ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 12.dp),
                            ) {
                                Text(
                                    text = entry.title,
                                    // top level chapters read stronger than their sub parts
                                    style = if (isTopLevel) MaterialTheme.typography.bodyLarge
                                    else MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        isActive -> MaterialTheme.colorScheme.onSecondaryContainer
                                        isTopLevel -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    fontWeight = if (isActive) FontWeight.SemiBold else null,
                                )

                                // where in the book this entry starts
                                positions[entry.href to entry.fragment]?.let { fraction ->
                                    Text(
                                        text = "%.1f%%".format(fraction * 100),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                            }

                            // the arrow only opens/closes; tapping the row still jumps
                            // no arrows in search results: everything that matches is already listed
                            if (index in hasChildren && !isSearching) {
                                val rotation by animateFloatAsState(
                                    targetValue = if (isOpen) 180f else 0f,
                                    animationSpec = spring(
                                        Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow
                                    ),
                                    label = "arrow",
                                )
                                IconButton(onClick = {
                                    expanded = if (isOpen) expanded - index else expanded + index
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = if (isOpen) "Collapse" else "Expand",
                                        modifier = Modifier.rotate(rotation),
                                    )
                                }
                            }
                        }
                        // a hairline between chapters, lined up with the titles
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }
            }
    }
}

// The toc is a flat list with depths: an entry's parent is the closest earlier one that is shallower
private fun findParents(entries: List<EpubParser.TocItem>): List<Int> {
    val open = mutableListOf<Int>() // the chain of sections we are currently inside
    return entries.mapIndexed { index, entry ->
        while (open.isNotEmpty() && entries[open.last()].depth >= entry.depth) open.removeAt(open.lastIndex)
        val parent = open.lastOrNull() ?: -1
        open.add(index)
        parent
    }
}

// Every section above the entry (empty for top level entries or an index of -1)
private fun ancestorsOf(index: Int, parents: List<Int>): Set<Int> =
    generateSequence(parents.getOrNull(index)) { parents.getOrNull(it) }
        .takeWhile { it != -1 }
        .toSet()

// The row to highlight: the first entry of the nearest toc file at or before the current chapter
// (a chapter split over several files only lists the first one). -1 if there is none.
internal fun findActiveEntry(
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
