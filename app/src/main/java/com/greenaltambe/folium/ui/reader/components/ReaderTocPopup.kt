package com.greenaltambe.folium.ui.reader.components

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.animation.animateContentSize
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
 * A card listing the book's table of contents that pops out of the toolbar's chapters button.
 * Tapping outside it, or pressing Back, closes it.
 *
 * @param currentChapterIndex spine position of the chapter being read, used to highlight its row
 * @param onChapterSelected called with the tapped entry's file path and optional fragment
 */
@Composable
fun ReaderTocPopup(
    visible: Boolean,
    book: EpubParser.EpubBook,
    currentChapterIndex: Int,
    onChapterSelected: (String, String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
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
    // every new opening starts with an empty search
    LaunchedEffect(visible) {
        if (!visible) query = ""
    }
    // searching looks through everything, collapsed or not; otherwise an entry is shown only if
    // every section above it is open
    val shown = entries.indices.filter { index ->
        if (isSearching) {
            entries[index].title.contains(query.trim(), ignoreCase = true)
        } else {
            ancestorsOf(index, parents).all { it in expanded }
        }
    }

    ReaderPopup(visible = visible, originX = 0.42f, onDismiss = onDismiss, modifier = modifier) {
        Column {
            Text(
                text = "Chapters",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )

            // open already scrolled to the current chapter
            val listState = rememberLazyListState(
                initialFirstVisibleItemIndex = shown.indexOf(activeIndex).coerceAtLeast(0)
            )

            TextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search chapters") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                } else null,
                // a rounded pill without the usual underline
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )

            // results start from the top
            LaunchedEffect(query) {
                if (isSearching) listState.scrollToItem(0)
            }

            if (shown.isEmpty()) {
                Text(
                    text = "No chapters match",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                // the card grows and shrinks with the same bounce as the rows
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)
                    ),
            ) {
                // keyed by position, so rows slide smoothly when a section opens or closes
                items(shown, key = { it }) { index ->
                    val entry = entries[index]
                    val isOpen = index in expanded
                    val isActive = index == activeIndex
                    val isTopLevel = parents[index] == -1

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            // rows spring into their new places
                            .animateItem(
                                fadeInSpec = tween(200),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                fadeOutSpec = tween(120),
                            )
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isActive) MaterialTheme.colorScheme.secondaryContainer
                                else Color.Transparent
                            )
                            .clickable { onChapterSelected(entry.href, entry.fragment) }
                            .heightIn(min = 48.dp)
                            // sub-chapters are indented by their depth
                            .padding(start = 12.dp + 16.dp * entry.depth, end = 4.dp),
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
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 10.dp),
                        )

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
